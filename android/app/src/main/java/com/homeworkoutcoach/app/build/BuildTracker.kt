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

    /** Today's time in the picked apps so far. */
    suspend fun scrollMillisToday(): Long = ScrollMeter.millis(context, scrollApps(), startOfToday(), now())

    suspend fun summary(): BuildSummary {
        val s = c.settings.settings.first()
        val today = today()
        if (s.buildSinceEpochDay == null) c.settings.update { it.copy(buildSinceEpochDay = today.toEpochDay()) }
        val since = s.buildSinceEpochDay?.let(LocalDate::ofEpochDay) ?: today
        val scrollMillis = ScrollMeter.millis(context, s.scrollApps.toSet(), startOfToday(), now())
        // Android keeps usage for a few days only, so each day's minutes are kept as they are measured.
        c.build.saveScrollDay(today.toEpochDay(), (scrollMillis / 60_000L).toInt())
        val ps = s.planSettings(c.training.swaps().first())
        val days = ledger.days(
            workouts = c.training.workouts().first(),
            focus = c.focus.sessions().first(),
            entries = c.build.entries().first(),
            scrollDays = c.build.scrollDays().first(),
            today = today,
            todayScrollMillis = scrollMillis,
            workoutWeekdays = if (s.started) c.planner.weekdays(ps).toSet() else emptySet(),
            planStart = s.planStartEpochDay?.let(LocalDate::ofEpochDay),
        )
        return ledger.summary(days, today, since, scrollMillis, emergenciesToday())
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

    suspend fun onOpen(millisSinceLeft: Long?, passed: Boolean): Pair<GateAction, BuildSummary> {
        val sum = summary()
        return Earn.onOpen(sum.balanceMillis, millisSinceLeft, passed) to sum
    }
}
