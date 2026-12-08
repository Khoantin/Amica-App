package com.example.androidapp.pages.emergency

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.data.EmergencyLiveRepository
import com.example.androidapp.data.RecipientTimeline
import com.example.androidapp.data.SentAlertSummary
import com.example.androidapp.pages.admin.CardPadding
import com.example.androidapp.pages.admin.CardShape
import com.example.androidapp.pages.admin.SectionTitle
import com.example.androidapp.pages.admin.tileColors
import com.example.androidapp.ui.components.AmicaCard
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaEmptyCard
import com.example.androidapp.ui.components.AmicaErrorText
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaSectionTitle
import com.example.androidapp.ui.components.AmicaShapes
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.theme.AndroidAppTheme
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

// -----------------------------------------------------------------
// CHIPS
// -----------------------------------------------------------------

enum class ChipTone { GOOD, WARNING, NEUTRAL, DANGER }

private data class ChipColors(val container: Color, val content: Color)

@Composable
private fun chipColors(tone: ChipTone): ChipColors {
    val colors = MaterialTheme.colorScheme
    return when (tone) {
        ChipTone.GOOD -> ChipColors(colors.primaryContainer, colors.onPrimaryContainer)
        ChipTone.WARNING -> ChipColors(colors.tertiaryContainer, colors.onTertiaryContainer)
        ChipTone.NEUTRAL -> ChipColors(colors.secondaryContainer, colors.onSecondaryContainer)
        ChipTone.DANGER -> ChipColors(colors.errorContainer, colors.onErrorContainer)
    }
}

