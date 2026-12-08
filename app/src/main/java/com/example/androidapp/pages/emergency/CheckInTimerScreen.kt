package com.example.androidapp.pages.emergency

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.collectAsState
import com.example.androidapp.connectivity.Connectivity
import com.example.androidapp.data.EmergencySmsStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.androidapp.data.CheckInTimerRepository
import com.example.androidapp.data.CheckInTimerStore
import com.example.androidapp.data.EmergencyDispatcher
import com.example.androidapp.data.EmergencyLocationFix
import com.example.androidapp.data.EmergencyLocationSnapshot
import com.example.androidapp.data.EmergencySmsSender
import com.example.androidapp.data.TrustedContact
import com.example.androidapp.data.toCheckInMessage
import com.example.androidapp.notifications.CheckInTimers
import com.example.androidapp.notifications.WeatherNotifications
import com.example.androidapp.pages.admin.CardPadding
import com.example.androidapp.pages.admin.CardShape
import com.example.androidapp.pages.admin.QuickExitClearance
import com.example.androidapp.pages.admin.SectionTitle
import com.example.androidapp.pages.admin.tileColors
import com.example.androidapp.ui.components.AmicaCard
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaErrorText
import com.example.androidapp.ui.components.AmicaLoading
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaSectionTitle
import com.example.androidapp.ui.components.AmicaSwitchRow
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.theme.AmicaTeal
import androidx.compose.ui.graphics.Color
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.security.LocalPrivacyExternalInteraction
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Source
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date
import java.util.UUID

private const val START_LOCATION_WAIT_MILLIS = 15_000L
private const val FIRED_CHECK_MILLIS = 15_000L
private const val RETRY_MILLIS = 10_000L

