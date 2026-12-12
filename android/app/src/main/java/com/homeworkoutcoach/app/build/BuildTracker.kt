package com.homeworkoutcoach.app.build

import android.content.Context
import com.homeworkoutcoach.app.AppContainer
import com.homeworkoutcoach.app.data.BuildEntry
import com.homeworkoutcoach.engine.Earn
import com.homeworkoutcoach.engine.GateAction
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first

/** Works out today's build, scroll, balance and streaks from what is stored and what Android measured. */
class BuildTracker(
    private val context: Context,
    private val c: AppContainer,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val ledger = BuildLedger(zone = zone)

    fun today(): LocalDate = java.time.Instant.ofEpochMilli(now()).atZone(zone).toLocalDate()

    private fun startOfToday(): Long = today().atStartOfDay(zone).toInstant().toEpochMilli()

    suspend fun scrollApps(): Set<String> = c.settings.settings.first().scrollApps.toSet()

    /** Today's time in the picked apps so far, from when scroll tracking began if that was today. */
    suspend fun scrollMillisToday(): Long {
        val s = c.settings.settings.first()
        return ScrollMeter.millis(context, s.scrollApps.toSet(), Earn.scrollCountedFrom(startOfToday(), s.scrollSinceMillis), now())
    }

    /** Each day's building and scrolling, from everything stored and what Android measured today. */
    private suspend fun days(): Triple<(LocalDate) -> com.homeworkoutcoach.engine.BuildDay, LocalDate, Long> {
        val s = c.settings.settings.first()
        val today = today()
        if (s.buildSinceEpochDay == null) c.settings.update { it.copy(buildSinceEpochDay = today.toEpochDay()) }
        // Scrolling before the apps were picked (before Wick was set up) is not counted.
        if (s.scrollSinceMillis == null && s.scrollApps.isNotEmpty()) c.settings.update { it.copy(scrollSinceMillis = now()) }
        val scrollMillis = scrollMillisToday()
        // Android keeps usage for a few days only, so each day's minutes are kept as they are measured.
        c.build.saveScrollDay(today.toEpochDay(), (scrollMillis / 60_000L).toInt())
        val ps = s.planSettings(c.training.swaps().first())
        val entries = c.habits.entries().first()
        val habitMinutes = c.habits.habits().first().mapNotNull { h -> h.habit.buildArea?.let { a -> h.habit.id to a } }
            .flatMap { (id, area) -> entries[id].orEmpty().map { (day, m) -> Triple(area, day, m) } }
        val days = ledger.days(
            workouts = c.training.workouts().first(),
            focus = c.focus.sessions().first(),
            entries = c.build.entries().first(),
            scrollDays = c.build.scrollDays().first(),
            today = today,
            todayScrollMillis = scrollMillis,
            workoutWeekdays = if (s.started) c.planner.weekdays(ps).toSet() else emptySet(),
            planStart = s.planStartEpochDay?.let(LocalDate::ofEpochDay),
            habitMinutes = habitMinutes,
        )
        return Triple(days, today, scrollMillis)
    }

    private suspend fun since(today: LocalDate): LocalDate =
        c.settings.settings.first().buildSinceEpochDay?.let(LocalDate::ofEpochDay) ?: today

    suspend fun summary(): BuildSummary {
        val (days, today, scrollMillis) = days()
        return ledger.summary(days, today, since(today), scrollMillis, emergenciesToday())
    }

    /** This week (Monday to Sunday) of building against scrolling, and scrolling against last week. */
    suspend fun weekReview(): com.homeworkoutcoach.engine.WeekReview {
        val (days, today, _) = days()
        return com.homeworkoutcoach.engine.Weeks.review(today, since(today), days)
    }

    suspend fun emergenciesToday(): Int {
        val s = c.settings.settings.first()
        return if (s.emergencyEpochDay == today().toEpochDay()) s.emergenciesUsed else 0
    }

    /** Uses one emergency (2 more minutes). False when none are left today. */
    suspend fun useEmergency(): Boolean {
        val used = emergenciesToday()
        if (!Earn.canUseEmergency(used)) return false
        c.settings.update { it.copy(emergencyEpochDay = today().toEpochDay(), emergenciesUsed = used + 1) }
        return true
    }

    suspend fun addTime(areaId: String, minutes: Int, daysAgo: Int = 0) {
        c.build.add(BuildEntry(epochDay = today().minusDays(daysAgo.toLong()).toEpochDay(), areaId = areaId, minutes = minutes, addedMillis = now()))
    }

    /** Everything built today, newest first: focus sessions that count for an area, workouts, and time added by hand. */
    suspend fun todayItems(): List<BuildItem> {
        val today = today()
        fun day(millis: Long) = java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        val focus = c.focus.sessions().first().filter { day(it.startMillis) == today }.mapNotNull { f ->
            ledger.areaForTag(f.tag)?.let { BuildItem(BuildItem.Kind.FOCUS, f.id, "Focus", it.name, f.actualMinutes, f.startMillis) }
        }
        val workouts = c.training.workouts().first().filter { day(it.dateMillis) == today }.map { w ->
            BuildItem(BuildItem.Kind.WORKOUT, w.id.toString(), "Workout", "Fit", w.durationMinutes ?: BuildLedger.OLD_WORKOUT_MINUTES, w.dateMillis)
        }
        val names = com.homeworkoutcoach.engine.BuildScroll.starterAreas.associate { it.id to it.name }
        val added = c.build.entries().first().filter { it.epochDay == today.toEpochDay() }.map { e ->
            BuildItem(BuildItem.Kind.ADDED, e.id.toString(), "Added by hand", names[e.areaId] ?: e.areaId, e.minutes, e.addedMillis)
        }
        val logged = c.habits.entries().first()
        val habits = c.habits.habits().first().mapNotNull { h ->
            val area = h.habit.buildArea ?: return@mapNotNull null
            val m = logged[h.habit.id]?.get(today) ?: 0
            if (m <= 0) null else BuildItem(BuildItem.Kind.HABIT, h.habit.id, h.habit.name, names[area] ?: area, m, today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli())
        }
        return (focus + workouts + added + habits).sortedByDescending { it.atMillis }
    }

    /** Corrects the minutes of [item] (at least 1). */
    suspend fun setMinutes(item: BuildItem, minutes: Int) {
        val m = minutes.coerceIn(1, 600)
        when (item.kind) {
            BuildItem.Kind.FOCUS -> c.focus.sessions().first().firstOrNull { it.id == item.id }?.let { c.focus.save(it.copy(actualMinutes = m)) }
            BuildItem.Kind.WORKOUT -> c.training.workouts().first().firstOrNull { it.id.toString() == item.id }
                ?.let { c.training.updateWorkout(it.copy(durationMinutes = m), emptyMap()) }
            BuildItem.Kind.ADDED -> c.build.setMinutes(item.id.toLong(), m)
            BuildItem.Kind.HABIT -> c.habits.setAmount(item.id, today(), m)
        }
    }

    /** Removes time added by hand. (Focus sessions and workouts are changed, not removed, here.) */
    suspend fun remove(item: BuildItem) {
        if (item.kind == BuildItem.Kind.ADDED) c.build.delete(item.id.toLong())
    }

    suspend fun onOpen(passed: Boolean): Pair<GateAction, BuildSummary> {
        val sum = summary()
        return Earn.onOpen(sum.balanceMillis, passed) to sum
    }
}

/** One piece of today's building, as listed to correct it. */
data class BuildItem(val kind: Kind, val id: String, val title: String, val areaName: String, val minutes: Int, val atMillis: Long) {
    enum class Kind { FOCUS, WORKOUT, ADDED, HABIT }
}