/** Pill label. [description] is what TalkBack reads instead of the bare label. */
@Composable
fun EmergencyChip(label: String, tone: ChipTone, description: String = label) {
    val colors = chipColors(tone)
    Surface(
        shape = CircleShape,
        color = colors.container,
        contentColor = colors.content,
        modifier = Modifier
            .widthIn(max = 220.dp)
            .clearAndSetSemantics { contentDescription = description }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun ReadinessChip(readiness: ContactReadiness) = EmergencyChip(
    label = readiness.label,
    tone = when (readiness) {
        ContactReadiness.READY -> ChipTone.GOOD
        ContactReadiness.NOT_LINKED -> ChipTone.WARNING
        ContactReadiness.IN_APP_OFF -> ChipTone.NEUTRAL
    },
    description = "Status: ${readiness.label}"
)

@Composable
fun AlertStatusChip(status: String?) = EmergencyChip(
    label = EmergencyAlertLogic.eventStatusLabel(status),
    tone = when (status) {
        "active" -> ChipTone.DANGER
        "cancelled" -> ChipTone.NEUTRAL
        else -> ChipTone.WARNING
    },
    description = "Alert status: ${EmergencyAlertLogic.eventStatusLabel(status)}"
)

// -----------------------------------------------------------------
// TIMELINE
// -----------------------------------------------------------------

internal val timeFormat: DateFormat get() = DateFormat.getTimeInstance(DateFormat.SHORT)
internal val dateTimeFormat: DateFormat get() = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)

@Composable
private fun TimelineStepRow(step: TimelineStep) {
    val (icon, tint, stateWord) = when (step.state) {
        StepState.DONE -> Triple(Icons.Outlined.CheckCircle, MaterialTheme.colorScheme.primary, "done")
        StepState.WAITING -> Triple(Icons.Outlined.Schedule, MaterialTheme.colorScheme.onSurfaceVariant, "waiting")
        StepState.PROBLEM -> Triple(Icons.Outlined.ErrorOutline, MaterialTheme.colorScheme.error, "problem")
    }
    val time = step.atMillis?.let { dateTimeFormat.format(Date(it)) }
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(step.title, stateWord, step.detail, time?.let { "at $it" })
                    .joinToString(", ")
            }
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(step.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(step.detail, style = MaterialTheme.typography.bodyMedium)
        }
        time?.let {
            Spacer(Modifier.width(8.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun RecipientTimelineCard(name: String, timeline: RecipientTimeline) {
    AmicaCard(verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, style = AmicaText.CardTitle, modifier = Modifier.weight(1f))
            val response = EmergencyAlertLogic.senderResponseLabel(timeline.response)
            if (response != null) EmergencyChip(response, ChipTone.GOOD, "Response: $response")
        }
        EmergencyAlertLogic.steps(timeline).forEach { TimelineStepRow(it) }
    }
}

/** Stateless body of a sent alert's live timeline, so previews can render it. */
@Composable
fun SentAlertTimelineContent(
    summary: SentAlertSummary?,
    timelines: List<RecipientTimeline>,
    nameFor: (String) -> String,
    error: String?,
    escalation: EscalationCard? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Alert progress",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            AlertStatusChip(summary?.status)
        }
        summary?.startedAtMillis?.let {
            Text("Sent ${dateTimeFormat.format(Date(it))}", style = MaterialTheme.typography.bodySmall)
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        escalation?.let { EscalationCardView(it) }
        // An email-only alert has no in-app recipients, so no details ever come.
        if (timelines.isEmpty() && error == null && summary?.recipientCount != 0) {
            Text("Waiting for delivery details…")
        }
        timelines.forEach { RecipientTimelineCard(nameFor(it.recipientUid), it) }
        Text(EmergencyAlertLogic.HONEST_RESPONSES_LINE, style = MaterialTheme.typography.bodySmall)
    }
}

/** Live timeline of one alert the user sent: its status plus every recipient's steps. */
@Composable
fun SentAlertTimeline(eventId: String, nameFor: (String) -> String, onSummary: (SentAlertSummary?) -> Unit = {}) {
    if (LocalInspectionMode.current) return
    val repository = remember { EmergencyLiveRepository() }
    var summary by remember(eventId) { mutableStateOf<SentAlertSummary?>(null) }
    var timelines by remember(eventId) { mutableStateOf<List<RecipientTimeline>>(emptyList()) }
    var error by remember(eventId) { mutableStateOf<String?>(null) }

    val duressChanges by DuressSession.changes.collectAsState()
    DisposableEffect(eventId) {
        val eventListener = repository.listenSentAlert(eventId) { result ->
            result.onSuccess { summary = it; onSummary(DuressSession.shown(it)) }
        }
        val timelineListener = repository.listenTimeline(eventId) { result ->
            result.onSuccess { timelines = it; error = null }
                .onFailure { error = "Delivery details aren't available right now." }
        }
        onDispose {
            eventListener.remove()
            timelineListener.remove()
        }
    }
    // A pretend cancel during a duress session shows here like a real one.
    val shown = remember(summary, duressChanges) { DuressSession.shown(summary) }
    LaunchedEffect(duressChanges) { if (shown != summary) onSummary(shown) }
    SentAlertTimelineContent(shown, timelines, nameFor, error,
        escalation = EscalationLogic.inAppCard(shown, timelines, rememberNow()))
}

// -----------------------------------------------------------------
// ESCALATION (sender only, after unlocking)
// -----------------------------------------------------------------

private const val NOW_TICK_MILLIS = 10_000L

/** This phone's clock, kept current while it's on screen. */
@Composable
fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(NOW_TICK_MILLIS)
            now = System.currentTimeMillis()
        }
    }
    return now
}

/** The card alone, for an alert whose timeline isn't shown. */
@Composable
fun SentAlertEscalation(eventId: String) {
    if (LocalInspectionMode.current) return
    val repository = remember { EmergencyLiveRepository() }
    var summary by remember(eventId) { mutableStateOf<SentAlertSummary?>(null) }
    var timelines by remember(eventId) { mutableStateOf<List<RecipientTimeline>>(emptyList()) }
    DisposableEffect(eventId) {
        val eventListener = repository.listenSentAlert(eventId) { result -> result.onSuccess { summary = it } }
        val timelineListener = repository.listenTimeline(eventId) { result -> result.onSuccess { timelines = it } }
        onDispose {
            eventListener.remove()
            timelineListener.remove()
        }
    }
    val duressChanges by DuressSession.changes.collectAsState()
    val shown = remember(summary, duressChanges) { DuressSession.shown(summary) }
    EscalationLogic.inAppCard(shown, timelines, rememberNow())?.let { EscalationCardView(it) }
}

