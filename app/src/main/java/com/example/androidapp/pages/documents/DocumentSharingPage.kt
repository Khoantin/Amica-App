package com.example.androidapp.pages.documents

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GroupOff
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.androidapp.data.DocumentRecipient
import com.example.androidapp.repository.UserDocument
import com.example.androidapp.security.LocalPrivacyExternalInteraction
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.ui.components.AmicaBackButton
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaLoading
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaShapes
import com.example.androidapp.ui.components.AmicaSubtitle
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTitle
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme
import java.io.File

private data class DocumentPreview(
    val document: UserDocument,
    val file: File
)

private const val TAB_OWN = 0
private const val TAB_SHARED = 1

@Composable
fun DocumentSharingPage(
    onBackClick: () -> Unit,
    onQuickExit: () -> Unit,
    onEarlierUploadsClick: () -> Unit,
    viewModel: DocumentSharingViewModel = viewModel()
) {
    // Account changes discard the previous account's UI and preview.
    key(viewModel.currentUid) {
        DocumentSharingContent(
            viewModel = viewModel,
            onBackClick = onBackClick,
            onQuickExit = onQuickExit,
            onEarlierUploadsClick = onEarlierUploadsClick
        )
    }
}

@Composable
private fun DocumentSharingContent(
    viewModel: DocumentSharingViewModel,
    onBackClick: () -> Unit,
    onQuickExit: () -> Unit,
    onEarlierUploadsClick: () -> Unit
) {
    val context = LocalContext.current
    val externalInteraction =
        LocalPrivacyExternalInteraction.current

    var category by remember {
        mutableStateOf(DocumentCategories.first())
    }

    var preview by remember {
        mutableStateOf<DocumentPreview?>(null)
    }
    var viewerError by remember { mutableStateOf<String?>(null) }

    // Kept across preview and sharing, and across rotation.
    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_OWN) }
    val listScroll = rememberScrollState()

    val active = remember { mutableStateOf(false) }
    val temporaryFiles = remember { mutableSetOf<File>() }

    // Files handed to an external viewer must remain readable
    // after this screen exits.
    val externallyOpenedFiles = remember { mutableSetOf<File>() }

    DisposableEffect(Unit) {
        active.value = true

        onDispose {
            active.value = false
            temporaryFiles
                .filterNot { it in externallyOpenedFiles }
                .forEach { it.delete() }
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        externalInteraction(false)

        if (uri != null && active.value) {
            viewModel.uploadDocument(context, uri, category)
        }
    }

    fun closePreview() {
        preview?.file?.let { file ->
            if (file !in externallyOpenedFiles) {
                file.delete()
                temporaryFiles.remove(file)
            }
        }
        preview = null
        viewerError = null
    }

    fun leaveSharing() {
        // closeSharing does nothing while a change is saving; keep the
        // sharing message until it really closes.
        if (viewModel.changingRecipientUid != null) return
        viewModel.closeSharing()
        viewModel.dismissSuccess()
    }

    val handleBack: () -> Unit = {
        when {
            preview != null -> closePreview()
            viewModel.selectedDocument != null -> leaveSharing()
            else -> onBackClick()
        }
    }

    BackHandler(onBack = handleBack)

    val openDocument: (UserDocument) -> Unit = { document ->
        viewerError = null

        viewModel.openDocument(context, document) { file ->
            if (active.value) {
                temporaryFiles.add(file)
                viewModel.clearMessages()
                preview = DocumentPreview(document, file)
            } else {
                file.delete()
            }
        }
    }

    val openExternalViewer: (DocumentPreview) -> Unit = { current ->
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                current.file
            )

            val mimeType =
                context.contentResolver.getType(uri)
                    ?: "application/octet-stream"

            val intent = Intent(Intent.ACTION_VIEW)
                .apply {
                    setDataAndType(uri, mimeType)
                    addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }

            context.startActivity(
                Intent.createChooser(
                    intent,
                    "Open document"
                )
            )

            externallyOpenedFiles.add(current.file)
            onQuickExit()
        } catch (_: ActivityNotFoundException) {
            viewerError =
                "No app is available for this file type."
        } catch (_: SecurityException) {
            viewerError =
                "This device could not open the file."
        } catch (_: IllegalArgumentException) {
            viewerError =
                "The document viewer's file access " +
                        "configuration needs updating."
        }
    }

    val currentPreview = preview
    val sharingDocument = viewModel.selectedDocument
    val inList = viewModel.currentUid != null &&
            currentPreview == null && sharingDocument == null

    // The list keeps its own scroll position; preview and sharing start at the top.
    val detailScroll = remember(currentPreview?.file, sharingDocument?.id) {
        ScrollState(0)
    }

    AmicaScreen(
        modifier = Modifier.trackPrivacyInteraction(),
        scrollable = false,
        bottomClearance = 0.dp
    ) {
        DocumentsTopRow(
            onBack = handleBack,
            showRefresh = inList,
            refreshEnabled = !viewModel.isLoading,
            onRefresh = { viewModel.refresh() }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(if (inList) listScroll else detailScroll),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when {
                viewModel.currentUid == null -> {
                    AmicaTitle("Documents")
                    DocumentState(
                        icon = Icons.Outlined.FolderOpen,
                        text = "Sign in to manage documents."
                    )
                }

                currentPreview != null -> {
                    val isImage = currentPreview.file.extension
                        .lowercase() in setOf(
                        "png", "jpg", "jpeg",
                        "webp", "gif", "bmp"
                    )

                    PreviewSection(
                        document = currentPreview.document,
                        image = if (isImage) {
                            {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(currentPreview.file)
                                        .memoryCachePolicy(CachePolicy.DISABLED)
                                        .diskCachePolicy(CachePolicy.DISABLED)
                                        .build(),
                                    contentDescription =
                                        currentPreview.document.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 180.dp, max = 450.dp)
                                )
                            }
                        } else {
                            null
                        },
                        viewerError = viewerError,
                        onDismissError = { viewerError = null },
                        onContinue = { openExternalViewer(currentPreview) },
                        onClose = { closePreview() }
                    )
                }

                sharingDocument != null -> {
                    SharingSection(
                        document = sharingDocument,
                        isLoading = viewModel.isLoadingPermissions,
                        error = viewModel.permissionsError,
                        recipients = viewModel.recipients,
                        sharedIds = viewModel.sharedRecipientIds,
                        expiredIds = viewModel.expiredSupportRecipientIds,
                        changingUid = viewModel.changingRecipientUid,
                        successMessage = viewModel.successMessage,
                        onDismissSuccess = { viewModel.dismissSuccess() },
                        onRetry = { viewModel.loadSelectedDocumentPermissions() },
                        onToggle = { recipient, share ->
                            viewModel.setSharing(recipient, share)
                        },
                        onDone = { leaveSharing() }
                    )
                }

                else -> {
                    ListSection(
                        ownDocuments = viewModel.ownDocuments,
                        sharedDocuments = viewModel.sharedDocuments,
                        isLoading = viewModel.isLoading,
                        loadFailed = viewModel.loadFailed,
                        isUploading = viewModel.isUploading,
                        viewerError = viewerError,
                        errorMessage = viewModel.errorMessage,
                        successMessage = viewModel.successMessage,
                        onDismissViewerError = { viewerError = null },
                        onDismissError = { viewModel.dismissError() },
                        onDismissSuccess = { viewModel.dismissSuccess() },
                        category = category,
                        onCategoryChange = { category = it },
                        onSelectFile = {
                            viewerError = null
                            externalInteraction(true)

                            try {
                                picker.launch("*/*")
                            } catch (_: Exception) {
                                externalInteraction(false)
                                viewerError =
                                    "The file picker could not open."
                            }
                        },
                        selectedTab = selectedTab,
                        onTabChange = { selectedTab = it },
                        openingDocumentId = viewModel.openingDocumentId,
                        onOpen = openDocument,
                        onShare = { document ->
                            viewerError = null
                            viewModel.clearMessages()
                            viewModel.selectDocumentForSharing(document)
                        },
                        onRetry = { viewModel.refresh() },
                        onEarlierUploads = onEarlierUploadsClick
                    )
                }
            }

            Spacer(Modifier.height(AmicaDimens.QuickExitClearance))
        }
    }
}

