package com.example.androidapp.pages.documents

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.androidapp.repository.UserDocument
import com.example.androidapp.security.LocalPrivacyExternalInteraction
import com.example.androidapp.ui.components.AmicaDialog
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme
import com.example.androidapp.utils.NoteTimestamp
import java.io.File

@Composable
fun DocumentsPage(
    viewModel: DocumentsViewModel,
    onBackClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val onExternalInteractionChanged = LocalPrivacyExternalInteraction.current

    LaunchedEffect(Unit) {
        viewModel.loadDocuments(context)
    }

    var selectedType by remember { mutableStateOf(DocumentCategories[0]) }
    var imagePreviewDoc by remember { mutableStateOf<UserDocument?>(null) }

    // Error from opening a file, shown inside that document's card.
    var openError by remember { mutableStateOf<Pair<String, String>?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        onExternalInteractionChanged(false)
        if (uri != null) {
            viewModel.uploadDocument(context, uri, selectedType)
        }
    }

    val openExternally: (UserDocument) -> Unit = { doc ->
        val error = openDocumentFile(context, doc, onExternalInteractionChanged)
        openError = error?.let { doc.id to it }
    }

    AmicaScreen(
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        EarlierUploadsContent(
            documents = viewModel.documents,
            isUploading = viewModel.isUploading,
            errorMessage = viewModel.errorMessage,
            successMessage = viewModel.successMessage,
            selectedType = selectedType,
            onTypeChange = { selectedType = it },
            onBack = onBackClick,
            onSelectFile = {
                onExternalInteractionChanged(true)
                try {
                    filePicker.launch("*/*")
                } catch (_: Exception) {
                    onExternalInteractionChanged(false)
                }
            },
            openError = openError,
            onOpen = { doc ->
                openError = null
                if (isImageDocument(doc)) {
                    imagePreviewDoc = doc
                } else {
                    openExternally(doc)
                }
            },
            onDelete = { doc ->
                if (openError?.first == doc.id) openError = null
                viewModel.deleteDocument(context, doc.id)
            }
        )
    }

    imagePreviewDoc?.let { doc ->
        ImagePreviewDialog(
            document = doc,
            onDismiss = { imagePreviewDoc = null },
            onOpenExternal = {
                imagePreviewDoc = null
                openExternally(doc)
            }
        )
    }
}

@Composable
private fun EarlierUploadsContent(
    documents: List<UserDocument>,
    isUploading: Boolean,
    errorMessage: String?,
    successMessage: String?,
    selectedType: String,
    onTypeChange: (String) -> Unit,
    onBack: () -> Unit,
    onSelectFile: () -> Unit,
    openError: Pair<String, String>?,
    onOpen: (UserDocument) -> Unit,
    onDelete: (UserDocument) -> Unit,
    confirmingDocumentId: String? = null
) {
    AmicaTopBar(
        title = "Earlier uploads",
        subtitle = "Files from the older upload page. New documents go to Documents.",
        onBack = onBack
    )

    DocumentsCard(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = "Upload a document", style = AmicaText.Section)

        DocumentCategoryPicker(
            selected = selectedType,
            onSelected = onTypeChange,
            enabled = !isUploading
        )

        AmicaPrimaryButton(
            onClick = onSelectFile,
            modifier = Modifier.fillMaxWidth(),
            enabled = !isUploading
        ) {
            if (isUploading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Uploading…")
            } else {
                Icon(
                    imageVector = Icons.Outlined.FileUpload,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Select file")
            }
        }
    }

    errorMessage?.let { InlineError(it) }

    successMessage?.let { msg ->
        Text(text = msg, style = AmicaText.Label)
    }

    Text(
        text = "Your documents (${documents.size})",
        style = AmicaText.Section
    )

    if (documents.isEmpty()) {
        DocumentState(
            icon = Icons.Outlined.FolderOpen,
            text = "No documents uploaded yet."
        )
    } else {
        documents.forEach { doc ->
            key(doc.id) {
                DocumentCard(
                    document = doc,
                    openError = openError?.takeIf { it.first == doc.id }?.second,
                    onOpen = { onOpen(doc) },
                    onDelete = { onDelete(doc) },
                    initiallyConfirming = doc.id == confirmingDocumentId
                )
            }
        }
    }
}

/** Same red text the page already used for errors. */
@Composable
private fun InlineError(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.error,
        style = AmicaText.Subtitle,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    )
}

@Composable
private fun DocumentCard(
    document: UserDocument,
    openError: String?,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    initiallyConfirming: Boolean = false
) {
    var confirmingDelete by remember { mutableStateOf(initiallyConfirming) }

    DocumentsCard(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AmicaIconBlock(fileTypeIcon(document.name))
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = document.name,
                    style = AmicaText.CardTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                CategoryChip(document.type)
                Text(
                    text = "Uploaded: ${NoteTimestamp.format(document.uploadedAt)}",
                    style = AmicaText.Caption
                )
            }
        }

        if (!document.onlineUrl.isNullOrBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.CloudDone,
                    contentDescription = null,
                    tint = AmicaTeal,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Saved online", style = AmicaText.Caption)
            }
        }

        openError?.let { InlineError(it) }

        if (confirmingDelete) {
            HorizontalDivider()
            Text(
                text = "Delete this document?",
                style = AmicaText.CardTitle,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DocumentConfirmDeleteButton(
                    text = "Delete",
                    onClick = {
                        confirmingDelete = false
                        onDelete()
                    },
                    modifier = Modifier.weight(1f)
                )
                AmicaSecondaryButton(
                    text = "Keep",
                    onClick = { confirmingDelete = false },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AmicaSecondaryButton(
                    text = if (isImageDocument(document)) "Preview" else "Open",
                    onClick = onOpen,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { confirmingDelete = true },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete ${document.name}",
                        tint = AmicaBurntOrange
                    )
                }
            }
        }
    }
}

