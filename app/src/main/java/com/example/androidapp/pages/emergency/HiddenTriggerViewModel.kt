package com.example.androidapp.pages.emergency

import android.annotation.SuppressLint
import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.androidapp.data.EmergencyDispatcher
import com.example.androidapp.data.EmergencyLocationFix
import com.example.androidapp.data.EmergencyLocationSnapshot
import com.example.androidapp.data.EmergencyPendingRequest
import com.example.androidapp.data.EmergencyPendingStore
import com.example.androidapp.data.PreparedAlert
import com.example.androidapp.data.TrustedContact
import com.example.androidapp.data.TrustedContactRepository
import com.example.androidapp.pages.weather.CoverStatus
import com.example.androidapp.pages.weather.vibrateOnce
import com.example.androidapp.repository.HiddenTriggerRepository
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import kotlin.coroutines.resume

/**
 * Alerts started from the weather cover: a disguised 5-second cancel window,
 * then the same pipeline as the Send screen. Shows nothing but [cover], asks
 * for nothing, and reports no failure. Scope it to the Activity so rotation
 * and tab changes keep an open window.
 */
class HiddenTriggerViewModel(application: Application) : AndroidViewModel(application) {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val contactsRepository = TrustedContactRepository(db)
    private val settings = HiddenTriggerRepository(application)

    var cover by mutableStateOf(CoverStatus.IDLE)
        private set

    private var starting = false
    private var open: OpenAlert? = null
    private var updatedJob: Job? = null

    /** An alert inside its cancel window, collecting what's ready by the time it goes. */
    private class OpenAlert(
        val window: TriggerWindow,
        val request: EmergencyPendingRequest,
        val previous: String?,
        var contacts: List<TrustedContact>,
        var message: String?,
        /** The duress passcode: no buzz, nothing shown, and the duress lead in the texts. */
        val silent: Boolean = false
    ) {
        var fresh: EmergencyLocationSnapshot? = null
        var lastKnown: EmergencyLocationSnapshot? = null
        var locating = false
        val locationToken = CancellationTokenSource()
    }

    private val app get() = getApplication<Application>()

    /**
     * Does nothing, visibly or otherwise, unless setup is finished. During the
     * cooldown, or while the last alert is still being retried, it only shows
     * the ordinary updated bar: no buzz, no send.
     */
    fun trigger(trigger: String) {
        val uid = auth.currentUser?.uid ?: return
        when (HiddenTriggerLogic.respond(settings.isEnabled(uid, trigger), busy = starting || open != null,
            EmergencyDispatcher.isInProgress(app, uid), settings.lastSentElapsedMillis, SystemClock.elapsedRealtime())) {
            TriggerResponse.IGNORE -> return
            TriggerResponse.SHOW_UPDATED -> return showUpdated()
            TriggerResponse.START -> starting = true
        }
        start(uid, trigger, silent = false)
    }

    /**
     * The duress passcode was typed, and the app is opening as for a normal
     * unlock. Starts the duress session, then sends like the cover does, with
     * no buzz and nothing shown. During the cooldown, or while the last alert
     * is still being sent, it only starts the session. So does a repeated
     * duress unlock while the last duress alert is still on (see [DuressLogic.skipResend]).
     */
    fun duressUnlock() {
        val uid = auth.currentUser?.uid
        val now = SystemClock.elapsedRealtime()
        val current = uid?.let { runCatching { EmergencyPendingStore.load(app, it) }.getOrNull() }
        val last = settings.lastDuress
        if (last != null && DuressLogic.skipResend(last.elapsedMillis, now, last.requestId, current)) {
            DuressSession.start(last.hideFromMillis,
                uid?.let { EmergencyPendingStore.fromSnapshot(it, last.previousSnapshot) }?.requestId, last.previousSnapshot)
            return
        }
        val snapshot = uid?.let { EmergencyPendingStore.snapshot(app, it) }
        DuressSession.start(System.currentTimeMillis() - CLOCK_MARGIN_MILLIS, current?.requestId, snapshot)
        if (uid == null) return
        when (HiddenTriggerLogic.respond(true, busy = starting || open != null,
            EmergencyDispatcher.isInProgress(app, uid), settings.lastSentElapsedMillis, now)) {
            TriggerResponse.START -> starting = true
            else -> return
        }
        start(uid, AlertTrigger.DURESS_PASSCODE, silent = true)
    }

