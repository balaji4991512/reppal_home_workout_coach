package com.homeworkoutcoach.app.ui.focus

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.homeworkoutcoach.app.ui.components.CalendarStrip
import com.homeworkoutcoach.app.ui.components.TextLink
import com.homeworkoutcoach.app.ui.components.fadeLiftIn
import com.homeworkoutcoach.app.ui.components.StripDays
import com.homeworkoutcoach.engine.Habits
import java.time.LocalDate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.homeworkoutcoach.app.ui.theme.AppIcons
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.homeworkoutcoach.app.focus.FocusNotifications
import com.homeworkoutcoach.app.ui.Factories
import com.homeworkoutcoach.app.ui.components.Body
import com.homeworkoutcoach.app.ui.components.Chip
import com.homeworkoutcoach.app.ui.components.Chips
import com.homeworkoutcoach.app.ui.components.Field
import com.homeworkoutcoach.app.ui.components.H1
import com.homeworkoutcoach.app.ui.components.H2
import com.homeworkoutcoach.app.ui.components.Hairline
import com.homeworkoutcoach.app.ui.components.Muted
import com.homeworkoutcoach.app.ui.components.Page
import com.homeworkoutcoach.app.ui.components.PrimaryButton
import com.homeworkoutcoach.app.ui.components.Small
import com.homeworkoutcoach.app.ui.habits.HabitFormat
import com.homeworkoutcoach.app.ui.theme.AppTheme
import com.homeworkoutcoach.engine.Focus
import com.homeworkoutcoach.engine.FocusRun

