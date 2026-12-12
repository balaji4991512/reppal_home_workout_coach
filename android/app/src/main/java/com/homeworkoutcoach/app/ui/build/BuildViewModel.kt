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
import kotlinx.coroutines.launch

/** An app that can be picked as scrolling. */
data class PickableApp(val pkg: String, val label: String, val suggested: Boolean)

data class BuildUi(
    val summary: BuildSummary,
    val usageAccess: Boolean,
    val guardOn: Boolean,
    val apps: List<String>,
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

    fun refresh() {
        viewModelScope.launch {
            val s = c.settings.settings.first()
            _ui.value = BuildUi(tracker.summary(), ScrollMeter.hasAccess(app), ScrollGuard.isOn(app), s.scrollApps)
        }
    }

    fun addTime(areaId: String, minutes: Int, daysAgo: Int) {
        viewModelScope.launch {
            tracker.addTime(areaId, minutes, daysAgo)
            _items.value = tracker.todayItems()
        }
    }

    fun setApps(pkgs: List<String>) {
        viewModelScope.launch {
            c.settings.update {
                // Scroll time counts from the first pick, so scrolling before setting Wick up is not held against today.
                val since = it.scrollSinceMillis ?: if (pkgs.isNotEmpty()) System.currentTimeMillis() else null
                it.copy(scrollApps = pkgs.distinct(), scrollSinceMillis = since)
            }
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

    /** The apps on the home screen, the usual scrolling ones first. */
    fun pickable(): List<PickableApp> {
        val pm = app.packageManager
        val launchers = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        return launchers.map { it.activityInfo.packageName }.distinct().filter { it != app.packageName }
            .map { PickableApp(it, runCatching { pm.getApplicationLabel(pm.getApplicationInfo(it, 0)).toString() }.getOrDefault(it), it in SUGGESTED) }
            .sortedWith(compareByDescending<PickableApp> { it.suggested }.thenBy { it.label.lowercase() })
    }

    companion object {
        /** Instagram, YouTube, Facebook, TikTok, X, Snapchat, Reddit, Threads, Pinterest, ShareChat, Moj. */
        val SUGGESTED = setOf(
            "com.instagram.android", "com.google.android.youtube", "com.facebook.katana", "com.zhiliaoapp.musically",
            "com.twitter.android", "com.snapchat.android", "com.reddit.frontpage", "com.instagram.barcelona",
            "com.pinterest", "in.mohalla.sharechat", "in.mohalla.video",
        )
    }
}
