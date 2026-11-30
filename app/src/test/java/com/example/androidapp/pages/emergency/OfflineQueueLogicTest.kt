package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyPendingRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineQueueLogicTest {
    private val now = 1_800_000_000_000L
    private val queued = EmergencyPendingRequest(
        uid = "u", requestId = "6f1c2a4e-7b3d-4c8e-9a1f-2b3c4d5e6f70", contactIds = listOf("c1"),
        smsContactIds = listOf("s1"), waitingForSignal = true, pressedAtMillis = now - 60_000L
    )

    @Test
    fun onlyALackOfConnectionWaitsForSignal() {
        assertTrue(OfflineQueueLogic.queues(SendFailure.TRY_AGAIN))
        assertFalse(OfflineQueueLogic.queues(SendFailure.PERMANENT))
        assertFalse(OfflineQueueLogic.queues(SendFailure.REFUSED_CONTACT))
        assertFalse(OfflineQueueLogic.queues(SendFailure.BAD_LOCATION))
    }

    @Test
    fun aQueuedUnconfirmedAlertIsForwarded() {
        assertTrue(OfflineQueueLogic.shouldForward(queued, now))
    }

    @Test
    fun nothingElseIsForwarded() {
        assertFalse(OfflineQueueLogic.shouldForward(null, now))
        assertFalse(OfflineQueueLogic.shouldForward(queued.copy(waitingForSignal = false), now))
        // Confirmed already: a second call would only be a duplicate.
        assertFalse(OfflineQueueLogic.shouldForward(queued.confirmed("active", 1, now), now))
        // Texts only: there's no in-app part to send.
        assertFalse(OfflineQueueLogic.shouldForward(queued.asSmsOnly(), now))
        assertFalse(OfflineQueueLogic.shouldForward(queued.copy(contactIds = emptyList()), now))
        assertFalse(OfflineQueueLogic.shouldForward(queued.copy(cancellationPending = true), now))
    }

    @Test
    fun afterTwentyFourHoursItIsNoLongerSentByItself() {
        val limit = OfflineQueueLogic.MAX_AGE_MILLIS
        assertTrue(OfflineQueueLogic.shouldForward(queued.copy(pressedAtMillis = now - limit), now))
        assertFalse(OfflineQueueLogic.shouldForward(queued.copy(pressedAtMillis = now - limit - 1), now))
        // A clock moved back, or one saved before the press time existed, still goes.
        assertTrue(OfflineQueueLogic.shouldForward(queued.copy(pressedAtMillis = now + 3_600_000L), now))
        assertTrue(OfflineQueueLogic.shouldForward(queued.copy(pressedAtMillis = 0L), now))
    }

    @Test
    fun aConnectionFailureKeepsWaitingAndOthersActAsForAnUnattendedAlert() {
        assertEquals(ForwardStep.KeepWaiting,
            OfflineQueueLogic.afterFailure(SendFailure.TRY_AGAIN, listOf("c1"), null, hasLocation = true, hasTexts = true))
        assertEquals(ForwardStep.Then(NextStep.WithoutLocation),
            OfflineQueueLogic.afterFailure(SendFailure.BAD_LOCATION, listOf("c1"), null, hasLocation = true, hasTexts = true))
        assertEquals(ForwardStep.Then(NextStep.WithoutContact(listOf("c2"))),
            OfflineQueueLogic.afterFailure(SendFailure.REFUSED_CONTACT, listOf("c1", "c2"), "c1", hasLocation = false, hasTexts = false))
        assertEquals(ForwardStep.Then(NextStep.TextsOnly),
            OfflineQueueLogic.afterFailure(SendFailure.REFUSED_CONTACT, listOf("c1"), "c1", hasLocation = false, hasTexts = true))
        assertEquals(ForwardStep.Then(NextStep.LeaveSaved),
            OfflineQueueLogic.afterFailure(SendFailure.PERMANENT, listOf("c1"), null, hasLocation = false, hasTexts = false))
    }

    @Test
    fun reconnectingIsInternetArrivingNotStayingOrUnknown() {
        assertTrue(OfflineQueueLogic.reconnected(previous = false, current = true))
        // The first reading after starting with something queued.
        assertTrue(OfflineQueueLogic.reconnected(previous = null, current = true))
        assertFalse(OfflineQueueLogic.reconnected(previous = true, current = true))
        assertFalse(OfflineQueueLogic.reconnected(previous = true, current = false))
        assertFalse(OfflineQueueLogic.reconnected(previous = false, current = false))
        assertFalse(OfflineQueueLogic.reconnected(previous = null, current = null))
    }

    @Test
    fun confirmingClearsTheQueueAndKeepsTheFirstConfirmationTime() {
        val done = queued.confirmed("active", 1, atMillis = now)
        assertFalse(done.waitingForSignal)
        assertEquals(now, done.confirmedAtMillis)
        // A cancellation later confirms again; the time it was sent stays.
        assertEquals(now, done.confirmed("cancelled", 1, atMillis = now + 5_000L).confirmedAtMillis)
        assertNull(queued.confirmedAtMillis)
        assertFalse(queued.asSmsOnly().waitingForSignal)
    }
}
