package com.example.androidapp.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestampBehavior
import com.google.firebase.firestore.SetOptions

/**
 * Firestore layout:
 *   conversations/{linkId}                 (linkId = supportLinks document id)
 *       participants, userId, supportId, participantNames{uid:name},
 *       lastMessage, lastMessageAt, lastSenderId, unreadCounts{uid:n}
 *   conversations/{linkId}/messages/{auto} senderId, text, createdAt
 *
 * Firestore's offline persistence (on by default on Android) provides the offline
 * cache and the queue of pending writes. Message ids are generated on the device,
 * so a write that is retried after reconnecting can never create a duplicate.
 */
class MessagingRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private val links = db.collection("supportLinks")
    private val conversations = db.collection("conversations")

    // field is "userId" (normal users) or "supportId" (support accounts).
    fun listenToLinks(
        field: String,
        uid: String,
        onResult: (Result<List<SupportLink>>) -> Unit
    ): ListenerRegistration =
        links.whereEqualTo(field, uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                onResult(Result.failure(error))
                return@addSnapshotListener
            }
            val list = snapshot?.documents?.mapNotNull { d ->
                val userId = d.getString("userId")
                val supportId = d.getString("supportId")
                val status = d.getString("status")
                if (userId == null || supportId == null || status == null) null
                else SupportLink(d.id, userId, supportId, status)
            }.orEmpty()
            onResult(Result.success(list))
        }

    fun listenToConversations(
        uid: String,
        onResult: (Result<ListSnapshot<ConversationDoc>>) -> Unit
    ): ListenerRegistration =
        conversations.whereArrayContains("participants", uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    onResult(Result.failure(error))
                    return@addSnapshotListener
                }
                val docs = snapshot?.documents?.mapNotNull { it.toConversationDoc() }.orEmpty()
                onResult(Result.success(ListSnapshot(docs, snapshot?.metadata?.isFromCache ?: false)))
            }

    fun listenToMessages(
        conversationId: String,
        myUid: String,
        onResult: (Result<ListSnapshot<ChatMessage>>) -> Unit
    ): ListenerRegistration =
        conversations.document(conversationId).collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(300)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    onResult(Result.failure(error))
                    return@addSnapshotListener
                }
                val messages = snapshot?.documents?.mapNotNull { d ->
                    val sender = d.getString("senderId") ?: return@mapNotNull null
                    val text = d.getString("text") ?: return@mapNotNull null
                    ChatMessage(
                        id = d.id,
                        senderId = sender,
                        text = text,
                        // ESTIMATE lets a message that is still pending show a sensible time.
                        createdAtMillis = d.getTimestamp("createdAt", ServerTimestampBehavior.ESTIMATE)
                            ?.toDate()?.time ?: System.currentTimeMillis(),
                        isMine = sender == myUid,
                        isPending = d.metadata.hasPendingWrites()
                    )
                }.orEmpty()
                onResult(Result.success(ListSnapshot(messages, snapshot?.metadata?.isFromCache ?: false)))
            }

    /**
     * Writes the message and updates the conversation summary in ONE batch, so they
     * succeed or fail together. Works offline: the batch is queued and sent later.
     * onResult fires only when the server answers (success or rejection).
     */
    fun sendMessage(
        conversationId: String,
        userId: String,
        supportId: String,
        senderUid: String,
        senderName: String,
        recipientUid: String,
        text: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        val cleaned = text.trim()
        val conversationRef = conversations.document(conversationId)
        val messageRef = conversationRef.collection("messages").document()

        val summary = hashMapOf<String, Any>(
            "participants" to listOf(userId, supportId),
            "userId" to userId,
            "supportId" to supportId,
            "lastMessage" to previewOf(cleaned),
            "lastMessageAt" to FieldValue.serverTimestamp(),
            "lastSenderId" to senderUid,
            "unreadCounts" to mapOf(recipientUid to FieldValue.increment(1))
        )
        if (senderName.isNotBlank()) {
            summary["participantNames"] = mapOf(senderUid to senderName)
        }

        val batch = db.batch()
        batch.set(conversationRef, summary, SetOptions.merge())
        batch.set(
            messageRef,
            hashMapOf<String, Any>(
                "senderId" to senderUid,
                "text" to cleaned,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit()
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    // Resets MY unread counter only.
    fun markRead(conversationId: String, uid: String, onResult: (Result<Unit>) -> Unit) {
        conversations.document(conversationId)
            .update("unreadCounts.$uid", 0)
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    // Stores my display name on the conversation so the other person can see it.
    fun publishMyName(
        conversationId: String,
        userId: String,
        supportId: String,
        uid: String,
        name: String
    ) {
        conversations.document(conversationId).set(
            hashMapOf<String, Any>(
                "participants" to listOf(userId, supportId),
                "userId" to userId,
                "supportId" to supportId,
                "participantNames" to mapOf(uid to name)
            ),
            SetOptions.merge()
        )
    }

    private fun DocumentSnapshot.toConversationDoc(): ConversationDoc? {
        val userId = getString("userId") ?: return null
        val supportId = getString("supportId") ?: return null
        val names = (get("participantNames") as? Map<*, *>)
            ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
            ?.toMap().orEmpty()
        val unread = (get("unreadCounts") as? Map<*, *>)
            ?.mapNotNull { (k, v) -> if (k is String && v is Number) k to v.toInt() else null }
            ?.toMap().orEmpty()
        return ConversationDoc(
            id = id,
            userId = userId,
            supportId = supportId,
            participantNames = names,
            lastMessage = getString("lastMessage").orEmpty(),
            lastMessageAtMillis = getTimestamp("lastMessageAt", ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time,
            unreadCounts = unread
        )
    }
}