package com.example.androidapp.data

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

const val MAX_MESSAGE_LENGTH = 2000

// What the inbox shows for one approved connection.
data class ChatConversation(
    val id: String,               // same as the supportLinks document id
    val otherUserId: String,
    val otherName: String,
    val lastMessage: String,
    val lastMessageAtMillis: Long?,
    val unreadCount: Int
)

data class ChatMessage(
    val id: String,
    val senderId: String,
    val text: String,
    val createdAtMillis: Long,
    val isMine: Boolean,
    val isPending: Boolean        // true until the server has confirmed the write
)

// Raw conversations/{id} document, without Firebase types so it can be unit tested.
data class ConversationDoc(
    val id: String,
    val userId: String,
    val supportId: String,
    val participantNames: Map<String, String>,
    val lastMessage: String,
    val lastMessageAtMillis: Long?,
    val unreadCounts: Map<String, Int>
)

data class ListSnapshot<T>(
    val items: List<T>,
    val fromCache: Boolean
)

/**
 * One inbox row per ACCEPTED support link, merged with its conversation document
 * (if any). The link is the source of truth for who may talk to whom.
 */
fun buildInbox(
    myUid: String,
    links: List<SupportLink>,
    docs: List<ConversationDoc>
): List<ChatConversation> {
    val docById = docs.associateBy { it.id }
    return links
        .filter { it.status == "accepted" && (it.userId == myUid || it.supportId == myUid) }
        .distinctBy { it.id }
        .map { link ->
            val iAmUser = link.userId == myUid
            val otherId = if (iAmUser) link.supportId else link.userId
            val doc = docById[link.id]
            ChatConversation(
                id = link.id,
                otherUserId = otherId,
                otherName = doc?.participantNames?.get(otherId)?.takeIf { it.isNotBlank() }
                    ?: if (iAmUser) "Support contact" else "User",
                lastMessage = doc?.lastMessage.orEmpty(),
                lastMessageAtMillis = doc?.lastMessageAtMillis,
                unreadCount = doc?.unreadCounts?.get(myUid) ?: 0
            )
        }
        .sortedWith(
            compareByDescending<ChatConversation> { it.lastMessageAtMillis ?: Long.MIN_VALUE }
                .thenBy { it.otherName.lowercase() }
        )
}

fun previewOf(text: String): String =
    text.trim().replace(Regex("\\s+"), " ").take(100)

fun isValidMessage(text: String): Boolean {
    val trimmed = text.trim()
    return trimmed.isNotEmpty() && trimmed.length <= MAX_MESSAGE_LENGTH
}

fun formatUnread(count: Int): String = if (count > 99) "99+" else count.toString()

fun formatMessageTime(
    millis: Long,
    nowMillis: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault()
): String {
    val moment = Instant.ofEpochMilli(millis).atZone(zone)
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val pattern = if (moment.toLocalDate() == today) "h:mm a" else "MMM d, h:mm a"
    return moment.format(DateTimeFormatter.ofPattern(pattern, locale))
}