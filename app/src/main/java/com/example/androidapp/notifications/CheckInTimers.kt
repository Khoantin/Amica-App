package com.example.androidapp.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.example.androidapp.data.CheckInTimerRepository
import com.example.androidapp.data.CheckInTimerStore
import com.example.androidapp.pages.locationsharing.LiveShares
import com.example.androidapp.data.EmergencyAlertRepository
import com.example.androidapp.data.EmergencyDispatcher
import com.example.androidapp.data.EmergencyLocationFix
import com.example.androidapp.data.EmergencyLocationSnapshot
import com.example.androidapp.data.EmergencyPendingStore
import com.example.androidapp.data.EmergencySmsSender
import com.example.androidapp.data.SmsRecipient
import com.example.androidapp.data.TimerReply
import com.example.androidapp.data.TrustedContact
import com.example.androidapp.data.TrustedContactRepository
import com.example.androidapp.data.isTimerGone
import com.example.androidapp.pages.emergency.CheckInAlarm
import com.example.androidapp.pages.emergency.CheckInState
import com.example.androidapp.pages.emergency.CheckInTimerLogic
import com.example.androidapp.pages.emergency.EmergencySmsLogic
import com.example.androidapp.pages.emergency.HiddenTriggerLogic
import com.example.androidapp.pages.emergency.LocalTimer
import com.example.androidapp.pages.emergency.ServerAnswer
import com.example.androidapp.pages.emergency.ServerTimer
import com.example.androidapp.pages.emergency.TextDecision
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * The phone's side of the check-in timer: its alarms, reminders and texts, and
 * getting a check-in to the server. Nothing here is ever shown on the cover.
 */
object CheckInTimers {
    // Outlives the screen: leaving must never lose a check-in or a text.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // An alarm has about 10 seconds in all.
    private const val SERVER_WAIT_MILLIS = 5_000L
    private const val LOCATION_WAIT_MILLIS = 5_000L
    private const val CACHE_WAIT_MILLIS = 2_000L
    private const val SYNC_WAIT_MILLIS = 8_000L
    private const val JOB_ID = 8101
    private const val JOB_BACKOFF_MILLIS = 30_000L

    /** What "I'm safe" led to, for the screen. */
    enum class CheckInResult { CONFIRMED, NOT_CONFIRMED, ALREADY_FIRED, ENDED }

    private val uid get() = FirebaseAuth.getInstance().currentUser?.uid
    private val repository get() = CheckInTimerRepository()
    private var reconnected = false

