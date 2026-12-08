package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyLocationSnapshot
import com.example.androidapp.data.SmsRecipient
import com.example.androidapp.pages.emergency.EmergencySmsLogic.RESULT_ERROR_GENERIC_FAILURE
import com.example.androidapp.pages.emergency.EmergencySmsLogic.RESULT_ERROR_NO_SERVICE
import com.example.androidapp.pages.emergency.EmergencySmsLogic.RESULT_ERROR_RADIO_OFF
import com.example.androidapp.pages.emergency.EmergencySmsLogic.RESULT_OK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    // ---------------- email ----------------

    @Test
    fun emailNeedsTheOptInAndAValidAddress() {
        assertTrue(EmergencySmsLogic.emailReady(true, "kim@example.com"))
        assertFalse(EmergencySmsLogic.emailReady(false, "kim@example.com"))
        for (bad in listOf(null, "", "kim", "kim@example", "k im@example.com", "a@b@c.com")) {
            assertFalse(bad.toString(), EmergencySmsLogic.emailReady(true, bad))
        }
        val channels = EmergencySmsLogic.channels(null, false, false, null, "me", emailOptIn = true, email = "kim@example.com")
        assertTrue(channels.email && channels.selectable && !channels.inApp && !channels.sms)
    }

    @Test
    fun emailOnlyPlanCallsTheServer() {
        val plan = EmergencySmsLogic.plan(listOf("kim" to ContactChannels(inApp = false, sms = false, email = true)))
        assertTrue(plan.callServer)
        assertEquals(listOf("kim"), plan.emailContactIds)
        assertTrue(plan.inAppContactIds.isEmpty() && plan.smsContactIds.isEmpty())
    }

    @Test
    fun aContactCanGetEveryChannel() {
        val plan = EmergencySmsLogic.plan(listOf(
            "sam" to ContactChannels(inApp = true, sms = true, email = true),
            "mum" to ContactChannels(inApp = false, sms = true, email = false)
        ))
        assertEquals(listOf("sam"), plan.inAppContactIds)
        assertEquals(listOf("mum", "sam"), plan.smsContactIds)
        assertEquals(listOf("sam"), plan.emailContactIds)
    }

    @Test
    fun smsOnlyStaysServerFreeEvenWithEmailOffForEveryone() {
        val plan = EmergencySmsLogic.plan(listOf(
            "mum" to ContactChannels(inApp = false, sms = true, email = false),
            "dad" to EmergencySmsLogic.channels(null, false, true, "+17805550100", "me", emailOptIn = false, email = "dad@example.com")
        ))
        assertFalse(plan.callServer)
        assertTrue(plan.emailContactIds.isEmpty())
    }

    /** The email (functions/mail.js locationLine) and the SMS must write the same location line. */
    @Test
    fun locationLineMatchesTheServersEmail() {
        val fixture = listOf("../functions/testdata/location-lines.txt", "functions/testdata/location-lines.txt")
            .map { java.io.File(it) }.first { it.exists() }
        val cases = fixture.readLines().filter { it.isNotBlank() && !it.startsWith("#") }
        assertTrue(cases.size >= 4)
        for (case in cases) {
            val (input, expected) = case.split("|")
            val (lat, lng, acc) = input.split(",").map { it.toDouble() }
            val text = EmergencySmsLogic.buildSmsText("Help", EmergencyLocationSnapshot(lat, lng, acc, 1L), null)
            assertEquals(case, "Help\n$expected", text)
        }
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

    // ---------------- splitting without Android ----------------

    @Test
    fun splittingMatchesTheLimitsAndJoinsBack() {
        val texts = listOf("", "Please call me", "x".repeat(160), "x".repeat(161), "x".repeat(306), "x".repeat(307),
            "€".repeat(80), "€".repeat(81), "x".repeat(152) + "€" + "y".repeat(20),
            "’" + "x".repeat(69), "’" + "x".repeat(70), "😀".repeat(35), "😀".repeat(36), "x".repeat(66) + "😀".repeat(10))
        for (text in texts) {
            val parts = EmergencySmsLogic.splitText(text)
            assertEquals(text, parts.joinToString(""))
            assertEquals(EmergencySmsLogic.segmentCount(text), parts.size)
            for (part in parts) {
                assertEquals("each part fits in one text", 1, EmergencySmsLogic.segmentCount(part))
                assertFalse(part.isNotEmpty() && part.last().isHighSurrogate())
                assertFalse(part.isNotEmpty() && part.first().isLowSurrogate())
            }
        }
    }

    @Test
    fun partsLeaveRoomForTheJoiningHeader() {
        assertEquals(listOf(153, 8), EmergencySmsLogic.splitText("x".repeat(161)).map { it.length })
        assertEquals(listOf(67, 4), EmergencySmsLogic.splitText("’" + "x".repeat(70)).map { it.length })
        // An extended character needs two places, so it moves to the next part whole.
        assertEquals(listOf(152, 21), EmergencySmsLogic.splitText("x".repeat(152) + "€" + "y".repeat(20)).map { it.length })
        // An emoji on the boundary moves too.
        assertEquals(listOf(66, 12), EmergencySmsLogic.splitText("x".repeat(66) + "😀" + "y".repeat(10)).map { it.length })
    }

    @Test
    fun ourSplitIsOnlyTheFallback() {
        assertEquals(listOf("a", "b"), EmergencySmsLogic.partsOrSplit("ab", { listOf("a", "b") }))
        val errors = mutableListOf<Exception>()
        assertEquals(listOf("ab"), EmergencySmsLogic.partsOrSplit("ab",
            { throw SecurityException("getGroupIdLevel1: needs READ_PHONE_STATE") }, { errors += it }))
        assertEquals(1, errors.size)
        assertEquals(listOf("ab"), EmergencySmsLogic.partsOrSplit("ab", { null }))
        assertEquals(listOf("ab"), EmergencySmsLogic.partsOrSplit("ab", { emptyList() }))
    }

    @Test
    fun theTimeKeepsTheTextPlain() {
        val location = EmergencyLocationSnapshot(53.5461, -113.4938, 25.0, 1L)
        val text = EmergencySmsLogic.buildSmsText("Please call me", location, "3:27\u202Fp.m.")
        assertTrue(text, text.endsWith("at 3:27 p.m.)"))
        assertEquals(EmergencySmsLogic.buildSmsText("Please call me", location, "3:27 p.m."), text)
        assertEquals(1, EmergencySmsLogic.segmentCount(text))
    }

    // ---------------- handing over to Android ----------------

    @Test
    fun unreadableSimInfoFallsBackToTheDefault() {
        assertEquals("default", EmergencySmsLogic.firstAvailable({ throw SecurityException() }, { "default" }))
        assertEquals("default", EmergencySmsLogic.firstAvailable({ null }, { throw UnsupportedOperationException() }, { "default" }))
        assertEquals("first", EmergencySmsLogic.firstAvailable({ "first" }, { "default" }))
        assertNull(EmergencySmsLogic.firstAvailable<String>({ throw IllegalStateException() }, { null }))
    }

    @Test
    fun onlyARefusedCallIsMadeAgainAndOnlyOnce() {
        fun calls(default: String?, send: (String) -> Unit): Pair<List<String>, Throwable?> {
            val made = mutableListOf<String>()
            val error = runCatching { EmergencySmsLogic.sendOrDefault("sim", default) { made += it; send(it) } }.exceptionOrNull()
            return made to error
        }
        assertEquals(listOf("sim") to null, calls("default") {})
        assertEquals(listOf("sim", "default") to null, calls("default") { if (it == "sim") throw SecurityException() })
        // Refused twice: no third call.
        calls("default") { throw SecurityException() }.let { (made, error) ->
            assertEquals(listOf("sim", "default"), made)
            assertTrue(error is SecurityException)
        }
        // No other manager to try.
        assertEquals(listOf("sim"), calls(null) { throw SecurityException() }.first)
        // Anything else may come after a part was accepted, so it's never sent again.
        for (error in listOf(IllegalStateException(), RuntimeException(), UnsupportedOperationException(), IllegalArgumentException())) {
            assertEquals(listOf("sim") to error, calls("default") { throw error })
        }
    }

    @Test
    fun permissionIsBlamedOnlyWhenItIsMissing() {
        assertEquals(EmergencySmsLogic.REASON_PERMISSION, EmergencySmsLogic.handOverFailure(false, SecurityException()))
        assertEquals(EmergencySmsLogic.REASON_BLOCKED, EmergencySmsLogic.handOverFailure(true, SecurityException("READ_PHONE_STATE")))
        assertEquals(EmergencySmsLogic.REASON_NO_SMS, EmergencySmsLogic.handOverFailure(true, UnsupportedOperationException()))
        assertEquals(EmergencySmsLogic.REASON_GENERIC, EmergencySmsLogic.handOverFailure(true, IllegalStateException()))
        // It isn't known what a blocked call did, so the Messages fallback warns.
        assertTrue(EmergencySmsLogic.mayHaveText(EmergencySmsLogic.failed(status(), EmergencySmsLogic.REASON_BLOCKED, 1)))
    }

    @Test
    fun logsCarryNoNumbersOrText() {
        assertEquals("SecurityException: uid 10467 to #", EmergencySmsLogic.loggable(SecurityException("uid 10467 to +15555215556")))
        assertEquals("IllegalArgumentException", EmergencySmsLogic.loggable(IllegalArgumentException("Please call me")))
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

    // ---------------- permission ----------------

    @Test
    fun permissionIsAskedOnlyWhenTextsNeedIt() {
        assertTrue(EmergencySmsLogic.needsPermission(listOf("mum"), hasPermission = false))
        assertFalse(EmergencySmsLogic.needsPermission(listOf("mum"), hasPermission = true))
        assertFalse("in-app only", EmergencySmsLogic.needsPermission(emptyList(), hasPermission = false))
    }

    // ---------------- the heading ----------------

    @Test
    fun theHeadingSaysWhatReallyHappened() {
        val sending = status()
        val sent = EmergencySmsLogic.applySent(status(), RESULT_OK, 1)
        val delivered = EmergencySmsLogic.applyDelivered(sent, RESULT_OK, 2)
        val off = EmergencySmsLogic.failed(status(), EmergencySmsLogic.REASON_PERMISSION, 1)
        val unsure = EmergencySmsLogic.failed(status(), EmergencySmsLogic.REASON_BLOCKED, 1)
        fun heading(vararg statuses: SmsContactStatus) = EmergencySmsLogic.resultHeading(statuses.toList())

        assertEquals("No texts were sent.", heading(off))
        assertEquals("No texts were sent.", heading(off, off))
        assertEquals("The texts failed. Part of them may have been sent.", heading(off, unsure))
        assertEquals("Sending texts to 1 number…", heading(sending))
        assertEquals("Sending texts to 2 numbers…", heading(sending, sent))
        assertEquals("Sending texts to 3 numbers. 1 failed so far.", heading(sending, off, sent))
        assertEquals("Texts sent to 1 of 2 numbers. 1 failed.", heading(sent, off))
        assertEquals("Texts sent to 2 numbers.", heading(sent, delivered))
        assertEquals("Texts sent to 1 number.", heading(delivered))

        assertTrue(EmergencySmsLogic.allFailed(listOf(off, unsure)))
        assertFalse(EmergencySmsLogic.allFailed(listOf(off, sending)))
        assertFalse(EmergencySmsLogic.allFailed(emptyList()))
    }

    @Test
    fun smsToUriJoinsDistinctNumbers() {
        assertEquals("smsto:+15555215554;+15555215556",
            EmergencySmsLogic.smsToUri(listOf("+15555215554", "+15555215556", "+15555215554")))
    }
}
