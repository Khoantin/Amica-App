package com.example.androidapp.pages.emergency

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.androidapp.data.EmergencyAlertRepository
import com.example.androidapp.data.EmergencyLiveRepository
import com.example.androidapp.data.EmergencyLocationSnapshot
import com.example.androidapp.data.InboxAlert
import com.example.androidapp.data.toEmergencyResponseMessage
import com.example.androidapp.pages.admin.CardPadding
import com.example.androidapp.pages.admin.CardShape
import com.example.androidapp.pages.admin.QuickExitClearance
import com.example.androidapp.ui.theme.AndroidAppTheme
import com.google.firebase.auth.FirebaseAuth
import java.util.Date
import java.util.Locale

// "seen" is reported once per alert per app session, per account.
private object SeenReports {
    val reported = mutableSetOf<String>()
}

@Composable
fun EmergencyInboxScreen(onBack: () -> Unit) {
    val auth = remember { FirebaseAuth.getInstance() }
    val repository = remember { EmergencyLiveRepository() }
    var uid by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<InboxAlert>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    DisposableEffect(auth) {
        var registration: com.google.firebase.firestore.ListenerRegistration? = null
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            registration?.remove()
            registration = null
            val current = firebaseAuth.currentUser?.uid
            uid = current
            items = emptyList()
            error = null
            loading = current != null
            if (current == null) {
                error = "Please sign in to view your emergency alerts."
            } else {
                registration = repository.listenInbox(current) { result ->
                    if (auth.currentUser?.uid != current) return@listenInbox
                    loading = false
                    result.onSuccess { items = it; error = null }
                        .onFailure { error = "Unable to load emergency alerts. Check your connection." }
                }
            }
        }
        auth.addAuthStateListener(listener)
        onDispose {
            auth.removeAuthStateListener(listener)
            registration?.remove()
        }
    }

    InboxContent(
        uid = uid,
        items = items,
        loading = loading,
        error = error,
        onBack = onBack
    )
}

@Composable
private fun InboxContent(
    uid: String?,
    items: List<InboxAlert>,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = QuickExitClearance),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text("Back") }
        }
        item {
            Text(
                "Emergency inbox",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() }
            )
        }
        item { OfflineBanner("emergencyInbox") }
        item { Text("Your latest 50 alerts. New alerts and cancellations appear here automatically.") }
        when {
            loading -> item { CircularProgressIndicator() }
            error != null -> item { Text(error, color = MaterialTheme.colorScheme.error) }
            items.isEmpty() -> item { Text("No emergency alerts yet.") }
            else -> items(items, key = { it.eventId }) { alert ->
                InboxAlertCard(uid = uid, alert = alert)
            }
        }
    }
}

/** One alert: who, what, when, where, status, and the response buttons. */
@Composable
private fun InboxAlertCard(uid: String?, alert: InboxAlert) {
    val preview = LocalInspectionMode.current
    // Firebase isn't available in previews.
    val repository = remember { if (preview) null else EmergencyAlertRepository() }
    val live = remember { if (preview) null else EmergencyLiveRepository() }
    var currentResponse by remember(alert.eventId) { mutableStateOf<String?>(null) }
    var cancelledByServer by remember(alert.eventId) { mutableStateOf(false) }
    var busy by remember(alert.eventId) { mutableStateOf(false) }
    var responseError by remember(alert.eventId) { mutableStateOf<String?>(null) }
    val cancelled = alert.status == "cancelled" || cancelledByServer

    // The recipient's own timeline doc holds their current response.
    if (live != null && uid != null) {
        DisposableEffect(alert.eventId, uid) {
            val registration = live.listenOwnTimeline(alert.eventId, uid) { result ->
                result.onSuccess { currentResponse = it?.response }
            }
            onDispose { registration.remove() }
        }
    }

    // Tell the sender it was seen, once per alert per session.
    LaunchedEffect(alert.eventId, uid, cancelled) {
        if (repository == null || uid == null || cancelled) return@LaunchedEffect
        val key = "$uid/${alert.eventId}"
        if (!SeenReports.reported.add(key)) return@LaunchedEffect
        repository.respond(alert.eventId, "seen") { result ->
            result.onSuccess { if (it) cancelledByServer = true }
                .onFailure { SeenReports.reported.remove(key) }
        }
    }

    Card(shape = CardShape, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Alert from ${EmergencyAlertLogic.displaySenderName(alert.senderName)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() }
                )
                AlertStatusChip(if (cancelled) "cancelled" else alert.status ?: "active")
            }
            Text(alert.message, style = MaterialTheme.typography.bodyLarge)
            Text(
                alert.createdAtMillis?.let { dateTimeFormat.format(Date(it)) } ?: "Time unavailable",
                style = MaterialTheme.typography.bodySmall
            )
            alert.remindedAtMillis?.let {
                Text("Reminder sent at ${dateTimeFormat.format(Date(it))}", style = MaterialTheme.typography.bodySmall)
            }
            if (cancelled) {
                Text("The sender cancelled this alert. This doesn't confirm that they're safe.")
                alert.cancelledAtMillis?.let { Text("Cancelled: ${dateTimeFormat.format(Date(it))}") }
            }
            LocationBlock(alert.location, alert.locationInvalid)
            HorizontalDivider()
            ResponseButtons(
                current = currentResponse,
                cancelled = cancelled,
                busy = busy
            ) { response ->
                if (repository == null) return@ResponseButtons
                busy = true
                responseError = null
                repository.respond(alert.eventId, response) { result ->
                    busy = false
                    result.onSuccess { wasCancelled ->
                        if (wasCancelled) cancelledByServer = true else currentResponse = response
                    }.onFailure { responseError = it.toEmergencyResponseMessage() }
                }
            }
            responseError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun LocationBlock(location: EmergencyLocationSnapshot?, invalid: Boolean) {
    if (location == null) {
        Text(
            if (invalid) "Location could not be displayed." else "No location attached.",
            style = MaterialTheme.typography.bodySmall
        )
        return
    }
    Text("Location snapshot", style = MaterialTheme.typography.titleSmall)
    Text("Device-reported position at the time below. This is not live tracking; the sender may have moved.")
    Text(String.format(Locale.US, "Latitude: %.5f\nLongitude: %.5f", location.latitude, location.longitude))
    Text("Reported accuracy: about ${location.accuracyMeters.toInt()} m")
    Text("Captured: ${dateTimeFormat.format(Date(location.capturedAtMillis))}")
}

@Preview(showBackground = true, name = "Inbox: active and cancelled")
@Composable
private fun InboxPreview() {
    val now = 1_790_000_000_000L
    AndroidAppTheme {
        InboxContent(
            uid = null,
            items = listOf(
                InboxAlert("e2", "Sam Rivera", "Please call me", now, true,
                    EmergencyLocationSnapshot(53.5461, -113.4938, 25.0, now), false, "active", null),
                InboxAlert("e1", "", "Please check on me", now - 3_600_000, true, null, false, "cancelled",
                    now - 3_000_000)
            ),
            loading = false,
            error = null,
            onBack = {}
        )
    }
}
