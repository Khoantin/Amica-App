package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyPendingRequest
import com.example.androidapp.data.RecipientTimeline
import com.example.androidapp.data.SentAlertSummary
import com.example.androidapp.data.SmsAlertRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EscalationLogicTest {
    private val minute = 60_000L
    private val start = 1_000_000_000L
    private val hour = 60 * minute

    // ---------------- alerts the server has ----------------

    private val alert = SentAlertSummary("e1", "active", "emergency_button", start, 2, "Help")
    private fun card(vararg responses: String?, alert: SentAlertSummary? = this.alert, after: Long = minute) =
        EscalationLogic.inAppCard(alert, responses.mapIndexed { i, r -> RecipientTimeline("r$i", response = r) }, start + after)

    @Test
    fun nobodyHasResponded() {
        val card = card(null, null)!!
        assertEquals("No one has responded yet.", card.headline)
        assertTrue(card.remindersSentAt.isEmpty())
        assertFalse(card.suggest911)
    }

    @Test
    fun theReminderTimesAreTheServers() {
        val reminded = alert.copy(remindersSentAtMillis = listOf(start + 5 * minute))
        assertEquals(listOf(start + 5 * minute), card(null, alert = reminded, after = 6 * minute)!!.remindersSentAt)
    }

    @Test
    fun nothingWhileSomeoneIsHelping() {
        listOf("calling", "on_my_way").forEach {
            assertNull(it, card(it, null))
            assertNull("$it, long after", card("cant_help", it, after = hour))
        }
    }

    @Test
    fun calling911IsSuggestedAfterTenMinutes() {
        assertFalse(card(null, after = 10 * minute - 1)!!.suggest911)
        assertTrue("by this phone's clock, if it's offline", card(null, after = 10 * minute)!!.suggest911)
        assertTrue("or as soon as the server says so",
            card(null, alert = alert.copy(unansweredAtMillis = start + 2 * minute), after = 2 * minute)!!.suggest911)
    }

    @Test
    fun calling911IsSuggestedAtOnceIfEveryoneCantHelp() {
        val card = card("cant_help", "cant_help")!!
        assertTrue(card.suggest911)
        assertEquals("Your contacts said they can't help right now.", card.headline)
    }

    @Test
    fun someCantHelpAndTheOthersHaventAnswered() {
        val card = card("cant_help", null)!!
        assertEquals("No one has said they're coming yet.", card.headline)
        assertFalse(card.suggest911)
    }

    @Test
    fun aHelperWhoBacksOutBringsTheCardBack() {
        assertNull(card("on_my_way", after = 12 * minute))
        assertTrue(card("cant_help", after = 12 * minute)!!.suggest911)
    }

    @Test
    fun seenIsntAResponse() {
        val seen = listOf(RecipientTimeline("r0", seenAtMillis = start))
        assertEquals(EscalationLogic.NO_RESPONSE, EscalationLogic.inAppCard(alert, seen, start + minute)!!.headline)
    }

    @Test
    fun hiddenWhenCancelledUnknownOrADayOld() {
        assertNull(card(null, alert = alert.copy(status = "cancelled"), after = hour))
        assertNull(card(null, alert = alert.copy(status = null)))
        assertNull("not loaded", card(null, alert = null))
        assertNull("responses not loaded, or an older voice session", card())
        assertNull(card(null, alert = alert.copy(startedAtMillis = null)))
        assertNotNull(card(null, after = 24 * hour))
        assertNull(card(null, after = 24 * hour + 1))
    }

    @Test
    fun aPhoneClockThatsBehindDoesntHideIt() {
        val card = card(null, after = -5 * minute)!!
        assertFalse(card.suggest911)
    }

    // ---------------- texts only ----------------

    private val request = EmergencyPendingRequest("u1", "r1", emptyList(), listOf("a"), textsStarted = true).asSmsOnly()
    private val sms = SmsContactStatus("a", "a", "Mum", "+15555550100", state = SmsState.SENT)
    private val record = SmsAlertRecord("u1", "r1", "Help", listOf(sms), startedAtMillis = start)
    private fun textCard(
        request: EmergencyPendingRequest? = this.request, record: SmsAlertRecord? = this.record,
        after: Long = 10 * minute, limit: Long = 10 * minute
    ) = EscalationLogic.textOnlyCard(request, record, start + after, limit)

    @Test
    fun textOnlyAlertsSuggest911AfterTenMinutes() {
        assertNull(textCard(after = 10 * minute - 1))
        val card = textCard()!!
        assertEquals("Texts can't show replies. If nobody has contacted you, consider calling 911.", card.headline)
        assertTrue(card.suggest911)
        assertTrue(card.remindersSentAt.isEmpty())
    }

    @Test
    fun textOnlyCardLastsADay() {
        assertNotNull(textCard(after = 24 * hour))
        assertNull(textCard(after = 24 * hour + 1))
        assertNull("the clock went back", textCard(after = -minute))
    }

    @Test
    fun textOnlyCardGoesOnceTheyreTold() {
        val told = record.copy(statuses = record.statuses + sms.copy(key = "okay:a", state = SmsState.SENDING))
        assertNull(textCard(record = told))
    }

    @Test
    fun textOnlyCardShowsEvenIfTheTextsFailed() =
        assertNotNull(textCard(record = record.copy(statuses = listOf(sms.copy(state = SmsState.FAILED)))))

    @Test
    fun textOnlyCardIsOnlyForTheOpenTextOnlyAlert() {
        assertNull("no alert open", textCard(request = null))
        assertNull("no record of the texts", textCard(record = null))
        assertNull("another alert's texts", textCard(record = record.copy(alertKey = "r2")))
        assertNull("another account", textCard(record = record.copy(uid = "u2")))
        assertNull("texts from an earlier version", textCard(record = record.copy(startedAtMillis = 0)))
        val inApp = EmergencyPendingRequest("u1", "r1", listOf("a"), listOf("a"), textsStarted = true)
        assertNull("not confirmed yet", textCard(request = inApp))
        assertNull("the server has it", textCard(request = inApp.confirmed("active", 1)))
        assertNull("cancelled", textCard(request = inApp.confirmed("cancelled", 1)))
    }

    // ---------------- test builds ----------------

    @Test
    fun shortTimesExistOnlyInDebugBuilds() {
        val file = "java/com/example/androidapp/pages/emergency/EscalationTestTimes.kt"
        val release = File("src/release/$file").readText()
        assertTrue(release.contains("const val REQUEST_TEST_REMINDERS = false"))
        assertTrue(release.contains("const val TEXT_ONLY_CARD_MILLIS = EscalationLogic.UNANSWERED_MILLIS"))
        assertTrue(File("src/debug/$file").readText().contains("const val REQUEST_TEST_REMINDERS = true"))
        assertFalse(File("src/main/$file").exists())
        assertEquals(10 * minute, EscalationLogic.UNANSWERED_MILLIS)
    }
}
