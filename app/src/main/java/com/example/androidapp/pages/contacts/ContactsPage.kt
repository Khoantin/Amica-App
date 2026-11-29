package com.example.androidapp.pages.contacts

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.pages.emailverification.VerifyEmailCard
import com.example.androidapp.security.PrivacyDialogFocus
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.ui.components.AmicaBackButton
import com.example.androidapp.ui.components.AmicaDialog
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme
import java.text.DateFormat
import java.util.Date

// ---------------------------------------------------------
// NAVIGATION
// ---------------------------------------------------------

private enum class ContactsDestination {
    LIST,
    EDITOR,
    DETAILS
}

private const val FILTER_ALL = 0
private const val FILTER_SUPPORT = 3

/** Filter index to type, matching the ViewModel's tab order. */
private fun filterType(index: Int): ContactType? = when (index) {
    1 -> ContactType.TRUSTED
    2 -> ContactType.EMERGENCY
    3 -> ContactType.SUPPORT
    else -> null
}

/** Same filter as ContactsViewModel.visibleContacts, with the saved query and filter. */
private fun filterContacts(
    contacts: List<ContactEntry>,
    query: String,
    filter: Int
): List<ContactEntry> {
    val trimmed = query.trim()
    val type = filterType(filter)
    return contacts.filter {
        (type == null || type in it.types) &&
                listOf(it.name, it.phone, it.email, it.relationship).any { field ->
                    field.contains(trimmed, ignoreCase = true)
                }
    }.sortedBy { it.name.lowercase() }
}

// ---------------------------------------------------------
// MAIN CONTACTS PAGE
// ---------------------------------------------------------

