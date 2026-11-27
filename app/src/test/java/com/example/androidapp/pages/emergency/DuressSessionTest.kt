package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyPendingRequest
import com.example.androidapp.data.SentAlertSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DuressSessionTest {
    private fun request(id: String, trigger: String = AlertTrigger.BUTTON) =
        EmergencyPendingRequest(uid = "u", requestId = id, contactIds = listOf("c"), smsContactIds = emptyList(), trigger = trigger)

    private fun summary(id: String, trigger: String = AlertTrigger.BUTTON, startedAt: Long? = 100L, status: String = "active") =
        SentAlertSummary(eventId = id, status = status, triggerType = trigger, startedAtMillis = startedAt,
            recipientCount = 1, message = "m")

    private fun timer(duress: Boolean) = LocalTimer(uid = "u", timerId = "t", clock = ServerClock(0L, 0L, 0L, 0), duress = duress)

    private fun started() = DuressSessionState().apply { start(hideFromMillis = 1_000L, previousRequestId = "old", previousSnapshot = "{}") }

    // ---------------- start and end ----------------

    @Test
    fun aNewSessionIsOffAndHidesNothing() {
        val session = DuressSessionState()
        assertFalse(session.active)
        assertFalse(session.hidesRequest(request("new", AlertTrigger.DURESS_PASSCODE)))
        assertFalse(session.hidesAlert(AlertTrigger.DURESS_PASSCODE, 5_000L))
        assertFalse(session.hidesTimer(timer(duress = true)))
        val alerts = listOf(summary("a", AlertTrigger.DURESS_PASSCODE))
        assertEquals(alerts, session.shown(alerts))
    }

    @Test
    fun startKeepsWhatItNeedsAndEndForgetsEverything() {
        val session = started()
        val changesBefore = session.changes.value
        assertTrue(session.active)
        assertEquals(1_000L, session.hideFromMillis)
        assertEquals("old", session.previousRequestId)
        assertEquals("{}", session.previousSnapshot)
        session.pretendCancel("e")
        session.pretendOkay("k")
        session.shownTimer = timer(duress = false)

        session.end()
        assertFalse(session.active)
        assertEquals(0L, session.hideFromMillis)
        assertNull(session.previousRequestId)
        assertNull(session.previousSnapshot)
        assertNull(session.shownTimer)
        assertFalse(session.isPretendCancelled("e"))
        assertFalse(session.isPretendOkay("k"))
        assertTrue("screens are told", session.changes.value > changesBefore)
    }

    @Test
    fun aSecondStartReplacesTheFirst() {
        val session = started()
        session.pretendCancel("e")
        session.start(hideFromMillis = 9_000L, previousRequestId = null, previousSnapshot = null)
        assertTrue(session.active)
        assertEquals(9_000L, session.hideFromMillis)
        assertNull(session.previousRequestId)
        assertFalse(session.isPretendCancelled("e"))
    }

    @Test
    fun endingTwiceIsHarmless() {
        val session = started()
        session.end()
        val changes = session.changes.value
        session.end()
        assertEquals(changes, session.changes.value)
    }

    // ---------------- what's hidden ----------------

    @Test
    fun theDuressAlertAndAnythingThatReplacedTheOldAlertAreHidden() {
        val session = started()
        assertTrue(session.hidesRequest(request("old", AlertTrigger.DURESS_PASSCODE)))
        assertTrue("sent during the session", session.hidesRequest(request("new")))
        assertFalse("the alert from before", session.hidesRequest(request("old")))
        assertFalse(session.hidesRequest(null))
    }

    @Test
    fun theSendScreenKeepsAnAlertItJustSent() {
        val session = started()
        assertFalse(session.showsSaved(request("new"), shownId = null))
        assertTrue(session.showsSaved(request("new"), shownId = "new"))
        assertTrue(session.showsSaved(request("old"), shownId = null))
        assertTrue(session.showsSaved(null, shownId = null))
    }

    @Test
    fun recentAlertsHideDuressAlertsAndAnythingStartedDuringTheSession() {
        val session = started()
        val shown = session.shown(listOf(
            summary("before", startedAt = 999L),
            summary("during", startedAt = 1_000L),
            summary("pending", startedAt = null),
            summary("olderDuress", AlertTrigger.DURESS_PASSCODE, startedAt = 10L),
            summary("timer", AlertTrigger.CHECK_IN, startedAt = 2_000L)
        ))
        assertEquals(listOf("before"), shown.map { it.eventId })
    }

    @Test
    fun onlyDuressTimersAreHidden() {
        val session = started()
        assertTrue(session.hidesTimer(timer(duress = true)))
        assertFalse(session.hidesTimer(timer(duress = false)))
        assertFalse(session.hidesTimer(null))
    }

    // ---------------- what only looks done ----------------

    @Test
    fun aPretendCancelShowsAsCancelledOnlyDuringTheSession() {
        val session = started()
        session.pretendCancel("before")
        assertEquals("cancelled", session.shown(summary("before"))?.status)
        assertEquals("cancelled", session.shown(listOf(summary("before", startedAt = 10L))).single().status)
        assertEquals("active", session.shown(summary("other"))?.status)
        session.end()
        assertEquals("the truth afterwards", "active", session.shown(summary("before"))?.status)
    }

    @Test
    fun nothingIsPretendedOutsideASession() {
        val session = DuressSessionState()
        session.pretendCancel("e")
        session.pretendOkay("k")
        assertFalse(session.isPretendCancelled("e"))
        assertFalse(session.isPretendOkay("k"))
    }

    @Test
    fun aPretendOkayIsRemembered() {
        val session = started()
        assertFalse(session.isPretendOkay("k"))
        session.pretendOkay("k")
        assertTrue(session.isPretendOkay("k"))
        assertFalse(session.isPretendOkay(null))
    }
}
