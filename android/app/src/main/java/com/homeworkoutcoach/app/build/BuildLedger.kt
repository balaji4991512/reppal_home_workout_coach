package com.homeworkoutcoach.app.build

import com.homeworkoutcoach.app.data.BuildEntry
import com.homeworkoutcoach.app.data.Workout
import com.homeworkoutcoach.engine.Area
import com.homeworkoutcoach.engine.BuildDay
import com.homeworkoutcoach.engine.BuildScroll
import com.homeworkoutcoach.engine.Earn
import com.homeworkoutcoach.engine.EarnRules
import com.homeworkoutcoach.engine.FocusSession
import com.homeworkoutcoach.engine.Streak
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Today at a glance: what was built and scrolled, the time left, and the streaks. */
data class BuildSummary(
    val builtMinutes: Int,
    val builtByArea: Map<String, Int>,
    val scrollMinutes: Int,
    val balanceMillis: Long,
    /** Today's scroll allowance (free + earned + emergency), which [balanceMillis] is what is left of. */
    val allowanceMillis: Long,
    val won: Boolean,
    val main: Streak,
    val areas: List<Pair<Area, Streak>>,
    val emergenciesLeft: Int,
    /** The last five days ending today, and whether each was won (built more than scrolled). Days before tracking began are not. */
    val lastDays: List<Pair<LocalDate, Boolean>> = emptyList(),
)

/**
 * Gathers each day's building time from where it is recorded: focus sessions whose tag names an area ("Study", "Work",
 * "Fit"), workouts (Fit; their length, or 30 minutes for older ones without it), and time added by hand. Scroll time
 * comes from the saved days, and today's from [todayScrollMillis], measured as it happens.
 */
class BuildLedger(
    private val areas: List<Area> = BuildScroll.starterAreas,
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    private fun dayOf(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    /** The area a focus tag counts for, by name whatever the capitals; null for a tag that names none. */
    fun areaForTag(tag: String?): Area? = tag?.trim()?.let { t -> areas.firstOrNull { it.name.equals(t, ignoreCase = true) } }

    fun days(
        workouts: List<Workout>,
        focus: List<FocusSession>,
        entries: List<BuildEntry>,
        scrollDays: Map<Long, Int>,
        today: LocalDate,
        todayScrollMillis: Long,
        workoutWeekdays: Set<Int>,
        planStart: LocalDate?,
        /** Minutes logged on timed habits that count as building: (area id, day, minutes). */
        habitMinutes: List<Triple<String, LocalDate, Int>> = emptyList(),
    ): (LocalDate) -> BuildDay {
        val build = mutableMapOf<LocalDate, MutableMap<String, Int>>()
        fun add(date: LocalDate, area: String, minutes: Int) {
            val m = build.getOrPut(date) { mutableMapOf() }
            m[area] = (m[area] ?: 0) + minutes
        }
        val fit = areas.firstOrNull { it.rule == com.homeworkoutcoach.engine.AreaRule.Workout }?.id
        val workedOut = workouts.map { dayOf(it.dateMillis) }.toSet()
        if (fit != null) workouts.forEach { add(dayOf(it.dateMillis), fit, it.durationMinutes ?: OLD_WORKOUT_MINUTES) }
        focus.forEach { s -> areaForTag(s.tag)?.let { add(dayOf(s.startMillis), it.id, s.actualMinutes) } }
        entries.forEach { add(LocalDate.ofEpochDay(it.epochDay), it.areaId, it.minutes) }
        habitMinutes.forEach { (area, date, minutes) -> if (minutes > 0) add(date, area, minutes) }
        return { date ->
            val scroll = if (date == today) (todayScrollMillis / 60_000L).toInt() else scrollDays[date.toEpochDay()] ?: 0
            BuildDay(
                date = date,
                build = build[date].orEmpty(),
                scrollMinutes = scroll,
                workoutPlanned = (date.dayOfWeek.value - 1) in workoutWeekdays && (planStart == null || !date.isBefore(planStart)),
                workedOut = date in workedOut,
            )
        }
    }

    fun summary(
        day: (LocalDate) -> BuildDay,
        today: LocalDate,
        since: LocalDate,
        todayScrollMillis: Long,
        emergenciesUsed: Int,
        rules: EarnRules = EarnRules(),
    ): BuildSummary {
        val d = day(today)
        return BuildSummary(
            builtMinutes = d.builtMinutes,
            builtByArea = d.build,
            scrollMinutes = d.scrollMinutes,
            balanceMillis = Earn.balanceMillis(d.builtMinutes, todayScrollMillis, emergenciesUsed, rules),
            allowanceMillis = Earn.allowanceMillis(d.builtMinutes, emergenciesUsed, rules),
            won = BuildScroll.won(d),
            main = BuildScroll.mainStreak(today, since, day),
            areas = areas.map { it to BuildScroll.areaStreak(it, today, since, day) },
            emergenciesLeft = (rules.emergenciesPerDay - emergenciesUsed).coerceAtLeast(0),
            lastDays = (4L downTo 0L).map { today.minusDays(it) }.map { d -> d to (!d.isBefore(since) && BuildScroll.won(day(d))) },
        )
    }

    companion object {
        const val OLD_WORKOUT_MINUTES = 30
    }
}