/** The focus timer: choose a length (and a tag and task), start, and watch it count down. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusScreen(vm: FocusViewModel = viewModel(factory = Factories.Focus)) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val finished by vm.finished.collectAsStateWithLifecycle()
    val rest by vm.rest.collectAsStateWithLifecycle()
    val breakOver by vm.breakOver.collectAsStateWithLifecycle()
    val s = ui ?: return
    val c = AppTheme.colors
    val context = LocalContext.current

    // The finished session whose name is being changed.
    var editing by remember { mutableStateOf<SessionRowUi?>(null) }

    // Tell the alarm whether the screen is being looked at, so it knows whether a notification is needed.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> FocusNotifications.screenVisible = true
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> FocusNotifications.screenVisible = false
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        FocusNotifications.screenVisible = lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        onDispose {
            lifecycle.removeObserver(observer)
            FocusNotifications.screenVisible = false
        }
    }

    val running = s.running
    // Keep the screen on while counting down (not while paused).
    val view = LocalView.current
    val counting = running != null && !running.paused
    DisposableEffect(counting) {
        view.keepScreenOn = counting
        onDispose { view.keepScreenOn = false }
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val haptic = LocalHapticFeedback.current
    // The countdown only runs (and only settles the session) while the screen is on show. In the background the alarm
    // does it, so it can tell the user; settling here would cancel the alarm. A paused session stands still.
    LaunchedEffect(running?.run, lifecycle) {
        val r = running ?: return@LaunchedEffect
        now = System.currentTimeMillis()
        if (r.paused) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                if (now >= r.endMillis) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    // On screen there is no notification, so the end is played here.
                    com.homeworkoutcoach.app.reminders.Chime.play(context)
                    vm.settle(r.startMillis)
                    break
                }
                kotlinx.coroutines.delay(250)
            }
        }
    }

    // The break counts down on screen too; at the end it chimes and offers the next session.
    LaunchedEffect(rest, lifecycle) {
        val b = rest?.toBreak() ?: return@LaunchedEffect
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                if (now >= b.endMillis) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    com.homeworkoutcoach.app.reminders.Chime.play(context)
                    vm.breakDone()
                    break
                }
                kotlinx.coroutines.delay(250)
            }
        }
    }

    editing?.let { row ->
        ModalBottomSheet(onDismissRequest = { editing = null }, containerColor = c.bg) {
            var name by remember(row.id) { mutableStateOf(row.tag) }
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                H2("Name this session")
                Small(listOfNotNull(row.whenText, row.lengthText, row.note).joinToString(" · "), Modifier.padding(top = 2.dp, bottom = 10.dp))
                TagPicker(s.tags, name, onWash = false) { name = it }
                PrimaryButton("Save", { vm.retag(row.id, name); editing = null }, Modifier.padding(top = 16.dp))
            }
        }
    }

    Page {
        if (running == null && rest == null) H1("Focus")
        if (running != null) {
            val elapsed = Focus.fraction(running.run, now).toFloat()
            Column(Modifier.padding(top = 4.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    Modifier.clip(RoundedCornerShape(99.dp)).background(c.accentSoft).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(AppIcons.Book, null, Modifier.size(18.dp), tint = c.accent)
                    Text(
                        listOfNotNull("Focus", running.run.tag).joinToString(" · "), color = c.fg,
                        style = AppTheme.type.label, modifier = Modifier.padding(start = 8.dp),
                    )
                }
                // The ring empties as the time goes; the flame sits in the gap at the bottom.
                Box(Modifier.padding(top = 18.dp).size(290.dp, 330.dp), contentAlignment = Alignment.TopCenter) {
                    GapRing(1f - elapsed, Modifier.size(290.dp))
                    Column(Modifier.padding(top = 92.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            Focus.format(Focus.remainingMillis(running.run, now)), color = if (running.paused) c.mut else c.fg,
                            style = AppTheme.type.tabular(AppTheme.type.big.copy(fontSize = 58.sp, lineHeight = 62.sp)),
                        )
                        Text(
                            if (running.paused) "Paused" else "of ${Focus.format(running.run.plannedMinutes * 60_000L)}",
                            color = c.mut, style = AppTheme.type.body.copy(fontSize = 20.sp),
                        )
                    }
                    com.homeworkoutcoach.app.ui.components.MascotScene(if (running.paused) 160.dp else 124.dp, Modifier.align(Alignment.BottomCenter), if (running.paused) com.homeworkoutcoach.app.ui.components.Pose.IDLE else com.homeworkoutcoach.app.ui.components.Pose.FOCUS)
                }
                Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (running.paused) {
                        PillButton("Resume", AppIcons.Play, filled = true, Modifier.weight(1f), vm::resume)
                    } else {
                        PillButton("Pause", AppIcons.Pause, filled = false, Modifier.weight(1f), vm::pause)
                    }
                    PillButton("End", AppIcons.Stop, filled = null, Modifier.weight(1f), vm::stop)
                }
                Column(
                    Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.accentSoft).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(if (running.paused) "The clock waits for you" else "Keep going!", color = c.fg, style = AppTheme.type.bodyStrong)
                    Small(if (running.paused) "Paused time doesn't count." else "You're building a stronger you. 💜")
                }
            }
        } else if (rest != null) {
            val b = rest!!.toBreak()
            val left = Focus.breakLeftMillis(b, now)
            var done by rememberSaveable { mutableStateOf(setOf<Int>()) }
            Column(Modifier.padding(top = 4.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(AppIcons.CupSteam, null, Modifier.size(64.dp), tint = c.accent)
                Text("Break Time", color = c.fg, style = AppTheme.type.h1, modifier = Modifier.padding(top = 6.dp))
                Text(
                    Focus.format(left), color = c.fg,
                    style = AppTheme.type.tabular(AppTheme.type.big.copy(fontSize = 52.sp, lineHeight = 56.sp)),
                )
                Text("Time to rest and reset.", color = c.fg, style = AppTheme.type.body)
                com.homeworkoutcoach.app.ui.components.MascotScene(180.dp, Modifier.padding(top = 10.dp), com.homeworkoutcoach.app.ui.components.Pose.SLEEP)
                Column(Modifier.padding(top = 8.dp).fillMaxWidth().padding(horizontal = 8.dp)) {
                    listOf("Hydrate", "Stretch a little", "Look away from the screen").forEachIndexed { i, step ->
                        val ticked = i in done
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .clickable(role = Role.Checkbox) { done = if (ticked) done - i else done + i }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                Modifier.size(24.dp).clip(CircleShape).background(if (ticked) c.accent else c.soft)
                                    .border(androidx.compose.foundation.BorderStroke(2.dp, if (ticked) c.accent else c.fg.copy(alpha = 0.6f)), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { if (ticked) Icon(AppIcons.Check, null, Modifier.size(14.dp), tint = c.onAccent) }
                            Text(step, color = c.fg, style = AppTheme.type.body)
                        }
                    }
                }
                // Starts the next session (same length and tag) now; the break ends with it.
                AccentButton("Resume in ${Focus.format(left)}", { vm.start(b.nextMinutes, null, b.nextTag) }, Modifier.padding(top = 14.dp))
                Text(
                    "Skip the break", color = c.mut, style = AppTheme.type.small,
                    modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = vm::skipBreak).padding(8.dp),
                )
            }
        } else {
            breakOver?.let { b ->
                Column(
                    Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.accentSoft).padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Body("Break over. Ready for the next one?", strong = true, modifier = Modifier.weight(1f))
                        Chip("Later", false, vm::dismissBreakOver, small = true)
                    }
                    AccentButton(
                        "Start ${b.nextMinutes} ${if (b.nextMinutes == 1) "minute" else "minutes"}" + (b.nextTag?.let { " of $it" } ?: ""),
                        { vm.start(b.nextMinutes, null, b.nextTag) }, Modifier.padding(top = 12.dp), icon = AppIcons.Timer,
                    )
                }
            }
            finished?.let { f ->
                Row(
                    Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.tintMint).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                        com.homeworkoutcoach.app.ui.components.MascotScene(72.dp, pose = com.homeworkoutcoach.app.ui.components.Pose.SUCCESS)
                    }
                    Column(Modifier.weight(1f)) {
                        Body(if (f.completed) "Session finished" else "Session ended", strong = true)
                        Small(
                            listOfNotNull(f.taskTitle, "${f.actualMinutes} ${if (f.actualMinutes == 1) "minute" else "minutes"}")
                                .joinToString(" · "),
                            color = c.fg,
                        )
                    }
                    Chip("Done", false, vm::dismissFinished, small = true)
                }
            }

            FocusStartCard(s, vm, Modifier.padding(top = 12.dp))

            Row(Modifier.padding(top = 14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("TODAY", s.todayValue, s.todayNote, c.tintMint, Modifier.weight(1f))
                StatCard("THIS WEEK", s.weekValue, null, c.tintPeach, Modifier.weight(1f))
            }

            val today = LocalDate.now()
            CalendarStrip(
                date = s.date,
                days = StripDays.week(s.date, today, s.badges, lastSelectable = today),
                onSelect = vm::select, onPreviousWeek = vm::previousWeek, onNextWeek = vm::nextWeek,
                canGoNext = Habits.weekStart(s.date).plusWeeks(1) <= today,
                modifier = Modifier.padding(top = 30.dp),
                eyebrow = "History",
            )
            Row(Modifier.padding(top = 18.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(s.title, Modifier.weight(1f), color = c.fg, style = AppTheme.type.h2.copy(fontSize = 20.sp))
                if (!s.isToday) Chip("Back to today", false, vm::goToToday, small = true)
            }
            if (s.sessions.isEmpty()) {
                Small(if (s.isToday) "No sessions yet today." else "No sessions on this day.", Modifier.padding(top = 4.dp))
            }
            val tints = listOf(c.tintMint, c.tintPeach, c.tintRose, c.accentSoft)
            s.sessions.forEachIndexed { i, r ->
                Row(
                    Modifier.fadeLiftIn(i * 60).padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.soft).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(tints[i % tints.size]), contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Timer, null, Modifier.size(20.dp), tint = c.fg)
                    }
                    Column(Modifier.weight(1f)) {
                        Body(listOfNotNull(r.tag, r.lengthText).joinToString(" · "), strong = true)
                        Small(listOfNotNull(r.whenText, r.note).joinToString(" · "))
                    }
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Edit session") { editing = r },
                        contentAlignment = Alignment.Center,
                    ) { Icon(AppIcons.Pen, "Edit session", Modifier.size(20.dp), tint = c.mut) }
                }
            }
        }
    }
}


/**
 * Setting up a focus session: how long, on what (the three most used tags, then More for the rest), a planner task if
 * there are any, and Start. The same card on the Focus page and the Build tab. [dial] shows the big minutes ring.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FocusStartCard(s: FocusUi, vm: FocusViewModel, modifier: Modifier = Modifier, dial: Boolean = true, onStarted: () -> Unit = {}) {
    val c = AppTheme.colors
    val context = LocalContext.current
    // What is being set up for the next session.
    var minutes by rememberSaveable { mutableStateOf(25) }
    var custom by rememberSaveable { mutableStateOf(false) }
    var customText by rememberSaveable { mutableStateOf("") }
    var task by rememberSaveable { mutableStateOf<String?>(null) }
    var tag by rememberSaveable { mutableStateOf<String?>(null) }
    // A session counts as building only under an area's name, so it starts on the area used last (Study at first).
    var tagChosen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!tagChosen) {
            tag = s.tags.firstOrNull { FocusAreas.counts(it) } ?: "Study"
            tagChosen = true
        }
    }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    // The sheet open for choosing a tag or a planner task, if any.
    var picking by rememberSaveable { mutableStateOf<Picking?>(null) }

    fun begin() = vm.start(minutes, task, tag, onStarted)
    // Android 13 and up asks before a notification can show. The timer starts either way.
    val askForNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { begin() }
    fun startTimer() {
        val length = if (custom) customText.trim().toIntOrNull() else minutes
        problem = Focus.problem(length)
        if (problem != null) return
        minutes = length!!
        val needsAsk = Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsAsk) askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) else begin()
    }


    picking?.let { which ->
        ModalBottomSheet(onDismissRequest = { picking = null }, containerColor = c.bg) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                when (which) {
                    Picking.TAG -> {
                        H2("Focusing on")
                        Small("Name what the time goes on. A habit linked to it counts these minutes.", Modifier.padding(top = 2.dp, bottom = 12.dp))
                        TagPicker(s.tags, tag, onWash = false) { tag = it; picking = null }
                    }
                    Picking.TASK -> {
                        H2("Planner task")
                        Small("Work on one of today’s tasks.", Modifier.padding(top = 2.dp, bottom = 12.dp))
                        TaskChips(s.taskChoices, task) { task = if (task == it) null else it; picking = null }
                    }
                }
            }
        }
    }


    Hero(modifier) {
        val shown = if (custom) customText.toIntOrNull() ?: 0 else minutes
        if (dial) {
            val fill by animateFloatAsState((shown / 60f).coerceIn(0.08f, 1f), label = "dial")
            Dial(fill, 168.dp, 12.dp, Modifier.padding(bottom = 16.dp)) {
                Text(
                    if (shown > 0) "$shown" else "–", color = c.fg,
                    style = AppTheme.type.tabular(AppTheme.type.big.copy(fontSize = 52.sp, lineHeight = 56.sp)),
                )
                Small("minutes", color = c.mut)
            }
        } else {
            Text("How long", Modifier.fillMaxWidth().padding(bottom = 8.dp), color = c.mut, style = AppTheme.type.small)
        }
        DurationChips(
            presets = s.presets, minutes = minutes, custom = custom,
            onPreset = { custom = false; minutes = it; problem = null },
            onOther = { custom = true; problem = null },
            unit = if (dial) "" else "m",
        )
        if (custom) {
            Field(
                customText, { customText = it.filter(Char::isDigit).take(3); problem = null }, "Minutes, 1 to 180",
                label = "Minutes", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        // The three most used tags in a row (the chosen one takes the last place if it is not among them), then More.
        Text("Focusing on", Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp), color = c.mut, style = AppTheme.type.small)
        val quick = s.topTags.let { top -> if (tag == null || top.any { Focus.sameTag(it, tag) }) top else top.dropLast(1) + tag!! }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            quick.forEach { t ->
                val on = Focus.sameTag(tag, t)
                ColorChip(t, on, Modifier.weight(1f)) { tag = if (on) null else t }
            }
            ColorChip("More", false, Modifier.weight(1f)) { picking = Picking.TAG }
        }
        if (s.taskChoices.isNotEmpty()) ChoiceRow("Planner task", task, Modifier.padding(top = 10.dp)) { picking = Picking.TASK }
        if (!FocusAreas.counts(tag)) {
            Text(
                "This won't count as building. Choose Study, Work or Fit to earn scroll time.",
                Modifier.padding(top = 8.dp), color = c.mut, style = AppTheme.type.small,
            )
        }
        problem?.let { Text(it, Modifier.padding(top = 10.dp), color = c.bad, style = AppTheme.type.small) }
        val length = if (custom) customText.toIntOrNull() else minutes
        AccentButton(
            if (length == null || length <= 0) "Start" else "Start $length min" + (tag?.let { " of $it" } ?: ""),
            ::startTimer, Modifier.padding(top = 16.dp),
        )
    }
}

private enum class Picking { TAG, TASK }

/** One line on the wash: what it is, what is chosen (or "Optional"), and a chevron; tapping opens the choices. */
@Composable
private fun ChoiceRow(label: String, value: String?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).background(c.bg.copy(alpha = 0.8f))
            .clickable(role = Role.Button, onClickLabel = "Choose", onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = c.mut, style = AppTheme.type.small)
        Text(
            value ?: "Optional", Modifier.weight(1f).padding(start = 12.dp), color = if (value != null) c.accent else c.mut,
            style = AppTheme.type.label.copy(fontWeight = if (value != null) FontWeight.SemiBold else FontWeight.Normal),
            textAlign = TextAlign.End, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        Icon(AppIcons.ChevronRight, null, Modifier.padding(start = 6.dp).size(18.dp), tint = c.mut)
    }
}

