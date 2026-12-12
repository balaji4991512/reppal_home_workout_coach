package com.homeworkoutcoach.app.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.homeworkoutcoach.app.ui.components.ProgressRing
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.homeworkoutcoach.app.ui.Factories
import com.homeworkoutcoach.app.ui.components.Body
import com.homeworkoutcoach.app.ui.components.Chip
import com.homeworkoutcoach.app.ui.components.H1
import com.homeworkoutcoach.app.ui.components.H2
import com.homeworkoutcoach.app.ui.components.Hairline
import com.homeworkoutcoach.app.ui.components.Muted
import com.homeworkoutcoach.app.ui.components.Page
import com.homeworkoutcoach.app.ui.components.PrimaryButton
import com.homeworkoutcoach.app.ui.components.Small
import com.homeworkoutcoach.app.ui.components.TextLink
import com.homeworkoutcoach.app.ui.habits.HabitRow
import com.homeworkoutcoach.app.ui.habits.TickHint
import com.homeworkoutcoach.app.ui.components.fadeLiftIn
import com.homeworkoutcoach.app.ui.planner.CarriedOverCard
import com.homeworkoutcoach.app.ui.planner.TaskCard
import com.homeworkoutcoach.app.ui.routines.RoutineRowUi
import com.homeworkoutcoach.app.ui.theme.AppIcons
import com.homeworkoutcoach.app.ui.theme.AppTheme
import com.homeworkoutcoach.engine.HabitKind

/**
 * Home: one screen, no scrolling needed. The date and greeting, then the day's building against scrolling, the streaks
 * and the ways to build (see BuildSection). What is due today lives on the Plan tab ([DueToday]).
 */
@Composable
fun TodayScreen(
    onStartWorkout: () -> Unit,
    onFocus: () -> Unit,
    vm: TodayViewModel = viewModel(factory = Factories.Today),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val s = ui ?: return
    Page {
        Small(s.date)
        H1(s.greeting, Modifier.padding(top = 4.dp))
        com.homeworkoutcoach.app.ui.build.BuildSection(onFocus = onFocus, onWorkout = onStartWorkout)
    }
}

/** What is due today, at the top of Plan: the workout, the habits due, the tasks and the journal. Nothing is flagged red. */
@Composable
fun ColumnScope.DueToday(
    onStartWorkout: () -> Unit,
    onSetup: () -> Unit,
    onOpenHabit: (String) -> Unit,
    onHabits: () -> Unit,
    onAddHabit: () -> Unit,
    onOpenTask: (String) -> Unit,
    onPlanner: () -> Unit,
    onJournal: () -> Unit,
    vm: TodayViewModel = viewModel(factory = Factories.Today),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val s = ui ?: return
    val c = AppTheme.colors
    // The habit whose amount box is open.
    var open by rememberSaveable { mutableStateOf<String?>(null) }

    // One card, one row per thing due: tap the circle to tick it, the row to open it.
    H2("Due today", top = 20.dp)
    Column(
        Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.soft)
            .border(androidx.compose.foundation.BorderStroke(1.dp, c.bd), RoundedCornerShape(22.dp)).padding(vertical = 6.dp),
    ) {
        when (val w = s.workout) {
            is WorkoutCardUi.Next -> DueRow("Workout: ${w.title}", w.detail, false, onTick = null, onOpen = onStartWorkout)
            is WorkoutCardUi.Done -> DueRow("Workout: ${w.title}", "Done", true, onTick = null, onOpen = {})
            is WorkoutCardUi.Rest -> DueRow("Rest day", if (w.nextDay.isEmpty()) w.nextTitle else "Next: ${w.nextTitle} on ${w.nextDay}", true, onTick = null, onOpen = {})
            WorkoutCardUi.NoPlan -> DueRow("Set up your workout plan", null, false, onTick = null, onOpen = onSetup)
        }
        s.habits.forEach { row ->
            DueRow(
                row.name, row.progress, row.done,
                onTick = if (row.kind == HabitKind.DONE) ({ vm.recordHabit(row, if (row.done) 0 else 1) }) else null,
                onOpen = { onOpenHabit(row.id) },
            )
        }
        (s.tasks.tasks + s.tasks.carriedOver).forEach { t ->
            key(t.id) {
                DueRow(t.title, t.time ?: t.dayLabel, t.done, onTick = { vm.toggleTask(t.id) }, onOpen = { onOpenTask(t.id) })
            }
        }
        DueRow(
            if (s.journalWritten) "Journal written" else "Journal: two lines", if (s.journalWritten) null else "One win, one thing to do better",
            s.journalWritten, onTick = null, onOpen = onJournal,
        )
        if (!s.hasHabits) {
            Text(
                "+ Add a habit", color = c.accent, style = AppTheme.type.label,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp).clickable(role = Role.Button, onClick = onAddHabit),
            )
        }
    }
    H2("Your plans", top = 28.dp)
}

