package com.example.androidapp.pages.emergency

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AmicaCream
import com.example.androidapp.ui.theme.AmicaBurntOrange
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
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
import com.example.androidapp.ui.components.AmicaCard
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaEmptyCard
import com.example.androidapp.ui.components.AmicaErrorText
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaLoading
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTheme
import com.example.androidapp.ui.components.AmicaTopBar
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
    var selectedCancelled by remember(uid) { mutableStateOf(false) }
    val activeCount = items.count { it.status == null || it.status == "active" }
    val cancelledCount = items.count { it.status == "cancelled" }
    val otherCount = items.size - activeCount - cancelledCount
    val filtered = items.filter { (it.status == "cancelled") == selectedCancelled }
    AmicaTheme {
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(AmicaCream).safeDrawingPadding(),
            contentPadding = PaddingValues(start = AmicaDimens.ScreenGutter, end = AmicaDimens.ScreenGutter, bottom = AmicaDimens.QuickExitClearance),
            verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)
        ) {
            item {
                AmicaTopBar(title = "Emergency inbox", subtitle = "Your latest 50 alerts update automatically.", onBack = onBack)
            }
            item { OfflineBanner("emergencyInbox") }
            if (!loading && error == null) {
                item {
                    InboxOverview(
                        active = activeCount,
                        cancelled = cancelledCount
                    )
                }
            }
            when {
                loading -> item { AmicaLoading(text = "Loading alerts…") }
                error != null -> item { AmicaCard { AmicaErrorText(error) } }
                else -> {
                    item {
                        InboxTabs(
                            selectedCancelled = selectedCancelled,
                            activeCount = activeCount,
                            cancelledCount = cancelledCount,
                            onSelect = { selectedCancelled = it }
                        )
                    }
                    if (!selectedCancelled && otherCount > 0) {
                        item { Text("$otherCount alert(s) with another status are also shown here.", style = AmicaText.Caption) }
                    }
                    if (filtered.isEmpty()) {
                        item { AmicaEmptyCard(if (selectedCancelled) "No cancelled alerts." else "No active emergency alerts.") }
                    } else {
                        items(filtered, key = { it.eventId }) { alert -> InboxAlertCard(uid = uid, alert = alert) }
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxTabs(selectedCancelled: Boolean, activeCount: Int, cancelledCount: Int, onSelect: (Boolean) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(4.dp).selectableGroup()) {
            listOf(false, true).forEach { cancelled ->
                val selected = selectedCancelled == cancelled
                Surface(
                    color = if (selected) AmicaTeal else Color.Transparent,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f).selectable(
                        selected = selected, role = Role.Tab, onClick = { onSelect(cancelled) }
                    )
                ) {
                    Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            if (cancelled) "Cancelled ($cancelledCount)" else "Active ($activeCount)",
                            style = AmicaText.Label,
                            color = if (selected) Color.White else AmicaTeal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxOverview(active: Int, cancelled: Int) {
    Surface(color = AmicaTeal, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Inbox, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
            Column(Modifier.weight(1f)) {
                Text("Your latest alerts", style = AmicaText.CardTitle, color = Color.White)
                Text("$active active · $cancelled cancelled", style = AmicaText.Body, color = Color.White)
                Text("Counts from the latest 50 inbox records", style = AmicaText.Caption, color = Color.White)
            }
        }
    }
}

/** One alert: who, what, when, where, status, and the response buttons. */
@OptIn(ExperimentalLayoutApi::class)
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
    var cancelledExpanded by remember(alert.eventId) { mutableStateOf(false) }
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

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, AmicaTeal.copy(alpha = 0.12f)),
        modifier = Modifier.fillMaxWidth().drawWithContent {
            drawContent()
            if (!cancelled && (alert.status == null || alert.status == "active")) drawLine(AmicaBurntOrange, androidx.compose.ui.geometry.Offset(2.dp.toPx(), 16.dp.toPx()),
                androidx.compose.ui.geometry.Offset(2.dp.toPx(), size.height - 16.dp.toPx()), strokeWidth = 4.dp.toPx())
        }
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(alert.senderName?.trim()?.firstOrNull()?.uppercase() ?: "?", style = AmicaText.CardTitle)
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        EmergencyAlertLogic.displaySenderName(alert.senderName),
                        style = AmicaText.CardTitle,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(alert.createdAtMillis?.let { dateTimeFormat.format(Date(it)) } ?: "Time unavailable", style = AmicaText.Caption)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AlertStatusChip(if (cancelled) "cancelled" else alert.status ?: "active")
                EmergencyChip(if (alert.read) "Read" else "Unread", if (alert.read) ChipTone.NEUTRAL else ChipTone.WARNING,
                    if (alert.read) "Read alert" else "Unread alert")
            }
            if (cancelled) {
                if (!cancelledExpanded) Text(alert.message, style = AmicaText.CardBody, maxLines = 2, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = { cancelledExpanded = !cancelledExpanded }) {
                    Text(if (cancelledExpanded) "Hide cancelled alert" else "View cancelled alert")
                }
            }
            if (!cancelled || cancelledExpanded) {
            HorizontalDivider()
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Emergency message", style = AmicaText.Label)
                    Text(alert.message, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                }
            }
            alert.remindedAtMillis?.let {
                Text("Reminder · ${dateTimeFormat.format(Date(it))}", style = AmicaText.Caption)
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
    var expanded by remember(location) { mutableStateOf(false) }
    Surface(
        onClick = { expanded = !expanded },
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = AmicaTeal)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Location snapshot · not live", style = AmicaText.CardTitle)
                Text("Captured ${dateTimeFormat.format(Date(location.capturedAtMillis))}", style = AmicaText.CardBody)
            }
            Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = if (expanded) "Collapse location" else "Expand location")
        }
    }
    if (expanded) {
        Text("Device-reported position, not live tracking; the sender may have moved.", style = AmicaText.CardBody)
        Text(String.format(Locale.US, "Latitude: %.5f\nLongitude: %.5f", location.latitude, location.longitude))
        Text("Reported accuracy: about ${location.accuracyMeters.toInt()} m")
        Text("Captured: ${dateTimeFormat.format(Date(location.capturedAtMillis))}")
    }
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
