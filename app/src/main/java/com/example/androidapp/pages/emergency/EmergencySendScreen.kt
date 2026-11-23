package com.example.androidapp.pages.emergency

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.androidapp.data.EmergencyAlertRepository
import com.example.androidapp.data.EmergencyLocationSnapshot
import com.example.androidapp.data.EmergencyPendingLocationCipher
import com.example.androidapp.data.SentAlertSummary
import com.example.androidapp.data.EmergencySmsSender
import com.example.androidapp.data.EmergencySmsStore
import com.example.androidapp.data.SmsRecipient
import com.example.androidapp.security.LocalPrivacyExternalInteraction
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.collectAsState
import com.example.androidapp.data.TrustedContact
import com.example.androidapp.data.TrustedContactRepository
import com.example.androidapp.data.alertRefusal
import com.example.androidapp.data.toEmergencyAlertMessage
import com.example.androidapp.data.toEmergencyCancellationMessage
import com.example.androidapp.pages.admin.CardPadding
import com.example.androidapp.pages.admin.CardShape
import com.example.androidapp.pages.admin.QuickExitClearance
import com.example.androidapp.pages.admin.SectionTitle
import com.example.androidapp.pages.admin.tileColors
import com.example.androidapp.security.PrivacyDialogFocus
import com.example.androidapp.security.trackPrivacyInteraction
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Everything needed once the undo countdown ends: texts to [smsRecipients]
 * (from the phone) and the server call for [contactIds] (in-app contacts;
 * empty means no server call at all).
 */
private data class PendingSend(
    val uid: String,
    val requestId: String,
    val contactIds: List<String>,
    val location: EmergencyLocationSnapshot?,
    val message: String?,
    val smsRecipients: List<SmsRecipient> = emptyList(),
    val smsText: String = ""
)

