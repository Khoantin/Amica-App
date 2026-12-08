package com.example.androidapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencySetupRulesTest {

    @Test
    fun writesQueueOnlyWhenKnownToBeOffline() {
        assertTrue(EmergencySetupRules.queuesOffline(false))
        // Unknown or online: the transaction, as before.
        assertFalse(EmergencySetupRules.queuesOffline(null))
        assertFalse(EmergencySetupRules.queuesOffline(true))
    }

    @Test
    fun theScreenSaysWhenItShowsThePhonesCopyOrQueuedASave() {
        assertEquals("Showing saved settings", EmergencySetupRules.loadedNote(fromCache = true))
        assertNull(EmergencySetupRules.loadedNote(fromCache = false))
        assertEquals("Saved on this phone, will sync when online", EmergencySetupRules.savedNotice("Saved.", internet = false))
        assertEquals("Saved.", EmergencySetupRules.savedNotice("Saved.", internet = true))
        assertEquals("Saved.", EmergencySetupRules.savedNotice("Saved.", internet = null))
    }

    @Test
    fun emailNeedsAnEmergencyContactWithAValidAddress() {
        assertNull(EmergencySetupRules.emailProblem(true, true, "kim@example.com", enabled = true))
        assertEquals("Save this contact as an emergency contact first.",
            EmergencySetupRules.emailProblem(true, false, "kim@example.com", enabled = true))
        assertEquals("Add a valid email address for this contact in Contacts first.",
            EmergencySetupRules.emailProblem(true, true, "kim", enabled = true))
        assertEquals("This contact no longer exists. Reload your contacts.",
            EmergencySetupRules.emailProblem(false, true, "kim@example.com", enabled = true))
        // Turning it off always works for an existing contact.
        assertNull(EmergencySetupRules.emailProblem(true, false, null, enabled = false))
    }

    @Test
    fun inAppNeedsAnEmergencyContactLinkedToSomeoneElse() {
        assertNull(EmergencySetupRules.inAppProblem(true, true, "them", "me", enabled = true))
        assertEquals("Save this contact as an emergency contact first.",
            EmergencySetupRules.inAppProblem(true, false, "them", "me", enabled = true))
        listOf(null, "", "me", "a/b").forEach {
            assertEquals("This contact needs a linked account belonging to another person.",
                EmergencySetupRules.inAppProblem(true, true, it, "me", enabled = true))
        }
        // Turning it off is always allowed, but not on a contact that's gone.
        assertNull(EmergencySetupRules.inAppProblem(true, false, null, "me", enabled = false))
        assertEquals("This contact no longer exists. Reload your contacts.",
            EmergencySetupRules.inAppProblem(false, true, "them", "me", enabled = false))
    }

    @Test
    fun textsNeedAnEmergencyContactWithAnE164Number() {
        assertNull(EmergencySetupRules.smsProblem(true, true, "+17805550123", enabled = true))
        listOf(null, "", "7805550123", "+0123456789", "+1 780 555 0123").forEach {
            assertEquals(it.toString(), "Add a phone number with country code (e.g. +1…) first.",
                EmergencySetupRules.smsProblem(true, true, it, enabled = true))
        }
        assertEquals("Save this contact as an emergency contact first.",
            EmergencySetupRules.smsProblem(true, null, "+17805550123", enabled = true))
        assertNull(EmergencySetupRules.smsProblem(true, false, null, enabled = false))
    }

    @Test
    fun theSetupSavesOnlyContactsThisPhoneHas() {
        assertNull(EmergencySetupRules.setupProblem(setOf("a", "b"), setOf("a")))
        assertEquals("Your contacts changed. Reload the screen and try again.",
            EmergencySetupRules.setupProblem(setOf("a"), setOf("a", "gone")))
        assertEquals("This setup currently supports up to 100 saved contacts.",
            EmergencySetupRules.setupProblem((1..101).map { "c$it" }.toSet(), emptySet()))
    }

    @Test
    fun unselectingAContactTurnsItsChannelsOff() {
        assertEquals(mapOf("emergencyContact" to true), EmergencySetupRules.contactUpdates(selected = true))
        assertEquals(mapOf("emergencyContact" to false, "emergencyEmailOptIn" to false,
            "emergencyInAppOptIn" to false, "emergencySmsRecipient" to false), EmergencySetupRules.contactUpdates(selected = false))
    }

    @Test
    fun theCacheIsWarmedForASignedInAccountUnlessOffline() {
        assertTrue(EmergencyCacheWarmer.shouldWarm("u", true))
        assertTrue(EmergencyCacheWarmer.shouldWarm("u", null))
        assertFalse(EmergencyCacheWarmer.shouldWarm("u", false))
        assertFalse(EmergencyCacheWarmer.shouldWarm(null, true))
        assertFalse(EmergencyCacheWarmer.shouldWarm("", true))
    }
}