@Composable
fun ContactsPage(
    modifier: Modifier = Modifier,
    viewModel: ContactsViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    onBackButtonClick: () -> Unit = {},
    onSupportRequestsClick: (() -> Unit)? = null
) {
    var destination by remember { mutableStateOf(ContactsDestination.LIST) }
    var editorReturn by remember { mutableStateOf(ContactsDestination.LIST) }
    var selectedContactId by remember { mutableStateOf<String?>(null) }
    var editingExisting by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var attached by remember { mutableStateOf(false) }
    val preview = androidx.compose.ui.platform.LocalInspectionMode.current

    // Kept across rotation and trips to Support requests; cleared on account change.
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableIntStateOf(FILTER_ALL) }
    var lastAccountUid by rememberSaveable { mutableStateOf<String?>(null) }

    DisposableEffect(viewModel, preview) {
        attached = true
        if (!preview) viewModel.start()
        onDispose {
            attached = false
            if (!preview) viewModel.stop()
        }
    }
    LaunchedEffect(viewModel.accountUid) {
        destination = ContactsDestination.LIST
        editorReturn = ContactsDestination.LIST
        selectedContactId = null
        editingExisting = false
        showDiscardDialog = false
        showDeleteDialog = false

        val uid = viewModel.accountUid
        if (uid != null) {
            if (lastAccountUid != null && lastAccountUid != uid) {
                searchQuery = ""
                selectedFilter = FILTER_ALL
            }
            lastAccountUid = uid
        }
    }

    // A link result belongs to the contact it was for.
    LaunchedEffect(destination, selectedContactId) {
        viewModel.clearLinkNotice()
    }

    val back: () -> Unit = {
        if (!viewModel.saving) {
            when (destination) {
                ContactsDestination.LIST -> onBackButtonClick()
                ContactsDestination.EDITOR -> {
                    if (viewModel.hasUnsavedChanges) showDiscardDialog = true
                    else {
                        viewModel.discardDraft()
                        destination = editorReturn
                    }
                }
                ContactsDestination.DETAILS -> destination = ContactsDestination.LIST
            }
        }
    }
    BackHandler(onBack = back)

    // Errors from delete or link. A failed load has its own state on the list.
    val bannerError = viewModel.operationError
    val dismissBanner: (() -> Unit)? =
        if (viewModel.loadFailed) null else ({ viewModel.dismissError() })

    val status: @Composable ColumnScope.(showVerify: Boolean) -> Unit = { showVerify ->
        PageStatus(
            showVerify = showVerify,
            forceVerify = viewModel.needsEmailVerification,
            onVerified = viewModel::emailVerified,
            progress = when {
                viewModel.saving -> "Saving changes…"
                viewModel.loading && destination != ContactsDestination.LIST -> "Loading contacts…"
                else -> null
            },
            error = if (destination == ContactsDestination.LIST && viewModel.loadFailed) null else bannerError,
            onDismissError = dismissBanner
        )
    }

    Box(modifier = modifier) {
        when (destination) {
            ContactsDestination.LIST -> {
                val all = viewModel.contacts
                ContactsListScreen(
                    contacts = filterContacts(all, searchQuery, selectedFilter),
                    counts = listOf(
                        all.size,
                        all.count { ContactType.TRUSTED in it.types },
                        all.count { ContactType.EMERGENCY in it.types },
                        all.count { ContactType.SUPPORT in it.types }
                    ),
                    searchQuery = searchQuery,
                    selectedFilter = selectedFilter,
                    onSearchChange = { searchQuery = it },
                    onFilterChange = { selectedFilter = it },
                    loading = viewModel.loading,
                    loadError = if (viewModel.loadFailed) viewModel.operationError else null,
                    onRetry = viewModel::retry,
                    addEnabled = !viewModel.saving && !viewModel.loading && viewModel.accountUid != null,
                    onBackClick = back,
                    onSupportRequestsClick = onSupportRequestsClick,
                    onAddClick = {
                        if (!viewModel.saving && !viewModel.loading && viewModel.accountUid != null) {
                            editorReturn = ContactsDestination.LIST
                            editingExisting = false
                            viewModel.startNewContact()
                            destination = ContactsDestination.EDITOR
                        }
                    },
                    onContactClick = { contact ->
                        if (!viewModel.saving) {
                            selectedContactId = contact.id
                            destination = ContactsDestination.DETAILS
                        }
                    },
                    onEditClick = { contact ->
                        if (!viewModel.saving) {
                            selectedContactId = contact.id
                            editorReturn = ContactsDestination.LIST
                            editingExisting = true
                            viewModel.startEditing(contact)
                            destination = ContactsDestination.EDITOR
                        }
                    },
                    onDeleteClick = { contact ->
                        if (!viewModel.saving) {
                            selectedContactId = contact.id
                            viewModel.dismissError()
                            showDeleteDialog = true
                        }
                    },
                    status = { status(true) }
                )
            }

            ContactsDestination.EDITOR -> ContactEditorScreen(
                name = viewModel.draftName,
                phone = viewModel.draftPhone,
                email = viewModel.draftEmail,
                relationship = viewModel.draftRelationship,
                types = viewModel.draftTypes,
                privateNotes = viewModel.draftPrivateNotes,
                errorMessage = viewModel.editorError,
                isEditing = editingExisting,
                busy = viewModel.saving,
                accessGiven = viewModel.draftAccessGiven,
                safeToStay = viewModel.draftSafeToStay,
                onAccessChange = viewModel::updateAccessGiven,
                onSafeToStayChange = viewModel::updateSafeToStay,
                onNameChange = viewModel::updateName,
                onPhoneChange = viewModel::updatePhone,
                onEmailChange = viewModel::updateEmail,
                onRelationshipChange = viewModel::updateRelationship,
                onTypeChange = viewModel::toggleContactType,
                onNotesChange = viewModel::updatePrivateNotes,
                onBackClick = back,
                onSaveClick = {
                    viewModel.saveDraft {
                        if (attached) destination = editorReturn
                    }
                },
                status = { status(false) }
            )

            ContactsDestination.DETAILS -> {
                val contact = selectedContactId?.let(viewModel::findContact)
                ContactDetailsScreen(
                    contact = contact,
                    onBackClick = back,
                    onEditClick = {
                        if (contact != null && !viewModel.saving) {
                            editorReturn = ContactsDestination.DETAILS
                            editingExisting = true
                            viewModel.startEditing(contact)
                            destination = ContactsDestination.EDITOR
                        }
                    },
                    onDeleteClick = {
                        if (contact != null && !viewModel.saving) {
                            selectedContactId = contact.id
                            viewModel.dismissError()
                            showDeleteDialog = true
                        }
                    },
                    linkBusy = viewModel.saving,
                    linkNotice = viewModel.linkNotice,
                    onLinkChange = { link ->
                        if (contact != null) viewModel.setLinked(contact.id, link)
                    },
                    status = { status(true) }
                )
            }
        }
    }

    if (showDiscardDialog) {
        DiscardDialog(
            onDiscard = {
                viewModel.discardDraft()
                showDiscardDialog = false
                destination = editorReturn
            },
            onKeep = { showDiscardDialog = false }
        )
    }
    if (showDeleteDialog) {
        val contact = selectedContactId?.let(viewModel::findContact)
        DeleteContactDialog(
            name = contact?.name,
            deleting = viewModel.saving,
            canDelete = !viewModel.saving && selectedContactId != null,
            error = viewModel.operationError,
            onDelete = {
                selectedContactId?.let { id ->
                    viewModel.deleteContact(id) {
                        if (attached) {
                            selectedContactId = null
                            showDeleteDialog = false
                            destination = ContactsDestination.LIST
                        }
                    }
                }
            },
            onCancel = { if (!viewModel.saving) showDeleteDialog = false }
        )
    }
}

