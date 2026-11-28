package com.example.androidapp.pages.locationsharing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SenderShareLogicTest {

    @Test
    fun permissionIsExplainedFirstThenDeniedThenBlocked() {
        assertEquals(PermissionStep.READY, SenderShareLogic.permissionStep(granted = true, refused = true, showRationale = false))
        assertEquals("not asked yet", PermissionStep.EXPLAIN,
            SenderShareLogic.permissionStep(granted = false, refused = false, showRationale = false))
        assertEquals("refused once", PermissionStep.DENIED,
            SenderShareLogic.permissionStep(granted = false, refused = true, showRationale = true))
        assertEquals("don't ask again", PermissionStep.BLOCKED,
            SenderShareLogic.permissionStep(granted = false, refused = true, showRationale = false))
    }

    @Test
    fun theBatteryWarningIsForSamsungWhileOptimised() {
        assertTrue(SenderShareLogic.showBatteryWarning("samsung", ignoringOptimizations = false))
        assertTrue(SenderShareLogic.showBatteryWarning(" Samsung ", ignoringOptimizations = false))
        assertFalse("already unrestricted", SenderShareLogic.showBatteryWarning("samsung", ignoringOptimizations = true))
        assertFalse(SenderShareLogic.showBatteryWarning("Google", ignoringOptimizations = false))
    }

    @Test
    fun whoItsSharedWith() {
        assertEquals("Sharing your live location", SenderShareLogic.sharingWithText(emptyList()))
        assertEquals("Sharing with Ana", SenderShareLogic.sharingWithText(listOf("Ana", " ")))
        assertEquals("Sharing with Ana and Ben", SenderShareLogic.sharingWithText(listOf("Ana", "Ben")))
        assertEquals("Sharing with Ana, Ben and Cy", SenderShareLogic.sharingWithText(listOf("Ana", "Ben", "Cy")))
    }

    @Test
    fun elapsedTime() {
        assertEquals("Started just now", SenderShareLogic.elapsedText(59_000L))
        assertEquals("a clock a little behind", "Started just now", SenderShareLogic.elapsedText(-4_000L))
        assertEquals("Sharing for 12 min", SenderShareLogic.elapsedText(12 * 60_000L + 30_000L))
        assertEquals("Sharing for 1 h 05 min", SenderShareLogic.elapsedText(65 * 60_000L))
        assertEquals("Sharing for 4 h 00 min", SenderShareLogic.elapsedText(240 * 60_000L))
    }

    @Test
    fun accuracy() {
        assertEquals("Accurate to 12 m", SenderShareLogic.accuracyText(12.4f))
        assertNull(SenderShareLogic.accuracyText(0f))
        assertNull(SenderShareLogic.accuracyText(null))
    }
}
