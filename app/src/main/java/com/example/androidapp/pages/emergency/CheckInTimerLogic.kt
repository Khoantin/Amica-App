package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyLocationSnapshot
import com.example.androidapp.data.EmergencyPendingRequest
import com.example.androidapp.data.SmsRecipient
import kotlin.math.abs

/** The server's states for a check-in timer. */
object CheckInState {
    const val ACTIVE = "active"
    const val CHECKED_IN = "checked_in"
    const val FIRED = "fired"
    const val FIRED_NO_RECIPIENTS = "fired_no_recipients"
    const val OWNER_INACTIVE = "owner_inactive"
    const val MISSED = "missed"
}

/** The timer as the server has it. */
data class ServerTimer(val timerId: String, val state: String, val endsAtMillis: Long, val eventId: String? = null)

/** What the phone found when it asked the server about its timer. */
sealed interface ServerAnswer {
    data object Unreachable : ServerAnswer
    data object NoTimer : ServerAnswer
    data class Found(val timer: ServerTimer, val alertCancelled: Boolean = false) : ServerAnswer
}

/** One moment on the server's clock, so the phone can work out the server's time later. */
data class ServerClock(val serverMillis: Long, val elapsedMillis: Long, val wallMillis: Long, val bootCount: Int) {
    /** Time since boot can't be changed by the user. After a reboot only the phone's clock is left. */
    fun now(elapsedMillis: Long, wallMillis: Long, bootCount: Int): Long =
        if (sameBoot(elapsedMillis, bootCount)) serverMillis + (elapsedMillis - this.elapsedMillis)
        else serverMillis + (wallMillis - this.wallMillis)

    /**
     * False when time since boot and the phone's clock have drifted apart: the
     * clock was changed, or the phone was frozen (an emulator snapshot).
     */
    fun agrees(elapsedMillis: Long, wallMillis: Long, bootCount: Int): Boolean =
        !sameBoot(elapsedMillis, bootCount) ||
                abs((elapsedMillis - this.elapsedMillis) - (wallMillis - this.wallMillis)) <= MAX_DRIFT_MILLIS

    /** A server time on this phone's clock, by the difference when it was saved, so it never drifts. */
    fun wallTime(serverTimeMillis: Long): Long = serverTimeMillis - serverMillis + wallMillis

    private fun sameBoot(elapsedMillis: Long, bootCount: Int): Boolean =
        bootCount == this.bootCount && elapsedMillis >= this.elapsedMillis

    companion object {
        const val MAX_DRIFT_MILLIS = 60_000L
    }
}

/** This phone's copy of the timer. Kept encrypted, one per phone. */
data class LocalTimer(
    val uid: String,
    val timerId: String,
    val clock: ServerClock,
    /** Server time; 0 until the server has confirmed the start. */
    val endsAtMillis: Long = 0L,
    val state: String = CheckInState.ACTIVE,
    val eventId: String? = null,
    val note: String = "",
    val location: EmergencyLocationSnapshot? = null,
    /** Who and what to text if the saved contacts and message can't be read when it fires. */
    val recipients: List<SmsRecipient> = emptyList(),
    val message: String = "",
    /** Only the phone that started the timer texts. */
    val ownsTexts: Boolean = true,
    /** "I'm safe" was pressed here, whether or not the server knows yet. */
    val checkedIn: Boolean = false,
    /** It was pressed while the server couldn't be reached, so a late answer cancels the alert. */
    val cancelIfFired: Boolean = false,
    /** 0, 1 (5 minutes left) or 2 (time's up). */
    val remindersShown: Int = 0,
    /** The texts were started, or it was decided not to send them. */
    val textsDone: Boolean = false,
    val textsStarted: Boolean = false,
    /** "I'm safe" or Extend was pressed during a duress session: the server fires instead of ending it. */
    val duress: Boolean = false,
    /** The fired alert was offered to the Send screen. */
    val adopted: Boolean = false
) {
    val fireAtMillis: Long get() = endsAtMillis + CheckInTimerLogic.GRACE_MILLIS
    val running: Boolean get() = state == CheckInState.ACTIVE && endsAtMillis > 0L && !checkedIn
}