/** Verify card, progress line and error banner, placed just below each title. */
@Composable
private fun ColumnScope.PageStatus(
    showVerify: Boolean,
    forceVerify: Boolean,
    onVerified: () -> Unit,
    progress: String?,
    error: String?,
    onDismissError: (() -> Unit)?
) {
    if (showVerify) {
        VerifyEmailCard(forceShow = forceVerify, onVerified = onVerified)
    }
    progress?.let { ContactsProgressLine(it) }
    error?.let { ContactsBanner(it, isError = true, onDismiss = onDismissError) }
}

// ---------------------------------------------------------
// DIALOGS
// ---------------------------------------------------------

@Composable
private fun DiscardDialog(onDiscard: () -> Unit, onKeep: () -> Unit) {
    AmicaDialog(
        title = "Discard changes?",
        onDismissRequest = onKeep,
        confirmButton = {
            AmicaTextButton(onClick = onDiscard, contentColor = AmicaBurntOrange) { Text("Discard") }
        },
        dismissButton = {
            AmicaTextButton(onClick = onKeep) { Text("Keep editing") }
        }
    ) {
        Text("Your unsaved contact changes will be lost.", style = AmicaText.Body)
    }
}

@Composable
private fun DeleteContactDialog(
    name: String?,
    deleting: Boolean,
    canDelete: Boolean,
    error: String?,
    onDelete: () -> Unit,
    onCancel: () -> Unit
) {
    AmicaDialog(
        title = "Delete contact?",
        onDismissRequest = onCancel,
        confirmButton = {
            AmicaTextButton(
                enabled = canDelete,
                onClick = onDelete,
                contentColor = AmicaBurntOrange
            ) { Text(if (deleting) "Deleting…" else "Delete") }
        },
        dismissButton = {
            AmicaTextButton(enabled = !deleting, onClick = onCancel) { Text("Cancel") }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Delete ${name ?: "this contact"}? This doesn't recall alerts or copies already shared.",
                style = AmicaText.Body
            )
            error?.let { Text(it, style = AmicaText.Body, color = AmicaBurntOrange) }
        }
    }
}

// ---------------------------------------------------------
// CONTACTS LIST
// ---------------------------------------------------------

