package com.example.androidapp.data
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source


import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.example.androidapp.connectivity.Connectivity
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

            // linkedUserId is never written here: only the linking Cloud
            // Functions may set it (firestore.rules), and a merge that
            // omits it keeps an existing link.
            val data =
                hashMapOf<String, Any?>(
                    "name" to contact.name,
                    "phoneNumber" to contact.phoneNumber,
                    "relationship" to contact.relationship,
                    "accessGiven" to contact.accessGiven,
                    "privateNotes" to contact.privateNotes,
                    "safeToStay" to contact.safeToStay
                )

            batch.set(document, data, SetOptions.merge())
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
            "privateNotes" to contact.privateNotes,
            "safeToStay" to contact.safeToStay
        )

        docRef.set(data, SetOptions.merge())
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }


    fun getContacts(uid: String, onResult: (Result<List<TrustedContact>>) -> Unit) {
        readContacts(uid, Source.DEFAULT, onResult)
    }

    fun getContactsFromServer(uid: String, onResult: (Result<List<TrustedContact>>) -> Unit) {
        readContacts(uid, Source.SERVER, onResult)
    }

    fun readContacts(
        uid: String,
        source: Source,
        onResult: (Result<List<TrustedContact>>) -> Unit
    ) {

        contactsCollection(uid)
            .get(source)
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
                                    ?: false,

                            email =
                                document.getString("email")
                                    ?: "",

                            emergencyContact =
                                document.getBoolean("emergencyContact")
                                    ?: false,

                            emergencyEmailOptIn =
                                document.getBoolean("emergencyEmailOptIn")
                                    ?: false,

                            emergencyInAppOptIn =
                                document.getBoolean("emergencyInAppOptIn")
                                    ?: false,

                            emergencySmsRecipient =
                                document.getBoolean("emergencySmsRecipient") ?: false,
                            categories = (document.get("categories") as? List<*>)
                                ?.filterIsInstance<String>() ?: listOf("TRUSTED"),
                            contactCreatedAtMillis = document.getTimestamp("createdAt")?.toDate()?.time
                                ?: document.getLong("contactCreatedAtMillis") ?: 0L,
                            contactUpdatedAtMillis = document.getTimestamp("updatedAt")?.toDate()?.time
                                ?: document.getLong("contactUpdatedAtMillis") ?: 0L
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
    fun saveEmergencySetup(
        uid: String,
        selectedContactIds: Set<String>,
        message: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        val cleanMessage = message.trim()

        if (
            uid.isBlank() ||
            FirebaseAuth.getInstance().currentUser?.uid != uid
        ) {
            onResult(
                Result.failure(
                    IllegalStateException("Please sign in again.")
                )
            )
            return
        }

        if (cleanMessage.isEmpty() || cleanMessage.length > 1000) {
            onResult(
                Result.failure(
                    IllegalArgumentException(
                        "Enter a help message between 1 and 1000 characters."
                    )
                )
            )
            return
        }

        val settingsRef = db.collection("users")
            .document(uid)
            .collection("emergencySettings")
            .document("preset")

        if (EmergencySetupRules.queuesOffline(Connectivity.state.value.internet)) {
            saveEmergencySetupOffline(uid, selectedContactIds, cleanMessage, settingsRef, onResult)
            return
        }

        // Fetch the current contact list from the server.
        contactsCollection(uid)
            .get(com.google.firebase.firestore.Source.SERVER)
            .addOnSuccessListener { snapshot ->
                if (FirebaseAuth.getInstance().currentUser?.uid != uid) {
                    onResult(
                        Result.failure(
                            IllegalStateException("Your account changed. Please retry.")
                        )
                    )
                    return@addOnSuccessListener
                }

                val availableIds = snapshot.documents.map { it.id }.toSet()

                if (!availableIds.containsAll(selectedContactIds)) {
                    onResult(
                        Result.failure(
                            IllegalStateException(
                                "Your contacts changed. Reload the screen and try again."
                            )
                        )
                    )
                    return@addOnSuccessListener
                }

                // Keep this setup operation within a small, bounded write count.
                if (snapshot.size() > 100) {
                    onResult(
                        Result.failure(
                            IllegalStateException(
                                "This setup currently supports up to 100 saved contacts."
                            )
                        )
                    )
                    return@addOnSuccessListener
                }

                db.runTransaction { transaction ->
                    // Read before performing any writes.
                    val existingSettings = transaction.get(settingsRef)

                    // Preserve the separate preference for receiving in-app alerts.
                    // Saving outbound contacts must not silently enable receiving.
                    val receiveInApp =
                        existingSettings.getBoolean("receiveInApp") ?: false

                    snapshot.documents.forEach { contact ->
                        val updates = EmergencySetupRules.contactUpdates(contact.id in selectedContactIds)

                        // update() fails if a contact was deleted in the meantime.
                        // The transaction then saves none of these changes.
                        transaction.update(contact.reference, updates)
                    }

                    transaction.set(
                        settingsRef,
                        mapOf(
                            "message" to cleanMessage,
                            "receiveInApp" to receiveInApp
                        ),
                        SetOptions.merge()
                    )

                    Unit
                }
                    .addOnSuccessListener {
                        onResult(Result.success(Unit))
                    }
                    .addOnFailureListener {
                        onResult(Result.failure(it))
                    }
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }

    fun setContactEmergencyInApp(
        uid: String,
        contactId: String,
        enabled: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (
            uid.isBlank() ||
            FirebaseAuth.getInstance().currentUser?.uid != uid ||
            contactId.isBlank() ||
            contactId.contains("/")
        ) {
            onResult(
                Result.failure(
                    IllegalArgumentException("A signed-in account and contact are required.")
                )
            )
            return
        }

        val contactRef = contactsCollection(uid).document(contactId)

        fun problem(contact: DocumentSnapshot) = EmergencySetupRules.inAppProblem(contact.exists(),
            contact.getBoolean("emergencyContact"), contact.getString("linkedUserId"), uid, enabled)

        if (EmergencySetupRules.queuesOffline(Connectivity.state.value.internet)) {
            queueOffline(contactRef, problem = ::problem, onResult = onResult) { it.update("emergencyInAppOptIn", enabled) }
            return
        }

        db.runTransaction { transaction ->
            val contact = transaction.get(contactRef)

            problem(contact)?.let { throw IllegalStateException(it) }

            transaction.update(
                contactRef,
                "emergencyInAppOptIn",
                enabled
            )

            Unit
        }
            .addOnSuccessListener {
                onResult(Result.success(Unit))
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }

    /**
     * Turns the device-SMS channel on or off for one emergency contact.
     * Only the flag is stored; sending and SMS status stay on the phone.
     */
    fun setContactEmergencySms(
        uid: String,
        contactId: String,
        enabled: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (uid.isBlank() || FirebaseAuth.getInstance().currentUser?.uid != uid ||
            contactId.isBlank() || contactId.contains("/")) {
            onResult(Result.failure(IllegalArgumentException("A signed-in account and contact are required.")))
            return
        }
        val contactRef = contactsCollection(uid).document(contactId)
        // The phone check is the same as firestore.rules.
        fun problem(contact: DocumentSnapshot) = EmergencySetupRules.smsProblem(contact.exists(),
            contact.getBoolean("emergencyContact"), contact.getString("phoneNumber"), enabled)

        if (EmergencySetupRules.queuesOffline(Connectivity.state.value.internet)) {
            queueOffline(contactRef, problem = ::problem, onResult = onResult) { it.update("emergencySmsRecipient", enabled) }
            return
        }
        db.runTransaction { transaction ->
            val contact = transaction.get(contactRef)
            problem(contact)?.let { throw IllegalStateException(it) }
            transaction.update(contactRef, "emergencySmsRecipient", enabled)
            Unit
        }
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    /** "Send by email" for one emergency contact. The server emails them when an alert or check-in fires. */
    fun setContactEmergencyEmail(
        uid: String,
        contactId: String,
        enabled: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (uid.isBlank() || FirebaseAuth.getInstance().currentUser?.uid != uid ||
            contactId.isBlank() || contactId.contains("/")) {
            onResult(Result.failure(IllegalArgumentException("A signed-in account and contact are required.")))
            return
        }
        val contactRef = contactsCollection(uid).document(contactId)
        fun problem(contact: DocumentSnapshot) = EmergencySetupRules.emailProblem(contact.exists(),
            contact.getBoolean("emergencyContact"), contact.getString("email"), enabled)

        if (EmergencySetupRules.queuesOffline(Connectivity.state.value.internet)) {
            queueOffline(contactRef, problem = ::problem, onResult = onResult) { it.update("emergencyEmailOptIn", enabled) }
            return
        }
        db.runTransaction { transaction ->
            val contact = transaction.get(contactRef)
            problem(contact)?.let { throw IllegalStateException(it) }
            transaction.update(contactRef, "emergencyEmailOptIn", enabled)
            Unit
        }
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun setReceiveEmergencyInApp(
        uid: String,
        enabled: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (
            uid.isBlank() ||
            FirebaseAuth.getInstance().currentUser?.uid != uid
        ) {
            onResult(
                Result.failure(
                    IllegalStateException("Please sign in again.")
                )
            )
            return
        }

        val settingsRef = db.collection("users")
            .document(uid)
            .collection("emergencySettings")
            .document("preset")

        if (EmergencySetupRules.queuesOffline(Connectivity.state.value.internet)) {
            // Merge: only this preference changes, and the saved message stays.
            settingsRef.set(mapOf("receiveInApp" to enabled), SetOptions.merge())
            onResult(Result.success(Unit))
            return
        }

        db.runTransaction { transaction ->
            val settings = transaction.get(settingsRef)

            if (settings.exists()) {
                // Change only the receiving preference.
                // Preserve the user's existing outgoing help message.
                transaction.update(
                    settingsRef,
                    "receiveInApp",
                    enabled
                )
            } else {
                transaction.set(
                    settingsRef,
                    mapOf(
                        "message" to "Please check on me. I need help.",
                        "receiveInApp" to enabled
                    )
                )
            }

            Unit
        }
            .addOnSuccessListener {
                onResult(Result.success(Unit))
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }

    /**
     * Offline: checks the cached copy, then queues a plain write. Firestore
     * keeps it on disk and sends it once online; firestore.rules checks it
     * then. Its task only completes on sync, so this answers at once.
     */
    private fun queueOffline(
        ref: DocumentReference,
        problem: (DocumentSnapshot) -> String?,
        onResult: (Result<Unit>) -> Unit,
        write: (DocumentReference) -> Unit
    ) {
        ref.get(Source.CACHE)
            .addOnSuccessListener { cached ->
                val reason = problem(cached)
                if (reason != null) onResult(Result.failure(IllegalStateException(reason)))
                else {
                    write(ref)
                    onResult(Result.success(Unit))
                }
            }
            .addOnFailureListener {
                onResult(Result.failure(IllegalStateException("This contact isn't saved on this phone yet. Try again online.")))
            }
    }

    /** The offline setup save: the same checks against the cached contacts, written as one queued batch. */
    private fun saveEmergencySetupOffline(
        uid: String,
        selectedContactIds: Set<String>,
        cleanMessage: String,
        settingsRef: DocumentReference,
        onResult: (Result<Unit>) -> Unit
    ) {
        contactsCollection(uid).get(Source.CACHE)
            .addOnSuccessListener { snapshot ->
                if (FirebaseAuth.getInstance().currentUser?.uid != uid) {
                    onResult(Result.failure(IllegalStateException("Your account changed. Please retry.")))
                    return@addOnSuccessListener
                }
                EmergencySetupRules.setupProblem(snapshot.documents.map { it.id }.toSet(), selectedContactIds)?.let {
                    onResult(Result.failure(IllegalStateException(it)))
                    return@addOnSuccessListener
                }
                val batch = db.batch()
                snapshot.documents.forEach { contact ->
                    batch.update(contact.reference, EmergencySetupRules.contactUpdates(contact.id in selectedContactIds))
                }
                // Merge, so receiveInApp stays as it is.
                batch.set(settingsRef, mapOf("message" to cleanMessage), SetOptions.merge())
                batch.commit()
                onResult(Result.success(Unit))
            }
            .addOnFailureListener {
                onResult(Result.failure(IllegalStateException("Your contacts aren't saved on this phone yet. Try again online.")))
            }
    }

    // Used only by the redesigned contact editor. Existing save methods and
    // emergency setup callers retain their existing behavior.
    fun saveContactFromEditor(
        uid: String,
        contact: TrustedContact,
        original: TrustedContact?,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (FirebaseAuth.getInstance().currentUser?.uid != uid ||
            uid.isBlank() || contact.id.isBlank() || contact.id.contains("/")) {
            onResult(Result.failure(IllegalArgumentException("Please sign in again.")))
            return
        }
        val ref = contactsCollection(uid).document(contact.id)
        db.runTransaction { transaction ->
            val current = transaction.get(ref)
            fun matches(candidate: TrustedContact): Boolean {
                val categories = (current.get("categories") as? List<*>)
                    ?.filterIsInstance<String>() ?: listOf("TRUSTED")
                return (current.getString("name") ?: "") == candidate.name &&
                        (current.getString("phoneNumber") ?: "") == candidate.phoneNumber &&
                        (current.getString("email") ?: "") == candidate.email &&
                        (current.getString("relationship") ?: "") == candidate.relationship &&
                        (current.getString("privateNotes") ?: "") == candidate.privateNotes &&
                        (current.getBoolean("accessGiven") ?: false) == candidate.accessGiven &&
                        (current.getBoolean("safeToStay") ?: false) == candidate.safeToStay &&
                        (current.getBoolean("emergencyContact") ?: false) == candidate.emergencyContact &&
                        categories.toSet() == candidate.categories.toSet()
            }
            if (original != null) {
                check(current.exists()) { "This contact was deleted. Reopen the contact list." }
                check(matches(original)) { "This contact changed elsewhere. Reopen it before editing." }
            } else if (current.exists()) {
                check(matches(contact)) { "A previous save completed. Reopen the contact list." }
                return@runTransaction Unit
            }
            val fields = hashMapOf<String, Any>(
                "name" to contact.name,
                "phoneNumber" to contact.phoneNumber,
                "email" to contact.email,
                "relationship" to contact.relationship,
                "privateNotes" to contact.privateNotes,
                "accessGiven" to contact.accessGiven,
                "safeToStay" to contact.safeToStay,
                "categories" to contact.categories,
                "emergencyContact" to contact.emergencyContact,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!contact.emergencyContact) {
                fields["emergencyInAppOptIn"] = false
                fields["emergencyEmailOptIn"] = false
                fields["emergencySmsRecipient"] = false
            }
            if (current.exists()) {
                if (contact.email != (current.getString("email") ?: "")) {
                    fields["emergencyEmailOptIn"] = false
                }
                if (contact.phoneNumber != (current.getString("phoneNumber") ?: "")) {
                    fields["emergencySmsRecipient"] = false
                }
                // Never overwrite linkedUserId or independent opt-ins from an old UI copy.
                transaction.update(ref, fields)
            } else {
                fields["createdAt"] = FieldValue.serverTimestamp()
                fields["emergencyInAppOptIn"] = false
                fields["emergencyEmailOptIn"] = false
                fields["emergencySmsRecipient"] = false
                transaction.set(ref, fields)
            }
            Unit
        }.addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }
}
