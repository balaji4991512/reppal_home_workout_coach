package com.homeworkoutcoach.app.ui.build

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.homeworkoutcoach.app.build.BuildSummary
import com.homeworkoutcoach.app.build.GateActivity
import com.homeworkoutcoach.app.build.ScrollGuard
import com.homeworkoutcoach.app.ui.Factories
import com.homeworkoutcoach.app.ui.components.AccentButton
import com.homeworkoutcoach.app.ui.components.Chip
import com.homeworkoutcoach.app.ui.components.H2
import com.homeworkoutcoach.app.ui.components.PrimaryButton
import com.homeworkoutcoach.app.ui.components.Small
import com.homeworkoutcoach.app.ui.theme.AppIcons
import com.homeworkoutcoach.app.ui.theme.AppTheme
import com.homeworkoutcoach.engine.AreaRule
import com.homeworkoutcoach.engine.BuildScroll
import kotlinx.coroutines.delay

/**
 * The top of Today: the main streak (days building more than scrolling), today's build against scroll, the scroll time
 * left, each area's streak, and ways to build. Until it is set up, the three setup steps instead of the numbers.
 */
@Composable
fun BuildSection(onFocus: () -> Unit, onWorkout: () -> Unit, vm: BuildViewModel = viewModel(factory = Factories.Build)) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    // Permissions are granted in Android settings, so look again on coming back; and keep the clock moving.
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose {}
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            vm.refresh()
        }
    }
    val u = ui ?: return
    var picking by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var log by remember { mutableStateOf(false) }

    var editingPlan by remember { mutableStateOf(false) }
    PlanLine(u.plan) { editingPlan = true }
    StreakCard(u.summary, onBuilt = { vm.loadItems(); log = true })
    if (!u.setUp) SetupCard(u, onPick = { picking = true })
    if (u.setUp && u.guardStuck) GuardStuck()
    AreaRow(u.summary)
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AccentButton("Focus", onFocus, Modifier.weight(1f), icon = AppIcons.Timer)
        AccentButton("Workout", onWorkout, Modifier.weight(1f), icon = AppIcons.Dumbbell)
    }
    PrimaryButton("+ Add time built away from Wick", { adding = true }, alt = true)
    if (u.setUp) {
        Text(
            "Scroll apps: ${u.apps.size} · Change",
            color = AppTheme.colors.mut, style = AppTheme.type.small,
            modifier = Modifier.padding(top = 10.dp).clickable(role = Role.Button) { picking = true },
        )
    }

    if (picking) AppPicker(vm, u.apps, onDone = { picking = false })
    if (editingPlan) PlanEditor(u.plan.orEmpty(), onSave = { vm.setPlan(it); editingPlan = false }, onDismiss = { editingPlan = false })
    if (log) BuildLog(vm, onAdd = { adding = true }, onDone = { log = false })
    if (adding) AddTimeSheet(onSave = { area, minutes, ago -> vm.addTime(area, minutes, ago); adding = false }, onDismiss = { adding = false })
}

@Composable
private fun StreakCard(s: BuildSummary, onBuilt: () -> Unit) {
    val c = AppTheme.colors
    Column(
        Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(c.accentSoft).padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔥", fontSize = 40.sp)
            Column(Modifier.padding(start = 12.dp)) {
                Text("${s.main.days}", color = c.fg, style = AppTheme.type.h1.copy(fontSize = 44.sp, lineHeight = 46.sp))
                Small(if (s.main.days == 1) "day building more than scrolling" else "days building more than scrolling")
                if (s.main.spareUsedThisWeek) Small("Spare day used this week. One more miss ends it.")
            }
        }
        Text(
            when {
                s.won -> "Today is won. Keep going or put the phone down."
                s.builtMinutes == 0 -> "Build something today to keep it going."
                else -> "Build ${s.scrollMinutes - s.builtMinutes + 1} more minutes to win today."
            },
            color = c.fg, style = AppTheme.type.body, modifier = Modifier.padding(top = 12.dp),
        )
        // The day's score: what was built (the number that matters, tap to correct it) against what was scrolled.
        val allowed = (s.allowanceMillis / 60_000L).toInt()
        Row(Modifier.padding(top = 14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(c.accent)
                    .clickable(role = Role.Button, onClickLabel = "See or change today's building", onClick = onBuilt).padding(14.dp),
            ) {
                Text("Built today", color = c.onAccent, style = AppTheme.type.small)
                Text(
                    GateActivity.minutes(s.builtMinutes), color = c.onAccent,
                    style = AppTheme.type.h1.copy(fontSize = 40.sp, lineHeight = 44.sp),
                )
                Text("See or change ›", color = c.onAccent, style = AppTheme.type.small)
            }
            Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(c.bg).padding(14.dp)) {
                Text("Scrolled", color = c.mut, style = AppTheme.type.small)
                Text(
                    GateActivity.minutes(s.scrollMinutes), color = c.fg,
                    style = AppTheme.type.h1.copy(fontSize = 40.sp, lineHeight = 44.sp),
                )
                Text("of ${GateActivity.minutes(allowed)} allowed", color = c.mut, style = AppTheme.type.small)
            }
        }
        // Scroll time used out of today's allowance.
        Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(10.dp).clip(RoundedCornerShape(99.dp)).background(c.bg)) {
            Box(
                Modifier.fillMaxWidth((s.scrollMinutes / maxOf(allowed, 1).toFloat()).coerceIn(0.02f, 1f)).height(10.dp)
                    .clip(RoundedCornerShape(99.dp)).background(c.coral),
            )
        }
        Text(
            "${GateActivity.clock(s.balanceMillis)} left · 25 min building earns 5 more",
            color = c.mut, style = AppTheme.type.small, modifier = Modifier.padding(top = 10.dp),
        )
    }
}

