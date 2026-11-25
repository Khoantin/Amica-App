package com.example.androidapp.data

import com.example.androidapp.data.EmailVerificationLogic.Failure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailVerificationLogicTest {

    private val sentAt = 1_000_000L

    @Test
    fun noPreviousSendMeansNoCooldown() {
        assertEquals(0, EmailVerificationLogic.cooldownSecondsLeft(null, sentAt))
    }

    @Test
    fun cooldownCountsDownInWholeSecondsRoundedUp() {
        assertEquals(60, EmailVerificationLogic.cooldownSecondsLeft(sentAt, sentAt))
        assertEquals(60, EmailVerificationLogic.cooldownSecondsLeft(sentAt, sentAt + 1))
        assertEquals(59, EmailVerificationLogic.cooldownSecondsLeft(sentAt, sentAt + 1_000))
        assertEquals(1, EmailVerificationLogic.cooldownSecondsLeft(sentAt, sentAt + 59_999))
    }

    @Test
    fun cooldownEndsAfterSixtySeconds() {
        assertEquals(0, EmailVerificationLogic.cooldownSecondsLeft(sentAt, sentAt + 60_000))
        assertEquals(0, EmailVerificationLogic.cooldownSecondsLeft(sentAt, sentAt + 3_600_000))
    }

    @Test
    fun clockMovedBackwardsDoesNotLockTheButton() {
        assertEquals(0, EmailVerificationLogic.cooldownSecondsLeft(sentAt, sentAt - 10_000))
    }

    @Test
    fun sendErrorsGetClearMessages() {
        assertTrue(EmailVerificationLogic.sendErrorMessage(Failure.TOO_MANY_REQUESTS)
            .startsWith("Too many requests"))
        assertTrue(EmailVerificationLogic.sendErrorMessage(Failure.NETWORK)
            .startsWith("No internet"))
        assertTrue(EmailVerificationLogic.sendErrorMessage(Failure.OTHER)
            .startsWith("Couldn't send"))
    }

    @Test
    fun nonFirebaseErrorsAreOther() {
        assertEquals(Failure.OTHER, EmailVerificationLogic.kindOf(IllegalStateException("x")))
    }

    @Test
    fun sentMessageNamesTheAddressWhenKnown() {
        assertTrue(EmailVerificationLogic.sentMessage("sam@example.com").contains("sam@example.com"))
        assertFalse(EmailVerificationLogic.sentMessage(null).contains(" to "))
    }

    @Test
    fun checkMessagesReflectTheResult() {
        assertTrue(EmailVerificationLogic.checkResultMessage(true).startsWith("Email verified"))
        assertTrue(EmailVerificationLogic.checkResultMessage(false).startsWith("Not verified yet"))
        assertTrue(EmailVerificationLogic.checkErrorMessage(Failure.NETWORK).startsWith("No internet"))
        assertTrue(EmailVerificationLogic.checkErrorMessage(Failure.TOO_MANY_REQUESTS).startsWith("Too many requests"))
    }

    @Test
    fun onlyTheOwnEmailPreconditionCountsAsNeedsVerification() {
        val serverText = "Verify your own email address before linking contacts."
        assertTrue(EmailVerificationLogic.isLinkNeedsVerification("FAILED_PRECONDITION", serverText))
        assertFalse(EmailVerificationLogic.isLinkNeedsVerification("FAILED_PRECONDITION", "This is your own email address."))
        assertFalse(EmailVerificationLogic.isLinkNeedsVerification("RESOURCE_EXHAUSTED", serverText))
        assertFalse(EmailVerificationLogic.isLinkNeedsVerification("FAILED_PRECONDITION", null))
    }
}
