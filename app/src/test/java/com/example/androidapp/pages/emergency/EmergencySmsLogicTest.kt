package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyLocationSnapshot
import com.example.androidapp.data.SmsRecipient
import com.example.androidapp.pages.emergency.EmergencySmsLogic.RESULT_ERROR_GENERIC_FAILURE
import com.example.androidapp.pages.emergency.EmergencySmsLogic.RESULT_ERROR_NO_SERVICE
import com.example.androidapp.pages.emergency.EmergencySmsLogic.RESULT_ERROR_RADIO_OFF
import com.example.androidapp.pages.emergency.EmergencySmsLogic.RESULT_OK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencySmsLogicTest {

    // ---------------- E.164 ----------------

    @Test
    fun validE164Numbers() {
        assertTrue(EmergencySmsLogic.isValidE164("+15555215554"))
        assertTrue(EmergencySmsLogic.isValidE164("+447911123456"))
        assertTrue(EmergencySmsLogic.isValidE164("+12345678")) // 8 digits, the shortest allowed
        assertTrue(EmergencySmsLogic.isValidE164("+123456789012345")) // 15 digits, the longest
    }

    @Test
    fun invalidE164Numbers() {
        for (bad in listOf(null, "", "5555215554", "15555215554", "+05555215554", "+1 555 521 5554",
            "+1-555-521-5554", "+1234567", "+1234567890123456", "+1555521555a", " +15555215554")) {
            assertFalse("$bad", EmergencySmsLogic.isValidE164(bad))
        }
    }

    // ---------------- readiness with both channels ----------------

    @Test
    fun channelsCombineInAppAndSms() {
        val both = EmergencySmsLogic.channels("bob", true, true, "+15555215554", "me")
        assertTrue(both.inApp); assertTrue(both.sms); assertTrue(both.selectable)

        val smsOnly = EmergencySmsLogic.channels(null, false, true, "+15555215554", "me")
        assertFalse(smsOnly.inApp); assertTrue(smsOnly.sms); assertTrue(smsOnly.selectable)

        val inAppOnly = EmergencySmsLogic.channels("bob", true, false, "+15555215554", "me")
        assertTrue(inAppOnly.inApp); assertFalse(inAppOnly.sms)

        val neither = EmergencySmsLogic.channels("bob", false, true, "555", "me")
        assertFalse(neither.selectable)
    }

    @Test
    fun smsNeedsTheFlagAndAValidNumber() {
        assertFalse(EmergencySmsLogic.smsReady(false, "+15555215554"))
        assertFalse(EmergencySmsLogic.smsReady(true, "555 5215554"))
        assertTrue(EmergencySmsLogic.smsReady(true, "+15555215554"))
    }

    // ---------------- dispatch decision ----------------

    @Test
    fun noInAppContactsSkipsTheServerCall() {
        val plan = EmergencySmsLogic.plan(listOf("mum" to ContactChannels(inApp = false, sms = true)))
        assertFalse(plan.callServer)
        assertEquals(listOf("mum"), plan.smsContactIds)
        assertTrue(plan.inAppContactIds.isEmpty())
    }

    @Test
    fun mixedContactsSplitByChannelAndBothGetBoth() {
        val plan = EmergencySmsLogic.plan(listOf(
            "sam" to ContactChannels(inApp = true, sms = true),
            "mum" to ContactChannels(inApp = false, sms = true),
            "bob" to ContactChannels(inApp = true, sms = false)
        ))
        assertTrue(plan.callServer)
        assertEquals(listOf("bob", "sam"), plan.inAppContactIds)
        assertEquals(listOf("mum", "sam"), plan.smsContactIds)
    }

    @Test
    fun inAppOnlyPlanSendsNoTexts() {
        val plan = EmergencySmsLogic.plan(listOf("bob" to ContactChannels(inApp = true, sms = false)))
        assertTrue(plan.callServer)
        assertTrue(plan.smsContactIds.isEmpty())
    }

    // ---------------- SMS text ----------------

    @Test
    fun textWithoutLocationIsJustTheMessage() {
        assertEquals("Please call me", EmergencySmsLogic.buildSmsText("  Please call me ", null, "3:04 PM"))
    }

    @Test
    fun textWithLocationAddsAMapLinkAccuracyAndTime() {
        val text = EmergencySmsLogic.buildSmsText("Please call me",
            EmergencyLocationSnapshot(53.5461234, -113.4938, 24.7, 1_000L), "3:04 PM")
        assertEquals("Please call me\nLocation: https://maps.google.com/?q=53.546123,-113.493800 " +
                "(accuracy ~24 m, at 3:04 PM)", text)
    }

    @Test
    fun locationTextUsesDotsWhateverTheLocale() {
        val previous = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            val text = EmergencySmsLogic.buildSmsText("Hi", EmergencyLocationSnapshot(1.5, 2.25, 5.0, 1L), null)
            assertTrue(text, text.contains("?q=1.500000,2.250000 (accuracy ~5 m)"))
        } finally {
            java.util.Locale.setDefault(previous)
        }
    }

    @Test
    fun shortGsmTextIsOnePart() {
        assertEquals(1, EmergencySmsLogic.segmentCount("Please call me"))
        assertEquals(1, EmergencySmsLogic.segmentCount("x".repeat(160)))
    }

    @Test
    fun longGsmTextSplitsIntoParts() {
        assertEquals(2, EmergencySmsLogic.segmentCount("x".repeat(161)))
        assertEquals(2, EmergencySmsLogic.segmentCount("x".repeat(306)))
        assertEquals(3, EmergencySmsLogic.segmentCount("x".repeat(307)))
        // A location line pushes a 140-character message into two texts.
        val withLocation = EmergencySmsLogic.buildSmsText("x".repeat(140),
            EmergencyLocationSnapshot(53.5461, -113.4938, 25.0, 1L), "3:04 PM")
        assertEquals(2, EmergencySmsLogic.segmentCount(withLocation))
    }

    @Test
    fun extendedGsmCharactersCountDouble() {
        assertEquals(1, EmergencySmsLogic.segmentCount("€".repeat(80)))
        assertEquals(2, EmergencySmsLogic.segmentCount("€".repeat(81)))
    }

    @Test
    fun emojiForcesUnicodeParts() {
        assertEquals(1, EmergencySmsLogic.segmentCount("x".repeat(68) + "😀"))
        assertEquals(2, EmergencySmsLogic.segmentCount("x".repeat(69) + "😀"))
    }

    // ---------------- status mapping ----------------

    private fun status(parts: Int = 1) = SmsContactStatus("sam", "sam", "Sam", "+15555215554", partCount = parts)

    @Test
    fun singlePartSentThenDelivered() {
        val sent = EmergencySmsLogic.applySent(status(), RESULT_OK, 10)
        assertEquals(SmsState.SENT, sent.state)
        val delivered = EmergencySmsLogic.applyDelivered(sent, RESULT_OK, 20)
        assertEquals(SmsState.DELIVERED, delivered.state)
        assertEquals(20L, delivered.updatedAtMillis)
    }

    @Test
    fun multipartIsSentOnlyWhenEveryPartIs() {
        var s = EmergencySmsLogic.applySent(status(parts = 3), RESULT_OK, 1)
        assertEquals(SmsState.SENDING, s.state)
        s = EmergencySmsLogic.applySent(s, RESULT_OK, 2)
        assertEquals(SmsState.SENDING, s.state)
        s = EmergencySmsLogic.applySent(s, RESULT_OK, 3)
        assertEquals(SmsState.SENT, s.state)
        s = EmergencySmsLogic.applyDelivered(s, RESULT_OK, 4)
        assertEquals(SmsState.SENT, s.state)
        s = EmergencySmsLogic.applyDelivered(EmergencySmsLogic.applyDelivered(s, RESULT_OK, 5), RESULT_OK, 6)
        assertEquals(SmsState.DELIVERED, s.state)
    }

    @Test
    fun anyFailedPartFailsTheContactWithAReason() {
        val noService = EmergencySmsLogic.applySent(status(parts = 2), RESULT_ERROR_NO_SERVICE, 1)
        assertEquals(SmsState.FAILED, noService.state)
        assertEquals("No mobile service", noService.reason)
        // A later success can't undo a failure.
        assertEquals(SmsState.FAILED, EmergencySmsLogic.applySent(noService, RESULT_OK, 2).state)
        assertEquals(SmsState.FAILED, EmergencySmsLogic.applyDelivered(noService, RESULT_OK, 3).state)
    }

    @Test
    fun failureReasons() {
        assertEquals("Mobile network is off (airplane mode?)", EmergencySmsLogic.sentFailureReason(RESULT_ERROR_RADIO_OFF))
        assertEquals(EmergencySmsLogic.REASON_GENERIC, EmergencySmsLogic.sentFailureReason(RESULT_ERROR_GENERIC_FAILURE))
        assertEquals(EmergencySmsLogic.REASON_GENERIC, EmergencySmsLogic.sentFailureReason(99))
    }

    @Test
    fun aDeliveryReportArrivingFirstStillEndsDelivered() {
        val delivered = EmergencySmsLogic.applyDelivered(status(), RESULT_OK, 1)
        assertEquals(SmsState.DELIVERED, delivered.state)
        assertEquals(SmsState.DELIVERED, EmergencySmsLogic.applySent(delivered, RESULT_OK, 2).state)
    }

    @Test
    fun aFailedDeliveryReportIsIgnored() {
        val sent = EmergencySmsLogic.applySent(status(), RESULT_OK, 1)
        assertEquals(SmsState.SENT, EmergencySmsLogic.applyDelivered(sent, RESULT_ERROR_GENERIC_FAILURE, 2).state)
    }

    @Test
    fun labelsAndFallback() {
        val failed = EmergencySmsLogic.failed(status(), EmergencySmsLogic.REASON_PERMISSION, 1)
        assertEquals("Failed: SMS permission is off", EmergencySmsLogic.stateLabel(failed))
        assertEquals("Sending…", EmergencySmsLogic.stateLabel(status()))
        assertEquals(listOf(failed), EmergencySmsLogic.needsFallback(listOf(failed, EmergencySmsLogic.applySent(status(), RESULT_OK, 1))))
    }

    // ---------------- one text per contact ----------------

    @Test
    fun contactsSharingANumberGetOneText() {
        val merged = EmergencySmsLogic.mergeByPhone(listOf(
            SmsRecipient("u2", "U2", "+15555215556"),
            SmsRecipient("mum", "Mum", "+15555215556"),
            SmsRecipient("sam", "Sam", "+15555215554")
        ))
        assertEquals(listOf(
            SmsRecipient("u2", "U2 and Mum", "+15555215556"),
            SmsRecipient("sam", "Sam", "+15555215554")
        ), merged)
        // Same person saved twice: no doubled or blank names.
        assertEquals("Mum", EmergencySmsLogic.mergeByPhone(listOf(SmsRecipient("a", "Mum", "+15555215556"),
            SmsRecipient("b", "Mum", "+15555215556"), SmsRecipient("c", "", "+15555215556"))).single().name)
        assertEquals(emptyList<SmsRecipient>(), EmergencySmsLogic.mergeByPhone(emptyList()))
    }

    @Test
    fun oneAlertStartsItsTextsOnce() {
        val claims = OnceClaims()
        assertTrue(claims.claim("uid:a", alreadySaved = false))
        assertFalse(claims.claim("uid:a", alreadySaved = false))
        assertTrue(claims.isClaimed("uid:a"))
        // Another alert, or another account, is separate.
        assertTrue(claims.claim("uid:b", alreadySaved = false))
        // After a restart only the saved flag is left, and it still blocks.
        assertFalse(OnceClaims().claim("uid:a", alreadySaved = true))
    }

    @Test
    fun theFallbackWarnsOnlyWhenATextMayHaveGone() {
        fun failed(reason: String) = EmergencySmsLogic.failed(status(), reason, 1)
        val noService = EmergencySmsLogic.applySent(status(parts = 2), RESULT_ERROR_NO_SERVICE, 1)
        assertFalse(EmergencySmsLogic.mayHaveText(failed(EmergencySmsLogic.REASON_PERMISSION)))
        assertFalse(EmergencySmsLogic.mayHaveText(failed(EmergencySmsLogic.REASON_NO_SMS)))
        assertFalse(EmergencySmsLogic.mayHaveText(noService))
        assertFalse(EmergencySmsLogic.mayHaveText(EmergencySmsLogic.applySent(status(), RESULT_ERROR_RADIO_OFF, 1)))
        // A generic failure can be reported for a text that went.
        assertTrue(EmergencySmsLogic.mayHaveText(EmergencySmsLogic.applySent(status(), RESULT_ERROR_GENERIC_FAILURE, 1)))
        // Part of it went, before or after the failed part.
        assertTrue(EmergencySmsLogic.mayHaveText(EmergencySmsLogic.applySent(noService, RESULT_OK, 2)))
        val firstPartSent = EmergencySmsLogic.applySent(status(parts = 2), RESULT_OK, 1)
        assertTrue(EmergencySmsLogic.mayHaveText(EmergencySmsLogic.applySent(firstPartSent, RESULT_ERROR_NO_SERVICE, 2)))

        assertFalse(EmergencySmsLogic.fallbackNeedsWarning(listOf(noService), alreadyOpened = false))
        assertTrue(EmergencySmsLogic.fallbackNeedsWarning(listOf(noService), alreadyOpened = true))
        assertTrue(EmergencySmsLogic.fallbackNeedsWarning(listOf(noService, failed(EmergencySmsLogic.REASON_GENERIC)), alreadyOpened = false))
    }

    @Test
    fun smsToUriJoinsDistinctNumbers() {
        assertEquals("smsto:+15555215554;+15555215556",
            EmergencySmsLogic.smsToUri(listOf("+15555215554", "+15555215556", "+15555215554")))
    }
}
