package com.example.androidapp.pages.messagingpage

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.androidapp.repository.SettingsRepository
import com.example.androidapp.utils.NoteTimestamp

@Composable
fun MessagingRoot(viewModel: MessagingViewModel = viewModel()) {
    val context = LocalContext.current
    val conversations by viewModel.conversations.collectAsState()
    val messages by viewModel.messages.collectAsState()
    var openConversation by remember { mutableStateOf<Conversation?>(null) }
    var archivedTabSelected by remember { mutableStateOf(false) }
    var documents by remember { mutableStateOf<List<SharedDocument>>(emptyList()) }

    LaunchedEffect(Unit) {
        documents = runCatching {
            SettingsRepository(context).getUploadedDocuments().map { doc ->
                SharedDocument(
                    id = doc.id,
                    name = doc.name,
                    category = doc.type,
                    uploadedDate = NoteTimestamp.format(doc.uploadedAt)
                )
            }
        }.getOrDefault(emptyList())
    }

    val current = openConversation
    if (current == null) {
        ConversationListScreen(
            conversations = conversations,
            onConversationClick = { openConversation = it },
            onDelete = { viewModel.deleteConversation(it) },
            onArchive = { viewModel.archiveConversation(it) },
            onUnarchive = { viewModel.unarchiveConversation(it) },
            startOnArchived = archivedTabSelected,
            onTabChange = { archivedTabSelected = it }
        )
    } else {
        BackHandler { openConversation = null }
        MessageThreadScreen(
            contactName = current.name,
            messages = messages[current.id] ?: emptyList(),
            documents = documents,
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