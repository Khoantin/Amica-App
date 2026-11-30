package com.example.androidapp.pages.emergency

import com.example.androidapp.connectivity.Reach
import com.example.androidapp.security.PrivacyLevel
import com.example.androidapp.security.PrivacyRoutePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineBannerLogicTest {

    @Test
    fun everyRouteWithTheBannerIsBehindThePasscode() {
        OfflineBannerLogic.ROUTES.forEach { route ->
            assertNotEquals(route, PrivacyLevel.PUBLIC, PrivacyRoutePolicy.levelFor(route))
        }
    }

    @Test
    fun itIsNeverShownOnTheCover() {
        // The cover and what's reachable from it: weather, Contact us.
        listOf("weather", "weatherContact", "passcode", "createPasscode").forEach { route ->
            Reach.entries.forEach { reach -> assertNull("$route $reach", OfflineBannerLogic.text(route, reach)) }
        }
    }

    @Test
    fun itSaysHowAlertsGoWhenOffline() {
        OfflineBannerLogic.ROUTES.forEach { route ->
            assertEquals("You're offline. Alerts will go by text.", OfflineBannerLogic.text(route, Reach.OFFLINE_WITH_SIGNAL))
            assertEquals("No signal. 911 still works.", OfflineBannerLogic.text(route, Reach.NO_SERVICE))
            assertNull(OfflineBannerLogic.text(route, Reach.ONLINE))
            // Not known yet: no banner.
            assertNull(OfflineBannerLogic.text(route, Reach.UNKNOWN))
        }
    }

    @Test
    fun onlyTheEmergencyScreensShowIt() {
        listOf("dashboard", "locationSharing", "messages", "accountSettings").forEach {
            assertNull(it, OfflineBannerLogic.text(it, Reach.NO_SERVICE))
        }
    }

    @Test
    fun addTimeIsOffOnlyWhenKnownToBeOffline() {
        assertTrue(OfflineAlertLogic.canAddTime(true))
        assertTrue(OfflineAlertLogic.canAddTime(null))
        assertFalse(OfflineAlertLogic.canAddTime(false))
        assertTrue(OfflineAlertLogic.checkInWaits(false))
        assertFalse(OfflineAlertLogic.checkInWaits(null))
        assertFalse(OfflineAlertLogic.checkInWaits(true))
    }
}
