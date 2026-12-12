package com.homeworkoutcoach.engine

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeekReviewTest {
    // A Friday; the week runs Monday 7 to Sunday 13 December.
    private val today = LocalDate.of(2026, 12, 11)
    private val monday = LocalDate.of(2026, 12, 7)

    private fun day(built: Int, scrolled: Int) = { d: LocalDate -> BuildDay(d, mapOf("study" to built), scrolled) }

    @Test
    fun theWeekSoFarIsAddedUp() {
        val r = Weeks.review(today, today.minusDays(30), day(60, 20))
        assertEquals(monday, r.monday)
        assertEquals(5, r.days.count { it != null }) // Monday to Friday; the weekend is still to come
        assertEquals(300, r.builtMinutes)
        assertEquals(100, r.scrollMinutes)
        assertEquals(5, r.daysWon)
    }

    @Test
    fun scrollingIsComparedWithLastWeekPerDay() {
        val d = { date: LocalDate -> BuildDay(date, mapOf("study" to 30), if (date < monday) 50 else 30) }
        assertEquals(-20, Weeks.review(today, today.minusDays(30), d).scrollChangePerDay)
    }

    @Test
    fun daysBeforeTrackingBeganAreLeftOut() {
        val r = Weeks.review(today, since = today.minusDays(1), day(40, 50))
        assertEquals(2, r.days.count { it != null })
        assertEquals(0, r.daysWon)
        assertNull(r.scrollChangePerDay) // nothing counted last week
    }
}