@Composable
fun ContactsListScreen(
    contacts: List<ContactEntry>,
    counts: List<Int>,
    searchQuery: String,
    selectedFilter: Int,
    onSearchChange: (String) -> Unit,
    onFilterChange: (Int) -> Unit,
    onBackClick: () -> Unit,
    onAddClick: () -> Unit,
    onContactClick: (ContactEntry) -> Unit,
    onEditClick: (ContactEntry) -> Unit,
    onDeleteClick: (ContactEntry) -> Unit,
    onSupportRequestsClick: (() -> Unit)? = null,
    loading: Boolean = false,
    loadError: String? = null,
    onRetry: () -> Unit = {},
    addEnabled: Boolean = true,
    status: @Composable ColumnScope.() -> Unit = {},
    openMenuFor: String? = null
) {
    ContactsScreenLayout(
        title = "Contacts",
        subtitle = "People you trust, and what they can see.",
        onBackClick = onBackClick
    ) {
        status()

        ContactsSearchField(value = searchQuery, onValueChange = onSearchChange)

        ContactFilterChips(
            labels = listOf("All", "Trusted", "Emergency", "Support")
                .mapIndexed { index, label -> "$label · ${counts.getOrElse(index) { 0 }}" },
            selectedIndex = selectedFilter,
            onSelected = onFilterChange
        )

        if (selectedFilter == FILTER_SUPPORT && onSupportRequestsClick != null) {
            ContactsRowCard(
                icon = Icons.Outlined.SupportAgent,
                title = "Support requests",
                subtitle = "Review incoming support connection requests.",
                onClick = onSupportRequestsClick
            )
        }

        AmicaPrimaryButton(
            text = if (loading) "Loading…" else "Add contact",
            onClick = onAddClick,
            enabled = addEnabled,
            icon = if (loading) null else Icons.Outlined.Add
        )

        val total = counts.firstOrNull() ?: 0
        val type = filterType(selectedFilter)

        when {
            loading -> ContactsLoadingState()

            loadError != null -> ContactsState(
                icon = Icons.Outlined.CloudOff,
                title = "Contacts couldn't load",
                message = loadError,
                isError = true,
                action = { AmicaSecondaryButton(text = "Try again", onClick = onRetry) }
            )

            total == 0 -> ContactsState(
                icon = Icons.Outlined.People,
                title = "No contacts yet",
                message = "Add someone you trust."
            )

            contacts.isEmpty() && searchQuery.isNotBlank() -> ContactsState(
                icon = Icons.Outlined.PersonSearch,
                title = "No matching contacts",
                message = "Try another name, number or email."
            )

            contacts.isEmpty() && type != null -> ContactsState(
                icon = Icons.Outlined.People,
                title = "No ${type.label.lowercase()} contacts",
                message = "Edit a contact and tick ${type.label} under Contact type."
            )

            else -> contacts.forEach { contact ->
                key(contact.id) {
                    ContactCard(
                        contact = contact,
                        onOpenClick = { onContactClick(contact) },
                        onEditClick = { onEditClick(contact) },
                        onDeleteClick = { onDeleteClick(contact) },
                        menuInitiallyOpen = contact.id == openMenuFor
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------
// CONTACT CARD
// ---------------------------------------------------------

@Composable
private fun ContactCard(
    contact: ContactEntry,
    onOpenClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    menuInitiallyOpen: Boolean = false
) {
    var expanded by remember { mutableStateOf(menuInitiallyOpen) }

    ContactsCard(onClick = onOpenClick, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ContactAvatar(contact.name)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = contact.name,
                    style = AmicaText.CardTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(contact.relationship, contact.phone)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = AmicaText.CardBody,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                IconButton(onClick = { expanded = true }) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "More options for ${contact.name}",
                        tint = AmicaTeal
                    )
                }
                ContactMenu(
                    expanded = expanded,
                    onDismiss = { expanded = false },
                    onView = {
                        expanded = false
                        onOpenClick()
                    },
                    onEdit = {
                        expanded = false
                        onEditClick()
                    },
                    onDelete = {
                        expanded = false
                        onDeleteClick()
                    }
                )
            }
        }

        ContactTypeLabels(types = contact.types, linked = contact.linked)
    }
}

/** Registers with the privacy focus guard, so opening it never counts as leaving the app. */
@Composable
private fun ContactMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onView: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    DropdownMenu(
        modifier = Modifier.trackPrivacyInteraction(),
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = AmicaSurface
    ) {
        PrivacyDialogFocus()
        DropdownMenuItem(
            text = { Text("View contact") },
            leadingIcon = { Icon(Icons.Outlined.Visibility, contentDescription = null) },
            colors = MenuDefaults.itemColors(textColor = AmicaTeal, leadingIconColor = AmicaTeal),
            onClick = onView
        )
        DropdownMenuItem(
            text = { Text("Edit contact") },
            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
            colors = MenuDefaults.itemColors(textColor = AmicaTeal, leadingIconColor = AmicaTeal),
            onClick = onEdit
        )
        DropdownMenuItem(
            text = { Text("Delete contact") },
            leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            colors = MenuDefaults.itemColors(
                textColor = AmicaBurntOrange,
                leadingIconColor = AmicaBurntOrange
            ),
            onClick = onDelete
        )
    }
}

// ---------------------------------------------------------
// ADD / EDIT CONTACT
// ---------------------------------------------------------

private val relationshipOptions = listOf("Family", "Friend", "Counsellor", "Doctor", "Other")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactEditorScreen(
    name: String,
    phone: String,
    email: String,
    relationship: String,
    types: Set<ContactType>,
    privateNotes: String,
    errorMessage: String?,
    isEditing: Boolean,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onRelationshipChange: (String) -> Unit,
    onTypeChange: (ContactType, Boolean) -> Unit,
    onNotesChange: (String) -> Unit,
    onBackClick: () -> Unit,
    onSaveClick: () -> Unit,
    busy: Boolean = false,
    accessGiven: Boolean = false,
    safeToStay: Boolean = false,
    onAccessChange: (Boolean) -> Unit = {},
    onSafeToStayChange: (Boolean) -> Unit = {},
    status: @Composable ColumnScope.() -> Unit = {}
) {
    var relationshipExpanded by remember { mutableStateOf(false) }

    ContactsScreenLayout(
        title = if (isEditing) "Edit contact" else "New contact",
        onBackClick = onBackClick
    ) {
        status()

        ContactsCard(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ContactsCardHeading("Details")

            AmicaTextField(
                enabled = !busy,
                value = name,
                onValueChange = onNameChange,
                label = "Name",
                singleLine = true
            )
            AmicaTextField(
                enabled = !busy,
                value = phone,
                onValueChange = onPhoneChange,
                label = "Phone number",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true
            )
            AmicaTextField(
                enabled = !busy,
                value = email,
                onValueChange = onEmailChange,
                label = "Email (optional)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true
            )

            ExposedDropdownMenuBox(
                expanded = relationshipExpanded,
                onExpandedChange = { relationshipExpanded = !busy && it }
            ) {
                AmicaTextField(
                    enabled = !busy,
                    value = relationship,
                    onValueChange = {},
                    readOnly = true,
                    label = "Relationship (optional)",
                    placeholder = "Choose",
                    trailing = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = relationshipExpanded)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    singleLine = true
                )

                // Registers with the privacy focus guard, like the other menus.
                ExposedDropdownMenu(
                    modifier = Modifier.trackPrivacyInteraction(),
                    expanded = relationshipExpanded,
                    onDismissRequest = { relationshipExpanded = false },
                    containerColor = AmicaSurface
                ) {
                    PrivacyDialogFocus()
                    relationshipOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(if (option == relationship) "✓ $option" else option) },
                            onClick = {
                                onRelationshipChange(option)
                                relationshipExpanded = false
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Clear selection") },
                        onClick = {
                            onRelationshipChange("")
                            relationshipExpanded = false
                        }
                    )
                }
            }

            ContactsInfoBox(
                "Changing the phone or email turns off emergency texts or emails to this " +
                        "contact until you turn them on again in Emergency setup. It doesn't " +
                        "change a linked app account; unlink it from the contact's details if needed."
            )
        }

        ContactsCard(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ContactsCardHeading("Contact type")
            Text("Pick at least one.", style = AmicaText.Subtitle)
            ContactType.entries.forEach { type ->
                ContactCheckboxRow(
                    title = "${type.label} contact",
                    checked = type in types,
                    enabled = !busy,
                    onCheckedChange = { checked -> onTypeChange(type, checked) }
                )
            }
            Spacer(Modifier.height(4.dp))
            ContactsInfoBox(
                "Emergency contacts don't get alerts until you turn on delivery in " +
                        "Emergency setup. Removing Emergency turns their alerts off when you save."
            )
        }

        ContactsCard(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ContactsCardHeading("What they can see")
            ContactSwitchRow(
                title = "Location and documents",
                subtitle = "Can see your location when you share it, and open documents you share with them.",
                checked = accessGiven,
                enabled = !busy,
                onCheckedChange = onAccessChange
            )
            ContactSwitchRow(
                title = "Safe to stay",
                subtitle = "Someone you could stay with safely.",
                checked = safeToStay,
                enabled = !busy,
                onCheckedChange = onSafeToStayChange
            )
        }

        ContactsCard(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ContactsCardHeading("Private notes")
            AmicaTextField(
                enabled = !busy,
                value = privateNotes,
                onValueChange = onNotesChange,
                label = "Notes (optional)",
                placeholder = "Anything you want to remember about this contact",
                singleLine = false,
                minLines = 4
            )
            // The security rules let a linked account read this contact's record.
            Text(
                "If this contact is linked to an app account, that account can read these notes.",
                style = AmicaText.Caption
            )
        }

        if (errorMessage != null) {
            ContactsBanner(
                text = errorMessage,
                isError = true,
                onDismiss = null,
                modifier = Modifier.bringIntoViewOn(errorMessage)
            )
        }

        AmicaPrimaryButton(
            text = when {
                busy -> "Saving…"
                isEditing -> "Save changes"
                else -> "Save contact"
            },
            onClick = onSaveClick,
            enabled = !busy
        )
    }
}

