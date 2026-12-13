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
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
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
        QuickButton("Focus", AppIcons.Timer, true, Modifier.weight(1f), onFocus)
        QuickButton("Workout", AppIcons.Dumbbell, false, Modifier.weight(1f), onWorkout)
        QuickButton("Add time", AppIcons.Plus, false, Modifier.weight(1f)) { adding = true }
    }
    if (u.setUp) BlockedRow(u.apps.size) { picking = true }

    if (picking) AppPicker(vm, u.apps, onDone = { picking = false })
    if (editingPlan) PlanEditor(u.plan.orEmpty(), onSave = { vm.setPlan(it); editingPlan = false }, onDismiss = { editingPlan = false })
    if (log) BuildLog(vm, onAdd = { adding = true }, onDone = { log = false })
    if (adding) AddTimeSheet(onSave = { area, minutes, ago -> vm.addTime(area, minutes, ago); adding = false }, onDismiss = { adding = false })
}

@Composable
private fun StreakCard(s: BuildSummary, onBuilt: () -> Unit) {
    val c = AppTheme.colors
    // The streak.
    Row(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.accentSoft).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Flame(46.dp, lit = s.main.days > 0 || s.won)
        Column(Modifier.padding(start = 14.dp).weight(1f)) {
            Text(if (s.main.days == 1) "1 day" else "${s.main.days} days", color = c.fg, style = AppTheme.type.h1.copy(fontSize = 26.sp, lineHeight = 30.sp))
            Small(
                when {
                    s.main.spareUsedThisWeek -> "building more than scrolling · spare day used"
                    else -> "building more than scrolling"
                },
            )
        }
    }
    // The day's score: built (the number that matters, tap to correct it) against scrolled, then the scroll time left.
    val allowed = (s.allowanceMillis / 60_000L).toInt()
    Column(
        Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.soft)
            .border(androidx.compose.foundation.BorderStroke(1.dp, c.bd), RoundedCornerShape(22.dp)).padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClickLabel = "See or change today's building", onClick = onBuilt)) {
                Small("Built today")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Flame(26.dp)
                    Text(GateActivity.minutes(s.builtMinutes), color = c.accent, style = AppTheme.type.h1.copy(fontSize = 28.sp, lineHeight = 32.sp))
                }
            }
            Box(Modifier.width(1.dp).height(44.dp).background(c.bd))
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Small("Scrolled")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(AppIcons.Phone, null, Modifier.size(22.dp), tint = c.scroll)
                    Text(
                        "${GateActivity.minutes(s.scrollMinutes)} / ${GateActivity.minutes(allowed)}", color = c.fg,
                        style = AppTheme.type.h1.copy(fontSize = 22.sp, lineHeight = 28.sp),
                    )
                }
            }
        }
        Box(Modifier.padding(top = 14.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp)).background(c.accentSoft)) {
            Box(
                Modifier.fillMaxWidth((s.scrollMinutes / maxOf(allowed, 1).toFloat()).coerceIn(0.02f, 1f)).height(8.dp)
                    .clip(RoundedCornerShape(99.dp)).background(Brush.horizontalGradient(listOf(c.coral, c.accent))),
            )
        }
        Row(Modifier.padding(top = 8.dp)) {
            Text("${GateActivity.clock(s.balanceMillis)} left", color = c.fg, style = AppTheme.type.small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
            Text(" · 25 min building earns 5 more", color = c.mut, style = AppTheme.type.small)
        }
    }
}

@Composable
private fun AreaRow(s: BuildSummary) {
    val c = AppTheme.colors
    Row(Modifier.padding(top = 10.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        s.areas.forEach { (area, streak) ->
            val off = (area.rule as? AreaRule.Minutes)?.let { java.time.LocalDate.now().dayOfWeek !in it.days } == true
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(c.soft)
                    .border(androidx.compose.foundation.BorderStroke(1.dp, c.bd), RoundedCornerShape(18.dp)).padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(area.name, color = c.mut, style = AppTheme.type.small)
                if (off) {
                    Text("Off today", color = c.mut, style = AppTheme.type.small, modifier = Modifier.padding(top = 6.dp))
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${streak.days}", color = c.fg, style = AppTheme.type.h1.copy(fontSize = 22.sp, lineHeight = 26.sp))
                        Flame(18.dp, lit = streak.days > 0)
                    }
                    if (streak.spareUsedThisWeek) Text("Spare used", color = c.mut, style = AppTheme.type.small.copy(fontSize = 11.sp, lineHeight = 14.sp))
                }
            }
        }
    }
}

