package com.example.androidapp.pages.emergency

import com.example.androidapp.data.RecipientTimeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencyAlertLogicTest {

    // ---------------- contact readiness ----------------

    @Test
    fun readyNeedsALinkToAnotherAccountAndInAppOn() {
        assertEquals(ContactReadiness.READY, EmergencyAlertLogic.readiness("bob", true, "me"))
    }

    @Test
    fun notLinkedWinsOverInAppOff() {
        assertEquals(ContactReadiness.NOT_LINKED, EmergencyAlertLogic.readiness(null, false, "me"))
        assertEquals(ContactReadiness.NOT_LINKED, EmergencyAlertLogic.readiness(" ", true, "me"))
        assertEquals(ContactReadiness.NOT_LINKED, EmergencyAlertLogic.readiness("me", true, "me"))
    }

    @Test
    fun linkedButInAppOff() {
        assertEquals(ContactReadiness.IN_APP_OFF, EmergencyAlertLogic.readiness("bob", false, "me"))
    }

    // ---------------- message ----------------

    @Test
    fun overrideReplacesTheSavedMessage() {
        assertEquals("Saved", EmergencyAlertLogic.effectiveMessage(" Saved ", null))
        assertEquals("Call me", EmergencyAlertLogic.effectiveMessage("Saved", "  Call me "))
    }

    @Test
    fun messageMustBeOneToAThousandCharacters() {
        assertFalse(EmergencyAlertLogic.isValidMessage("   "))
        assertTrue(EmergencyAlertLogic.isValidMessage("x"))
        assertTrue(EmergencyAlertLogic.isValidMessage("x".repeat(1000)))
        assertFalse(EmergencyAlertLogic.isValidMessage("x".repeat(1001)))
    }

    // ---------------- refusal wording ----------------

    @Test
    fun everyServerReasonNamesTheContact() {
        for (reason in listOf("not_emergency_contact", "in_app_off", "not_linked",
            "recipient_inactive", "recipient_not_receiving")) {
            val text = EmergencyAlertLogic.refusalMessage(reason, "Sam")
            assertTrue("$reason: $text", text!!.contains("Sam"))
            assertTrue(text.contains("No alert was sent."))
        }
    }

    @Test
    fun reasonWordingMatchesTheFix() {
        assertTrue(EmergencyAlertLogic.refusalMessage("not_linked", "Sam")!!.contains("Link them in Contacts"))
        assertTrue(EmergencyAlertLogic.refusalMessage("in_app_off", "Sam")!!.contains("In-app alerts are off"))
        assertTrue(EmergencyAlertLogic.refusalMessage("recipient_not_receiving", "Sam")!!
            .contains("hasn't turned on receiving"))
    }

    @Test
    fun unknownContactAndUnknownReason() {
        assertTrue(EmergencyAlertLogic.refusalMessage("in_app_off", null)!!.startsWith("In-app alerts are off for A selected contact"))
        assertNull(EmergencyAlertLogic.refusalMessage("something_new", "Sam"))
        assertNull(EmergencyAlertLogic.refusalMessage(null, "Sam"))
    }

    // ---------------- timeline steps ----------------

    @Test
    fun aFreshAlertIsDeliveredAndWaitingOnTheRest() {
        val steps = EmergencyAlertLogic.steps(RecipientTimeline("r", deliveredAtMillis = 1_000))
        assertEquals(listOf("Delivered", "Notified", "Seen", "Response"), steps.map { it.title })
        assertEquals(listOf(StepState.DONE, StepState.WAITING, StepState.WAITING, StepState.WAITING),
            steps.map { it.state })
        assertEquals(1_000L, steps[0].atMillis)
    }

    @Test
    fun pushOutcomesMapToNotifiedStep() {
        fun notified(status: String) = EmergencyAlertLogic.steps(
            RecipientTimeline("r", deliveredAtMillis = 1, pushStatus = status, pushedAtMillis = 2))[1]
        assertEquals(StepState.DONE, notified("sent").state)
        assertEquals("Notification sent", notified("sent").detail)
        assertEquals(StepState.PROBLEM, notified("no_device").state)
        assertTrue(notified("no_device").detail.startsWith("No device"))
        assertEquals(StepState.PROBLEM, notified("failed").state)
        assertEquals(StepState.PROBLEM, notified("inactive").state)
        assertEquals(2L, notified("failed").atMillis)
    }

    @Test
    fun seenAndResponseShowWithTimes() {
        val steps = EmergencyAlertLogic.steps(RecipientTimeline("r", deliveredAtMillis = 1, pushStatus = "sent",
            pushedAtMillis = 2, seenAtMillis = 3, response = "on_my_way", respondedAtMillis = 4))
        assertEquals(StepState.DONE, steps[2].state); assertEquals(3L, steps[2].atMillis)
        assertEquals("On their way", steps[3].detail); assertEquals(4L, steps[3].atMillis)
    }

    @Test
    fun legacyAlertWithoutDeliveryTime() {
        val first = EmergencyAlertLogic.steps(RecipientTimeline("r", seenAtMillis = 3))[0]
        assertEquals(StepState.WAITING, first.state)
        assertNull(first.atMillis)
    }

    @Test
    fun summaryShowsTheFurthestStep() {
        assertEquals("Waiting", EmergencyAlertLogic.summary(RecipientTimeline("r")))
        assertEquals("Delivered", EmergencyAlertLogic.summary(RecipientTimeline("r", deliveredAtMillis = 1)))
        assertEquals("Seen", EmergencyAlertLogic.summary(RecipientTimeline("r", deliveredAtMillis = 1, seenAtMillis = 2)))
        assertEquals("Can't help right now", EmergencyAlertLogic.summary(
            RecipientTimeline("r", deliveredAtMillis = 1, seenAtMillis = 2, response = "cant_help")))
    }

    // ---------------- labels ----------------

    @Test
    fun responseLabelsForBothSides() {
        assertEquals("Calling you", EmergencyAlertLogic.senderResponseLabel("calling"))
        assertEquals("On their way", EmergencyAlertLogic.senderResponseLabel("on_my_way"))
        assertEquals("Can't help right now", EmergencyAlertLogic.senderResponseLabel("cant_help"))
        assertNull(EmergencyAlertLogic.senderResponseLabel(null))
        assertEquals(listOf("I'm calling", "On my way", "Can't help right now"),
            EmergencyAlertLogic.RESPONSES.map(EmergencyAlertLogic::recipientResponseLabel))
    }

    @Test
    fun statusAndSenderNameFallbacks() {
        assertEquals("Active", EmergencyAlertLogic.eventStatusLabel("active"))
        assertEquals("Cancelled", EmergencyAlertLogic.eventStatusLabel("cancelled"))
        assertEquals("Status unknown", EmergencyAlertLogic.eventStatusLabel(null))
        assertEquals("Sam", EmergencyAlertLogic.displaySenderName(" Sam "))
        assertEquals("Someone who trusts you", EmergencyAlertLogic.displaySenderName(""))
        assertEquals("Someone who trusts you", EmergencyAlertLogic.displaySenderName(null))
    }

    // ---------------- undo countdown ----------------

    @Test
    fun countdownRunsFiveSecondsRoundedUp() {
        val countdown = UndoCountdown(startedAtMillis = 10_000)
        assertEquals(5, countdown.secondsLeft(10_000))
        assertEquals(5, countdown.secondsLeft(10_001))
        assertEquals(4, countdown.secondsLeft(11_000))
        assertEquals(1, countdown.secondsLeft(14_999))
        assertEquals(0, countdown.secondsLeft(15_000))
    }

    @Test
    fun countdownIsDueOnlyAtTheEnd() {
        val countdown = UndoCountdown(startedAtMillis = 10_000)
        assertFalse(countdown.isDue(14_999))
        assertTrue(countdown.isDue(15_000))
        assertTrue(countdown.isDue(60_000))
    }

    @Test
    fun countdownNeverShowsMoreThanItsLengthWhenTheClockGoesBack() {
        assertEquals(5, UndoCountdown(startedAtMillis = 10_000).secondsLeft(0))
    }
}
