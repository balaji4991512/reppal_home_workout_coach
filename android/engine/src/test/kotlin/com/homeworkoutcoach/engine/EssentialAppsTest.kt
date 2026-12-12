package com.homeworkoutcoach.engine

import com.homeworkoutcoach.engine.EssentialApps.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EssentialAppsTest {
    @Test
    fun callingMessagingMailAndWorkStayOpen() {
        listOf("com.whatsapp", "com.truecaller", "com.google.android.gm", "com.microsoft.teams", "com.Slack").forEach {
            assertTrue(it, EssentialApps.isEssential(it))
        }
    }

    @Test
    fun scrollAppsAreNotEssential() {
        listOf("com.instagram.android", "com.google.android.youtube", "com.zhiliaoapp.musically", "com.reddit.frontpage").forEach {
            assertFalse(it, EssentialApps.isEssential(it))
        }
    }

    @Test
    fun feedsAndBrowsersAreBlockedWhateverTheirCategory() {
        assertFalse(EssentialApps.isEssential("com.android.chrome", Category.PRODUCTIVITY))
        assertFalse(EssentialApps.isEssential("com.google.android.googlequicksearchbox", Category.PRODUCTIVITY))
        assertFalse(EssentialApps.isEssential("com.instagram.android", Category.OTHER, roles = setOf("com.instagram.android")))
    }

    @Test
    fun thePhonesOwnRolesStayOpen() {
        assertTrue(EssentialApps.isEssential("com.oem.dialer", roles = setOf("com.oem.dialer")))
    }

    @Test
    fun productivityMapsAndAccessibilityStayOpen() {
        assertTrue(EssentialApps.isEssential("com.some.todo", Category.PRODUCTIVITY))
        assertTrue(EssentialApps.isEssential("com.some.maps", Category.MAPS))
        assertTrue(EssentialApps.isEssential("com.some.reader", Category.ACCESSIBILITY))
    }

    @Test
    fun theDefaultBlocksEverythingElse() {
        val apps = mapOf(
            "com.instagram.android" to Category.OTHER,
            "com.whatsapp" to Category.OTHER,
            "com.some.game" to Category.OTHER,
            "com.some.todo" to Category.PRODUCTIVITY,
            "com.oem.sms" to Category.OTHER,
        )
        assertEquals(listOf("com.instagram.android", "com.some.game"), EssentialApps.defaultBlocked(apps, roles = setOf("com.oem.sms")))
    }
}
