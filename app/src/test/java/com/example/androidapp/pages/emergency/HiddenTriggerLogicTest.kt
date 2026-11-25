package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyLocationSnapshot
import com.example.androidapp.data.EmergencyPendingRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenTriggerLogicTest {
    private fun next(
        failure: SendFailure, contactIds: List<String> = listOf("a", "b"), refused: String? = null,
        hasLocation: Boolean = true, hasTexts: Boolean = true, retries: Int = 0
    ) = HiddenTriggerLogic.afterFailure(failure, contactIds, refused, hasLocation, hasTexts, retries)

    // ---------------- the hold ----------------

    @Test
    fun onlyAStillSingleFingerKeepsHolding() {
        fun holding(moved: Float = 0f, pointers: Int = 1, consumed: Boolean = false) =
            HiddenTriggerLogic.stillHolding(moved, 16f, pointers, consumed)
        assertTrue(holding())
        assertTrue("a small wobble", holding(moved = 16f))
        assertFalse("moved", holding(moved = 16.1f))
        assertFalse("lifted", holding(pointers = 0))
        assertFalse("second finger", holding(pointers = 2))
        assertFalse("scrolling", holding(consumed = true))
        assertEquals(2_000L, HiddenTriggerLogic.HOLD_MILLIS)
    }

    // ---------------- cooldown ----------------

    @Test
    fun cooldownLastsThirtySecondsFromTheSend() {
        assertFalse("never sent", TriggerCooldown.isActive(null, 0))
        assertTrue(TriggerCooldown.isActive(1_000, 1_000))
        assertTrue(TriggerCooldown.isActive(1_000, 30_999))
        assertFalse(TriggerCooldown.isActive(1_000, 31_000))
        assertTrue("just after boot counts", TriggerCooldown.isActive(0, 10))
    }

    @Test
    fun aRebootEndsTheCooldown() = assertFalse(TriggerCooldown.isActive(9_000_000, 20_000))

    @Test
    fun duringTheCooldownATriggerOnlyShowsTheUpdatedBar() {
        fun respond(now: Long, lastSent: Long? = 1_000) = HiddenTriggerLogic.respond(true, false, false, lastSent, now)
        assertEquals(TriggerResponse.SHOW_UPDATED, respond(1_000))
        assertEquals(TriggerResponse.SHOW_UPDATED, respond(30_999))
        assertEquals(TriggerResponse.START, respond(31_000))
        assertEquals("never sent, or only cancelled", TriggerResponse.START, respond(1_000, lastSent = null))
    }

    @Test
    fun aTriggerThatIsOffOrAlreadyRunningShowsNothingNew() {
        listOf(null, 1_000L).forEach { lastSent ->
            listOf(false, true).forEach { retrying ->
                assertEquals(TriggerResponse.IGNORE, HiddenTriggerLogic.respond(false, false, retrying, lastSent, 2_000))
                assertEquals(TriggerResponse.IGNORE, HiddenTriggerLogic.respond(true, true, retrying, lastSent, 2_000))
            }
        }
    }

    @Test
    fun theCooldownEndsAtTheLaterOfThirtySecondsAndTheLastRetry() {
        fun respond(now: Long, retrying: Boolean) = HiddenTriggerLogic.respond(true, false, retrying, 1_000, now)
        assertEquals("retries done early", TriggerResponse.SHOW_UPDATED, respond(30_999, retrying = false))
        assertEquals("both running", TriggerResponse.SHOW_UPDATED, respond(30_999, retrying = true))
        assertEquals("still retrying", TriggerResponse.SHOW_UPDATED, respond(31_000, retrying = true))
        assertEquals("however long", TriggerResponse.SHOW_UPDATED, respond(300_000, retrying = true))
        assertEquals("retries done late", TriggerResponse.START, respond(300_000, retrying = false))
    }

    // ---------------- the previous alert's retries ----------------

    private val previous = EmergencyPendingRequest("u1", "r1", listOf("a"), listOf("a"), AlertTrigger.COVER_GESTURE)
    private val alerts = AlertsInProgress()
    private fun blocking(saved: EmergencyPendingRequest?, uid: String = "u1", now: Long = 2_000) =
        alerts.isBlocking(uid, saved, now)

    @Test
    fun anAlertBlocksUntilItsRetriesFinish() {
        val entry = alerts.start(previous, 1_000)
        assertTrue(blocking(previous))
        assertTrue("a contact was dropped for the next try", blocking(previous.copy(contactIds = listOf("b"))))
        assertTrue("it couldn't be saved or read", blocking(null))
        alerts.finish(entry)
        assertFalse("refused or given up", blocking(previous))
    }

    @Test
    fun aSendScreenAlertBlocksToo() {
        val sent = previous.copy(trigger = AlertTrigger.BUTTON)
        alerts.start(sent, 1_000)
        assertTrue(blocking(sent))
        assertFalse("another account", blocking(null, uid = "u2"))
        assertFalse(blocking(sent.confirmed("active", 1)))
        assertEquals("with no hidden alert sent before", TriggerResponse.SHOW_UPDATED,
            HiddenTriggerLogic.respond(true, false, blocking(sent), null, 2_000))
    }

    @Test
    fun afterTwoMinutesANewAlertCanAlwaysStart() {
        alerts.start(previous, 1_000)
        assertTrue(blocking(previous, now = 120_999))
        assertFalse(blocking(previous, now = 121_000))
        assertFalse("unreadable", blocking(null, now = 121_000))
        assertEquals(TriggerResponse.START,
            HiddenTriggerLogic.respond(true, false, blocking(previous, now = 121_000), 1_000, 121_000))
    }

    @Test
    fun furtherTriesOfTheSameAlertDontExtendTheTwoMinutes() {
        alerts.start(previous, 1_000)
        val nextTry = alerts.start(previous, 100_000)
        assertFalse(blocking(previous, now = 121_000))
        alerts.finish(nextTry)
        assertTrue("one try ending leaves the retries going", blocking(previous, now = 120_999))
    }

    @Test
    fun aNewerAlertHasItsOwnTwoMinutes() {
        val newer = previous.copy(requestId = "r2")
        val older = alerts.start(previous, 1_000)
        assertFalse("replaced from the Send screen", blocking(newer))
        alerts.start(newer, 100_000)
        alerts.finish(older)
        assertTrue(blocking(newer, now = 219_999))
        assertFalse(blocking(newer, now = 220_000))
    }

    @Test
    fun aConfirmedTextOnlyOrCancelledAlertNoLongerBlocks() {
        alerts.start(previous, 1_000)
        alerts.start(previous, 1_000)
        assertFalse(blocking(previous.confirmed("active", 1)))
        assertFalse(blocking(previous.asSmsOnly()))
        alerts.cancel("r1")
        assertFalse(blocking(previous))
    }

    @Test
    fun afterARestartOnlyTheThirtySecondsCount() {
        // A new process has nothing in progress, even with an unconfirmed alert saved.
        val retrying = blocking(previous)
        fun respond(now: Long) = HiddenTriggerLogic.respond(true, false, retrying, 1_000, now)
        assertEquals(TriggerResponse.SHOW_UPDATED, respond(30_999))
        assertEquals(TriggerResponse.START, respond(31_000))
    }

    // ---------------- cancel window ----------------

    @Test
    fun theWindowIsFiveSeconds() {
        val window = TriggerWindow(1_000)
        assertFalse(window.isDue(1_000))
        assertFalse(window.isDue(5_999))
        assertTrue(window.isDue(6_000))
    }

    @Test
    fun aCancelledWindowNeverSends() {
        val window = TriggerWindow(0)
        assertTrue(window.cancel())
        assertFalse(window.claimSend())
        assertFalse(window.cancel())
    }

    @Test
    fun aWindowSendsOnceAndThenCannotBeCancelled() {
        val window = TriggerWindow(0)
        assertTrue(window.claimSend())
        assertFalse(window.claimSend())
        assertFalse(window.cancel())
    }

    // ---------------- after a failed call ----------------

    @Test
    fun aRefusedContactIsDroppedAndTheRestAlerted() {
        assertEquals(NextStep.WithoutContact(listOf("b")), next(SendFailure.REFUSED_CONTACT, refused = "a"))
        assertEquals(NextStep.TextsOnly, next(SendFailure.REFUSED_CONTACT, listOf("a"), "a"))
        assertEquals(NextStep.LeaveSaved, next(SendFailure.REFUSED_CONTACT, listOf("a"), "a", hasTexts = false))
        // A name we didn't send can't loop forever.
        assertEquals(NextStep.LeaveSaved, next(SendFailure.REFUSED_CONTACT, refused = "x"))
        assertEquals(NextStep.LeaveSaved, next(SendFailure.REFUSED_CONTACT))
    }

    @Test
    fun noInternetRetriesThreeTimesThenStaysSaved() {
        val delays = generateSequence(0) { it + 1 }.map { next(SendFailure.TRY_AGAIN, retries = it) }
            .takeWhile { it is NextStep.RetryAfter }.map { (it as NextStep.RetryAfter).delayMillis }.toList()
        assertEquals(3, delays.size)
        assertTrue("past the server's 30-second limit", delays.sum() > 30_000)
        assertEquals(NextStep.LeaveSaved, next(SendFailure.TRY_AGAIN, retries = 3))
    }

    @Test
    fun aRejectedLocationIsLeftOutOnce() {
        assertEquals(NextStep.WithoutLocation, next(SendFailure.BAD_LOCATION))
        assertEquals(NextStep.LeaveSaved, next(SendFailure.BAD_LOCATION, hasLocation = false))
        assertEquals(NextStep.LeaveSaved, next(SendFailure.PERMANENT))
    }

    // ---------------- text length on the cover ----------------

    private val location = EmergencyLocationSnapshot(53.5461, -113.4938, 25.0, 1L)

    @Test
    fun ordinaryTextsAreNotShortened() {
        assertEquals("Please call me", HiddenTriggerLogic.coverSmsText(" Please call me ", null, null, 10))
        val full = EmergencySmsLogic.buildSmsText("x".repeat(1000), location, "3:04 PM")
        assertEquals(full, HiddenTriggerLogic.coverSmsText("x".repeat(1000), location, "3:04 PM", 1))
    }

    @Test
    fun longTextsToManyStayUnderAndroidsPrompt() {
        for (count in 1..10) for (message in listOf("x".repeat(1000), "😀".repeat(500))) {
            val text = HiddenTriggerLogic.coverSmsText(message, location, "3:04 PM", count)
            assertTrue("$count", EmergencySmsLogic.segmentCount(text) * count <= HiddenTriggerLogic.MAX_TOTAL_SMS_PARTS)
            assertTrue("keeps the link", text.contains("https://maps.google.com/?q=53.546100,-113.493800"))
            assertTrue("keeps some message", text.startsWith(message.take(2)))
            assertFalse("no half emoji", text.substringBefore("\n").last().isHighSurrogate())
        }
    }
}
