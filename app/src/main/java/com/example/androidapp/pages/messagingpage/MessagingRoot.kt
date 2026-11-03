package com.example.androidapp.pages.messagingpage

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun MessagingRoot(
    viewModel: MessagingViewModel = viewModel(),
    onBackClick: () -> Unit = {},
    onQuickExit: () -> Unit = {}
) {
    val inbox = viewModel.inbox
    val openId = viewModel.openConversationId
    val open = inbox.conversations.firstOrNull { it.id == openId }

    // If the connection disappears while a thread is open, return to the inbox.
    LaunchedEffect(openId, open, inbox.isLoading) {
        if (openId != null && open == null && !inbox.isLoading) {
            viewModel.closeConversation()
        }
    }

    if (open == null) {
        BackHandler(onBack = onBackClick)
        ConversationListScreen(
            state = inbox,
            onConversationClick = { viewModel.openConversation(it.id) },
            onBackClick = onBackClick,
            onQuickExit = onQuickExit
        )
    } else {
        BackHandler { viewModel.closeConversation() }
        MessageThreadScreen(
            contactName = open.otherName,
            state = viewModel.thread,
            onBack = { viewModel.closeConversation() },
            onQuickExit = onQuickExit,
            onSend = { viewModel.sendMessage(it) },
            onDismissSendError = { viewModel.clearSendError() }
        )
    }
}