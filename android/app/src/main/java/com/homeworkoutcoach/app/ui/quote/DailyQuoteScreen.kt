package com.homeworkoutcoach.app.ui.quote

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homeworkoutcoach.app.ui.components.AccentButton
import com.homeworkoutcoach.app.ui.theme.AppTheme
import com.homeworkoutcoach.engine.DailyQuote
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * The first open of each day: one line to start with, and a plan for the day ("Study 30 minutes at 7 pm"). A plan that
 * says what, when and where is far more likely to happen than a vague wish. (A short video may take the line's place.)
 */
@Composable
fun DailyQuoteScreen(today: LocalDate, onDone: (String?) -> Unit) {
    val c = AppTheme.colors
    var plan by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.linearGradient(listOf(c.accentSoft, c.tintPeach), start = Offset.Zero, end = Offset(1200f, 2400f)))
            .safeDrawingPadding().imePadding().padding(horizontal = 28.dp, vertical = 32.dp),
    ) {
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) {
            Text(
                today.format(DateTimeFormatter.ofPattern("EEEE d MMMM")),
                color = c.mut, style = AppTheme.type.small, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            )
            Text("🔥", fontSize = 44.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            Text(
                DailyQuote.forDay(today), color = c.fg, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                style = AppTheme.type.h1.copy(fontSize = 32.sp, lineHeight = 40.sp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("My plan for today", color = c.fg, style = AppTheme.type.bodyStrong)
            com.homeworkoutcoach.app.ui.components.Field(
                plan, { plan = it.take(com.homeworkoutcoach.app.plan.PLAN_MAX) }, "What, when, where: study 30 min at 7 pm at my desk",
            )
            AccentButton(if (plan.isBlank()) "Let's build" else "Save plan and start", { onDone(plan) })
        }
    }
}
