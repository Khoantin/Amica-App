package com.example.androidapp.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

object EmergencyInboxRepository {

    /** Live count of the signed-in user's unread emergency alerts, for the dashboard badge. */
    fun listenUnreadCount(
        uid: String,
        db: FirebaseFirestore = FirebaseFirestore.getInstance(),
        onCount: (Int) -> Unit
    ): ListenerRegistration =
        db.collection("users").document(uid)
            .collection("emergencyNotifications")
            .whereEqualTo("read", false)
            .addSnapshotListener { snapshot, error ->
                // On an error, hide the badge rather than show a stale count.
                onCount(if (error != null) 0 else snapshot?.size() ?: 0)
            }
}
