package com.homeworkoutcoach.app

import com.homeworkoutcoach.app.data.memory.InMemorySettingsRepository
import com.homeworkoutcoach.app.data.memory.InMemoryTrainingRepository
import com.homeworkoutcoach.app.plan.PlanActions
import com.homeworkoutcoach.engine.KeywordConcernMapper
import com.homeworkoutcoach.engine.Library
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DayPlanTest {
    private val settings = InMemorySettingsRepository()
    private val actions = PlanActions(settings, InMemoryTrainingRepository(), KeywordConcernMapper(Library.default))
    private suspend fun s() = settings.settings.first()

    @Test
    fun theMorningPlanIsKeptForThatDay() = runTest {
        actions.quoteSeen(100, "  Study 30 min at 7 pm  ")
        assertEquals(100L, s().quoteEpochDay)
        assertEquals("Study 30 min at 7 pm", s().dayPlan)
        assertEquals(100L, s().planEpochDay)
    }

    @Test
    fun noPlanKeepsTheQuoteSeenOnly() = runTest {
        actions.quoteSeen(100, "   ")
        assertEquals(100L, s().quoteEpochDay)
        assertNull(s().dayPlan)
    }

    @Test
    fun aPlanCanBeChangedOrClearedAndIsCutTo120Characters() = runTest {
        actions.setDayPlan(101, "x".repeat(200))
        assertEquals(120, s().dayPlan!!.length)
        actions.setDayPlan(101, "")
        assertNull(s().dayPlan)
        assertNull(s().planEpochDay)
    }
}
