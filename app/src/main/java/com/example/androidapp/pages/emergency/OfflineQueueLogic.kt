package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyPendingRequest

/** What forwarding a queued in-app alert does after a failed server call. */
sealed interface ForwardStep {
    /** Still no way through (offline, server busy, the 30 s limit): stay queued. */
    data object KeepWaiting : ForwardStep

    /** Anything else is decided as for an unattended alert. */
    data class Then(val step: NextStep) : ForwardStep
}

/**
 * Store-and-forward rules for in-app alerts made without internet. Texts go at
 * once, as always; the in-app part waits, saved, and goes later with the same
 * requestId, which the server accepts once.
 */
object OfflineQueueLogic {
    /** After this an alert isn't sent by itself any more; the Send screen asks first. */
    const val MAX_AGE_MILLIS = 24 * 60 * 60_000L

    /** True when a request that failed with [failure] should wait for signal. */
    fun queues(failure: SendFailure): Boolean = failure == SendFailure.TRY_AGAIN

    /** Older than the limit. A press time in the future (a clock moved back) isn't. */
    fun tooOld(request: EmergencyPendingRequest, nowMillis: Long): Boolean =
        request.pressedAtMillis > 0 && nowMillis - request.pressedAtMillis > MAX_AGE_MILLIS

    /** The saved request should be sent again now that there may be a way through. */
    fun shouldForward(request: EmergencyPendingRequest?, nowMillis: Long): Boolean =
        request != null && request.waitingForSignal && !request.completed &&
                request.contactIds.isNotEmpty() && !request.cancellationPending && !tooOld(request, nowMillis)

    fun afterFailure(
        failure: SendFailure,
        contactIds: List<String>,
        refusedContactId: String?,
        hasLocation: Boolean,
        hasTexts: Boolean
    ): ForwardStep =
        if (queues(failure)) ForwardStep.KeepWaiting
        else ForwardStep.Then(HiddenTriggerLogic.afterFailure(failure, contactIds, refusedContactId, hasLocation, hasTexts, retriesDone = 0))

    /** Internet came back: it wasn't there (or wasn't known), and now it is. */
    fun reconnected(previous: Boolean?, current: Boolean?): Boolean = previous != true && current == true
}
