package com.example.androidapp.pages.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.androidapp.data.AdminRegionalResource
import com.example.androidapp.data.AdminResourceOptions
import com.example.androidapp.ui.components.AmicaDialog
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaDropdown
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaLoading
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaSwitchRow
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaTitle
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme

// Server limits for the optional fields (adminResources.js).
private const val MAX_WEBSITE = 2000
private const val MAX_PHONE = 60
private const val MAX_HOURS = 500
private const val MAX_REVIEWED = 100

/** Required fields the phone checks before saving, in screen order. */
private enum class ResourceField(val message: String) {
    NAME("Add a name"),
    CATEGORY("Choose a category"),
    DESCRIPTION("Add a description"),
    EXPECT("Add what to expect"),
    CONTACT("Pick at least one contact method")
}

/** Display-only copy of the view model's required check. */
private fun missingFields(draft: AdminRegionalResource): List<ResourceField> = buildList {
    if (draft.name.isBlank()) add(ResourceField.NAME)
    if (draft.need !in AdminResourceOptions.needs) add(ResourceField.CATEGORY)
    if (draft.summary.isBlank()) add(ResourceField.DESCRIPTION)
    if (draft.exampleProcess.isBlank()) add(ResourceField.EXPECT)
    if (draft.contactMethods.isEmpty() || draft.contactMethods.any { it !in AdminResourceOptions.contactMethods }) {
        add(ResourceField.CONTACT)
    }
}

/** The server's version-conflict message ("This resource changed since you opened it…"). */
private fun isVersionConflict(error: String?): Boolean =
    error != null && error.contains("changed", ignoreCase = true) && error.contains("Reload", ignoreCase = true)

@Composable
fun AdminRegionalResourcesPage(
    viewModel: AdminRegionalResourcesViewModel,
    onBack: () -> Unit
) {
    val state = viewModel.state
    val draft = state.draft

    var showDiscardDialog by remember { mutableStateOf(false) }
    var showReloadDialog by remember { mutableStateOf(false) }
    // Display only: field errors appear after a Save that failed the required check.
    var showValidation by remember { mutableStateOf(false) }
    var saveAttempts by remember { mutableIntStateOf(0) }
    // The view model has no way to clear "Resource saved.", so closing hides it here.
    var dismissedMessage by remember { mutableStateOf<String?>(null) }
    // After "Reload resource", reopen the same listing once the list is back.
    var reopenId by remember { mutableStateOf<String?>(null) }

    val goBack: () -> Unit = {
        if (!state.isSaving) {
            when {
                state.hasUnsavedChanges -> showDiscardDialog = true
                draft != null -> viewModel.closeEditor()
                else -> onBack()
            }
        }
    }

    // Block ordinary Back while saving. Global Quick Exit remains available.
    BackHandler { goBack() }

    LaunchedEffect(draft?.id) {
        showDiscardDialog = false
        showReloadDialog = false
        showValidation = false
    }

    LaunchedEffect(reopenId, state.isLoading, state.resources, state.draft) {
        val id = reopenId ?: return@LaunchedEffect
        if (!state.isLoading && state.draft == null) {
            state.resources.find { it.id == id }?.let { viewModel.edit(it) }
            reopenId = null
        }
    }

    RegionalResourcesContent(
        state = state,
        showValidation = showValidation,
        saveAttempts = saveAttempts,
        dismissedMessage = dismissedMessage,
        onBack = goBack,
        onRefresh = viewModel::refresh,
        onSelectRegion = viewModel::selectRegion,
        onEdit = viewModel::edit,
        onUpdateDraft = viewModel::updateDraft,
        onSave = {
            val current = state.draft
            showValidation = current != null && missingFields(current).isNotEmpty()
            saveAttempts++
            viewModel.save()
        },
        onDismissMessage = { dismissedMessage = state.message },
        onReloadResource = { showReloadDialog = true }
    )

    if (showDiscardDialog) {
        DiscardDialog(
            onDiscard = {
                showDiscardDialog = false
                viewModel.closeEditor()
            },
            onKeepEditing = { showDiscardDialog = false }
        )
    }

    if (showReloadDialog) {
        ReloadDialog(
            onReload = {
                showReloadDialog = false
                reopenId = state.draft?.id
                // Same path as discarding: close the editor, which reloads the list.
                viewModel.closeEditor()
            },
            onCancel = { showReloadDialog = false }
        )
    }
}

