package com.homeworkoutcoach.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.homeworkoutcoach.app.R
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.homeworkoutcoach.app.data.ThemeMode

/**
 * Violet Calm: soft lavender pages and white cards, violet for building (and for controls), slate for scrolling. No
 * red alarms; green only for done.
 */
@Immutable
data class Tokens(
    val bg: Color,
    val fg: Color,
    val mut: Color,
    val bd: Color,
    val acc: Color,
    val on: Color,
    val accs: Color,
    val ok: Color,
    val oks: Color,
    val bad: Color,
    val soft: Color,
    val scrim: Color,
    /** Building's colour: progress rings, bars and the main buttons. */
    val accent: Color,
    val accentSoft: Color,
    /** Text and icons on [accent]. */
    val onAccent: Color,
    /** A lighter violet that goes with [accent] in sweeps, and soft tints for cards. */
    val coral: Color,
    val tintPeach: Color,
    val tintMint: Color,
    val tintRose: Color,
    /** Scrolling's colour: kept neutral, so scrolling is measured, not demonised. */
    val scroll: Color,
    val scrollSoft: Color,
)

val LightTokens = Tokens(
    bg = Color(0xFFF8F6FF), fg = Color(0xFF1E1B2E), mut = Color(0xFF6B6782), bd = Color(0xFFE7E1F7),
    acc = Color(0xFF7C4DDB), on = Color(0xFFFFFFFF), accs = Color(0xFFEEE9FF), ok = Color(0xFF22C55E),
    oks = Color(0xFFDCFCE7), bad = Color(0xFFD94B57), soft = Color(0xFFFFFFFF), scrim = Color(0x661E1B2E),
    accent = Color(0xFF7C4DDB), accentSoft = Color(0xFFEEE9FF), onAccent = Color(0xFFFFFFFF),
    coral = Color(0xFF9B7DE6), tintPeach = Color(0xFFF3EDFF), tintMint = Color(0xFFECE7FD), tintRose = Color(0xFFF6F0FF),
    scroll = Color(0xFF475569), scrollSoft = Color(0xFFE2E8F0),
)

val DarkTokens = Tokens(
    bg = Color(0xFF14111F), fg = Color(0xFFF3F0FA), mut = Color(0xFFA39DB8), bd = Color(0xFF2E2842),
    acc = Color(0xFF8B6CE0), on = Color(0xFFFFFFFF), accs = Color(0xFF241E36), ok = Color(0xFF4ADE80),
    oks = Color(0xFF14291F), bad = Color(0xFFFF8A8A), soft = Color(0xFF1D1830), scrim = Color(0x99000000),
    accent = Color(0xFF8B6CE0), accentSoft = Color(0xFF2A2247), onAccent = Color(0xFFFFFFFF),
    coral = Color(0xFFBFA5E8), tintPeach = Color(0xFF251E38), tintMint = Color(0xFF221D36), tintRose = Color(0xFF2A2040),
    scroll = Color(0xFF94A3B8), scrollSoft = Color(0xFF2A3140),
)

/** One weight of a variable font (both fonts carry every weight in one file). */
@OptIn(ExperimentalTextApi::class)
private fun weight(res: Int, w: Int) = Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

/** Headings: Urbanist, 600 to 800. */
val Urbanist = FontFamily(listOf(500, 600, 700, 800).map { weight(R.font.urbanist, it) })

/** Text: Nunito, 400 to 700. */
val Nunito = FontFamily(listOf(400, 500, 600, 700).map { weight(R.font.nunito, it) })

/** Type scale: h1 30, h2 17, body 16, small 14; headings in Urbanist, text in Nunito. Numbers use tabular figures. */
@Immutable
data class Type(
    val h1: TextStyle = TextStyle(fontFamily = Urbanist, fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.01).em),
    val h2: TextStyle = TextStyle(fontFamily = Urbanist, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
    val body: TextStyle = TextStyle(fontFamily = Nunito, fontSize = 16.sp, lineHeight = 24.sp),
    val bodyStrong: TextStyle = TextStyle(fontFamily = Nunito, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
    val small: TextStyle = TextStyle(fontFamily = Nunito, fontSize = 14.sp, lineHeight = 20.sp),
    val label: TextStyle = TextStyle(fontFamily = Nunito, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    val big: TextStyle = TextStyle(fontFamily = Urbanist, fontSize = 76.sp, lineHeight = 72.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.02).em),
) {
    fun tabular(style: TextStyle) = style.copy(fontFeatureSettings = "tnum")
}

private val LocalTokens = staticCompositionLocalOf { LightTokens }
private val LocalType = staticCompositionLocalOf { Type() }

object AppTheme {
    val colors: Tokens
        @Composable @ReadOnlyComposable get() = LocalTokens.current
    val type: Type
        @Composable @ReadOnlyComposable get() = LocalType.current
}

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun AppTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = isDark(mode)
    val t = if (dark) DarkTokens else LightTokens
    // Material components (text selection, ripples) pick up the same ink.
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = t.acc, onPrimary = t.on, background = t.bg, onBackground = t.fg,
        surface = t.bg, onSurface = t.fg, onSurfaceVariant = t.mut, outline = t.bd, error = t.bad,
        // The date and time pickers take their tints from these; keep them in the app's black and white.
        primaryContainer = t.acc, onPrimaryContainer = t.on,
        secondaryContainer = t.accs, onSecondaryContainer = t.fg,
        tertiaryContainer = t.acc, onTertiaryContainer = t.on,
        surfaceVariant = t.accs,
        surfaceContainer = t.bg, surfaceContainerHigh = t.bg, surfaceContainerHighest = t.accs,
    )
    CompositionLocalProvider(LocalTokens provides t, LocalType provides Type()) {
        // Text without its own style (and Material's own widgets) reads in Nunito too.
        MaterialTheme(colorScheme = scheme) {
            androidx.compose.material3.ProvideTextStyle(TextStyle(fontFamily = Nunito), content)
        }
    }
}
