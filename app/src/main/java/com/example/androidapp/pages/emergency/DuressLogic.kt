package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyPendingRequest
import com.example.androidapp.repository.PasswordRepository

/** What a code typed at the passcode screen is. */
enum class UnlockResult { REAL, DURESS, WRONG }

/** What a button on the check-in timer screen asks the server to do. */
enum class TimerCall { CHECK_IN, EXTEND, DURESS_CHECK_IN }

object DuressLogic {
    /** The server adds the same lead (functions/emergencyEvents.js DURESS_LEAD); keep the two the same. */
    const val LEAD = "Sent with a duress code. They may be with someone. Don't reply or call in a way " +
            "that could reveal this alert. Consider calling for help instead of calling them."

    /** A duress unlock this soon after the last duress alert, while that alert is still on, sends nothing new. */
    const val RESEND_AFTER_MILLIS = 30 * 60_000L

    private const val MIN_DIFFERENT_DIGITS = 2

    /**
     * Hashes [entry] against both codes, every time and in the same order, so
     * the two take the same time. A missing duress code is hashed against too
     * (LocalPasswordRepository uses a dummy salt).
     */
    suspend fun check(entry: String, real: PasswordRepository, duress: PasswordRepository): UnlockResult {
        val realMatch = real.verifyPassword(entry)
        val duressMatch = duress.verifyPassword(entry)
        return when {
            realMatch -> UnlockResult.REAL
            duressMatch -> UnlockResult.DURESS
            else -> UnlockResult.WRONG
        }
    }

    /** One wrong digit in the real code must never send an alert. */
    fun differsEnough(a: String, b: String): Boolean =
        a.length != b.length || a.indices.count { a[it] != b[it] } >= MIN_DIFFERENT_DIGITS

    /** The texted message; the in-app one gets the same lead from the server. */
    fun smsMessage(preset: String): String = "$LEAD\n$preset"

    /**
     * True when the last duress alert ([lastRequestId], sent at [lastSentElapsedMillis])
     * is still the current one, isn't cancelled, and is less than 30 minutes old.
     */
    fun skipResend(lastSentElapsedMillis: Long?, nowElapsedMillis: Long, lastRequestId: String?, current: EmergencyPendingRequest?): Boolean =
        lastSentElapsedMillis != null && lastRequestId != null &&
                nowElapsedMillis - lastSentElapsedMillis in 0 until RESEND_AFTER_MILLIS &&
                current != null && current.requestId == lastRequestId &&
                current.trigger == AlertTrigger.DURESS_PASSCODE && current.state != "cancelled"

    /** During a duress session, Extend looks like an extension but checks in like "I'm safe" does. */
    fun timerCall(sessionActive: Boolean, pressed: TimerCall): TimerCall =
        if (sessionActive) TimerCall.DURESS_CHECK_IN else pressed

    /** The end time an extension shows; the same rule as extendCheckInTimer. */
    fun extendedEnd(endsAtMillis: Long, nowMillis: Long, addMinutes: Int): Long =
        maxOf(endsAtMillis, nowMillis) + addMinutes * 60_000L
}