/** A rounded card with a soft lavender-to-peach wash, holding the dial and its controls. */
@Composable
private fun Hero(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = AppTheme.colors
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(c.accentSoft, c.tintPeach), start = Offset.Zero, end = Offset(900f, 1400f)))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** A ring that fills from the top by [fraction], in a sweep from indigo to coral, with [content] in the middle. */
@Composable
private fun Dial(fraction: Float, size: Dp, stroke: Dp, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = AppTheme.colors
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = stroke.toPx()
            val topLeft = Offset(w / 2, w / 2)
            val arc = Size(this.size.width - w, this.size.height - w)
            drawArc(c.accentSoft, 0f, 360f, false, topLeft, arc, style = Stroke(w))
            if (fraction > 0f) {
                val sweep = Brush.linearGradient(listOf(c.accent, c.coral), start = Offset.Zero, end = Offset(this.size.width, this.size.height))
                drawArc(sweep, -90f, 360f * fraction.coerceIn(0f, 1f), false, topLeft, arc, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}

@Composable
private fun Pill(text: String) {
    val c = AppTheme.colors
    Text(
        text, Modifier.clip(RoundedCornerShape(99.dp)).background(c.accentSoft).padding(horizontal = 14.dp, vertical = 6.dp),
        color = c.fg, style = AppTheme.type.small.copy(fontWeight = FontWeight.Medium),
    )
}

/** The lengths in one row of equal chips (the dial already says "minutes"), then "Other". */
@Composable
private fun DurationChips(presets: List<Int>, minutes: Int, custom: Boolean, onPreset: (Int) -> Unit, onOther: () -> Unit, modifier: Modifier = Modifier, unit: String = "") {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        presets.forEach { m -> ColorChip("$m$unit", !custom && minutes == m, Modifier.weight(1f), label = "$m minutes") { onPreset(m) } }
        ColorChip("Other", custom, Modifier.weight(1.4f), onClick = onOther)
    }
}

/**
 * The names a session can be tagged with, and "+ New" to type one that is not there. Tapping the chosen one again clears
 * it. A name just typed shows as chosen even before any session uses it. [onWash] is for the tinted start card;
 * otherwise the chips are the plain ones.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagPicker(tags: List<String>, selected: String?, onWash: Boolean, onPick: (String?) -> Unit) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var typed by rememberSaveable { mutableStateOf("") }
    val shown = if (selected != null && tags.none { Focus.sameTag(it, selected) }) listOf(selected) + tags else tags
    fun add() {
        val name = Focus.tagFor(typed, shown) ?: return
        onPick(name)
        typed = ""
        adding = false
    }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEach { t ->
            val on = Focus.sameTag(selected, t)
            TagChip(t, on, onWash) { onPick(if (on) null else t) }
        }
        TagChip("+ New", adding, onWash) { adding = !adding }
    }
    if (adding) {
        Field(
            typed, { typed = it.take(Focus.MAX_TAG) }, "A new name, like Piano", Modifier.padding(top = 10.dp), label = "New name",
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add() }),
        )
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TagChip("Add", Focus.cleanTag(typed) != null, onWash) { add() }
            TagChip("Cancel", false, onWash) { adding = false; typed = "" }
        }
    }
}

@Composable
private fun TagChip(text: String, selected: Boolean, onWash: Boolean, onClick: () -> Unit) {
    if (onWash) ColorChip(text, selected, small = true, onClick = onClick) else Chip(text, selected, onClick, small = true)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskChips(choices: List<String>, selected: String?, onPick: (String) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { t -> Chip(t, selected == t, { onPick(t) }, small = true) }
    }
}

/** Selected is filled indigo; the rest are white on the wash. [label] is what a screen reader says, if not [text]. */
@Composable
private fun ColorChip(text: String, selected: Boolean, modifier: Modifier = Modifier, small: Boolean = false, label: String? = null, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(99.dp)
    Box(
        modifier.heightIn(min = if (small) 38.dp else 44.dp).clip(shape)
            .background(if (selected) c.accent else c.bg.copy(alpha = 0.8f))
            .selectable(selected = selected, role = Role.Button, onClick = onClick)
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
            .padding(horizontal = if (small) 14.dp else 4.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, color = if (selected) c.onAccent else c.fg, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            style = AppTheme.type.label.copy(fontSize = if (small) 14.sp else 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
        )
    }
}

@Composable
private fun AccentButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector = AppIcons.Timer) {
    val c = AppTheme.colors
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp)).background(c.accent)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = c.onAccent)
        Text(text, Modifier.padding(start = 10.dp), color = c.onAccent, style = AppTheme.type.bodyStrong)
    }
}

