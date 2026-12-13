package com.homeworkoutcoach.app.ui.build

import android.app.Application
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homeworkoutcoach.app.AppContainer
import com.homeworkoutcoach.app.build.BuildSummary
import com.homeworkoutcoach.app.build.BuildTracker
import com.homeworkoutcoach.app.build.ScrollGuard
import com.homeworkoutcoach.app.build.ScrollMeter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** An app that can be picked as scrolling. */
data class PickableApp(val pkg: String, val label: String, val suggested: Boolean, val essential: Boolean)

data class BuildUi(
    val summary: BuildSummary,
    val usageAccess: Boolean,
    val guardOn: Boolean,
    val apps: List<String>,
    /** Today's plan from the morning screen, if one was written. */
    val plan: String? = null,
    /** Switched on in Android settings but not running (Android can leave it stuck after an update). */
    val guardStuck: Boolean = false,
) {
    val setUp: Boolean get() = usageAccess && guardOn && apps.isNotEmpty()
}

/** The streaks and today's build against scroll, at the top of Today; and setting them up. */
class BuildViewModel(private val app: Application, private val c: AppContainer) : ViewModel() {
    private val tracker = BuildTracker(app, c)
    private val _ui = MutableStateFlow<BuildUi?>(null)
    val ui: StateFlow<BuildUi?> = _ui

    init {
        // Anything that changes the numbers brings them up to date.
        viewModelScope.launch {
            combine(c.settings.settings, c.build.entries(), c.focus.sessions(), c.training.workouts()) { _, _, _, _ -> }
                .collect { refresh() }
        }
    }

    private val _week = MutableStateFlow<com.homeworkoutcoach.engine.WeekReview?>(null)
    val week: StateFlow<com.homeworkoutcoach.engine.WeekReview?> = _week

    fun refresh() {
        viewModelScope.launch { _week.value = tracker.weekReview() }
        viewModelScope.launch {
            val s = c.settings.settings.first()
            val today = java.time.LocalDate.now().toEpochDay()
            val plan = s.dayPlan.takeIf { s.planEpochDay == today }
            val on = ScrollGuard.isOn(app)
            val access = ScrollMeter.hasAccess(app)
            ScrollGuard.startIfReady(app, s.scrollApps)
            _ui.value = BuildUi(
                tracker.summary(), access, on, s.scrollApps, plan,
                guardStuck = on && access && s.scrollApps.isNotEmpty() && ScrollGuard.instance == null,
            )
        }
    }

    fun setPlan(text: String) {
        viewModelScope.launch {
            c.actions.setDayPlan(java.time.LocalDate.now().toEpochDay(), text)
        }
    }

    /** Starts a focus session (or finds the one running) and then opens the timer. */
    fun addTime(areaId: String, minutes: Int, daysAgo: Int) {
        viewModelScope.launch {
            tracker.addTime(areaId, minutes, daysAgo)
            _items.value = tracker.todayItems()
            refresh()
        }
    }

    /** Starts the scroll guard again (the "isn't running" card). */
    fun startGuard() {
        viewModelScope.launch {
            ScrollGuard.startIfReady(app, c.settings.settings.first().scrollApps)
            delay(600)
            refresh()
        }
    }

    fun setApps(pkgs: List<String>) {
        viewModelScope.launch {
            c.settings.update {
                // Scroll time counts from the first pick, so scrolling before setting Wick up is not held against today.
                val since = it.scrollSinceMillis ?: if (pkgs.isNotEmpty()) System.currentTimeMillis() else null
                it.copy(scrollApps = pkgs.distinct(), scrollSinceMillis = since)
            }
            ScrollGuard.startIfReady(app, pkgs)
        }
    }

    private val _items = MutableStateFlow<List<com.homeworkoutcoach.app.build.BuildItem>>(emptyList())
    val items: StateFlow<List<com.homeworkoutcoach.app.build.BuildItem>> = _items

    fun loadItems() {
        viewModelScope.launch { _items.value = tracker.todayItems() }
    }

    fun setMinutes(item: com.homeworkoutcoach.app.build.BuildItem, minutes: Int) {
        viewModelScope.launch {
            tracker.setMinutes(item, minutes)
            _items.value = tracker.todayItems()
            refresh()
        }
    }

    fun remove(item: com.homeworkoutcoach.app.build.BuildItem) {
        viewModelScope.launch {
            tracker.remove(item)
            _items.value = tracker.todayItems()
            refresh()
        }
    }

    /** The apps on the home screen, A to Z, each marked if it is usually scrolled or essential. */
    fun pickable(): List<PickableApp> {
        val pm = app.packageManager
        val roles = com.homeworkoutcoach.app.build.AppCatalog.roles(app)
        return com.homeworkoutcoach.app.build.AppCatalog.launchable(app).map { (pkg, cat) ->
            PickableApp(
                pkg, runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg),
                pkg in SUGGESTED, com.homeworkoutcoach.engine.EssentialApps.isEssential(pkg, cat, roles),
            )
        }.sortedBy { it.label.lowercase() }
    }

    /** Everything except the essentials. */
    fun defaultBlocked(): List<String> = com.homeworkoutcoach.app.build.AppCatalog.defaultBlocked(app)

    companion object {
        /** Instagram, YouTube, Facebook, TikTok, X, Snapchat, Reddit, Threads, Pinterest, ShareChat, Moj. */
        val SUGGESTED = setOf(
            "com.instagram.android", "com.google.android.youtube", "com.facebook.katana", "com.zhiliaoapp.musically",
            "com.twitter.android", "com.snapchat.android", "com.reddit.frontpage", "com.instagram.barcelona",
            "com.pinterest", "in.mohalla.sharechat", "in.mohalla.video",
        )
    }
}
