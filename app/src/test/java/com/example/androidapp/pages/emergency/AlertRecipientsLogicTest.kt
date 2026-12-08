package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyPendingRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertRecipientsLogicTest {
    private val names = mapOf("mum" to "Mum", "rahil" to "Rahil", "kim" to "Kim", "bob" to "Bob")
    private val off = DuressSessionState()

    private fun request(inApp: List<String> = emptyList(), sms: List<String> = emptyList(), email: List<String> = emptyList(),
                        count: Int = inApp.size): EmergencyPendingRequest {
        val saved = EmergencyPendingRequest("u", "req", inApp, sms, emailContactIds = email)
        return if (inApp.isEmpty() && email.isEmpty()) saved.asSmsOnly() else saved.confirmed("active", count, atMillis = 5_000L)
    }

    private fun sent(vararg ids: String) = ids.map { SmsContactStatus(it, it, names.getValue(it), "+1780555$it", SmsState.SENT) }

    private fun of(r: EmergencyPendingRequest, texts: List<SmsContactStatus>, session: DuressSessionState = off) =
        AlertRecipientsLogic.of(r, texts, { names[it].orEmpty() }, session)

    @Test
    fun smsOnly() {
        val shown = of(request(sms = listOf("mum")), sent("mum"))!!
        assertEquals("Texts sent to 1 number", shown.headline)
        assertTrue(shown.emails.isEmpty())
    }

    @Test
    fun emailOnly() {
        val shown = of(request(email = listOf("kim"), count = 0), emptyList())!!
        assertEquals("Email sent to 1 contact", shown.headline)
        assertEquals(listOf(EmailRecipientRow("kim", "Kim", 5_000L)), shown.emails)
    }

    @Test
    fun smsAndEmail() {
        val shown = of(request(sms = listOf("mum", "rahil"), email = listOf("kim"), count = 0), sent("mum"))!!
        assertEquals("Texts sent to 1 number · Email sent to 1 contact", shown.headline)
        assertEquals(listOf("Kim"), shown.emails.map { it.name })
    }

    @Test
    fun inAppAndEmail() {
        val shown = of(request(inApp = listOf("bob"), email = listOf("kim", "rahil")), emptyList())!!
        assertEquals("Alert sent to 1 contact in the app · Email sent to 2 contacts", shown.headline)
    }

    @Test
    fun allThree() {
        val shown = of(request(inApp = listOf("bob"), sms = listOf("mum"), email = listOf("kim")), sent("mum"))!!
        assertEquals("Alert sent to 1 contact in the app · Texts sent to 1 number · Email sent to 1 contact", shown.headline)
        assertEquals(1, shown.emails.size)
    }

    @Test
    fun emailsWaitForTheServer() {
        val unconfirmed = EmergencyPendingRequest("u", "req", emptyList(), listOf("mum"), emailContactIds = listOf("kim"))
        val shown = of(unconfirmed, sent("mum"))!!
        assertEquals("Texts sent to 1 number", shown.headline)
        assertTrue(shown.emails.isEmpty())
    }

    @Test
    fun duressHidesAllOfThem() {
        val session = DuressSessionState().apply { start(hideFromMillis = 1L, previousRequestId = "older", previousSnapshot = null) }
        for (r in listOf(request(sms = listOf("mum")), request(email = listOf("kim"), count = 0),
                request(sms = listOf("mum"), email = listOf("kim"), count = 0), request(inApp = listOf("bob"), email = listOf("kim")),
                request(inApp = listOf("bob"), sms = listOf("mum"), email = listOf("kim")))) {
            assertNull(of(r, sent("mum"), session))
        }
        // The alert from before the session is still shown.
        assertEquals("Email sent to 1 contact", of(request(email = listOf("kim"), count = 0).copy(requestId = "older"), emptyList(), session)!!.headline)
    }

    @Test
    fun recentAlertsCountEveryChannel() {
        assertEquals("2 by text · 1 by email", AlertRecipientsLogic.recentLine(0, 2, 1))
        assertEquals("1 by email", AlertRecipientsLogic.recentLine(0, null, 1))
        assertEquals("1 in the app · 1 by email", AlertRecipientsLogic.recentLine(1, null, 1))
        assertEquals("1 in the app · 2 by text · 1 by email", AlertRecipientsLogic.recentLine(1, 2, 1))
        assertEquals("3 recipients", AlertRecipientsLogic.recentLine(3, null, 0))
        assertEquals("1 recipient", AlertRecipientsLogic.recentLine(1, 0, 0))
    }
}
