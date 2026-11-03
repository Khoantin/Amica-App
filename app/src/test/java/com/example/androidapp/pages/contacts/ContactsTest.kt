package com.example.androidapp.pages.contacts

import com.example.androidapp.data.TrustedContact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactsTest {

    @Test
    fun testTrustedContactDefaultValues() {
        val contact = TrustedContact()
        assertEquals("", contact.id)
        assertEquals("", contact.name)
        assertEquals("", contact.phoneNumber)
        assertEquals("", contact.relationship)
        assertFalse(contact.accessGiven)
        assertEquals(null, contact.linkedUserId)
        assertEquals("", contact.privateNotes)
        assertFalse(contact.safeToStay)
    }

    @Test
    fun testTrustedContactCustomValues() {
        val contact = TrustedContact(
            id = "123",
            name = "Jane Doe",
            phoneNumber = "555-0199",
            relationship = "Friend",
            accessGiven = true,
            linkedUserId = "user_abc",
            privateNotes = "Keep safe note",
            safeToStay = true
        )
        assertEquals("123", contact.id)
        assertEquals("Jane Doe", contact.name)
        assertEquals("555-0199", contact.phoneNumber)
        assertEquals("Friend", contact.relationship)
        assertTrue(contact.accessGiven)
        assertEquals("user_abc", contact.linkedUserId)
        assertEquals("Keep safe note", contact.privateNotes)
        assertTrue(contact.safeToStay)
    }

    @Test
    fun testContactsUiStateInitialAndCopy() {
        val initialState = ContactsUiState()
        assertTrue(initialState.contacts.isEmpty())
        assertFalse(initialState.isLoading)
        assertEquals(null, initialState.errorMessage)

        val contact = TrustedContact(id = "1", name = "John")
        val updatedState = initialState.copy(
            contacts = listOf(contact),
            isLoading = false,
            errorMessage = "Error occurred"
        )

        assertEquals(1, updatedState.contacts.size)
        assertEquals("John", updatedState.contacts[0].name)
        assertFalse(updatedState.isLoading)
        assertEquals("Error occurred", updatedState.errorMessage)
    }
}
