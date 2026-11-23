package com.example.androidapp.data

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException

/** Pure rules for the "Verify your email" card, kept free of Android so they're unit tested. */
object EmailVerificationLogic {
    const val SEND_COOLDOWN_MILLIS = 60_000L

    /** Prefix of linkTrustedContact's error when the caller's own email isn't verified. */
    const val LINK_NEEDS_VERIFICATION_PREFIX = "Verify your own email address"

    /** Whole seconds left before another email may be sent; 0 when sending is allowed. */
    fun cooldownSecondsLeft(lastSentAtMillis: Long?, nowMillis: Long): Int {
        if (lastSentAtMillis == null) return 0
        val left = lastSentAtMillis + SEND_COOLDOWN_MILLIS - nowMillis
        // A clock moved backwards shouldn't lock the button for longer than one cooldown.
        if (left <= 0 || left > SEND_COOLDOWN_MILLIS) return 0
        return ((left + 999) / 1000).toInt()
    }

    fun sentMessage(email: String?): String =
        if (email.isNullOrBlank()) "Verification email sent. Open the link in it, then tap I've verified."
        else "Verification email sent to $email. Open the link in it, then tap I've verified."

    enum class Failure { TOO_MANY_REQUESTS, NETWORK, OTHER }

    // Firebase exceptions can't be built in JVM tests, so messages take this instead.
    fun kindOf(error: Throwable): Failure = when (error) {
        is FirebaseTooManyRequestsException -> Failure.TOO_MANY_REQUESTS
        is FirebaseNetworkException -> Failure.NETWORK
        else -> Failure.OTHER
    }

    fun sendErrorMessage(failure: Failure): String = when (failure) {
        Failure.TOO_MANY_REQUESTS -> "Too many requests. Wait a few minutes before sending another email."
        Failure.NETWORK -> "No internet connection. Please try again."
        Failure.OTHER -> "Couldn't send the verification email. Please try again."
    }

    fun checkResultMessage(verified: Boolean): String =
        if (verified) "Email verified. You can now link trusted contacts."
        else "Not verified yet. Open the link in the email we sent, then tap I've verified."

    fun checkErrorMessage(failure: Failure): String = when (failure) {
        Failure.TOO_MANY_REQUESTS -> "Too many requests. Wait a few minutes, then try again."
        Failure.NETWORK -> "No internet connection. Please try again."
        Failure.OTHER -> "Couldn't check your verification. Please try again."
    }

    /** True when a link attempt failed only because the caller's email isn't verified. */
    fun isLinkNeedsVerification(code: String?, message: String?): Boolean =
        code == "FAILED_PRECONDITION" && message?.startsWith(LINK_NEEDS_VERIFICATION_PREFIX) == true
}