/** Home's way into the blocked apps: how many, and a tap to change them. */
@Composable
private fun BlockedRow(count: Int, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.soft)
            .border(androidx.compose.foundation.BorderStroke(1.dp, c.bd), RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) {
            Icon(AppIcons.Lock, null, Modifier.size(18.dp), tint = c.accent)
        }
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text("Blocked apps", color = c.fg, style = AppTheme.type.bodyStrong)
            Small(if (count == 1) "1 app · tap to add or remove" else "$count apps · tap to add or remove")
        }
        Icon(AppIcons.ChevronRight, null, Modifier.size(18.dp), tint = c.mut)
    }
}

@Composable
private fun SetupCard(u: BuildUi, onPick: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.soft).padding(18.dp)) {
        Text("Set up the scroll guard", color = c.fg, style = AppTheme.type.bodyStrong)
        Small("Three steps. Everything stays on this phone.")
        Step(1, "Choose apps to block", if (u.apps.isEmpty()) "Everything except calls, messages, mail and work" else "${u.apps.size} blocked", u.apps.isNotEmpty(), onPick)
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

/** Picking the blocked apps as a full page over Home (a sheet moved under the list as it scrolled). */
@Composable
private fun AppPicker(vm: BuildViewModel, picked: List<String>, onDone: () -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDone,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        ReadableBars()
        Column(Modifier.fillMaxSize().background(AppTheme.colors.bg).safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
            BlockedAppsBody(vm, picked, onDone)
        }
    }
}

/** The You tab's "Blocked apps" page. */
@Composable
fun BlockedAppsScreen(onDone: () -> Unit, vm: BuildViewModel = viewModel(factory = Factories.Build)) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val u = ui ?: return
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) { BlockedAppsBody(vm, u.apps, onDone) }
}

/**
 * The blocked apps: everything starts blocked except the essentials (calls, messages, mail, work, money, maps), and
 * each app can be unblocked or blocked again. Each tick is saved at once.
 */
@Composable
private fun ColumnScope.BlockedAppsBody(vm: BuildViewModel, picked: List<String>, onDone: () -> Unit) {
    val c = AppTheme.colors
    val apps = remember { vm.pickable() }
    val initial = remember { if (picked.isEmpty()) vm.defaultBlocked() else picked }
    LaunchedEffect(Unit) { if (picked.isEmpty()) vm.setApps(initial) }
    var chosen by remember { mutableStateOf(initial.toSet()) }
    var query by remember { mutableStateOf("") }
    val shown = apps.filter { query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) }
    val blocked = apps.count { it.pkg in chosen }
    H2("Blocked apps", top = 8.dp)
    Small("Wick shows up when these open and blocks them when your earned time runs out. Calls, messages, mail, work and money apps are left open.")
    com.homeworkoutcoach.app.ui.components.Field(query, { query = it }, "Search apps", Modifier.padding(top = 12.dp))
    val all = remember { vm.defaultBlocked().toSet() }
    val allBlocked = chosen.containsAll(all)
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        if (!allBlocked) Text(
            "Block all except essentials", color = c.accent, style = AppTheme.type.label,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) {
                chosen = chosen + all
                vm.setApps(chosen.toList())
            }.padding(vertical = 8.dp),
        )
        if (chosen.isNotEmpty()) Text(
            "Unblock all", color = c.accent, style = AppTheme.type.label,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) {
                chosen = emptySet()
                vm.setApps(emptyList())
            }.padding(vertical = 8.dp),
        )
    }
    LazyColumn(Modifier.weight(1f)) {
        items(shown, key = { it.pkg }) { a ->
            val on = a.pkg in chosen
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Switch) {
                    chosen = if (on) chosen - a.pkg else chosen + a.pkg
                    vm.setApps(chosen.toList())
                }.heightIn(min = 56.dp).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(a.label, color = c.fg, style = AppTheme.type.body)
                    when {
                        a.essential -> Small("Essential")
                        a.suggested -> Small("Often scrolled")
                    }
                }
                Text(
                    if (on) "Blocked" else "Open", color = if (on) c.onAccent else c.mut, style = AppTheme.type.label,
                    modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(if (on) c.accent else c.accentSoft)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
    PrimaryButton("Done ($blocked blocked)", onDone)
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
private fun QuickButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, main: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(
        modifier.heightIn(min = 46.dp).clip(RoundedCornerShape(99.dp)).background(if (main) c.accent else c.accentSoft)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = if (main) c.onAccent else c.accent)
        Text(text, color = if (main) c.onAccent else c.accent, style = AppTheme.type.label, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun PlanLine(plan: String?, onEdit: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.soft)
            .border(androidx.compose.foundation.BorderStroke(1.dp, c.bd), RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClickLabel = "Change today's plan", onClick = onEdit).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) {
            Icon(AppIcons.Calendar, null, Modifier.size(20.dp), tint = c.accent)
        }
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
                        listOf((d?.builtMinutes ?: 0) to c.accent, (d?.scrollMinutes ?: 0) to c.scroll).forEach { (m, col) ->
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