/** Switch row with one tap target, read as a single switch with its explanation. */
@Composable
private fun ContactSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AmicaDimens.MinTouchTarget)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AmicaText.Body)
            Text(subtitle, style = AmicaText.CardBody)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AmicaTeal,
                uncheckedThumbColor = AmicaMutedInk,
                uncheckedTrackColor = AmicaSurface,
                uncheckedBorderColor = AmicaMutedInk
            )
        )
    }
}

// ---------------------------------------------------------
// CONTACT DETAILS
// ---------------------------------------------------------

@Composable
fun ContactDetailsScreen(
    contact: ContactEntry?,
    onBackClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    linkBusy: Boolean = false,
    linkNotice: String? = null,
    onLinkChange: (Boolean) -> Unit = {},
    status: @Composable ColumnScope.() -> Unit = {},
    confirmingUnlink: Boolean = false
) {
    AmicaScreen(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.height(6.dp))
        AmicaBackButton(onClick = onBackClick)

        if (contact == null) {
            status()
            ContactsState(
                icon = Icons.Outlined.People,
                title = "Contact unavailable",
                message = "Return to the contacts list."
            )
        } else {
            ContactDetailsContent(
                contact = contact,
                onEditClick = onEditClick,
                onDeleteClick = onDeleteClick,
                linkBusy = linkBusy,
                linkNotice = linkNotice,
                onLinkChange = onLinkChange,
                status = status,
                confirmingUnlink = confirmingUnlink
            )
        }
    }
}

