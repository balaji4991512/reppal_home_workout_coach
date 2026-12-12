package com.homeworkoutcoach.app.build

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.homeworkoutcoach.app.HomeWorkoutCoachApp
import com.homeworkoutcoach.engine.GateAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Notices which app comes to the front (and nothing else). When a picked app opens it shows the gate: the prompt, or
 * the block when no time is left. While a picked app stays open it checks the balance every few seconds and blocks it
 * when the time runs out.
 */
class ScrollGuard : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val container get() = (application as HomeWorkoutCoachApp).container
    private val tracker by lazy { BuildTracker(this, container) }

    /** The picked app in front, if one is. */
    private var current: String? = null
    private val passed = mutableSetOf<String>()
    private var watch: Job? = null
    private var apps: Set<String> = emptySet()

    /** The gate waiting for an answer: the app it covers, and whether it is the block. */
    private var gate: Pair<String, Boolean>? = null

    override fun onServiceConnected() {
        instance = this
        scope.launch { container.settings.settings.collect { apps = it.scrollApps.toSet() } }
        androidx.core.content.ContextCompat.registerReceiver(
            this, installs,
            android.content.IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") },
            androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
        )
    }

    /** A newly installed app starts blocked (unless it is essential), like everything else. */
    private val installs = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
            val pkg = intent.data?.schemeSpecificPart ?: return
            if (apps.isEmpty() || pkg in apps || pkg !in AppCatalog.launchable(context) || AppCatalog.isEssential(context, pkg)) return
            scope.launch { container.settings.update { s -> s.copy(scrollApps = (s.scrollApps + pkg).distinct()) } }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        debug("window $pkg (front: $current, picked: ${pkg in apps})")
        // Wick's own screens (the gate among them), the status bar and keyboards do not change which app is in front.
        if (pkg == packageName || pkg == SYSTEM_UI || pkg in keyboards()) return
        if (pkg == current) {
            // The app came back over its own gate (its start-up does this): put the gate back on top.
            gate?.let { (g, block) -> if (g == pkg) GateActivity.show(this, g, block) }
            return
        }
        current?.let { left(it) }
        gate = null
        current = pkg.takeIf { it in apps }
        val open = current ?: return
        scope.launch {
            val (action, _) = tracker.onOpen(open in passed)
            debug("open $open -> $action")
            if (current != open) return@launch
            when (action) {
                GateAction.ALLOW -> watch(open)
                GateAction.PROMPT -> showGate(open, block = false)
                GateAction.BLOCK -> showGate(open, block = true)
            }
        }
    }

    private fun left(pkg: String) {
        passed.remove(pkg)
        watch?.cancel()
    }

    /** Checks the time left while [pkg] stays in front; blocks it at zero. */
    private fun watch(pkg: String) {
        watch?.cancel()
        watch = scope.launch {
            while (isActive && current == pkg) {
                val left = tracker.summary().balanceMillis
                if (left <= 0) {
                    passed.remove(pkg)
                    showGate(pkg, block = true)
                    return@launch
                }
                delay(left.coerceIn(1_000, CHECK_MS))
            }
        }
    }

    private fun showGate(pkg: String, block: Boolean) {
        gate = pkg to block
        GateActivity.show(this, pkg, block)
    }

    /** "Open anyway" (or emergency time): let [pkg] through until it is left, and watch the time. */
    internal fun pass(pkg: String) {
        gate = null
        passed += pkg
        if (current == pkg) watch(pkg)
    }

    /** The gate sent the user elsewhere (focus, workout, home): [pkg] is no longer in front, and not "left" either. */
    internal fun away(pkg: String) {
        gate = null
        if (current == pkg) current = null
        passed.remove(pkg)
        watch?.cancel()
    }

    private fun keyboards(): Set<String> = runCatching {
        getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.packageName }.toSet()
    }.getOrDefault(emptySet())

    private fun debug(msg: String) {
        if (com.homeworkoutcoach.app.BuildConfig.DEBUG) android.util.Log.d("ScrollGuard", msg)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        runCatching { unregisterReceiver(installs) }
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val SYSTEM_UI = "com.android.systemui"
        private const val CHECK_MS = 10_000L

        @Volatile
        internal var instance: ScrollGuard? = null

        /** True when the user has switched the guard on in Android's accessibility settings. */
        fun isOn(context: Context): Boolean {
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            return enabled.split(':').any { it.startsWith(context.packageName + "/") && it.endsWith("ScrollGuard") }
        }

        fun openSettings(context: Context) {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