enum class CheckInAlarm { FIRST_REMINDER, FINAL_REMINDER, TEXTS }

/** How asking the server went, on this visit to the timer screen. */
enum class ServerCheck { CHECKING, ANSWERED, UNREACHABLE }

/** What the timer screen shows. Only [RUNNING] may count down. */
enum class TimerView {
    /** Nothing known yet. */
    CHECKING,
    START_FORM,
    /** Nothing known, and the server can't be reached. */
    UNREACHABLE,
    /** This phone has a timer, but the server hasn't confirmed it on this visit. */
    RUNNING_UNCHECKED,
    RUNNING_UNREACHABLE,
    RUNNING,
    /** The server says it's running, but this phone can't tell the time left. */
    RUNNING_NO_COUNTDOWN,
    CHECK_IN_PENDING,
    ENDED
}

sealed interface TextDecision {
    data object Send : TextDecision
    data object DontSend : TextDecision
    /** Not due yet, for example after an extension from another phone. */
    data class Wait(val endsAtMillis: Long) : TextDecision
}

/** Pure rules for the check-in timer, tested without Android. Every time is the server's. */
object CheckInTimerLogic {
    private const val MINUTE = 60_000L
    const val REMIND_BEFORE_MILLIS = 5 * MINUTE
    const val GRACE_MILLIS = 2 * MINUTE
    const val UNREACHABLE_LATE_LIMIT_MILLIS = 60 * MINUTE
    const val KEEP_MILLIS = 24 * 60 * MINUTE
    // A push or an alarm can arrive a little before its time on this phone's estimate.
    private const val EARLY_MILLIS = 30_000L

    const val MIN_MINUTES = 10
    const val MAX_MINUTES = 12 * 60
    const val NOTE_MAX = 200
    val PRESETS = listOf(15, 30, 60)
    val EXTENSIONS = listOf(15, 30, 60)

    const val LEAD = "I set a check-in timer and didn't check in as planned."

    /** Hours and minutes as typed; null unless it's 10 minutes to 12 hours. */
    fun customMinutes(hours: String, minutes: String): Int? {
        fun part(text: String) = if (text.isBlank()) 0 else text.trim().toIntOrNull()?.takeIf { it in 0..MAX_MINUTES }
        val total = (part(hours) ?: return null) * 60 + (part(minutes) ?: return null)
        return total.takeIf { it in MIN_MINUTES..MAX_MINUTES }
    }

    fun canExtend(endsAtMillis: Long, addMinutes: Int, nowMillis: Long): Boolean =
        maxOf(endsAtMillis, nowMillis) + addMinutes * MINUTE - nowMillis <= MAX_MINUTES * MINUTE

    /** What the contacts are told; the server builds the same text (functions/checkInTimer.js). */
    fun alertMessage(note: String, preset: String?): String {
        val lead = LEAD + if (note.isBlank()) "" else " Note: ${note.trim()}"
        var body = preset?.trim()?.takeIf { it.isNotEmpty() } ?: EmergencyAlertLogic.DEFAULT_MESSAGE
        while (body.isNotEmpty() && lead.length + 1 + body.length > EmergencyAlertLogic.MESSAGE_MAX) {
            body = body.dropLast(if (body.last().isLowSurrogate()) 2 else 1)
        }
        return "$lead\n$body".trim()
    }

    /** The server's answer comes first: this phone's copy alone never shows a countdown. */
    fun view(local: LocalTimer?, server: ServerTimer?, check: ServerCheck, clocksAgree: Boolean): TimerView {
        val elsewhere = runningElsewhere(local, server)
        val known = local?.takeIf { it.endsAtMillis > 0L && !elsewhere }
        return when {
            known != null && known.state != CheckInState.ACTIVE -> TimerView.ENDED
            known != null && known.checkedIn -> TimerView.CHECK_IN_PENDING
            known != null || elsewhere -> when (check) {
                ServerCheck.CHECKING -> TimerView.RUNNING_UNCHECKED
                ServerCheck.UNREACHABLE -> TimerView.RUNNING_UNREACHABLE
                ServerCheck.ANSWERED -> if (clocksAgree) TimerView.RUNNING else TimerView.RUNNING_NO_COUNTDOWN
            }
            else -> when (check) {
                ServerCheck.CHECKING -> TimerView.CHECKING
                ServerCheck.UNREACHABLE -> TimerView.UNREACHABLE
                ServerCheck.ANSWERED -> TimerView.START_FORM
            }
        }
    }

