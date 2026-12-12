package com.homeworkoutcoach.engine

import java.time.DayOfWeek
import java.time.LocalDate

/** Something being built, such as Fit, Study or Work. */
data class Area(val id: String, val name: String, val rule: AreaRule)

/** When an area's day counts as met. */
sealed interface AreaRule {
    /** At least [minutes] of building on the days in [days]; other days are left out of the streak. */
    data class Minutes(val minutes: Int, val days: Set<DayOfWeek> = DayOfWeek.entries.toSet()) : AreaRule

    /** A workout on a planned workout day. A day without one planned is rest, and rest counts as met. */
    data object Workout : AreaRule
}

/** What happened on one day: minutes built per area id, minutes in the picked apps, and the workout plan. */
data class BuildDay(
    val date: LocalDate,
    val build: Map<String, Int> = emptyMap(),
    val scrollMinutes: Int = 0,
    val workoutPlanned: Boolean = false,
    val workedOut: Boolean = false,
) {
    val builtMinutes: Int get() = build.values.sum()
}

enum class DayMark {
    MET,
    MISSED,

    /** Not counted either way (Work at the weekend, say). */
    OFF,
}

/**
 * A streak: [days] counted, whether today is already in it ([todayDone]) or still to do, and whether this week's spare
 * day has gone on a miss.
 */
data class Streak(val days: Int, val todayDone: Boolean, val spareUsedThisWeek: Boolean = false)

/** Build against scroll, and the streaks that come from it. */
object BuildScroll {
    val starterAreas = listOf(
        Area("fit", "Fit", AreaRule.Workout),
        Area("study", "Study", AreaRule.Minutes(30)),
        Area("work", "Work", AreaRule.Minutes(120, DayOfWeek.entries.toSet() - DayOfWeek.SATURDAY - DayOfWeek.SUNDAY)),
    )

    /** A day is won when more was built than scrolled. A day with nothing built is never won. */
    fun won(day: BuildDay): Boolean = day.builtMinutes > day.scrollMinutes

    fun mark(area: Area, day: BuildDay): DayMark = when (val r = area.rule) {
        is AreaRule.Minutes -> when {
            day.date.dayOfWeek !in r.days -> DayMark.OFF
            (day.build[area.id] ?: 0) >= r.minutes -> DayMark.MET
            else -> DayMark.MISSED
        }
        AreaRule.Workout -> if (day.workedOut || !day.workoutPlanned) DayMark.MET else DayMark.MISSED
    }

    /** Won days in a row up to [today]. [since] is the first day counted (when tracking began). */
    fun mainStreak(today: LocalDate, since: LocalDate, day: (LocalDate) -> BuildDay): Streak =
        streak(today, since) { d -> if (won(day(d))) DayMark.MET else DayMark.MISSED }

    /** [area]'s met days in a row up to [today]; days it is off neither count nor break it. */
    fun areaStreak(area: Area, today: LocalDate, since: LocalDate, day: (LocalDate) -> BuildDay): Streak =
        streak(today, since) { d -> mark(area, day(d)) }

    private fun weekOf(d: LocalDate): LocalDate = d.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /**
     * Today counts once met; until then the streak runs to yesterday, as today is not over. One missed day in each
     * week (Monday to Sunday) is a spare day: it neither counts nor breaks the streak, as missing once does not undo
     * a habit while a broken streak makes people give up. A second miss in the same week ends it.
     */
    private fun streak(today: LocalDate, since: LocalDate, mark: (LocalDate) -> DayMark): Streak {
        val todayMark = mark(today)
        var count = if (todayMark == DayMark.MET) 1 else 0
        val spared = mutableSetOf<LocalDate>()
        var d = today.minusDays(1)
        while (!d.isBefore(since)) {
            when (mark(d)) {
                DayMark.MET -> count++
                DayMark.OFF -> Unit
                DayMark.MISSED -> if (!spared.add(weekOf(d))) break
            }
            d = d.minusDays(1)
        }
        return Streak(count, todayMark == DayMark.MET, spareUsedThisWeek = count > 0 && weekOf(today) in spared)
    }
}

/**
 * A week (Monday to Sunday) of building against scrolling. [days] has the seven days in order, null for one not counted
 * (still to come, or before tracking began). [scrollChangePerDay] is this week's average scroll a day less last
 * week's, in minutes (negative is less scrolling), or null when last week has no counted day.
 */
