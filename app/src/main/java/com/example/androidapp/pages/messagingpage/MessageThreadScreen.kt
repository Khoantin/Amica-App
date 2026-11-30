package com.example.androidapp.pages.messagingpage

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.androidapp.data.ChatAttachment
import com.example.androidapp.data.ChatMessage
import com.example.androidapp.data.MAX_MESSAGE_LENGTH
import com.example.androidapp.data.PendingAttachment
import com.example.androidapp.data.attachmentError
import com.example.androidapp.data.pendingLabel
import com.example.androidapp.data.canSend
import com.example.androidapp.data.formatFileSize
import com.example.androidapp.data.formatMessageTime
import com.example.androidapp.security.LocalPrivacyExternalInteraction
import com.example.androidapp.utils.pendingAttachmentFromSavedDocument
import com.example.androidapp.utils.readPendingAttachment
import java.io.File

// A document saved on the Documents page that can be attached to a message.
data class SharedDocument(
    val id: String,
    val name: String,
    val category: String,
    val uploadedDate: String,
    val storagePath: String
)

@Composable
fun MessageThreadScreen(
    contactName: String,
    state: ThreadUiState,
    documents: List<SharedDocument>,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
    onSend: (String, PendingAttachment?, () -> Unit) -> Unit,
    onOpenAttachment: (ChatAttachment, (File, String) -> Unit) -> Unit,
    onDismissSendError: () -> Unit
) {
    val context = LocalContext.current
    val externalInteraction = LocalPrivacyExternalInteraction.current

    var draft by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<PendingAttachment?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }
    var attachMenuOpen by remember { mutableStateOf(false) }
    var showDocumentPicker by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.size - 1)
        }
    }

    // Opened files are only kept while this screen is showing.
    DisposableEffect(Unit) {
        onDispose { File(context.cacheDir, "message_files").deleteRecursively() }
    }

    // The system picker and the viewer leave the app. Tell the privacy guard,
    // exactly like the Notes and Documents screens do, so it doesn't quick-exit.
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        externalInteraction(false)
        if (uri != null) {
            val picked = readPendingAttachment(context, uri)
            val problem = attachmentError(picked)
            if (problem != null) {
                localError = problem
            } else {
                localError = null
                pending = picked
            }
        }
    }

    val viewer = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { externalInteraction(false) }

    fun launchPicker() {
        externalInteraction(true)
        try {
            picker.launch("*/*")
        } catch (_: Exception) {
            externalInteraction(false)
            localError = "Unable to open the file picker. Please try again."
        }
    }

    fun openFile(file: File, mimeType: String) {
        try {
            val uri = FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            externalInteraction(true)
            viewer.launch(intent)
        } catch (_: Exception) {
            externalInteraction(false)
            localError = "No app available to open this file."
        }
    }

    val shownError = state.sendError ?: localError

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Amica.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(bottom = 8.dp)
    ) {
        // Header: back, avatar, name
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text(
                    text = "←",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = Amica.Teal
                )
            }
            ContactAvatar(contactName)
            Spacer(Modifier.width(12.dp))
            Text(
                text = contactName,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Amica.Teal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(color = Amica.CardBorder)

        if (state.isOffline) {
            Box(Modifier.padding(horizontal = 24.dp, vertical = 6.dp)) { OfflineBanner() }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.isLoading -> CircularProgressIndicator(
                    color = Amica.Teal,
                    modifier = Modifier.align(Alignment.Center)
                )

                state.errorMessage != null -> Text(
                    text = state.errorMessage,
                    color = Amica.Error,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )

                state.messages.isEmpty() -> Box(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                ) {
                    InfoCard(
                        title = "No messages yet",
                        body = "Say hello to $contactName."
                    )
                }

                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    items(state.messages, key = { it.id }) { message ->
                        MessageBubble(
                            message = message,
                            otherName = contactName,
                            isOpening = message.attachment?.path == state.openingPath,
                            onOpenAttachment = { attachment ->
                                localError = null
                                onOpenAttachment(attachment) { file, mime -> openFile(file, mime) }
                            }
                        )
                    }
                }
            }
        }

        shownError?.let { error ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = error,
                    color = Amica.Error,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    localError = null
                    onDismissSendError()
                }) { Text("Dismiss", color = Amica.Teal) }
            }
        }

        // The file waiting to be sent.
        pending?.let { file ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Amica.Card,
                border = BorderStroke(1.dp, Amica.Orange),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.isUploading) "Uploading ${file.name}…"
                        else "📎 ${file.name} (${formatFileSize(file.sizeBytes)})",
                        fontSize = 14.sp,
                        color = Amica.TextMain,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        enabled = !state.isUploading,
                        onClick = { pending = null }
                    ) { Text("Remove", color = Amica.Orange) }
                }
            }
        }

        // Message bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box {
                IconButton(
                    enabled = !state.isUploading,
                    onClick = { attachMenuOpen = true },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Amica.Peach,
                        contentColor = Amica.Orange
                    )
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = "Attach a file")
                }
                DropdownMenu(
                    expanded = attachMenuOpen,
                    onDismissRequest = { attachMenuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("From My Documents") },
                        onClick = {
                            attachMenuOpen = false
                            showDocumentPicker = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("From this device") },
                        onClick = {
                            attachMenuOpen = false
                            launchPicker()
                        }
                    )
                }
            }
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(MAX_MESSAGE_LENGTH) },
                placeholder = { Text("Message", color = Amica.TextSoft) },
                shape = RoundedCornerShape(24.dp),
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Amica.Card,
                    unfocusedContainerColor = Amica.Card,
                    focusedBorderColor = Amica.Orange,
                    unfocusedBorderColor = Amica.Orange.copy(alpha = 0.6f),
                    focusedTextColor = Amica.TextMain,
                    unfocusedTextColor = Amica.TextMain,
                    cursorColor = Amica.Orange
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                enabled = canSend(draft, pending != null) && !state.isUploading,
                onClick = {
                    onSend(draft, pending) {
                        draft = ""
                        pending = null
                    }
                },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = Amica.Teal,
                    contentColor = Color.White,
                    disabledContainerColor = Amica.Teal.copy(alpha = 0.35f),
                    disabledContentColor = Color.White
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message")
            }
        }
    }

    if (showDocumentPicker) {
        AlertDialog(
            onDismissRequest = { showDocumentPicker = false },
            containerColor = Amica.Background,
            title = {
                Text("Share a document", color = Amica.Teal, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    InfoCard(
                        title = "Only share with people you trust",
                        body = "Documents may contain sensitive information. " +
                                "$contactName will be able to open it."
                    )
                    if (documents.isEmpty()) {
                        Text(
                            "You haven't saved any documents yet. Add them on the Documents page.",
                            color = Amica.TextSoft
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(documents, key = { it.id }) { document ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = Amica.Card),
                                    border = BorderStroke(1.dp, Amica.CardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showDocumentPicker = false
                                            val picked = pendingAttachmentFromSavedDocument(
                                                context, document.name, document.storagePath
                                            )
                                            val problem = picked?.let { attachmentError(it) }
                                                ?: if (picked == null) {
                                                    "That document is no longer on this device."
                                                } else null
                                            if (problem != null) {
                                                localError = problem
                                            } else {
                                                localError = null
                                                pending = picked
                                            }
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            "📄 ${document.name}",
                                            fontWeight = FontWeight.SemiBold,
                                            color = Amica.TextMain
                                        )
                                        Text(
                                            "${document.category} · ${document.uploadedDate}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Amica.TextSoft
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showDocumentPicker = false }) {
                    Text("Cancel", color = Amica.Teal)
                }
            }
        )
    }
}

@Composable
fun MessageBubble(
    message: ChatMessage,
    otherName: String,
    isOpening: Boolean = false,
    onOpenAttachment: (ChatAttachment) -> Unit = {}
) {
    val mine = message.isMine
    val textColor = if (mine) Color.White else Amica.TextMain
    val softColor = if (mine) Color.White.copy(alpha = 0.75f) else Amica.TextSoft

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp, topEnd = 18.dp,
                bottomStart = if (mine) 18.dp else 4.dp,
                bottomEnd = if (mine) 4.dp else 18.dp
            ),
            color = if (mine) Amica.Teal else Amica.Card,
            border = if (mine) null else BorderStroke(1.dp, Amica.CardBorder),
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (message.text.isNotBlank()) {
                    Text(text = message.text, color = textColor)
                }

                message.attachment?.let { attachment ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (mine) Color.White.copy(alpha = 0.15f) else Amica.Peach
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = "📎 ${attachment.name}",
                                    fontWeight = FontWeight.SemiBold,
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatFileSize(attachment.sizeBytes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = softColor
                                )
                            }
                            // A file that is still being written can't be opened by the other side yet.
                            if (!message.isPending) {
                                TextButton(
                                    enabled = !isOpening,
                                    onClick = { onOpenAttachment(attachment) }
                                ) {
                                    Text(
                                        text = if (isOpening) "Opening…" else "Open",
                                        color = if (mine) Color.White else Amica.Orange,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                val waiting = pendingLabel(message)
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (waiting != null) {
                        Icon(
                            Icons.Outlined.Schedule, contentDescription = null, tint = softColor,
                            modifier = Modifier.size(12.dp).padding(end = 2.dp)
                        )
                    }
                    Text(
                        // Back to the time once the server has it.
                        text = waiting ?: formatMessageTime(message.createdAtMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = softColor
                    )
                }
            }
        }
    }
}