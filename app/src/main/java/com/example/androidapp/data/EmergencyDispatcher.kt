package com.example.androidapp.data

import android.content.Context
import android.os.SystemClock
import com.example.androidapp.pages.emergency.AlertTrigger
import com.example.androidapp.pages.emergency.AlertsInProgress
import com.example.androidapp.pages.emergency.DispatchPlan
import com.example.androidapp.pages.emergency.EmergencyAlertLogic
import com.example.androidapp.connectivity.Connectivity
import com.example.androidapp.notifications.CheckInTimers
import com.example.androidapp.pages.emergency.EmergencySmsLogic
import com.example.androidapp.pages.emergency.ForwardStep
import com.example.androidapp.pages.emergency.HiddenTriggerLogic
import com.example.androidapp.pages.emergency.OfflineQueueLogic
import com.google.firebase.auth.FirebaseAuth
import com.example.androidapp.pages.emergency.NextStep
import com.example.androidapp.pages.emergency.SendFailure
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.TimeoutException
import kotlin.coroutines.resume

/** A saved request with its texts ready to go. */
data class PreparedAlert(
    val request: EmergencyPendingRequest,
    val smsRecipients: List<SmsRecipient>,
    val smsText: String
)

/**
 * The one way alerts leave this phone, whatever started them: texts first
 * (they need no internet), then the server call for in-app contacts.
 */
object EmergencyDispatcher {
    // Outlives the screen: leaving must never drop an alert.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // Longer than the callable's own 70-second timeout.
    private const val ATTEMPT_MILLIS = 80_000L

    private val inProgress = AlertsInProgress()

    private val cancelRequested = mutableSetOf<String>()

    fun channelsOf(contact: TrustedContact, uid: String?) = EmergencySmsLogic.channels(
        contact.linkedUserId, contact.emergencyInAppOptIn, contact.emergencySmsRecipient, contact.phoneNumber, uid,
        contact.emergencyEmailOptIn, contact.email)

    /** Everyone an alert nobody is watching goes to: the ready emergency contacts, the first ten by name. */
    fun readyContacts(contacts: List<TrustedContact>, uid: String): List<TrustedContact> =
        contacts.filter { it.emergencyContact && channelsOf(it, uid).selectable }
            .sortedBy { it.name.lowercase() }
            .take(EmergencyAlertLogic.MAX_RECIPIENTS)

    /** Who gets what: in-app contact ids, SMS contact ids, and the numbers to text. */
    fun planFor(contacts: List<TrustedContact>, uid: String): Pair<DispatchPlan, List<SmsRecipient>> {
        val plan = EmergencySmsLogic.plan(contacts.map { it.id to channelsOf(it, uid) })
        return plan to contacts.filter { it.id in plan.smsContactIds }.map { SmsRecipient(it.id, it.name, it.phoneNumber) }
    }