@Composable
fun EscalationCardView(card: EscalationCard) {
    val context = LocalContext.current
    var dialError by remember { mutableStateOf(false) }
    Card(
        shape = CardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                card.headline,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
            if (card.remindersSentAt.isNotEmpty()) {
                val times = card.remindersSentAt.joinToString { timeFormat.format(Date(it)) }
                Text(if (card.remindersSentAt.size == 1) "Reminder sent at $times." else "Reminders sent at $times.")
            }
            if (card.suggest911) {
                if (card.headline != EscalationLogic.TEXTS_ONLY) Text("Consider calling 911.", fontWeight = FontWeight.Bold)
                Button(
                    onClick = {
                        // Only opens the dialer. Leaving the app drops it to the cover, as always.
                        dialError = runCatching {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", "911", null)))
                        }.isFailure
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Text("Call 911") }
                Text(
                    if (dialError) "This phone can't open a dialer. Call 911 from another phone."
                    else "Opens your phone's dialer. The call stays in your call history.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

// -----------------------------------------------------------------
// TEXTS (SMS, on this phone only)
// -----------------------------------------------------------------

private fun smsStep(title: String, status: SmsContactStatus): TimelineStep = TimelineStep(
    title = title,
    detail = EmergencySmsLogic.stateLabel(status),
    atMillis = status.updatedAtMillis.takeIf { it > 0 && status.state != SmsState.SENDING },
    state = when (status.state) {
        SmsState.SENDING -> StepState.WAITING
        SmsState.SENT, SmsState.DELIVERED -> StepState.DONE
        SmsState.FAILED -> StepState.PROBLEM
    }
)

/**
 * One card per texted contact: the alert text's progress (Sending, Sent,
 * Delivered, or Failed with a reason), plus the "I'm okay" follow-up if sent.
 */
@Composable
fun SmsStatusSection(alert: List<SmsContactStatus>, okay: List<SmsContactStatus>) {
    if (alert.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Texts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        alert.forEach { status ->
            AmicaCard(verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
                Text(status.name.ifBlank { "A contact" }, style = AmicaText.CardTitle)
                TimelineStepRow(smsStep("SMS", status))
                okay.firstOrNull { it.contactId == status.contactId }?.let {
                    TimelineStepRow(smsStep("\"I'm okay\" text", it))
                }
            }
        }
        Text("Delivered depends on the mobile network sending a report; some never do.",
            style = MaterialTheme.typography.bodySmall)
    }
}

/** The contacts an alert was emailed to, like [SmsStatusSection] for texts. */
@Composable
fun EmailStatusSection(rows: List<EmailRecipientRow>, cancelled: Boolean, time: (Long) -> String) {
    if (rows.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Emails", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        rows.forEach { row ->
            AmicaCard(verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
                Text(row.name, style = AmicaText.CardTitle)
                Text("Sent by email" + (row.sentAtMillis?.let { " · ${time(it)}" } ?: ""), style = AmicaText.Body)
            }
        }
        Text(if (cancelled) AlertRecipientsLogic.EMAIL_OKAY_SENT else AlertRecipientsLogic.EMAIL_OKAY_NOTE,
            style = MaterialTheme.typography.bodySmall)
    }
}

// -----------------------------------------------------------------
// RECENT ALERTS
// -----------------------------------------------------------------

@Composable
fun RecentAlertsContent(
    alerts: List<SentAlertSummary>,
    error: String?,
    onOpen: (SentAlertSummary) -> Unit,
    textsFor: (String) -> Int? = { null }
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AmicaSectionTitle("Recent alerts")
        when {
            error != null -> AmicaErrorText(error)
            alerts.isEmpty() -> AmicaEmptyCard("You haven't sent any alerts yet.")
        }
        alerts.forEach { alert ->
            val time = alert.startedAtMillis?.let { dateTimeFormat.format(Date(it)) } ?: "Time not recorded"
            val kind = when (alert.triggerType) {
                AlertTrigger.VOICE_DURESS -> "Voice alert"
                AlertTrigger.COVER_GESTURE -> "Cover alert"
                AlertTrigger.CHECK_IN -> "Check-in alert"
                else -> "Alert"
            }
            Card(
                shape = AmicaShapes.Card,
                colors = tileColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = AmicaDimens.MinTouchTarget)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Open timeline"
                    ) { onOpen(alert) }
            ) {
                Row(
                    modifier = Modifier.padding(CardPadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("$kind · $time", style = AmicaText.CardTitle)
                        Text(
                            AlertRecipientsLogic.recentLine(alert.recipientCount, textsFor(alert.eventId), alert.emailCount),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    AlertStatusChip(alert.status)
                }
            }
        }
    }
}

/** The signed-in sender's last 20 alerts, live. */
@Composable
fun RecentAlertsSection(uid: String, textsFor: (String) -> Int? = { null }, onOpen: (SentAlertSummary) -> Unit) {
    if (LocalInspectionMode.current) return
    val repository = remember { EmergencyLiveRepository() }
    var alerts by remember(uid) { mutableStateOf<List<SentAlertSummary>>(emptyList()) }
    var error by remember(uid) { mutableStateOf<String?>(null) }
    DisposableEffect(uid) {
        val registration = repository.listenRecentAlerts(uid) { result ->
            result.onSuccess { alerts = it; error = null }
                .onFailure { error = "Recent alerts aren't available right now." }
        }
        onDispose { registration.remove() }
    }
    // During a duress session, what was sent during it isn't listed.
    val duressChanges by DuressSession.changes.collectAsState()
    RecentAlertsContent(remember(alerts, duressChanges) { DuressSession.shown(alerts) }, error, onOpen, textsFor)
}

// -----------------------------------------------------------------
// UNDO COUNTDOWN
// -----------------------------------------------------------------

@Composable
fun UndoCountdownCard(secondsLeft: Int, recipientCount: Int, onUndo: () -> Unit) {
    Card(
        shape = AmicaShapes.Card,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(AmicaDimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Sending to $recipientCount contact${if (recipientCount == 1) "" else "s"} in",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "$secondsLeft",
                fontSize = 64.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = "$secondsLeft seconds"
                }
            )
            AmicaPrimaryButton(
                text = "Undo",
                onClick = onUndo,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
            )
            Text(
                "Leaving this screen sends the alert straight away.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

// -----------------------------------------------------------------
// RECIPIENT RESPONSES
// -----------------------------------------------------------------

/** "I'm calling" / "On my way" / "Can't help right now", with the current choice marked. */
@Composable
fun ResponseButtons(current: String?, cancelled: Boolean, busy: Boolean, onRespond: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Your response", style = AmicaText.CardTitle)
        if (cancelled) {
            Text("This alert was cancelled", style = MaterialTheme.typography.titleSmall)
        }
        BoxWithConstraints {
            if (maxWidth >= 320.dp && LocalDensity.current.fontScale <= 1.15f) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ResponseAction("calling", current, !cancelled && !busy, onRespond, Modifier.weight(1f))
                    ResponseAction("on_my_way", current, !cancelled && !busy, onRespond, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ResponseAction("calling", current, !cancelled && !busy, onRespond)
                    ResponseAction("on_my_way", current, !cancelled && !busy, onRespond)
                }
            }
        }
        ResponseAction("cant_help", current, !cancelled && !busy, onRespond)
        Text(EmergencyAlertLogic.RESPONSE_SHARED_LINE, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ResponseAction(response: String, current: String?, enabled: Boolean, onRespond: (String) -> Unit, modifier: Modifier = Modifier) {
    val label = EmergencyAlertLogic.recipientResponseLabel(response)
    val chosen = response == current
    val icon = when (response) {
        "calling" -> Icons.Outlined.Call
        "on_my_way" -> Icons.AutoMirrored.Outlined.DirectionsWalk
        else -> Icons.Outlined.Block
    }
    val actionModifier = modifier.fillMaxWidth().heightIn(min = 48.dp)
        .semantics { if (chosen) contentDescription = "$label, your current response" }
    if (chosen) {
        AmicaPrimaryButton(text = label, onClick = { onRespond(response) }, enabled = enabled, modifier = actionModifier, icon = icon)
    } else {
        AmicaSecondaryButton(text = label, onClick = { onRespond(response) }, enabled = enabled, modifier = actionModifier, icon = icon)
    }
}

// -----------------------------------------------------------------
// PREVIEWS
// -----------------------------------------------------------------

private val previewNow = 1_790_000_000_000L

@Preview(showBackground = true, name = "Timeline: mixed progress")
@Composable
private fun SentAlertTimelinePreview() {
    AndroidAppTheme {
        Column(Modifier.padding(16.dp)) {
            SentAlertTimelineContent(
                summary = SentAlertSummary("e1", "active", "emergency_button", previewNow, 2, "Please call me"),
                timelines = listOf(
                    RecipientTimeline("bob", previewNow, "sent", previewNow + 2_000, previewNow + 60_000,
                        "on_my_way", previewNow + 90_000),
                    RecipientTimeline("cara", previewNow, "no_device", previewNow + 2_000)
                ),
                nameFor = mapOf("bob" to "Bob", "cara" to "Cara")::getValue,
                error = null
            )
        }
    }
}

@Preview(showBackground = true, name = "Escalation: unanswered, and texts only")
@Composable
private fun EscalationPreview() {
    AndroidAppTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EscalationCardView(EscalationCard(EscalationLogic.NO_RESPONSE, listOf(previewNow, previewNow + 300_000), true))
            EscalationCardView(EscalationCard(EscalationLogic.TEXTS_ONLY, suggest911 = true))
        }
    }
}

@Preview(showBackground = true, name = "Recent alerts")
@Composable
private fun RecentAlertsPreview() {
    AndroidAppTheme {
        Column(Modifier.padding(16.dp)) {
            RecentAlertsContent(
                alerts = listOf(
                    SentAlertSummary("e2", "active", "emergency_button", previewNow, 2, null),
                    SentAlertSummary("e1", "cancelled", "emergency_button", previewNow - 86_400_000, 1, null)
                ),
                error = null,
                onOpen = {}
            )
        }
    }
}

@Preview(showBackground = true, name = "Undo countdown")
@Composable
private fun UndoCountdownPreview() {
    AndroidAppTheme { Column(Modifier.padding(16.dp)) { UndoCountdownCard(3, 2) {} } }
}

@Preview(showBackground = true, name = "Response buttons")
@Composable
private fun ResponseButtonsPreview() {
    AndroidAppTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            ResponseButtons(current = "on_my_way", cancelled = false, busy = false) {}
            ResponseButtons(current = null, cancelled = true, busy = false) {}
        }
    }
}

@Preview(showBackground = true, name = "Texts: delivered, failed, okay sent")
@Composable
private fun SmsStatusPreview() {
    AndroidAppTheme {
        Column(Modifier.padding(16.dp)) {
            SmsStatusSection(
                alert = listOf(
                    SmsContactStatus("mum", "mum", "Mum", "+15555215556", SmsState.DELIVERED, updatedAtMillis = previewNow),
                    SmsContactStatus("alex", "alex", "Alex", "+15555215558", SmsState.FAILED,
                        reason = "No mobile service", updatedAtMillis = previewNow)
                ),
                okay = listOf(SmsContactStatus("okay:mum", "mum", "Mum", "+15555215556", SmsState.SENT,
                    updatedAtMillis = previewNow + 60_000))
            )
        }
    }
}

@Preview(showBackground = true, name = "Chips")
@Composable
private fun ChipsPreview() {
    AndroidAppTheme {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ContactReadiness.entries.forEach { ReadinessChip(it) }
        }
    }
}