// ---------------------------------------------------------
// LAYOUT (no view model, so previews can draw it)
// ---------------------------------------------------------

@Composable
private fun RegionalResourcesContent(
    state: AdminRegionalResourcesUiState,
    showValidation: Boolean,
    saveAttempts: Int,
    dismissedMessage: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSelectRegion: (String) -> Unit,
    onEdit: (AdminRegionalResource) -> Unit,
    onUpdateDraft: (AdminRegionalResource) -> Unit,
    onSave: () -> Unit,
    onDismissMessage: () -> Unit,
    onReloadResource: () -> Unit
) {
    val draft = state.draft

    AmicaScreen(verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
        AdminPageHeader(
            title = "Regional resources",
            subtitle = "Edit the published listings people see on Resources.",
            onBack = onBack,
            backEnabled = !state.isSaving,
            backDescription = if (draft == null) "Admin dashboard" else "Back to resources",
            actions = {
                if (draft == null) {
                    IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh resources", tint = AmicaTeal)
                    }
                }
            }
        )

        if (draft == null) {
            ResourceList(
                state = state,
                dismissedMessage = dismissedMessage,
                onRefresh = onRefresh,
                onSelectRegion = onSelectRegion,
                onEdit = onEdit,
                onDismissMessage = onDismissMessage
            )
        } else {
            ResourceEditor(
                state = state,
                draft = draft,
                showValidation = showValidation,
                saveAttempts = saveAttempts,
                onUpdateDraft = onUpdateDraft,
                onCancel = onBack,
                onSave = onSave,
                onReloadResource = onReloadResource
            )
        }

        Spacer(Modifier.padding(bottom = 8.dp))
    }
}

private val RegionOptions = AdminResourceOptions.regions.map { (id, name) -> id to name }

