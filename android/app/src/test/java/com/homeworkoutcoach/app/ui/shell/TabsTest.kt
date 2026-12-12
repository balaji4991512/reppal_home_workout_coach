package com.homeworkoutcoach.app.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bottom tabs and the pages each hub lists. */
class TabsTest {
    private val pages = Tab.entries.flatMap { t -> t.pages.map { t to it } }

    @Test
    fun thereAreFourTabsWithHomeFirst() {
        assertEquals(listOf("Home", "Build", "Plan", "You"), Tab.entries.map { it.label })
        assertTrue(Tab.Today.pages.isEmpty()) // Today is home, not a hub
    }

    @Test
    fun everyMenuPageIsOnExactlyOneHub() {
        val routes = pages.map { it.second.route }
        assertEquals(routes.size, routes.toSet().size) // no page twice
        // Workout is reached from the week (the Workout tile opens the week, with today's workout to start).
        Dest.entries.filter { it != Dest.Today && it != Dest.Workout }.forEach { d ->
            assertTrue("${d.route} is on no hub", d.route in routes)
        }
        assertTrue("privacy" in routes)
    }

    @Test
    fun theGroupsAreTheAgreedOnes() {
        // Focus first: it takes the whole width as the odd one out.
        assertEquals(listOf("Focus", "Workout", "Add time"), Tab.Build.pages.map { it.label })
        assertEquals(listOf("Planner", "Habits", "Goals"), Tab.Plan.pages.map { it.label })
        assertEquals(
            listOf("Progress", "Body", "Journal", "Character", "Blocked apps", "Profile", "Plan settings", "How it works", "Privacy"),
            Tab.Me.pages.map { it.label },
        )
    }

    @Test
    fun aPageHighlightsItsOwnTab() {
        pages.forEach { (tab, page) -> assertEquals("${page.route}", tab, Tab.of(page.route)) }
        Tab.entries.forEach { assertEquals(it, Tab.of(it.root)) }
    }

    @Test
    fun detailScreensBelongToTheTabTheyWereOpenedFrom() {
        listOf("habit/{id}", "habit/{id}/edit", "habit-new", "routine/{id}/run", "routine/{id}/edit", "routine-new", "task/{id}")
            .forEach { assertEquals(it, Tab.Plan, Tab.of(it)) }
        listOf("goal/{id}", "goal-new").forEach { assertEquals(it, Tab.Plan, Tab.of(it)) }
        assertEquals(Tab.Me, Tab.of("exercise/{id}"))
        assertEquals(Tab.Build, Tab.of("arrange"))
        assertNull(Tab.of(null))
        assertNull(Tab.of("somewhere/else"))
    }

    @Test
    fun onlyHubPagesGetTheTopBarBackArrow() {
        assertTrue(Tab.isHubPage("habits"))
        assertTrue(Tab.isHubPage("progress"))
        assertFalse(Tab.isHubPage("habit/{id}")) // has its own back arrow
        assertFalse(Tab.isHubPage("today"))
        assertFalse(Tab.isHubPage("hub/build"))
        assertFalse(Tab.isHubPage(null))
    }

    @Test
    fun theWorkoutPagesWaitForThePlan() {
        assertEquals(setOf("week", "body", "profile"), pages.filter { it.second.needsPlan }.map { it.second.route }.toSet())
    }
}
