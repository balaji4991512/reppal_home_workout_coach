package com.homeworkoutcoach.app.build

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homeworkoutcoach.app.HomeWorkoutCoachApp
import com.homeworkoutcoach.app.MainActivity
import com.homeworkoutcoach.app.data.ThemeMode
import com.homeworkoutcoach.app.ui.components.AccentButton
import com.homeworkoutcoach.app.ui.components.PrimaryButton
import com.homeworkoutcoach.app.ui.theme.AppIcons
import com.homeworkoutcoach.app.ui.theme.AppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Shown over a picked app as it opens. The prompt: today's build and scroll, the time left, and the choices (focus,
 * workout, or open it). The block, when no time is left: the same without "open", plus "I really need it" (2 minutes
 * after a 30-second wait, twice a day).
 */
class GateActivity : ComponentActivity() {
    private val container get() = (application as HomeWorkoutCoachApp).container
    private val tracker by lazy { BuildTracker(this, container) }
    private var pkg = ""
    private var block by mutableStateOf(false)
    private var summary by mutableStateOf<BuildSummary?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        read(intent)
        // Back is "not now": out to the home screen, never into the app.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = home()
        })
        setContent {
            var theme by remember { mutableStateOf(ThemeMode.LIGHT) }
            LaunchedEffect(Unit) { theme = container.settings.settings.first().theme }
            val dark = com.homeworkoutcoach.app.ui.theme.isDark(theme)
            LaunchedEffect(dark) {
                val bars = if (dark) androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            AppTheme(theme) { Gate() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    private fun read(intent: Intent) {
        pkg = intent.getStringExtra(PKG).orEmpty()
        block = intent.getBooleanExtra(BLOCK, false)
        summary = null
    }

    private fun appName(): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault("this app")

    @Composable
    private fun Gate() {
        val c = AppTheme.colors
        val scope = rememberCoroutineScope()
        LaunchedEffect(pkg, block) { summary = tracker.summary() }
        val s = summary
        val name = appName()
        var waiting by remember(pkg, block) { mutableIntStateOf(-1) }
        LaunchedEffect(waiting) {
            if (waiting > 0) {
                delay(1_000)
                waiting -= 1
            } else if (waiting == 0) {
                if (tracker.useEmergency()) letThrough() else waiting = -1
            }
        }
        Column(
            Modifier.fillMaxSize().background(c.bg).safeDrawingPadding().padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                if (block) "Time's up for $name" else "Opening $name",
                color = c.fg, style = AppTheme.type.h1, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            )
            if (s != null) {
                Spacer(Modifier.height(20.dp))
                Text(
                    "Today: built ${minutes(s.builtMinutes)} · scrolled ${minutes(s.scrollMinutes)}",
                    color = c.mut, style = AppTheme.type.body, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    if (block) "0:00 left" else "${clock(s.balanceMillis)} left",
                    color = c.fg, style = AppTheme.type.h1.copy(fontSize = 52.sp, lineHeight = 56.sp),
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                )
                Text(
                    if (block) "Build to earn more: 25 minutes earns 5." else "of scrolling earned today. 25 minutes of building earns 5 more.",
                    color = c.mut, style = AppTheme.type.small, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                )
                if (s.main.days > 0) {
                    Text(
                        "🔥 ${s.main.days} day${if (s.main.days == 1) "" else "s"} building more than scrolling",
                        color = c.fg, style = AppTheme.type.body,
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp), textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(32.dp))
            AccentButton("Start a focus session", { open(OPEN_FOCUS) }, icon = AppIcons.Timer)
            PrimaryButton("Start a workout", { open(OPEN_WORKOUT) }, alt = true)
            if (!block) {
                // A short pause before the app can be opened; building or leaving needs no wait.
                var wait by remember(pkg) { mutableIntStateOf(com.homeworkoutcoach.engine.Earn.OPEN_WAIT_SECONDS) }
                LaunchedEffect(pkg) {
                    while (wait > 0) {
                        delay(1_000)
                        wait -= 1
                    }
                }
                PrimaryButton(if (wait > 0) "Open $name in $wait s" else "Open $name", {
                    if (wait == 0) {
                        ScrollGuard.instance?.pass(pkg)
                        finish()
                    }
                }, alt = true)
                if (wait > 0) {
                    Text(
                        "Take a breath. Do you still want to?", color = c.mut, style = AppTheme.type.small,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp), textAlign = TextAlign.Center,
                    )
                }
            } else if (s != null) {
                val label = when {
                    waiting > 0 -> "Opening for 2 minutes in $waiting s"
                    s.emergenciesLeft > 0 -> "I really need it (${s.emergenciesLeft} left today)"
                    else -> "No more today. Back to building."
                }
                PrimaryButton(label, {
                    if (waiting < 0 && s.emergenciesLeft > 0) waiting = 30
                }, alt = true)
            }
            PrimaryButton("Not now", { home() }, alt = true)
        }
        // Keep the numbers fresh if the screen stays up.
        LaunchedEffect(pkg) {
            while (true) {
                delay(15_000)
                scope.launch { summary = tracker.summary() }
            }
        }
    }

    private fun letThrough() {
        ScrollGuard.instance?.pass(pkg)
        finish()
    }

    private fun open(what: String) {
        ScrollGuard.instance?.away(pkg)
        startActivity(
            Intent(this, MainActivity::class.java).putExtra(MainActivity.OPEN, what)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        finish()
    }

    private fun home() {
        ScrollGuard.instance?.away(pkg)
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    companion object {
        private const val PKG = "pkg"
        private const val BLOCK = "block"
        const val OPEN_FOCUS = "focus"
        const val OPEN_WORKOUT = "workout"

        fun show(context: Context, pkg: String, block: Boolean) {
            context.startActivity(
                Intent(context, GateActivity::class.java).putExtra(PKG, pkg).putExtra(BLOCK, block)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
            )
        }

        fun minutes(m: Int): String = when {
            m >= 60 && m % 60 == 0 -> "${m / 60}h"
            m >= 60 -> "${m / 60}h ${m % 60}m"
            else -> "${m}m"
        }

        fun clock(millis: Long): String {
            val s = (millis / 1000).coerceAtLeast(0)
            return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
        }
    }
}
