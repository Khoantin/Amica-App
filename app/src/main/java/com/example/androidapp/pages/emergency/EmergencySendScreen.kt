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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import com.example.androidapp.ui.theme.AmicaTeal
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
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
import com.example.androidapp.data.EmergencyDispatcher
import com.example.androidapp.data.EmergencyLocationSnapshot
import com.example.androidapp.data.EmergencyPendingRequest
import com.example.androidapp.data.EmergencyPendingStore
import com.example.androidapp.data.PreparedAlert
import com.example.androidapp.data.SentAlertSummary
import com.example.androidapp.data.EmergencySmsSender
import com.example.androidapp.data.EmergencySmsStore
import com.example.androidapp.data.SmsAlertRecord
import com.example.androidapp.data.SmsRecipient
import com.example.androidapp.security.LocalPrivacyExternalInteraction
import com.example.androidapp.connectivity.Connectivity
import com.example.androidapp.data.EmergencySetupRules
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.collectAsState
import com.example.androidapp.data.TrustedContact
import com.example.androidapp.data.TrustedContactRepository
import com.example.androidapp.data.alertRefusal
import com.example.androidapp.data.toEmergencyAlertMessage
import com.example.androidapp.data.toSendFailure
import com.example.androidapp.data.toEmergencyCancellationMessage
import com.example.androidapp.pages.admin.CardPadding
import com.example.androidapp.pages.admin.CardShape
import com.example.androidapp.pages.admin.QuickExitClearance
import com.example.androidapp.pages.admin.SectionTitle
import com.example.androidapp.pages.admin.tileColors
import com.example.androidapp.ui.components.AmicaCard
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaEmergencyButton
import com.example.androidapp.ui.components.AmicaEmptyCard
import com.example.androidapp.ui.components.AmicaErrorText
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaLoading
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaSectionTitle
import com.example.androidapp.ui.components.AmicaSwitchRow
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTopBar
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
import java.util.Date
import java.util.Locale
import java.util.UUID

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

    var activeUid by remember { mutableStateOf<String?>(null) }
    var generation by remember { mutableStateOf(0) }
    var reload by remember { mutableStateOf(0) }

    // Emergency contacts (any readiness) and the ones ticked for this alert.
    var contacts by remember { mutableStateOf<List<TrustedContact>>(emptyList()) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var savedMessage by remember { mutableStateOf("") }
    var overrideMessage by remember { mutableStateOf<String?>(null) }
    var messageOptionsOpen by remember { mutableStateOf(false) }
    var recentOpen by remember { mutableStateOf(false) }

    var loading by remember { mutableStateOf(true) }
    var ready by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var savedNote by remember { mutableStateOf<String?>(null) }

    // The current alert, as saved on this phone.
    var request by remember { mutableStateOf<EmergencyPendingRequest?>(null) }
    val requestChanges by EmergencyPendingStore.changes.collectAsState()
    val smsRecord by EmergencySmsStore.record.collectAsState()
    val duressChanges by DuressSession.changes.collectAsState()
    var liveStatus by remember { mutableStateOf<String?>(null) }

    var cancelTarget by remember { mutableStateOf<String?>(null) }
    var cancelling by remember { mutableStateOf(false) }
    // Numbers and text waiting for "they may already have it" to be confirmed.
    var confirmFallback by remember { mutableStateOf<Pair<List<String>, String>?>(null) }
    var viewing by remember { mutableStateOf<SentAlertSummary?>(null) }
    var viewingStatus by remember { mutableStateOf<String?>(null) }

    // Undo countdown: elapsedRealtime, so a clock change can't stretch it.
    var countdown by remember { mutableStateOf<UndoCountdown?>(null) }
    var tick by remember { mutableLongStateOf(0L) }
    val pendingSend = remember { object { var value: PreparedAlert? = null } }

    var includeLocation by remember { mutableStateOf(false) }
    var locationSnapshot by remember { mutableStateOf<EmergencyLocationSnapshot?>(null) }
    var locating by remember { mutableStateOf(false) }
    var locationError by remember { mutableStateOf<String?>(null) }
    var locationToken by remember { mutableStateOf<CancellationTokenSource?>(null) }
    var permissionOwner by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val locationClient = remember(context) { LocationServices.getFusedLocationProviderClient(context) }

    fun channelsOf(contact: TrustedContact) = EmergencyDispatcher.channelsOf(contact, activeUid)
    // Selectable: in-app Ready, SMS-ready, or both.
    val readyContacts = contacts.filter { channelsOf(it).selectable }
    val outgoingMessage = EmergencyAlertLogic.effectiveMessage(savedMessage, overrideMessage)

    // This alert's texts, if the stored SMS record belongs to it and to this account.
    val currentSms = smsRecord?.takeIf { it.uid == activeUid && it.alertKey == request?.requestId }
    val connectivity by Connectivity.state.collectAsState()

    // SEND_SMS is asked for just before texts are needed. Holds what to do after the answer.
    var afterSmsAnswer by remember { mutableStateOf<(() -> Unit)?>(null) }
    var smsRefused by remember { mutableStateOf<(() -> Unit)?>(null) }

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

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        externalInteraction(false)
        val action = afterSmsAnswer
        afterSmsAnswer = null
        if (granted) action?.invoke() else smsRefused = action
    }

    /** Runs [action], asking for SEND_SMS first if texts need it. A refusal warns and lets the user choose. */
    fun withSmsPermission(smsContactIds: Collection<String>, action: () -> Unit) {
        if (!EmergencySmsLogic.needsPermission(smsContactIds, EmergencySmsSender.hasPermission(context))) {
            action()
            return
        }
        afterSmsAnswer = action
        // The system dialog takes focus; don't let the privacy guard exit.
        externalInteraction(true)
        try {
            smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
        } catch (_: Exception) {
            externalInteraction(false)
            afterSmsAnswer = null
            smsRefused = action
        }
    }

    fun nameForRecipient(uid: String): String =
        contacts.firstOrNull { it.linkedUserId == uid }?.name?.takeIf { it.isNotBlank() } ?: "A contact"

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun fetchLocation() {
        val uid = activeUid ?: return
        if (!includeLocation || request != null || auth.currentUser?.uid != uid) return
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
                locationToken === token && includeLocation && request == null
        try {
            val locationRequest = CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                .setMaxUpdateAgeMillis(30000L)
                .setDurationMillis(20000L)
                .build()
            locationClient.getCurrentLocation(locationRequest, token.token)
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

    fun clearRequestState() {
        request = null
        liveStatus = null
    }

    // Follow the saved request: texts starting, or a hidden trigger still retrying.
    LaunchedEffect(requestChanges) {
        val uid = activeUid ?: return@LaunchedEffect
        if (countdown != null) return@LaunchedEffect
        runCatching { shownRequest(uid, EmergencyPendingStore.load(context, uid), request?.requestId) }.onSuccess { saved ->
            if (saved?.requestId != request?.requestId) liveStatus = null
            request = saved
        }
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
            afterSmsAnswer = null
            smsRefused = null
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
            try {
                request = shownRequest(uid, EmergencyPendingStore.load(context, uid), shownId = null)
            } catch (_: Exception) {
                // Never blocks the screen: the record is kept aside, and the alert's real state comes from the server.
                clearRequestState()
                val unreadableId = EmergencyPendingStore.setAsideUnreadable(context, uid)
                if (unreadableId != null && !DuressSession.active) {
                    viewing = SentAlertSummary("${uid}_${unreadableId.lowercase()}", status = null, triggerType = null,
                        startedAtMillis = null, recipientCount = 0, message = null)
                }
                notice = "This phone couldn't fully read its last alert, so it's shown from the server. " +
                        "It stays in Recent alerts. You can go back to send a new alert."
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
                            EmergencyDispatcher.channelsOf(it, uid).selectable
                        }.map { it.id }.toSet()
                        savedMessage = message ?: ""
                        loading = false
                        ready = true
                    }
                    db.collection("users").document(uid).collection("emergencySettings").document("preset")
                        .get(Source.DEFAULT)
                        .addOnSuccessListener { settings ->
                            savedNote = EmergencySetupRules.loadedNote(settings.metadata.isFromCache)
                            finish(settings.getString("message"))
                        }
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

    // A text-only alert has no server event; it's complete once the texts are started.
    fun completeSmsOnly(sent: EmergencyPendingRequest) {
        val done = sent.asSmsOnly()
        request = done
        EmergencyPendingStore.save(context, done)
    }

    fun sendRequest(sent: EmergencyPendingRequest) {
        if (auth.currentUser?.uid != sent.uid || sending) return
        val version = generation
        sending = true
        error = null
        notice = null
        EmergencyDispatcher.submit(context, sent, alertRepository) { result, savedOnPhone ->
            if (generation != version || auth.currentUser?.uid != sent.uid) return@submit
            sending = false
            result.onSuccess { done ->
                request = done
                if (!savedOnPhone) {
                    error = "The server confirmed the alert, but this phone couldn't save that. Reopening may offer a retry of the same alert, which won't send it twice."
                }
            }
            result.onFailure { failure ->
                val refusal = failure.alertRefusal()
                val named = refusal?.let { r ->
                    EmergencyAlertLogic.refusalMessage(r.reason, contacts.firstOrNull { it.id == r.contactId }?.name)
                }
                if (named != null && sent.smsContactIds.isNotEmpty()) {
                    // The in-app part was refused (nothing created); the texts are a separate part.
                    val texts = EmergencySmsStore.record.value?.takeIf { it.alertKey == sent.requestId }
                    completeSmsOnly(sent)
                    error = texts?.let { "$named ${EmergencySmsLogic.resultHeading(it.alertStatuses)}" } ?: named
                } else if (named != null) {
                    // All or nothing: the server created nothing, so this request can be dropped.
                    EmergencyPendingStore.remove(context, sent.uid)
                    clearRequestState()
                    error = named
                } else {
                    // Mirrors what the dispatcher saved: queued for signal, or needs the person.
                    val queued = OfflineQueueLogic.queues(failure.toSendFailure())
                    request = sent.copy(waitingForSignal = queued)
                    error = if (OfflineAlertLogic.waitsQuietly(queued, Connectivity.state.value.internet)) null
                    else failure.toEmergencyAlertMessage()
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
        request = send.request
        EmergencyDispatcher.sendTexts(context, send)
        if (!send.request.callsServer) completeSmsOnly(send.request) else sendRequest(send.request)
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingSend.value?.let { send ->
                pendingSend.value = null
                // Reopening shows the saved request and can retry it safely.
                EmergencyDispatcher.sendUnattended(context, send, alertRepository)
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
        val (plan, smsRecipients) = EmergencyDispatcher.planFor(ticked, uid)
        val smsText = EmergencySmsLogic.buildSmsText(outgoingMessage, snapshot, EmergencyDispatcher.timeText(snapshot))
        val message = overrideMessage?.trim()
        val sent = EmergencyPendingRequest(
            uid = uid, requestId = id, contactIds = plan.inAppContactIds, smsContactIds = plan.smsContactIds,
            emailContactIds = plan.emailContactIds, hadLocation = snapshot != null, location = snapshot, message = message,
            pressedAtMillis = System.currentTimeMillis()
        )
        // Saved before the countdown, so the alert survives the app closing.
        if (!EmergencyPendingStore.save(context, sent)) {
            error = "Could not securely save the alert on this phone. Nothing was sent."
            return
        }
        error = null
        notice = null
        pendingSend.value = PreparedAlert(sent, smsRecipients, smsText)
        tick = SystemClock.elapsedRealtime()
        countdown = UndoCountdown(tick)
    }

    fun undoSend() {
        val send = pendingSend.value ?: return
        pendingSend.value = null
        countdown = null
        EmergencyPendingStore.remove(context, send.request.uid)
        notice = "Alert not sent."
    }

    fun cancelAlert(eventId: String) {
        val uid = activeUid
        if (uid == null || auth.currentUser?.uid != uid || sending || cancelling) return
        if (DuressSession.active) {
            // Looks the same as a real cancel, and changes nothing here or on the server.
            DuressSession.pretendCancel(eventId)
            error = null
            notice = "Alert cancelled. Recipients see it as Cancelled."
            return
        }
        // Only a server alert takes the result: texts only have no server state to confirm.
        val current = request?.takeIf {
            it.completed && it.eventId == eventId && it.callsServer && it.state != EmergencyPendingRequest.STATE_SMS_ONLY
        }
        // Save the intent for the current alert so reopening offers a safe retry.
        if (current != null) {
            val intent = current.copy(cancellationPending = true)
            if (!EmergencyPendingStore.save(context, intent)) {
                error = "Could not save the cancellation request. No cancellation was submitted."
                return
            }
            request = intent
        }
        cancelling = true
        error = null
        val version = generation
        alertRepository.cancelInAppAlert(uid, eventId) { result ->
            if (version != generation || auth.currentUser?.uid != uid) return@cancelInAppAlert
            cancelling = false
            result.onSuccess { response ->
                notice = "Alert cancelled. Recipients see it as Cancelled."
                if (current != null) {
                    val done = current.confirmed(response.state, response.inAppRecordCount).copy(cancellationPending = false)
                    if (EmergencyPendingStore.save(context, done)) request = done
                    else error = "Cancellation was confirmed, but this phone couldn't save that. Retry cancellation to save it."
                }
            }.onFailure { error = it.toEmergencyCancellationMessage() }
        }
    }

    smsRefused?.let { action ->
        AlertDialog(
            modifier = Modifier.trackPrivacyInteraction(),
            onDismissRequest = { smsRefused = null },
            title = { Text("Texts can't be sent") },
            text = {
                PrivacyDialogFocus()
                Text(EmergencySmsLogic.PERMISSION_WARNING + " If you continue, in-app alerts still go, and you can then " +
                        "send the text from your Messages app.")
            },
            confirmButton = {
                TextButton(onClick = {
                    smsRefused = null
                    action()
                }) { Text("Continue without texts") }
            },
            dismissButton = {
                TextButton(onClick = { smsRefused = null }) { Text("Go back") }
            }
        )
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

    AmicaScreen(verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
        AmicaTopBar(
            title = "Send emergency alert",
            onBack = { if (viewing != null) viewing = null else onBack() },
            backDescription = if (viewing != null) "Back to alert" else "Back"
        )
        OfflineBanner("emergencySend")
        savedNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        Text(
            "In-app alerts appear in the emergency inbox with a discreet weather notification. " +
                    "SMS is sent from your phone number and works without internet.",
            style = AmicaText.Subtitle
        )

        if (sending || cancelling) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator()
                Spacer(Modifier.width(12.dp))
                Text(if (cancelling) "Cancelling…" else "Sending…")
            }
        }
        error?.let { AmicaErrorText(it) }
        notice?.let { AmicaCard { Text(it, style = AmicaText.Body) } }

        val uid = activeUid
        val countdownNow = countdown
        val viewed = viewing

        // This alert's texts: progress, the Messages-app fallback, and the "I'm okay" follow-up.
        @Composable
        fun SmsArea(offerOkay: Boolean, okayLabel: String, heading: Boolean = true) {
            val record = currentSms ?: return
            if (heading) {
                Text(
                    EmergencySmsLogic.resultHeading(record.alertStatuses),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (EmergencySmsLogic.allFailed(record.alertStatuses)) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onBackground
                )
            }
            fun fallback(phones: List<String>, text: String) {
                EmergencySmsStore.markFallbackOpened(context, record.alertKey)
                openMessagesApp(phones, text)
            }
            val okayStatuses = remember(record, duressChanges) {
                if (DuressSession.isPretendOkay(record.alertKey)) pretendOkay(record.alertStatuses) else record.okayStatuses
            }
            SmsStatusSection(record.alertStatuses, okayStatuses)
            val failed = EmergencySmsLogic.needsFallback(record.alertStatuses)
            if (failed.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        val phones = failed.map { it.phone }
                        if (EmergencySmsLogic.fallbackNeedsWarning(failed, record.fallbackOpened)) confirmFallback = phones to record.text
                        else fallback(phones, record.text)
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Text("Send by text instead") }
                Text("Opens your Messages app with the alert ready to send to " +
                        failed.joinToString { it.name.ifBlank { "a contact" } } + ".",
                    style = MaterialTheme.typography.bodySmall)
            }
            if (offerOkay && okayStatuses.isEmpty()) {
                Button(
                    onClick = { EmergencySmsSender.sendOkay(context, record.alertKey, record.alertStatuses) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Text(okayLabel) }
                Text("Sends \"${EmergencySmsLogic.OKAY_TEXT}\" to the contacts you texted.",
                    style = MaterialTheme.typography.bodySmall)
            }
            val okayFailed = EmergencySmsLogic.needsFallback(okayStatuses)
            if (okayFailed.isNotEmpty()) {
                OutlinedButton(
                    onClick = { openMessagesApp(okayFailed.map { it.phone }, EmergencySmsLogic.OKAY_TEXT) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Send the update by text instead") }
            }
        }

        // Texts that were saved but never started (the app closed mid-countdown), or
        // that started but whose result this phone no longer has.
        @Composable
        fun StartSavedTexts() {
            val saved = request ?: return
            if (saved.smsContactIds.isEmpty() || currentSms != null) return
            val recipients = EmergencySmsLogic.mergeByPhone(contacts
                .filter { it.id in saved.smsContactIds && EmergencySmsLogic.isValidE164(it.phoneNumber) }
                .map { SmsRecipient(it.id, it.name, it.phoneNumber) })
            val text = EmergencySmsLogic.buildSmsText(
                EmergencyAlertLogic.effectiveMessage(savedMessage, saved.message), saved.location,
                EmergencyDispatcher.timeText(saved.location))
            val who = "${saved.smsContactIds.size} contact${if (saved.smsContactIds.size == 1) "" else "s"}"
            if (saved.textsStarted) {
                Text("Texts to $who were started, but this phone has no record of the result. They may or may not have been sent.")
                OutlinedButton(
                    enabled = recipients.isNotEmpty() && text.isNotBlank(),
                    onClick = { confirmFallback = recipients.map { it.phone } to text },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Text("Send by text instead") }
            } else {
                Text("Texts to $who weren't started.")
                Button(
                    enabled = recipients.isNotEmpty() && text.isNotBlank(),
                    onClick = {
                        // Asked first: an alert's texts can only be started once.
                        withSmsPermission(saved.smsContactIds) {
                            EmergencyDispatcher.sendTexts(context, PreparedAlert(saved, recipients, text))
                            if (!saved.callsServer) completeSmsOnly(saved)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Text("Send the texts now") }
            }
        }

        confirmFallback?.let { (phones, fallbackText) ->
            AlertDialog(
                modifier = Modifier.trackPrivacyInteraction(),
                onDismissRequest = { confirmFallback = null },
                title = { Text("They may already have this text") },
                text = {
                    PrivacyDialogFocus()
                    Text("A text for this alert may already have been sent. Sending it again could give your contacts the same message twice.")
                },
                confirmButton = {
                    TextButton(onClick = {
                        confirmFallback = null
                        request?.let { EmergencySmsStore.markFallbackOpened(context, it.requestId) }
                        openMessagesApp(phones, fallbackText)
                    }) { Text("Send anyway") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmFallback = null }) { Text("Don't send") }
                }
            )
        }

        val current = request
        if (viewed == null && countdownNow == null) {
            // "Texts sent 9:31 · In-app alert waiting for signal… · Sent 9:42 ✓". Hidden with the request in a duress session.
            OfflineAlertLogic.timeline(current, currentSms, sending,
                time = { timeFormat.format(Date(it)) }, dateTime = { dateTimeFormat.format(Date(it)) })?.let {
                Text(it, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            if (OfflineAlertLogic.shows911(connectivity.reach, currentSms, current?.requestId)) NoServiceCard()
        }
        when {
            loading -> AmicaLoading(text = "Loading emergency alert…")

            // A past alert opened from Recent alerts.
            viewed != null -> {
                SentAlertTimeline(
                    eventId = viewed.eventId,
                    nameFor = ::nameForRecipient,
                    onSummary = { viewingStatus = it?.status }
                )
                // Voice sessions written by earlier versions have no message and can't be cancelled here.
                if (viewingStatus == "active" &&
                    (viewed.triggerType != AlertTrigger.VOICE_DURESS || viewed.message != null)) {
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
                    (send.request.contactIds + send.smsRecipients.map { it.contactId }).distinct().size
                } ?: 0,
                onUndo = ::undoSend
            )

            // Texts only: no server event, so no in-app timeline or cancel. Works offline.
            current != null && uid != null && current.completed && current.state == EmergencyPendingRequest.STATE_SMS_ONLY -> {
                val failed = currentSms?.let { EmergencySmsLogic.allFailed(it.alertStatuses) } == true
                Text(
                    when {
                        currentSms != null -> EmergencySmsLogic.resultHeading(currentSms.alertStatuses)
                        current.textsStarted -> "The texts may not have been sent."
                        else -> "The texts haven't been sent yet."
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground
                )
                if (!failed) {
                    Text(
                        if (current.hadLocation) "They include a map link to your location snapshot. It isn't live tracking."
                        else "They don't include your location.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                StartSavedTexts()
                EscalationLogic.textOnlyCard(current, currentSms, rememberNow(), TEXT_ONLY_CARD_MILLIS)
                    ?.let { EscalationCardView(it) }
                SmsArea(offerOkay = true, okayLabel = "Text them that you're okay", heading = false)
                Button(
                    onClick = onReturnToCover,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Text("Return to WeatherNow") }
                OutlinedButton(
                    enabled = !sending,
                    onClick = {
                        if (EmergencyPendingStore.remove(context, uid)) {
                            EmergencySmsStore.clear(context)
                            reload++
                        } else error = "Could not prepare a new alert. Please retry."
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Send another alert") }
            }

            current != null && uid != null && current.completed -> {
                val eventId = current.eventId
                val status = liveStatus ?: current.state
                val reached = AlertRecipientsLogic.of(current, currentSms?.alertStatuses.orEmpty(),
                    { id -> contacts.firstOrNull { it.id == id }?.name.orEmpty() })
                Text(
                    when {
                        status == "cancelled" -> "This alert is cancelled."
                        reached?.headline != null -> "${reached.headline}."
                        else -> "Alert sent to ${current.count} contact${if (current.count == 1) "" else "s"} in the app."
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (current.hadLocation) "It included a location snapshot. It isn't live tracking."
                    else "It didn't include your location.",
                    style = MaterialTheme.typography.bodyMedium
                )
                SentAlertTimeline(eventId = eventId, nameFor = ::nameForRecipient, onSummary = { liveStatus = it?.status })
                StartSavedTexts()
                // After a confirmed cancel, offer to tell the texted contacts too. The headline says how the texts went.
                SmsArea(offerOkay = status == "cancelled" && !current.cancellationPending,
                    okayLabel = "Also text them that you're okay", heading = status == "cancelled")
                EmailStatusSection(reached?.emails.orEmpty(), cancelled = status == "cancelled",
                    time = { timeFormat.format(Date(it)) })

                if (current.cancellationPending) {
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
                    enabled = !sending && !cancelling && !current.cancellationPending,
                    onClick = {
                        if (EmergencyPendingStore.remove(context, uid)) {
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

            current != null -> {
                // Texts go out first and don't need the server; show them while it's unconfirmed.
                StartSavedTexts()
                SmsArea(offerOkay = false, okayLabel = "")
                if (current.callsServer) {
                    val quiet = OfflineAlertLogic.waitsQuietly(current.waitingForSignal, connectivity.internet)
                    Text(OfflineAlertLogic.unconfirmedText(current, connectivity.internet))
                    Text("Retry uses the same alert, so it can't be sent twice.")
                    if (current.hadLocation) {
                        Text("Retry keeps the original location snapshot, even if it's older now.")
                        current.location?.let { Text("Captured: ${dateTimeFormat.format(Date(it.capturedAtMillis))}") }
                    }
                    current.message?.let { Text("Message: $it") }
                    val canRetry = !sending && (!current.hadLocation || current.location != null)
                    // Waiting for signal it goes by itself, so Retry is only a secondary option.
                    if (quiet) AmicaSecondaryButton(text = "Retry same alert", enabled = canRetry, onClick = { sendRequest(current) })
                    else AmicaPrimaryButton(text = "Retry same alert", enabled = canRetry, onClick = { sendRequest(current) })
                }
            }

            ready -> {
                // ---------------- contacts ----------------
                val selectedCount = selectedIds.count { id -> readyContacts.any { it.id == id } }
                Surface(color = AmicaTeal, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Recipients", style = AmicaText.Section, color = Color.White, modifier = Modifier.weight(1f))
                        Text("$selectedCount / ${EmergencyAlertLogic.MAX_RECIPIENTS}", style = AmicaText.Label, color = Color.White)
                    }
                }
                if (contacts.isEmpty()) {
                    AmicaEmptyCard("You haven't chosen any emergency contacts. Choose them in Emergency setup.")
                }
                contacts.forEach { contact ->
                    val readiness = EmergencyAlertLogic.readiness(contact.linkedUserId, contact.emergencyInAppOptIn, uid)
                    val channels = channelsOf(contact)
                    val isReady = channels.selectable
                    val checked = isReady && contact.id in selectedIds
                    Surface(
                        color = if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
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
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null, enabled = isReady)
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(40.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(contact.name.trim().firstOrNull()?.uppercase() ?: "?", style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(contact.name.ifBlank { "Unnamed contact" }, style = AmicaText.CardTitle)
                                if (isReady) {
                                    // One chip per channel this contact will get.
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (channels.inApp) EmergencyChip("In-app", ChipTone.GOOD, "Channel: in-app alert")
                                        if (channels.sms) EmergencyChip("SMS", ChipTone.GOOD, "Channel: text message")
                                        if (channels.email) EmergencyChip("Email", ChipTone.GOOD, "Channel: email, needs internet")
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
                if (readyContacts.any { it.id in selectedIds && channelsOf(it).email }) {
                    Text(EmergencySmsLogic.EMAIL_NOTE, style = MaterialTheme.typography.bodySmall)
                }
                if (selectedCount > EmergencyAlertLogic.MAX_RECIPIENTS) {
                    Text("Choose up to ${EmergencyAlertLogic.MAX_RECIPIENTS} contacts per alert.", color = MaterialTheme.colorScheme.error)
                }

                // ---------------- message ----------------
                AmicaSectionTitle("Emergency Message")
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Message for this alert", style = AmicaText.Label)
                        Text(outgoingMessage.ifBlank { "Choose or write a message." }, style = AmicaText.Body)
                        TextButton(onClick = { messageOptionsOpen = !messageOptionsOpen }) {
                            Text(if (messageOptionsOpen) "Hide message options" else "Change message")
                        }
                    }
                }
                if (messageOptionsOpen) {
                Text("Choose a message for this alert", style = AmicaText.Caption)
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
                    AmicaTextField(
                        value = text,
                        onValueChange = { if (it.length <= EmergencyAlertLogic.MESSAGE_MAX) overrideMessage = it },
                        label = "Message for this alert only",
                        supportingText = "${text.length}/${EmergencyAlertLogic.MESSAGE_MAX}. Your saved message isn't changed.",
                        singleLine = false,
                        minLines = 2
                    )
                }

                }

                // ---------------- location ----------------
                AmicaSectionTitle("Location")
                AmicaCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Location snapshot", style = AmicaText.CardTitle)
                        }
                        AmicaSwitchRow(
                            title = "Include location snapshot",
                            checked = includeLocation,
                            enabled = !sending,
                            onCheckedChange = { enabled ->
                                includeLocation = enabled
                                locationToken?.cancel()
                                locationToken = null
                                locating = false
                                locationSnapshot = null
                                locationError = null
                            }
                        )
                        Text("Off by default. When included, the snapshot is stored with this alert and visible to everyone you alert. It doesn't start live location sharing.",
                            style = AmicaText.CardBody)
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
                AmicaSectionTitle("Review and send")
                AmicaCard {
                    Text("Recipients", style = AmicaText.Label)
                    Text(
                        readyContacts.filter { it.id in selectedIds }.joinToString { it.name.ifBlank { "Unnamed contact" } }
                            .ifEmpty { "No contacts selected" },
                        style = AmicaText.Body
                    )
                    Text("Location", style = AmicaText.Label)
                    Text(
                        when {
                            !includeLocation -> "Not included"
                            locationSnapshot == null -> "Snapshot not available yet"
                            else -> "Snapshot captured ${dateTimeFormat.format(Date(locationSnapshot!!.capturedAtMillis))}"
                        },
                        style = AmicaText.CardBody
                    )
                }
                val canSend = !sending && selectedCount in 1..EmergencyAlertLogic.MAX_RECIPIENTS &&
                        EmergencyAlertLogic.isValidMessage(outgoingMessage) && !locating &&
                        (!includeLocation || locationSnapshot != null)
                AmicaEmergencyButton(
                    text = "Send alert",
                    enabled = canSend,
                    onClick = {
                        withSmsPermission(readyContacts.filter { it.id in selectedIds && channelsOf(it).sms }.map { it.id }) {
                            startSend()
                        }
                    },
                    minHeight = 72.dp
                )
                Text(
                    when {
                        selectedCount == 0 -> "Select at least one available contact."
                        selectedCount > EmergencyAlertLogic.MAX_RECIPIENTS -> "Choose no more than ${EmergencyAlertLogic.MAX_RECIPIENTS} contacts."
                        !EmergencyAlertLogic.isValidMessage(outgoingMessage) -> "Choose or write a message."
                        locating -> "Wait for your location snapshot."
                        includeLocation && locationSnapshot == null -> "Get a location snapshot or turn location off."
                        else -> "You'll have 5 seconds to undo before it's sent. This doesn't contact emergency services."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }

            else -> Button(onClick = { reload++ }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Reload") }
        }

        // Past alerts, always reachable outside the countdown and a history view.
        if (uid != null && countdownNow == null && viewed == null && !loading) {
            OutlinedButton(onClick = { recentOpen = !recentOpen }, modifier = Modifier.fillMaxWidth()) {
                Text(if (recentOpen) "Hide recent alerts" else "Recent alerts")
            }
            // Texts never reach the server, so only the alert saved on this phone has a text count.
            if (recentOpen) RecentAlertsSection(uid = uid, textsFor = { id ->
                current?.takeIf { it.eventId == id && !DuressSession.hidesRequest(it) }?.smsContactIds?.size
            }) { alert ->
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

/** During a duress session, the alert from before it stands in for one sent during it. */
private fun shownRequest(uid: String, saved: EmergencyPendingRequest?, shownId: String?): EmergencyPendingRequest? =
    if (DuressSession.showsSaved(saved, shownId)) saved
    // Only a finished one: retrying an unfinished one would replace the duress alert and stop its retries.
    else EmergencyPendingStore.fromSnapshot(uid, DuressSession.previousSnapshot)?.takeIf { it.completed }

/** What a pretend "I'm okay" shows: sent to everyone the alert was texted to. */
private fun pretendOkay(alertStatuses: List<SmsContactStatus>): List<SmsContactStatus> =
    alertStatuses.map { it.copy(key = SmsAlertRecord.OKAY_PREFIX + it.contactId, state = SmsState.SENT, reason = null) }
