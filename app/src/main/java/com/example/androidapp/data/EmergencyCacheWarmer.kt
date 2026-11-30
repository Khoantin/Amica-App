package com.example.androidapp.data

import com.example.androidapp.connectivity.Connectivity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source

/**
 * Reads the emergency contacts and settings from the server once, so the
 * phone's Firestore copy is fresh for when it's offline: Emergency setup,
 * Prepare alert, the Send screen and the hidden hold all read it then.
 * Called after sign-in and on each unlock (roleHome). Results are ignored.
 */
object EmergencyCacheWarmer {
    fun warm(uid: String, db: FirebaseFirestore = FirebaseFirestore.getInstance()) {
        // Offline the server read would just fail; the copy from last time stays.
        if (!shouldWarm(uid, Connectivity.state.value.internet)) return
        val user = db.collection("users").document(uid)
        user.collection("trustedContacts").get(Source.SERVER)
        user.collection("emergencySettings").document("preset").get(Source.SERVER)
    }

    /** Only for a signed-in account, and not when known to be offline. */
    fun shouldWarm(uid: String?, internet: Boolean?): Boolean = !uid.isNullOrBlank() && internet != false
}
