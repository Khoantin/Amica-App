package com.example.androidapp.pages.messagingpage

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Message(
    val id: Int,
    val text: String,
    val isMine: Boolean,
    val attachmentName: String? = null
)

val sampleMessages = mapOf(
    1 to listOf(
        Message(1, "Hey, did you get the document?", false),
        Message(2, "Yes, thanks!", true),
        Message(3, "See you tomorrow!", false)
    ),
    2 to listOf(Message(1, "Thanks for the update", false)),
    3 to listOf(Message(1, "Can you send the document?", false))
)

class MessagingViewModel : ViewModel() {

    private val _conversations = MutableStateFlow(sampleConversations)
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _messages = MutableStateFlow(sampleMessages)
    val messages: StateFlow<Map<Int, List<Message>>> = _messages.asStateFlow()

    fun deleteConversation(conversation: Conversation) {
        _conversations.value = _conversations.value.filter { it.id != conversation.id }
        _messages.value = _messages.value - conversation.id
    }

    fun startConversation(contact: Contact): Conversation {
        val existing = _conversations.value.find { it.id == contact.id }
        if (existing != null) {
            if (existing.isArchived) unarchiveConversation(existing)
            return existing.copy(isArchived = false)
        }
        val created = Conversation(
            id = contact.id,
            name = contact.name,
            lastMessage = "No messages yet",
            time = "Now",
            contactType = contact.contactType
        )
        _conversations.value = listOf(created) + _conversations.value
        return created
    }

    fun archiveConversation(conversation: Conversation) {
        _conversations.value = _conversations.value.map {
            if (it.id == conversation.id) it.copy(isArchived = true) else it
        }
    }

    fun unarchiveConversation(conversation: Conversation) {
        _conversations.value = _conversations.value.map {
            if (it.id == conversation.id) it.copy(isArchived = false) else it
        }
    }

    fun sendMessage(conversationId: Int, text: String) {
        if (text.isBlank()) return
        val trimmed = text.trim()
        val current = _messages.value[conversationId] ?: emptyList()
        val newMessage = Message(id = current.size + 1, text = trimmed, isMine = true)
        _messages.value = _messages.value + (conversationId to (current + newMessage))

        val updated = _conversations.value
            .find { it.id == conversationId }
            ?.copy(lastMessage = "You: $trimmed", time = "Now")

        if (updated != null) {
            _conversations.value = listOf(updated) + _conversations.value.filter { it.id != conversationId }
        }
    }

    fun shareDocuments(conversationId: Int, documents: List<SharedDocument>) {
        if (documents.isEmpty()) return
        val current = _messages.value[conversationId] ?: emptyList()
        val newMessages = documents.mapIndexed { index, doc ->
            Message(id = current.size + 1 + index, text = doc.name, isMine = true, attachmentName = doc.name)
        }
        _messages.value = _messages.value + (conversationId to (current + newMessages))

        val preview = if (documents.size == 1) "You shared ${documents[0].name}"
        else "You shared ${documents.size} documents"
        val updated = _conversations.value
            .find { it.id == conversationId }
            ?.copy(lastMessage = preview, time = "Now")
        if (updated != null) {
            _conversations.value = listOf(updated) + _conversations.value.filter { it.id != conversationId }
        }
    }
}
