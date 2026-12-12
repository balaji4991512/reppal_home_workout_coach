package com.homeworkoutcoach.app.focus

import com.homeworkoutcoach.app.data.ActiveFocus
import com.homeworkoutcoach.app.data.memory.InMemoryFocusRepository
import com.homeworkoutcoach.app.data.memory.InMemorySettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeAlarms : FocusAlarms {
    var scheduledAt: Long? = null
    var cancels = 0

    var scheduledFor: Long? = null

    override fun schedule(startMillis: Long, endMillis: Long) {
        scheduledFor = startMillis
        scheduledAt = endMillis
    }

    override fun cancel() {
        scheduledAt = null
        cancels++
    }

    var breakAt: Long? = null

    override fun scheduleBreak(endMillis: Long) {
        breakAt = endMillis
    }

    override fun cancelBreak() {
        breakAt = null
    }
}

class FocusSessionsTest {
    private val min = 60_000L
    private val t0 = 1_793_000_000_000L
    private var clock = t0
    private val settings = InMemorySettingsRepository()
    private val repo = InMemoryFocusRepository()
    private val alarms = FakeAlarms()
    private val service = FocusSessions(settings, repo, alarms, now = { clock })

    private suspend fun active() = settings.settings.first().activeFocus

    @Test
    fun startingSavesTheTimerAndSetsTheAlarmForTheEnd() = runTest {
        assertTrue(service.start(25, "  Write the report "))
        assertEquals(ActiveFocus(t0, 25, "Write the report"), active())
        assertEquals(t0 + 25 * min, alarms.scheduledAt)
        assertEquals(t0, alarms.scheduledFor) // the alarm carries the start time, to find the session again
        assertEquals("focus-$t0", FocusSessions.idFor(t0))
    }

    @Test
    fun aBlankTaskIsNoTask() = runTest {
        service.start(10, "   ")
        assertNull(active()!!.taskTitle)
    }

    @Test
    fun onlyOneTimerRunsAtATimeAndTheLengthIsChecked() = runTest {
        assertFalse(service.start(0, null))
        assertFalse(service.start(181, null))
        assertNull(active())
        assertNull(alarms.scheduledAt)
        assertTrue(service.start(25, null))
        clock += min
        assertFalse(service.start(45, null)) // already running
        assertEquals(25, active()!!.plannedMinutes)
        assertEquals(t0 + 25 * min, alarms.scheduledAt) // the alarm is not moved
    }

    @Test
    fun stoppingEarlySavesTheWholeMinutesAndClearsTheTimer() = runTest {
        service.start(25, "Task")
        clock += 7 * min + 40_000
        val s = service.stop()!!
        assertEquals(7, s.actualMinutes)
        assertFalse(s.completed)
        assertEquals("Task", s.taskTitle)
        assertEquals(listOf(s), repo.sessions().first())
        assertNull(active())
        assertNull(alarms.scheduledAt)
    }

    @Test
    fun stoppingWithinTheFirstMinuteSavesNothingButStillClears() = runTest {
        service.start(25, null)
        clock += 30_000
        assertNull(service.stop())
        assertTrue(repo.sessions().first().isEmpty())
        assertNull(active())
        assertNull(alarms.scheduledAt)
    }

    @Test
    fun settlingBeforeTheEndDoesNothing() = runTest {
        service.start(25, null)
        clock += 24 * min + 59_000
        assertNull(service.settleIfFinished())
        assertEquals(25, active()!!.plannedMinutes) // still running
        assertEquals(t0 + 25 * min, alarms.scheduledAt)
    }

    @Test
    fun settlingAfterTheEndSavesTheFullSessionOnce() = runTest {
        service.start(25, "Task")
        clock += 25 * min
        val s = service.settleIfFinished()!!
        assertEquals(25, s.actualMinutes)
        assertTrue(s.completed)
        assertNull(active())
        // the alarm and the screen can both notice: the second one finds nothing to do
        assertNull(service.settleIfFinished())
        assertEquals(1, repo.sessions().first().size)
    }

    @Test
    fun settlingLateStillCountsOnlyThePlannedTime() = runTest {
        service.start(25, null)
        clock += 10 * 60 * min // the phone was off all day
        assertEquals(25, service.settleIfFinished()!!.actualMinutes)
    }

