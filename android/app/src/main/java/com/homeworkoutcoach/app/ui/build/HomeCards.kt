package com.homeworkoutcoach.app.ui.build

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homeworkoutcoach.app.R
import com.homeworkoutcoach.app.build.BuildSummary
import com.homeworkoutcoach.app.build.GateActivity
import com.homeworkoutcoach.app.ui.theme.AppIcons
import com.homeworkoutcoach.app.ui.theme.AppTheme
import com.homeworkoutcoach.engine.AreaRule
import com.homeworkoutcoach.engine.EarnRules
import java.time.format.TextStyle
import java.util.Locale

/** The page's side padding, undone so a picture can run edge to edge. */
private fun Modifier.bleed(side: Dp) = layout { measurable, constraints ->
    val extra = side.roundToPx() * 2
    val wide = constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra)
    val placeable = measurable.measure(wide)
    layout(constraints.maxWidth, placeable.height) { placeable.place(-side.roundToPx(), 0) }
}

/** Colours the light mock-up uses beyond the theme: pink for Fit and scrolling, blue for Work. */
private class HomeTints(val pink: Color, val pinkSoft: Color, val blue: Color, val blueSoft: Color, val lavender: Color)

@Composable
private fun homeTints(): HomeTints {
    val dark = AppTheme.colors.bg.luminance() < 0.5f
    return if (dark) {
        HomeTints(Color(0xFFF08BC0), Color(0xFF3A2236), Color(0xFF8FA8F0), Color(0xFF1F2742), Color(0xFF2A2247))
    } else {
        HomeTints(Color(0xFFD6458F), Color(0xFFFCE8F3), Color(0xFF5B74D6), Color(0xFFE9EEFD), Color(0xFFF1ECFE))
    }
}

private val Card = RoundedCornerShape(26.dp)

/** The date, the greeting and Wick's picture, with the streak card sitting over the bottom of the picture. */
@Composable
internal fun HomeHero(date: String, greeting: String, s: BuildSummary, onStreak: () -> Unit) {
    val c = AppTheme.colors
    val hero = painterResource(R.drawable.wick_hiking)
    val art = hasArt(hero)
    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier.bleed(20.dp).height(if (art) 236.dp else 170.dp)
                .background(Brush.verticalGradient(listOf(c.bg, c.accentSoft.copy(alpha = 0.8f), c.bg))),
        ) {
            if (art) {
                Image(
                    hero, null, Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 10.dp).height(172.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
        // With the picture the words keep to its left; without it they have the width.
        Column(Modifier.padding(top = 4.dp).fillMaxWidth(if (art) 0.56f else 1f)) {
            Text(date, color = c.fg.copy(alpha = 0.75f), style = AppTheme.type.small)
            Text(
                greeting, Modifier.padding(top = 2.dp), color = c.fg, maxLines = 1, softWrap = false,
                style = AppTheme.type.h1.copy(fontSize = if (art) 28.sp else 34.sp, lineHeight = 36.sp),
            )
            Text("Build a little more than you scroll ✨", Modifier.padding(top = 4.dp), color = c.fg.copy(alpha = 0.75f), style = AppTheme.type.small)
        }
        Column {
            Spacer(Modifier.height(if (art) 200.dp else 128.dp))
            StreakCard(s, onStreak)
        }
    }
}

@Composable
private fun StreakCard(s: BuildSummary, onClick: () -> Unit) {
    val c = AppTheme.colors
    val t = homeTints()
    val days = s.main.days
    Row(
        Modifier.fillMaxWidth().clip(Card).background(c.soft).border(BorderStroke(1.dp, c.bd), Card).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1.25f).clip(RoundedCornerShape(20.dp)).background(t.lavender)
                .clickable(role = Role.Button, onClickLabel = "See today's building", onClick = onClick).padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Flame(34.dp, lit = days > 0 || s.won)
            Column(Modifier.padding(start = 6.dp).weight(1f)) {
                Text(
                    if (days == 1) "1 day streak" else "$days days streak", color = c.fg, maxLines = 1,
                    style = AppTheme.type.h2.copy(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    when {
                        days == 0 -> "Build more than you scroll today"
                        s.main.spareUsedThisWeek -> "Spare day used this week"
                        else -> "You're building more than scrolling!"
                    },
                    color = c.fg.copy(alpha = 0.75f), style = AppTheme.type.small.copy(fontSize = 11.sp, lineHeight = 14.sp), maxLines = 3,
                )
            }
            Icon(AppIcons.ChevronRight, null, Modifier.size(16.dp), tint = c.fg)
        }
        Row(Modifier.weight(1f).padding(start = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            s.lastDays.forEach { (day, won) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()), color = c.fg, style = AppTheme.type.small.copy(fontSize = 11.sp, lineHeight = 14.sp))
                    Flame(20.dp, Modifier.padding(top = 4.dp), lit = won)
                }
            }
        }
    }
}

