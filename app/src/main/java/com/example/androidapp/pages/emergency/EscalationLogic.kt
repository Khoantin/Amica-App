package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyPendingRequest
import com.example.androidapp.data.RecipientTimeline
import com.example.androidapp.data.SentAlertSummary
import com.example.androidapp.data.SmsAlertRecord

/** What the sender sees while nobody is acting on their alert. */
data class EscalationCard(val headline: String, val remindersSentAt: List<Long> = emptyList(), val suggest911: Boolean)

/** Pure rules for the sender's card, tested without Android. The server decides and sends the reminders. */
object EscalationLogic {
    const val UNANSWERED_MILLIS = 10 * 60_000L
    const val SHOW_MILLIS = 24 * 60 * 60_000L

    const val NO_RESPONSE = "No one has responded yet."
    const val NOBODY_COMING = "No one has said they're coming yet."
    const val ALL_CANT_HELP = "Your contacts said they can't help right now."
    const val TEXTS_ONLY = "Texts can't show replies. If nobody has contacted you, consider calling 911."

    private val HELPING = setOf("calling", "on_my_way")
    private const val CANT_HELP = "cant_help"

    /** For an alert the server has. Null when there's nothing to say, or the responses aren't loaded. */
    fun inAppCard(alert: SentAlertSummary?, timelines: List<RecipientTimeline>, nowMillis: Long): EscalationCard? {
        val startedAt = alert?.startedAtMillis ?: return null
        if (alert.status != "active" || timelines.isEmpty() || nowMillis - startedAt > SHOW_MILLIS) return null
        val responses = timelines.map { it.response }
        if (responses.any { it in HELPING }) return null
        val allCantHelp = responses.all { it == CANT_HELP }
        return EscalationCard(
            headline = when {
                allCantHelp -> ALL_CANT_HELP
                CANT_HELP in responses -> NOBODY_COMING
                else -> NO_RESPONSE
            },
            remindersSentAt = alert.remindersSentAtMillis,
            // The server's word, or this phone's clock if it's offline.
            suggest911 = allCantHelp || alert.unansweredAtMillis != null || nowMillis - startedAt >= UNANSWERED_MILLIS
        )
    }

    /** For an alert that went only by text: the server doesn't know about it, so this phone's clock is all there is. */
    fun textOnlyCard(
        request: EmergencyPendingRequest?, record: SmsAlertRecord?, nowMillis: Long, afterMillis: Long
    ): EscalationCard? {
        if (request == null || record == null || record.uid != request.uid || record.alertKey != request.requestId) return null
        if (!request.completed || request.state != EmergencyPendingRequest.STATE_SMS_ONLY) return null
        // Told that the sender is okay.
        if (record.okayStatuses.isNotEmpty()) return null
        // Texts from before this was recorded have no time.
        if (record.startedAtMillis <= 0L || nowMillis - record.startedAtMillis !in afterMillis..SHOW_MILLIS) return null
        return EscalationCard(headline = TEXTS_ONLY, suggest911 = true)
    }
}