    fun timeText(location: EmergencyLocationSnapshot?): String? =
        location?.let { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it.capturedAtMillis)) }

    fun sendTexts(context: Context, alert: PreparedAlert) = EmergencySmsSender.sendAlert(
        context, alert.request.uid, alert.request.requestId, alert.smsRecipients, alert.smsText)

    /** One server call for [request]'s in-app contacts; a confirmed alert is saved as such. */
    fun submit(
        context: Context,
        request: EmergencyPendingRequest,
        repository: EmergencyAlertRepository,
        onResult: (Result<EmergencyPendingRequest>, savedOnPhone: Boolean) -> Unit
    ) {
        val app = context.applicationContext
        // Queued before the call: if it fails offline, or the app dies on the way, it goes later by itself.
        // Decided on what's stored, not on [request]: a retry loop may already hold a "waiting" copy.
        val onDisk = stored(app, request.uid)
        if (!request.completed && onDisk != null && onDisk.requestId == request.requestId && !onDisk.waitingForSignal) {
            EmergencyPendingStore.save(app, request.copy(waitingForSignal = true))
        }
        if (!request.completed) EmergencyForwardJob.schedule(app)
        val entry = inProgress.start(request, SystemClock.elapsedRealtime())
        repository.sendInAppAlert(
            uid = request.uid, requestId = request.requestId, contactIds = request.contactIds,
            emailContactIds = request.emailContactIds,
            location = request.location, message = request.message, trigger = request.trigger
        ) { result ->
            inProgress.finish(entry)
            result.onSuccess {
                val done = request.confirmed(it.state, it.inAppRecordCount)
                // A newer alert may have taken its place while this one was on its way.
                val replaced = isReplaced(app, request)
                val saved = replaced || EmergencyPendingStore.save(app, done)
                // Confirmed: nothing is left for the backup job, unless a newer alert now owns it.
                if (!replaced && saved) EmergencyForwardJob.cancel(app)
                onResult(Result.success(done), saved)
            }.onFailure { error ->
                // Only a lack of connection is worth waiting for; anything else needs the Send screen.
                if (!OfflineQueueLogic.queues(error.toSendFailure()) && !isReplaced(app, request) && !isConfirmed(app, request)) {
                    stored(app, request.uid)?.let { EmergencyPendingStore.save(app, it.copy(waitingForSignal = false)) }
                }
                onResult(Result.failure(error), false)
            }
        }
    }

    /**
     * Sends an alert nobody is watching (the cover, a voice phrase, or a screen
     * the user just left): no prompts, a few bounded retries, then it stays
     * saved for the Send screen.
     */
    fun sendUnattended(context: Context, alert: PreparedAlert, repository: EmergencyAlertRepository = EmergencyAlertRepository()) {
        val app = context.applicationContext
        sendTexts(app, alert)
        if (!alert.request.callsServer) {
            EmergencyPendingStore.save(app, alert.request.asSmsOnly())
            return
        }
        // Each call counts itself too; this also covers the waits between them.
        val entry = inProgress.start(alert.request, SystemClock.elapsedRealtime())
        scope.launch {
            try {
                submitWithRetries(app, alert.request, repository)
            } finally {
                inProgress.finish(entry)
            }
        }
    }

    /** True while the account's last alert is still being sent or retried, for 2 minutes at most; a new one would replace it. */
    fun isInProgress(context: Context, uid: String): Boolean =
        inProgress.isBlocking(uid, stored(context.applicationContext, uid), SystemClock.elapsedRealtime())

    /**
     * Cancels the account's current hidden alert. Texts can't be recalled, and
     * no "I'm okay" text is sent. False if there's nothing to cancel.
     */
    fun cancelHidden(context: Context, uid: String, repository: EmergencyAlertRepository = EmergencyAlertRepository()): Boolean {
        val app = context.applicationContext
        val request = stored(app, uid)?.takeIf { AlertTrigger.isHidden(it.trigger) } ?: return false
        if (request.state == "cancelled" || request.state == EmergencyPendingRequest.STATE_SMS_ONLY) return false
        // Saved, so a restart can't forward an alert that was cancelled while it waited for signal.
        if (!request.completed && request.waitingForSignal) EmergencyPendingStore.save(app, request.copy(waitingForSignal = false))
        // An attempt still on its way to the server is cancelled again when it ends.
        cancelRequested += request.requestId
        // Nothing is left to send, so it mustn't hold up a new alert.
        inProgress.cancel(request.requestId)
        cancelOnServer(app, request, repository)
        return true
    }

    private fun cancelOnServer(app: Context, request: EmergencyPendingRequest, repository: EmergencyAlertRepository) {
        // Saved first, so the Send screen can finish it if this doesn't.
        if (request.completed) EmergencyPendingStore.save(app, request.copy(cancellationPending = true))
        repository.cancelInAppAlert(request.uid, request.eventId) { result ->
            result.onSuccess {
                if (!isReplaced(app, request)) {
                    EmergencyPendingStore.save(app, request.confirmed(it.state, it.inAppRecordCount).copy(cancellationPending = false))
                }
            }
        }
    }

    private suspend fun submitWithRetries(app: Context, first: EmergencyPendingRequest, repository: EmergencyAlertRepository) {
        // As submit() saves it, so a contact or location change here keeps it queued.
        var request = first.copy(waitingForSignal = true)
        var retries = 0
        while (!isReplaced(app, request) && !isConfirmed(app, request)) {
            val error = submitOnce(app, request, repository)
            if (request.requestId in cancelRequested) {
                // Even after a failure: the server may have created it before the reply was lost.
                cancelOnServer(app, stored(app, request.uid)?.takeIf { it.requestId == request.requestId } ?: request, repository)
                return
            }
            if (error == null) return
            val refusal = error.alertRefusal()
            when (val next = HiddenTriggerLogic.afterFailure(
                failure = error.toSendFailure(),
                contactIds = request.contactIds,
                refusedContactId = refusal?.contactId,
                hasLocation = request.location != null,
                hasTexts = request.smsContactIds.isNotEmpty(),
                retriesDone = retries
            )) {
                is NextStep.WithoutContact -> request = request.copy(contactIds = next.contactIds).also { EmergencyPendingStore.save(app, it) }
                NextStep.WithoutLocation -> request = request.copy(location = null, hadLocation = false).also { EmergencyPendingStore.save(app, it) }
                is NextStep.RetryAfter -> {
                    retries++
                    delay(next.delayMillis)
                    if (request.requestId in cancelRequested) {
                        cancelOnServer(app, request, repository)
                        return
                    }
                }
                NextStep.TextsOnly -> {
                    EmergencyPendingStore.save(app, request.asSmsOnly())
                    return
                }
                NextStep.LeaveSaved -> return
            }
        }
    }

    private val forwarding = mutableSetOf<String>()

    /**
     * Sends the signed-in account's queued in-app alert again, with the same
     * requestId, so the server accepts it once whoever calls this and however
     * often. One at a time: a call already under way for it is left to finish.
     * True when nothing is left to forward; false to try again later.
     */
    suspend fun forwardQueued(context: Context, repository: EmergencyAlertRepository = EmergencyAlertRepository()): Boolean {
        val app = context.applicationContext
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return true
        var request = stored(app, uid) ?: return true
        if (!OfflineQueueLogic.shouldForward(request, System.currentTimeMillis())) return true
        val id = request.requestId
        if (inProgress.isRunning(id) || !forwarding.add(id)) return false
        try {
            while (true) {
                if (isReplaced(app, request) || isConfirmed(app, request) || id in cancelRequested) return true
                val error = submitOnce(app, request, repository) ?: return true
                if (id in cancelRequested) {
                    cancelOnServer(app, stored(app, uid)?.takeIf { it.requestId == id } ?: request, repository)
                    return true
                }
                val step = OfflineQueueLogic.afterFailure(error.toSendFailure(), request.contactIds, error.alertRefusal()?.contactId,
                    hasLocation = request.location != null, hasTexts = request.smsContactIds.isNotEmpty())
                when (step) {
                    ForwardStep.KeepWaiting -> return false
                    is ForwardStep.Then -> when (val next = step.step) {
                        is NextStep.WithoutContact ->
                            request = request.copy(contactIds = next.contactIds).also { EmergencyPendingStore.save(app, it) }
                        NextStep.WithoutLocation ->
                            request = request.copy(location = null, hadLocation = false).also { EmergencyPendingStore.save(app, it) }
                        NextStep.TextsOnly -> {
                            EmergencyPendingStore.save(app, request.asSmsOnly())
                            return true
                        }
                        // Not a connection problem: it stays saved for the Send screen.
                        is NextStep.RetryAfter, NextStep.LeaveSaved -> {
                            EmergencyPendingStore.save(app, request.copy(waitingForSignal = false))
                            return true
                        }
                    }
                }
            }
        } finally {
            forwarding.remove(id)
        }
    }

    private var watching = false

    /**
     * Forwards the queued alert, and confirms a queued check-in, whenever
     * internet comes back. Once per process; [EmergencyForwardJob] covers restarts.
     */
    fun watchConnectivity(context: Context) {
        if (watching) return
        watching = true
        val app = context.applicationContext
        scope.launch {
            var previous: Boolean? = null
            Connectivity.state.collect { state ->
                if (OfflineQueueLogic.reconnected(previous, state.internet)) {
                    launch { if (forwardQueued(app)) EmergencyForwardJob.cancel(app) }
                    CheckInTimers.launch { CheckInTimers.confirmPending(app) }
                }
                previous = state.internet
            }
        }
    }

    /** The failure, or null once confirmed. Bounded, so a call that never answers can't hold up the retries for good. */
    private suspend fun submitOnce(app: Context, request: EmergencyPendingRequest, repository: EmergencyAlertRepository): Throwable? {
        val result = withTimeoutOrNull(ATTEMPT_MILLIS) {
            suspendCancellableCoroutine<Result<EmergencyPendingRequest>> { continuation ->
                submit(app, request, repository) { result, _ -> if (continuation.isActive) continuation.resume(result) }
            }
        }
        return if (result == null) TimeoutException() else result.exceptionOrNull()
    }

    private fun stored(app: Context, uid: String) = runCatching { EmergencyPendingStore.load(app, uid) }.getOrNull()

    private fun isReplaced(app: Context, request: EmergencyPendingRequest): Boolean =
        stored(app, request.uid).let { it != null && it.requestId != request.requestId }

    private fun isConfirmed(app: Context, request: EmergencyPendingRequest): Boolean =
        stored(app, request.uid)?.completed == true
}

internal fun Throwable.toSendFailure(): SendFailure = when {
    alertRefusal() != null -> SendFailure.REFUSED_CONTACT
    this is FirebaseFunctionsException -> when (code) {
        FirebaseFunctionsException.Code.UNAVAILABLE,
        FirebaseFunctionsException.Code.DEADLINE_EXCEEDED,
        FirebaseFunctionsException.Code.INTERNAL,
        FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED,
        FirebaseFunctionsException.Code.ABORTED,
        FirebaseFunctionsException.Code.CANCELLED,
        FirebaseFunctionsException.Code.UNKNOWN -> SendFailure.TRY_AGAIN
        FirebaseFunctionsException.Code.INVALID_ARGUMENT -> SendFailure.BAD_LOCATION
        else -> SendFailure.PERMANENT
    }
    // Signed out, account changed, or a request the repository itself rejects.
    this is IllegalStateException || this is IllegalArgumentException -> SendFailure.PERMANENT
    else -> SendFailure.TRY_AGAIN
}
