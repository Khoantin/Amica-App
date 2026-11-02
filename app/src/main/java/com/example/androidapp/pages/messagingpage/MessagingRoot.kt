package com.example.androidapp.pages.messagingpage

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun MessagingRoot(viewModel: MessagingViewModel = viewModel()) {
    val conversations by viewModel.conversations.collectAsState()
    val messages by viewModel.messages.collectAsState()
    var openConversation by remember { mutableStateOf<Conversation?>(null) }

    val current = openConversation
    if (current == null) {
        ConversationListScreen(
            conversations = conversations,
            onConversationClick = { openConversation = it },
            onDelete = { viewModel.deleteConversation(it) },
            onArchive = { viewModel.archiveConversation(it) },
            onUnarchive = { viewModel.unarchiveConversation(it) }
        )
    } else {
        BackHandler { openConversation = null }
        MessageThreadScreen(
            contactName = current.name,
            messages = messages[current.id] ?: emptyList(),
            onBack = { openConversation = null },
            onSend = { viewModel.sendMessage(current.id, it) },
            onShareDocuments = { viewModel.shareDocuments(current.id, it) }
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true)
@Composable
fun MessagingRootPreview() {
    MessagingRoot()
}