    private fun start(uid: String, trigger: String, silent: Boolean) {
        viewModelScope.launch {
            try {
                // The cache answers at once and offline; the server refreshes it during the window.
                val contacts = selectable(uid, loadContacts(uid, Source.CACHE))
                    .ifEmpty { selectable(uid, withTimeoutOrNull(SERVER_WAIT_MILLIS) { loadContacts(uid, Source.DEFAULT) }) }
                if (contacts.isNotEmpty() && auth.currentUser?.uid == uid) openWindow(uid, trigger, contacts, silent)
            } finally {
                starting = false
            }
        }
    }

    private fun selectable(uid: String, contacts: List<TrustedContact>?): List<TrustedContact> =
        EmergencyDispatcher.readyContacts(contacts.orEmpty(), uid)

    private fun openWindow(uid: String, trigger: String, contacts: List<TrustedContact>, silent: Boolean) {
        val plan = EmergencyDispatcher.planFor(contacts, uid).first
        val request = EmergencyPendingRequest(
            uid = uid, requestId = UUID.randomUUID().toString(), trigger = trigger,
            contactIds = plan.inAppContactIds, smsContactIds = plan.smsContactIds,
            emailContactIds = plan.emailContactIds,
            pressedAtMillis = System.currentTimeMillis()
        )
        val alert = OpenAlert(TriggerWindow(SystemClock.elapsedRealtime()), request,
            EmergencyPendingStore.snapshot(app, uid), contacts, message = null, silent = silent)
        // Saved first, so the alert can still be sent by hand if the app is killed now. If
        // that fails, an older request must not make this one look replaced.
        if (!EmergencyPendingStore.save(app, request)) EmergencyPendingStore.remove(app, uid)
        open = alert
        if (silent) {
            settings.lastDuress = HiddenTriggerRepository.LastDuress(SystemClock.elapsedRealtime(), request.requestId,
                DuressSession.hideFromMillis, alert.previous)
        } else {
            vibrateOnce(app)
            cover = CoverStatus.REFRESHING
        }
        refreshDetails(uid, alert)
        locate(alert)
        viewModelScope.launch {
            // Nobody can undo a duress alert, so it doesn't wait for the window.
            while (open === alert && !alert.silent && !alert.window.isDue(SystemClock.elapsedRealtime())) delay(100)
            // A little longer for a position, if one is on its way. Still cancellable.
            val graceEnds = SystemClock.elapsedRealtime() + LOCATION_GRACE_MILLIS
            while (open === alert && alert.locating && alert.fresh == null && alert.lastKnown == null &&
                SystemClock.elapsedRealtime() < graceEnds) delay(100)
            if (open === alert) sendNow()
        }
    }

    fun cancelWindow() {
        // Nobody can see a duress alert's window, so nothing could have meant to cancel it.
        val alert = open?.takeUnless { it.silent } ?: return
        if (!alert.window.cancel()) return
        close(alert)
        EmergencyPendingStore.restore(app, alert.request.uid, alert.previous, replacing = alert.request.requestId)
        cover = CoverStatus.IDLE
    }