@Composable
private fun DocumentsTopRow(
    onBack: () -> Unit,
    showRefresh: Boolean,
    refreshEnabled: Boolean,
    onRefresh: () -> Unit
) {
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AmicaBackButton(onClick = onBack)
        if (showRefresh) {
            IconButton(
                onClick = onRefresh,
                enabled = refreshEnabled,
                modifier = Modifier.size(AmicaDimens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Refresh documents",
                    tint = if (refreshEnabled) AmicaTeal else AmicaTeal.copy(alpha = 0.38f)
                )
            }
        }
    }
}

// List mode

@Composable
private fun ColumnScope.ListSection(
    ownDocuments: List<UserDocument>,
    sharedDocuments: List<UserDocument>,
    isLoading: Boolean,
    loadFailed: Boolean,
    isUploading: Boolean,
    viewerError: String?,
    errorMessage: String?,
    successMessage: String?,
    onDismissViewerError: () -> Unit,
    onDismissError: () -> Unit,
    onDismissSuccess: () -> Unit,
    category: String,
    onCategoryChange: (String) -> Unit,
    onSelectFile: () -> Unit,
    selectedTab: Int,
    onTabChange: (Int) -> Unit,
    openingDocumentId: String?,
    onOpen: (UserDocument) -> Unit,
    onShare: (UserDocument) -> Unit,
    onRetry: () -> Unit,
    onEarlierUploads: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AmicaTitle("Documents")
        AmicaSubtitle("Upload documents and choose who can see them.")
    }

    DocumentsCard(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Upload a document", style = AmicaText.Section)

        DocumentCategoryPicker(
            selected = category,
            onSelected = onCategoryChange,
            enabled = !isUploading
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AmicaPrimaryButton(
                text = if (isUploading) "Uploading…" else "Select file",
                onClick = onSelectFile,
                enabled = !isUploading,
                icon = if (isUploading) null else Icons.Outlined.FileUpload
            )
            Text("Up to 20 MB", style = AmicaText.Caption)
        }
    }

    viewerError?.let {
        DocumentBanner(it, isError = true, onDismiss = onDismissViewerError)
    }

    // A failed load is shown as the list's error state instead.
    if (!loadFailed) {
        errorMessage?.let {
            DocumentBanner(it, isError = true, onDismiss = onDismissError)
        }
    }

    successMessage?.let {
        DocumentBanner(it, isError = false, onDismiss = onDismissSuccess)
    }

    DocumentTabs(
        options = listOf(
            "Your documents · ${ownDocuments.size}",
            "Shared with me · ${sharedDocuments.size}"
        ),
        selectedIndex = selectedTab,
        onSelected = onTabChange
    )

    val documents = if (selectedTab == TAB_OWN) ownDocuments else sharedDocuments

    when {
        isLoading -> DocumentsCard {
            AmicaLoading(text = "Loading documents…")
        }

        loadFailed -> DocumentState(
            icon = Icons.Outlined.CloudOff,
            text = errorMessage ?: "Documents couldn't load.",
            isError = true,
            action = {
                AmicaSecondaryButton(
                    text = "Try again",
                    onClick = onRetry
                )
            }
        )

        documents.isEmpty() -> DocumentState(
            icon = Icons.Outlined.FolderOpen,
            text = if (selectedTab == TAB_OWN) {
                "No documents uploaded through this sharing screen yet."
            } else {
                "No documents are currently shared with you."
            }
        )

        else -> documents.forEach { document ->
            key(if (selectedTab == TAB_OWN) "own-${document.id}" else "shared-${document.id}") {
                SharingDocumentCard(
                    document = document,
                    opening = openingDocumentId == document.id,
                    canOpen = openingDocumentId == null,
                    onOpen = { onOpen(document) },
                    onShare = if (selectedTab == TAB_OWN) {
                        { onShare(document) }
                    } else {
                        null
                    }
                )
            }
        }
    }

    EarlierUploadsRow(onClick = onEarlierUploads)
}

