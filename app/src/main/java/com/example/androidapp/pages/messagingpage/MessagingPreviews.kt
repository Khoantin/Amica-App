package com.example.androidapp.pages.messagingpage

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.androidapp.data.ChatAttachment
import com.example.androidapp.data.ChatConversation
import com.example.androidapp.data.ChatMessage
import com.example.androidapp.data.ContactType
import com.example.androidapp.data.ConversationPrefs
import com.example.androidapp.ui.theme.AndroidAppTheme

// Fake data for design previews only. Nothing here is used by the real app.
private val previewNow = System.currentTimeMillis()

private val previewConversations = listOf(
    ChatConversation(
        id = "1", otherUserId = "u1", otherName = "Alex Chen",
        lastMessage = "See you tomorrow!",
        lastMessageAtMillis = previewNow - 5 * 60_000L,
        unreadCount = 2, otherIsSupport = true
    ),
    ChatConversation(
        id = "2", otherUserId = "u2", otherName = "Sam Patel",
        lastMessage = "Thanks for the update",
        lastMessageAtMillis = previewNow - 26 * 3_600_000L,
        unreadCount = 0, otherIsSupport = true
    ),
    ChatConversation(
        id = "3", otherUserId = "u3", otherName = "Jordan Lee",
        lastMessage = "Can you send the document?",
        lastMessageAtMillis = previewNow - 3 * 24 * 3_600_000L,
        unreadCount = 0, otherIsSupport = false
    ),
    ChatConversation(
        id = "4", otherUserId = "u4", otherName = "Taylor Brooks",
        lastMessage = "",
        lastMessageAtMillis = null,
        unreadCount = 120, otherIsSupport = false
    )
)

// Jordan Lee (id 3) is archived.
private val previewPrefs = mapOf("3" to ConversationPrefs(archived = true))

private val previewInbox = com.example.androidapp.pages.messagingpage.InboxUiState(
    isLoading = false,
    conversations = previewConversations,
    prefs = previewPrefs
)

private val previewMessages = listOf(
    ChatMessage(
        id = "m1", senderId = "u1", text = "Hi! Did you get the document?",
        createdAtMillis = previewNow - 60 * 60_000L,
        isMine = false, isPending = false
    ),
    ChatMessage(
        id = "m2", senderId = "me", text = "Yes, thank you. Sending the other one now.",
        createdAtMillis = previewNow - 55 * 60_000L,
        isMine = true, isPending = false
    ),
    ChatMessage(
        id = "m3", senderId = "me", text = "Here it is.",
        createdAtMillis = previewNow - 50 * 60_000L,
        isMine = true, isPending = false,
        attachment = ChatAttachment(
            name = "Care_Plan.pdf",
            path = "message-files/1/Care_Plan.pdf",
            sizeBytes = 248_000L,
            contentType = "application/pdf"
        )
    ),
    ChatMessage(
        id = "m4", senderId = "u1", text = "Perfect. See you tomorrow!",
        createdAtMillis = previewNow - 5 * 60_000L,
        isMine = false, isPending = false
    ),
    ChatMessage(
        id = "m5", senderId = "me", text = "Sounds good.",
        createdAtMillis = previewNow,
        isMine = true, isPending = true
    )
)

private val previewDocuments = listOf(
    SharedDocument("d1", "Medical_Info.pdf", "Identification", "Oct 28", "docs/Medical_Info.pdf"),
    SharedDocument("d2", "Insurance_Card.png", "Financial & Housing", "Oct 15", "docs/Insurance_Card.png")
)

@Preview(name = "Inbox - Chats", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun InboxChatsPreview() {
    AndroidAppTheme(dynamicColor = false) {
        ConversationListScreen(
            state = previewInbox,
            onConversationClick = {}, onNewConversationClick = {}, onBackClick = {},
            onArchive = {}, onUnarchive = {}, onDelete = {}, onDismissActionError = {},
            showArchived = false, onTabChange = {},
            typeFilter = null, onFilterChange = {}
        )
    }
}

@Preview(name = "Inbox - Archived", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun InboxArchivedPreview() {
    AndroidAppTheme(dynamicColor = false) {
        ConversationListScreen(
            state = previewInbox,
            onConversationClick = {}, onNewConversationClick = {}, onBackClick = {},
            onArchive = {}, onUnarchive = {}, onDelete = {}, onDismissActionError = {},
            showArchived = true, onTabChange = {},
            typeFilter = null, onFilterChange = {}
        )
    }
}

@Preview(name = "Inbox - Empty", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun InboxEmptyPreview() {
    AndroidAppTheme(dynamicColor = false) {
        ConversationListScreen(
            state = com.example.androidapp.pages.messagingpage.InboxUiState(isLoading = false),
            onConversationClick = {}, onNewConversationClick = {}, onBackClick = {},
            onArchive = {}, onUnarchive = {}, onDelete = {}, onDismissActionError = {},
            showArchived = false, onTabChange = {},
            typeFilter = null, onFilterChange = {}
        )
    }
}

@Preview(name = "New conversation", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun NewConversationPreview() {
    AndroidAppTheme(dynamicColor = false) {
        NewConversationScreen(
            contacts = previewConversations,
            onBack = {}, onContactSelected = {}
        )
    }
}

@Preview(name = "Chat", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun ChatPreview() {
    AndroidAppTheme(dynamicColor = false) {
        MessageThreadScreen(
            contactName = "Alex Chen",
            state = ThreadUiState(isLoading = false, messages = previewMessages),
            documents = previewDocuments,
            onBack = {}, onQuickExit = {},
            onSend = { _, _, _ -> },
            onOpenAttachment = { _, _ -> },
            onDismissSendError = {}
        )
    }
}
