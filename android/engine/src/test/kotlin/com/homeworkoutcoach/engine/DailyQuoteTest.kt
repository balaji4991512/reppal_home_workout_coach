package com.homeworkoutcoach.engine

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyQuoteTest {
    private val day = LocalDate.of(2026, 12, 12)

    @Test
    fun theSameLineAllDayAndANewOneTomorrow() {
        assertEquals(DailyQuote.forDay(day), DailyQuote.forDay(day))
        assertNotEquals(DailyQuote.forDay(day), DailyQuote.forDay(day.plusDays(1)))
    }

    @Test
    fun everyLineComesRoundInTurn() {
        val seen = (0 until DailyQuote.lines.size).map { DailyQuote.forDay(day.plusDays(it.toLong())) }.toSet()
        assertEquals(DailyQuote.lines.toSet(), seen)
        assertEquals(DailyQuote.lines.size, DailyQuote.lines.distinct().size)
    }

    @Test
    fun linesAreShort() {
        assertTrue(DailyQuote.lines.all { it.length <= 80 })
    }
}