@Composable
private fun SharingDocumentCard(
    document: UserDocument,
    opening: Boolean,
    canOpen: Boolean,
    onOpen: () -> Unit,
    onShare: (() -> Unit)?
) {
    DocumentsCard(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AmicaIconBlock(fileTypeIcon(document.name))
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = document.name,
                    style = AmicaText.CardTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                CategoryChip(document.type)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AmicaSecondaryButton(
                text = if (opening) "Opening…" else "View",
                onClick = onOpen,
                enabled = canOpen,
                modifier = Modifier.weight(1f)
            )

            if (onShare != null) {
                AmicaPrimaryButton(
                    text = "Share",
                    onClick = onShare,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

// Preview mode

@Composable
private fun ColumnScope.PreviewSection(
    document: UserDocument,
    image: (@Composable () -> Unit)?,
    viewerError: String?,
    onDismissError: () -> Unit,
    onContinue: () -> Unit,
    onClose: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = document.name,
            style = AmicaText.Title,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { heading() }
        )
        CategoryChip(document.type)
    }

    if (image != null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AmicaShapes.Card)
        ) {
            image()
        }
    } else {
        DocumentsCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = AmicaShapes.IconBlock,
                    color = AmicaPeach,
                    contentColor = AmicaTeal
                ) {
                    Icon(
                        imageVector = fileTypeIcon(document.name),
                        contentDescription = null,
                        modifier = Modifier
                            .padding(20.dp)
                            .size(56.dp)
                    )
                }
                Text(
                    text = document.name,
                    style = AmicaText.CardTitle,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    DocumentInfoBox {
        Text(
            "Opening another app will close Amica to your cover screen. " +
                    "The other app may keep a copy, and Amica's privacy " +
                    "protections do not cover it.",
            style = AmicaText.Body
        )
    }

    viewerError?.let {
        DocumentBanner(it, isError = true, onDismiss = onDismissError)
    }

    AmicaPrimaryButton(
        text = "Continue to external viewer",
        onClick = onContinue
    )

    AmicaSecondaryButton(
        text = "Close preview",
        onClick = onClose
    )
}

// Sharing mode

@Composable
private fun ColumnScope.SharingSection(
    document: UserDocument,
    isLoading: Boolean,
    error: String?,
    recipients: List<DocumentRecipient>,
    sharedIds: Set<String>,
    expiredIds: Set<String>,
    changingUid: String?,
    successMessage: String?,
    onDismissSuccess: () -> Unit,
    onRetry: () -> Unit,
    onToggle: (DocumentRecipient, Boolean) -> Unit,
    onDone: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AmicaTitle("Share document")
        Text(
            text = document.name,
            style = AmicaText.Subtitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }

    DocumentInfoBox {
        Text(
            "Choose who can view this document. " +
                    "Your other documents remain private.",
            style = AmicaText.Body
        )
        Text(
            "Removing access stops future downloads through " +
                    "the app. It cannot remove copies a recipient " +
                    "has already saved.",
            style = AmicaText.Body
        )
    }

    when {
        isLoading -> DocumentsCard {
            AmicaLoading(text = "Loading sharing permissions…")
        }

        error != null -> DocumentState(
            icon = Icons.Outlined.CloudOff,
            text = error,
            isError = true,
            action = {
                AmicaSecondaryButton(
                    text = "Retry",
                    onClick = onRetry,
                    enabled = changingUid == null
                )
            }
        )

        recipients.isEmpty() -> DocumentState(
            icon = Icons.Outlined.GroupOff,
            text = "No recipients are available. Link a trusted contact " +
                    "to an app account or approve a Support connection first."
        )

        else -> recipients.forEach { recipient ->
            key(recipient.uid) {
                val isShared = recipient.uid in sharedIds
                RecipientCard(
                    recipient = recipient,
                    isShared = isShared,
                    isExpired = isShared && recipient.uid in expiredIds,
                    saving = changingUid == recipient.uid,
                    enabled = changingUid == null,
                    onClick = { onToggle(recipient, !isShared) }
                )
            }
        }
    }

    successMessage?.let {
        DocumentBanner(it, isError = false, onDismiss = onDismissSuccess)
    }

    // Disabled, not silent, while a change is saving.
    AmicaPrimaryButton(
        text = if (changingUid != null) "Saving…" else "Done",
        onClick = onDone,
        enabled = changingUid == null
    )
}

private fun isSupportRecipient(recipient: DocumentRecipient): Boolean =
    recipient.recipientType == "support"

private fun initials(name: String): String =
    name.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }

