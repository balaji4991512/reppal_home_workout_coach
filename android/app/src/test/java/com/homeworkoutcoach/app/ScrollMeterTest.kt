package com.homeworkoutcoach.app

import com.homeworkoutcoach.app.build.ScrollMeter
import org.junit.Assert.assertEquals
import org.junit.Test

class ScrollMeterTest {
    private fun ev(pkg: String, type: Int, at: Long) = Triple(pkg, type, at)

    @Test
    fun addsUpTimeInFront() {
        val events = sequenceOf(ev("ig", 1, 100), ev("ig", 2, 400), ev("yt", 1, 500), ev("yt", 23, 700), ev("ig", 1, 800), ev("ig", 2, 850))
        assertEquals(300L + 200 + 50, ScrollMeter.sum(events, 0, 1000))
    }

    @Test
    fun anAppInFrontAtTheStartCountsFromTheStart() {
        assertEquals(250L, ScrollMeter.sum(sequenceOf(ev("ig", 2, 250)), 0, 1000))
    }

    @Test
    fun anAppStillInFrontCountsUntilNow() {
        assertEquals(400L, ScrollMeter.sum(sequenceOf(ev("ig", 1, 600)), 0, 1000))
    }

    @Test
    fun aSecondResumeDoesNotRestartTheClock() {
        assertEquals(500L, ScrollMeter.sum(sequenceOf(ev("ig", 1, 100), ev("ig", 1, 300), ev("ig", 2, 600)), 0, 1000))
    }
}