    /** The account's running timer isn't the one this phone has. */
    fun runningElsewhere(local: LocalTimer?, server: ServerTimer?): Boolean =
        server != null && server.state == CheckInState.ACTIVE && server.timerId != local?.timerId

    /** Sets the alarms before asking the server, so a check that fails or never ends can't leave them wrong. */
    suspend fun rescheduleAround(schedule: () -> Unit, ask: suspend () -> Unit) {
        schedule()
        try {
            ask()
        } finally {
            schedule()
        }
    }

    /** Alarms to set now, with their server times. A text alarm that's already due is still set. */
    fun alarms(timer: LocalTimer, nowMillis: Long): Map<CheckInAlarm, Long> = buildMap {
        if (timer.endsAtMillis <= 0L || timer.checkedIn) return@buildMap
        if (timer.state == CheckInState.ACTIVE) {
            val first = timer.endsAtMillis - REMIND_BEFORE_MILLIS
            if (timer.remindersShown < 1 && first > nowMillis) put(CheckInAlarm.FIRST_REMINDER, first)
            if (timer.remindersShown < 2 && timer.endsAtMillis > nowMillis) put(CheckInAlarm.FINAL_REMINDER, timer.endsAtMillis)
        }
        val mayText = timer.state in setOf(CheckInState.ACTIVE, CheckInState.FIRED, CheckInState.FIRED_NO_RECIPIENTS)
        // Once the server has fired it, it's due now, whatever this phone's clock says.
        if (timer.ownsTexts && !timer.textsDone && mayText) {
            put(CheckInAlarm.TEXTS, if (timer.state == CheckInState.ACTIVE) timer.fireAtMillis else minOf(timer.fireAtMillis, nowMillis))
        }
    }

    /** The reminder (1 or 2) to show now, whether an alarm or a push asked; 0 for none, or one already shown. */
    fun reminderToShow(timer: LocalTimer, nowMillis: Long): Int {
        if (!timer.running || nowMillis >= timer.fireAtMillis) return 0
        val due = when {
            nowMillis >= timer.endsAtMillis - EARLY_MILLIS -> 2
            nowMillis >= timer.endsAtMillis - REMIND_BEFORE_MILLIS - EARLY_MILLIS -> 1
            else -> 0
        }
        return if (due > timer.remindersShown) due else 0
    }

    /**
     * Whether the text alarm sends. The server decides the in-app alert; this
     * only decides the texts. If the server can't be reached, a wrong text is
     * better than a missing one.
     */
    fun decideTexts(timer: LocalTimer, signedInUid: String?, answer: ServerAnswer, nowMillis: Long): TextDecision {
        if (signedInUid != timer.uid || timer.endsAtMillis <= 0L || timer.checkedIn || timer.textsDone || !timer.ownsTexts) {
            return TextDecision.DontSend
        }
        return when (answer) {
            ServerAnswer.Unreachable -> when {
                nowMillis < timer.fireAtMillis -> TextDecision.Wait(timer.endsAtMillis)
                nowMillis - timer.fireAtMillis <= UNREACHABLE_LATE_LIMIT_MILLIS -> TextDecision.Send
                else -> TextDecision.DontSend
            }
            ServerAnswer.NoTimer -> TextDecision.DontSend
            is ServerAnswer.Found -> when {
                answer.timer.timerId != timer.timerId -> TextDecision.DontSend
                answer.timer.state == CheckInState.ACTIVE ->
                    if (nowMillis < answer.timer.endsAtMillis + GRACE_MILLIS) TextDecision.Wait(answer.timer.endsAtMillis)
                    else TextDecision.Send
                answer.timer.state == CheckInState.FIRED ->
                    if (answer.alertCancelled) TextDecision.DontSend else TextDecision.Send
                answer.timer.state == CheckInState.FIRED_NO_RECIPIENTS -> TextDecision.Send
                else -> TextDecision.DontSend
            }
        }
    }

