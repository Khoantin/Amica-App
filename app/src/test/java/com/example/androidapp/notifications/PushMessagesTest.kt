package com.example.androidapp.notifications

import com.example.androidapp.security.PrivacyLevel
import com.example.androidapp.security.PrivacyRoutePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class PushMessagesTest {

    @Test
    fun `alerts use the high importance channel and cancellations the default one`() {
        assertEquals("weather_alerts", PushMessages.channelFor("emergency_alert"))
        assertEquals("weather_updates", PushMessages.channelFor("emergency_cancelled"))
        assertEquals("weather_alerts", PushMessages.channelFor("check_in_reminder"))
    }

    @Test
    fun `unknown or missing types are never shown`() {
        assertNull(PushMessages.channelFor(null))
        assertNull(PushMessages.channelFor(""))
        assertNull(PushMessages.channelFor("chat_message"))
    }

    @Test
    fun `notification text is generic weather wording`() {
        assertEquals("WeatherNow", PushMessages.TITLE)
        assertEquals("New weather update", PushMessages.TEXT)
        assertEquals("Weather updates", PushMessages.CHANNEL_UPDATES_NAME)
        assertEquals("Weather alerts", PushMessages.CHANNEL_ALERTS_NAME)
        for (text in listOf(PushMessages.TITLE, PushMessages.TEXT,
                PushMessages.CHANNEL_UPDATES_NAME, PushMessages.CHANNEL_ALERTS_NAME)) {
            for (word in listOf("emergency", "alert from", "help", "location", "contact")) {
                assertFalse("\"$text\" mentions $word", text.lowercase().contains(word))
            }
        }
    }

    @Test
    fun `emergency routes are critical`() {
        for (route in listOf("emergencyHub", "emergencySetup", "emergencySend", "emergencyInbox", "emergencyTimer")) {
            assertEquals(route, PrivacyLevel.CRITICAL, PrivacyRoutePolicy.levelFor(route))
        }
    }
}
