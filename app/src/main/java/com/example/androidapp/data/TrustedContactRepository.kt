package com.example.androidapp.data

import com.google.firebase.firestore.FirebaseFirestore

class TrustedContactRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private fun contactsCollection(uid: String) =
        db.collection("users")
            .document(uid)
            .collection("trustedContacts")


    fun saveContacts(
        uid: String,
        contacts: List<TrustedContact>,
        onResult: (Result<Unit>) -> Unit
    ) {

        if (contacts.isEmpty()) {
            onResult(Result.success(Unit))
            return
        }

        val batch = db.batch()

        contacts.forEach { contact ->

            val document =
                if (contact.id.isBlank()) contactsCollection(uid).document()
                else contactsCollection(uid).document(contact.id)

            val data =
                hashMapOf<String, Any?>(
                    "name" to contact.name,
                    "phoneNumber" to contact.phoneNumber,
                    "relationship" to contact.relationship,
                    "accessGiven" to contact.accessGiven,
                    "linkedUserId" to contact.linkedUserId,
                    "privateNotes" to contact.privateNotes,
                    "safeToStay" to contact.safeToStay
                )

            batch.set(document, data)
        }

        batch.commit()
            .addOnSuccessListener {
                onResult(Result.success(Unit))
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }

    fun saveContact(
        uid: String,
        contact: TrustedContact,
        onResult: (Result<Unit>) -> Unit
    ) {
        val docRef = if (contact.id.isBlank()) {
            contactsCollection(uid).document()
        } else {
            contactsCollection(uid).document(contact.id)
        }

        val data = hashMapOf<String, Any?>(
            "name" to contact.name,
            "phoneNumber" to contact.phoneNumber,
            "relationship" to contact.relationship,
            "accessGiven" to contact.accessGiven,
            "linkedUserId" to contact.linkedUserId,
            "privateNotes" to contact.privateNotes,
            "safeToStay" to contact.safeToStay
        )

        docRef.set(data)
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }


    fun getContacts(
        uid: String,
        onResult: (Result<List<TrustedContact>>) -> Unit
    ) {

        contactsCollection(uid)
            .get()
            .addOnSuccessListener { snapshot ->

                val contacts =
                    snapshot.documents.map { document ->

                        TrustedContact(
                            id = document.id,

                            name =
                                document.getString("name")
                                    ?: "",

                            phoneNumber =
                                document.getString("phoneNumber")
                                    ?: "",

                            relationship =
                                document.getString("relationship")
                                    ?: "",

                            accessGiven =
                                document.getBoolean("accessGiven")
                                    ?: false,

                            linkedUserId =
                                document.getString("linkedUserId"),

                            privateNotes =
                                document.getString("privateNotes")
                                    ?: "",

                            safeToStay =
                                document.getBoolean("safeToStay")
                                    ?: false
                        )
                    }

                onResult(
                    Result.success(contacts)
                )
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }


    fun updateAccess(
        uid: String,
        contactId: String,
        accessGiven: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {

        contactsCollection(uid)
            .document(contactId)
            .update(
                "accessGiven",
                accessGiven
            )
            .addOnSuccessListener {
                onResult(Result.success(Unit))
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }


    fun deleteContact(
        uid: String,
        contactId: String,
        onResult: (Result<Unit>) -> Unit
    ) {

        contactsCollection(uid)
            .document(contactId)
            .delete()
            .addOnSuccessListener {
                onResult(Result.success(Unit))
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }
}