/** Uses AmicaDialog, which registers with the privacy focus guard and inactivity timer. */
@Composable
private fun ImagePreviewDialog(
    document: UserDocument,
    onDismiss: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val imageModel: Any = when {
        document.storagePath.isNotBlank() && File(document.storagePath).exists() -> File(document.storagePath)
        !document.onlineUrl.isNullOrBlank() -> document.onlineUrl
        else -> document.storagePath
    }

    AmicaDialog(
        title = document.name,
        onDismissRequest = onDismiss,
        confirmButton = {
            AmicaTextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
        dismissButton = {
            AmicaTextButton(onClick = onOpenExternal) {
                Text("Open in another app")
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AsyncImage(
                model = imageModel,
                contentDescription = document.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 350.dp),
                contentScale = ContentScale.Fit
            )
            CategoryChip(document.type)
        }
    }
}

private fun isImageDocument(document: UserDocument): Boolean {
    val name = document.name.lowercase()
    val path = document.storagePath.lowercase()
    val imageExtensions = listOf(".png", ".jpg", ".jpeg", ".webp", ".gif", ".bmp")
    return imageExtensions.any { name.endsWith(it) || path.endsWith(it) }
}

/** Opens the document in another app. Returns an error message, or null. */
private fun openDocumentFile(
    context: Context,
    document: UserDocument,
    onExternalInteractionChanged: (Boolean) -> Unit = {}
): String? {
    onExternalInteractionChanged(true)
    val path = document.storagePath
    val onlineUrl = document.onlineUrl

    try {
        when {
            path.startsWith("content://") || path.startsWith("file://") -> {
                val uri = Uri.parse(path)
                val mimeType = context.contentResolver.getType(uri) ?: "*/*"
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "Open Document"))
            }
            path.isNotBlank() && File(path).exists() -> {
                val file = File(path)
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val mimeType = context.contentResolver.getType(uri) ?: "*/*"
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "Open Document"))
            }
            !onlineUrl.isNullOrBlank() -> {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(onlineUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "Open Link"))
            }
            else -> {
                onExternalInteractionChanged(false)
                return "This file isn't saved on this phone or online, so it can't be opened."
            }
        }
    } catch (_: Exception) {
        if (!onlineUrl.isNullOrBlank()) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(onlineUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "Open Link"))
                return null
            } catch (_: Exception) {}
        }
        onExternalInteractionChanged(false)
        return "No app on this phone can open this type of file."
    }
    return null
}

// Previews

private val previewDocuments = listOf(
    UserDocument(
        id = "1",
        name = "drivers-license.jpg",
        type = DocumentCategories[0],
        onlineUrl = "https://example.invalid/file"
    ),
    UserDocument(
        id = "2",
        name = "court-order-custody-hearing-notes-final.pdf",
        type = DocumentCategories[1]
    )
)

@Preview(name = "Earlier uploads", showBackground = true, widthDp = 412, heightDp = 1100)
@Composable
private fun EarlierUploadsPreview() {
    AndroidAppTheme {
        AmicaScreen(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            EarlierUploadsContent(
                documents = previewDocuments,
                isUploading = false,
                errorMessage = null,
                successMessage = null,
                selectedType = DocumentCategories[0],
                onTypeChange = {},
                onBack = {},
                onSelectFile = {},
                openError = "2" to "No app on this phone can open this type of file.",
                onOpen = {},
                onDelete = {}
            )
        }
    }
}

@Preview(name = "Earlier uploads · delete confirmation", showBackground = true, widthDp = 412, heightDp = 1100)
@Composable
private fun EarlierUploadsDeletePreview() {
    AndroidAppTheme {
        AmicaScreen(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            EarlierUploadsContent(
                documents = previewDocuments,
                isUploading = true,
                errorMessage = null,
                successMessage = null,
                selectedType = DocumentCategories[2],
                onTypeChange = {},
                onBack = {},
                onSelectFile = {},
                openError = null,
                onOpen = {},
                onDelete = {},
                confirmingDocumentId = "2"
            )
        }
    }
}

@Preview(name = "Earlier uploads · empty", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
private fun EarlierUploadsEmptyPreview() {
    AndroidAppTheme {
        AmicaScreen(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            EarlierUploadsContent(
                documents = emptyList(),
                isUploading = false,
                errorMessage = "Upload failed: network error",
                successMessage = null,
                selectedType = DocumentCategories[0],
                onTypeChange = {},
                onBack = {},
                onSelectFile = {},
                openError = null,
                onOpen = {},
                onDelete = {}
            )
        }
    }
}
