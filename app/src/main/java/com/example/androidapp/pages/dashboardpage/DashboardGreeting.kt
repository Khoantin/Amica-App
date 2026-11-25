package com.example.androidapp.pages.dashboardpage

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Text for the dashboard header. Pure, so it can be unit tested. */
object DashboardGreeting {

    private val dateFormat =
        DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH)

    /** [hour] is the phone's local hour, 0 to 23. */
    fun greeting(hour: Int): String = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }

    /** The greeting with the first name, or without it until the name has loaded. */
    fun title(hour: Int, firstName: String): String {
        val name = firstName.trim()
        return if (name.isEmpty()) greeting(hour) else "${greeting(hour)}, $name"
    }

    /** First word of the profile's legal name. displayName holds the username. */
    fun firstName(legalName: String): String =
        legalName.trim().split(Regex("\\s+")).first()

    /** For example "Wednesday, November 25". */
    fun dateLine(date: LocalDate): String = date.format(dateFormat)
}
