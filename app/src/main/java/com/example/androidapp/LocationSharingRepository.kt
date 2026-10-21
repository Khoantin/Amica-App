package com.example.androidapp.data

import com.google.firebase.firestore.FirebaseFirestore

class LocationSharingRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private fun settingsDocument(uid: String) =
        db.collection("users")
            .document(uid)
            .collection("locationSharing")
            .document("settings")


    fun saveSelectedContacts(
        uid: String,
        contactIds: List<String>,
        onResult: (Result<Unit>) -> Unit
    ) {

        val data = hashMapOf(
            "selectedContactIds" to contactIds,
            "sharingActive" to false
        )

        settingsDocument(uid)
            .set(data)
            .addOnSuccessListener {
                onResult(Result.success(Unit))
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }


    fun getSelectedContacts(
        uid: String,
        onResult: (Result<List<String>>) -> Unit
    ) {

        settingsDocument(uid)
            .get()
            .addOnSuccessListener { snapshot ->

                val ids =
                    snapshot.get("selectedContactIds")
                            as? List<*>

                val contactIds =
                    ids
                        ?.filterIsInstance<String>()
                        ?: emptyList()

                onResult(
                    Result.success(contactIds)
                )
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }
}