    fun launch(block: suspend () -> Unit): Job = scope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("CheckInTimers", e.javaClass.simpleName)
        }
    }

    // ---------------- alarms ----------------

    /** Without it, Android may deliver the text alarm late. */
    fun canBeExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    /** Sets the alarms the saved timer needs now, and removes the rest. */
    fun schedule(context: Context) {
        val app = context.applicationContext
        val timer = CheckInTimerStore.load(app)
        val now = timer?.let { CheckInTimerStore.now(app, it) } ?: 0L
        val wanted = timer?.let { CheckInTimerLogic.alarms(it, now) }.orEmpty()
        val manager = app.getSystemService(AlarmManager::class.java)
        CheckInAlarm.entries.forEach { alarm ->
            val intent = alarmIntent(app, alarm)
            manager.cancel(intent)
            // Time since boot, so changing the phone's clock doesn't move it.
            wanted[alarm]?.let { set(app, manager, alarm, SystemClock.elapsedRealtime() + (it - now).coerceAtLeast(0L), intent) }
        }
    }

    private fun set(context: Context, manager: AlarmManager, alarm: CheckInAlarm, at: Long, intent: PendingIntent) {
        val type = AlarmManager.ELAPSED_REALTIME_WAKEUP
        // Doze allows few idle alarms, so only the texts use one; a push covers the reminders.
        val idle = alarm == CheckInAlarm.TEXTS
        try {
            if (canBeExact(context)) {
                if (idle) manager.setExactAndAllowWhileIdle(type, at, intent) else manager.setExact(type, at, intent)
                return
            }
        } catch (_: SecurityException) {
            // Revoked since the check.
        }
        if (idle) manager.setAndAllowWhileIdle(type, at, intent) else manager.set(type, at, intent)
    }

    private fun alarmIntent(context: Context, alarm: CheckInAlarm): PendingIntent = PendingIntent.getBroadcast(
        context, alarm.ordinal, Intent(context, CheckInAlarmReceiver::class.java).setAction(alarm.name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    // ---------------- reminders ----------------

    fun onReminderAlarm(context: Context) {
        val timer = CheckInTimerStore.load(context) ?: return
        if (timer.uid == uid) remind(context, timer.timerId)
    }

    fun onReminderPush(context: Context) {
        val timer = CheckInTimerStore.load(context)?.takeIf { it.uid == uid }
        // The timer was started on another phone.
        if (timer == null || timer.state != CheckInState.ACTIVE) WeatherNotifications.show(context, PushMessages.TYPE_CHECK_IN)
        else remind(context, timer.timerId)
    }

    @Synchronized
    private fun remind(context: Context, timerId: String) {
        val timer = CheckInTimerStore.load(context)?.takeIf { it.timerId == timerId } ?: return
        val due = CheckInTimerLogic.reminderToShow(timer, CheckInTimerStore.now(context, timer))
        if (due == 0) return
        CheckInTimerStore.update(context, timer.timerId) { it.copy(remindersShown = due) }
        WeatherNotifications.show(context, PushMessages.TYPE_CHECK_IN)
    }

    // ---------------- texts ----------------

    /** The text alarm. Asks the server first, but never depends on it. */
    suspend fun onTextsDue(context: Context) {
        val app = context.applicationContext
        val due = CheckInTimerStore.load(app) ?: return
        val owner = uid ?: return
        if (owner != due.uid || due.checkedIn || due.textsDone) return
        coroutineScope {
            // Together, so it fits in the time an alarm is given.
            val answer = async { ask(due) }
            val people = async { recipients(owner, due) }
            val preset = async { savedMessage(owner) }
            val fix = async { EmergencyLocationFix.quick(app, LOCATION_WAIT_MILLIS) }

            val server = answer.await()
            // Read again: "I'm safe" may have been pressed while waiting.
            val timer = CheckInTimerStore.load(app)?.takeIf { it.timerId == due.timerId }
            when (val decision = timer?.let { CheckInTimerLogic.decideTexts(it, uid, server, CheckInTimerStore.now(app, it)) }) {
                TextDecision.Send -> sendTexts(app, due.timerId, people.await(), preset.await(), fix.await())
                TextDecision.DontSend -> CheckInTimerStore.update(app, due.timerId) { it.copy(textsDone = true) }
                is TextDecision.Wait -> CheckInTimerStore.update(app, due.timerId) {
                    if (it.endsAtMillis == decision.endsAtMillis) it
                    else it.copy(endsAtMillis = decision.endsAtMillis, remindersShown = 0)
                }
                null -> {}
            }
            schedule(app)
            if (server is ServerAnswer.Found) {
                apply(app, due.timerId, server.timer)
                schedule(app)
            }
            coroutineContext.cancelChildren()
        }
    }

    private suspend fun ask(timer: LocalTimer): ServerAnswer = reachable(SERVER_WAIT_MILLIS) {
        val server = repository.read(timer.uid) ?: return@reachable ServerAnswer.NoTimer
        val eventId = server.eventId
        val cancelled = server.timerId == timer.timerId && eventId != null &&
                reachable(SERVER_WAIT_MILLIS) { repository.readAlert(eventId) }?.status == "cancelled"
        ServerAnswer.Found(server, cancelled)
    } ?: ServerAnswer.Unreachable

    /** Null when it fails or takes too long. */
    private suspend fun <T : Any> reachable(timeoutMillis: Long, block: suspend () -> T): T? = try {
        withTimeoutOrNull(timeoutMillis) { block() }
    } catch (_: Exception) {
        // A cancelled Firebase task is a failure too, unless this really was cancelled.
        currentCoroutineContext().ensureActive()
        null
    }

    /** The emergency contacts as they are now; the copy from the start only if neither source can be read. */
    private suspend fun recipients(owner: String, timer: LocalTimer): List<SmsRecipient> {
        val contacts = withTimeoutOrNull(CACHE_WAIT_MILLIS) { contacts(owner, Source.CACHE) }?.takeIf { it.isNotEmpty() }
            // An empty cache may only mean it was never filled.
            ?: withTimeoutOrNull(SERVER_WAIT_MILLIS - CACHE_WAIT_MILLIS) { contacts(owner, Source.SERVER) }
            ?: return timer.recipients
        return textRecipients(contacts, owner)
    }

    fun textRecipients(contacts: List<TrustedContact>, owner: String): List<SmsRecipient> =
        EmergencyDispatcher.planFor(EmergencyDispatcher.readyContacts(contacts, owner), owner).second

    suspend fun contacts(owner: String, source: Source): List<TrustedContact>? = suspendCancellableCoroutine { continuation ->
        TrustedContactRepository(FirebaseFirestore.getInstance()).readContacts(owner, source) {
            if (continuation.isActive) continuation.resume(it.getOrNull())
        }
    }

    private fun preset(owner: String, source: Source) = FirebaseFirestore.getInstance().collection("users").document(owner)
        .collection("emergencySettings").document("preset").get(source)

    suspend fun savedMessage(owner: String, source: Source = Source.CACHE): String? =
        reachable(CACHE_WAIT_MILLIS) { preset(owner, source).await().getString("message").orEmpty() }

    private fun sendTexts(
        context: Context, timerId: String, recipients: List<SmsRecipient>, preset: String?, fix: EmergencyLocationSnapshot?
    ) {
        val timer = CheckInTimerStore.load(context)?.takeIf { it.timerId == timerId } ?: return
        if (!CheckInTimerStore.claimTexts(context, timerId, sending = recipients.isNotEmpty()) || recipients.isEmpty()) return
        val location = fix ?: timer.location
        val text = HiddenTriggerLogic.coverSmsText(
            message = CheckInTimerLogic.alertMessage(timer.note, preset?.takeIf { it.isNotBlank() } ?: timer.message),
            location = location,
            timeText = EmergencyDispatcher.timeText(location),
            recipientCount = EmergencySmsLogic.mergeByPhone(recipients).size
        )
        // Saved as finished, so the Send screen can't offer to retry it.
        val current = runCatching { EmergencyPendingStore.load(context, timer.uid) }
        if (current.isSuccess && CheckInTimerLogic.canTakeOver(current.getOrNull(), timerId)) {
            CheckInTimerLogic.sentRequest(timer, recipients.map { it.contactId }, null, null)
                ?.let { EmergencyPendingStore.save(context, it.copy(hadLocation = location != null)) }
        }
        EmergencySmsSender.sendAlert(context, timer.uid, timerId, recipients, text)
    }

    // ---------------- keeping up with the server ----------------

    /** Every unlock, and whenever the timer screen opens. Safe to call at any time. */
    fun onAppOpen(context: Context) {
        val app = context.applicationContext
        val timer = CheckInTimerStore.load(app) ?: return
        val owner = uid ?: return
        if (timer.uid != owner) return
        if (CheckInTimerLogic.expired(timer, CheckInTimerStore.now(app, timer))) {
            clear(app)
            return
        }
        launch {
            CheckInTimerLogic.rescheduleAround({ schedule(app) }) {
                if (timer.checkedIn) confirmPending(app) else sync(app)
            }
        }
    }

    /** Brings this phone's copy up to date. Never throws, and never waits longer than 8 seconds. */
    suspend fun sync(context: Context): ServerAnswer {
        val app = context.applicationContext
        val owner = uid ?: return ServerAnswer.Unreachable
        val answer = reachable(SYNC_WAIT_MILLIS) {
            repository.read(owner)?.let { ServerAnswer.Found(it) } ?: ServerAnswer.NoTimer
        } ?: ServerAnswer.Unreachable
        if (uid != owner) return ServerAnswer.Unreachable
        if (answer == ServerAnswer.Unreachable) {
            // Once per run of failures: the next try gets a new connection.
            if (!reconnected) repository.reconnect()
            reconnected = true
            return answer
        }
        reconnected = false
        val local = CheckInTimerStore.load(app)?.takeIf { it.uid == owner && !it.checkedIn }
        if (local != null) apply(app, local.timerId, (answer as? ServerAnswer.Found)?.timer)
        schedule(app)
        return answer
    }

    /**
     * Android changed the time. After a restart that moves the alarms; if the
     * phone's clocks no longer agree, the server is asked what happened meanwhile.
     */
    suspend fun onTimeChanged(context: Context): ServerAnswer? {
        val app = context.applicationContext
        schedule(app)
        val timer = CheckInTimerStore.load(app)?.takeIf { it.running && it.uid == uid } ?: return null
        return if (CheckInTimerStore.clocksAgree(app, timer)) null else sync(app)
    }

    private fun apply(context: Context, timerId: String, server: ServerTimer?) {
        val local = CheckInTimerStore.load(context)?.takeIf { it.timerId == timerId && !it.checkedIn } ?: return
        if (CheckInTimerLogic.synced(local, server) == null) {
            CheckInTimerStore.clear(context, timerId)
            return
        }
        val updated = CheckInTimerStore.update(context, timerId) { CheckInTimerLogic.synced(it, server) ?: it } ?: return
        // Not waited for: what the server said is already saved.
        if (updated.state == CheckInState.FIRED && !updated.adopted) launch { adopt(context, updated) }
    }

    /** Makes the fired alert the Send screen's current one, so it can be cancelled there like any other. */
    private suspend fun adopt(context: Context, timer: LocalTimer) {
        val eventId = timer.eventId ?: return
        val alert = reachable(SERVER_WAIT_MILLIS) { repository.readAlert(eventId) } ?: return
        val saved = runCatching { EmergencyPendingStore.load(context, timer.uid) }
        val current = saved.getOrNull()
        if (saved.isFailure || !CheckInTimerLogic.canTakeOver(current, timer.timerId)) return
        val own = current?.takeIf { it.requestId == timer.timerId }
        // An alert cancelled before this phone heard of it needs nothing more here.
        if (alert.status != "cancelled" || own != null) {
            CheckInTimerLogic.sentRequest(timer, own?.smsContactIds.orEmpty(), alert.contactIds, alert.status, alert.emailContactIds)
                ?.let { EmergencyPendingStore.save(context, it.copy(hadLocation = own?.hadLocation ?: (timer.location != null))) }
        }
        CheckInTimerStore.update(context, timer.timerId) { it.copy(adopted = true) }
    }

    /** After a start or an extension the server confirmed. False if this phone couldn't save it. */
    fun confirmed(context: Context, timer: LocalTimer, reply: TimerReply): Boolean {
        val app = context.applicationContext
        val saved = CheckInTimerStore.save(app, timer.copy(
            clock = CheckInTimerStore.clockAt(app, reply.serverNowMillis),
            endsAtMillis = reply.timer.endsAtMillis, state = reply.timer.state, eventId = reply.timer.eventId,
            remindersShown = 0
        ))
        schedule(app)
        return saved
    }

    // ---------------- check in ----------------

    /**
     * "I'm safe". Saved here first, which stops this phone's texts at once. If
     * the server can't be reached, it's sent as soon as there's a connection.
     *
     * [duress] (during a duress session): the server fires the alert at once
     * instead, and an alert that already went out stays. This phone sends no
     * timer texts: the duress alert has already texted.
     */
    suspend fun checkIn(context: Context, timer: LocalTimer, duress: Boolean = false): CheckInResult {
        val app = context.applicationContext
        // Even if it can't be saved, it stops the texts while the app runs, and the server may take it.
        CheckInTimerStore.save(app, timer.copy(checkedIn = true, cancelIfFired = !duress, duress = timer.duress || duress))
        schedule(app)
        // Set before asking, so it survives the app being closed while it waits.
        scheduleConfirm(app)
        return try {
            finish(app, timer.timerId, repository.checkIn(timer.uid, timer.timerId, duress).timer)
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            if (e.isTimerGone()) {
                forget(app, timer.timerId)
                CheckInResult.ENDED
            } else CheckInResult.NOT_CONFIRMED
        }
    }

    private fun finish(context: Context, timerId: String, server: ServerTimer): CheckInResult {
        if (server.state == CheckInState.CHECKED_IN) {
            forget(context, timerId)
            return CheckInResult.CONFIRMED
        }
        cancelConfirm(context)
        // Too late: no longer a check-in, but the alert can be cancelled.
        CheckInTimerStore.update(context, timerId) { it.copy(checkedIn = false, cancelIfFired = false, textsDone = true) }
        apply(context, timerId, server)
        schedule(context)
        return if (server.state == CheckInState.FIRED) CheckInResult.ALREADY_FIRED else CheckInResult.ENDED
    }

    /** True when there's nothing left to retry. */
    suspend fun confirmPending(context: Context): Boolean {
        val app = context.applicationContext
        val timer = CheckInTimerStore.load(app)?.takeIf { it.checkedIn } ?: return true
        if (timer.uid != uid || CheckInTimerLogic.expired(timer, CheckInTimerStore.now(app, timer))) return true
        return try {
            val server = repository.checkIn(timer.uid, timer.timerId, timer.duress).timer
            val eventId = server.eventId
            if (timer.cancelIfFired && server.state == CheckInState.FIRED && eventId != null) {
                // The user already said they're safe, so the alert that went out meanwhile is cancelled.
                if (!cancelAlert(timer.uid, eventId)) return false
            }
            finish(app, timer.timerId, server)
            true
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            if (e.isTimerGone()) forget(app, timer.timerId)
            e.isTimerGone()
        }
    }

    suspend fun cancelAlert(owner: String, eventId: String): Boolean = suspendCancellableCoroutine { continuation ->
        EmergencyAlertRepository().cancelInAppAlert(owner, eventId) { if (continuation.isActive) continuation.resume(it.isSuccess) }
    }

    private fun scheduleConfirm(context: Context) {
        context.getSystemService(JobScheduler::class.java).schedule(
            JobInfo.Builder(JOB_ID, ComponentName(context, CheckInConfirmJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setMinimumLatency(JOB_BACKOFF_MILLIS)
                .setBackoffCriteria(JOB_BACKOFF_MILLIS, JobInfo.BACKOFF_POLICY_LINEAR)
                .setPersisted(true)
                .build()
        )
    }

    private fun cancelConfirm(context: Context) = context.getSystemService(JobScheduler::class.java).cancel(JOB_ID)

    private fun forget(context: Context, timerId: String) {
        CheckInTimerStore.clear(context, timerId)
        cancelConfirm(context)
        schedule(context)
    }

    /** Sign-out: this phone forgets the timer. The server keeps running it. */
    fun clear(context: Context) {
        val app = context.applicationContext
        CheckInTimerStore.clear(app)
        cancelConfirm(app)
        PendingTimerRequest.clear()
        schedule(app)
    }
}

/** The timer's alarms. Not exported: only this app's PendingIntents reach it. */
class CheckInAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarm = CheckInAlarm.entries.firstOrNull { it.name == intent.action } ?: return
        if (alarm != CheckInAlarm.TEXTS) {
            CheckInTimers.onReminderAlarm(context.applicationContext)
            return
        }
        val pending = goAsync()
        CheckInTimers.launch {
            try {
                CheckInTimers.onTextsDue(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * A restart or an app update loses the alarms, allowing exact alarms makes
 * better ones possible, and a changed clock may mean the phone was frozen.
 */
class CheckInBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            // A live share running before the restart or update has stopped: end it.
            val app = context.applicationContext
            val pending = goAsync()
            CheckInTimers.launch {
                try {
                    LiveShares.reconcile(app)
                } finally {
                    pending.finish()
                }
            }
        }
        if (intent.action != Intent.ACTION_TIME_CHANGED) {
            // The alarms themselves ask the server; nothing here needs a connection.
            CheckInTimers.schedule(context)
            return
        }
        val app = context.applicationContext
        val pending = goAsync()
        CheckInTimers.launch {
            val answer = try {
                CheckInTimers.onTimeChanged(app)
            } finally {
                pending.finish()
            }
            // The first try may have found a dead connection; it has been replaced.
            if (answer == ServerAnswer.Unreachable) CheckInTimers.sync(app)
        }
    }
}

/** Gets an unconfirmed check-in to the server once there's a connection. Survives a restart. */
class CheckInConfirmJob : JobService() {
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        work = CheckInTimers.launch { jobFinished(params, !CheckInTimers.confirmPending(applicationContext)) }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return true
    }
}