@Composable
private fun ColumnScope.ContactDetailsContent(
    contact: ContactEntry,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    linkBusy: Boolean,
    linkNotice: String?,
    onLinkChange: (Boolean) -> Unit,
    status: @Composable ColumnScope.() -> Unit,
    confirmingUnlink: Boolean
) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            ContactAvatar(contact.name, size = 72.dp, fontSize = 26.sp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = contact.name,
                    style = AmicaText.Title.copy(fontSize = 24.sp, lineHeight = 30.sp),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                val added = formatContactDate(contact.createdAt)?.let { "Added $it" }
                val line = listOfNotNull(contact.relationship.ifBlank { null }, added)
                    .joinToString(" · ")
                if (line.isNotEmpty()) Text(line, style = AmicaText.Subtitle)
            }
        }
        ContactTypeLabels(types = contact.types)

        status()

        ContactsCard(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DetailCell("Phone", contact.phone, Modifier.weight(1f))
                DetailCell("Email", contact.email.ifBlank { "Not added" }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DetailCell(
                    "Location and documents",
                    if (contact.accessGiven) "Allowed" else "Not allowed",
                    Modifier.weight(1f)
                )
                DetailCell("Safe to stay", if (contact.safeToStay) "Yes" else "No", Modifier.weight(1f))
            }
            if (contact.updatedAt != contact.createdAt) {
                formatContactDate(contact.updatedAt)?.let {
                    Text("Updated $it", style = AmicaText.Caption)
                }
            }
        }

        ContactAppAccountCard(
            contactId = contact.id,
            linked = contact.linked,
            enabled = !linkBusy,
            notice = linkNotice,
            onLink = { onLinkChange(true) },
            onUnlink = { onLinkChange(false) },
            initiallyConfirming = confirmingUnlink
        )

        ContactsCard {
            ContactsCardHeading("Private notes")
            if (contact.privateNotes.isBlank()) {
                Text("No private notes yet.", style = AmicaText.Subtitle)
            } else {
                Text(contact.privateNotes, style = AmicaText.Body)
            }
        }

        AmicaPrimaryButton(text = "Edit contact", onClick = onEditClick)
        ContactsOutlinedButton(
            text = "Delete contact",
            onClick = onDeleteClick,
            color = AmicaBurntOrange
        )
}

@Composable
private fun DetailCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = AmicaText.Caption)
        Text(value, style = AmicaText.Body, fontWeight = FontWeight.Medium)
    }
}

// ---------------------------------------------------------
// SHARED SCREEN LAYOUT
// ---------------------------------------------------------