@Composable
private fun AreaRow(s: BuildSummary) {
    val c = AppTheme.colors
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        s.areas.forEach { (area, streak) ->
            val built = s.builtByArea[area.id] ?: 0
            val need = when (val r = area.rule) {
                is AreaRule.Minutes ->
                    if (java.time.LocalDate.now().dayOfWeek !in r.days) "Off today"
                    else "${GateActivity.minutes(built)} of ${GateActivity.minutes(r.minutes)}"
                AreaRule.Workout -> if (streak.todayDone) "Done" else "Workout due"
            }
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(c.soft).padding(12.dp),
            ) {
                Text(area.name, color = c.fg, style = AppTheme.type.bodyStrong)
                Text("🔥 ${streak.days}", color = if (streak.todayDone) c.fg else c.mut, style = AppTheme.type.h2.copy(fontSize = 20.sp))
                Small(need)
                if (streak.spareUsedThisWeek) Small("Spare used")
            }
        }
    }
}

@Composable
private fun SetupCard(u: BuildUi, onPick: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.soft).padding(18.dp)) {
        Text("Set up the scroll guard", color = c.fg, style = AppTheme.type.bodyStrong)
        Small("Three steps. Everything stays on this phone.")
        Step(1, "Pick your scroll apps", if (u.apps.isEmpty()) "Instagram, YouTube…" else "${u.apps.size} picked", u.apps.isNotEmpty(), onPick)
        Step(2, "Allow Usage access", "To measure time in those apps", u.usageAccess) {
            val withPkg = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${context.packageName}"))
            runCatching { context.startActivity(withPkg) }.onFailure { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        }
        Step(3, "Turn on Wick scroll guard", "In Accessibility, under Downloaded apps", u.guardOn) { ScrollGuard.openSettings(context) }
    }
}

@Composable
private fun Step(n: Int, title: String, hint: String, done: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(if (done) c.accent else c.bg), contentAlignment = Alignment.Center) {
            Text(if (done) "✓" else "$n", color = if (done) c.onAccent else c.fg, style = AppTheme.type.bodyStrong)
        }
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(title, color = c.fg, style = AppTheme.type.body)
            Small(hint)
        }
    }
}

/**
 * Picking the scroll apps: a full page that stays still (a sheet moved under the list as it scrolled), with a search
 * box. Each tick is saved at once.
 */
