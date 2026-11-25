package com.example.androidapp.pages.dashboardpage

import com.example.androidapp.security.PrivacyLevel
import com.example.androidapp.security.PrivacyRoutePolicy
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DashboardGreetingTest {

    @Test
    fun greetingChangesAtEachBoundary() {
        val expected = mapOf(
            0 to "Good evening",
            4 to "Good evening",
            5 to "Good morning",
            11 to "Good morning",
            12 to "Good afternoon",
            16 to "Good afternoon",
            17 to "Good evening",
            23 to "Good evening"
        )
        expected.forEach { (hour, text) ->
            assertEquals("hour $hour", text, DashboardGreeting.greeting(hour))
        }
    }

    @Test
    fun titleAddsTheNameOnlyOnceItHasLoaded() {
        assertEquals("Good morning, Sam", DashboardGreeting.title(9, "Sam"))
        assertEquals("Good morning", DashboardGreeting.title(9, ""))
        assertEquals("Good morning", DashboardGreeting.title(9, "   "))
    }

    @Test
    fun firstNameIsTheFirstWordOfTheLegalName() {
        assertEquals("Sam", DashboardGreeting.firstName("Sam Rivera"))
        assertEquals("Sam", DashboardGreeting.firstName("  Sam   Rivera Diaz "))
        assertEquals("Sam", DashboardGreeting.firstName("Sam"))
        assertEquals("", DashboardGreeting.firstName(""))
        assertEquals("", DashboardGreeting.firstName("   "))
    }

    @Test
    fun dateLineSpellsOutTheDay() {
        assertEquals(
            "Wednesday, November 25",
            DashboardGreeting.dateLine(LocalDate.of(2026, 11, 25))
        )
    }

    @Test
    fun locationHubHasTheSamePrivacyLevelAsTheLocationScreens() {
        listOf("locationSharing", "incomingLocationSharing", "locationHub").forEach { route ->
            assertEquals(route, PrivacyLevel.CRITICAL, PrivacyRoutePolicy.levelFor(route))
        }
    }
}