    /** Sends an open window's alert at once, with whatever is ready. Also when the app is being left. */
    fun sendNow() {
        val alert = open ?: return
        if (!alert.window.claimSend()) return
        close(alert)
        val uid = alert.request.uid
        if (auth.currentUser?.uid != uid) {
            EmergencyPendingStore.restore(app, uid, alert.previous, replacing = alert.request.requestId)
            if (!alert.silent) cover = CoverStatus.IDLE
            return
        }
        settings.lastSentElapsedMillis = SystemClock.elapsedRealtime()
        val location = alert.fresh ?: alert.lastKnown
        val (plan, recipients) = EmergencyDispatcher.planFor(alert.contacts, uid)
        val request = alert.request.copy(contactIds = plan.inAppContactIds, smsContactIds = plan.smsContactIds,
            emailContactIds = plan.emailContactIds,
            location = location, hadLocation = location != null)
        if (!EmergencyPendingStore.save(app, request)) EmergencyPendingStore.remove(app, uid)
        val message = alert.message?.takeIf { it.isNotBlank() } ?: EmergencyAlertLogic.DEFAULT_MESSAGE
        val text = HiddenTriggerLogic.coverSmsText(
            message = if (alert.silent) DuressLogic.smsMessage(message) else message,
            location = location,
            timeText = EmergencyDispatcher.timeText(location),
            recipientCount = EmergencySmsLogic.mergeByPhone(recipients).size
        )
        EmergencyDispatcher.sendUnattended(app, PreparedAlert(request, recipients, text))
        if (!alert.silent) showUpdated()
    }

    private fun showUpdated() {
        // Restarted, so a repeat during the bar still gets its full time.
        updatedJob?.cancel()
        cover = CoverStatus.UPDATED
        updatedJob = viewModelScope.launch {
            delay(UPDATED_MILLIS)
            if (cover == CoverStatus.UPDATED) cover = CoverStatus.IDLE
        }
    }

    /** The spoken cancel phrase. False if there's no hidden alert to stop. */
    fun cancelByVoice(): Boolean {
        if (open?.silent == false) {
            cancelWindow()
            return true
        }
        return auth.currentUser?.uid?.let { EmergencyDispatcher.cancelHidden(app, it) } ?: false
    }

    private fun close(alert: OpenAlert) {
        open = null
        alert.locationToken.cancel()
    }

    // Leaving must never drop an alert.
    override fun onCleared() {
        sendNow()
        super.onCleared()
    }

    // ---------------- what goes with it ----------------

    private suspend fun loadContacts(uid: String, source: Source): List<TrustedContact>? =
        suspendCancellableCoroutine { continuation ->
            contactsRepository.readContacts(uid, source) { if (continuation.isActive) continuation.resume(it.getOrNull()) }
        }

    private fun refreshDetails(uid: String, alert: OpenAlert) {
        contactsRepository.getContactsFromServer(uid) { result ->
            selectable(uid, result.getOrNull()).takeIf { it.isNotEmpty() }?.let { alert.contacts = it }
        }
        val preset = db.collection("users").document(uid).collection("emergencySettings").document("preset")
        listOf(Source.CACHE, Source.SERVER).forEach { source ->
            preset.get(source).addOnSuccessListener { saved ->
                // The server's answer wins, whichever arrives last.
                if (alert.message == null || source == Source.SERVER) alert.message = saved.getString("message") ?: alert.message
            }
        }
    }

    /** Only if the permission is already granted: the cover never asks. */
    @SuppressLint("MissingPermission")
    private fun locate(alert: OpenAlert) {
        if (!EmergencyLocationFix.hasPermission(app)) return
        try {
            val client = LocationServices.getFusedLocationProviderClient(app)
            alert.locating = true
            client.lastLocation.addOnSuccessListener { alert.lastKnown = it?.let { fix -> EmergencyLocationFix.snapshot(fix, EmergencyLocationFix.LAST_KNOWN_MAX_MILLIS) } }
            client.getCurrentLocation(
                CurrentLocationRequest.Builder().setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                    .setMaxUpdateAgeMillis(30_000L).setDurationMillis(10_000L).build(),
                alert.locationToken.token
            ).addOnSuccessListener { alert.fresh = it?.let { fix -> EmergencyLocationFix.snapshot(fix, EmergencyLocationFix.FRESH_MAX_MILLIS) } }
                .addOnCompleteListener { alert.locating = false }
        } catch (_: Exception) {
            alert.locating = false
        }
    }

    private companion object {
        const val SERVER_WAIT_MILLIS = 5_000L
        const val LOCATION_GRACE_MILLIS = 3_000L
        const val UPDATED_MILLIS = 4_000L
        // Alerts are timed by the server; a phone clock a little off mustn't show one sent during the session.
        const val CLOCK_MARGIN_MILLIS = 5 * 60_000L
    }
}