@Composable
private fun DemoChip() {
    AdminChip("Demo · not real", fill = AmicaBurntOrange.copy(alpha = 0.14f), ink = AmicaBurntOrange)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResourceList(
    state: AdminRegionalResourcesUiState,
    dismissedMessage: String?,
    onRefresh: () -> Unit,
    onSelectRegion: (String) -> Unit,
    onEdit: (AdminRegionalResource) -> Unit,
    onDismissMessage: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
        // Show only the newer of "Resource saved." and a load error: a reload
        // after a save is the only way both exist, and the error is newer.
        if (state.error == null) {
            state.message?.takeIf { it != dismissedMessage }?.let {
                AdminBanner(it, isError = false, onDismiss = onDismissMessage)
            }
        }

        Text("Region", style = AmicaText.Label)
        AdminSegmentedControl(
            options = RegionOptions,
            selected = state.regionId,
            enabled = !state.isLoading,
            onSelect = onSelectRegion
        )

        when {
            state.isLoading -> AdminCard { AmicaLoading(text = "Loading resources…") }

            state.error != null -> ErrorCard(
                message = state.error,
                retryEnabled = !state.isLoading,
                onRetry = onRefresh
            )

            state.resources.isEmpty() -> AdminCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AmicaIconBlock(Icons.Outlined.SearchOff)
                    Text("No published resources yet", style = AmicaText.CardTitle)
                    Text("Nothing is published in this region.", style = AmicaText.Subtitle)
                }
            }

            else -> state.resources.forEach { resource ->
                val name = resource.name.ifBlank { "Unnamed resource" }
                AdminCard(
                    onClick = { onEdit(resource) },
                    padding = 12.dp,
                    enabled = !state.isLoading,
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = buildString {
                            append(name)
                            if (resource.isDemo) append(". Demo listing, not a real service")
                            append(". Edit $name")
                        }
                        semanticsOnClick(label = "Edit $name") {
                            onEdit(resource)
                            true
                        }
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(name, style = AmicaText.CardTitle)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AdminChip(AdminResourceOptions.needs[resource.need] ?: "No category")
                                if (resource.isDemo) DemoChip()
                            }
                            if (resource.summary.isNotBlank()) {
                                Text(
                                    resource.summary,
                                    style = AmicaText.CardBody,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = AmicaTeal)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResourceEditor(
    state: AdminRegionalResourcesUiState,
    draft: AdminRegionalResource,
    showValidation: Boolean,
    saveAttempts: Int,
    onUpdateDraft: (AdminRegionalResource) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    onReloadResource: () -> Unit
) {
    val enabled = !state.isSaving
    val missing = if (showValidation) missingFields(draft) else emptyList()
    fun errorFor(field: ResourceField) = field in missing

    val requesters = remember { ResourceField.entries.associateWith { BringIntoViewRequester() } }
    val bannerRequester = remember { BringIntoViewRequester() }

    // After Save: scroll to the first missing field, or to the error banner above Save.
    LaunchedEffect(saveAttempts, state.error) {
        if (state.error == null) return@LaunchedEffect
        val first = missing.firstOrNull()
        if (first != null) requesters.getValue(first).bringIntoView() else bannerRequester.bringIntoView()
    }

    Column(verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
        AmicaTitle(
            (state.original?.name ?: draft.name).ifBlank { "Unnamed resource" },
            Modifier.semantics { heading() }
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AdminChip(AdminResourceOptions.regions[state.regionId].orEmpty())
            if (draft.isDemo) DemoChip()
        }

        // DETAILS
        AdminCard(padding = 12.dp, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardHeading("Details")
            AmicaTextField(
                value = draft.name,
                onValueChange = { onUpdateDraft(draft.copy(name = it)) },
                label = "Name (required)",
                enabled = enabled,
                singleLine = true,
                isError = errorFor(ResourceField.NAME),
                errorMessage = ResourceField.NAME.message,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.bringIntoViewRequester(requesters.getValue(ResourceField.NAME))
            )
            Column(Modifier.bringIntoViewRequester(requesters.getValue(ResourceField.CATEGORY))) {
                ResourceDropdown(
                    label = "Category (required)",
                    selected = draft.need,
                    options = AdminResourceOptions.needs,
                    enabled = enabled,
                    onSelected = { onUpdateDraft(draft.copy(need = it)) }
                )
                if (errorFor(ResourceField.CATEGORY)) FieldError(ResourceField.CATEGORY.message)
            }
            AmicaTextField(
                value = draft.summary,
                onValueChange = { onUpdateDraft(draft.copy(summary = it)) },
                label = "Description (required)",
                enabled = enabled,
                singleLine = false,
                minLines = 3,
                isError = errorFor(ResourceField.DESCRIPTION),
                errorMessage = ResourceField.DESCRIPTION.message,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.bringIntoViewRequester(requesters.getValue(ResourceField.DESCRIPTION))
            )
            AmicaTextField(
                value = draft.exampleProcess,
                onValueChange = { onUpdateDraft(draft.copy(exampleProcess = it)) },
                label = "What to expect (required)",
                enabled = enabled,
                singleLine = false,
                minLines = 3,
                isError = errorFor(ResourceField.EXPECT),
                errorMessage = ResourceField.EXPECT.message,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.bringIntoViewRequester(requesters.getValue(ResourceField.EXPECT))
            )
        }

        // HOW TO REACH THEM
        AdminCard(padding = 12.dp, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardHeading("How to reach them")
            Column(Modifier.bringIntoViewRequester(requesters.getValue(ResourceField.CONTACT))) {
                Text("Contact methods (required)", style = AmicaText.Label)
                AdminResourceOptions.contactMethods.forEach { (id, label) ->
                    val checked = id in draft.contactMethods
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = AmicaDimens.MinTouchTarget)
                            .toggleable(
                                value = checked,
                                enabled = enabled,
                                role = Role.Checkbox,
                                onValueChange = { nowChecked ->
                                    val updated = if (nowChecked) {
                                        (draft.contactMethods + id).distinct()
                                    } else {
                                        draft.contactMethods - id
                                    }
                                    onUpdateDraft(draft.copy(contactMethods = updated))
                                }
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = null,
                            enabled = enabled,
                            colors = CheckboxDefaults.colors(
                                checkedColor = AmicaTeal,
                                uncheckedColor = AmicaMutedInk,
                                checkmarkColor = Color.White
                            )
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(label, style = AmicaText.Body)
                    }
                }
                if (errorFor(ResourceField.CONTACT)) FieldError(ResourceField.CONTACT.message)
            }
            CountedField(
                value = draft.websiteUrl,
                onChange = { onUpdateDraft(draft.copy(websiteUrl = it)) },
                label = "Website",
                placeholder = "https://",
                max = MAX_WEBSITE,
                enabled = enabled,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri)
            )
            CountedField(
                value = draft.phoneNumber,
                onChange = { onUpdateDraft(draft.copy(phoneNumber = it)) },
                label = "Phone number",
                max = MAX_PHONE,
                enabled = enabled,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Phone)
            )
        }

        // AVAILABILITY
        AdminCard(padding = 12.dp, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardHeading("Availability")
            AmicaSwitchRow(
                title = "Open 24/7",
                subtitle = "Shows a 24/7 badge and appears under the \"24/7 only\" filter.",
                checked = draft.open24x7,
                onCheckedChange = { onUpdateDraft(draft.copy(open24x7 = it)) },
                enabled = enabled
            )
            CountedField(
                value = draft.hoursNote,
                onChange = { onUpdateDraft(draft.copy(hoursNote = it)) },
                label = "Hours",
                max = MAX_HOURS,
                enabled = enabled,
                singleLine = false,
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            )
            CountedField(
                value = draft.lastReviewed,
                onChange = { onUpdateDraft(draft.copy(lastReviewed = it)) },
                label = "Last reviewed",
                placeholder = "For example, Nov 2026",
                max = MAX_REVIEWED,
                enabled = enabled
            )
            Text(
                "Only change \"Last reviewed\" when the resource information has actually been checked.",
                style = AmicaText.CardBody
            )
        }

        // Errors just above Save, scrolled into view.
        state.error?.let { error ->
            AdminBanner(
                text = error,
                isError = true,
                modifier = Modifier.bringIntoViewRequester(bannerRequester),
                actionLabel = if (isVersionConflict(error) && enabled) "Reload resource" else null,
                onAction = onReloadResource
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AdminOutlinedButton(
                text = "Cancel",
                onClick = onCancel,
                enabled = enabled,
                modifier = Modifier.weight(1f)
            )
            AmicaPrimaryButton(
                text = if (state.isSaving) "Saving…" else "Save changes",
                onClick = onSave,
                enabled = !state.isSaving && state.hasUnsavedChanges,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CardHeading(text: String) {
    Text(text, style = AmicaText.CardTitle, modifier = Modifier.semantics { heading() })
}

@Composable
private fun FieldError(text: String) {
    Text(
        text,
        style = AmicaText.Caption,
        color = AmicaBurntOrange,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = 4.dp)
    )
}

/** Optional field with an "N / max" counter. The counter only informs; the server enforces. */
@Composable
private fun CountedField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    max: Int,
    enabled: Boolean,
    placeholder: String? = null,
    singleLine: Boolean = true,
    keyboard: KeyboardOptions = KeyboardOptions.Default
) {
    val over = value.trim().length > max
    AmicaTextField(
        value = value,
        onValueChange = onChange,
        label = label,
        enabled = enabled,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        placeholder = placeholder,
        isError = over,
        errorMessage = "${value.trim().length} / $max · Too long",
        supportingText = "${value.trim().length} / $max",
        keyboardOptions = keyboard
    )
}

@Composable
private fun ResourceDropdown(
    label: String,
    selected: String,
    options: Map<String, String>,
    enabled: Boolean,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    AmicaDropdown(
        label = label,
        value = options[selected] ?: "Select an option",
        expanded = expanded && enabled,
        onExpandedChange = { expanded = it },
        enabled = enabled
    ) {
        options.forEach { (id, name) ->
            DropdownMenuItem(
                text = { Text(name, style = AmicaText.Body) },
                onClick = {
                    expanded = false
                    onSelected(id)
                }
            )
        }
    }
}

// AmicaDialog applies trackPrivacyInteraction() and PrivacyDialogFocus().

@Composable
private fun DiscardDialog(onDiscard: () -> Unit, onKeepEditing: () -> Unit) {
    AmicaDialog(
        title = "Discard changes?",
        onDismissRequest = onKeepEditing,
        confirmButton = {
            AmicaTextButton(onClick = onDiscard, contentColor = AmicaBurntOrange) { Text("Discard") }
        },
        dismissButton = {
            AmicaTextButton(onClick = onKeepEditing) { Text("Keep editing") }
        }
    ) {
        Text("Your unsaved edits will be lost.", style = AmicaText.Body)
    }
}

@Composable
private fun ReloadDialog(onReload: () -> Unit, onCancel: () -> Unit) {
    AmicaDialog(
        title = "Reload this resource?",
        onDismissRequest = onCancel,
        confirmButton = {
            AmicaTextButton(onClick = onReload, contentColor = AmicaBurntOrange) { Text("Reload") }
        },
        dismissButton = {
            AmicaTextButton(onClick = onCancel) { Text("Keep editing") }
        }
    ) {
        Text(
            "Your unsaved edits will be lost, and you'll see the latest saved version.",
            style = AmicaText.Body
        )
    }
}

// ---------------------------------------------------------
// PREVIEWS (fake state, no view model)
// ---------------------------------------------------------

private val previewResources = listOf(
    AdminRegionalResource(
        id = "r1", version = "1:0", isDemo = false, name = "Safe Harbour Shelter", need = "HOUSING",
        summary = "Emergency and short-term housing for people leaving unsafe homes, with staff on site around the clock.",
        exampleProcess = "Call ahead if you can. Staff will ask a few questions and find you a bed.",
        contactMethods = listOf("PHONE", "IN_PERSON"), websiteUrl = "https://example.org",
        phoneNumber = "780-555-0100", hoursNote = "24 hours", lastReviewed = "Nov 2026", open24x7 = true
    ),
    AdminRegionalResource(
        id = "r2", version = "1:0", isDemo = true, name = "Example Talk Line", need = "CONVERSATION",
        summary = "A fictional service used to show how listings look.",
        exampleProcess = "Text to start a chat.", contactMethods = listOf("TEXT"),
        websiteUrl = "", phoneNumber = "", hoursNote = "", lastReviewed = ""
    )
)

@Composable
private fun Preview(
    state: AdminRegionalResourcesUiState,
    showValidation: Boolean = false
) {
    AndroidAppTheme {
        RegionalResourcesContent(
            state = state,
            showValidation = showValidation,
            saveAttempts = 0,
            dismissedMessage = null,
            onBack = {}, onRefresh = {}, onSelectRegion = {}, onEdit = {},
            onUpdateDraft = {}, onSave = {}, onDismissMessage = {}, onReloadResource = {}
        )
    }
}

@Preview(name = "01 Resources · list", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun ResourcesListPreview() = Preview(
    AdminRegionalResourcesUiState(resources = previewResources, message = "Resource saved.")
)

@Preview(name = "02 Resources · empty", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
private fun ResourcesEmptyPreview() = Preview(AdminRegionalResourcesUiState(regionId = "CA-BC"))

@Preview(name = "03 Resources · editor", showBackground = true, widthDp = 412, heightDp = 2000)
@Composable
private fun ResourcesEditorPreview() = Preview(
    AdminRegionalResourcesUiState(
        resources = previewResources,
        original = previewResources[0],
        draft = previewResources[0].copy(hoursNote = "24 hours, every day")
    )
)

@Preview(name = "04 Resources · editor, missing fields", showBackground = true, widthDp = 412, heightDp = 2100)
@Composable
private fun ResourcesMissingPreview() {
    val broken = previewResources[1].copy(name = "", summary = "", contactMethods = emptyList())
    Preview(
        AdminRegionalResourcesUiState(
            resources = previewResources,
            original = previewResources[1],
            draft = broken,
            error = "Enter the required details, category, and contact methods."
        ),
        showValidation = true
    )
}

@Preview(name = "05 Resources · version conflict", showBackground = true, widthDp = 412, heightDp = 2000)
@Composable
private fun ResourcesConflictPreview() = Preview(
    AdminRegionalResourcesUiState(
        resources = previewResources,
        original = previewResources[0],
        draft = previewResources[0].copy(hoursNote = "Weekdays"),
        error = "This resource changed since you opened it. Reload before saving."
    )
)

@Preview(name = "06 Resources · reload dialog", showBackground = true, widthDp = 412, heightDp = 400)
@Composable
private fun ResourcesReloadDialogPreview() {
    AndroidAppTheme { ReloadDialog(onReload = {}, onCancel = {}) }
}

@Preview(name = "07 Resources · discard dialog", showBackground = true, widthDp = 412, heightDp = 400)
@Composable
private fun ResourcesDiscardDialogPreview() {
    AndroidAppTheme { DiscardDialog(onDiscard = {}, onKeepEditing = {}) }
}
