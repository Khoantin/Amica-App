package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyPendingRequest
import com.example.androidapp.data.SentAlertSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * From a duress unlock until the app is locked, Quick Exit is used, the
 * account signs out or the process ends. Only in memory, so a restart ends it.
 * While it's on, what was sent during it is hidden, and cancelling and
 * "I'm okay" only look as if they worked.
 */
open class DuressSessionState {
    var active = false
        private set

    /** Phone time; alerts started from then on are hidden. */
    var hideFromMillis = 0L
        private set

    /** The current alert when the duress alert replaced it, shown in its place. */
    var previousRequestId: String? = null
        private set
    var previousSnapshot: String? = null
        private set

    /** What an Extend during the session shows instead of the timer it ended. */
    var shownTimer: LocalTimer? = null
        set(value) {
            field = value
            revision.value++
        }

    private val cancelled = mutableSetOf<String>()
    private val okay = mutableSetOf<String>()
    private val revision = MutableStateFlow(0)

    /** Changes whenever anything above does, so screens show it. */
    val changes: StateFlow<Int> = revision.asStateFlow()

    @Synchronized
    fun start(hideFromMillis: Long, previousRequestId: String?, previousSnapshot: String?) {
        reset()
        active = true
        this.hideFromMillis = hideFromMillis
        this.previousRequestId = previousRequestId
        this.previousSnapshot = previousSnapshot
        revision.value++
    }

    @Synchronized
    fun end() {
        if (!active) return
        reset()
        revision.value++
    }

    private fun reset() {
        active = false
        hideFromMillis = 0L
        previousRequestId = null
        previousSnapshot = null
        shownTimer = null
        cancelled.clear()
        okay.clear()
    }

    // ---------------- what's hidden ----------------

    /** The saved current alert is the duress alert, or anything that replaced the one from before. */
    fun hidesRequest(request: EmergencyPendingRequest?): Boolean =
        active && request != null &&
                (request.trigger == AlertTrigger.DURESS_PASSCODE || request.requestId != previousRequestId)

    /**
     * Whether the Send screen shows [saved] or the alert from before the session.
     * One it already shows ([shownId], just sent from it) stays.
     */
    fun showsSaved(saved: EmergencyPendingRequest?, shownId: String?): Boolean =
        !hidesRequest(saved) || saved?.requestId == shownId

    /** A duress alert, or one started during the session. Not started yet counts as now. */
    fun hidesAlert(triggerType: String?, startedAtMillis: Long?): Boolean =
        active && (triggerType == AlertTrigger.DURESS_PASSCODE || startedAtMillis == null || startedAtMillis >= hideFromMillis)

    /** A timer checked in on with the duress code. */
    fun hidesTimer(timer: LocalTimer?): Boolean = active && timer?.duress == true

    // ---------------- what only looks done ----------------

    @Synchronized
    fun pretendCancel(eventId: String) {
        if (active && cancelled.add(eventId)) revision.value++
    }

    @Synchronized
    fun pretendOkay(alertKey: String) {
        if (active && okay.add(alertKey)) revision.value++
    }

    fun isPretendCancelled(eventId: String?): Boolean = active && eventId != null && eventId in cancelled

    fun isPretendOkay(alertKey: String?): Boolean = active && alertKey != null && alertKey in okay

    /** [summary] as the session shows it. */
    fun shown(summary: SentAlertSummary?): SentAlertSummary? =
        if (summary != null && isPretendCancelled(summary.eventId)) summary.copy(status = "cancelled") else summary

    /** Recent alerts as the session shows them. */
    fun shown(alerts: List<SentAlertSummary>): List<SentAlertSummary> =
        if (!active) alerts else alerts.filterNot { hidesAlert(it.triggerType, it.startedAtMillis) }.map { shown(it)!! }
}

object DuressSession : DuressSessionState()
