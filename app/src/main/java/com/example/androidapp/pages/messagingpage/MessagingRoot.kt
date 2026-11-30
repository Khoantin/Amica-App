package com.example.androidapp.pages.messagingpage

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.androidapp.data.ContactType
import com.example.androidapp.data.visibleMessages
import com.example.androidapp.repository.SettingsRepository
import com.example.androidapp.utils.NoteTimestamp
import com.google.firebase.auth.FirebaseAuth

@Composable
fun MessagingRoot(
    viewModel: MessagingViewModel = viewModel(),
    onBackClick: () -> Unit = {},
    onQuickExit: () -> Unit = {}
) {
    val context = LocalContext.current
    val inbox = viewModel.inbox
    val openId = viewModel.openConversationId
    val open = inbox.conversations.firstOrNull { it.id == openId }

    // Kept while a thread is open, so Back returns to the same tab and filter.
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var typeFilter by rememberSaveable { mutableStateOf<ContactType?>(null) }
    var showNewConversation by rememberSaveable { mutableStateOf(false) }

    // Documents saved on this device for the signed-in account.
    var documents by remember { mutableStateOf<List<SharedDocument>>(emptyList()) }
    LaunchedEffect(Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        documents = runCatching {
            SettingsRepository(context).getUploadedDocuments()
                .filter { it.ownerUid.isBlank() || it.ownerUid == uid }
                .filter { it.storagePath.isNotBlank() }
                .map { doc ->
                    SharedDocument(
                        id = doc.id,
                        name = doc.name,
                        category = doc.type,
                        uploadedDate = NoteTimestamp.format(doc.uploadedAt),
                        storagePath = doc.storagePath
                    )
                }
        }.getOrDefault(emptyList())
    }

    // If the connection disappears while a thread is open, return to the inbox.
    LaunchedEffect(openId, open, inbox.isLoading) {
        if (openId != null && open == null && !inbox.isLoading) {
            viewModel.closeConversation()
        }
    }

    when {
        open != null -> {
            BackHandler { viewModel.closeConversation() }
            val thread = viewModel.thread
            MessageThreadScreen(
                contactName = open.otherName,
                // Messages I deleted stay hidden on this account only.
                state = thread.copy(
                    messages = visibleMessages(
                        thread.messages, inbox.prefs[open.id]?.clearedAtMillis
                    )
                ),
                documents = documents,
                onBack = { viewModel.closeConversation() },
                onQuickExit = onQuickExit,
                onSend = { text, attachment, onAccepted ->
                    viewModel.sendMessage(text, attachment, onAccepted)
                },
                onOpenAttachment = { attachment, onReady ->
                    viewModel.openAttachment(attachment, context.cacheDir, onReady)
                },
                onDismissSendError = { viewModel.clearSendError() }
            )
        }

        showNewConversation -> {
            BackHandler { showNewConversation = false }
            NewConversationScreen(
                contacts = inbox.conversations,
                onBack = { showNewConversation = false },
                onContactSelected = { contact ->
                    showNewConversation = false
                    showArchived = false
                    if (inbox.prefs[contact.id]?.archived == true) {
                        viewModel.unarchiveConversation(contact.id)
                    }
                    viewModel.openConversation(contact.id)
                }
            )
        }

        else -> {
            BackHandler(onBack = onBackClick)
            ConversationListScreen(
                state = inbox,
                onConversationClick = { viewModel.openConversation(it.id) },
                onNewConversationClick = { showNewConversation = true },
                onBackClick = onBackClick,
                onArchive = { viewModel.archiveConversation(it.id) },
                onUnarchive = { viewModel.unarchiveConversation(it.id) },
                onDelete = { viewModel.deleteConversationForMe(it.id) },
                onDismissActionError = { viewModel.clearActionError() },
                showArchived = showArchived,
                onTabChange = { showArchived = it },
                typeFilter = typeFilter,
                onFilterChange = { typeFilter = it }
            )
        }
    }
}
