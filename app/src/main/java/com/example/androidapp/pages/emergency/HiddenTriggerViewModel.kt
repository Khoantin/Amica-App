package com.example.androidapp.pages.emergency

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.pm.PackageManager
import android.location.Location
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.androidapp.data.EmergencyDispatcher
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
        var message: String?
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
            EmergencyDispatcher.isHiddenInProgress(app, uid), settings.lastSentElapsedMillis, SystemClock.elapsedRealtime())) {
            TriggerResponse.IGNORE -> return
            TriggerResponse.SHOW_UPDATED -> return showUpdated()
            TriggerResponse.START -> starting = true
        }
        viewModelScope.launch {
            try {
                // The cache answers at once and offline; the server refreshes it during the window.
                val contacts = selectable(uid, loadContacts(uid, Source.CACHE))
                    .ifEmpty { selectable(uid, withTimeoutOrNull(SERVER_WAIT_MILLIS) { loadContacts(uid, Source.DEFAULT) }) }
                if (contacts.isNotEmpty() && auth.currentUser?.uid == uid) openWindow(uid, trigger, contacts)
            } finally {
                starting = false
            }
        }
    }

    private fun selectable(uid: String, contacts: List<TrustedContact>?): List<TrustedContact> =
        contacts.orEmpty()
            .filter { it.emergencyContact && EmergencyDispatcher.channelsOf(it, uid).selectable }
            .sortedBy { it.name.lowercase() }
            .take(EmergencyAlertLogic.MAX_RECIPIENTS)

    private fun openWindow(uid: String, trigger: String, contacts: List<TrustedContact>) {
        val plan = EmergencyDispatcher.planFor(contacts, uid).first
        val request = EmergencyPendingRequest(
            uid = uid, requestId = UUID.randomUUID().toString(), trigger = trigger,
            contactIds = plan.inAppContactIds, smsContactIds = plan.smsContactIds
        )
        val alert = OpenAlert(TriggerWindow(SystemClock.elapsedRealtime()), request,
            EmergencyPendingStore.snapshot(app, uid), contacts, message = null)
        // Saved first, so the alert can still be sent by hand if the app is killed now. If
        // that fails, an older request must not make this one look replaced.
        if (!EmergencyPendingStore.save(app, request)) EmergencyPendingStore.remove(app, uid)
        open = alert
        vibrateOnce(app)
        cover = CoverStatus.REFRESHING
        refreshDetails(uid, alert)
        locate(alert)
        viewModelScope.launch {
            while (open === alert && !alert.window.isDue(SystemClock.elapsedRealtime())) delay(100)
            // A little longer for a position, if one is on its way. Still cancellable.
            val graceEnds = SystemClock.elapsedRealtime() + LOCATION_GRACE_MILLIS
            while (open === alert && alert.locating && alert.fresh == null && alert.lastKnown == null &&
                SystemClock.elapsedRealtime() < graceEnds) delay(100)
            if (open === alert) sendNow()
        }
    }

    fun cancelWindow() {
        val alert = open ?: return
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
            cover = CoverStatus.IDLE
            return
        }
        settings.lastSentElapsedMillis = SystemClock.elapsedRealtime()
        val location = alert.fresh ?: alert.lastKnown
        val (plan, recipients) = EmergencyDispatcher.planFor(alert.contacts, uid)
        val request = alert.request.copy(contactIds = plan.inAppContactIds, smsContactIds = plan.smsContactIds,
            location = location, hadLocation = location != null)
        if (!EmergencyPendingStore.save(app, request)) EmergencyPendingStore.remove(app, uid)
        val text = HiddenTriggerLogic.coverSmsText(
            message = alert.message?.takeIf { it.isNotBlank() } ?: EmergencyAlertLogic.DEFAULT_MESSAGE,
            location = location,
            timeText = EmergencyDispatcher.timeText(location),
            recipientCount = EmergencySmsLogic.mergeByPhone(recipients).size
        )
        EmergencyDispatcher.sendUnattended(app, PreparedAlert(request, recipients, text))
        showUpdated()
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
        if (open != null) {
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
        val granted = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(app, it) == PackageManager.PERMISSION_GRANTED }
        if (!granted) return
        try {
            val client = LocationServices.getFusedLocationProviderClient(app)
            alert.locating = true
            client.lastLocation.addOnSuccessListener { alert.lastKnown = it?.toSnapshot(LAST_KNOWN_MAX_MILLIS) }
            client.getCurrentLocation(
                CurrentLocationRequest.Builder().setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                    .setMaxUpdateAgeMillis(30_000L).setDurationMillis(10_000L).build(),
                alert.locationToken.token
            ).addOnSuccessListener { alert.fresh = it?.toSnapshot(60_000L) }
                .addOnCompleteListener { alert.locating = false }
        } catch (_: Exception) {
            alert.locating = false
        }
    }

    private fun Location.toSnapshot(maxAgeMillis: Long): EmergencyLocationSnapshot? {
        val age = (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 1_000_000L
        if (age !in 0L..maxAgeMillis || !hasAccuracy()) return null
        return EmergencyLocationSnapshot(latitude, longitude, accuracy.toDouble(), time).takeIf { it.isValid() }
    }

    private companion object {
        const val SERVER_WAIT_MILLIS = 5_000L
        const val LOCATION_GRACE_MILLIS = 3_000L
        const val LAST_KNOWN_MAX_MILLIS = 120_000L
        const val UPDATED_MILLIS = 4_000L
    }
}