/** Today's plan, one small line; tap to write or change it. */
@Composable
internal fun PlanRow(plan: String?, onEdit: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.soft)
            .border(BorderStroke(1.dp, c.bd), RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClickLabel = "Change today's plan", onClick = onEdit).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Calendar, null, Modifier.size(18.dp), tint = c.accent)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("Today's plan") }
                append(" · ")
                withStyle(SpanStyle(color = if (plan == null) c.mut else c.fg)) { append(plan ?: "Write what, when and where") }
            },
            Modifier.padding(start = 10.dp).weight(1f), color = c.fg, style = AppTheme.type.small, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Icon(AppIcons.ChevronRight, null, Modifier.size(16.dp), tint = c.mut)
    }
}

/** Built against scrolled today, and the scroll time left. */
@Composable
internal fun BalanceCard(s: BuildSummary, onBuilt: () -> Unit, onInfo: () -> Unit) {
    val c = AppTheme.colors
    val t = homeTints()
    val allowed = (s.allowanceMillis / 60_000L).toInt()
    Column(
        Modifier.padding(top = 14.dp).fillMaxWidth().clip(Card).background(c.soft).border(BorderStroke(1.dp, c.bd), Card)
            .padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Today's balance", Modifier.weight(1f), color = c.fg, style = AppTheme.type.h2.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold))
            Icon(
                AppIcons.Info, "How scroll time works", Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onInfo).padding(8.dp),
                tint = c.fg,
            )
        }
        Row(Modifier.padding(top = 8.dp, end = 6.dp).fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClickLabel = "See or change today's building", onClick = onBuilt),
                verticalAlignment = Alignment.Top,
            ) {
                IconDot(AppIcons.Target, c.accent, c.accentSoft)
                Column(Modifier.padding(start = 8.dp)) {
                    Text("Built today", color = c.fg, style = AppTheme.type.body)
                    Text(GateActivity.minutes(s.builtMinutes), color = c.fg, style = AppTheme.type.h1.copy(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold), maxLines = 1)
                }
            }
            Box(Modifier.padding(horizontal = 8.dp, vertical = 4.dp).width(1.dp).height(60.dp).background(c.bd))
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Top) {
                IconDot(AppIcons.Phone, t.pink, t.pinkSoft)
                Column(Modifier.padding(start = 8.dp)) {
                    Text("Scrolled", color = c.fg, style = AppTheme.type.body)
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)) { append(GateActivity.minutes(s.scrollMinutes)) }
                            withStyle(SpanStyle(fontSize = 16.sp, color = c.fg.copy(alpha = 0.7f))) { append(" / ${GateActivity.minutes(allowed)}") }
                        },
                        color = c.fg, style = AppTheme.type.h1.copy(lineHeight = 40.sp), maxLines = 1, softWrap = false,
                    )
                }
            }
        }
        Box(Modifier.padding(top = 14.dp, end = 6.dp).fillMaxWidth().height(12.dp).clip(RoundedCornerShape(99.dp)).background(c.accentSoft)) {
            Box(
                Modifier.fillMaxWidth((s.scrollMinutes / maxOf(allowed, 1).toFloat()).coerceIn(0.03f, 1f)).height(12.dp)
                    .clip(RoundedCornerShape(99.dp)).background(Brush.horizontalGradient(listOf(c.coral, c.accent))),
            )
        }
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(AppIcons.Clock, null, Modifier.size(18.dp), tint = c.fg)
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${GateActivity.clock(s.balanceMillis)} left") }
                    withStyle(SpanStyle(color = c.fg.copy(alpha = 0.75f))) { append(" · 25 min building earns 5 more") }
                },
                Modifier.padding(start = 8.dp), color = c.fg, style = AppTheme.type.small, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun IconDot(icon: ImageVector, tint: Color, bg: Color) {
    Box(Modifier.padding(top = 2.dp).size(38.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(21.dp), tint = tint)
    }
}

/** What the (i) on Today's balance explains. */
@Composable
internal fun EarnInfo(onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val r = EarnRules()
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bg,
        title = { Text("How scroll time works", color = c.fg, style = AppTheme.type.h2) },
        text = {
            Text(
                "You get ${r.freeMinutes} free minutes in blocked apps each day. Every ${r.buildMinutes} minutes of building " +
                    "(focus on Study, Work or Fit, a workout, or time you add) earns ${r.earnsMinutes} more. When the time runs out, " +
                    "blocked apps close. ${r.emergenciesPerDay} emergency passes of ${r.emergencyMinutes} minutes are there if you really need one. " +
                    "You win the day when you build more than you scroll.",
                color = c.fg, style = AppTheme.type.body,
            )
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Got it", color = c.accent) } },
    )
}

