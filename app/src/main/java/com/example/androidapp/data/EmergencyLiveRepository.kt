package com.example.androidapp.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

/** One recipient's server-written delivery timeline (emergencyEvents/{id}/recipients/{uid}). */
data class RecipientTimeline(
    val recipientUid: String,
    val deliveredAtMillis: Long? = null,
    val pushStatus: String? = null,
    val pushedAtMillis: Long? = null,
    val seenAtMillis: Long? = null,
    val response: String? = null,
    val respondedAtMillis: Long? = null
)

/** An alert the signed-in user sent, for the "recent alerts" list and timeline header. */
data class SentAlertSummary(
    val eventId: String,
    val status: String?,
    val triggerType: String?,
    val startedAtMillis: Long?,
    val recipientCount: Int,
    val message: String?,
    /** Contacts emailed by the server (ids only; their addresses stay server-side). */
    val emailCount: Int = 0,
    /** When its recipients were reminded, because nobody had acted on it. */
    val remindersSentAtMillis: List<Long> = emptyList(),
    /** When the server gave up waiting for someone to act. */
    val unansweredAtMillis: Long? = null
)

/** One alert in the recipient's inbox (users/{uid}/emergencyNotifications/{eventId}). */
data class InboxAlert(
    val eventId: String,
    val senderName: String?,
    val message: String,
    val createdAtMillis: Long?,
    val read: Boolean,
    val location: EmergencyLocationSnapshot?,
    val locationInvalid: Boolean,
    val status: String?,
    val cancelledAtMillis: Long?,
    val remindedAtMillis: Long? = null
)

/**
 * Real-time reads for the emergency screens. Every listener returns its
 * registration; callers remove it when the screen or account changes.
 */
class EmergencyLiveRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private fun event(eventId: String) = db.collection("emergencyEvents").document(eventId)

    /** Every recipient's timeline for an alert the caller sent. */
    fun listenTimeline(eventId: String, onChange: (Result<List<RecipientTimeline>>) -> Unit): ListenerRegistration =
        event(eventId).collection("recipients").addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null) onChange(Result.failure(error ?: IllegalStateException()))
            else onChange(Result.success(snapshot.documents.map(::timelineOf).sortedBy { it.recipientUid }))
        }

    /** The caller's own timeline doc on an alert they received (their current response). */
    fun listenOwnTimeline(eventId: String, uid: String, onChange: (Result<RecipientTimeline?>) -> Unit): ListenerRegistration =
        event(eventId).collection("recipients").document(uid).addSnapshotListener { snapshot, error ->
            if (error != null) onChange(Result.failure(error))
            else onChange(Result.success(snapshot?.takeIf { it.exists() }?.let(::timelineOf)))
        }

    /** One sent alert's live status. */
    fun listenSentAlert(eventId: String, onChange: (Result<SentAlertSummary?>) -> Unit): ListenerRegistration =
        event(eventId).addSnapshotListener { snapshot, error ->
            if (error != null) onChange(Result.failure(error))
            else onChange(Result.success(snapshot?.takeIf { it.exists() }?.let(::summaryOf)))
        }

    /** The caller's last 20 sent alerts, newest first. The ownerId filter is required by the rules. */
    fun listenRecentAlerts(uid: String, onChange: (Result<List<SentAlertSummary>>) -> Unit): ListenerRegistration =
        db.collection("emergencyEvents")
            .whereEqualTo("ownerId", uid)
            .orderBy("startedAt", Query.Direction.DESCENDING)
            .limit(20)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) onChange(Result.failure(error ?: IllegalStateException()))
                else onChange(Result.success(snapshot.documents.map(::summaryOf)))
            }

    /** The recipient's latest 50 alerts, newest first. */
    fun listenInbox(uid: String, onChange: (Result<List<InboxAlert>>) -> Unit): ListenerRegistration =
        db.collection("users").document(uid).collection("emergencyNotifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    onChange(Result.failure(error ?: IllegalStateException()))
                    return@addSnapshotListener
                }
                onChange(Result.success(snapshot.documents.map(::inboxAlertOf)))
                // Clears the dashboard badge. The sender can't read `read`.
                snapshot.documents
                    .filter { it.getBoolean("read") == false && !it.metadata.hasPendingWrites() }
                    .forEach { it.reference.update("read", true) }
            }

    private fun millis(document: DocumentSnapshot, field: String): Long? =
        document.getTimestamp(field)?.toDate()?.time

    private fun timelineOf(document: DocumentSnapshot) = RecipientTimeline(
        recipientUid = document.getString("recipientUid") ?: document.id,
        deliveredAtMillis = millis(document, "deliveredAt"),
        pushStatus = document.getString("pushStatus"),
        pushedAtMillis = millis(document, "pushedAt"),
        seenAtMillis = millis(document, "seenAt"),
        response = document.getString("response"),
        respondedAtMillis = millis(document, "respondedAt")
    )

    private fun summaryOf(document: DocumentSnapshot) = SentAlertSummary(
        eventId = document.id,
        status = document.getString("status"),
        triggerType = document.getString("triggerType"),
        startedAtMillis = millis(document, "startedAt"),
        recipientCount = (document.get("recipientIds") as? List<*>)?.size ?: 0,
        message = document.getString("message"),
        emailCount = (document.get("emailContactIds") as? List<*>)?.size ?: 0,
        remindersSentAtMillis = (document.get("remindersSentAt") as? List<*>).orEmpty()
            .mapNotNull { (it as? Timestamp)?.toDate()?.time },
        unansweredAtMillis = millis(document, "unansweredAt")
    )

    private fun inboxAlertOf(document: DocumentSnapshot): InboxAlert {
        val rawLocation = document.get("location")
        val location = (rawLocation as? Map<*, *>)?.let { EmergencyLocationSnapshot.fromMap(it) }
        return InboxAlert(
            eventId = document.getString("eventId") ?: document.id,
            senderName = document.getString("senderName"),
            message = document.getString("message") ?: "Alert message unavailable.",
            createdAtMillis = millis(document, "createdAt"),
            read = document.getBoolean("read") ?: false,
            location = location,
            locationInvalid = rawLocation != null && location == null,
            status = document.getString("status"),
            cancelledAtMillis = millis(document, "cancelledAt"),
            remindedAtMillis = millis(document, "remindedAt")
        )
    }
}
