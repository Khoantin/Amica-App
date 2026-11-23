package com.example.androidapp.data

import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException

const val CONTACT_LINK_EXPLANATION = "Both of you need to add each other's email, then tap Link."

/** Outcome of a link attempt: [linked], and the message to show either way. */
data class ContactLinkResult(val linked: Boolean, val message: String)

/**
 * Links and unlinks trusted contacts through Cloud Functions. Clients can't
 * write linkedUserId themselves (firestore.rules), because finding the other
 * account needs a server-side email lookup with mutual consent.
 */
class ContactLinkRepository(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("us-central1")
) {
    fun link(contactId: String, onResult: (Result<ContactLinkResult>) -> Unit) {
        functions.getHttpsCallable("linkTrustedContact")
            .call(mapOf("contactId" to contactId))
            .addOnSuccessListener { response ->
                val data = response.data as? Map<*, *>
                val linked = data?.get("linked") == true
                onResult(Result.success(ContactLinkResult(
                    linked = linked,
                    message = if (linked) "Linked app account." else
                        (data?.get("message") as? String ?: "Not linked yet. $CONTACT_LINK_EXPLANATION")
                )))
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun unlink(contactId: String, onResult: (Result<Unit>) -> Unit) {
        functions.getHttpsCallable("unlinkTrustedContact")
            .call(mapOf("contactId" to contactId))
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }
}

/** The link failed because the caller's own email isn't verified: show the verify card. */
fun Throwable.isLinkNeedsVerification(): Boolean =
    this is FirebaseFunctionsException &&
            EmailVerificationLogic.isLinkNeedsVerification(code.name, message)

fun Throwable.toContactLinkMessage(): String {
    if (this !is FirebaseFunctionsException) return "Couldn't reach the server. Check your connection and try again."
    return when (code) {
        // These carry the function's own user-facing text (own account, rate limit, missing email).
        FirebaseFunctionsException.Code.FAILED_PRECONDITION,
        FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED,
        FirebaseFunctionsException.Code.PERMISSION_DENIED -> message ?: "This contact can't be linked."
        // Also what an undeployed function returns, so don't show its raw text.
        FirebaseFunctionsException.Code.NOT_FOUND -> "This contact or the linking service isn't available. Reload and try again."
        FirebaseFunctionsException.Code.UNAUTHENTICATED -> "Please sign in again."
        FirebaseFunctionsException.Code.UNAVAILABLE,
        FirebaseFunctionsException.Code.DEADLINE_EXCEEDED -> "Couldn't reach the server. Check your connection and try again."
        else -> "Something went wrong. Please try again."
    }
}