/** "Your journey": each area's streak on its own card, with its picture. */
@Composable
internal fun JourneyRow(s: BuildSummary, onViewAll: () -> Unit) {
    val c = AppTheme.colors
    val t = homeTints()
    Row(Modifier.padding(top = 22.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Your journey", Modifier.weight(1f), color = c.fg, style = AppTheme.type.h2.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold))
        Row(
            Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onViewAll).padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("View all", color = c.accent, style = AppTheme.type.label)
            Icon(AppIcons.ArrowRight, null, Modifier.padding(start = 4.dp).size(18.dp), tint = c.accent)
        }
    }
    Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        s.areas.forEach { (area, streak) ->
            val off = (area.rule as? AreaRule.Minutes)?.let { java.time.LocalDate.now().dayOfWeek !in it.days } == true
            val (icon, tint, bg, pic) = when (area.id) {
                "fit" -> Look(AppIcons.Dumbbell, c.accent, t.pinkSoft, R.drawable.wick_workout)
                "work" -> Look(AppIcons.Laptop, t.blue, t.blueSoft, R.drawable.wick_working)
                else -> Look(AppIcons.Book, c.accent, t.lavender, R.drawable.wick_studying)
            }
            val picture = painterResource(pic)
            val art = hasArt(picture)
            Column(
                Modifier.weight(1f).height(if (art) 186.dp else 84.dp).clip(RoundedCornerShape(22.dp)).background(bg)
                    .border(BorderStroke(1.dp, c.soft.copy(alpha = 0.7f)), RoundedCornerShape(22.dp)),
            ) {
                Row(Modifier.padding(start = 10.dp, end = 6.dp, top = 12.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(c.soft.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                        Icon(icon, null, Modifier.size(20.dp), tint = tint)
                    }
                    Column(Modifier.padding(start = 8.dp)) {
                        Text(area.name, color = c.fg, style = AppTheme.type.bodyStrong.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                        if (off) {
                            Text("Off today", color = c.fg.copy(alpha = 0.7f), style = AppTheme.type.small.copy(fontSize = 13.sp))
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${streak.days}", color = c.fg, style = AppTheme.type.h1.copy(fontSize = 22.sp, lineHeight = 26.sp))
                                Flame(18.dp, Modifier.padding(start = 4.dp), lit = streak.days > 0)
                            }
                        }
                    }
                }
                if (art) {
                    Image(
                        picture, null, Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp, bottom = 8.dp),
                        contentScale = ContentScale.Fit, alignment = Alignment.BottomCenter,
                    )
                }
            }
        }
    }
}

/** The picture files start as 1-pixel blanks until the artwork arrives; lay out without them until then. */
private fun hasArt(p: androidx.compose.ui.graphics.painter.Painter) = p.intrinsicSize.width > 4f

private data class Look(val icon: ImageVector, val tint: Color, val bg: Color, @DrawableRes val pic: Int)

/** Home's way into the blocked apps, in one line. */
@Composable
internal fun BlockedLine(count: Int, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.soft)
            .border(BorderStroke(1.dp, c.bd), RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClickLabel = "Add or remove blocked apps", onClick = onClick).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Lock, null, Modifier.size(24.dp), tint = c.accent)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Blocked apps") }
                withStyle(SpanStyle(color = c.fg.copy(alpha = 0.75f))) { append(" · ${if (count == 1) "1 app" else "$count apps"}") }
            },
            Modifier.padding(start = 14.dp).weight(1f), color = c.fg, style = AppTheme.type.body,
        )
        Icon(AppIcons.ChevronRight, null, Modifier.size(18.dp), tint = c.fg)
    }
}

/** Focus (the main one), Workout and Add time. */
@Composable
internal fun HomeActions(onFocus: () -> Unit, onWorkout: () -> Unit, onAdd: () -> Unit) {
    val c = AppTheme.colors
    Row(Modifier.padding(top = 14.dp).fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.weight(1.8f).fillMaxHeight().clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(c.coral, c.accent)))
                .clickable(role = Role.Button, onClick = onFocus).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(c.onAccent), contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Play, null, Modifier.padding(start = 2.dp).size(18.dp), tint = c.accent)
                    }
                    Text("Focus", Modifier.padding(start = 10.dp), color = c.onAccent, style = AppTheme.type.h2.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold))
                }
                Text(
                    "Start a focus session", Modifier.padding(top = 2.dp), color = c.onAccent.copy(alpha = 0.9f), maxLines = 1,
                    style = AppTheme.type.small.copy(fontSize = 13.sp),
                )
            }
        }
        SoftAction("Workout", AppIcons.Dumbbell, Modifier.weight(1f), onWorkout)
        SoftAction("Add time", AppIcons.Plus, Modifier.weight(1f), onAdd)
    }
}

@Composable
private fun SoftAction(text: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    Column(
        modifier.fillMaxHeight().heightIn(min = 80.dp).clip(RoundedCornerShape(24.dp)).background(c.accentSoft)
            .border(BorderStroke(1.dp, c.soft.copy(alpha = 0.6f)), RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(28.dp), tint = c.accent)
        Text(text, Modifier.padding(top = 4.dp), color = c.accent, maxLines = 1, style = AppTheme.type.bodyStrong.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold))
    }
}