private const val SMS_ONLY_STATE = "sms_only"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmergencySendScreen(
    onBack: () -> Unit,
    onReturnToCover: () -> Unit = {}
) {
    val context = LocalContext.current.applicationContext
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val contactsRepository = remember { TrustedContactRepository(db) }
    val alertRepository = remember { EmergencyAlertRepository() }

    // Identifiers and, only while pending, the encrypted location and one-off message.
    val preferences = remember(context) {
        context.getSharedPreferences("emergency_pending_requests", Context.MODE_PRIVATE)
    }

    var activeUid by remember { mutableStateOf<String?>(null) }
    var generation by remember { mutableStateOf(0) }
    var reload by remember { mutableStateOf(0) }

    // Emergency contacts (any readiness) and the ones ticked for this alert.
    var contacts by remember { mutableStateOf<List<TrustedContact>>(emptyList()) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var savedMessage by remember { mutableStateOf("") }
    var overrideMessage by remember { mutableStateOf<String?>(null) }

    var loading by remember { mutableStateOf(true) }
    var ready by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    var requestId by remember { mutableStateOf<String?>(null) }
    var requestContactIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var requestSmsIds by remember { mutableStateOf<List<String>>(emptyList()) }
    val smsRecord by EmergencySmsStore.record.collectAsState()
    var pendingMessage by remember { mutableStateOf<String?>(null) }
    var completed by remember { mutableStateOf(false) }
    var confirmedCount by remember { mutableStateOf(0) }
    var confirmedState by remember { mutableStateOf("") }
    var liveStatus by remember { mutableStateOf<String?>(null) }

    var cancelTarget by remember { mutableStateOf<String?>(null) }
    var cancelling by remember { mutableStateOf(false) }
    var cancelPending by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<SentAlertSummary?>(null) }
    var viewingStatus by remember { mutableStateOf<String?>(null) }

    // Undo countdown: elapsedRealtime, so a clock change can't stretch it.
    var countdown by remember { mutableStateOf<UndoCountdown?>(null) }
    var tick by remember { mutableLongStateOf(0L) }
    val pendingSend = remember { object { var value: PendingSend? = null } }

    var includeLocation by remember { mutableStateOf(false) }
    var locationSnapshot by remember { mutableStateOf<EmergencyLocationSnapshot?>(null) }
    var pendingLocation by remember { mutableStateOf<EmergencyLocationSnapshot?>(null) }
    var requestHadLocation by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var locationError by remember { mutableStateOf<String?>(null) }
    var locationToken by remember { mutableStateOf<CancellationTokenSource?>(null) }
    var permissionOwner by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val locationClient = remember(context) { LocationServices.getFusedLocationProviderClient(context) }

    fun channelsOf(contact: TrustedContact) = EmergencySmsLogic.channels(
        contact.linkedUserId, contact.emergencyInAppOptIn, contact.emergencySmsRecipient,
        contact.phoneNumber, activeUid
    )
    // Selectable: in-app Ready, SMS-ready, or both.
    val readyContacts = contacts.filter { channelsOf(it).selectable }
    val outgoingMessage = EmergencyAlertLogic.effectiveMessage(savedMessage, overrideMessage)

    // This alert's texts, if the stored SMS record belongs to it and to this account.
    val currentSms = smsRecord?.takeIf { it.uid == activeUid && it.alertKey == requestId }

    // "Send by text instead": the Messages app with the text ready, outside this app.
    val externalInteraction = LocalPrivacyExternalInteraction.current
    val messagesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { externalInteraction(false) }

    fun openMessagesApp(phones: List<String>, text: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse(EmergencySmsLogic.smsToUri(phones)))
            .putExtra("sms_body", text)
        externalInteraction(true)
        try {
            messagesLauncher.launch(intent)
        } catch (_: Exception) {
            externalInteraction(false)
            error = "No messaging app is available on this phone."
        }
    }

    fun nameForRecipient(uid: String): String =
        contacts.firstOrNull { it.linkedUserId == uid }?.name?.takeIf { it.isNotBlank() } ?: "A contact"

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun fetchLocation() {
        val uid = activeUid ?: return
        if (!includeLocation || requestId != null || auth.currentUser?.uid != uid) return
        if (!hasLocationPermission()) {
            locationError = "Location permission is unavailable. You can turn off location and send the message alone."
            return
        }
        locationToken?.cancel()
        val token = CancellationTokenSource()
        locationToken = token
        val version = generation
        locating = true
        locationSnapshot = null
        locationError = null
        fun current(): Boolean = generation == version && auth.currentUser?.uid == uid &&
                locationToken === token && includeLocation && requestId == null
        try {
            val request = CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                .setMaxUpdateAgeMillis(30000L)
                .setDurationMillis(20000L)
                .build()
            locationClient.getCurrentLocation(request, token.token)
                .addOnSuccessListener { location ->
                    if (current()) {
                        locating = false
                        val age = location?.let { (SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos) / 1000000L }
                        if (location == null || age == null || age !in 0L..60000L || !location.hasAccuracy()) {
                            locationError = "No recent location was available. Try again or turn off location to send without it."
                        } else {
                            val snapshot = EmergencyLocationSnapshot(location.latitude, location.longitude,
                                location.accuracy.toDouble(), location.time)
                            if (snapshot.isValid()) locationSnapshot = snapshot
                            else locationError = "The device returned an invalid location. Try again or send without it."
                        }
                    }
                }.addOnFailureListener {
                    if (current()) {
                        locating = false
                        locationError = "Could not obtain location. Try again or turn off location to send without it."
                    }
                }
        } catch (_: SecurityException) {
            locating = false
            locationError = "Location permission was removed. Turn off location or grant permission again."
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val owner = permissionOwner
        permissionOwner = null
        if (owner != null && owner.first == activeUid && owner.second == generation && includeLocation) {
            if (hasLocationPermission()) fetchLocation()
            else locationError = "Permission was denied. Turn off location to send the message alone."
        }
    }

    fun requestJson(
        id: String,
        ids: List<String>,
        done: Boolean,
        count: Int = 0,
        state: String = "",
        encryptedLocation: String? = null,
        hadLocation: Boolean = false,
        encryptedMessage: String? = null,
        cancellationPending: Boolean = false,
        smsIds: List<String> = requestSmsIds
    ): String = JSONObject().apply {
        put("requestId", id)
        put("contactIds", JSONArray(ids))
        // Contact ids only; numbers and SMS status are kept by EmergencySmsStore.
        put("smsContactIds", JSONArray(smsIds))
        put("completed", done)
        put("count", count)
        put("state", state)
        put("hadLocation", hadLocation)
        put("hadMessage", encryptedMessage != null)
        put("cancellationPending", cancellationPending)
        // Sensitive parts are kept only until the server confirms the alert.
        if (!done && encryptedLocation != null) put("encryptedLocation", encryptedLocation)
        if (!done && encryptedMessage != null) put("encryptedMessage", encryptedMessage)
    }.toString()

    fun clearRequestState() {
        requestId = null
        requestContactIds = emptyList()
        requestSmsIds = emptyList()
        pendingLocation = null
        pendingMessage = null
        requestHadLocation = false
        completed = false
        confirmedCount = 0
        confirmedState = ""
        liveStatus = null
        cancelPending = false
    }

    DisposableEffect(auth, db, reload) {
        var disposed = false

        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            generation++
            locationToken?.cancel()
            locationToken = null
            locating = false
            includeLocation = false
            locationSnapshot = null
            locationError = null
            permissionOwner = null
            // A countdown belongs to the previous account; its request stays saved for a retry.
            countdown = null
            pendingSend.value = null
            val version = generation
            val uid = firebaseAuth.currentUser?.uid

            activeUid = uid
            contacts = emptyList()
            selectedIds = emptySet()
            savedMessage = ""
            overrideMessage = null
            loading = uid != null
            ready = false
            sending = false
            error = null
            notice = null
            cancelTarget = null
            cancelling = false
            viewing = null
            clearRequestState()

            fun current(): Boolean = !disposed && generation == version && auth.currentUser?.uid == uid

            if (uid == null) {
                error = "Please sign in to send an alert."
                return@AuthStateListener
            }

            // A saved request (sent, or waiting for confirmation) takes over the screen.
            preferences.getString(uid, null)?.let { stored ->
                try {
                    val data = JSONObject(stored)
                    val id = data.getString("requestId")
                    check(UUID.fromString(id).version() == 4)
                    fun idList(name: String): List<String> {
                        val array = data.optJSONArray(name) ?: JSONArray()
                        return List(array.length()) { array.getString(it) }.also { list ->
                            check(list.size <= EmergencyAlertLogic.MAX_RECIPIENTS)
                            check(list.all { it.isNotBlank() && !it.contains("/") && it != "." && it != ".." })
                        }
                    }
                    val ids = idList("contactIds")
                    val smsIds = idList("smsContactIds")
                    check(ids.isNotEmpty() || smsIds.isNotEmpty())
                    requestId = id
                    requestContactIds = ids
                    requestSmsIds = smsIds
                    completed = data.getBoolean("completed")
                    confirmedCount = data.optInt("count", 0)
                    confirmedState = data.optString("state", "")
                    cancelPending = data.optBoolean("cancellationPending", false)
                    check(!cancelPending || (completed && confirmedState != SMS_ONLY_STATE))
                    if (completed && confirmedState == SMS_ONLY_STATE) {
                        // Texts only: there's no server event to confirm.
                        check(ids.isEmpty() && smsIds.isNotEmpty() && confirmedCount == 0)
                    } else if (completed) {
                        check(confirmedState == "active" || confirmedState == "cancelled")
                        check(confirmedCount in 1..ids.distinct().size)
                    }
                    requestHadLocation = data.optBoolean("hadLocation", false)
                    if (!completed && requestHadLocation) {
                        pendingLocation = EmergencyPendingLocationCipher.decrypt(uid, id, data.getString("encryptedLocation"))
                    }
                    if (!completed && data.optBoolean("hadMessage", false)) {
                        pendingMessage = EmergencyPendingLocationCipher.decryptMessage(uid, id, data.getString("encryptedMessage"))
                    }
                } catch (_: Exception) {
                    clearRequestState()
                    loading = false
                    error = "The saved alert request could not be read. Don't clear app data yet; check the existing alert before starting another."
                    return@AuthStateListener
                }
            }

            // This phone's SMS record for the current alert, if any (survives restarts).
            EmergencySmsStore.load(context)

            // Contacts are always loaded: the picker uses them, and the timeline maps uids to names.
            // Both reads fall back to the offline cache, so a text-only alert works with no internet.
            contactsRepository.getContacts(uid) { result ->
                if (!current()) return@getContacts
                result.onSuccess { loaded ->
                    fun finish(message: String?) {
                        if (!current()) return
                        contacts = loaded.filter { it.emergencyContact }.sortedBy { it.name.lowercase() }
                        selectedIds = contacts.filter {
                            EmergencySmsLogic.channels(it.linkedUserId, it.emergencyInAppOptIn,
                                it.emergencySmsRecipient, it.phoneNumber, uid).selectable
                        }.map { it.id }.toSet()
                        savedMessage = message ?: ""
                        loading = false
                        ready = true
                    }
                    db.collection("users").document(uid).collection("emergencySettings").document("preset")
                        .get(Source.DEFAULT)
                        .addOnSuccessListener { settings -> finish(settings.getString("message")) }
                        // Not fatal: a quick message or a written one still works.
                        .addOnFailureListener { finish(null) }
                }.onFailure {
                    loading = false
                    error = "Could not load your contacts. Check your connection and reload."
                }
            }
        }

        auth.addAuthStateListener(listener)
        onDispose {
            disposed = true
            locationToken?.cancel()
            locationToken = null
            permissionOwner = null
            generation++
            auth.removeAuthStateListener(listener)
        }
    }

    // Texts first: they need no internet and don't wait for the server.
    fun sendTexts(send: PendingSend) {
        if (send.smsRecipients.isNotEmpty()) {
            EmergencySmsSender.sendAlert(context, send.uid, send.requestId, send.smsRecipients, send.smsText)
        }
    }

    // A text-only alert has no server event; it's complete once the texts are started.
    fun completeSmsOnly(send: PendingSend) {
        completed = true
        confirmedCount = 0
        confirmedState = SMS_ONLY_STATE
        requestContactIds = emptyList()
        val saved = preferences.edit().putString(send.uid, requestJson(
            id = send.requestId, ids = emptyList(), done = true, state = SMS_ONLY_STATE,
            hadLocation = send.location != null, smsIds = send.smsRecipients.map { it.contactId }
        )).commit()
        if (saved) {
            pendingLocation = null
            pendingMessage = null
        }
    }

    fun sendRequest(send: PendingSend) {
        if (auth.currentUser?.uid != send.uid || sending) return
        val version = generation
        sending = true
        error = null
        notice = null
        alertRepository.sendInAppAlert(
            uid = send.uid,
            requestId = send.requestId,
            contactIds = send.contactIds,
            location = send.location,
            message = send.message
        ) { result ->
            if (generation != version || auth.currentUser?.uid != send.uid) return@sendInAppAlert
            sending = false
            result.onSuccess { response ->
                completed = true
                confirmedCount = response.inAppRecordCount
                confirmedState = response.state
                val saved = preferences.edit().putString(send.uid, requestJson(
                    id = send.requestId, ids = send.contactIds, done = true,
                    count = response.inAppRecordCount, state = response.state,
                    hadLocation = send.location != null
                )).commit()
                if (saved) {
                    pendingLocation = null
                    pendingMessage = null
                } else {
                    error = "The server confirmed the alert, but this phone couldn't save that. Reopening may offer a retry of the same alert, which won't send it twice."
                }
            }
            result.onFailure { failure ->
                val refusal = failure.alertRefusal()
                val named = refusal?.let { r ->
                    EmergencyAlertLogic.refusalMessage(r.reason, contacts.firstOrNull { it.id == r.contactId }?.name)
                }
                if (named != null && requestSmsIds.isNotEmpty()) {
                    // The in-app part was refused (nothing created), but the texts already went.
                    completeSmsOnly(send)
                    error = "$named Your texts were still sent."
                } else if (named != null) {
                    // All or nothing: the server created nothing, so this request can be dropped.
                    preferences.edit().remove(send.uid).commit()
                    clearRequestState()
                    error = named
                } else {
                    error = failure.toEmergencyAlertMessage()
                }
            }
        }
    }

    // Fires when the countdown ends, or immediately if the screen goes away
    // mid-countdown (Quick Exit, Back): leaving must never drop an alert.
    fun fireCountdown() {
        val send = pendingSend.value ?: return
        pendingSend.value = null
        countdown = null
        requestId = send.requestId
        requestContactIds = send.contactIds
        requestSmsIds = send.smsRecipients.map { it.contactId }
        pendingLocation = send.location
        pendingMessage = send.message
        requestHadLocation = send.location != null
        sendTexts(send)
        if (send.contactIds.isEmpty()) completeSmsOnly(send) else sendRequest(send)
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingSend.value?.let { send ->
                pendingSend.value = null
                sendTexts(send)
                // Fire and forget; reopening shows the saved request and retries safely.
                if (send.contactIds.isNotEmpty()) {
                    alertRepository.sendInAppAlert(send.uid, send.requestId, send.contactIds, send.location, send.message) {}
                } else {
                    preferences.edit().putString(send.uid, requestJson(
                        id = send.requestId, ids = emptyList(), done = true, state = SMS_ONLY_STATE,
                        hadLocation = send.location != null, smsIds = send.smsRecipients.map { it.contactId }
                    )).commit()
                }
            }
        }
    }

    LaunchedEffect(countdown) {
        val running = countdown ?: return@LaunchedEffect
        while (!running.isDue(SystemClock.elapsedRealtime())) {
            tick = SystemClock.elapsedRealtime()
            delay(200)
        }
        if (countdown === running) fireCountdown()
    }

    fun startSend() {
        val uid = activeUid
        if (uid == null || auth.currentUser?.uid != uid) {
            error = "Please sign in again."
            return
        }
        val snapshot = if (includeLocation) locationSnapshot else null
        if (includeLocation && (snapshot == null || !hasLocationPermission() ||
                    System.currentTimeMillis() - snapshot.capturedAtMillis !in 0L..120000L)) {
            locationError = "Get a fresh location or turn off location before sending."
            return
        }
        val id = UUID.randomUUID().toString()
        val ticked = readyContacts.filter { it.id in selectedIds }
        val plan = EmergencySmsLogic.plan(ticked.map { it.id to channelsOf(it) })
        val ids = plan.inAppContactIds
        val smsRecipients = ticked.filter { it.id in plan.smsContactIds }
            .map { SmsRecipient(it.id, it.name, it.phoneNumber) }
        val smsText = EmergencySmsLogic.buildSmsText(outgoingMessage, snapshot,
            snapshot?.let { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(Date(it.capturedAtMillis)) })
        val message = overrideMessage?.trim()
        val (encryptedLocation, encryptedMessage) = try {
            snapshot?.let { EmergencyPendingLocationCipher.encrypt(uid, id, it) } to
                    message?.let { EmergencyPendingLocationCipher.encryptMessage(uid, id, it) }
        } catch (_: Exception) {
            error = "Could not securely store the pending alert. Nothing was sent."
            return
        }
        // Saved before the countdown, so the alert survives the app closing.
        val saved = preferences.edit().putString(uid, requestJson(
            id = id, ids = ids, done = false,
            encryptedLocation = encryptedLocation, hadLocation = snapshot != null,
            encryptedMessage = encryptedMessage, smsIds = plan.smsContactIds
        )).commit()
        if (!saved) {
            error = "Could not save the alert on this phone. Nothing was sent."
            return
        }
        error = null
        notice = null
        pendingSend.value = PendingSend(uid, id, ids, snapshot, message, smsRecipients, smsText)
        tick = SystemClock.elapsedRealtime()
        countdown = UndoCountdown(tick)
    }

    fun undoSend() {
        val send = pendingSend.value ?: return
        pendingSend.value = null
        countdown = null
        preferences.edit().remove(send.uid).commit()
        notice = "Alert not sent."
    }

    fun cancelAlert(eventId: String) {
        val uid = activeUid
        if (uid == null || auth.currentUser?.uid != uid || sending || cancelling) return
        val currentEventId = requestId?.let { "${uid}_${it.lowercase()}" }
        val isCurrent = eventId == currentEventId && completed
        // Save the intent for the current alert so reopening offers a safe retry.
        if (isCurrent) {
            val stored = preferences.edit().putString(uid, requestJson(
                id = requestId!!, ids = requestContactIds, done = true,
                count = confirmedCount, state = confirmedState,
                hadLocation = requestHadLocation, cancellationPending = true
            )).commit()
            if (!stored) {
                error = "Could not save the cancellation request. No cancellation was submitted."
                return
            }
            cancelPending = true
        }
        cancelling = true
        error = null
        val version = generation
        alertRepository.cancelInAppAlert(uid, eventId) { result ->
            if (version != generation || auth.currentUser?.uid != uid) return@cancelInAppAlert
            cancelling = false
            result.onSuccess { response ->
                notice = "Alert cancelled. Recipients see it as Cancelled."
                if (isCurrent) {
                    confirmedState = response.state
                    confirmedCount = response.inAppRecordCount
                    val saved = preferences.edit().putString(uid, requestJson(
                        id = requestId!!, ids = requestContactIds, done = true,
                        count = response.inAppRecordCount, state = response.state,
                        hadLocation = requestHadLocation, cancellationPending = false
                    )).commit()
                    cancelPending = !saved
                    if (!saved) error = "Cancellation was confirmed, but this phone couldn't save that. Retry cancellation to save it."
                }
            }.onFailure { error = it.toEmergencyCancellationMessage() }
        }
    }

    cancelTarget?.let { target ->
        AlertDialog(
            modifier = Modifier.trackPrivacyInteraction(),
            onDismissRequest = { cancelTarget = null },
            title = { Text("Cancel this emergency alert?") },
            text = {
                PrivacyDialogFocus()
                Text("Recipients' inboxes show it as Cancelled straight away, and they get a discreet notification. " +
                        "This doesn't erase the message or location, undo what anyone already saw, or confirm that " +
                        "you're safe. It doesn't stop a separate live location-sharing session.")
            },
            confirmButton = {
                TextButton(enabled = !cancelling && !sending, onClick = {
                    cancelTarget = null
                    cancelAlert(target)
                }) { Text("Cancel alert") }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) { Text("Keep alert active") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TextButton(
            onClick = { if (viewing != null) viewing = null else onBack() },
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text(if (viewing != null) "Back to alert" else "Back")
        }

        Text(
            "Send emergency alert",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            "In-app contacts get a discreet notification that looks like a weather update, and the alert " +
                    "appears in their emergency inbox. SMS contacts get a text from your phone number, which " +
                    "works without internet. Email isn't sent yet."
        )

        if (sending || cancelling) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator()
                Spacer(Modifier.width(12.dp))
                Text(if (cancelling) "Cancelling…" else "Sending…")
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        notice?.let { Text(it) }

        val uid = activeUid
        val countdownNow = countdown
        val viewed = viewing

        // This alert's texts: progress, the Messages-app fallback, and the "I'm okay" follow-up.
        @Composable
        fun SmsArea(offerOkay: Boolean, okayLabel: String) {
            val record = currentSms ?: return
            SmsStatusSection(record.alertStatuses, record.okayStatuses)
            val failed = EmergencySmsLogic.needsFallback(record.alertStatuses)
            if (failed.isNotEmpty()) {
                OutlinedButton(
                    onClick = { openMessagesApp(failed.map { it.phone }, record.text) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Text("Send by text instead") }
                Text("Opens your Messages app with the alert ready to send to " +
                        failed.joinToString { it.name.ifBlank { "a contact" } } + ".",
                    style = MaterialTheme.typography.bodySmall)
            }
            if (offerOkay && record.okayStatuses.isEmpty()) {
                Button(
                    onClick = { EmergencySmsSender.sendOkay(context, record.alertKey, record.alertStatuses) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Text(okayLabel) }
                Text("Sends \"${EmergencySmsLogic.OKAY_TEXT}\" to the same contacts.",
                    style = MaterialTheme.typography.bodySmall)
            }
            val okayFailed = EmergencySmsLogic.needsFallback(record.okayStatuses)
            if (okayFailed.isNotEmpty()) {
                OutlinedButton(
                    onClick = { openMessagesApp(okayFailed.map { it.phone }, EmergencySmsLogic.OKAY_TEXT) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Send the update by text instead") }
            }
        }

        // Texts that were saved but never started (the app closed mid-countdown).
        @Composable
        fun StartSavedTexts() {
            if (requestSmsIds.isEmpty() || currentSms != null || uid == null) return
            val recipients = contacts.filter { it.id in requestSmsIds && EmergencySmsLogic.isValidE164(it.phoneNumber) }
                .map { SmsRecipient(it.id, it.name, it.phoneNumber) }
            Text("Texts to ${requestSmsIds.size} contact${if (requestSmsIds.size == 1) "" else "s"} weren't started.")
            Button(
                enabled = recipients.isNotEmpty(),
                onClick = {
                    val text = EmergencySmsLogic.buildSmsText(
                        EmergencyAlertLogic.effectiveMessage(savedMessage, pendingMessage), pendingLocation,
                        pendingLocation?.let { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(Date(it.capturedAtMillis)) })
                    val send = PendingSend(uid, requestId ?: return@Button, requestContactIds, pendingLocation,
                        pendingMessage, recipients, text)
                    sendTexts(send)
                    if (requestContactIds.isEmpty()) completeSmsOnly(send)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) { Text("Send the texts now") }
        }

        when {
            loading -> CircularProgressIndicator()

            // A past alert opened from Recent alerts.
            viewed != null -> {
                SentAlertTimeline(
                    eventId = viewed.eventId,
                    nameFor = ::nameForRecipient,
                    onSummary = { viewingStatus = it?.status }
                )
                if (viewingStatus == "active" && viewed.triggerType == "emergency_button") {
                    OutlinedButton(
                        enabled = !cancelling && !sending,
                        onClick = { cancelTarget = viewed.eventId },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Cancel alert") }
                }
            }

            countdownNow != null -> UndoCountdownCard(
                secondsLeft = countdownNow.secondsLeft(tick),
                recipientCount = pendingSend.value?.let { send ->
                    (send.contactIds + send.smsRecipients.map { it.contactId }).distinct().size
                } ?: 0,
                onUndo = ::undoSend
            )

            // Texts only: no server event, so no in-app timeline or cancel. Works offline.
            completed && uid != null && requestId != null && confirmedState == SMS_ONLY_STATE -> {
                Text(
                    "Texts started to ${requestSmsIds.size} contact${if (requestSmsIds.size == 1) "" else "s"}.",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (requestHadLocation) "They include a map link to your location snapshot. It isn't live tracking."
                    else "They don't include your location.",
                    style = MaterialTheme.typography.bodyMedium
                )
                StartSavedTexts()
                SmsArea(offerOkay = true, okayLabel = "Text them that you're okay")
                Button(
                    onClick = onReturnToCover,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Text("Return to WeatherNow") }
                OutlinedButton(
                    enabled = !sending,
                    onClick = {
                        if (preferences.edit().remove(uid).commit()) {
                            EmergencySmsStore.clear(context)
                            reload++
                        } else error = "Could not prepare a new alert. Please retry."
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Send another alert") }
            }

            completed && uid != null && requestId != null -> {
                val eventId = "${uid}_${requestId!!.lowercase()}"
                val status = liveStatus ?: confirmedState
                Text(
                    if (status == "cancelled") "This alert is cancelled." else "Alert sent to $confirmedCount contact${if (confirmedCount == 1) "" else "s"} in the app.",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (requestHadLocation) "It included a location snapshot. It isn't live tracking."
                    else "It didn't include your location.",
                    style = MaterialTheme.typography.bodyMedium
                )
                SentAlertTimeline(eventId = eventId, nameFor = ::nameForRecipient, onSummary = { liveStatus = it?.status })
                StartSavedTexts()
                // After a confirmed cancel, offer to tell the texted contacts too.
                SmsArea(offerOkay = status == "cancelled" && !cancelPending, okayLabel = "Also text them that you're okay")

                if (cancelPending) {
                    Text("A cancellation is saved but not confirmed. Retry to confirm it.")
                    OutlinedButton(
                        enabled = !cancelling && !sending,
                        onClick = { cancelAlert(eventId) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Retry cancellation") }
                } else if (status == "active") {
                    OutlinedButton(
                        enabled = !cancelling && !sending,
                        onClick = { cancelTarget = eventId },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Cancel alert") }
                }
                Button(
                    onClick = onReturnToCover,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Text("Return to WeatherNow") }
                OutlinedButton(
                    enabled = !sending && !cancelling && !cancelPending,
                    onClick = {
                        if (preferences.edit().remove(uid).commit()) {
                            EmergencySmsStore.clear(context)
                            reload++
                        } else error = "Could not prepare a new alert. Please retry."
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Send another alert") }
                Text(
                    "Sending another alert doesn't cancel this one. It stays in Recent alerts below.",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            requestId != null -> {
                // Texts go out first and don't need the server; show them while it's unconfirmed.
                StartSavedTexts()
                SmsArea(offerOkay = false, okayLabel = "")
                if (requestContactIds.isNotEmpty()) {
                    Text("The in-app alert to ${requestContactIds.size} contact${if (requestContactIds.size == 1) "" else "s"} is saved, but the server hasn't confirmed it yet.")
                    Text("Retry uses the same alert, so it can't be sent twice.")
                    if (requestHadLocation) {
                        Text("Retry keeps the original location snapshot, even if it's older now.")
                        pendingLocation?.let { Text("Captured: ${dateTimeFormat.format(Date(it.capturedAtMillis))}") }
                    }
                    pendingMessage?.let { Text("Message: $it") }
                    Button(
                        enabled = !sending && (!requestHadLocation || pendingLocation != null),
                        onClick = {
                            sendRequest(PendingSend(uid ?: return@Button, requestId!!, requestContactIds,
                                pendingLocation, pendingMessage))
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    ) { Text("Retry same alert") }
                }
            }

            ready -> {
                // ---------------- contacts ----------------
                SectionTitle("Who to alert")
                if (contacts.isEmpty()) {
                    Text("You haven't chosen any emergency contacts. Choose them in Emergency setup.")
                }
                contacts.forEach { contact ->
                    val readiness = EmergencyAlertLogic.readiness(contact.linkedUserId, contact.emergencyInAppOptIn, uid)
                    val channels = channelsOf(contact)
                    val isReady = channels.selectable
                    val checked = isReady && contact.id in selectedIds
                    Card(shape = CardShape, colors = tileColors(), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .toggleable(
                                    value = checked,
                                    enabled = isReady && !sending,
                                    role = Role.Checkbox,
                                    onValueChange = { on ->
                                        selectedIds = if (on) selectedIds + contact.id else selectedIds - contact.id
                                        error = null
                                    }
                                )
                                .padding(horizontal = CardPadding, vertical = 8.dp)
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null, enabled = isReady)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(contact.name.ifBlank { "Unnamed contact" }, style = MaterialTheme.typography.titleSmall)
                                if (isReady) {
                                    // One chip per channel this contact will get.
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (channels.inApp) EmergencyChip("In-app", ChipTone.GOOD, "Channel: in-app alert")
                                        if (channels.sms) EmergencyChip("SMS", ChipTone.GOOD, "Channel: text message")
                                    }
                                } else {
                                    ReadinessChip(readiness)
                                    when (readiness) {
                                        ContactReadiness.NOT_LINKED -> Text("Link in Contacts, or turn on Send SMS in Emergency setup",
                                            style = MaterialTheme.typography.bodySmall)
                                        ContactReadiness.IN_APP_OFF -> Text("Turn on in Emergency setup", style = MaterialTheme.typography.bodySmall)
                                        ContactReadiness.READY -> {}
                                    }
                                }
                            }
                        }
                    }
                }
                val selectedCount = selectedIds.count { id -> readyContacts.any { it.id == id } }
                if (selectedCount > EmergencyAlertLogic.MAX_RECIPIENTS) {
                    Text("Choose up to ${EmergencyAlertLogic.MAX_RECIPIENTS} contacts per alert.", color = MaterialTheme.colorScheme.error)
                }

                // ---------------- message ----------------
                SectionTitle("Message")
                Card(shape = CardShape, colors = tileColors(), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Your saved message", style = MaterialTheme.typography.labelLarge)
                        Text(savedMessage.ifBlank { "No saved message. Pick a quick message or write one below." })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = overrideMessage == null,
                        enabled = savedMessage.isNotBlank(),
                        onClick = { overrideMessage = null },
                        label = { Text("Use saved message") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    EmergencyAlertLogic.QUICK_MESSAGES.forEach { quick ->
                        FilterChip(
                            selected = overrideMessage == quick,
                            onClick = { overrideMessage = quick },
                            label = { Text(quick) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    FilterChip(
                        selected = overrideMessage != null && overrideMessage !in EmergencyAlertLogic.QUICK_MESSAGES,
                        onClick = { overrideMessage = overrideMessage ?: savedMessage },
                        label = { Text("Write my own") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                overrideMessage?.let { text ->
                    OutlinedTextField(
                        value = text,
                        onValueChange = { if (it.length <= EmergencyAlertLogic.MESSAGE_MAX) overrideMessage = it },
                        label = { Text("Message for this alert only") },
                        supportingText = { Text("${text.length}/${EmergencyAlertLogic.MESSAGE_MAX}. Your saved message isn't changed.") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // ---------------- location ----------------
                Card(shape = CardShape, colors = tileColors(), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Include location snapshot", modifier = Modifier.weight(1f))
                            Switch(checked = includeLocation, enabled = !sending, onCheckedChange = { enabled ->
                                includeLocation = enabled
                                locationToken?.cancel()
                                locationToken = null
                                locating = false
                                locationSnapshot = null
                                locationError = null
                            })
                        }
                        Text("Off by default. When included, the snapshot is stored with this alert and visible to everyone you alert. It doesn't start live location sharing.",
                            style = MaterialTheme.typography.bodySmall)
                        if (includeLocation) {
                            locationSnapshot?.let { snapshot ->
                                Text(String.format(Locale.US, "Latitude %.5f, longitude %.5f", snapshot.latitude, snapshot.longitude))
                                Text("Reported accuracy: about ${snapshot.accuracyMeters.toInt()} m")
                                Text("Captured: ${dateTimeFormat.format(Date(snapshot.capturedAtMillis))}")
                            }
                            locationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            if (locating) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(); Spacer(Modifier.width(12.dp)); Text("Getting location…")
                                }
                            }
                            OutlinedButton(
                                enabled = !locating && !sending,
                                onClick = {
                                    if (hasLocationPermission()) fetchLocation()
                                    else {
                                        activeUid?.let { permissionOwner = it to generation }
                                        locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text(if (locationSnapshot == null) "Get location" else "Refresh location") }
                        }
                    }
                }

                // ---------------- send ----------------
                val canSend = !sending && selectedCount in 1..EmergencyAlertLogic.MAX_RECIPIENTS &&
                        EmergencyAlertLogic.isValidMessage(outgoingMessage) && !locating &&
                        (!includeLocation || locationSnapshot != null)
                Button(
                    enabled = canSend,
                    onClick = ::startSend,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)
                ) {
                    Text("Send alert", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    when {
                        selectedCount == 0 -> "Tick at least one Ready contact."
                        !EmergencyAlertLogic.isValidMessage(outgoingMessage) -> "Choose or write a message."
                        else -> "You'll have 5 seconds to undo before it's sent. This doesn't contact emergency services."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }

            else -> Button(onClick = { reload++ }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Reload") }
        }

        // Past alerts, always reachable outside the countdown and a history view.
        if (uid != null && countdownNow == null && viewed == null && !loading) {
            RecentAlertsSection(uid = uid) { alert ->
                viewingStatus = alert.status
                viewing = alert
            }
        }

        Text(
            "Back and Quick Exit leave this screen. They don't cancel an alert already sent.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(QuickExitClearance))
    }
}
