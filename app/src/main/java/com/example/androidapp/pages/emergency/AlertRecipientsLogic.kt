package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyPendingRequest

/** One emailed contact on the Send screen. [sentAtMillis] is when the server confirmed the alert. */
data class EmailRecipientRow(val contactId: String, val name: String, val sentAtMillis: Long?)

/** What the Send screen says about who an alert reached, over every channel. */
data class AlertRecipients(val headline: String?, val emails: List<EmailRecipientRow>)

object AlertRecipientsLogic {

    /**
     * Null when the duress session hides [request], like every other part of it.
     * Emails are listed once the server has confirmed the alert: it queues them in the same step.
     */
    fun of(
        request: EmergencyPendingRequest?,
        texts: List<SmsContactStatus>,
        nameFor: (String) -> String,
        session: DuressSessionState = DuressSession
    ): AlertRecipients? {
        if (request == null || session.hidesRequest(request)) return null
        val confirmed = request.completed && request.state != EmergencyPendingRequest.STATE_SMS_ONLY
        val emails = if (!confirmed) emptyList() else request.emailContactIds.distinct().map {
            EmailRecipientRow(it, nameFor(it).ifBlank { "A contact" }, request.confirmedAtMillis)
        }
        val parts = mutableListOf<String>()
        if (confirmed && request.contactIds.isNotEmpty()) parts += "Alert sent to ${plural(request.count, "contact")} in the app"
        if (texts.isNotEmpty()) parts += EmergencySmsLogic.resultHeading(texts).removeSuffix(".").removeSuffix("…")
        if (emails.isNotEmpty()) parts += "Email sent to ${plural(emails.size, "contact")}"
        return AlertRecipients(parts.takeIf { it.isNotEmpty() }?.joinToString(" · "), emails)
    }

    /** Recent alerts: "1 in the app · 2 by text · 1 by email". [texts] is null when this phone doesn't know. */
    fun recentLine(inApp: Int, texts: Int?, emails: Int): String {
        if ((texts ?: 0) == 0 && emails == 0) return plural(inApp, "recipient")
        return listOfNotNull(
            "$inApp in the app".takeIf { inApp > 0 },
            texts?.takeIf { it > 0 }?.let { "$it by text" },
            "$emails by email".takeIf { emails > 0 }
        ).joinToString(" · ")
    }

    const val EMAIL_OKAY_NOTE = "Email contacts are told when you cancel the alert."
    const val EMAIL_OKAY_SENT = "Email contacts were told you're okay when you cancelled."

    private fun plural(count: Int, noun: String) = "$count $noun${if (count == 1) "" else "s"}"
}
