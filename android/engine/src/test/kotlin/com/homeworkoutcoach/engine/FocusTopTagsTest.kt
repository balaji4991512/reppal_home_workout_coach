package com.homeworkoutcoach.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class FocusTopTagsTest {
    private val defaults = listOf("Study", "Work", "Fit")
    private fun s(start: Long, tag: String?) = FocusSession("id$start", start, 25, 25, true, tag = tag)

    @Test
    fun withNoHistoryTheAreasComeFirst() {
        assertEquals(listOf("Study", "Work", "Fit"), Focus.topTags(emptyList(), defaults))
    }

    @Test
    fun theMostUsedComeFirstAndTheDefaultsFillTheGap() {
        val sessions = listOf(s(1, "Reading"), s(2, "Piano"), s(3, "reading"), s(4, null))
        assertEquals(listOf("reading", "Piano", "Study"), Focus.topTags(sessions, defaults))
    }

    @Test
    fun aTieGoesToTheLatest() {
        val sessions = listOf(s(1, "Piano"), s(2, "Study"), s(3, "Work"), s(4, "Coding"))
        assertEquals(listOf("Coding", "Work", "Study"), Focus.topTags(sessions, defaults))
    }

    @Test
    fun aDefaultAlreadyUsedIsNotRepeated() {
        val sessions = listOf(s(1, "study"), s(2, "study"))
        assertEquals(listOf("study", "Work", "Fit"), Focus.topTags(sessions, defaults))
    }
}
