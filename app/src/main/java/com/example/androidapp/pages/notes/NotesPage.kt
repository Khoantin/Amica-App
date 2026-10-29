package com.example.androidapp.pages.notes
import com.example.androidapp.security.trackPrivacyInteraction
import android.widget.Toast
import com.example.androidapp.security.PrivacyDialogFocus
import com.example.androidapp.security.LocalPrivacyExternalInteraction

import com.example.androidapp.utils.NoteTimestamp
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.ui.theme.AndroidAppTheme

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
                    location = viewModel.draftLocation,
                    attachments = viewModel.draftAttachments,
                    errorMessage = viewModel.editorError,
                    onTitleChange = viewModel::updateTitle,
                    onContentChange = viewModel::updateContent,
                    onLocationChange = viewModel::updateLocation,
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
                        if (viewModel.saveDraft()) {
                            destination = editorReturn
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
        AlertDialog(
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
                TextButton(
                    onClick = {
                        viewModel.deleteNote(note.id)
                        selectedNoteId = null
                        noteToDelete = null
                        destination = NotesDestination.LIST
                    }
                ) {
                    Text(
                        "Delete",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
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
    onNoteClick: (NoteEntry) -> Unit,
    onEditClick: (NoteEntry) -> Unit,
    onDeleteClick: (NoteEntry) -> Unit = {}

) {
    val query = searchQuery.trim()

    val visibleNotes = notes.filter { note ->
        note.title.contains(query, ignoreCase = true) ||
                note.content.contains(query, ignoreCase = true) ||
                note.location.contains(query, ignoreCase = true)
    }.sortedByDescending { it.updatedAt }

    NotesScreenLayout(
        title = "Notes",
        onBackClick = onBackClick
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            label = { Text("Search notes") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        NotesPrimaryButton(
            text = "+ New Note",
            onClick = onNewNoteClick
        )

        if (visibleNotes.isEmpty()) {
            EmptyNotesCard(
                title = if (query.isNotEmpty()) {
                    "No matching notes"
                } else {
                    "No notes yet"
                },
                message = if (query.isNotEmpty()) {
                    "Try searching with a different keyword."
                } else {
                    "Create your first note to get started."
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

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = note.title,
                    modifier = Modifier.weight(1f),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Box {
                    IconButton(
                        onClick = { expanded = true }
                    ) {
                        Text(
                            text = "⋮",
                            fontSize = 24.sp,
                            color = MaterialTheme.colorScheme.onSurface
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
                                    color = MaterialTheme.colorScheme.error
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

            NotesSupportingText(
                "Created: ${formatTimestamp(note.createdAt)}"
            )

            if (note.location.isNotBlank()) {
                NotesSupportingText("Location: ${note.location}")
            }

            Text(
                text = note.content,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (note.attachments.isNotEmpty()) {
                NotesSupportingText(
                    "${note.attachments.size} attachment(s)"
                )
            }
        }
    }
}

// ---------------------------------------------------------
// CREATE / EDIT NOTE
// ---------------------------------------------------------

@Composable
fun NoteEditorScreen(
    title: String,
    content: String,
    location: String,
    attachments: List<NoteAttachment>,
    errorMessage: String?,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onAddAttachmentsClick: () -> Unit,
    onBackClick: () -> Unit,
    onSaveClick: () -> Unit,
    isEditing: Boolean = false
) {
    var selectedAttachment by remember {
        mutableStateOf<NoteAttachment?>(null)
    }

    NotesScreenLayout(
        title = if (isEditing) "Edit Note" else "New Note",
        onBackClick = onBackClick
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            label = { Text("Title *") },
            singleLine = true,
            isError = errorMessage != null && title.isBlank(),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = location,
            onValueChange = onLocationChange,
            label = { Text("Location (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = content,
            onValueChange = onContentChange,
            label = { Text("Note content *") },
            placeholder = { Text("Write your note here...") },
            isError = errorMessage != null && content.isBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp)
        )

        NotesSupportingText(
            "Creation time is added automatically. " +
                    "Editing preserves the original creation time."
        )

        NotesSectionTitle("Attachments (optional)")

        NotesSecondaryButton(
            text = "+ Add Attachments",
            onClick = onAddAttachmentsClick
        )

        if (attachments.isEmpty()) {
            NotesSupportingText("No attachments added.")
        }

        attachments.forEach { attachment ->
            AttachmentRow(
                attachment = attachment,
                onOpen = {
                    selectedAttachment = attachment
                },
                onRemove = {
                    onRemoveAttachment(attachment.uri)
                }
            )
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error
            )
        }

        NotesPrimaryButton(
            text = if (isEditing) "Save Changes" else "Save Note",
            onClick = onSaveClick
        )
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
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit = {}
) {
    var selectedAttachment by remember {
        mutableStateOf<NoteAttachment?>(null)
    }

    NotesScreenLayout(
        title = "Note Details",
        onBackClick = onBackClick
    ) {
        if (note == null) {
            EmptyNotesCard(
                title = "Note unavailable",
                message = "Return to the notes list."
            )
        } else {
            NotesSectionTitle(note.title)

            NotesSupportingText(
                "Created: ${formatTimestamp(note.createdAt)}"
            )

            if (note.updatedAt != note.createdAt) {
                NotesSupportingText(
                    "Updated: ${formatTimestamp(note.updatedAt)}"
                )
            }

            if (note.location.isNotBlank()) {
                NotesSupportingText(
                    "Location: ${note.location}"
                )
            }

            Text(
                text = note.content,
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            NotesSectionTitle("Attachments")

            if (note.attachments.isEmpty()) {
                NotesSupportingText(
                    "No attachments on this note."
                )
            }

            note.attachments.forEach { attachment ->
                AttachmentRow(
                    attachment = attachment,
                    onOpen = {
                        selectedAttachment = attachment
                    }
                )
            }

            NotesPrimaryButton(
                text = "Edit Note",
                onClick = onEditClick
            )

            OutlinedButton(
                onClick = onDeleteClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
            ) {
                Text(
                    text = "Delete Note",
                    color = MaterialTheme.colorScheme.error
                )
            }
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
// ATTACHMENT COMPONENT
// ---------------------------------------------------------

@Composable
private fun AttachmentRow(
    attachment: NoteAttachment,
    onOpen: () -> Unit,
    onRemove: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = attachment.name,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TextButton(onClick = onOpen) {
                    Text("View File")
                }

                if (onRemove != null) {
                    TextButton(onClick = onRemove) {
                        Text("Remove")
                    }
                }
            }
        }
    }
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

    AlertDialog(
        modifier = Modifier.trackPrivacyInteraction(),
        onDismissRequest = onDismiss,
        title = { Text("Attachment") },
        text = {
            PrivacyDialogFocus()
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(attachment.name)
                Text("Open this file with a compatible app.")

                error?.let { message ->
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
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
            TextButton(onClick = onDismiss) {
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
    AlertDialog(
        modifier = Modifier.trackPrivacyInteraction(),
        onDismissRequest = onKeepEditing,
        title = { Text("Discard changes?") },
        text = {
            PrivacyDialogFocus()
            Text("Your unsaved changes will be lost.")
        },
        confirmButton = {
            TextButton(onClick = onDiscard) {
                Text("Discard")
            }
        },
        dismissButton = {
            TextButton(onClick = onKeepEditing) {
                Text("Keep Editing")
            }
        }
    )
}

// ---------------------------------------------------------
// SHARED SCREEN LAYOUT
// ---------------------------------------------------------

@Composable
private fun NotesScreenLayout(
    title: String,
    onBackClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            TextButton(
                onClick = onBackClick,
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(
                    text = "←",
                    fontSize = 32.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = title,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            content()
        }
    }
}

// ---------------------------------------------------------
// SHARED TEXT AND BUTTON COMPONENTS
// ---------------------------------------------------------

@Composable
private fun NotesSectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun NotesSupportingText(text: String) {
    Text(
        text = text,
        fontSize = 14.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun EmptyNotesCard(
    title: String,
    message: String
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold
            )
            NotesSupportingText(message)
        }
    }
}

@Composable
private fun NotesPrimaryButton(
    text: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Text(
            text = text,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun NotesSecondaryButton(
    text: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
    ) {
        Text(
            text = text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

// ---------------------------------------------------------
// TIMESTAMP
// ---------------------------------------------------------

private fun formatTimestamp(value: Long): String {
    return NoteTimestamp.format(value)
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
            val index = cursor.getColumnIndex(
                OpenableColumns.DISPLAY_NAME
            )

            if (index >= 0 && cursor.moveToFirst()) {
                cursor.getString(index)
            } else {
                null
            }
        }
    } catch (_: Exception) {
        null
    }

    return NoteAttachment(
        uri = uri.toString(),
        name = name ?: "Selected attachment"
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
            setDataAndType(
                uri,
                context.contentResolver.getType(uri) ?: "*/*"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        launch(intent)
        null
    } catch (_: ActivityNotFoundException) {
        "No compatible app is available to open this file."
    } catch (_: SecurityException) {
        "File access has expired. Please select the file again."
    } catch (_: Exception) {
        "This file could not be opened."
    }
}

// ---------------------------------------------------------
// PREVIEW SAMPLE DATA
// ---------------------------------------------------------

private fun previewNote(): NoteEntry {
    return NoteEntry(
        id = 1L,
        title = "Appointment Notes",
        content = "I wrote down important details I want to remember.",
        location = "Community Centre",
        createdAt = 1792418400000L,
        updatedAt = 1792422000000L,
        attachments = listOf(
            NoteAttachment(
                uri = "content://preview/document",
                name = "AppointmentDetails.pdf"
            )
        )
    )
}

// ---------------------------------------------------------
// PREVIEW 1: MAIN NOTES PAGE
// ---------------------------------------------------------

@Preview(
    name = "01 Notes Page",
    showBackground = true,
    widthDp = 412,
    heightDp = 892
)
@Composable
private fun NotesPagePreview() {
    AndroidAppTheme {
        val model = remember { NotesViewModel() }
        NotesPage(viewModel = model)
    }
}

// ---------------------------------------------------------
// PREVIEW 2: POPULATED NOTES LIST
// ---------------------------------------------------------

@Preview(
    name = "02 Notes List",
    showBackground = true,
    widthDp = 412,
    heightDp = 892
)
@Composable
private fun NotesListPreview() {
    AndroidAppTheme {
        var search by remember { mutableStateOf("") }

        NotesListScreen(
            notes = listOf(previewNote()),
            searchQuery = search,
            onSearchChange = { search = it },
            onBackClick = {},
            onNewNoteClick = {},
            onNoteClick = {},
            onEditClick = {}
        )
    }
}

// ---------------------------------------------------------
// PREVIEW 3: NEW NOTE
// ---------------------------------------------------------

@Preview(
    name = "03 New Note",
    showBackground = true,
    widthDp = 412,
    heightDp = 892
)
@Composable
private fun NewNotePreview() {
    AndroidAppTheme {
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var location by remember { mutableStateOf("") }

        NoteEditorScreen(
            title = title,
            content = content,
            location = location,
            attachments = emptyList(),
            errorMessage = null,
            onTitleChange = { title = it },
            onContentChange = { content = it },
            onLocationChange = { location = it },
            onRemoveAttachment = {},
            onAddAttachmentsClick = {},
            onBackClick = {},
            onSaveClick = {}
        )
    }
}

// ---------------------------------------------------------
// PREVIEW 4: EDIT NOTE
// ---------------------------------------------------------

@Preview(
    name = "04 Edit Note",
    showBackground = true,
    widthDp = 412,
    heightDp = 892
)
@Composable
private fun EditNotePreview() {
    AndroidAppTheme {
        var title by remember { mutableStateOf(previewNote().title) }
        var content by remember { mutableStateOf(previewNote().content) }
        var location by remember { mutableStateOf(previewNote().location) }
        var attachments by remember {
            mutableStateOf(previewNote().attachments)
        }

        NoteEditorScreen(
            title = title,
            content = content,
            location = location,
            attachments = attachments,
            errorMessage = null,
            onTitleChange = { title = it },
            onContentChange = { content = it },
            onLocationChange = { location = it },
            onRemoveAttachment = { uri ->
                attachments = attachments.filterNot { it.uri == uri }
            },
            onAddAttachmentsClick = {},
            onBackClick = {},
            onSaveClick = {},
            isEditing = true
        )
    }
}

// ---------------------------------------------------------
// PREVIEW 5: NOTE DETAILS
// ---------------------------------------------------------

@Preview(
    name = "05 Note Details",
    showBackground = true,
    widthDp = 412,
    heightDp = 892
)
@Composable
private fun NoteDetailsPreview() {
    AndroidAppTheme {
        NoteDetailsScreen(
            note = previewNote(),
            onBackClick = {},
            onEditClick = {}
        )
    }
}

// ---------------------------------------------------------
// PREVIEW 6: EMPTY NOTES
// ---------------------------------------------------------

@Preview(
    name = "06 Empty Notes",
    showBackground = true,
    widthDp = 412,
    heightDp = 892
)
@Composable
private fun EmptyNotesPreview() {
    AndroidAppTheme {
        NotesListScreen(
            notes = emptyList(),
            searchQuery = "",
            onSearchChange = {},
            onBackClick = {},
            onNewNoteClick = {},
            onNoteClick = {},
            onEditClick = {}
        )
    }
}
