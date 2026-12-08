package com.example.androidapp.pages.emergency

import com.example.androidapp.connectivity.Reach
import com.example.androidapp.data.EmergencyPendingRequest
import com.example.androidapp.data.SmsAlertRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class OfflineAlertLogicTest {
    private val id = "6f1c2a4e-7b3d-4c8e-9a1f-2b3c4d5e6f70"
    private val pressed = 1_800_000_000_000L
    private val minute = 60_000L
    private val time: (Long) -> String = { "t+${(it - pressed) / minute}" }
    private val request = EmergencyPendingRequest(uid = "u", requestId = id, contactIds = listOf("c1"),
        smsContactIds = listOf("s1"), pressedAtMillis = pressed)

    private fun texts(vararg states: Pair<SmsState, String?>, key: String = id) = SmsAlertRecord(
        uid = "u", alertKey = key, text = "Help", startedAtMillis = pressed,
        statuses = states.mapIndexed { i, (state, reason) ->
            SmsContactStatus(key = "s$i", contactId = "s$i", name = "S$i", phone = "+1780555000$i", state = state, reason = reason,
                updatedAtMillis = pressed)
        }
    )

    private val noService = EmergencySmsLogic.sentFailureReason(EmergencySmsLogic.RESULT_ERROR_NO_SERVICE)
    private val radioOff = EmergencySmsLogic.sentFailureReason(EmergencySmsLogic.RESULT_ERROR_RADIO_OFF)

    @Test
    fun theTimelineWhileWaitingForSignal() {
        assertEquals("Texts sent t+0 · In-app alert waiting for signal…",
            OfflineAlertLogic.timeline(request.copy(waitingForSignal = true), texts(SmsState.SENT to null), sending = false, time))
    }

    @Test
    fun theTimelineOnceItWentAfterWaiting() {
        val sent = request.confirmed("active", 1, atMillis = pressed + 11 * minute)
        assertEquals("Texts sent t+0 · In-app alert waiting for signal… · Sent t+11 ✓",
            OfflineAlertLogic.timeline(sent, texts(SmsState.DELIVERED to null), sending = false, time))
    }

    @Test
    fun theTimelineDatesTimesOnDifferentDays() {
        val utc = TimeZone.getTimeZone("UTC")
        val dated: (Long) -> String = { "d" + time(it) }
        // pressed is 08:00 UTC; 18 hours later is the next day.
        val nextDay = request.confirmed("active", 1, atMillis = pressed + 18 * 60 * minute)
        assertEquals("Texts sent dt+0 · In-app alert waiting for signal… · Sent dt+1080 ✓",
            OfflineAlertLogic.timeline(nextDay, texts(SmsState.SENT to null), sending = false, time, dated, utc))
        val sameDay = request.confirmed("active", 1, atMillis = pressed + 11 * minute)
        assertEquals("Texts sent t+0 · In-app alert waiting for signal… · Sent t+11 ✓",
            OfflineAlertLogic.timeline(sameDay, texts(SmsState.SENT to null), sending = false, time, dated, utc))
    }

    @Test
    fun aQueuedAlertIsCalmOfflineAndRedOnlyForRealFailures() {
        // Waiting for signal and not online: no red error, the offline wording instead.
        assertTrue(OfflineAlertLogic.waitsQuietly(queued = true, internet = false))
        assertTrue(OfflineAlertLogic.waitsQuietly(queued = true, internet = null))
        assertEquals(OfflineAlertLogic.QUEUED_TEXT,
            OfflineAlertLogic.unconfirmedText(request.copy(waitingForSignal = true), internet = false))
        // Online, or a failure that isn't about connection: the real message.
        assertFalse(OfflineAlertLogic.waitsQuietly(queued = true, internet = true))
        assertFalse(OfflineAlertLogic.waitsQuietly(queued = false, internet = false))
        assertEquals("The in-app alert to 1 contact is saved, but the server hasn't confirmed it yet.",
            OfflineAlertLogic.unconfirmedText(request, internet = false))
    }

    @Test
    fun anAlertThatWentStraightAwayDoesNotClaimItWaited() {
        val sent = request.confirmed("active", 1, atMillis = pressed + 20_000L)
        assertEquals("Texts sent t+0 · In-app alert sent t+0 ✓",
            OfflineAlertLogic.timeline(sent, texts(SmsState.SENT to null), sending = false, time))
    }

    @Test
    fun theTimelineSaysWhatReallyHappenedToTheTexts() {
        val waiting = request.copy(waitingForSignal = true)
        assertEquals("Texts didn't send · In-app alert waiting for signal…",
            OfflineAlertLogic.timeline(waiting, texts(SmsState.FAILED to noService), sending = false, time))
        assertEquals("Sending texts… · Sending in-app alert…",
            OfflineAlertLogic.timeline(waiting, texts(SmsState.SENDING to null), sending = true, time))
        // Another alert's texts aren't this one's.
        assertEquals("In-app alert waiting for signal…",
            OfflineAlertLogic.timeline(waiting, texts(SmsState.SENT to null, key = "other"), sending = false, time))
    }

    @Test
    fun textsOnlyAndNothingSavedHaveNoInAppLine() {
        assertEquals("Texts sent t+0", OfflineAlertLogic.timeline(request.asSmsOnly(), texts(SmsState.SENT to null), sending = false, time))
        assertNull(OfflineAlertLogic.timeline(null, null, sending = false, time))
        // Not waiting and not confirmed: the retry card says what to do.
        assertNull(OfflineAlertLogic.timeline(request.copy(smsContactIds = emptyList()), null, sending = false, time))
    }

    @Test
    fun the911CardShowsWithNoServiceOrWhenTheTextsFailedForLackOfIt() {
        assertTrue(OfflineAlertLogic.shows911(Reach.NO_SERVICE, null, null))
        assertTrue(OfflineAlertLogic.shows911(Reach.ONLINE, texts(SmsState.FAILED to noService), id))
        assertTrue(OfflineAlertLogic.shows911(Reach.OFFLINE_WITH_SIGNAL, texts(SmsState.FAILED to radioOff, SmsState.FAILED to "Other"), id))
    }

    @Test
    fun the911CardStaysAwayOtherwise() {
        // Not known yet: say nothing.
        assertFalse(OfflineAlertLogic.shows911(Reach.UNKNOWN, null, null))
        assertFalse(OfflineAlertLogic.shows911(Reach.OFFLINE_WITH_SIGNAL, null, null))
        // One text went, so texts can go.
        assertFalse(OfflineAlertLogic.shows911(Reach.ONLINE, texts(SmsState.FAILED to noService, SmsState.SENT to null), id))
        // Failed for another reason (no permission, for example).
        assertFalse(OfflineAlertLogic.shows911(Reach.ONLINE, texts(SmsState.FAILED to "Other"), id))
        // Another alert's failure.
        assertFalse(OfflineAlertLogic.shows911(Reach.ONLINE, texts(SmsState.FAILED to noService, key = "other"), id))
        assertFalse(OfflineAlertLogic.shows911(Reach.ONLINE, texts(SmsState.FAILED to noService), null))
    }

    @Test
    fun aTimerHasFiredOrIsAboutTo() {
        val now = pressed
        assertTrue(OfflineAlertLogic.timerFiredOrDue(fired = true, endsAtMillis = null, nowMillis = now))
        assertTrue(OfflineAlertLogic.timerFiredOrDue(fired = false, endsAtMillis = now + 5 * minute, nowMillis = now))
        assertTrue(OfflineAlertLogic.timerFiredOrDue(fired = false, endsAtMillis = now - minute, nowMillis = now))
        assertFalse(OfflineAlertLogic.timerFiredOrDue(fired = false, endsAtMillis = now + 5 * minute + 1, nowMillis = now))
        assertFalse(OfflineAlertLogic.timerFiredOrDue(fired = false, endsAtMillis = null, nowMillis = now))
    }

    @Test
    fun emailIsPartOfTheTimeline() {
        val emailOnly = request.copy(contactIds = emptyList(), smsContactIds = emptyList(), emailContactIds = listOf("k"))
        assertEquals("Email sent t+0 ✓", OfflineAlertLogic.timeline(emailOnly.confirmed("active", 0, pressed), null, false, time))
        assertEquals("Sending email…", OfflineAlertLogic.timeline(emailOnly, null, true, time))
        val all = request.copy(emailContactIds = listOf("k")).confirmed("active", 1, pressed)
        assertEquals("Texts sent t+0 · In-app alert sent t+0 ✓ · Email sent ✓",
            OfflineAlertLogic.timeline(all, texts(SmsState.SENT to null), false, time))
    }
}
