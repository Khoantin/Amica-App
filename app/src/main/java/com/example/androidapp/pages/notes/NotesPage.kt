package com.example.androidapp.pages.notes

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.androidapp.security.LocalPrivacyExternalInteraction
import com.example.androidapp.security.PrivacyDialogFocus
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.ui.components.AmicaAlertDialog
import com.example.androidapp.ui.components.AmicaErrorText
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaSectionTitle
import com.example.androidapp.ui.components.AmicaSubtitle
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaCoralDark
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme
import com.example.androidapp.utils.NoteTimestamp
import java.io.File
import java.text.DateFormat
import java.util.Date

// ---------------------------------------------------------
// NAVIGATION
// ---------------------------------------------------------

private enum class NotesDestination {
    LIST,
    EDITOR,
    DETAILS
}

@Composable
fun NotesPage(
    viewModel: NotesViewModel,
    onBackClick: () -> Unit = {}
) {
    var destination by remember {
        mutableStateOf(NotesDestination.LIST)
    }

    var editorReturn by remember {
        mutableStateOf(NotesDestination.LIST)
    }

    var selectedNoteId by remember {
        mutableStateOf<Long?>(null)
    }

    var editingExisting by remember {
        mutableStateOf(false)
    }

    var showDiscardDialog by remember {
        mutableStateOf(false)
    }
    var noteToDelete by remember {
        mutableStateOf<NoteEntry?>(null)
    }

    val context = LocalContext.current
    val onExternalInteractionChanged = LocalPrivacyExternalInteraction.current

    LaunchedEffect(Unit) {
        viewModel.initContext(context)
    }

    val attachmentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        onExternalInteractionChanged(false)
        viewModel.addAttachments(
            uris.map { attachmentFromUri(context, it) }
        )
    }

    val back: () -> Unit = {
        when (destination) {
            NotesDestination.LIST -> onBackClick()

            NotesDestination.EDITOR -> {
                if (viewModel.hasUnsavedChanges) {
                    showDiscardDialog = true
                } else {
                    viewModel.discardDraft()
                    destination = editorReturn
                }
            }

            NotesDestination.DETAILS -> {
                destination = NotesDestination.LIST
            }
        }
    }

    BackHandler(onBack = back)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        when (destination) {
            NotesDestination.LIST -> {
                NotesListScreen(
                    notes = viewModel.notes,
                    searchQuery = viewModel.searchQuery,
                    onSearchChange = viewModel::updateSearch,
                    onBackClick = back,
                    onNewNoteClick = {
                        editorReturn = NotesDestination.LIST
                        editingExisting = false
                        viewModel.startNewNote()
                        destination = NotesDestination.EDITOR
                    },
                    onDocumentChecklistClick = {
                        editorReturn = NotesDestination.LIST
                        editingExisting = viewModel.notes.any { it.title.contains("Document Checklist", ignoreCase = true) }
                        viewModel.startDocumentChecklist()
                        destination = NotesDestination.EDITOR
                    },
                    onSafetyPlanClick = {
                        editorReturn = NotesDestination.LIST
                        editingExisting = viewModel.notes.any { it.title.contains("Safety Plan", ignoreCase = true) }
                        viewModel.startSafetyPlan()
                        destination = NotesDestination.EDITOR
                    },
                    onNoteClick = { note ->
                        selectedNoteId = note.id
                        destination = NotesDestination.DETAILS
                    },
                    onEditClick = { note ->
                        selectedNoteId = note.id
                        editorReturn = NotesDestination.LIST
                        editingExisting = true
                        viewModel.startEditing(note)
                        destination = NotesDestination.EDITOR
                    },
                    onDeleteClick = { note ->
                        noteToDelete = note
                    }
                )
            }

            NotesDestination.EDITOR -> {
                NoteEditorScreen(
                    title = viewModel.draftTitle,
                    content = viewModel.draftContent,
                    attachments = viewModel.draftAttachments,
                    errorMessage = viewModel.editorError,
                    onTitleChange = viewModel::updateTitle,
                    onContentChange = viewModel::updateContent,
                    onRemoveAttachment = viewModel::removeAttachment,
                    onAddAttachmentsClick = {
                        onExternalInteractionChanged(true)
                        try {
                            attachmentPicker.launch("*/*")
                        } catch (exception: RuntimeException) {
                            onExternalInteractionChanged(false)
                            Toast.makeText(
                                context,
                                "Unable to open the attachment picker. Please try again.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onBackClick = back,
                    onSaveClick = {
                        viewModel.saveDraft(context) { success ->
                            if (success) {
                                destination = editorReturn
                            }
                        }
                    },
                    isEditing = editingExisting
                )
            }

            NotesDestination.DETAILS -> {
                val note = selectedNoteId?.let(viewModel::findNote)

                NoteDetailsScreen(
                    note = note,
                    onBackClick = back,
                    onChecklistToggle = { lineIndex ->
                        selectedNoteId?.let { id ->
                            viewModel.toggleNoteChecklistItem(id, lineIndex)
                        }
                    },
                    onEditClick = {
                        if (note != null) {
                            editorReturn = NotesDestination.DETAILS
                            editingExisting = true
                            viewModel.startEditing(note)
                            destination = NotesDestination.EDITOR
                        }
                    },
                    onDeleteClick = {
                        if (note != null) noteToDelete = note
                    }
                )
            }
        }
    }

    if (showDiscardDialog) {
        DiscardChangesDialog(
            onKeepEditing = {
                showDiscardDialog = false
            },
            onDiscard = {
                viewModel.discardDraft()
                showDiscardDialog = false
                destination = editorReturn
            }
        )
    }


    noteToDelete?.let { note ->
        AmicaAlertDialog(
            modifier = Modifier.trackPrivacyInteraction(),
            onDismissRequest = {
                noteToDelete = null
            },
            title = {
                Text("Delete note?")
            },
            text = {
                PrivacyDialogFocus()
                Text(
                    "Are you sure you want to delete " +
                            "\"${note.title}\"? This cannot be undone."
                )
            },
            confirmButton = {
                AmicaTextButton(
                    onClick = {
                        viewModel.deleteNote(note.id)
                        selectedNoteId = null
                        noteToDelete = null
                        destination = NotesDestination.LIST
                    },
                    contentColor = AmicaCoralDark
                ) {
                    Text(
                        "Delete"
                    )
                }
            },
            dismissButton = {
                AmicaTextButton(
                    onClick = {
                        noteToDelete = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

}

// ---------------------------------------------------------
// NOTES LIST SCREEN
// ---------------------------------------------------------

@Composable
fun NotesListScreen(
    notes: List<NoteEntry>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onBackClick: () -> Unit,
    onNewNoteClick: () -> Unit,
    onDocumentChecklistClick: () -> Unit = {},
    onSafetyPlanClick: () -> Unit = {},
    onNoteClick: (NoteEntry) -> Unit,
    onEditClick: (NoteEntry) -> Unit,
    onDeleteClick: (NoteEntry) -> Unit = {}
) {
    val query = searchQuery.trim()

    val visibleNotes = notes.filter { note ->
        note.title.contains(query, ignoreCase = true) ||
                note.content.contains(query, ignoreCase = true)
    }.sortedByDescending { it.updatedAt }

    NotesScreenLayout(
        title = "Notes",
        subtitle = "Keep plans, lists and records in one place.",
        onBackClick = onBackClick
    ) {
        NotesSearchField(
            value = searchQuery,
            onValueChange = onSearchChange
        )

        NotesPrimaryButton(
            text = "+ New note",
            onClick = onNewNoteClick
        )

        AmicaSectionTitle("Start from a template")

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TemplateCard(
                title = "Safety plan",
                hint = "Steps and contacts",
                icon = Icons.Outlined.Shield,
                onClick = onSafetyPlanClick,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            TemplateCard(
                title = "Document checklist",
                hint = "IDs and papers",
                icon = Icons.Outlined.Checklist,
                onClick = onDocumentChecklistClick,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        AmicaSectionTitle("Your notes · ${visibleNotes.size}")

        if (visibleNotes.isEmpty()) {
            NotesEmptyState(
                title = if (query.isNotEmpty()) {
                    "No matching notes"
                } else {
                    "No notes yet"
                },
                message = if (query.isNotEmpty()) {
                    "Try searching with a different keyword."
                } else {
                    "Create your first note to get started."
                },
                icon = if (query.isNotEmpty()) {
                    Icons.Outlined.SearchOff
                } else {
                    Icons.Outlined.EditNote
                }
            )
        }

        visibleNotes.forEach { note ->
            key(note.id) {
                NoteCard(
                    note = note,
                    onOpenClick = { onNoteClick(note) },
                    onEditClick = { onEditClick(note) },
                    onDeleteClick = { onDeleteClick(note) }
                )
            }
        }
    }
}

// ---------------------------------------------------------
// NOTE CARD
// ---------------------------------------------------------

@Composable
private fun NoteCard(
    note: NoteEntry,
    onOpenClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var expanded by remember {
        mutableStateOf(false)
    }

    val checklist = NoteChecklist.items(note.content)
    val preview = NoteChecklist.preview(note.content)

    NotesCard(onClick = onOpenClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = note.title,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = AmicaText.Section
            )

            Box {
                IconButton(
                    onClick = { expanded = true }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "More options for ${note.title}",
                        tint = AmicaTeal
                    )
                }

                DropdownMenu(
                    modifier = Modifier.trackPrivacyInteraction(),
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    PrivacyDialogFocus()
                    DropdownMenuItem(
                        text = { Text("Read Note") },
                        onClick = {
                            expanded = false
                            onOpenClick()
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("Edit Note") },
                        onClick = {
                            expanded = false
                            onEditClick()
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Text(
                                "Delete Note",
                                color = AmicaBurntOrange
                            )
                        },
                        onClick = {
                            expanded = false
                            onDeleteClick()
                        }
                    )
                }
            }
        }

        if (preview.isNotEmpty()) {
            Text(
                text = preview,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = AmicaText.Subtitle
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (checklist.isNotEmpty()) {
                ChecklistProgressChip(
                    done = checklist.count { it.done },
                    total = checklist.size
                )
            }

            if (note.attachments.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "${note.attachments.size} attachment(s)"
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AttachFile,
                        contentDescription = null,
                        tint = AmicaMutedInk,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("${note.attachments.size}", style = AmicaText.Caption)
                }
            }

            Text(
                text = formatDate(note.updatedAt),
                style = AmicaText.Caption,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        contentDescription = "Updated ${formatDate(note.updatedAt)}"
                    }
            )
        }
    }
}

// ---------------------------------------------------------
// NOTE EDITOR SCREEN
// ---------------------------------------------------------

@Composable
fun NoteEditorScreen(
    title: String,
    content: String,
    attachments: List<NoteAttachment>,
    errorMessage: String?,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onAddAttachmentsClick: () -> Unit,
    onBackClick: () -> Unit,
    onSaveClick: () -> Unit,
    isEditing: Boolean
) {
    var selectedAttachment by remember {
        mutableStateOf<NoteAttachment?>(null)
    }

    AmicaScreen(
        scrollable = false,
        bottomClearance = 0.dp
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AmicaTopBar(
                title = if (isEditing) "Edit note" else "New note",
                onBack = onBackClick
            )

            AmicaTextField(
                value = title,
                onValueChange = onTitleChange,
                label = "Title",
                singleLine = true
            )

            AmicaTextField(
                value = content,
                onValueChange = onContentChange,
                label = "Note",
                singleLine = false,
                minLines = 5
            )

            AmicaSecondaryButton(
                text = "+ Add checklist item",
                onClick = {
                    val newItem = if (content.isBlank()) "[ ] " else "\n[ ] "
                    onContentChange(content + newItem)
                }
            )

            ChecklistEditor(
                content = content,
                onContentChange = onContentChange
            )

            AmicaSectionTitle("Attachments (optional)")

            AmicaSecondaryButton(
                text = "+ Add attachment",
                onClick = onAddAttachmentsClick
            )

            if (attachments.isEmpty()) {
                AmicaSubtitle("No attachments added.")
            }

            attachments.forEach { attachment ->
                NoteAttachmentRow(
                    attachment = attachment,
                    onOpen = {
                        selectedAttachment = attachment
                    },
                    onRemove = {
                        onRemoveAttachment(attachment.uri)
                    }
                )
            }

            Spacer(Modifier.height(4.dp))
        }

        if (errorMessage != null) {
            AmicaErrorText(
                text = errorMessage,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        NotesPrimaryButton(
            text = if (isEditing) "Save changes" else "Save note",
            onClick = onSaveClick
        )

        Spacer(Modifier.height(quickExitClearance()))
    }

    selectedAttachment?.let { attachment ->
        AttachmentDetailsDialog(
            attachment = attachment,
            onDismiss = {
                selectedAttachment = null
            }
        )
    }
}

// ---------------------------------------------------------
// NOTE DETAILS SCREEN
// ---------------------------------------------------------

@Composable
fun NoteDetailsScreen(
    note: NoteEntry?,
    onBackClick: () -> Unit,
    onChecklistToggle: (Int) -> Unit = {},
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit = {}
) {
    var selectedAttachment by remember {
        mutableStateOf<NoteAttachment?>(null)
    }

    if (note == null) {
        NotesScreenLayout(
            title = "Note details",
            onBackClick = onBackClick
        ) {
            NotesEmptyState(
                title = "Note unavailable",
                message = "Return to the notes list.",
                icon = Icons.Outlined.EditNote
            )
        }
    } else {
        val body = NoteChecklist.body(note.content)
        val checklist = NoteChecklist.items(note.content)

        NotesScreenLayout(
            title = note.title,
            subtitle = if (note.updatedAt != note.createdAt) {
                "Updated ${formatTimestamp(note.updatedAt)}\n" +
                        "Created ${formatTimestamp(note.createdAt)}"
            } else {
                "Updated ${formatTimestamp(note.updatedAt)}"
            },
            onBackClick = onBackClick
        ) {
            if (body.isNotEmpty()) {
                NotesCard {
                    Text(body, style = AmicaText.Body)
                }
            }

            if (checklist.isNotEmpty()) {
                AmicaSectionTitle(
                    "Checklist · ${checklist.count { it.done }} of ${checklist.size}"
                )

                NotesCard(verticalArrangement = Arrangement.Top) {
                    checklist.forEach { item ->
                        key(item.lineIndex) {
                            ChecklistRow(
                                item = item,
                                onToggle = { onChecklistToggle(item.lineIndex) }
                            )
                        }
                    }
                }
            }

            AmicaSectionTitle("Attachments")

            if (note.attachments.isEmpty()) {
                AmicaSubtitle("No attachments on this note.")
            }

            note.attachments.forEach { attachment ->
                NoteAttachmentRow(
                    attachment = attachment,
                    onOpen = {
                        selectedAttachment = attachment
                    }
                )
            }

            NotesPrimaryButton(
                text = "Edit note",
                onClick = onEditClick
            )

            DeleteNoteButton(onClick = onDeleteClick)
        }
    }

    selectedAttachment?.let { attachment ->
        AttachmentDetailsDialog(
            attachment = attachment,
            onDismiss = {
                selectedAttachment = null
            }
        )
    }
}

// ---------------------------------------------------------
// IMAGE ATTACHMENT HELPER
// ---------------------------------------------------------

private fun isImageAttachment(attachment: NoteAttachment): Boolean {
    val name = attachment.name.lowercase()
    val uri = attachment.uri.lowercase()
    val onlineUrl = (attachment.onlineUrl ?: "").lowercase()

    val extensions = listOf(".png", ".jpg", ".jpeg", ".webp", ".gif", ".bmp", ".heic")
    val hasExt = extensions.any { ext -> name.contains(ext) || uri.contains(ext) || onlineUrl.contains(ext) }

    return hasExt || uri.contains("image") || uri.contains("photo") || name.contains("image") || name.contains("photo") || name.contains("img")
}

// ---------------------------------------------------------
// ATTACHMENT DETAILS DIALOG
// ---------------------------------------------------------

@Composable
private fun AttachmentDetailsDialog(
    attachment: NoteAttachment,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val onExternalInteractionChanged = LocalPrivacyExternalInteraction.current

    val attachmentViewer = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onExternalInteractionChanged(false)
    }

    var error by remember(attachment.uri) {
        mutableStateOf<String?>(null)
    }

    AmicaAlertDialog(
        modifier = Modifier.trackPrivacyInteraction(),
        onDismissRequest = onDismiss,
        title = { Text("Attachment") },
        text = {
            PrivacyDialogFocus()
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(attachment.name)

                if (isImageAttachment(attachment)) {
                    val file = remember(attachment.uri) {
                        try {
                            val parsed = Uri.parse(attachment.uri)
                            if (parsed.scheme == "file") {
                                File(parsed.path ?: "")
                            } else null
                        } catch (_: Exception) {
                            null
                        }
                    }

                    if (file != null && file.exists()) {
                        val bitmap = remember(file.absolutePath) {
                            try {
                                BitmapFactory.decodeFile(file.absolutePath)
                            } catch (_: Exception) {
                                null
                            }
                        }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = attachment.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(240.dp),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            val model = if (!attachment.onlineUrl.isNullOrBlank()) attachment.onlineUrl else Uri.parse(attachment.uri)
                            AsyncImage(
                                model = model,
                                contentDescription = attachment.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(240.dp),
                                contentScale = ContentScale.Fit
                            )
                        }
                    } else {
                        val model = if (!attachment.onlineUrl.isNullOrBlank()) attachment.onlineUrl else Uri.parse(attachment.uri)
                        AsyncImage(
                            model = model,
                            contentDescription = attachment.name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                } else {
                    Text("Open this file with a compatible app.")
                }

                error?.let { message ->
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            AmicaTextButton(
                onClick = {
                    onExternalInteractionChanged(true)
                    error = openAttachment(context, attachment) { intent ->
                        attachmentViewer.launch(intent)
                    }
                    if (error != null) {
                        onExternalInteractionChanged(false)
                    }
                }
            ) {
                Text("Open File")
            }
        },
        dismissButton = {
            AmicaTextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

// ---------------------------------------------------------
// DISCARD CHANGES
// ---------------------------------------------------------

@Composable
private fun DiscardChangesDialog(
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit
) {
    AmicaAlertDialog(
        modifier = Modifier.trackPrivacyInteraction(),
        onDismissRequest = onKeepEditing,
        title = { Text("Discard changes?") },
        text = {
            PrivacyDialogFocus()
            Text("Your unsaved changes will be lost.")
        },
        confirmButton = {
            AmicaTextButton(onClick = onDiscard) {
                Text("Discard")
            }
        },
        dismissButton = {
            AmicaTextButton(onClick = onKeepEditing) {
                Text("Keep editing")
            }
        }
    )
}

// ---------------------------------------------------------
// SHARED TEXT AND BUTTON COMPONENTS
// ---------------------------------------------------------

@Composable
private fun NotesPrimaryButton(
    text: String,
    onClick: () -> Unit
) {
    AmicaPrimaryButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
    ) {
        Text(
            text = text
        )
    }
}

private fun formatDate(value: Long): String {
    return DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(value))
}

private fun formatTimestamp(value: Long): String {
    return NoteTimestamp.format(value)
}

private fun toggleChecklistItemText(content: String, lineIndex: Int): String {
    val lines = content.lines().toMutableList()
    if (lineIndex in lines.indices) {
        val line = lines[lineIndex]
        lines[lineIndex] = when {
            line.startsWith("[ ] ") -> line.replaceFirst("[ ] ", "[x] ")
            line.startsWith("[x] ") || line.startsWith("[X] ") -> line.replaceFirst(Regex("\\[[xX]] "), "[ ] ")
            else -> line
        }
    }
    return lines.joinToString("\n")
}

@Composable
private fun ChecklistEditor(
    content: String,
    onContentChange: (String) -> Unit
) {
    val lines = content.lines()
    val hasChecklist = lines.any { it.startsWith("[ ] ") || it.startsWith("[x] ") || it.startsWith("[X] ") }

    if (hasChecklist) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Interactive Checklist",
                style = AmicaText.CardTitle
            )
            lines.forEachIndexed { index, line ->
                when {
                    line.startsWith("[ ] ") || line.startsWith("[x] ") || line.startsWith("[X] ") -> {
                        val isChecked = line.startsWith("[x] ") || line.startsWith("[X] ")
                        val text = line.substring(4)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onContentChange(toggleChecklistItemText(content, index))
                                }
                                .padding(vertical = 2.dp)
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = {
                                    onContentChange(toggleChecklistItemText(content, index))
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = text,
                                style = AmicaText.Body
                            )
                        }
                    }
                    line.isNotBlank() -> {
                        Text(
                            text = line,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                            style = AmicaText.Label
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------
// SCREEN LAYOUT
// ---------------------------------------------------------

@Composable
private fun NotesScreenLayout(
    title: String,
    onBackClick: () -> Unit,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    AmicaScreen(
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AmicaTopBar(
            title = title,
            subtitle = subtitle,
            onBack = onBackClick
        )

        content()
    }
}

// ---------------------------------------------------------
// URI TO ATTACHMENT
// ---------------------------------------------------------

private fun attachmentFromUri(
    context: Context,
    uri: Uri
): NoteAttachment {
    val name = try {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    } catch (_: Exception) {
        null
    } ?: "Attachment"

    // Copy to internal filesDir so URI read permission never expires and previews load 100% reliably
    val localUriString = try {
        val destFile = File(context.filesDir, "attach_${System.currentTimeMillis()}_$name")
        context.contentResolver.openInputStream(uri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        Uri.fromFile(destFile).toString()
    } catch (_: Exception) {
        uri.toString()
    }

    return NoteAttachment(
        uri = localUriString,
        name = name
    )
}

// ---------------------------------------------------------
// OPEN ATTACHMENT
// ---------------------------------------------------------

private fun openAttachment(
    context: Context,
    attachment: NoteAttachment,
    launch: (Intent) -> Unit
): String? {
    return try {
        val uri = Uri.parse(attachment.uri)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, context.contentResolver.getType(uri) ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        launch(intent)
        null
    } catch (_: Exception) {
        "This file could not be opened."
    }
}

// ---------------------------------------------------------
// PREVIEWS
// ---------------------------------------------------------

private val previewNote = NoteEntry(
    id = 1L,
    title = "Safety Plan",
    content = "Things to bring.\n[x] Keys\n[ ] Documents",
    createdAt = 1792418400000L,
    updatedAt = 1792422000000L,
    attachments = listOf(
        NoteAttachment(uri = "content://preview/letter.pdf", name = "letter.pdf")
    )
)

@Preview(name = "Notes", showBackground = true, widthDp = 412, heightDp = 1100)
@Composable
private fun NotesListPreview() {
    AndroidAppTheme {
        NotesListScreen(
            notes = listOf(
                previewNote,
                previewNote.copy(
                    id = 2L,
                    title = "Landlord call",
                    content = "Asked about changing the locks.",
                    attachments = emptyList()
                )
            ),
            searchQuery = "",
            onSearchChange = {},
            onBackClick = {},
            onNewNoteClick = {},
            onNoteClick = {},
            onEditClick = {}
        )
    }
}

@Preview(name = "Edit note", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun NoteEditorPreview() {
    AndroidAppTheme {
        NoteEditorScreen(
            title = previewNote.title,
            content = previewNote.content,
            attachments = previewNote.attachments,
            errorMessage = null,
            onTitleChange = {},
            onContentChange = {},
            onRemoveAttachment = {},
            onAddAttachmentsClick = {},
            onBackClick = {},
            onSaveClick = {},
            isEditing = true
        )
    }
}

@Preview(name = "Note details", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun NoteDetailsPreview() {
    AndroidAppTheme {
        NoteDetailsScreen(
            note = previewNote,
            onBackClick = {},
            onEditClick = {}
        )
    }
}
