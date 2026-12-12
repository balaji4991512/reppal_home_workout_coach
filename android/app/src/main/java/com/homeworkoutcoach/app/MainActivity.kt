package com.homeworkoutcoach.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.homeworkoutcoach.app.data.ThemeMode
import com.homeworkoutcoach.app.ui.AppViewModel
import com.homeworkoutcoach.app.ui.Factories
import com.homeworkoutcoach.app.ui.auth.AuthScreen
import com.homeworkoutcoach.app.ui.privacy.PrivacyScreen
import androidx.compose.foundation.layout.safeDrawingPadding
import com.homeworkoutcoach.app.ui.shell.AppShell
import com.homeworkoutcoach.app.ui.theme.AppTheme
import com.homeworkoutcoach.app.ui.theme.isDark
import com.homeworkoutcoach.app.voice.WickListener
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** A page asked for from outside (the gate's "Start a focus session"), opened once the app is showing. */
    private var openRequest by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        openRequest = intent.getStringExtra(OPEN)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openRequest = intent.getStringExtra(OPEN)
        enableEdgeToEdge()
        setContent { App() }
    }

    override fun onResume() {
        super.onResume()
        // Android may have stopped the listener while the app was away; opening the app starts it again.
        val settings = (application as HomeWorkoutCoachApp).container.settings
        lifecycleScope.launch { WickListener.startIfOn(this@MainActivity, settings.settings.first().listenForWick) }
    }

    @Composable
    private fun App(vm: AppViewModel = viewModel(factory = Factories.App)) {
        val settings by vm.settings.collectAsStateWithLifecycle()
        val account by vm.account.collectAsStateWithLifecycle()
        val signIn by vm.signIn.collectAsStateWithLifecycle()
        val mode = settings?.theme ?: ThemeMode.LIGHT
        val dark = isDark(mode)
        LaunchedEffect(dark) {
            val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
            else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        }
        // Listening for "Wick" starts (or starts again) whenever the app is open with it switched on.
        val listen = settings?.listenForWick
        LaunchedEffect(listen) {
            when (listen) {
                true -> WickListener.startIfOn(this@MainActivity, true)
                false -> WickListener.stop(this@MainActivity)
                null -> Unit
            }
        }
        AppTheme(mode) {
            // Wait for settings so the first screen is right (setup or week).
            val s = settings
            val appName = stringResource(R.string.app_name)
            // Guests can open the sign-in screen again from the menu.
            var signingIn by rememberSaveable { mutableStateOf(false) }
            BackHandler(enabled = signingIn) { signingIn = false }
            // The privacy policy can be read before signing in.
            var privacy by rememberSaveable { mutableStateOf(false) }
            BackHandler(enabled = privacy) { privacy = false }
            when {
                s == null -> Box(Modifier.fillMaxSize().background(AppTheme.colors.bg))
                privacy -> Box(Modifier.fillMaxSize().background(AppTheme.colors.bg).safeDrawingPadding()) {
                    PrivacyScreen(appName, stringResource(R.string.privacy_contact)) { privacy = false }
                }
                (account == null && !s.guest) || signingIn -> AuthScreen(
                    appName,
                    busy = signIn.busy,
                    error = signIn.error,
                    onGoogle = { vm.signInWithGoogle(this@MainActivity) { signingIn = false } },
                    onGuest = {
                        vm.continueAsGuest()
                        signingIn = false
                    },
                    onPrivacy = { privacy = true },
                )
                // The first open of each day starts with one line.
                s.quoteEpochDay != java.time.LocalDate.now().toEpochDay() -> {
                    val today = java.time.LocalDate.now()
                    com.homeworkoutcoach.app.ui.quote.DailyQuoteScreen(today, s.name) { plan -> vm.quoteSeen(today.toEpochDay(), plan) }
                }
                else -> AppShell(
                    appName, s, account, vm::setTheme, vm::setListenForWick,
                    onSignIn = { signingIn = true },
                    onSignOut = vm::signOut,
                    openRequest = openRequest,
                    onOpenHandled = { openRequest = null },
                )
            }
        }
    }

    companion object {
        /** Extra naming a page to open: "focus" or "workout". */
        const val OPEN = "open"
    }
}