@Composable
private fun RecipientCard(
    recipient: DocumentRecipient,
    isShared: Boolean,
    isExpired: Boolean,
    saving: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val support = isSupportRecipient(recipient)

    DocumentsCard(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(AmicaPeach, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (support) {
                    Icon(
                        imageVector = Icons.Outlined.SupportAgent,
                        contentDescription = null,
                        tint = AmicaTeal
                    )
                } else {
                    Text(
                        text = initials(recipient.name),
                        style = AmicaText.Label,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (support) "Support account" else recipient.name,
                    style = AmicaText.CardTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (support) {
                    Text(
                        text = "ID ending ${recipient.uid.takeLast(4)}",
                        style = AmicaText.CardBody
                    )
                }
            }
        }

        when {
            isExpired -> {
                DocumentChip(
                    text = "Access expired",
                    fill = AmicaBurntOrange.copy(alpha = 0.12f),
                    contentColor = AmicaBurntOrange,
                    icon = Icons.Outlined.WarningAmber
                )
                Text(
                    "Access expired. Remove access, then share again " +
                            "to authorize the new connection.",
                    style = AmicaText.Body
                )
            }

            isShared -> DocumentChip(
                text = "Shared",
                fill = AmicaTeal.copy(alpha = 0.12f),
                contentColor = AmicaTeal,
                icon = Icons.Outlined.Check
            )

            else -> DocumentChip(
                text = "Not shared",
                fill = AmicaMutedInk.copy(alpha = 0.12f),
                contentColor = AmicaMutedInk
            )
        }

        DocumentOutlinedButton(
            text = when {
                saving -> "Saving…"
                isShared -> "Remove access"
                else -> "Share document"
            },
            onClick = onClick,
            enabled = enabled,
            color = if (isShared) AmicaBurntOrange else AmicaTeal,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// Previews

private val previewOwn = listOf(
    UserDocument(
        id = "1",
        name = "protection-order-2026.pdf",
        type = DocumentCategories[1],
        ownerUid = "me"
    ),
    UserDocument(
        id = "2",
        name = "a-very-long-file-name-for-the-lease-agreement-scan-final-version.jpg",
        type = DocumentCategories[2],
        ownerUid = "me"
    ),
    UserDocument(
        id = "3",
        name = "notes.docx",
        type = DocumentCategories[3],
        ownerUid = "me"
    )
)

private val previewShared = listOf(
    UserDocument(id = "4", name = "passport.png", type = DocumentCategories[0], ownerUid = "other")
)

private val previewRecipients = listOf(
    DocumentRecipient(contactId = "c1", name = "Sam Rivera", uid = "u1"),
    DocumentRecipient(contactId = "c2", name = "Alex", uid = "u2"),
    DocumentRecipient(
        contactId = "s1",
        name = "Support account (abcdef123456wxyz)",
        uid = "abcdef123456wxyz",
        recipientType = "support"
    )
)

@Composable
private fun PreviewFrame(content: @Composable ColumnScope.() -> Unit) {
    AndroidAppTheme {
        AmicaScreen(scrollable = false, bottomClearance = 0.dp) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content
            )
        }
    }
}

@Composable
private fun PreviewList(
    tab: Int = TAB_OWN,
    isLoading: Boolean = false,
    loadFailed: Boolean = false,
    own: List<UserDocument> = previewOwn,
    shared: List<UserDocument> = previewShared,
    error: String? = null,
    success: String? = null,
    opening: String? = null
) {
    PreviewFrame {
        DocumentsTopRow(onBack = {}, showRefresh = true, refreshEnabled = !isLoading, onRefresh = {})
        ListSection(
            ownDocuments = own,
            sharedDocuments = shared,
            isLoading = isLoading,
            loadFailed = loadFailed,
            isUploading = false,
            viewerError = null,
            errorMessage = error,
            successMessage = success,
            onDismissViewerError = {},
            onDismissError = {},
            onDismissSuccess = {},
            category = DocumentCategories[0],
            onCategoryChange = {},
            onSelectFile = {},
            selectedTab = tab,
            onTabChange = {},
            openingDocumentId = opening,
            onOpen = {},
            onShare = {},
            onRetry = {},
            onEarlierUploads = {}
        )
    }
}

@Preview(name = "List · your documents", showBackground = true, widthDp = 412, heightDp = 1300)
@Composable
private fun ListOwnPreview() {
    PreviewList(success = "Document uploaded.", opening = "1")
}

@Preview(name = "List · shared with me", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun ListSharedPreview() {
    PreviewList(tab = TAB_SHARED, error = "The file could not be opened.")
}

@Preview(name = "List · loading", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun ListLoadingPreview() {
    PreviewList(isLoading = true, own = emptyList(), shared = emptyList())
}

@Preview(name = "List · empty", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun ListEmptyPreview() {
    PreviewList(own = emptyList(), shared = emptyList())
}

@Preview(name = "List · error", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun ListErrorPreview() {
    PreviewList(
        loadFailed = true,
        own = emptyList(),
        shared = emptyList(),
        error = "You're offline. Check your connection and try again."
    )
}

@Preview(name = "Preview · image", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun PreviewImagePreview() {
    PreviewFrame {
        DocumentsTopRow(onBack = {}, showRefresh = false, refreshEnabled = true, onRefresh = {})
        PreviewSection(
            document = previewShared.first(),
            image = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .background(AmicaPeach),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Image, contentDescription = null, tint = AmicaTeal)
                }
            },
            viewerError = null,
            onDismissError = {},
            onContinue = {},
            onClose = {}
        )
    }
}

@Preview(name = "Preview · other file", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun PreviewFilePreview() {
    PreviewFrame {
        DocumentsTopRow(onBack = {}, showRefresh = false, refreshEnabled = true, onRefresh = {})
        PreviewSection(
            document = previewOwn.first(),
            image = null,
            viewerError = "No app is available for this file type.",
            onDismissError = {},
            onContinue = {},
            onClose = {}
        )
    }
}

@Preview(name = "Sharing · all statuses", showBackground = true, widthDp = 412, heightDp = 1500)
@Composable
private fun SharingPreview() {
    PreviewFrame {
        DocumentsTopRow(onBack = {}, showRefresh = false, refreshEnabled = true, onRefresh = {})
        SharingSection(
            document = previewOwn.first(),
            isLoading = false,
            error = null,
            recipients = previewRecipients,
            sharedIds = setOf("u1", "abcdef123456wxyz"),
            expiredIds = setOf("abcdef123456wxyz"),
            changingUid = null,
            successMessage = "Document shared with Sam Rivera.",
            onDismissSuccess = {},
            onRetry = {},
            onToggle = { _, _ -> },
            onDone = {}
        )
    }
}

@Preview(name = "Sharing · saving", showBackground = true, widthDp = 412, heightDp = 1300)
@Composable
private fun SharingSavingPreview() {
    PreviewFrame {
        SharingSection(
            document = previewOwn.first(),
            isLoading = false,
            error = null,
            recipients = previewRecipients.take(2),
            sharedIds = emptySet(),
            expiredIds = emptySet(),
            changingUid = "u2",
            successMessage = null,
            onDismissSuccess = {},
            onRetry = {},
            onToggle = { _, _ -> },
            onDone = {}
        )
    }
}

@Preview(name = "Sharing · loading, empty, error", showBackground = true, widthDp = 412, heightDp = 1300)
@Composable
private fun SharingStatesPreview() {
    PreviewFrame {
        DocumentsCard { AmicaLoading(text = "Loading sharing permissions…") }
        DocumentState(
            icon = Icons.Outlined.GroupOff,
            text = "No recipients are available. Link a trusted contact " +
                    "to an app account or approve a Support connection first."
        )
        DocumentState(
            icon = Icons.Outlined.CloudOff,
            text = "Something went wrong. Please try again.",
            isError = true,
            action = { AmicaSecondaryButton(text = "Retry", onClick = {}) }
        )
    }
}
