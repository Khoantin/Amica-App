package com.example.androidapp.data

import android.os.SystemClock
import com.example.androidapp.pages.locationsharing.TrailPoint
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class IncomingLocationSharingRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    /** Every share listing [recipientUid]. A share that ends is deleted, so it drops out of the results. */
    fun listenForIncomingShares(
        recipientUid: String,
        onResult: (Result<List<IncomingLocationShare>>) -> Unit
    ): ListenerRegistration =
        db.collection("locationShares")
            .whereArrayContains("recipientIds", recipientUid)
            .addSnapshotListener { snapshot, exception ->
                if (exception != null || snapshot == null) {
                    onResult(Result.failure(exception ?: IllegalStateException("No result.")))
                    return@addSnapshotListener
                }
                val now = SystemClock.elapsedRealtime()
                onResult(Result.success(snapshot.documents.mapNotNull { runCatching { shareOf(it, now) }.getOrNull() }))
            }

    private fun shareOf(document: DocumentSnapshot, receivedAt: Long): IncomingLocationShare {
        val lat = document.getDouble("lat")
        val lng = document.getDouble("lng")
        return IncomingLocationShare(
            ownerId = document.getString("ownerId") ?: document.id,
            ownerDisplayName = document.getString("ownerDisplayName")?.takeIf { it.isNotBlank() } ?: "User",
            hasPosition = lat != null && lng != null,
            latitude = lat ?: 0.0,
            longitude = lng ?: 0.0,
            accuracyM = document.getDouble("accuracyM"),
            speedMps = document.getDouble("speedMps"),
            bearingDeg = document.getDouble("bearingDeg"),
            fixAt = document.getTimestamp("fixAt"),
            updatedAt = document.getTimestamp("updatedAt"),
            expiresAt = document.getTimestamp("expiresAt"),
            startedAt = document.getTimestamp("startedAt"),
            trail = (document.get("trail") as? List<*>).orEmpty().mapNotNull { point ->
                val map = point as? Map<*, *> ?: return@mapNotNull null
                val pointLat = (map["lat"] as? Number)?.toDouble() ?: return@mapNotNull null
                val pointLng = (map["lng"] as? Number)?.toDouble() ?: return@mapNotNull null
                TrailPoint(pointLat, pointLng, (map["t"] as? Number)?.toLong() ?: 0L)
            },
            batteryPct = document.getLong("batteryPct")?.toInt(),
            charging = document.getBoolean("charging") ?: false,
            batteryLow = document.getBoolean("batteryLow") ?: false,
            receivedAtElapsed = receivedAt
        )
    }
}
