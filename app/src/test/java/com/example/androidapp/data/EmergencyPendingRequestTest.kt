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
}
