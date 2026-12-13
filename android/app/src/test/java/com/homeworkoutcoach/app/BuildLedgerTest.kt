package com.homeworkoutcoach.app

import com.homeworkoutcoach.app.build.BuildLedger
import com.homeworkoutcoach.app.data.BuildEntry
import com.homeworkoutcoach.app.data.Workout
import com.homeworkoutcoach.engine.FocusSession
import com.homeworkoutcoach.engine.Streak
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildLedgerTest {
    private val zone = ZoneOffset.UTC
    private val ledger = BuildLedger(zone = zone)
    // A Friday.
    private val today = LocalDate.of(2026, 12, 11)
    private fun at(date: LocalDate, hour: Int = 9) = date.atTime(hour, 0).toInstant(zone).toEpochMilli()
    private fun focus(date: LocalDate, minutes: Int, tag: String?) =
        FocusSession("f-${date}-$minutes-$tag", at(date), minutes, minutes, true, null, tag)
    private fun workout(date: LocalDate, minutes: Int?) =
        Workout(dateMillis = at(date, 7), label = "A", plan = emptyList(), sets = emptyMap(), durationMinutes = minutes)

    @Test
    fun focusCountsForTheAreaItsTagNames() {
        val day = ledger.days(
            workouts = emptyList(),
            focus = listOf(focus(today, 25, "study"), focus(today, 50, "Work"), focus(today, 30, "Reading"), focus(today, 10, null)),
            entries = emptyList(), scrollDays = emptyMap(), today = today, todayScrollMillis = 0,
            workoutWeekdays = emptySet(), planStart = null,
        )(today)
        assertEquals(mapOf("study" to 25, "work" to 50), day.build)
    }

    @Test
    fun workoutsCountForFitByTheirLength() {
        val days = ledger.days(
            listOf(workout(today, 42), workout(today.minusDays(2), null)), emptyList(), emptyList(), emptyMap(),
            today, 0, workoutWeekdays = setOf(0, 2, 4), planStart = null,
        )
        assertEquals(mapOf("fit" to 42), days(today).build)
        assertTrue(days(today).workedOut)
        assertTrue(days(today).workoutPlanned)
        assertEquals(mapOf("fit" to 30), days(today.minusDays(2)).build)
        // Thursday is not a workout day.
        assertFalse(days(today.minusDays(1)).workoutPlanned)
    }

    @Test
    fun timeAddedByHandAndScrollTime() {
        val days = ledger.days(
            emptyList(), emptyList(),
            listOf(BuildEntry(1, today.minusDays(1).toEpochDay(), "study", 40, 0)),
            mapOf(today.minusDays(1).toEpochDay() to 25, today.toEpochDay() to 3),
            today, todayScrollMillis = 12 * 60_000L + 30_000, workoutWeekdays = emptySet(), planStart = null,
        )
        assertEquals(mapOf("study" to 40), days(today.minusDays(1)).build)
        assertEquals(25, days(today.minusDays(1)).scrollMinutes)
        // Today uses the live measure, not the saved one.
        assertEquals(12, days(today).scrollMinutes)
    }

    @Test
    fun workoutDaysBeforeThePlanAreNotPlanned() {
        val days = ledger.days(emptyList(), emptyList(), emptyList(), emptyMap(), today, 0, setOf(0, 1, 2, 3, 4), planStart = today)
        assertFalse(days(today.minusDays(1)).workoutPlanned)
        assertTrue(days(today).workoutPlanned)
    }

    @Test
    fun theSummary() {
        val days = ledger.days(
            listOf(workout(today, 40)),
            listOf(focus(today, 50, "Study"), focus(today.minusDays(1), 60, "Study")),
            emptyList(), mapOf(today.minusDays(1).toEpochDay() to 20), today, 20 * 60_000L,
            workoutWeekdays = setOf(4), planStart = null,
        )
        val s = ledger.summary(days, today, since = today.minusDays(1), todayScrollMillis = 20 * 60_000L, emergenciesUsed = 1)
        assertEquals(90, s.builtMinutes)
        assertEquals(20, s.scrollMinutes)
        assertTrue(s.won)
        assertEquals(Streak(2, true), s.main)
        // 10 free + 18 earned (90 min at 25 for 5) + 2 emergency - 20 used = 10 minutes.
        assertEquals(10 * 60_000L, s.balanceMillis)
        assertEquals(30 * 60_000L, s.allowanceMillis)
        assertEquals(1, s.emergenciesLeft)
        val byName = s.areas.associate { it.first.name to it.second }
        assertEquals(Streak(2, true), byName["Fit"])
        assertEquals(Streak(2, true), byName["Study"])
        // Friday needs 2 hours of work; Thursday too.
        assertEquals(Streak(0, false), byName["Work"])
        // The last five days: before tracking began, then yesterday (60 built, 20 scrolled) and today won.
        assertEquals((4L downTo 0L).map { today.minusDays(it) }, s.lastDays.map { it.first })
        assertEquals(listOf(false, false, false, true, true), s.lastDays.map { it.second })
    }

    @Test
    fun timedHabitMinutesCountForTheirArea() {
        val day = ledger.days(
            emptyList(), emptyList(), emptyList(), emptyMap(), today, 0, emptySet(), null,
            habitMinutes = listOf(Triple("study", today, 20), Triple("study", today.minusDays(1), 30), Triple("work", today, 0)),
        )
        assertEquals(mapOf("study" to 20), day(today).build)
        assertEquals(mapOf("study" to 30), day(today.minusDays(1)).build)
    }
}
