package com.example.androidapp.pages.emergency

import com.example.androidapp.data.RecipientTimeline

/** Whether a trusted contact can receive an in-app alert right now. */
enum class ContactReadiness(val label: String) {
    READY("Ready"),
    NOT_LINKED("Not linked"),
    IN_APP_OFF("In-app alerts off")
}

enum class StepState { DONE, WAITING, PROBLEM }

data class TimelineStep(
    val title: String,
    val detail: String,
    val atMillis: Long?,
    val state: StepState
)

/**
 * Undo window before an alert is actually sent. Pure, so it's tested
 * without a clock: callers pass the current time.
 */
data class UndoCountdown(
    val startedAtMillis: Long,
    val durationMillis: Long = EmergencyAlertLogic.UNDO_MILLIS
) {
    fun secondsLeft(nowMillis: Long): Int {
        val left = startedAtMillis + durationMillis - nowMillis
        if (left <= 0) return 0
        return ((left + 999) / 1000).toInt().coerceAtMost(((durationMillis + 999) / 1000).toInt())
    }

    fun isDue(nowMillis: Long): Boolean = nowMillis >= startedAtMillis + durationMillis
}

/** Pure rules and wording for the emergency send, timeline and inbox screens. */
object EmergencyAlertLogic {
    const val UNDO_MILLIS = 5_000L
    const val MESSAGE_MAX = 1000
    const val DEFAULT_MESSAGE = "Please check on me. I need help."
    const val MAX_RECIPIENTS = 10

    val QUICK_MESSAGES = listOf("Please call me", "Please check on me", "I need a safe place")

    /** Responses a recipient can send, in button order. */
    val RESPONSES = listOf("calling", "on_my_way", "cant_help")

    const val HONEST_RESPONSES_LINE =
        "Responses are your contacts' own messages. They don't guarantee help is coming."
    const val RESPONSE_SHARED_LINE =
        "Your response is shared with the person who sent this alert."
    const val UNNAMED_SENDER = "Someone who trusts you"

    fun readiness(linkedUserId: String?, inAppOptIn: Boolean, ownUid: String?): ContactReadiness = when {
        linkedUserId.isNullOrBlank() || linkedUserId == ownUid -> ContactReadiness.NOT_LINKED
        !inAppOptIn -> ContactReadiness.IN_APP_OFF
        else -> ContactReadiness.READY
    }

    /** The message that will be sent: the one-off override when set, else the saved preset. */
    fun effectiveMessage(saved: String, override: String?): String = (override ?: saved).trim()

    fun isValidMessage(text: String): Boolean = text.trim().length in 1..MESSAGE_MAX

    /**
     * Names the contact behind a server refusal (details.reason). Null for an
     * unknown reason, so callers fall back to the generic message.
     */
    fun refusalMessage(reason: String?, contactName: String?): String? {
        val name = contactName?.trim()?.takeIf { it.isNotEmpty() } ?: "A selected contact"
        val why = when (reason) {
            "not_emergency_contact" -> "$name isn't an emergency contact any more. Check Emergency setup."
            "in_app_off" -> "In-app alerts are off for $name. Turn them on in Emergency setup."
            "not_linked" -> "$name isn't linked to an app account. Link them in Contacts."
            "recipient_inactive" -> "$name's account isn't active, so they can't get alerts."
            "recipient_not_receiving" -> "$name hasn't turned on receiving emergency alerts."
            "email_off" -> "Email is off for $name, or their address isn't valid. Check Emergency setup."
            else -> return null
        }
        return "$why No alert was sent. Untick them or fix this, then try again."
    }

    const val EMAIL_UNVERIFIED_MESSAGE =
        "Verify your email address before sending alerts by email. No alert was sent. Untick email contacts or verify, then try again."
    const val EMAIL_LIMIT_MESSAGE =
        "Today's limit for alert emails has been reached. No alert was sent. Send a text or an in-app alert instead."

    fun senderResponseLabel(response: String?): String? = when (response) {
        "calling" -> "Calling you"
        "on_my_way" -> "On their way"
        "cant_help" -> "Can't help right now"
        else -> null
    }

    fun recipientResponseLabel(response: String): String = when (response) {
        "calling" -> "I'm calling"
        "on_my_way" -> "On my way"
        "cant_help" -> "Can't help right now"
        else -> response
    }

    fun eventStatusLabel(status: String?): String = when (status) {
        "active" -> "Active"
        "cancelled" -> "Cancelled"
        else -> "Status unknown"
    }

    fun displaySenderName(senderName: String?): String =
        senderName?.trim()?.takeIf { it.isNotEmpty() } ?: UNNAMED_SENDER

    /** Delivered, Notified, Seen, Response: each with what's known so far. */
    fun steps(timeline: RecipientTimeline): List<TimelineStep> {
        val delivered = if (timeline.deliveredAtMillis != null) {
            TimelineStep("Delivered", "In their emergency inbox", timeline.deliveredAtMillis, StepState.DONE)
        } else {
            // Alerts sent before the timeline existed have no delivery time.
            TimelineStep("Delivered", "Delivery time not recorded", null, StepState.WAITING)
        }
        val notified = when (timeline.pushStatus) {
            "sent" -> TimelineStep("Notified", "Notification sent", timeline.pushedAtMillis, StepState.DONE)
            "no_device" -> TimelineStep("Notified", "No device to notify. They'll see it when they open the app.",
                timeline.pushedAtMillis, StepState.PROBLEM)
            "failed" -> TimelineStep("Notified", "Notification failed. It's still in their inbox.",
                timeline.pushedAtMillis, StepState.PROBLEM)
            "inactive" -> TimelineStep("Notified", "Not notified: their account isn't active.",
                timeline.pushedAtMillis, StepState.PROBLEM)
            else -> TimelineStep("Notified", "Sending notification…", null, StepState.WAITING)
        }
        val seen = if (timeline.seenAtMillis != null) {
            TimelineStep("Seen", "They opened the alert", timeline.seenAtMillis, StepState.DONE)
        } else {
            TimelineStep("Seen", "Not seen yet", null, StepState.WAITING)
        }
        val response = senderResponseLabel(timeline.response)?.let {
            TimelineStep("Response", it, timeline.respondedAtMillis, StepState.DONE)
        } ?: TimelineStep("Response", "No response yet", null, StepState.WAITING)
        return listOf(delivered, notified, seen, response)
    }

    /** One short line for a recipient in a summary: their furthest step. */
    fun summary(timeline: RecipientTimeline): String =
        senderResponseLabel(timeline.response)
            ?: if (timeline.seenAtMillis != null) "Seen"
            else if (timeline.deliveredAtMillis != null) "Delivered"
            else "Waiting"
}
