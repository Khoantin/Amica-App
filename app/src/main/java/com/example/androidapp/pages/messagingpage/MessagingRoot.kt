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
    var selectedFilter by remember { mutableStateOf<ContactType?>(null) }
    var showNewConversation by remember { mutableStateOf(false) }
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
    when {
        current != null -> {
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
        showNewConversation -> {
            BackHandler { showNewConversation = false }
            NewConversationScreen(
                onBack = { showNewConversation = false },
                onContactSelected = { contact ->
                    archivedTabSelected = false
                    openConversation = viewModel.startConversation(contact)
                    showNewConversation = false
                }
            )
        }
        else -> {
            ConversationListScreen(
                conversations = conversations,
                onConversationClick = { openConversation = it },
                onNewConversationClick = { showNewConversation = true },
                onDelete = { viewModel.deleteConversation(it) },
                onArchive = { viewModel.archiveConversation(it) },
                onUnarchive = { viewModel.unarchiveConversation(it) },
                startOnArchived = archivedTabSelected,
                onTabChange = { archivedTabSelected = it },
                startFilter = selectedFilter,
                onFilterChange = { selectedFilter = it }
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true)
@Composable
fun MessagingRootPreview() {
    MessagingRoot()
}