@Composable
private fun SoftButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Box(
        modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(99.dp)).background(c.accentSoft)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = c.accent, style = AppTheme.type.bodyStrong) }
}

@Composable
private fun StatCard(label: String, value: String, note: String?, tint: Color, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(tint).padding(16.dp)) {
        Text(label, color = c.mut, style = AppTheme.type.small.copy(fontSize = 11.sp, letterSpacing = 0.06.em))
        Text(value, Modifier.padding(top = 4.dp), color = c.fg, style = AppTheme.type.tabular(AppTheme.type.h2.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)))
        Small(note ?: " ", color = c.mut)
    }
}

/** Which focus tags count as building: those naming an area (Study, Work, Fit). */
internal object FocusAreas {
    fun counts(tag: String?): Boolean =
        tag != null && com.homeworkoutcoach.engine.BuildScroll.starterAreas.any { it.name.equals(tag.trim(), ignoreCase = true) }
}

/** The focus ring with an opening at the bottom for the flame: lavender track, violet for the time left. */
@Composable
private fun GapRing(left: Float, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    androidx.compose.foundation.Canvas(modifier) {
        val stroke = 18.dp.toPx()
        val inset = stroke / 2
        val arc = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
        val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
        drawArc(c.accentSoft, 125f, 290f, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
        drawArc(
            Brush.sweepGradient(listOf(c.coral, c.accent, c.accent, c.coral)), 125f, 290f * left.coerceIn(0f, 1f), false, topLeft, arc,
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

/** A focus control: white with a border (Pause), filled violet (Resume), or lavender (End: [filled] null). */
@Composable
private fun PillButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, filled: Boolean?, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    val bg = when (filled) { true -> c.accent; false -> c.soft; null -> c.accentSoft }
    val fg = if (filled == true) c.onAccent else c.fg
    Row(
        modifier.heightIn(min = 54.dp).clip(RoundedCornerShape(99.dp)).background(bg)
            .then(if (filled == false) Modifier.border(androidx.compose.foundation.BorderStroke(1.dp, c.bd), RoundedCornerShape(99.dp)) else Modifier)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = if (filled == null) c.accent else fg)
        Text(text, color = fg, style = AppTheme.type.bodyStrong, modifier = Modifier.padding(start = 10.dp))
    }
}
