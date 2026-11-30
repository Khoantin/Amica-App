package com.example.androidapp.pages.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class OfflineUpdatedTextTest {
    private val now = 1_800_000_000_000L
    private val minute = 60_000L

    @Test
    fun theCoverSaysHowOldTheSavedForecastIs() {
        assertEquals("Offline · Updated just now", offlineUpdatedText(now - 30_000L, now))
        assertEquals("Offline · Updated 12 min ago", offlineUpdatedText(now - 12 * minute, now))
        assertEquals("Offline · Updated 3 h ago", offlineUpdatedText(now - 3 * 60 * minute, now))
        // Yesterday's forecast mustn't read as this morning's.
        assertEquals("Offline · Updated 26 h ago", offlineUpdatedText(now - 26 * 60 * minute, now))
        assertEquals("Offline · Updated 3 days ago", offlineUpdatedText(now - 3 * 24 * 60 * minute, now))
    }

    @Test
    fun anUnknownOrFutureTimeIsStillPlain() {
        assertEquals("Offline · Showing the last saved forecast", offlineUpdatedText(0L, now))
        // A clock moved back.
        assertEquals("Offline · Updated just now", offlineUpdatedText(now + 10 * minute, now))
    }

    @Test
    fun itNeverSaysAnythingButWeather() {
        listOf(0L, now - minute, now - 90 * 24 * 60 * minute).forEach {
            val text = offlineUpdatedText(it, now).lowercase()
            listOf("alert", "emergency", "safe", "911", "help", "sms", "text").forEach { word ->
                assertFalse("$word in $text", word in text)
            }
        }
    }
}
