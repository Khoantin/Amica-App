package com.example.androidapp.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException

data class EmergencyAlertResult(
    val eventId: String,
    val state: String,
    val inAppRecordCount: Int,
    val duplicate: Boolean
)

class EmergencyAlertRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val functions: FirebaseFunctions =
        FirebaseFunctions.getInstance("us-central1")
) {
    fun sendInAppAlert(
        uid: String,
        requestId: String,
        contactIds: List<String>,
        onResult: (Result<EmergencyAlertResult>) -> Unit
    ) {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            onResult(
                Result.failure(
                    IllegalStateException("Please sign in again.")
                )
            )
            return
        }

        val validRequestId = Regex(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-" +
                    "[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$"
        )

        if (!validRequestId.matches(requestId)) {
            onResult(
                Result.failure(
                    IllegalArgumentException("Invalid alert request ID.")
                )
            )
            return
        }

        val selectedIds = contactIds.distinct().sorted()

        if (
            selectedIds.size !in 1..10 ||
            selectedIds.any {
                it.isBlank() ||
                        it.contains("/") ||
                        it == "." ||
                        it == ".."
            }
        ) {
            onResult(
                Result.failure(
                    IllegalArgumentException(
                        "Select between 1 and 10 valid contacts."
                    )
                )
            )
            return
        }

        val normalizedRequestId = requestId.lowercase()
        val expectedEventId = "${uid}_$normalizedRequestId"

        val payload = mapOf(
            "requestId" to normalizedRequestId,
            "contactIds" to selectedIds
        )

        functions
            .getHttpsCallable("sendEmergencyInAppAlert")
            .call(payload)
            .addOnSuccessListener { response ->
                if (auth.currentUser?.uid != uid) {
                    onResult(
                        Result.failure(
                            IllegalStateException(
                                "Your account changed. Check the alert status after signing back in."
                            )
                        )
                    )
                    return@addOnSuccessListener
                }

                val parsed = runCatching {
                    val data = response.data as? Map<*, *>
                        ?: error("Invalid alert response.")

                    val eventId = data["eventId"] as? String
                        ?: error("Missing event ID.")

                    val state = data["state"] as? String
                        ?: error("Missing alert state.")

                    val count = data["inAppRecordCount"] as? Number
                        ?: error("Missing recipient count.")

                    val duplicate = data["duplicate"] as? Boolean
                        ?: error("Missing retry status.")

                    val numericCount = count.toDouble()

                    check(eventId == expectedEventId) {
                        "Unexpected event ID."
                    }
                    check(state == "active" || state == "cancelled") {
                        "Unexpected alert state."
                    }
                    check(
                        numericCount.isFinite() &&
                                numericCount >= 1.0 &&
                                numericCount <= selectedIds.size.toDouble() &&
                                numericCount == numericCount.toInt().toDouble()
                    ) {
                        "Invalid recipient count."
                    }

                    EmergencyAlertResult(
                        eventId = eventId,
                        state = state,
                        inAppRecordCount = numericCount.toInt(),
                        duplicate = duplicate
                    )
                }

                onResult(parsed)
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }
}

fun Throwable.toEmergencyAlertMessage(): String =
    when (this) {
        is FirebaseFunctionsException -> when (code) {
            FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                "Please sign in again."

            FirebaseFunctionsException.Code.PERMISSION_DENIED ->
                "Your account cannot send this alert."

            FirebaseFunctionsException.Code.FAILED_PRECONDITION ->
                "Check your saved message, selected contacts, and their in-app receiving preferences."

            FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED ->
                "An alert was recently created. Wait briefly before trying again."

            FirebaseFunctionsException.Code.INVALID_ARGUMENT ->
                "The alert request is invalid. Check your contact selection."

            FirebaseFunctionsException.Code.NOT_FOUND ->
                "The alert service could not be found."

            else ->
                "Could not confirm the alert. Retry the same alert to avoid duplicates."
        }

        else ->
            "Could not confirm the alert. Retry the same alert to avoid duplicates."
    }