package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyPendingRequest
import com.example.androidapp.repository.PasswordRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DuressLogicTest {
    /** Records every code it was asked to hash. */
    private class FakeCode(private val code: String?) : PasswordRepository {
        val checked = mutableListOf<String>()
        override suspend fun savePassword(password: String) = Unit
        override suspend fun verifyPassword(password: String): Boolean {
            checked += password
            return code != null && password == code
        }
        override suspend fun hasPassword() = code != null
        override suspend fun clearPassword() = Unit
        override suspend fun logFailedAttempt() = Unit
        override suspend fun getFailedAttempts() = emptyList<String>()
    }

    private fun check(entry: String, real: FakeCode, duress: FakeCode) = runBlocking { DuressLogic.check(entry, real, duress) }

    // ---------------- unlock ----------------

    @Test
    fun bothCodesAreHashedEveryTimeWhateverWasTyped() {
        for ((entry, expected) in listOf("1234" to UnlockResult.REAL, "5678" to UnlockResult.DURESS, "0000" to UnlockResult.WRONG)) {
            val real = FakeCode("1234")
            val duress = FakeCode("5678")
            assertEquals(entry, expected, check(entry, real, duress))
            assertEquals("real code hashed once for $entry", listOf(entry), real.checked)
            assertEquals("duress code hashed once for $entry, even when the real one matched", listOf(entry), duress.checked)
        }
    }

    @Test
    fun withNoDuressCodeTheDuressSideIsStillHashed() {
        val real = FakeCode("1234")
        val duress = FakeCode(null)
        assertEquals(UnlockResult.REAL, check("1234", real, duress))
        assertEquals(listOf("1234"), duress.checked)
        assertEquals(UnlockResult.WRONG, check("5678", real, duress))
        assertEquals(listOf("1234", "5678"), duress.checked)
    }

    @Test
    fun theRealCodeWinsIfBothSomehowMatch() {
        assertEquals(UnlockResult.REAL, check("1234", FakeCode("1234"), FakeCode("1234")))
    }

    @Test
    fun codesMustDifferInAtLeastTwoDigits() {
        assertFalse("same", DuressLogic.differsEnough("1234", "1234"))
        assertFalse("one digit", DuressLogic.differsEnough("1234", "1235"))
        assertFalse("one digit, first", DuressLogic.differsEnough("1234", "9234"))
        assertTrue("two digits", DuressLogic.differsEnough("1234", "1243"))
        assertTrue("all digits", DuressLogic.differsEnough("1234", "5678"))
    }

    @Test
    fun theTextedMessageStartsWithTheSameLeadAsTheServer() {
        assertEquals("${DuressLogic.LEAD}\nPlease call me", DuressLogic.smsMessage("Please call me"))
        assertTrue(DuressLogic.LEAD.startsWith("Sent with a duress code."))
    }

    // ---------------- repeated unlocks ----------------

    private fun duressAlert(id: String = "a", state: String = "active", trigger: String = AlertTrigger.DURESS_PASSCODE) =
        EmergencyPendingRequest(uid = "u", requestId = id, contactIds = listOf("c"), smsContactIds = emptyList(),
            trigger = trigger, completed = state.isNotEmpty(), count = 1, state = state)

    @Test
    fun aRepeatedDuressUnlockDoesNotResendWhileTheLastAlertIsOnAndRecent() {
        val minute = 60_000L
        fun skip(sentAt: Long? = 0L, now: Long = 5 * minute, lastId: String? = "a", current: EmergencyPendingRequest? = duressAlert()) =
            DuressLogic.skipResend(sentAt, now, lastId, current)
        assertTrue(skip())
        assertTrue("still being sent", skip(current = duressAlert(state = "")))
        assertTrue("just under 30 minutes", skip(now = 30 * minute - 1))
        assertFalse("30 minutes on", skip(now = 30 * minute))
        assertFalse("never sent", skip(sentAt = null))
        assertFalse("after a reboot", skip(sentAt = 10 * minute, now = minute))
        assertFalse("cancelled after a normal unlock", skip(current = duressAlert(state = "cancelled")))
        assertFalse("another alert replaced it", skip(current = duressAlert(id = "b")))
        assertFalse("not a duress alert", skip(current = duressAlert(trigger = AlertTrigger.BUTTON)))
        assertFalse("nothing saved", skip(current = null))
    }

    // ---------------- the check-in timer ----------------

    @Test
    fun duringASessionExtendChecksInAsDuress() {
        assertEquals(TimerCall.DURESS_CHECK_IN, DuressLogic.timerCall(sessionActive = true, pressed = TimerCall.EXTEND))
        assertEquals(TimerCall.DURESS_CHECK_IN, DuressLogic.timerCall(sessionActive = true, pressed = TimerCall.CHECK_IN))
        assertEquals(TimerCall.EXTEND, DuressLogic.timerCall(sessionActive = false, pressed = TimerCall.EXTEND))
        assertEquals(TimerCall.CHECK_IN, DuressLogic.timerCall(sessionActive = false, pressed = TimerCall.CHECK_IN))
    }

    @Test
    fun aShownExtensionAddsTimeLikeTheServer() {
        assertEquals("from the end", 1_000L + 15 * 60_000L, DuressLogic.extendedEnd(1_000L, 500L, 15))
        assertEquals("from now once it has ended", 2_000L + 30 * 60_000L, DuressLogic.extendedEnd(1_000L, 2_000L, 30))
    }

    @Test
    fun practiceSaysWhichCodeWasTypedAndThatNothingWasSent() {
        assertTrue(practiceResult(UnlockResult.REAL, 2).startsWith("That's your normal passcode."))
        assertEquals("That's your duress code. The app would open as usual and alert 2 contacts. Practice only: nothing was sent.",
            practiceResult(UnlockResult.DURESS, 2))
        assertTrue(practiceResult(UnlockResult.DURESS, 1).contains("alert 1 contact."))
        assertTrue(practiceResult(UnlockResult.WRONG, 2).startsWith("That's neither code."))
    }

    @Test
    fun theDuressTriggerCantBeStoppedByTheSpokenCancelPhrase() {
        assertFalse(AlertTrigger.isHidden(AlertTrigger.DURESS_PASSCODE))
    }
}
