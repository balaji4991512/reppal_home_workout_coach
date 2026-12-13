package com.homeworkoutcoach.app.ui.shell

import androidx.compose.ui.graphics.vector.ImageVector
import com.homeworkoutcoach.app.ui.theme.AppIcons

/** One page listed on a hub: a card with a line about it. [needsPlan] pages wait until the plan is set up. */
data class HubPage(val label: String, val blurb: String, val icon: ImageVector, val route: String, val needsPlan: Boolean = false)

/**
 * The four tabs along the bottom, each answering one question. Home: how am I doing today. Build: do it now (only what
 * earns scroll time). Plan: what am I going to do. You: how did it go, and settings. Each hub has a card per page, and a
 * card opens that page. [root] is the tab's own route.
 */
enum class Tab(val label: String, val icon: ImageVector, val root: String, val tagline: String, val pages: List<HubPage>) {
    Today("Home", AppIcons.House, "today", "", emptyList()),

    Build(
        "Build", AppIcons.Bars, "hub/build", "Everything here earns your scroll time.",
        listOf(
            HubPage("Focus", "A timer for time you set aside", AppIcons.Timer, "focus"),
            HubPage("Workout", "Today's workout and your week", AppIcons.Dumbbell, "week", needsPlan = true),
            HubPage("Add time", "A class, a run, time away from Wick", AppIcons.Plus, "today-building"),
        ),
    ),

    Plan(
        "Plan", AppIcons.Calendar, "hub/plan", "What you're going to do.",
        listOf(
            HubPage("Planner", "Tasks for today and the days ahead", AppIcons.Planner, "planner"),
            HubPage("Habits", "Things you do each day or week", AppIcons.List, "habits"),
            HubPage("Goals", "Bigger aims with an end date", AppIcons.Target, "goals"),
        ),
    ),

    Me(
        "You", AppIcons.User, "hub/me", "How it went, and your settings.",
        listOf(
            HubPage("Progress", "How your habits, workouts and focus went", AppIcons.Chart, "progress"),
            HubPage("Body", "Weigh in and see how it moves", AppIcons.Scale, "body", needsPlan = true),
            HubPage("Journal", "Two lines about your day", AppIcons.Pen, "journal"),
            HubPage("Character", "What you did this week, and one focus", AppIcons.Star, "character"),
            HubPage("Blocked apps", "Add or remove apps Wick blocks", AppIcons.Lock, "blocked-apps"),
            HubPage("Profile", "Your details, backup and your data", AppIcons.User, "profile", needsPlan = true),
            HubPage("Plan settings", "Equipment, level and days a week", AppIcons.Sliders, "setup"),
            HubPage("How it works", "Why a number changed", AppIcons.Info, "how"),
            HubPage("Privacy", "What stays on this phone", AppIcons.Lock, "privacy"),
        ),
    ),
    ;

    companion object {
        /** The tab a screen belongs to, from its route pattern (for example "habit/{id}"), so the bar highlights the right one. */
        fun of(route: String?): Tab? {
            val r = route?.substringBefore('?') ?: return null
            return when {
                r == "today" -> Today
                r == "hub/build" || r in setOf("week", "arrange", "workout", "focus", "today-building") ||
                    r.startsWith("edit-workout") || r.startsWith("howto") -> Build
                r == "hub/plan" || r.startsWith("habit") || r.startsWith("routine") || r == "planner" || r.startsWith("task") ||
                    r.startsWith("goal") -> Plan
                r == "hub/me" || r == "progress" || r.startsWith("exercise") || r == "journal" || r == "character" ||
                    r in setOf("body", "profile", "setup", "how", "privacy", "blocked-apps") -> Me
                else -> null
            }
        }

        /** Whether [route] is a page opened from a hub, which gets a back arrow in the top bar. */
        fun isHubPage(route: String?): Boolean = route?.substringBefore('?').let { r -> entries.any { t -> t.pages.any { it.route == r } } }
    }
}
