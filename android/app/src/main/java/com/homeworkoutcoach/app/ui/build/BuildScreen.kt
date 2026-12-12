package com.homeworkoutcoach.app.ui.build

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.homeworkoutcoach.app.build.GateActivity
import com.homeworkoutcoach.app.ui.Factories
import com.homeworkoutcoach.app.ui.components.AccentButton
import com.homeworkoutcoach.app.ui.components.H1
import com.homeworkoutcoach.app.ui.components.Page
import com.homeworkoutcoach.app.ui.components.ProgressRing
import com.homeworkoutcoach.app.ui.components.Small
import com.homeworkoutcoach.app.ui.theme.AppIcons
import com.homeworkoutcoach.app.ui.theme.AppTheme
import com.homeworkoutcoach.app.ui.today.TodayViewModel
import com.homeworkoutcoach.app.ui.today.WorkoutCardUi
import com.homeworkoutcoach.engine.BuildScroll

/**
 * The Build tab: only what earns scroll time. Today's building in a ring, a focus session started in one tap (length
 * and area right here), today's workout, and quick chips to add time done away from Wick.
 */
@Composable
fun BuildScreen(
    onFocusStarted: () -> Unit,
    onWorkout: () -> Unit,
    onSetup: () -> Unit,
    onBuilding: () -> Unit,
    vm: BuildViewModel = viewModel(factory = Factories.Build),
    today: TodayViewModel = viewModel(factory = Factories.Today),
) {
    val c = AppTheme.colors
    val ui by vm.ui.collectAsStateWithLifecycle()
    val day by today.ui.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose {}
    }
    var minutes by rememberSaveable { mutableIntStateOf(25) }
    var area by rememberSaveable { mutableStateOf("study") }
    val areaName = BuildScroll.starterAreas.firstOrNull { it.id == area }?.name ?: "Study"

    Page {
        H1("Build")
        Small("Everything here earns your scroll time.")

        // Today's building, in a ring that fills with building's share of the day (over half is winning).
        ui?.summary?.let { s ->
            val share = if (s.builtMinutes + s.scrollMinutes == 0) 0f else s.builtMinutes.toFloat() / (s.builtMinutes + s.scrollMinutes)
            Column(
                Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(c.soft).padding(vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ProgressRing(share, size = 190.dp, stroke = 14.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Flame(28.dp)
                        Text(GateActivity.minutes(s.builtMinutes), color = c.fg, style = AppTheme.type.h1.copy(fontSize = 34.sp, lineHeight = 38.sp))
                        Small("built today")
                    }
                }
                Text(
                    when {
                        s.won -> "You're ahead! Keep building to win the day."
                        s.builtMinutes == 0 -> "Start building to light today's flame."
                        else -> "Build ${s.scrollMinutes - s.builtMinutes + 1} more minutes to win the day."
                    },
                    color = c.fg, style = AppTheme.type.body, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 14.dp, start = 20.dp, end = 20.dp),
                )
            }
        }

        // A focus session in one tap: how long, on what, Start.
        Section("Start a focus session")
        Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 25, 45, 60).forEach { m -> Pill("${m}m", minutes == m, Modifier.weight(1f)) { minutes = m } }
        }
        Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BuildScroll.starterAreas.forEach { a -> Pill(a.name, area == a.id, Modifier.weight(1f)) { area = a.id } }
        }
        AccentButton("Start $minutes min of $areaName", { vm.startFocus(minutes, areaName, onFocusStarted) }, Modifier.padding(top = 12.dp), icon = AppIcons.Play)

        // Today's workout.
        Section("Today's workout")
        day?.workout?.let { w -> WorkoutCard(w, onWorkout, onSetup) }

        // Time built away from Wick, in a tap.
        Section("Add time")
        Small("A class, a run, practice away from Wick. Counts as $areaName.")
        Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 30, 60).forEach { m -> Pill("+${m}m", false, Modifier.weight(1f)) { vm.addTime(area, m, 0) } }
        }
        Text(
            "See or change today's building ›", color = c.accent, style = AppTheme.type.small,
            modifier = Modifier.padding(top = 12.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onBuilding).padding(vertical = 6.dp),
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(title, color = AppTheme.colors.fg, style = AppTheme.type.h2, modifier = Modifier.padding(top = 24.dp))
}

/** A rounded choice: violet when chosen, soft lavender otherwise. */
@Composable
private fun Pill(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    Text(
        text, color = if (selected) c.onAccent else c.fg, style = AppTheme.type.label, textAlign = TextAlign.Center,
        modifier = modifier.clip(RoundedCornerShape(99.dp)).background(if (selected) c.accent else c.accentSoft)
            .clickable(role = Role.Button, onClick = onClick).padding(vertical = 11.dp),
    )
}

@Composable
private fun WorkoutCard(w: WorkoutCardUi, onStart: () -> Unit, onSetup: () -> Unit) {
    val c = AppTheme.colors
    val (title, detail, action) = when (w) {
        WorkoutCardUi.NoPlan -> Triple("No workout plan yet", "Tell Wick your equipment and it plans your week.", onSetup)
        is WorkoutCardUi.Next -> Triple(w.title, w.detail, if (w.canStart) onStart else null)
        is WorkoutCardUi.Done -> Triple("Workout done", w.title, null)
        is WorkoutCardUi.Rest -> Triple("Rest day", if (w.nextDay.isEmpty()) w.nextTitle else "Next up: ${w.nextTitle} on ${w.nextDay}", null)
    }
    Row(
        Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.soft)
            .then(if (action != null) Modifier.clickable(role = Role.Button, onClick = action) else Modifier).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(if (w is WorkoutCardUi.Done) AppIcons.Check else AppIcons.Dumbbell, null, Modifier.size(26.dp), tint = if (w is WorkoutCardUi.Done) c.ok else c.accent)
        Column(Modifier.weight(1f)) {
            Text(title, color = c.fg, style = AppTheme.type.bodyStrong)
            Small(detail)
        }
        if (action != null) {
            Icon(AppIcons.Play, "Start", Modifier.size(36.dp).clip(RoundedCornerShape(99.dp)).background(c.accent).padding(9.dp), tint = c.onAccent)
        }
    }
}

/** Wick's flame: a soft violet drop with a lighter core. */
@Composable
fun Flame(size: Dp, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        fun drop(scale: Float, dy: Float) = Path().apply {
            val cx = w / 2
            val top = h * (1 - scale) + dy
            val bottom = h * 0.98f
            val half = w * 0.36f * scale
            moveTo(cx, top)
            cubicTo(cx + half * 0.4f, top + (bottom - top) * 0.3f, cx + half * 1.3f, top + (bottom - top) * 0.55f, cx + half, top + (bottom - top) * 0.8f)
            cubicTo(cx + half * 0.7f, bottom, cx - half * 0.7f, bottom, cx - half, top + (bottom - top) * 0.8f)
            cubicTo(cx - half * 1.3f, top + (bottom - top) * 0.55f, cx - half * 0.4f, top + (bottom - top) * 0.3f, cx, top)
            close()
        }
        drawPath(drop(1f, 0f), Brush.verticalGradient(listOf(c.coral, c.accent), startY = 0f, endY = h))
        drawPath(drop(0.55f, 0f), Brush.verticalGradient(listOf(c.accentSoft, c.coral), startY = h * 0.4f, endY = h), alpha = 0.9f)
        drawCircle(c.soft.copy(alpha = 0.6f), radius = w * 0.07f, center = Offset(w * 0.5f, h * 0.8f))
    }
}
