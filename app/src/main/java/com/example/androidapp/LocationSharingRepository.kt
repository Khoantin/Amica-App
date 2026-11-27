package com.example.androidapp.data

import com.example.androidapp.pages.locationsharing.LiveFix
import com.example.androidapp.pages.locationsharing.TrailPoint
import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await
import java.util.Date

/** A share the server started. */
data class StartedShare(val shareId: String, val startedAtMillis: Long, val expiresAtMillis: Long?)

/**
 * Live location. Starting goes through startLocationShare, which picks the
 * recipients. Positions, Add time and Stop are written here directly; the
 * rules check them.
 */
class LocationSharingRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("us-central1")
) {
    private fun settingsDocument(uid: String) =
        db.collection("users").document(uid).collection("locationSharing").document("settings")

    fun shareDocument(uid: String) = db.collection("locationShares").document(uid)

    // ---------------- contact selection ----------------

    fun saveSelectedContacts(uid: String, contactIds: List<String>, onResult: (Result<Unit>) -> Unit) {
        settingsDocument(uid).set(mapOf("selectedContactIds" to contactIds), SetOptions.merge())
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun getSelectedContacts(uid: String, onResult: (Result<List<String>>) -> Unit) {
        settingsDocument(uid).get()
            .addOnSuccessListener { snapshot ->
                onResult(Result.success((snapshot.get("selectedContactIds") as? List<*>)?.filterIsInstance<String>().orEmpty()))
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    // ---------------- sharing ----------------

    /** Starts (or restarts) the share. [durationMinutes] null means until stopped. */
    suspend fun start(uid: String, contactIds: List<String>, durationMinutes: Int?, first: LiveFix?): StartedShare {
        check(auth.currentUser?.uid == uid) { "Please sign in again." }
        val data = buildMap<String, Any> {
            put("contactIds", contactIds)
            durationMinutes?.let { put("durationMinutes", it) }
            first?.let { put("location", fixMap(it)) }
        }
        val reply = functions.getHttpsCallable("startLocationShare").call(data).await().data as? Map<*, *>
            ?: error("Invalid response.")
        check(auth.currentUser?.uid == uid) { "Your account changed." }
        return StartedShare(
            shareId = reply["shareId"] as? String ?: error("Missing share."),
            startedAtMillis = (reply["startedAtMillis"] as? Number)?.toLong() ?: error("Missing start."),
            expiresAtMillis = (reply["expiresAtMillis"] as? Number)?.toLong()
        )
    }

    /** One position. Queued while offline; the rules refuse it once the share has ended or been replaced. */
    fun writePosition(
        uid: String, shareId: String, fix: LiveFix, batteryPercent: Int?, charging: Boolean, batteryLow: Boolean,
        trail: List<TrailPoint>
    ): Task<Void> = shareDocument(uid).update(
        mapOf(
            "shareId" to shareId,
            "lat" to fix.lat,
            "lng" to fix.lng,
            "accuracyM" to fix.accuracyM.toDouble(),
            "speedMps" to fix.speedMps?.toDouble(),
            "bearingDeg" to fix.bearingDeg?.toDouble(),
            "fixAt" to Timestamp(Date(fix.fixAtMillis)),
            "updatedAt" to FieldValue.serverTimestamp(),
            "batteryPct" to batteryPercent,
            "charging" to charging,
            "batteryLow" to batteryLow,
            "trail" to trail.map { mapOf("lat" to it.lat, "lng" to it.lng, "t" to it.atMillis) }
        )
    )

    suspend fun addTime(uid: String, expiresAtMillis: Long) {
        shareDocument(uid).update(
            mapOf("expiresAt" to Timestamp(Date(expiresAtMillis)), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    /** Stopping deletes everything: the position, the trail and who it was shared with. */
    fun end(uid: String): Task<Void> = shareDocument(uid).delete()

    private fun fixMap(fix: LiveFix) = buildMap<String, Any> {
        put("lat", fix.lat)
        put("lng", fix.lng)
        put("accuracyM", fix.accuracyM.toDouble())
        fix.speedMps?.let { put("speedMps", it.toDouble()) }
        fix.bearingDeg?.let { put("bearingDeg", it.toDouble()) }
        put("fixAtMillis", fix.fixAtMillis)
    }
}