    @Test
    fun twoSettlesOfTheSameRunSaveOneRowEvenIfRacing() = runTest {
        service.start(25, null)
        clock += 25 * min
        // simulate the other side having already saved it but not yet cleared the timer
        repo.save(com.homeworkoutcoach.engine.FocusSession("focus-$t0", t0, 25, 25, true))
        service.settleIfFinished()
        assertEquals(1, repo.sessions().first().size)
    }

    @Test
    fun withNothingRunningStopAndSettleDoNothing() = runTest {
        assertNull(service.stop())
        assertNull(service.settleIfFinished())
        assertTrue(repo.sessions().first().isEmpty())
    }

    @Test
    fun aTagStaysWithTheTimerAndTheSavedSession() = runTest {
        assertTrue(service.start(25, null, "  Study  "))
        assertEquals(ActiveFocus(t0, 25, null, "Study"), active())
        clock = t0 + 25 * min
        assertEquals("Study", service.settleIfFinished()!!.tag)
        assertEquals(listOf("Study"), repo.sessions().first().map { it.tag })
    }

    @Test
    fun aTypedTagTakesTheSpellingAlreadyUsed() = runTest {
        repo.save(com.homeworkoutcoach.engine.FocusSession("old", t0 - 99 * min, 25, 25, true, null, "Reading"))
        service.start(10, null, "reading")
        assertEquals("Reading", active()!!.tag)
    }

    @Test
    fun aBlankTagIsNoTag() = runTest {
        service.start(10, null, "   ")
        assertNull(active()!!.tag)
    }

    @Test
    fun pausingCallsOffTheAlarmAndResumingSetsItLater() = runTest {
        service.start(25, null)
        clock += 10 * min
        assertTrue(service.pause())
        assertEquals(t0 + 10 * min, active()!!.pausedAtMillis)
        assertNull(alarms.scheduledAt)
        clock += 60 * min // an hour away
        assertNull(service.settleIfFinished()) // paused, so not over
        assertTrue(service.resume())
        assertEquals(60 * min, active()!!.pausedMillis)
        assertNull(active()!!.pausedAtMillis)
        assertEquals(t0 + 85 * min, alarms.scheduledAt)
        assertEquals(t0, alarms.scheduledFor) // still the same session
        assertFalse(service.resume()) // nothing paused
        clock = t0 + 85 * min
        val s = service.settleIfFinished()!!
        assertEquals(25, s.actualMinutes)
        assertEquals("focus-$t0", s.id)
    }

    @Test
    fun stoppingWhilePausedKeepsOnlyTheFocusedMinutes() = runTest {
        service.start(25, null)
        clock += 8 * min + 20_000
        service.pause()
        clock += 40 * min
        assertEquals(8, service.stop()!!.actualMinutes)
        assertNull(active())
    }

    @Test
    fun nothingToPauseOrASessionAlreadyOver() = runTest {
        assertFalse(service.pause())
        service.start(5, null)
        clock += 6 * min
        assertFalse(service.pause()) // it ran out first; settling will save it
        assertNull(active()!!.pausedAtMillis)
    }

    private suspend fun rest() = settings.settings.first().activeBreak

    @Test
    fun aSessionThatRanOutIsFollowedByABreakAFifthOfItsLength() = runTest {
        service.start(25, null, "Study")
        clock = t0 + 25 * min + 30_000
        service.settleIfFinished()
        val b = rest()!!
        assertEquals(t0 + 25 * min, b.startMillis)
        assertEquals(5, b.minutes)
        assertEquals("Study", b.nextTag)
        assertEquals(t0 + 30 * min, alarms.breakAt)
    }

    @Test
    fun noBreakAfterASessionEndedEarly() = runTest {
        service.start(25, null)
        clock = t0 + 10 * min
        service.stop()
        assertNull(rest())
        assertNull(alarms.breakAt)
    }

    @Test
    fun theBreakEndsOnTimeOrWhenSkippedOrANewSessionStarts() = runTest {
        service.start(25, null)
        clock = t0 + 25 * min
        service.settleIfFinished()
        clock = t0 + 27 * min
        assertFalse(service.settleBreak())
        clock = t0 + 30 * min
        assertTrue(service.settleBreak())
        assertNull(rest())

        service.start(25, null)
        clock += 25 * min
        service.settleIfFinished()
        service.endBreak()
        assertNull(rest())
        assertNull(alarms.breakAt)

        clock += 1
        service.start(15, null)
        clock += 15 * min
        service.settleIfFinished()
        assertEquals(3, rest()!!.minutes)
        service.start(25, null)
        assertNull(rest())
    }
}