    /** This phone's copy brought up to date. Null when there's nothing left to keep. */
    fun synced(timer: LocalTimer, server: ServerTimer?): LocalTimer? {
        if (server == null || server.timerId != timer.timerId) {
            // A start that isn't confirmed may still be on its way.
            return timer.takeIf { it.endsAtMillis == 0L }
        }
        if (server.state == CheckInState.CHECKED_IN) return null
        val moved = server.endsAtMillis != timer.endsAtMillis
        return timer.copy(
            state = server.state, endsAtMillis = server.endsAtMillis, eventId = server.eventId ?: timer.eventId,
            remindersShown = if (moved) 0 else timer.remindersShown
        )
    }

    fun expired(timer: LocalTimer, nowMillis: Long): Boolean =
        timer.endsAtMillis > 0L && nowMillis >= timer.fireAtMillis + KEEP_MILLIS

    /**
     * Whether the fired timer may become the Send screen's current alert. Never
     * over one that's unconfirmed, being cancelled, or has texts left to start.
     */
    fun canTakeOver(current: EmergencyPendingRequest?, timerId: String): Boolean = when {
        current == null || current.requestId == timerId -> true
        !current.completed || current.cancellationPending -> false
        else -> current.smsContactIds.isEmpty() || current.textsStarted
    }

    /** The fired alert for the Send screen: always finished, so it can't offer "Retry same alert". */
    fun sentRequest(
        timer: LocalTimer, smsContactIds: List<String>, eventContactIds: List<String>?, eventStatus: String?,
        eventEmailIds: List<String>? = null
    ): EmergencyPendingRequest? {
        val base = EmergencyPendingRequest(
            uid = timer.uid, requestId = timer.timerId, contactIds = eventContactIds.orEmpty(),
            smsContactIds = smsContactIds, trigger = AlertTrigger.CHECK_IN, textsStarted = timer.textsStarted,
            emailContactIds = eventEmailIds.orEmpty()
        )
        // A server event with emails but no in-app contacts is still a server alert, not texts only.
        val request = if (eventStatus == null || (eventContactIds.isNullOrEmpty() && eventEmailIds.isNullOrEmpty())) base.asSmsOnly()
        else base.confirmed(eventStatus, eventContactIds.orEmpty().distinct().size)
        return request.takeIf { it.isConsistent() }
    }

    /** Shown before signing out; null when there's nothing to say. */
    fun signOutWarning(timer: LocalTimer?, uid: String?): String? = when {
        timer == null || timer.uid != uid || timer.state != CheckInState.ACTIVE || timer.endsAtMillis <= 0L -> null
        timer.checkedIn -> "Your check-in isn't confirmed yet. If you sign out now, your contacts may still be alerted."
        else -> "Signing out doesn't stop your check-in timer. Your contacts will be alerted unless you sign in again and " +
                "check in. This phone won't remind you or send texts."
    }

    /** "1 h 05 min", "12 min", "0:45". */
    fun timeLeft(millis: Long): String {
        val seconds = (millis.coerceAtLeast(0L) + 999) / 1000
        val minutes = seconds / 60
        return when {
            minutes >= 60 -> "${minutes / 60} h ${(minutes % 60).toString().padStart(2, '0')} min"
            minutes >= 10 -> "$minutes min"
            else -> "$minutes:${(seconds % 60).toString().padStart(2, '0')}"
        }
    }

    /** What the user is told about a refused start or extension ([reason] is the server's). */
    fun refusalMessage(reason: String?): String? = when (reason) {
        "no_in_app_contact" -> "Nobody could be alerted. At least one emergency contact needs in-app alerts (linked, and " +
                "receiving alerts on their own phone) or email turned on in Emergency setup. Email also needs your own " +
                "address verified."
        "already_active" -> "A timer is already running on your account."
        "busy" -> "Your last alert is still going out. Try again in a minute."
        "changed" -> "The timer was changed on another phone. Check its new time."
        "too_long" -> "A timer can have at most 12 hours left."
        else -> null
    }
}