@Composable
private fun AppPicker(vm: BuildViewModel, picked: List<String>, onDone: () -> Unit) {
    val c = AppTheme.colors
    val apps = remember { vm.pickable() }
    var chosen by remember { mutableStateOf(picked.toSet()) }
    var query by remember { mutableStateOf("") }
    val shown = apps.filter { query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDone,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        ReadableBars()
        Column(Modifier.fillMaxSize().background(c.bg).safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
            H2("Your scroll apps", top = 8.dp)
            Small("Time in these is scrolling. Wick shows up when they open, and blocks them when your earned time runs out.")
            com.homeworkoutcoach.app.ui.components.Field(query, { query = it }, "Search apps", Modifier.padding(top = 12.dp))
            LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {
                items(shown, key = { it.pkg }) { a ->
                    val on = a.pkg in chosen
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Checkbox) {
                            chosen = if (on) chosen - a.pkg else chosen + a.pkg
                            vm.setApps(chosen.toList())
                        }.heightIn(min = 56.dp).padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(a.label, color = c.fg, style = AppTheme.type.body)
                            if (a.suggested) Small("Often scrolled")
                        }
                        Box(
                            Modifier.size(28.dp).clip(RoundedCornerShape(8.dp))
                                .background(if (on) c.accent else c.bg)
                                .border(androidx.compose.foundation.BorderStroke(2.dp, if (on) c.accent else c.mut), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) { if (on) Text("✓", color = c.onAccent, style = AppTheme.type.bodyStrong) }
                    }
                }
            }
            PrimaryButton("Done (${chosen.size} picked)", onDone)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTimeSheet(onSave: (String, Int, Int) -> Unit, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    var area by remember { mutableStateOf(BuildScroll.starterAreas[1].id) }
    var minutes by remember { mutableIntStateOf(30) }
    var ago by remember { mutableIntStateOf(0) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.bg) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            H2("Add time you built", top = 0.dp)
            Small("For time away from Wick's timer, like a class or a run.")
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BuildScroll.starterAreas.forEach { a -> Chip(a.name, area == a.id, { area = a.id }, Modifier.weight(1f), small = true) }
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15 to "15m", 30 to "30m", 45 to "45m", 60 to "1h", 90 to "1½h", 120 to "2h").forEach { (m, label) ->
                    Chip(label, minutes == m, { minutes = m }, Modifier.weight(1f), small = true)
                }
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Today", ago == 0, { ago = 0 }, Modifier.weight(1f), small = true)
                Chip("Yesterday", ago == 1, { ago = 1 }, Modifier.weight(1f), small = true)
            }
            PrimaryButton("Add ${GateActivity.minutes(minutes)}", { onSave(area, minutes, ago) })
            Box(Modifier.height(24.dp))
        }
    }
}

/** Today's building, each piece with its minutes: change them (5 at a time), or remove time added by hand. */
@Composable
private fun BuildLog(vm: BuildViewModel, onAdd: () -> Unit, onDone: () -> Unit) {
    val c = AppTheme.colors
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDone,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        ReadableBars()
        Column(Modifier.fillMaxSize().background(c.bg).safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
            H2("Today's building", top = 8.dp)
            BuildLogBody(vm, Modifier.weight(1f))
            PrimaryButton("+ Add time built away from Wick", { onAdd() }, alt = true)
            PrimaryButton("Done", onDone)
        }
    }
}

/** The Build tab's "Add time" page: today's building to add to, change or remove. */
@Composable
fun BuildLogScreen(vm: BuildViewModel = viewModel(factory = Factories.Build)) {
    var adding by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.loadItems() }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        com.homeworkoutcoach.app.ui.components.H1("Add time")
        PrimaryButton("+ Add time built away from Wick", { adding = true })
        H2("Today's building", top = 20.dp)
        BuildLogBody(vm, Modifier.weight(1f))
    }
    if (adding) AddTimeSheet(onSave = { area, minutes, ago -> vm.addTime(area, minutes, ago); adding = false }, onDismiss = { adding = false })
}

@Composable
private fun BuildLogBody(vm: BuildViewModel, modifier: Modifier) {
    val c = AppTheme.colors
    val items by vm.items.collectAsStateWithLifecycle()
    val time = java.time.format.DateTimeFormatter.ofPattern("h:mm a")
    Small("Fix a time that is wrong. Focus sessions and workouts count from Wick's own timers; time added by hand can be removed.")
    if (items.isEmpty()) Small("Nothing built yet today.", Modifier.padding(top = 16.dp))
    LazyColumn(modifier.padding(top = 8.dp)) {
        items(items, key = { it.kind.name + it.id }) { item ->
            Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.soft).padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${item.title} · ${item.areaName}", color = c.fg, style = AppTheme.type.bodyStrong)
                        Small(java.time.Instant.ofEpochMilli(item.atMillis).atZone(java.time.ZoneId.systemDefault()).format(time))
                    }
                    if (item.kind == com.homeworkoutcoach.app.build.BuildItem.Kind.ADDED) {
                        Text(
                            "Remove", color = c.bad, style = AppTheme.type.small,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { vm.remove(item) }.padding(8.dp),
                        )
                    }
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Chip("− 5", false, { vm.setMinutes(item, item.minutes - 5) }, small = true)
                    Text(
                        GateActivity.minutes(item.minutes), color = c.fg, style = AppTheme.type.h2.copy(fontSize = 20.sp),
                        modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    Chip("+ 5", false, { vm.setMinutes(item, item.minutes + 5) }, small = true)
                }
            }
        }
    }
}