data class WeekReview(
    val monday: LocalDate,
    val days: List<BuildDay?>,
    val builtMinutes: Int,
    val scrollMinutes: Int,
    val daysWon: Int,
    val scrollChangePerDay: Int?,
)

object Weeks {
    fun monday(d: LocalDate): LocalDate = d.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun review(today: LocalDate, since: LocalDate, day: (LocalDate) -> BuildDay): WeekReview {
        val monday = monday(today)
        fun counted(d: LocalDate) = !d.isAfter(today) && !d.isBefore(since)
        val days = (0L..6L).map { monday.plusDays(it) }.map { d -> if (counted(d)) day(d) else null }
        val these = days.filterNotNull()
        val last = (1L..7L).map { monday.minusDays(it) }.filter(::counted).map(day)
        val change = if (last.isEmpty() || these.isEmpty()) {
            null
        } else {
            Math.round(these.sumOf { it.scrollMinutes }.toDouble() / these.size - last.sumOf { it.scrollMinutes }.toDouble() / last.size).toInt()
        }
        return WeekReview(
            monday = monday,
            days = days,
            builtMinutes = these.sumOf { it.builtMinutes },
            scrollMinutes = these.sumOf { it.scrollMinutes },
            daysWon = these.count(BuildScroll::won),
            scrollChangePerDay = change,
        )
    }
}

/** How much scroll time building earns. */
data class EarnRules(
    /** 25 minutes of building earns 5 of scrolling: the same 25/5 as a focus session and its break. */
    val buildMinutes: Int = 25,
    val earnsMinutes: Int = 5,
    val freeMinutes: Int = 10,
    val emergencyMinutes: Int = 2,
    val emergenciesPerDay: Int = 2,
    val emergencyWaitSeconds: Int = 30,
)

enum class GateAction {
    /** Let the app open. */
    ALLOW,

    /** Show today's numbers and the choices first. */
    PROMPT,

    /** No time left: cover the app. */
    BLOCK,
}

/** Earned scroll time, and what happens when a picked app opens. */
object Earn {
    private const val MINUTE = 60_000L

    /**
     * Seconds before "Open" works on the prompt. A short forced pause before a chosen app opens cut how often people
     * opened it (the one sec field study, PNAS 2023, used 10 seconds); building and leaving work at once.
     */
    const val OPEN_WAIT_SECONDS = 10

    /** Scroll time earned by [builtMinutes], in proportion (25 minutes earn 5, so an hour earns 12 and one minute earns 12 seconds). */
    fun earnedMillis(builtMinutes: Int, rules: EarnRules = EarnRules()): Long =
        builtMinutes * MINUTE * rules.earnsMinutes / rules.buildMinutes

    /** Today's scroll allowance: the free minutes, plus what building earned, plus emergency time used. */
    fun allowanceMillis(builtMinutes: Int, emergenciesUsed: Int, rules: EarnRules = EarnRules()): Long =
        rules.freeMinutes * MINUTE + earnedMillis(builtMinutes, rules) + emergenciesUsed * rules.emergencyMinutes * MINUTE

    /** Time left today: the allowance less what was used. Never below 0. */
    fun balanceMillis(builtMinutes: Int, scrolledMillis: Long, emergenciesUsed: Int, rules: EarnRules = EarnRules()): Long =
        (allowanceMillis(builtMinutes, emergenciesUsed, rules) - scrolledMillis).coerceAtLeast(0)

    /**
     * Where today's scroll time is counted from: the start of the day, or later if scroll tracking began during it
     * ([since]), so scrolling before Wick was set up is not held against the day.
     */
    fun scrollCountedFrom(startOfDay: Long, since: Long?): Long = maxOf(startOfDay, since ?: startOfDay)

    fun canUseEmergency(used: Int, rules: EarnRules = EarnRules()): Boolean = used < rules.emergenciesPerDay

    /**
     * A picked app opening: blocked with no time left; otherwise the prompt, with its wait, every time it opens. Only
     * while it stays open after "Open" ([passed]) is it let through; leaving it and coming back asks again.
     */
    fun onOpen(balanceMillis: Long, passed: Boolean = false): GateAction = when {
        balanceMillis <= 0 -> GateAction.BLOCK
        passed -> GateAction.ALLOW
        else -> GateAction.PROMPT
    }
}