@Composable
private fun ContactsScreenLayout(
    title: String,
    onBackClick: () -> Unit,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    AmicaScreen(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AmicaTopBar(title = title, subtitle = subtitle, onBack = onBackClick)
        content()
    }
}

/** Date only, or null when the time wasn't recorded. */
private fun formatContactDate(value: Long): String? {
    if (value <= 0L) return null
    return DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(value))
}

// ---------------------------------------------------------
// PREVIEW DATA
// ---------------------------------------------------------

private fun previewContact(): ContactEntry = ContactEntry(
    id = "preview-1",
    name = "Sarah Lee",
    phone = "780-555-0100",
    email = "sarah@example.com",
    relationship = "Friend",
    types = setOf(ContactType.TRUSTED, ContactType.EMERGENCY),
    privateNotes = "Someone I can contact when I need support.",
    createdAt = 1792418400000L,
    updatedAt = 1792422000000L,
    accessGiven = true,
    safeToStay = true,
    linked = true
)

private val previewContacts = listOf(
    previewContact(),
    previewContact().copy(
        id = "preview-2",
        name = "Mom",
        relationship = "Family",
        phone = "780-555-0111",
        types = setOf(ContactType.EMERGENCY),
        linked = false
    ),
    previewContact().copy(
        id = "preview-3",
        name = "Dr. Amira Okonkwo-Fitzgerald",
        relationship = "Counsellor",
        phone = "780-555-0199",
        types = setOf(ContactType.SUPPORT),
        linked = false
    )
)

private fun previewCounts(list: List<ContactEntry>) = listOf(
    list.size,
    list.count { ContactType.TRUSTED in it.types },
    list.count { ContactType.EMERGENCY in it.types },
    list.count { ContactType.SUPPORT in it.types }
)

@Composable
private fun PreviewList(
    filter: Int = FILTER_ALL,
    query: String = "",
    all: List<ContactEntry> = previewContacts,
    loading: Boolean = false,
    loadError: String? = null,
    openMenuFor: String? = null,
    status: @Composable ColumnScope.() -> Unit = {}
) {
    AndroidAppTheme {
        ContactsListScreen(
            contacts = filterContacts(all, query, filter),
            counts = previewCounts(all),
            searchQuery = query,
            selectedFilter = filter,
            onSearchChange = {},
            onFilterChange = {},
            onBackClick = {},
            onAddClick = {},
            onContactClick = {},
            onEditClick = {},
            onDeleteClick = {},
            onSupportRequestsClick = {},
            loading = loading,
            loadError = loadError,
            addEnabled = !loading,
            status = status,
            openMenuFor = openMenuFor
        )
    }
}

// ---------------------------------------------------------
// PREVIEWS: LIST
// ---------------------------------------------------------

@Preview(name = "01 Contacts page", showBackground = true, widthDp = 412, heightDp = 892)
@Composable
private fun ContactsPagePreview() {
    AndroidAppTheme {
        val model = remember { ContactsViewModel() }
        ContactsPage(viewModel = model)
    }
}

