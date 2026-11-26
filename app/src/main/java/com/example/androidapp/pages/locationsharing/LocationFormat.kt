package com.example.androidapp.pages.locationsharing

import com.example.androidapp.data.TrustedContact
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Display-only helpers for the two location pages. Nothing here changes what
// is sent or stored.

/** How long an incoming share can go without an update and still count as live. */
internal const val LIVE_WINDOW_MILLIS = 2 * 60 * 1000L

/** "2:03 p.m." */
internal fun clockTime(millis: Long): String {
    val calendar = Calendar.getInstance().apply { timeInMillis = millis }
    val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
    val hour12 = if (hour24 % 12 == 0) 12 else hour24 % 12
    val minute = calendar.get(Calendar.MINUTE).toString().padStart(2, '0')
    return "$hour12:$minute ${if (hour24 < 12) "a.m." else "p.m."}"
}

/** "today, 2:03 p.m.", "Nov 24, 2:03 p.m.", or "Nov 24, 2025, 2:03 p.m." for another year. */
internal fun dayAndTime(millis: Long, now: Long, locale: Locale = Locale.getDefault()): String {
    val then = Calendar.getInstance().apply { timeInMillis = millis }
    val today = Calendar.getInstance().apply { timeInMillis = now }
    val sameYear = then.get(Calendar.YEAR) == today.get(Calendar.YEAR)
    val sameDay = sameYear && then.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
    val day = when {
        sameDay -> "today"
        sameYear -> SimpleDateFormat("MMM d", locale).format(Date(millis))
        else -> SimpleDateFormat("MMM d, yyyy", locale).format(Date(millis))
    }
    return "$day, ${clockTime(millis)}"
}

/** "Sam", "Sam and Priya", "Sam, Priya and Lee". */
internal fun joinNames(names: List<String>): String = when (names.size) {
    0 -> ""
    1 -> names[0]
    else -> names.dropLast(1).joinToString(", ") + " and " + names.last()
}

internal fun TrustedContact.hasLinkedAccount(): Boolean = !linkedUserId.isNullOrBlank()

internal fun TrustedContact.displayName(): String = name.trim().ifEmpty { "Unnamed contact" }

/** Ticked contacts that are still in the list, in list order. */
internal fun pickedContacts(contacts: List<TrustedContact>, selectedIds: Set<String>): List<TrustedContact> =
    contacts.filter { it.id in selectedIds }

/** Grey reason under a disabled Start button, or null when the reason isn't one of these. */
internal fun startDisabledReason(hasSelection: Boolean, hasLocation: Boolean): String? = when {
    !hasSelection && !hasLocation -> "Pick at least one person and get your location first."
    !hasSelection -> "Pick at least one person first."
    !hasLocation -> "Get your location first."
    else -> null
}

/** Turns the device-location messages into plain wording. Other messages pass through. */
internal fun friendlyLocationError(raw: String): String = when {
    raw.contains("permission", ignoreCase = true) ->
        "Amica needs location access to share where you are. You can allow it in your phone's settings."

    raw.startsWith("Get your current location") -> "Get your location before you start sharing."

    else -> "Couldn't find your location. Check that location is turned on, then try again."
}

/** True when an incoming share has a usable position. Missing values arrive as 0, 0. */
internal fun hasUsableLocation(latitude: Double, longitude: Double): Boolean =
    latitude.isFinite() && longitude.isFinite() &&
        latitude in -90.0..90.0 && longitude in -180.0..180.0 &&
        !(latitude == 0.0 && longitude == 0.0)

/** Live only with a server time from the last two minutes. */
internal fun isLiveUpdate(updatedAtMillis: Long?, now: Long): Boolean =
    updatedAtMillis != null && now - updatedAtMillis <= LIVE_WINDOW_MILLIS

/** "Updating…", "Updated just now", "Updated 1 min ago", "Last seen today, 1:10 p.m." */
internal fun updateLine(updatedAtMillis: Long?, now: Long): String {
    if (updatedAtMillis == null) return "Updating…"
    val age = (now - updatedAtMillis).coerceAtLeast(0L)
    return when {
        age < 60_000L -> "Updated just now"
        age <= LIVE_WINDOW_MILLIS -> "Updated ${age / 60_000L} min ago"
        else -> "Last seen ${dayAndTime(updatedAtMillis, now)}"
    }
}