/** A full-page dialog draws under the status bar: dark icons on a light page, light ones on a dark page. */
@Composable
private fun ReadableBars() {
    val view = androidx.compose.ui.platform.LocalView.current
    val light = AppTheme.colors.bg.luminance() > 0.5f
    androidx.compose.runtime.SideEffect {
        val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window ?: return@SideEffect
        androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
    }
}

/** Today's plan, written on the morning screen; tap to write or change it. */
@Composable
private fun PlanLine(plan: String?, onEdit: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.soft)
            .clickable(role = Role.Button, onClickLabel = "Change today's plan", onClick = onEdit).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("📝", fontSize = 18.sp)
        Column(Modifier.padding(start = 10.dp).weight(1f)) {
            Small("Today's plan")
            Text(plan ?: "Write what, when and where", color = if (plan == null) c.mut else c.fg, style = AppTheme.type.body)
        }
    }
}

@Composable
private fun PlanEditor(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    var text by remember { mutableStateOf(current) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bg,
        title = { Text("Today's plan", color = c.fg, style = AppTheme.type.h2) },
        text = {
            com.homeworkoutcoach.app.ui.components.Field(
                text, { text = it.take(com.homeworkoutcoach.app.plan.PLAN_MAX) }, "What, when, where: study 30 min at 7 pm at my desk",
            )
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { onSave(text) }) { Text("Save", color = c.fg) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel", color = c.fg) } },
    )
}

/** The guard is switched on but Android has not started it (this can happen after an update). */
@Composable
private fun GuardStuck() {
    val c = AppTheme.colors
    val context = LocalContext.current
    Column(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.tintPeach)
            .clickable(role = Role.Button) { ScrollGuard.openSettings(context) }.padding(16.dp),
    ) {
        Text("The scroll guard isn't running", color = c.fg, style = AppTheme.type.bodyStrong)
        Small("Android sometimes stops it after an update. Tap here, open Wick scroll guard, and turn it off and on again.")
    }
}

/**
 * The top of You: this week of building against scrolling. The totals, the days won, a pair of bars for each day so
 * far, and scrolling against last week.
 */
@Composable
fun WeekReviewCard(vm: BuildViewModel = viewModel(factory = Factories.Build)) {
    val c = AppTheme.colors
    val week by vm.week.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose {}
    }
    val w = week ?: return
    Column(Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(c.accentSoft).padding(20.dp)) {
        Text("This week", color = c.mut, style = AppTheme.type.small)
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column {
                Text(GateActivity.minutes(w.builtMinutes), color = c.accent, style = AppTheme.type.h1.copy(fontSize = 34.sp, lineHeight = 38.sp))
                Small("built")
            }
            Column {
                Text(GateActivity.minutes(w.scrollMinutes), color = c.fg, style = AppTheme.type.h1.copy(fontSize = 34.sp, lineHeight = 38.sp))
                Small("scrolled")
            }
            Column {
                val counted = w.days.count { it != null }
                Text("${w.daysWon}/$counted", color = c.fg, style = AppTheme.type.h1.copy(fontSize = 34.sp, lineHeight = 38.sp))
                Small("days won")
            }
        }
        // A pair of bars a day, building against scrolling, on one scale.
        val most = maxOf(1, w.days.filterNotNull().maxOfOrNull { maxOf(it.builtMinutes, it.scrollMinutes) } ?: 1)
        Row(Modifier.padding(top = 16.dp).fillMaxWidth().height(90.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            w.days.forEachIndexed { i, d ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.height(70.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        listOf((d?.builtMinutes ?: 0) to c.accent, (d?.scrollMinutes ?: 0) to c.coral).forEach { (m, col) ->
                            Box(
                                Modifier.width(9.dp).height((70f * m / most).coerceAtLeast(if (d == null) 0f else 2f).dp)
                                    .clip(RoundedCornerShape(99.dp)).background(if (d == null) c.bg else col),
                            )
                        }
                    }
                    Text("MTWTFSS"[i].toString(), color = if (d == null) c.mut else c.fg, style = AppTheme.type.small)
                }
            }
        }
        Text(
            when (val ch = w.scrollChangePerDay) {
                null -> "Next week you'll see how your scrolling compares."
                in Int.MIN_VALUE..-1 -> "Scrolling ${-ch} min a day less than last week."
                0 -> "Scrolling about the same as last week."
                else -> "Scrolling $ch min a day more than last week."
            },
            color = c.fg, style = AppTheme.type.body, modifier = Modifier.padding(top = 12.dp),
        )
    }
}
