package com.example.androidapp.pages.messagingpage

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageThreadScreen(
    contactName: String,
    messages: List<Message>,
    documents: List<SharedDocument> = sampleDocuments,
    onBack: () -> Unit = {},
    onSend: (String) -> Unit = {},
    onShareDocuments: (List<SharedDocument>) -> Unit = {}
) {
    var draft by remember { mutableStateOf("") }
    var showShareSheet by remember { mutableStateOf(false) }
    var pendingShare by remember { mutableStateOf<List<SharedDocument>?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(contactName) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showShareSheet = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Share document")
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Message") },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    val text = draft
                    draft = ""
                    onSend(text)
                }) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(messages, key = { it.id }) { message -> MessageBubble(message) }
        }
    }

    if (showShareSheet) {
        DocumentShareSheet(
            documents = documents,
            contactName = contactName,
            onDismiss = { showShareSheet = false },
            onShare = { selected ->
                pendingShare = selected
                showShareSheet = false
            }
        )
    }

    pendingShare?.let { selected ->
        AlertDialog(
            onDismissRequest = { pendingShare = null },
            title = {
                Text("Share ${selected.size} document${if (selected.size == 1) "" else "s"}?")
            },
            text = {
                Column {
                    Text("These will be shared with $contactName:")
                    Spacer(Modifier.height(8.dp))
                    selected.forEach { Text("• ${it.name}") }
                    Spacer(Modifier.height(8.dp))
                    Text("Only share with people you trust. They may contain sensitive information.")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onShareDocuments(selected)
                    pendingShare = null
                }) { Text("Share") }
            },
            dismissButton = {
                TextButton(onClick = { pendingShare = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun MessageBubble(message: Message) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = if (message.isMine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (message.isMine) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceVariant
        ) {
            Text(
                text = if (message.attachmentName != null) "📄 ${message.attachmentName}" else message.text,
                modifier = Modifier.padding(12.dp),
                color = if (message.isMine) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun MessageThreadPreview() {
    MessageThreadScreen(contactName = "Alex Chen", messages = sampleMessages[1]!!)
}