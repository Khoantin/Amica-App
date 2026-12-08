package com.example.androidapp.pages.emergency

import com.example.androidapp.connectivity.Reach
import com.example.androidapp.data.EmergencyPendingRequest
import com.example.androidapp.data.SmsAlertRecord
import com.example.androidapp.security.PrivacyLevel
import com.example.androidapp.security.PrivacyRoutePolicy
import java.util.Calendar
import java.util.TimeZone

/** What the Send screen and the check-in timer say about an alert when the phone is offline. */
object OfflineAlertLogic {
    /** Confirmed later than this after the press, it must have waited for signal. */
    const val WAITED_MILLIS = 2 * 60_000L

    /** A check-in timer this close to its end is "about to fire". */
    const val ABOUT_TO_FIRE_MILLIS = 5 * 60_000L

    /**
     * The honest timeline: "Texts sent 9:31 · In-app alert waiting for signal… · Sent 9:42 ✓".
     * Null when there's nothing to say. [time] formats a time of day; [dateTime]
     * is used for every time instead when they fall on different days in [zone].
     */
    fun timeline(
        request: EmergencyPendingRequest?,
        texts: SmsAlertRecord?,
        sending: Boolean,
        time: (Long) -> String,
        dateTime: (Long) -> String = time,
        zone: TimeZone = TimeZone.getDefault()
    ): String? {
        request ?: return null
        val parts = mutableListOf<String>()
        val record = texts?.takeIf { it.alertKey == request.requestId && request.smsContactIds.isNotEmpty() }
        val sentAt = record?.let { r ->
            r.startedAtMillis.takeIf { it > 0 }
                ?: r.alertStatuses.filter { it.state == SmsState.SENT || it.state == SmsState.DELIVERED }.minOfOrNull { it.updatedAtMillis }
        }
        val confirmedAt = request.confirmedAtMillis.takeIf { request.completed }
        val days = listOfNotNull(sentAt?.takeIf { it > 0 }, confirmedAt).map { dayOf(it, zone) }.toSet()
        val at = if (days.size > 1) dateTime else time
        record?.let { record ->
            val statuses = record.alertStatuses
            parts += when {
                EmergencySmsLogic.allFailed(statuses) -> "Texts didn't send"
                statuses.any { it.state == SmsState.SENT || it.state == SmsState.DELIVERED } ->
                    "Texts sent" + (sentAt?.takeIf { it > 0 }?.let { " ${at(it)}" } ?: "")
                else -> "Sending texts…"
            }
        }
        // Texts only: there's no in-app part.
        if (request.state != EmergencyPendingRequest.STATE_SMS_ONLY && request.callsServer) {
            // An email-only alert has no in-app part; the server sends its emails.
            val what = if (request.contactIds.isEmpty()) "Email" else "In-app alert"
            when {
                request.completed -> {
                    if (confirmedAt != null && waited(request.pressedAtMillis, confirmedAt)) {
                        parts += "$what waiting for signal…"
                        parts += "Sent ${at(confirmedAt)} ✓"
                    } else {
                        parts += "$what sent" + (confirmedAt?.let { " ${at(it)}" } ?: "") + " ✓"
                    }
                    // Queued by the server in the same step as the in-app alert.
                    if (request.contactIds.isNotEmpty() && request.emailContactIds.isNotEmpty()) parts += "Email sent ✓"
                }
                sending -> parts += "Sending ${what.lowercase()}…"
                request.waitingForSignal -> parts += "$what waiting for signal…"
                // Not waiting: the Send screen's retry card says what to do.
            }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    private fun dayOf(millis: Long, zone: TimeZone): Int =
        Calendar.getInstance(zone).apply { timeInMillis = millis }.let { it.get(Calendar.YEAR) * 1000 + it.get(Calendar.DAY_OF_YEAR) }

    const val QUEUED_TEXT = "You're offline. The in-app alert will send automatically when you're back online."

    /** A failed send that's queued for signal is calm, not red; a failure while online is a real one. */
    fun waitsQuietly(queued: Boolean, internet: Boolean?): Boolean = queued && internet != true

    /** What the Send screen says about an in-app alert the server hasn't confirmed. */
    fun unconfirmedText(request: EmergencyPendingRequest, internet: Boolean?): String =
        if (waitsQuietly(request.waitingForSignal, internet)) QUEUED_TEXT
        else "The in-app alert to ${request.contactIds.size} contact${if (request.contactIds.size == 1) "" else "s"} is saved, but the server hasn't confirmed it yet."

    fun waited(pressedAtMillis: Long, confirmedAtMillis: Long): Boolean =
        pressedAtMillis > 0 && confirmedAtMillis - pressedAtMillis > WAITED_MILLIS

    /**
     * Texts can't go either: no service, or this alert's texts all failed with
     * no service or the radio off. Never while connectivity is still UNKNOWN,
     * unless the texts themselves already said so.
     */
    fun shows911(reach: Reach, texts: SmsAlertRecord?, alertKey: String?): Boolean =
        reach == Reach.NO_SERVICE || textsFailedForNoService(texts, alertKey)

    fun textsFailedForNoService(texts: SmsAlertRecord?, alertKey: String?): Boolean {
        val statuses = texts?.takeIf { alertKey != null && it.alertKey == alertKey }?.alertStatuses ?: return false
        return statuses.isNotEmpty() &&
                statuses.none { it.state == SmsState.SENT || it.state == SmsState.DELIVERED } &&
                statuses.any { it.state == SmsState.FAILED && EmergencySmsLogic.isNoServiceReason(it.reason) }
    }

    /** The timer has fired, or ends within [ABOUT_TO_FIRE_MILLIS]. */
    fun timerFiredOrDue(fired: Boolean, endsAtMillis: Long?, nowMillis: Long): Boolean =
        fired || (endsAtMillis != null && endsAtMillis - nowMillis <= ABOUT_TO_FIRE_MILLIS)

    /** Add time needs the server: off only when the phone is known to be offline. */
    fun canAddTime(internet: Boolean?): Boolean = internet != false

    /** Whether "I'm safe" would wait for a connection: offline, so it's saved and sent on reconnect. */
    fun checkInWaits(internet: Boolean?): Boolean = internet == false
}

/** The small offline banner, for the emergency screens behind the passcode only. */
object OfflineBannerLogic {
    /** Every route that shows it. None may be reachable from the cover. */
    val ROUTES = setOf("emergencySend", "emergencyInbox", "emergencySetup", "emergencyTimer")

    /** Null shows nothing: online, not known yet, or a route that isn't one of [ROUTES] or is PUBLIC. */
    fun text(route: String, reach: Reach): String? {
        if (route !in ROUTES || PrivacyRoutePolicy.levelFor(route) == PrivacyLevel.PUBLIC) return null
        return when (reach) {
            Reach.OFFLINE_WITH_SIGNAL -> "You're offline. Alerts will go by text."
            Reach.NO_SERVICE -> "No signal. 911 still works."
            Reach.ONLINE, Reach.UNKNOWN -> null
        }
    }
}
