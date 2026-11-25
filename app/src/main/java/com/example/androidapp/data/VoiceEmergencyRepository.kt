package com.example.androidapp.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

/** Cancels duress sessions that earlier versions started. New alerts use EmergencyDispatcher. */
class VoiceEmergencyRepository(
    private val db: FirebaseFirestore =
        FirebaseFirestore.getInstance()
) {

    fun cancelDuress(
        uid: String,
        eventId: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (
            uid.isBlank() ||
            eventId.isBlank() ||
            uid.contains("/") ||
            eventId.contains("/")
        ) {
            onResult(
                Result.failure(
                    IllegalArgumentException(
                        "A valid user and emergency event are required."
                    )
                )
            )
            return
        }

        val eventDocument =
            db.collection("emergencyEvents").document(eventId)

        val shareDocument =
            db.collection("locationShares").document(uid)

        db.runTransaction { transaction ->
            val event = transaction.get(eventDocument)

            if (
                !event.exists() ||
                event.getString("ownerId") != uid
            ) {
                throw IllegalStateException(
                    "This emergency event does not belong to you."
                )
            }

            val status = event.getString("status")

            if (status == "cancelled") {
                return@runTransaction Unit
            }

            if (status != "active") {
                throw IllegalStateException(
                    "This emergency event is not active."
                )
            }

            // Read before making any transaction writes.
            val share = transaction.get(shareDocument)

            val eventStartedAt =
                event.getTimestamp("startedAt")

            val shareStartedAt =
                share.getTimestamp("startedAt")

            // Both timestamps were created in the same transaction.
            // Do not stop a newer, unrelated sharing session.
            val belongsToThisEvent =
                eventStartedAt != null &&
                        shareStartedAt == eventStartedAt &&
                        share.getString("ownerId") == uid

            transaction.update(
                eventDocument,
                mapOf(
                    "status" to "cancelled",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (
                belongsToThisEvent &&
                share.getBoolean("active") == true
            ) {
                transaction.update(
                    shareDocument,
                    mapOf(
                        "active" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            Unit
        }
            .addOnSuccessListener {
                onResult(Result.success(Unit))
            }
            .addOnFailureListener { exception ->
                onResult(Result.failure(exception))
            }
    }
}