/** Check-on-me timer: start it, check in, or add time. The server runs it; nothing shows on the cover. */
@Composable
fun CheckInTimerScreen(onBack: () -> Unit, onOpenAlert: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val auth = remember { FirebaseAuth.getInstance() }
    val uid = auth.currentUser?.uid
    val saved by CheckInTimerStore.timer.collectAsState()
    val duressChanges by DuressSession.changes.collectAsState()
    // During a duress session, a timer checked in on with the duress code looks checked in: gone.
    val hiddenTimerId = remember(saved, uid, duressChanges) {
        saved?.takeIf { it.uid == uid && DuressSession.hidesTimer(it) }?.timerId
    }
    val local = saved?.takeIf { it.uid == uid && it.timerId != hiddenTimerId }
    // An Extend during the session shows the extension it pretended.
    val shownTimer = remember(uid, duressChanges) { DuressSession.shownTimer?.takeIf { it.uid == uid } }

    var server by remember { mutableStateOf<ServerTimer?>(null) }
    var check by remember { mutableStateOf(ServerCheck.CHECKING) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var cancelledEvent by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(uid, reload) {
        CheckInTimerStore.load(context)
        if (uid == null) return@LaunchedEffect
        when (val answer = CheckInTimers.sync(context)) {
            is ServerAnswer.Found -> {
                server = answer.timer
                check = ServerCheck.ANSWERED
            }
            ServerAnswer.NoTimer -> {
                server = null
                check = ServerCheck.ANSWERED
            }
            // Nothing is running as far as anyone knows, so a form being filled in stays.
            ServerAnswer.Unreachable -> if (check != ServerCheck.ANSWERED || mayBeRunning(uid, server)) check = ServerCheck.UNREACHABLE
        }
    }
    LaunchedEffect(check, reload) {
        if (check == ServerCheck.UNREACHABLE) {
            delay(RETRY_MILLIS)
            reload++
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            tick++
            delay(1_000)
        }
    }

    // Back in the app: what's shown may be old, so the server is asked again.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, uid) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && mayBeRunning(uid, server)) {
                check = ServerCheck.CHECKING
                reload++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val shownServer = server?.takeUnless { it.timerId == hiddenTimerId || it.timerId == shownTimer?.timerId }
    // A timer this phone knows, or one started on another phone.
    val elsewhere = shownServer?.takeIf { CheckInTimerLogic.runningElsewhere(local, it) }
    val known = local?.takeIf { it.endsAtMillis > 0L && elsewhere == null }
    val running: LocalTimer? = shownTimer ?: known?.takeIf { it.state == CheckInState.ACTIVE }
        ?: elsewhere?.let { other ->
            remember(other.timerId, other.endsAtMillis) {
                LocalTimer(uid = uid.orEmpty(), timerId = other.timerId, endsAtMillis = other.endsAtMillis, ownsTexts = false,
                    // The phone's own clock is close enough to show a timer started elsewhere.
                    clock = CheckInTimerStore.clockAt(context, System.currentTimeMillis()))
            }
        }
    val connectivity by Connectivity.state.collectAsState()
    val smsRecord by EmergencySmsStore.record.collectAsState()
    val now = remember(tick, running, known) { (running ?: known)?.let { CheckInTimerStore.now(context, it) } ?: 0L }

    val clocksAgree = remember(tick, running) { running == null || CheckInTimerStore.clocksAgree(context, running) }
    val view = if (shownTimer != null) TimerView.RUNNING else CheckInTimerLogic.view(local, shownServer, check, clocksAgree)

    // The phone was frozen or its clock changed, even with this screen open.
    LaunchedEffect(clocksAgree) { if (!clocksAgree) reload++ }

    // Once it's due, or if this phone can't tell, keep asking what the server did.
    val due = view == TimerView.RUNNING_NO_COUNTDOWN ||
            (view == TimerView.RUNNING && running != null && now >= running.fireAtMillis)
    LaunchedEffect(due) {
        while (due) {
            delay(FIRED_CHECK_MILLIS)
            reload++
        }
    }

    fun act(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        notice = null
        // Outlives the screen, so leaving can't lose it.
        CheckInTimers.launch {
            try {
                block()
            } finally {
                busy = false
                reload++
            }
        }
    }

    AmicaScreen(verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
        AmicaTopBar(title = "Check-in timer", onBack = onBack)
        OfflineBanner("emergencyTimer")
        if (busy) AmicaLoading(text = "Updating timer…")
        error?.let { AmicaErrorText(it) }
        notice?.let { AmicaCard { Text(it, style = AmicaText.Body) } }

        // Fired or about to, and texts can't go either: 911 still works.
        val shownForCard = running ?: known
        val firedOrDue = OfflineAlertLogic.timerFiredOrDue(
            fired = known?.state == CheckInState.FIRED || (running != null && now >= running.fireAtMillis),
            endsAtMillis = running?.endsAtMillis, nowMillis = now
        )
        if (shownForCard != null && firedOrDue &&
            OfflineAlertLogic.shows911(connectivity.reach, smsRecord, shownForCard.timerId)) NoServiceCard()

        when {
            uid == null -> Text("Please sign in to use the check-in timer.", color = MaterialTheme.colorScheme.error)

            view == TimerView.CHECKING -> CheckingRow()

            view == TimerView.CHECK_IN_PENDING && running != null -> PendingCheckInCard(running, busy) {
                act {
                    if (!CheckInTimers.confirmPending(context)) error = "Still can't reach the server. It's retried automatically."
                    else if (CheckInTimerStore.load(context)?.checkedIn != true) {
                        server = null
                        notice = "Your check-in is confirmed."
                    }
                }
            }

            running != null && view != TimerView.ENDED -> RunningTimer(
                timer = running,
                view = view,
                now = now,
                busy = busy,
                exact = CheckInTimers.canBeExact(context),
                smsAllowed = EmergencySmsSender.hasPermission(context),
                onSafe = {
                    if (DuressLogic.timerCall(DuressSession.active, TimerCall.CHECK_IN) == TimerCall.DURESS_CHECK_IN) act {
                        // Looks like a check-in; the server fires the alert instead.
                        if (running !== shownTimer) CheckInTimers.checkIn(context, running, duress = true)
                        DuressSession.shownTimer = null
                        server = null
                        notice = "You're checked in. Nobody was alerted."
                    } else act {
                        val result = CheckInTimers.checkIn(context, running)
                        // Its last answer said "running"; it isn't any more.
                        if (result != CheckInTimers.CheckInResult.NOT_CONFIRMED) server = null
                        when (result) {
                            CheckInTimers.CheckInResult.CONFIRMED -> notice = "You're checked in. Nobody was alerted."
                            CheckInTimers.CheckInResult.NOT_CONFIRMED -> error =
                                "Saved on this phone, but the server couldn't be reached."
                            CheckInTimers.CheckInResult.ALREADY_FIRED -> error =
                                "The alert already went out. Cancel it to tell your contacts you're safe."
                            CheckInTimers.CheckInResult.ENDED -> notice = "This timer had already ended."
                        }
                    }
                },
                internet = connectivity.internet,
                onAdd = { minutes ->
                    if (DuressLogic.timerCall(DuressSession.active, TimerCall.EXTEND) == TimerCall.DURESS_CHECK_IN) act {
                        // Looks like an extension; the server fires the alert, as for "I'm safe".
                        if (running !== shownTimer) CheckInTimers.checkIn(context, running, duress = true)
                        DuressSession.shownTimer = running.copy(
                            endsAtMillis = DuressLogic.extendedEnd(running.endsAtMillis, CheckInTimerStore.now(context, running), minutes),
                            state = CheckInState.ACTIVE, checkedIn = false, duress = false)
                    } else act {
                        try {
                            val reply = CheckInTimerRepository().extend(running.uid, running.timerId, running.endsAtMillis, minutes)
                            if (reply.timer.state != CheckInState.ACTIVE) error = "The timer had already ended."
                            else if (running.ownsTexts) CheckInTimers.confirmed(context, running, reply)
                        } catch (e: Exception) {
                            error = e.toCheckInMessage() + " The time hasn't changed."
                        }
                    }
                }
            )

            view == TimerView.ENDED && known != null -> EndedCard(
                timer = known,
                busy = busy,
                cancelled = cancelledEvent == known.eventId,
                onCancelAlert = { eventId ->
                    if (DuressSession.active) {
                        // Looks the same as a real cancel, and changes nothing.
                        DuressSession.pretendCancel(eventId)
                        notice = "Alert cancelled. Your contacts see it as Cancelled."
                        cancelledEvent = eventId
                    } else act {
                        if (CheckInTimers.cancelAlert(known.uid, eventId)) {
                            notice = "Alert cancelled. Your contacts see it as Cancelled."
                            cancelledEvent = eventId
                            // Brings the Send screen's copy up to date too.
                            CheckInTimerStore.update(context, known.timerId) { it.copy(adopted = false) }
                        } else error = "Could not cancel the alert. Check your connection and try again."
                    }
                },
                onOpenAlert = onOpenAlert,
                onNew = {
                    CheckInTimers.clear(context)
                    notice = null
                    error = null
                }
            )

            view == TimerView.UNREACHABLE -> {
                AmicaCard {
                    AmicaErrorText("Can't reach the server. A timer can only be started with a connection. Trying again…")
                }
                OutlinedButton(
                    onClick = {
                        check = ServerCheck.CHECKING
                        reload++
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Retry") }
            }

            else -> StartForm(uid = uid, busy = busy) { minutes, note, location, contacts, message, timerId ->
                act {
                    val timer = LocalTimer(
                        uid = uid, timerId = timerId, clock = CheckInTimerStore.clockAt(context, System.currentTimeMillis()),
                        note = note, location = location, message = message,
                        recipients = CheckInTimers.textRecipients(contacts, uid)
                    )
                    // Saved first, so a start whose answer is lost is still picked up later.
                    CheckInTimerStore.save(context, timer)
                    try {
                        val reply = CheckInTimerRepository().start(uid, timerId, minutes, note, location)
                        if (!CheckInTimers.confirmed(context, timer, reply)) {
                            error = "The timer is running, but this phone couldn't save it. Texts may not be sent if the app closes."
                        }
                    } catch (e: Exception) {
                        // Refused, so it isn't running. Anything else may have got through: keep it, and the next sync decides.
                        if (e is FirebaseFunctionsException && e.code in REFUSED) CheckInTimerStore.clear(context, timerId)
                        error = e.toCheckInMessage()
                    }
                }
            }
        }
        Spacer(Modifier.height(QuickExitClearance))
    }
}

private val REFUSED = setOf(
    FirebaseFunctionsException.Code.FAILED_PRECONDITION, FirebaseFunctionsException.Code.INVALID_ARGUMENT,
    FirebaseFunctionsException.Code.PERMISSION_DENIED, FirebaseFunctionsException.Code.UNAUTHENTICATED
)

private fun clockTime(millis: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(millis))

/** Including a start that was never confirmed. */
private fun mayBeRunning(uid: String?, server: ServerTimer?): Boolean =
    server?.state == CheckInState.ACTIVE ||
            CheckInTimerStore.timer.value?.let { it.uid == uid && it.state == CheckInState.ACTIVE } == true

@Composable
private fun CheckingRow() {
    AmicaLoading(text = "Checking with the server…")
}

// -----------------------------------------------------------------
// RUNNING
// -----------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RunningTimer(
    timer: LocalTimer, view: TimerView, now: Long, busy: Boolean, exact: Boolean, smsAllowed: Boolean, onSafe: () -> Unit,
    onAdd: (Int) -> Unit, internet: Boolean? = null
) {
    val confirmed = view == TimerView.RUNNING || view == TimerView.RUNNING_NO_COUNTDOWN
    val checkInBy = "Check in by ${clockTime(timer.clock.wallTime(timer.endsAtMillis))}."
    Card(
        shape = CardShape,
        colors = when {
            view == TimerView.RUNNING && now < timer.endsAtMillis ->
                CardDefaults.cardColors(containerColor = AmicaTeal, contentColor = Color.White)
            view == TimerView.RUNNING && now >= timer.endsAtMillis ->
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer)
            else -> tileColors()
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                view == TimerView.RUNNING_UNCHECKED -> CheckingRow()
                view == TimerView.RUNNING_UNREACHABLE -> {
                    Text("Can't reach the server, so this may be out of date", style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.error)
                    Text("$checkInBy Your contacts may already have been alerted. Trying again…")
                }
                view == TimerView.RUNNING_NO_COUNTDOWN -> {
                    Text(checkInBy, style = MaterialTheme.typography.titleLarge)
                    Text("The time left isn't shown, because this phone's clock changed or the phone was paused.")
                }
                now < timer.endsAtMillis -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = AmicaDimens.ItemSpacing),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(200.dp)) {
                            drawCircle(color = Color.White.copy(alpha = 0.7f), style = Stroke(width = 8.dp.toPx()))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(CheckInTimerLogic.timeLeft(timer.endsAtMillis - now),
                                style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                            Text("remaining", style = AmicaText.Caption, color = Color.White)
                        }
                    }
                    Text(checkInBy, style = AmicaText.CardTitle, color = Color.White)
                    Text("After that you have 2 more minutes before your contacts are alerted.", style = AmicaText.CardBody, color = Color.White)
                }
                now < timer.fireAtMillis -> {
                    Text("Time's up — grace period", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.error)
                    Text(checkInBy, style = AmicaText.CardTitle)
                    Text("You have 2 minutes after the deadline to check in. Your contacts are alerted in ${CheckInTimerLogic.timeLeft(timer.fireAtMillis - now)}.")
                }
                else -> {
                    Text("Your contacts are being alerted", style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.error)
                    Text("You can still check in. If the alert has already gone out, you can cancel it here.")
                }
            }
        }
    }
    AmicaPrimaryButton(
        text = "I'm safe",
        onClick = onSafe,
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)
    )
    if (OfflineAlertLogic.checkInWaits(internet)) {
        Text("You're offline. Your check-in is sent when you're back online. If that's after " +
                "${clockTime(timer.clock.wallTime(timer.fireAtMillis))}, your contacts get the alert first, then a cancellation.",
            style = AmicaText.Body)
    }

    if (confirmed && !timer.textsDone) {
        AmicaSectionTitle("Add time")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CheckInTimerLogic.EXTENSIONS.forEach { minutes ->
                OutlinedButton(
                    onClick = { onAdd(minutes) },
                    enabled = !busy && OfflineAlertLogic.canAddTime(internet) && CheckInTimerLogic.canExtend(timer.endsAtMillis, minutes, now),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("+$minutes min") }
            }
        }
        // Not queued: a late extension can't stop a timer that already fired.
        if (!OfflineAlertLogic.canAddTime(internet)) {
            Text("Adding time needs internet. The timer still ends at ${clockTime(timer.clock.wallTime(timer.endsAtMillis))}. " +
                    "Check in if you're safe.", style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (confirmed) Text(
        when {
            !timer.ownsTexts -> "This timer was started on another phone. Only that phone can send its texts."
            timer.textsDone -> if (timer.textsStarted) "Texts were sent from this phone." else "No texts are sent from this phone."
            !smsAllowed -> "Texts: off. " + EmergencySmsLogic.PERMISSION_WARNING
            !exact -> "Texts: they may be late, because exact alarms are off for this app."
            else -> "Texts: ready, as long as this phone is on."
        },
        style = MaterialTheme.typography.bodySmall
    )
    Text("The in-app alert comes from the server, so it goes out even if this phone is off.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun PendingCheckInCard(timer: LocalTimer, busy: Boolean, onRetry: () -> Unit) {
    Card(shape = CardShape, colors = tileColors(), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Saved on this phone, not confirmed", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.error)
            Text("This phone won't send texts. Your contacts may still get an in-app alert if it doesn't connect by " +
                    "${clockTime(timer.clock.wallTime(timer.fireAtMillis))}. If that happens, the alert is cancelled as soon as it connects.")
            Text("It retries by itself when there's a connection.", style = MaterialTheme.typography.bodySmall)
        }
    }
    AmicaPrimaryButton(text = "Try now", onClick = onRetry, enabled = !busy)
}

// -----------------------------------------------------------------
// ENDED
// -----------------------------------------------------------------

@Composable
private fun EndedCard(
    timer: LocalTimer, busy: Boolean, cancelled: Boolean, onCancelAlert: (String) -> Unit, onOpenAlert: () -> Unit, onNew: () -> Unit
) {
    val eventId = timer.eventId
    Card(shape = CardShape, colors = tileColors(), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when (timer.state) {
                    CheckInState.FIRED -> "The alert went out"
                    CheckInState.FIRED_NO_RECIPIENTS -> "Nobody could be alerted in the app"
                    CheckInState.CHECKED_IN -> "Check-in confirmed"
                    else -> "The timer ended without an alert"
                },
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                when (timer.state) {
                    CheckInState.FIRED -> if (timer.duress) "You checked in with your duress code, so your emergency contacts were alerted."
                    else "You didn't check in, so your emergency contacts were alerted."
                    CheckInState.FIRED_NO_RECIPIENTS -> if (timer.duress) "You checked in with your duress code, but none of your emergency contacts could get an in-app alert."
                    else "You didn't check in, but none of your emergency contacts could get an in-app alert."
                    CheckInState.OWNER_INACTIVE -> "Your account wasn't active when it ended, so nobody was alerted."
                    CheckInState.CHECKED_IN -> "Your check-in was confirmed."
                    else -> "The server couldn't run it on time, so nobody was alerted."
                }
            )
            if (timer.textsStarted) Text("Texts were sent from this phone. Open the alert to see their status.")
        }
    }
    if (timer.state == CheckInState.FIRED && eventId != null && !cancelled) {
        SentAlertEscalation(eventId)
        Button(
            onClick = { onCancelAlert(eventId) }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
        ) { Text("I'm safe: cancel the alert") }
    }
    if (timer.state == CheckInState.FIRED || timer.textsStarted) {
        OutlinedButton(onClick = onOpenAlert, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Open the alert") }
        Text("You can also text them that you're okay from there, after cancelling.", style = MaterialTheme.typography.bodySmall)
    }
    OutlinedButton(
        onClick = onNew, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) { Text("Start a new timer") }
    if (timer.state == CheckInState.FIRED && !cancelled) {
        Text("Starting a new timer doesn't cancel the alert. It stays in Recent alerts.", style = MaterialTheme.typography.bodySmall)
    }
}

