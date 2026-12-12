package com.homeworkoutcoach.engine

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildScrollTest {
    // A Friday.
    private val today = LocalDate.of(2026, 12, 11)
    private val since = today.minusDays(60)
    private val fit = BuildScroll.starterAreas[0]
    private val study = BuildScroll.starterAreas[1]
    private val work = BuildScroll.starterAreas[2]

    private fun days(vararg list: BuildDay): (LocalDate) -> BuildDay {
        val byDate = list.associateBy { it.date }
        return { d -> byDate[d] ?: BuildDay(d) }
    }

    private fun ago(n: Long) = today.minusDays(n)

    @Test
    fun aDayIsWonWhenMoreWasBuiltThanScrolled() {
        assertTrue(BuildScroll.won(BuildDay(today, mapOf("study" to 40), scrollMinutes = 30)))
        assertFalse(BuildScroll.won(BuildDay(today, mapOf("study" to 30), scrollMinutes = 30)))
        assertFalse(BuildScroll.won(BuildDay(today)))
        assertTrue(BuildScroll.won(BuildDay(today, mapOf("study" to 20, "work" to 20), scrollMinutes = 35)))
    }

    @Test
    fun theMainStreakCountsWonDaysInARow() {
        val d = days(
            BuildDay(ago(3), mapOf("study" to 10), 50),
            BuildDay(ago(2), mapOf("study" to 60), 20),
            BuildDay(ago(1), mapOf("work" to 90), 0),
            BuildDay(today, mapOf("study" to 30), 10),
        )
        // Tuesday's loss is this week's spare day; Monday (nothing) is a second miss and ends it.
        assertEquals(Streak(3, todayDone = true, spareUsedThisWeek = true), BuildScroll.mainStreak(today, since, d))
    }

    @Test
    fun todayNotWonYetLeavesTheStreakAtYesterday() {
        val d = days(
            BuildDay(ago(2), mapOf("study" to 60), 20),
            BuildDay(ago(1), mapOf("work" to 90), 0),
            BuildDay(today, mapOf("study" to 5), 10),
        )
        assertEquals(Streak(2, todayDone = false, spareUsedThisWeek = true), BuildScroll.mainStreak(today, since, d))
    }

    @Test
    fun theStreakStopsAtTheFirstDayTracked() {
        val d = { date: LocalDate -> BuildDay(date, mapOf("study" to 60), 0) }
        assertEquals(Streak(3, true), BuildScroll.mainStreak(today, ago(2), d))
    }

    @Test
    fun studyNeedsThirtyMinutesEveryDay() {
        assertEquals(DayMark.MET, BuildScroll.mark(study, BuildDay(today, mapOf("study" to 30))))
        assertEquals(DayMark.MISSED, BuildScroll.mark(study, BuildDay(today, mapOf("study" to 29, "work" to 200))))
    }

    @Test
    fun workIsLeftOutAtTheWeekend() {
        val saturday = ago(6)
        val sunday = ago(5)
        assertEquals(DayMark.OFF, BuildScroll.mark(work, BuildDay(saturday)))
        assertEquals(DayMark.OFF, BuildScroll.mark(work, BuildDay(sunday)))
        // Mon to Fri met, the weekend before neither counts nor breaks it.
        val d = days(
            *(0L..4L).map { BuildDay(ago(it), mapOf("work" to 120)) }.toTypedArray(),
            BuildDay(ago(7), mapOf("work" to 150)),
        )
        assertEquals(Streak(6, true), BuildScroll.areaStreak(work, today, since, d))
    }

    @Test
    fun fitIsMetByTheWorkoutOrARestDay() {
        assertEquals(DayMark.MET, BuildScroll.mark(fit, BuildDay(today, workoutPlanned = true, workedOut = true)))
        assertEquals(DayMark.MISSED, BuildScroll.mark(fit, BuildDay(today, workoutPlanned = true)))
        assertEquals(DayMark.MET, BuildScroll.mark(fit, BuildDay(today)))
        assertEquals(DayMark.MET, BuildScroll.mark(fit, BuildDay(today, workedOut = true)))
    }

    @Test
    fun aSecondMissedWorkoutInAWeekEndsTheFitStreak() {
        val d = days(
            BuildDay(ago(4), workoutPlanned = true),
            BuildDay(ago(3), workoutPlanned = true),
            BuildDay(ago(2), workoutPlanned = true, workedOut = true),
            BuildDay(ago(1)),
            BuildDay(today, workoutPlanned = true),
        )
        assertEquals(Streak(2, todayDone = false, spareUsedThisWeek = true), BuildScroll.areaStreak(fit, today, since, d))
    }

    @Test
    fun oneMissedDayAWeekIsSpared() {
        // Won every day for three weeks except one day in each week: the streak goes on through all of them.
        val missed = setOf(ago(2), ago(9), ago(16))
        val d = { date: LocalDate -> BuildDay(date, if (date in missed) emptyMap() else mapOf("study" to 40), 10) }
        assertEquals(Streak(18, todayDone = true, spareUsedThisWeek = true), BuildScroll.mainStreak(today, today.minusDays(20), d))
    }

    @Test
    fun twoMissedDaysInOneWeekEndTheStreak() {
        val missed = setOf(ago(1), ago(3))
        val d = { date: LocalDate -> BuildDay(date, if (date in missed) emptyMap() else mapOf("study" to 40), 10) }
        // Today and Wednesday count; Thursday is spared; Tuesday is the second miss this week.
        assertEquals(Streak(2, todayDone = true, spareUsedThisWeek = true), BuildScroll.mainStreak(today, since, d))
    }

    @Test
    fun noSpareIsUsedWhileNothingIsMissed() {
        val d = { date: LocalDate -> BuildDay(date, mapOf("study" to 40), 10) }
        assertEquals(Streak(5, todayDone = true), BuildScroll.mainStreak(today, today.minusDays(4), d))
    }

    @Test
    fun oneFocusSessionOfTwentyFiveMinutesEarnsFiveOfScrolling() {
        assertEquals(5 * 60_000L, Earn.earnedMillis(25))
        assertEquals(12 * 60_000L, Earn.earnedMillis(60))
        assertEquals(12_000L, Earn.earnedMillis(1))
        // The same 25/5 as a session and its break.
        assertEquals(Focus.breakMinutes(25).toLong() * 60_000L, Earn.earnedMillis(25))
    }

    @Test
    fun theBalanceIsTheFreeTimePlusEarnedLessUsed() {
        // 10 free + 5 earned - 3 used = 12 minutes.
        assertEquals(12 * 60_000L, Earn.balanceMillis(25, 3 * 60_000L, 0))
        assertEquals(0L, Earn.balanceMillis(0, 15 * 60_000L, 0))
        // An emergency adds 2 minutes.
        assertEquals(60_000L, Earn.balanceMillis(0, 11 * 60_000L, 1))
    }

    @Test
    fun scrollingBeforeSetUpDoesNotCount() {
        assertEquals(1_000L, Earn.scrollCountedFrom(1_000, null))
        assertEquals(5_000L, Earn.scrollCountedFrom(1_000, 5_000))
        // Set up on an earlier day: the whole of today counts.
        assertEquals(1_000L, Earn.scrollCountedFrom(1_000, 200))
    }

    @Test
    fun theAllowanceIsWhatTheTimeLeftIsCountedFrom() {
        // An hour built: 10 free + 12 earned = 22 minutes; 13 used leaves 9.
        assertEquals(22 * 60_000L, Earn.allowanceMillis(60, 0))
        assertEquals(9 * 60_000L, Earn.balanceMillis(60, 13 * 60_000L, 0))
        assertEquals(24 * 60_000L, Earn.allowanceMillis(60, 1))
    }

    @Test
    fun twoEmergenciesADay() {
        assertTrue(Earn.canUseEmergency(0))
        assertTrue(Earn.canUseEmergency(1))
        assertFalse(Earn.canUseEmergency(2))
    }

    @Test
    fun openingAPickedApp() {
        assertEquals(GateAction.BLOCK, Earn.onOpen(0, null))
        assertEquals(GateAction.BLOCK, Earn.onOpen(0, 1_000, passed = true))
        assertEquals(GateAction.PROMPT, Earn.onOpen(60_000, null))
        assertEquals(GateAction.PROMPT, Earn.onOpen(60_000, 5 * 60_000L))
        assertEquals(GateAction.ALLOW, Earn.onOpen(60_000, 30_000))
        assertEquals(GateAction.ALLOW, Earn.onOpen(60_000, null, passed = true))
    }
}