@Preview(name = "02 List · all, linked and not", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun ListAllPreview() = PreviewList()

@Preview(name = "03 List · trusted", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
private fun ListTrustedPreview() = PreviewList(filter = 1)

@Preview(name = "04 List · emergency", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun ListEmergencyPreview() = PreviewList(filter = 2)

@Preview(name = "05 List · support, with requests card", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun ListSupportPreview() = PreviewList(filter = FILTER_SUPPORT)

@Preview(name = "06 List · menu open", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun ListMenuPreview() = PreviewList(openMenuFor = "preview-1")

@Preview(name = "07 List · delete error banner", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun ListBannerPreview() = PreviewList(
    status = {
        ContactsProgressLine("Saving changes…")
        ContactsBanner(
            "Couldn't reach the server. Check your connection and try again.",
            isError = true,
            onDismiss = {}
        )
    }
)

@Preview(name = "08 Empty · no contacts", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
private fun EmptyNonePreview() = PreviewList(all = emptyList())

@Preview(name = "09 Empty · filter", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
private fun EmptyFilterPreview() = PreviewList(all = previewContacts.drop(1).dropLast(1), filter = 1)

@Preview(name = "10 Empty · search", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
private fun EmptySearchPreview() = PreviewList(query = "zzz")

@Preview(name = "11 Loading", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
private fun LoadingPreview() = PreviewList(all = emptyList(), loading = true)

@Preview(name = "12 Load error", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
private fun LoadErrorPreview() = PreviewList(
    all = emptyList(),
    loadError = "You're offline. Check your connection and try again."
)

// ---------------------------------------------------------
// PREVIEWS: FORM
// ---------------------------------------------------------

@Composable
private fun PreviewEditor(
    contact: ContactEntry?,
    error: String? = null,
    busy: Boolean = false
) {
    AndroidAppTheme {
        ContactEditorScreen(
            name = contact?.name.orEmpty(),
            phone = contact?.phone.orEmpty(),
            email = contact?.email.orEmpty(),
            relationship = contact?.relationship.orEmpty(),
            types = contact?.types ?: emptySet(),
            privateNotes = contact?.privateNotes.orEmpty(),
            errorMessage = error,
            isEditing = contact != null,
            onNameChange = {},
            onPhoneChange = {},
            onEmailChange = {},
            onRelationshipChange = {},
            onTypeChange = { _, _ -> },
            onNotesChange = {},
            onBackClick = {},
            onSaveClick = {},
            busy = busy,
            accessGiven = contact?.accessGiven ?: false,
            safeToStay = contact?.safeToStay ?: false,
            status = { if (busy) ContactsProgressLine("Saving changes…") }
        )
    }
}

@Preview(name = "13 New contact", showBackground = true, widthDp = 412, heightDp = 1700)
@Composable
private fun NewContactPreview() = PreviewEditor(contact = null)

@Preview(name = "14 Edit contact", showBackground = true, widthDp = 412, heightDp = 1700)
@Composable
private fun EditContactPreview() = PreviewEditor(contact = previewContact())

@Preview(name = "15 Form · error", showBackground = true, widthDp = 412, heightDp = 1800)
@Composable
private fun EditorErrorPreview() = PreviewEditor(
    contact = null,
    error = "Select at least one contact type."
)

@Preview(name = "16 Form · saving", showBackground = true, widthDp = 412, heightDp = 1800)
@Composable
private fun EditorSavingPreview() = PreviewEditor(contact = previewContact(), busy = true)

// ---------------------------------------------------------
// PREVIEWS: DETAILS
// ---------------------------------------------------------

@Preview(name = "17 Details · linked", showBackground = true, widthDp = 412, heightDp = 1300)
@Composable
private fun DetailsLinkedPreview() {
    AndroidAppTheme {
        ContactDetailsScreen(
            contact = previewContact(),
            onBackClick = {},
            onEditClick = {},
            onDeleteClick = {},
            linkNotice = "Linked app account."
        )
    }
}

@Preview(name = "18 Details · not linked", showBackground = true, widthDp = 412, heightDp = 1300)
@Composable
private fun DetailsNotLinkedPreview() {
    AndroidAppTheme {
        ContactDetailsScreen(
            contact = previewContacts[1].copy(email = "", privateNotes = "", accessGiven = false, safeToStay = false),
            onBackClick = {},
            onEditClick = {},
            onDeleteClick = {}
        )
    }
}

@Preview(name = "19 Details · unlink confirmation", showBackground = true, widthDp = 412, heightDp = 1300)
@Composable
private fun DetailsUnlinkPreview() {
    AndroidAppTheme {
        ContactDetailsScreen(
            contact = previewContact(),
            onBackClick = {},
            onEditClick = {},
            onDeleteClick = {},
            confirmingUnlink = true
        )
    }
}

@Preview(name = "20 Details · unavailable", showBackground = true, widthDp = 412, heightDp = 600)
@Composable
private fun DetailsUnavailablePreview() {
    AndroidAppTheme {
        ContactDetailsScreen(contact = null, onBackClick = {}, onEditClick = {}, onDeleteClick = {})
    }
}

// ---------------------------------------------------------
// PREVIEWS: DIALOGS
// ---------------------------------------------------------

@Preview(name = "21 Discard dialog")
@Composable
private fun DiscardDialogPreview() {
    AndroidAppTheme { DiscardDialog(onDiscard = {}, onKeep = {}) }
}

@Preview(name = "22 Delete dialog with error")
@Composable
private fun DeleteDialogPreview() {
    AndroidAppTheme {
        DeleteContactDialog(
            name = "Sarah Lee",
            deleting = false,
            canDelete = true,
            error = "Couldn't reach the server. Check your connection and try again.",
            onDelete = {},
            onCancel = {}
        )
    }
}
