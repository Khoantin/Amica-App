package com.example.androidapp.pages.accountsettings

import com.example.androidapp.repository.AccountInformation
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Display-only helpers for the Settings page. Nothing here changes what is stored.

internal const val COVER_WEATHER = "WEATHER"
internal const val COVER_IDLE_CLICKER = "IDLE_CLICKER"

/** Short name of the cover app, shown on the right of the "Cover app" row. */
internal fun coverAppShortName(type: String): String =
    if (type == COVER_IDLE_CLICKER) "Gem Miner" else "Weather"

/** "<first name> <last name> · <phone>", skipping blank parts. */
internal fun accountSummary(info: AccountInformation): String {
    val name = listOf(info.firstName, info.lastName)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString(" ")
    val parts = listOf(name, info.phoneNumber.trim()).filter { it.isNotEmpty() }
    return if (parts.isEmpty()) "Name, phone and address" else parts.joinToString(" · ")
}

/** "1 failed attempt", "3 failed attempts". */
internal fun failedAttemptsTitle(count: Int): String =
    if (count == 1) "1 failed attempt" else "$count failed attempts"

/** The attempt log is stored oldest first; the page shows newest first. */
internal fun newestFirst(attempts: List<String>): List<String> = attempts.asReversed()

// Same pattern LocalPasswordRepository writes with.
private const val STORED_PATTERN = "yyyy-MM-dd HH:mm:ss"

/**
 * "Today, 2:03 p.m.", "Nov 24, 9:15 p.m.", or "Nov 24, 2025, 9:15 p.m." for an
 * earlier year. Falls back to the stored text if it can't be read.
 */
internal fun friendlyAttemptTime(
    raw: String,
    now: Date = Date(),
    locale: Locale = Locale.getDefault()
): String {
    val parsed = try {
        SimpleDateFormat(STORED_PATTERN, locale).apply { isLenient = false }.parse(raw.trim())
    } catch (_: ParseException) {
        null
    } ?: return raw

    val then = Calendar.getInstance().apply { time = parsed }
    val today = Calendar.getInstance().apply { time = now }

    val sameYear = then.get(Calendar.YEAR) == today.get(Calendar.YEAR)
    val sameDay = sameYear && then.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)

    val day = when {
        sameDay -> "Today"
        sameYear -> SimpleDateFormat("MMM d", locale).format(parsed)
        else -> SimpleDateFormat("MMM d, yyyy", locale).format(parsed)
    }

    val hour24 = then.get(Calendar.HOUR_OF_DAY)
    val hour12 = if (hour24 % 12 == 0) 12 else hour24 % 12
    val minute = then.get(Calendar.MINUTE).toString().padStart(2, '0')
    val suffix = if (hour24 < 12) "a.m." else "p.m."

    return "$day, $hour12:$minute $suffix"
}

/** "MM:SS" for the pairing-code countdown. */
internal fun countdownText(remainingMillis: Long): String {
    val seconds = (remainingMillis.coerceAtLeast(0L) + 999L) / 1000L
    return "%02d:%02d".format(seconds / 60L, seconds % 60L)
}
