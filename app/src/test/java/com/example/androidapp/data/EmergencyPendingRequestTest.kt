package com.example.androidapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencyPendingRequestTest {
    private val location = EmergencyLocationSnapshot(53.5, -113.5, 20.0, 1L)
    private val mixed = EmergencyPendingRequest("uid", "REQ", listOf("a"), listOf("a", "b"),
        hadLocation = true, location = location, message = "Please call me")

    @Test
    fun eventIdMatchesTheServer() = assertEquals("uid_req", mixed.eventId)

    @Test
    fun refusedRetryAfterTextsStaysReadable() {
        // The lockout: this used to be saved with no contacts at all.
        val afterRefusal = mixed.copy(textsStarted = true).asSmsOnly()
        assertEquals(listOf("a", "b"), afterRefusal.smsContactIds)
        assertTrue(afterRefusal.isConsistent())
        assertFalse(mixed.copy(contactIds = emptyList(), smsContactIds = emptyList()).isConsistent())
    }

    @Test
    fun locationAndMessageAreKeptUntilTheTextsStart() {
        val confirmed = mixed.confirmed("active", 1)
        assertTrue(confirmed.keepsContent)
        assertEquals(location, confirmed.location)
        assertFalse(confirmed.copy(textsStarted = true).keepsContent)
        assertTrue(mixed.asSmsOnly().keepsContent)
        assertTrue(mixed.copy(textsStarted = true).keepsContent) // a retry still needs them
        assertFalse(mixed.copy(smsContactIds = emptyList()).confirmed("active", 1).keepsContent)
    }

    @Test
    fun savedRequestsAreChecked() {
        assertTrue(mixed.isConsistent())
        assertTrue(mixed.confirmed("active", 1).isConsistent())
        assertTrue(mixed.confirmed("cancelled", 1).isConsistent())
        assertFalse(mixed.confirmed("active", 2).isConsistent())
        assertFalse(mixed.confirmed("active", 0).isConsistent())
        assertFalse(mixed.confirmed("resolved", 1).isConsistent())
        assertFalse(mixed.copy(contactIds = listOf("a/b")).isConsistent())
        assertFalse(mixed.copy(contactIds = List(11) { "c$it" }).isConsistent())
        assertFalse(mixed.copy(cancellationPending = true).isConsistent())
        assertTrue(mixed.confirmed("active", 1).copy(cancellationPending = true).isConsistent())
        assertFalse(mixed.asSmsOnly().copy(cancellationPending = true).isConsistent())
    }

    @Test
    fun emailOnlyRequestsGoToTheServerWithNoInAppRecords() {
        val emailOnly = EmergencyPendingRequest("uid", "REQ", emptyList(), emptyList(), emailContactIds = listOf("kim"))
        assertTrue(emailOnly.callsServer)
        assertTrue(emailOnly.isConsistent())
        assertTrue(emailOnly.confirmed("active", 0).isConsistent())
        assertFalse(emailOnly.confirmed("active", 1).isConsistent())
        // Texts only never call the server, and a refused retry drops the email part too.
        val smsOnly = mixed.copy(contactIds = emptyList())
        assertFalse(smsOnly.callsServer)
        val fallback = mixed.copy(emailContactIds = listOf("kim")).asSmsOnly()
        assertFalse(fallback.callsServer)
        assertTrue(fallback.isConsistent())
        assertFalse(fallback.copy(emailContactIds = listOf("kim")).isConsistent())
    }

    // ---------------- reading saved requests (the clear fields every writer saves) ----------------

    private val timerId = "36fe05e9-2bf1-4ec5-910a-41edde96ddd2"
    private fun read(json: String) = EmergencyPendingStore.parseFields("u", org.json.JSONObject(json))
    private fun timer() = com.example.androidapp.pages.emergency.LocalTimer(uid = "u", timerId = timerId,
        clock = com.example.androidapp.pages.emergency.ServerClock(0L, 0L, 0L, 0), textsStarted = true)

    /** What CheckInTimers saves, written by save()'s own format and read back. */
    private fun roundTrip(request: EmergencyPendingRequest) = read(org.json.JSONObject().apply {
        put("requestId", request.requestId)
        put("contactIds", org.json.JSONArray(request.contactIds))
        put("smsContactIds", org.json.JSONArray(request.smsContactIds))
        put("emailContactIds", org.json.JSONArray(request.emailContactIds))
        put("trigger", request.trigger); put("completed", request.completed); put("count", request.count)
        put("state", request.state); put("hadLocation", request.hadLocation)
        put("cancellationPending", request.cancellationPending); put("textsStarted", request.textsStarted)
        put("waitingForSignal", request.waitingForSignal); put("pressedAtMillis", request.pressedAtMillis)
        request.confirmedAtMillis?.let { put("confirmedAtMillis", it) }
    }.toString())

    @Test
    fun aTimerWrittenRequestWithEmailsReadsBack() {
        val texts = com.example.androidapp.pages.emergency.CheckInTimerLogic
        // Texts went first, then the server's event (Kim by email, nobody in the app) was adopted.
        val adopted = texts.sentRequest(timer(), listOf("mum", "rahil"), emptyList(), "active", listOf("kim"))!!
        assertTrue(adopted.callsServer)
        assertEquals(listOf("kim"), adopted.emailContactIds)
        assertEquals(adopted.copy(confirmedAtMillis = adopted.confirmedAtMillis), roundTrip(adopted))
        // Cancelled later: still readable.
        assertTrue(roundTrip(adopted.confirmed("cancelled", 0))!!.isConsistent())
        // Before the event is known it's texts only, and that reads back too.
        assertEquals(EmergencyPendingRequest.STATE_SMS_ONLY,
            roundTrip(texts.sentRequest(timer(), listOf("mum"), null, null)!!)!!.state)
    }

    @Test
    fun anOldFormatRequestStillLoads() {
        // As saved before textsStarted, smsContactIds and emailContactIds existed.
        val old = read("""{"requestId":"12269181-2ca6-46b7-9aca-d04eb002c507","contactIds":["c1"],"completed":true,""" +
                """"count":1,"state":"cancelled","hadLocation":false,"cancellationPending":false}""")!!
        assertEquals(listOf("c1"), old.contactIds)
        assertTrue(old.smsContactIds.isEmpty() && old.emailContactIds.isEmpty())
        assertTrue(old.textsStarted)
        // A check-in alert saved just before the email change (no emailContactIds key).
        val timerOld = read("""{"requestId":"640d0f94-bebc-4330-93d6-49054f872efc","contactIds":["c1"],"smsContactIds":["s1","c1"],""" +
                """"trigger":"check_in_timer","completed":true,"count":1,"state":"active","hadLocation":true,""" +
                """"cancellationPending":false,"textsStarted":true,"waitingForSignal":false,"pressedAtMillis":0,""" +
                """"confirmedAtMillis":1796622078744,"hadMessage":false}""")!!
        assertEquals("check_in_timer", timerOld.trigger)
        assertTrue(timerOld.emailContactIds.isEmpty())
    }

    @Test
    fun anEmailOnlyRequestReadsBack() {
        val unconfirmed = EmergencyPendingRequest("u", timerId, emptyList(), emptyList(), emailContactIds = listOf("kim"))
        assertEquals(unconfirmed, roundTrip(unconfirmed))
        val sent = unconfirmed.confirmed("active", 0, atMillis = 5L)
        assertEquals(sent, roundTrip(sent))
    }

    @Test
    fun theBrokenShapeIsRefusedAndNoLongerWritten() {
        // What the emulator held: a server state with no server contacts. load() throws; the screen sets it aside.
        val broken = """{"requestId":"$timerId","contactIds":[],"smsContactIds":["s1","s2"],"emailContactIds":[],""" +
                """"trigger":"check_in_timer","completed":true,"count":1,"state":"cancelled"}"""
        assertTrue(runCatching { read(broken) }.isFailure)
        // The path that wrote it: a confirm on a texts-only request, which isn't consistent, so save() refuses it.
        assertFalse(mixed.copy(contactIds = emptyList()).asSmsOnly().confirmed("cancelled", 1).isConsistent())
    }
}
