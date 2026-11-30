package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyLocationSnapshot
import com.example.androidapp.data.EmergencyPendingRequest

/** How an alert was started: the values sendEmergencyInAppAlert accepts. */
object AlertTrigger {
    const val BUTTON = "emergency_button"
    const val COVER_GESTURE = "cover_gesture"
    const val VOICE_DURESS = "voice_duress"
    const val DURESS_PASSCODE = "duress_passcode"

    /** Set only by the server: sendEmergencyInAppAlert refuses it. */
    const val CHECK_IN = "check_in_timer"

    /** What the spoken cancel phrase may stop. Check-in and duress passcode alerts are cancelled only after unlocking. */
    fun isHidden(trigger: String): Boolean = trigger == COVER_GESTURE || trigger == VOICE_DURESS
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

/** The disguised cancel window. It ends exactly one way: sent or cancelled. */
class TriggerWindow(startedAtMillis: Long) {
    private val countdown = UndoCountdown(startedAtMillis)
    private var ended = false

    fun isDue(nowMillis: Long): Boolean = countdown.isDue(nowMillis)

    /** True if this call cancelled it; false if it was already sent or cancelled. */
    fun cancel(): Boolean = end()

    /** True if the caller must send it now; false if it was already sent or cancelled. */
    fun claimSend(): Boolean = end()

    private fun end(): Boolean = !ended.also { ended = true }
}

/** What a hold or a spoken phrase does. [SHOW_UPDATED] sends nothing: an alert has just gone. */
enum class TriggerResponse { IGNORE, SHOW_UPDATED, START }

/** Shared by every hidden trigger. Uses elapsedRealtime, which a clock change can't move. */
object TriggerCooldown {
    /** The same as the server's limit in sendEmergencyInAppAlert. */
    const val MILLIS = 30_000L

    /** A [lastSentMillis] in the future is from before a reboot. */
    fun isActive(lastSentMillis: Long?, nowMillis: Long): Boolean =
        lastSentMillis != null && nowMillis - lastSentMillis in 0 until MILLIS
}

/**
 * Alerts still being sent or retried. Not saved: retries end with the app's
 * process, so after a restart only [TriggerCooldown] counts.
 */
class AlertsInProgress {
    class Entry(val uid: String, val requestId: String, val startedAtMillis: Long)

    private val running = mutableSetOf<Entry>()

    /** Retrying by hand an alert that's already in progress doesn't restart its two minutes. */
    fun start(request: EmergencyPendingRequest, nowMillis: Long): Entry {
        val startedAt = running.filter { it.requestId == request.requestId }.minOfOrNull { it.startedAtMillis } ?: nowMillis
        return Entry(request.uid, request.requestId, startedAt).also { running += it }
    }

    fun finish(entry: Entry) {
        running -= entry
    }

    fun cancel(requestId: String) {
        running.removeAll { it.requestId == requestId }
    }

    /** A call or retry for [requestId] is under way, however long ago it started. */
    fun isRunning(requestId: String): Boolean = running.any { it.requestId == requestId }

    /** The rule that keeps retries going: [saved], the account's request on disk, isn't another one or confirmed. */
    fun isBlocking(uid: String, saved: EmergencyPendingRequest?, nowMillis: Long): Boolean = running.any {
        it.uid == uid && nowMillis - it.startedAtMillis < MAX_WAIT_MILLIS &&
                (saved == null || (saved.requestId == it.requestId && !saved.completed))
    }

    companion object {
        /** After this a new hidden alert can always start. */
        const val MAX_WAIT_MILLIS = 120_000L
    }
}

/** Pure rules for alerts sent from the weather cover, tested without Android. */
object HiddenTriggerLogic {
    const val HOLD_MILLIS = 2_000L

    /** One finger, down and still. A lift leaves no pressed pointer; a scroll moves or consumes. */
    fun stillHolding(movedPx: Float, slopPx: Float, pressedPointers: Int, consumed: Boolean): Boolean =
        pressedPointers == 1 && !consumed && movedPx <= slopPx

    /**
     * [busy] is an alert already in its cancel window, whose bar must stay.
     * [previousInProgress] is one already sent, hidden or not, whose retries haven't finished.
     */
    fun respond(
        enabled: Boolean, busy: Boolean, previousInProgress: Boolean, lastSentMillis: Long?, nowMillis: Long
    ): TriggerResponse = when {
        !enabled || busy -> TriggerResponse.IGNORE
        previousInProgress || TriggerCooldown.isActive(lastSentMillis, nowMillis) -> TriggerResponse.SHOW_UPDATED
        else -> TriggerResponse.START
    }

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