/** How far today is: a ring with the count, the percentage, and a gentle line. */
@Composable
private fun ProgressCard(done: Int, total: Int) {
    val c = AppTheme.colors
    val percent = done * 100 / total
    Row(
        Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.soft).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ProgressRing(done.toFloat() / total) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = c.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)) { append("$done") }
                        withStyle(SpanStyle(color = c.mut, fontSize = 15.sp)) { append("/$total") }
                    },
                )
                Text("DONE", color = c.mut, style = AppTheme.type.small.copy(fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 0.08.em))
            }
        }
        Column(Modifier.weight(1f)) {
            if (done == total) {
                Text("All done.", color = c.fg, style = AppTheme.type.h2.copy(fontSize = 20.sp))
                Small("Nothing left for today.", Modifier.padding(top = 2.dp))
            } else {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = c.accent)) { append("$percent%") }
                        append(" there.")
                    },
                    color = c.fg, style = AppTheme.type.h2.copy(fontSize = 20.sp),
                )
                Small("${total - done} more to go today.", Modifier.padding(top = 2.dp))
            }
        }
    }
}

/** A section heading with an optional link to the full screen. */
@Composable
private fun Section(title: String, link: String?, onLink: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 28.dp), verticalAlignment = Alignment.CenterVertically) {
        H2(title, Modifier.weight(1f), top = 0.dp)
        if (link != null) TextLink(link, onLink)
    }
}

@Composable
private fun WorkoutCard(card: WorkoutCardUi, onStart: () -> Unit, onSetup: () -> Unit) {
    val c = AppTheme.colors
    Column(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.soft).padding(16.dp)) {
        when (card) {
            WorkoutCardUi.NoPlan -> {
                Body("No workout plan yet", strong = true)
                Small("Tell me what equipment you have and I will plan your week.")
                PrimaryButton("Set up my plan", onSetup)
            }
            is WorkoutCardUi.Next -> {
                Body(card.title, strong = true)
                Small(card.detail)
                Small(card.week)
                if (card.canStart) PrimaryButton("Start workout", onStart) else Small("Nothing in your equipment covers this day.", Modifier.padding(top = 8.dp))
            }
            is WorkoutCardUi.Done -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(AppIcons.Check, null, Modifier.size(22.dp), tint = c.ok)
                Column {
                    Body("Workout done", strong = true)
                    Small(card.title)
                }
            }
            is WorkoutCardUi.Rest -> {
                Body("Rest day", strong = true)
                Small(if (card.nextDay.isEmpty()) card.nextTitle else "Next up: ${card.nextTitle} on ${card.nextDay}")
            }
        }
    }
}

/** A line of the due list: a circle (ticked when done; tappable when [onTick] is given), the name, a short note. */
@Composable
private fun DueRow(title: String, note: String?, done: Boolean, onTick: (() -> Unit)?, onOpen: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(26.dp).clip(CircleShape).background(if (done) c.ok else c.soft)
                .border(androidx.compose.foundation.BorderStroke(2.dp, if (done) c.ok else c.mut.copy(alpha = 0.5f)), CircleShape)
                .then(if (onTick != null) Modifier.clickable(role = Role.Checkbox, onClick = onTick) else Modifier),
            contentAlignment = Alignment.Center,
        ) { if (done) Icon(AppIcons.Check, null, Modifier.size(16.dp), tint = c.soft) }
        Column(Modifier.weight(1f)) {
            Text(title, color = c.fg, style = AppTheme.type.body)
            note?.let { Text(it, color = c.mut, style = AppTheme.type.small) }
        }
    }
}
