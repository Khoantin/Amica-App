package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyLocationSnapshot

/** How an alert was started: the values sendEmergencyInAppAlert accepts. */
object AlertTrigger {
    const val BUTTON = "emergency_button"
    const val COVER_GESTURE = "cover_gesture"
    const val VOICE_DURESS = "voice_duress"
}

/** Why the server call failed, as far as an alert nobody is watching needs to know. */
enum class SendFailure { REFUSED_CONTACT, TRY_AGAIN, BAD_LOCATION, PERMANENT }

/** What an unattended alert does after a failed server call. */
sealed interface NextStep {
    /** All or nothing on the server: leave the refused contact out and alert the rest. */
    data class WithoutContact(val contactIds: List<String>) : NextStep
    data object WithoutLocation : NextStep
    data class RetryAfter(val delayMillis: Long) : NextStep
    /** Nobody left to reach in the app, but the texts went. */
    data object TextsOnly : NextStep
    /** Stays saved; the Send screen offers the same alert again. */
    data object LeaveSaved : NextStep
}

/** Pure rules for alerts sent from the weather cover, tested without Android. */
object HiddenTriggerLogic {
    /** Past the server's 30-second limit by the third try. */
    val RETRY_DELAYS_MILLIS = listOf(5_000L, 15_000L, 35_000L)

    // Android asks for confirmation, on screen, when an app sends 30 texts in a short time.
    const val MAX_TOTAL_SMS_PARTS = 29

    fun afterFailure(
        failure: SendFailure,
        contactIds: List<String>,
        refusedContactId: String?,
        hasLocation: Boolean,
        hasTexts: Boolean,
        retriesDone: Int
    ): NextStep = when (failure) {
        SendFailure.REFUSED_CONTACT -> {
            val rest = contactIds - setOfNotNull(refusedContactId)
            when {
                rest.size == contactIds.size -> NextStep.LeaveSaved
                rest.isNotEmpty() -> NextStep.WithoutContact(rest)
                hasTexts -> NextStep.TextsOnly
                else -> NextStep.LeaveSaved
            }
        }
        // For example a phone clock running ahead; the alert matters more than the snapshot.
        SendFailure.BAD_LOCATION -> if (hasLocation) NextStep.WithoutLocation else NextStep.LeaveSaved
        SendFailure.TRY_AGAIN -> RETRY_DELAYS_MILLIS.getOrNull(retriesDone)?.let { NextStep.RetryAfter(it) } ?: NextStep.LeaveSaved
        SendFailure.PERMANENT -> NextStep.LeaveSaved
    }

    /** The text for [recipientCount] numbers, with the message shortened so Android never asks on the cover. */
    fun coverSmsText(message: String, location: EmergencyLocationSnapshot?, timeText: String?, recipientCount: Int): String {
        val maxParts = (MAX_TOTAL_SMS_PARTS / recipientCount.coerceAtLeast(1)).coerceAtLeast(1)
        var body = message.trim()
        var text = EmergencySmsLogic.buildSmsText(body, location, timeText)
        while (EmergencySmsLogic.segmentCount(text) > maxParts && body.isNotEmpty()) {
            body = body.dropLast(if (body.last().isLowSurrogate()) 2 else 1)
            text = EmergencySmsLogic.buildSmsText(body, location, timeText)
        }
        return text
    }
}
