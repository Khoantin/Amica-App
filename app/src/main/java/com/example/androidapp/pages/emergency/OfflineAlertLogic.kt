package com.example.androidapp.pages.emergency

import com.example.androidapp.connectivity.Reach
import com.example.androidapp.data.EmergencyPendingRequest
import com.example.androidapp.data.SmsAlertRecord

/** What the Send screen and the check-in timer say about an alert when the phone is offline. */
object OfflineAlertLogic {
    /** Confirmed later than this after the press, it must have waited for signal. */
    const val WAITED_MILLIS = 2 * 60_000L

    /** A check-in timer this close to its end is "about to fire". */
    const val ABOUT_TO_FIRE_MILLIS = 5 * 60_000L

    /**
     * The honest timeline: "Texts sent 9:31 · In-app alert waiting for signal… · Sent 9:42 ✓".
     * Null when there's nothing to say. [time] formats a time of day.
     */
    fun timeline(
        request: EmergencyPendingRequest?,
        texts: SmsAlertRecord?,
        sending: Boolean,
        time: (Long) -> String
    ): String? {
        request ?: return null
        val parts = mutableListOf<String>()
        texts?.takeIf { it.alertKey == request.requestId && request.smsContactIds.isNotEmpty() }?.let { record ->
            val statuses = record.alertStatuses
            val sentAt = record.startedAtMillis.takeIf { it > 0 }
                ?: statuses.filter { it.state == SmsState.SENT || it.state == SmsState.DELIVERED }.minOfOrNull { it.updatedAtMillis }
            parts += when {
                EmergencySmsLogic.allFailed(statuses) -> "Texts didn't send"
                statuses.any { it.state == SmsState.SENT || it.state == SmsState.DELIVERED } ->
                    "Texts sent" + (sentAt?.takeIf { it > 0 }?.let { " ${time(it)}" } ?: "")
                else -> "Sending texts…"
            }
        }
        // Texts only: there's no in-app part.
        if (request.state != EmergencyPendingRequest.STATE_SMS_ONLY && request.contactIds.isNotEmpty()) {
            when {
                request.completed -> {
                    val confirmedAt = request.confirmedAtMillis
                    if (confirmedAt != null && waited(request.pressedAtMillis, confirmedAt)) {
                        parts += "In-app alert waiting for signal…"
                        parts += "Sent ${time(confirmedAt)} ✓"
                    } else {
                        parts += "In-app alert sent" + (confirmedAt?.let { " ${time(it)}" } ?: "") + " ✓"
                    }
                }
                sending -> parts += "Sending in-app alert…"
                request.waitingForSignal -> parts += "In-app alert waiting for signal…"
                // Not waiting: the Send screen's retry card says what to do.
            }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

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
}
