package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyLocationSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenTriggerLogicTest {
    private fun next(
        failure: SendFailure, contactIds: List<String> = listOf("a", "b"), refused: String? = null,
        hasLocation: Boolean = true, hasTexts: Boolean = true, retries: Int = 0
    ) = HiddenTriggerLogic.afterFailure(failure, contactIds, refused, hasLocation, hasTexts, retries)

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
