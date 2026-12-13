package com.homeworkoutcoach.app.build

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.homeworkoutcoach.app.HomeWorkoutCoachApp
import com.homeworkoutcoach.app.R
import com.homeworkoutcoach.engine.GateAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Notices which app comes to the front, from Android's app usage events (Usage access), and nothing else: it uses no
 * accessibility service, so payment and banking apps that refuse to open beside one are not affected. When a picked
 * app opens it shows the gate over it (Display over other apps): the prompt, or the block when no time is left. While
 * a picked app stays open it checks the balance every few seconds and blocks it when the time runs out.
 */
class ScrollGuard : Service() {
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

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        ensureChannel(this)
        val open = PendingIntent.getActivity(
            this, 0, packageManager.getLaunchIntentForPackage(packageName), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Scroll guard is on")
            .setContentText("Wick steps in when a blocked app opens.")
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID, n)
        }
        scope.launch { container.settings.settings.collect { apps = it.scrollApps.toSet() } }
        androidx.core.content.ContextCompat.registerReceiver(
            this, installs,
            android.content.IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") },
            androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
        )
        scope.launch { pollFront() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    /** Reads which app came to the front, a few times a second while the screen is on. */
    private suspend fun pollFront() {
        val usage = getSystemService(UsageStatsManager::class.java)
        val power = getSystemService(PowerManager::class.java)
        var since = System.currentTimeMillis() - 2_000
        val event = UsageEvents.Event()
        while (scope.isActive) {
            if (!ScrollMeter.hasAccess(this) || !Settings.canDrawOverlays(this)) {
                stopSelf()
                return
            }
            if (!power.isInteractive) {
                delay(OFF_MS)
                since = System.currentTimeMillis() - 1_000
                continue
            }
            val now = System.currentTimeMillis()
            val events = usage.queryEvents(since, now)
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName
                if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED && pkg != null) onFront(pkg)
            }
            since = now
            delay(POLL_MS)
        }
    }

    /** A newly installed app starts blocked (unless it is essential), like everything else. */
    private val installs = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
            val pkg = intent.data?.schemeSpecificPart ?: return
            if (apps.isEmpty() || pkg in apps || pkg !in AppCatalog.launchable(context) || AppCatalog.isEssential(context, pkg)) return
            scope.launch { container.settings.update { s -> s.copy(scrollApps = (s.scrollApps + pkg).distinct()) } }
        }
    }

    private fun onFront(pkg: String) {
        debug("front $pkg (was: $current, picked: ${pkg in apps})")
        // Wick's own screens (the gate among them) and the status bar do not change which app is in front.
        if (pkg == packageName || pkg == SYSTEM_UI) return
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

    private fun debug(msg: String) {
        if (com.homeworkoutcoach.app.BuildConfig.DEBUG) android.util.Log.d("ScrollGuard", msg)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        runCatching { unregisterReceiver(installs) }
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val SYSTEM_UI = "com.android.systemui"
        private const val CHECK_MS = 10_000L
        private const val POLL_MS = 700L
        private const val OFF_MS = 2_000L
        private const val ID = 4301
        private const val CHANNEL = "wick_scroll_guard"

        @Volatile
        internal var instance: ScrollGuard? = null

        /** True when Wick may show the gate over other apps (Display over other apps). */
        fun isOn(context: Context): Boolean = Settings.canDrawOverlays(context)

        /** Android's "Display over other apps" page for Wick. */
        fun openSettings(context: Context) {
            val forWick = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(forWick) }
                .onFailure { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }

        /** Starts the guard when it can work: apps picked, Usage access, and Display over other apps. Safe to call often. */
        fun startIfReady(context: Context, apps: Collection<String>) {
            if (instance != null || apps.isEmpty() || !ScrollMeter.hasAccess(context) || !isOn(context)) return
            runCatching { context.startForegroundService(Intent(context, ScrollGuard::class.java)) }
                .onFailure { android.util.Log.w("ScrollGuard", "Could not start the guard", it) }
        }

        private fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL) != null) return
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Scroll guard", NotificationManager.IMPORTANCE_MIN).apply {
                    description = "Shows while Wick watches for blocked apps. Android needs it to keep the guard running."
                    setShowBadge(false)
                },
            )
        }
    }
}

/** Starts the guard again after the phone restarts and after Wick is updated. */
class ScrollGuardStarter : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        val container = (context.applicationContext as HomeWorkoutCoachApp).container
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                ScrollGuard.startIfReady(context, container.settings.settings.first().scrollApps)
            } finally {
                pending.finish()
            }
        }
    }
}