// -----------------------------------------------------------------
// START
// -----------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StartForm(
    uid: String, busy: Boolean,
    onStart: (minutes: Int, note: String, location: EmergencyLocationSnapshot?, contacts: List<TrustedContact>, message: String, timerId: String) -> Unit
) {
    val context = LocalContext.current.applicationContext
    val externalInteraction = LocalPrivacyExternalInteraction.current

    var previewNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            previewNow = System.currentTimeMillis()
            delay(30_000)
        }
    }
    var preset by remember { mutableStateOf<Int?>(30) }
    var hours by remember { mutableStateOf("") }
    var minutesText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var includeLocation by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var contacts by remember(uid) { mutableStateOf<List<TrustedContact>?>(null) }
    var message by remember(uid) { mutableStateOf("") }
    // A retry of the same start keeps its id, so it can't start twice.
    var attempt by remember { mutableStateOf<Pair<Any, String>?>(null) }

    var notificationsOn by remember { mutableStateOf(WeatherNotifications.canPost(context)) }
    var smsOn by remember { mutableStateOf(EmergencySmsSender.hasPermission(context)) }
    var exactOn by remember { mutableStateOf(CheckInTimers.canBeExact(context)) }
    var locationOn by remember { mutableStateOf(EmergencyLocationFix.hasPermission(context)) }
    fun refresh() {
        notificationsOn = WeatherNotifications.canPost(context)
        smsOn = EmergencySmsSender.hasPermission(context)
        exactOn = CheckInTimers.canBeExact(context)
        locationOn = EmergencyLocationFix.hasPermission(context)
    }

    // All of these can change in the phone's settings while this screen is open.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(uid) {
        message = CheckInTimers.savedMessage(uid, Source.DEFAULT).orEmpty()
        contacts = CheckInTimers.contacts(uid, Source.DEFAULT)?.filter { it.emergencyContact }
        if (contacts == null) problem = "Your emergency contacts couldn't be loaded. Reopen this screen to try again."
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        externalInteraction(false)
        refresh()
        if (includeLocation && !locationOn) {
            includeLocation = false
            problem = "Location permission is off, so the timer can't include your location."
        } else if (results.isNotEmpty() && results.values.none { it }) {
            problem = "That permission is still off. To allow it, open your phone's Settings, then Apps, this app, Permissions."
        }
    }
    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        externalInteraction(false)
        refresh()
    }
    fun ask(vararg permissions: String) {
        // The system dialog takes focus; don't let the privacy guard exit.
        externalInteraction(true)
        try {
            permissionLauncher.launch(arrayOf(*permissions))
        } catch (_: Exception) {
            externalInteraction(false)
        }
    }
    fun openSettings(intent: Intent) {
        externalInteraction(true)
        try {
            settingsLauncher.launch(intent)
        } catch (_: Exception) {
            externalInteraction(false)
            problem = "This phone's settings couldn't be opened."
        }
    }

    val minutes = preset ?: CheckInTimerLogic.customMinutes(hours, minutesText)
    val ready = EmergencyDispatcher.readyContacts(contacts.orEmpty(), uid)
    val inApp = ready.filter { EmergencyDispatcher.channelsOf(it, uid).inApp }
    val sms = ready.filter { EmergencyDispatcher.channelsOf(it, uid).sms }
    val email = ready.filter { EmergencyDispatcher.channelsOf(it, uid).email }

    Text("Start this before something risky. If you don't check in, your emergency contacts are alerted, even if this phone " +
            "is off, broken or taken. A flat battery counts as not checking in.")

    AmicaSectionTitle("Duration")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOfNotNull(CHECK_IN_TEST_MINUTES) + CheckInTimerLogic.PRESETS).forEach { option ->
            FilterChip(
                selected = preset == option,
                onClick = { preset = option },
                label = { Text(if (option == CHECK_IN_TEST_MINUTES) "$option min (test)" else "$option min") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
        }
        FilterChip(selected = preset == null, onClick = { preset = null }, label = { Text("Custom") },
            modifier = Modifier.heightIn(min = 48.dp))
    }
    if (minutes != null) {
        AmicaCard(selected = true) {
            Text("Selected duration: $minutes minutes", style = AmicaText.CardTitle)
            Text(
                "Estimated check-in time: ${clockTime(previewNow + minutes * 60_000L)} (phone clock). The server confirms the deadline when the timer starts.",
                style = AmicaText.CardBody
            )
        }
    }
    if (preset == null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(hours, { hours = it.take(2) }, label = { Text("Hours") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            OutlinedTextField(minutesText, { minutesText = it.take(3) }, label = { Text("Minutes") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
        }
        Text("From 10 minutes to 12 hours.", style = MaterialTheme.typography.bodySmall)
    }

    AmicaTextField(
        value = note,
        onValueChange = { if (it.length <= CheckInTimerLogic.NOTE_MAX) note = it },
        label = "Note (optional)",
        placeholder = "walking home from the library",
        supportingText = "Sent only if the alert goes out. ${note.length}/${CheckInTimerLogic.NOTE_MAX}",
        singleLine = false,
        minLines = 2
    )

    AmicaSectionTitle("Location")
    AmicaCard {
        AmicaSwitchRow(
            title = "Include my location now",
            subtitle = "One snapshot, used only if the alert goes out. It isn't live tracking.",
            checked = includeLocation,
            onCheckedChange = { on ->
                includeLocation = on
                problem = null
                if (on && !locationOn) ask(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        )
    }

    AmicaSectionTitle("Who is alerted")
    when {
        contacts == null && problem == null -> AmicaLoading(text = "Loading emergency contacts…")
        inApp.isEmpty() && email.isEmpty() ->
            AmicaCard { AmicaErrorText(CheckInTimerLogic.refusalMessage("no_in_app_contact").orEmpty()) }
        else -> AmicaCard {
            Text(if (inApp.isEmpty()) "In the app: nobody"
                else "In the app, from the server: ${inApp.joinToString { it.name.ifBlank { "A contact" } }}", style = AmicaText.Body)
            if (email.isNotEmpty()) {
                Text("By email, from the server: ${email.joinToString { it.name.ifBlank { "A contact" } }}", style = AmicaText.Body)
            }
            Text(if (sms.isEmpty()) "By text: nobody" else "By text, from this phone: ${sms.joinToString { it.name.ifBlank { "A contact" } }}", style = AmicaText.Body)
            Text("Your Emergency setup at the moment it goes out is what counts.", style = AmicaText.CardBody)
        }
    }

    AmicaSectionTitle("This phone")
    if (!notificationsOn) {
        AmicaErrorText("Reminders are off. The reminder looks like an ordinary weather update.")
        OutlinedButton(
            onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ask(Manifest.permission.POST_NOTIFICATIONS)
                else openSettings(appSettings(context.packageName))
            },
            modifier = Modifier.heightIn(min = 48.dp)
        ) { Text("Allow notifications") }
    }
    if (sms.isNotEmpty() && !smsOn) {
        AmicaErrorText("SMS permission is off, so this phone can't send the texts.")
        OutlinedButton(onClick = { ask(Manifest.permission.SEND_SMS) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Allow SMS") }
    }
    if (sms.isNotEmpty() && !exactOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        AmicaErrorText("Exact alarms are off, so the texts may be late. The in-app alert isn't affected.")
        OutlinedButton(
            onClick = {
                openSettings(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
            },
            modifier = Modifier.heightIn(min = 48.dp)
        ) { Text("Allow exact alarms") }
    }
    if (sms.isNotEmpty()) {
        Text("Texts need this phone to be on, and after a restart they wait until it's first unlocked. Force-stopping the app " +
                "stops them. Battery limits can delay them.", style = MaterialTheme.typography.bodySmall)
        TextButton(
            onClick = { openSettings(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) },
            modifier = Modifier.heightIn(min = 48.dp)
        ) { Text("Battery settings") }
    }

    problem?.let { AmicaErrorText(it) }
    if (locating) Text("Getting your location…")

    fun start(location: EmergencyLocationSnapshot?) {
        val chosen = minutes ?: return
        val details = listOf(chosen, note.trim(), includeLocation)
        val id = attempt?.takeIf { it.first == details }?.second ?: UUID.randomUUID().toString()
        attempt = details to id
        onStart(chosen, note.trim(), location, contacts.orEmpty(), message, id)
    }
    AmicaPrimaryButton(
        text = "Start timer",
        enabled = !busy && !locating && minutes != null && (inApp.isNotEmpty() || email.isNotEmpty()),
        onClick = {
            problem = null
            if (!includeLocation) start(null)
            else {
                locating = true
                CheckInTimers.launch {
                    val fix = try {
                        EmergencyLocationFix.quick(context, START_LOCATION_WAIT_MILLIS)
                    } finally {
                        locating = false
                    }
                    if (fix == null) problem = "No recent location was available. Try again, or turn off location to start without it."
                    else start(fix)
                }
            }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
    )
}

private fun appSettings(packageName: String) =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
