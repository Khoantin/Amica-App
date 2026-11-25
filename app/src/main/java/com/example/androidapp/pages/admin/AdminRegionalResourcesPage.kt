package com.example.androidapp.pages.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.androidapp.data.AdminResourceOptions
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaCardSurface
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaAlertDialog
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.components.AmicaDropdown
import androidx.compose.ui.tooling.preview.Preview
import com.example.androidapp.ui.theme.AndroidAppTheme

@Composable
fun AdminRegionalResourcesPage(
    viewModel: AdminRegionalResourcesViewModel,
    onBack: () -> Unit
) {
    val state = viewModel.state
    val draft = state.draft

    var showDiscardDialog by remember {
        mutableStateOf(false)
    }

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
    }

    if (showDiscardDialog) {
        AmicaAlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard changes?") },
            text = { Text("Your unsaved edits will be lost.") },
            confirmButton = {
                AmicaTextButton(
                    onClick = {
                        showDiscardDialog = false
                        viewModel.closeEditor()
                    }
                ) {
                    Text("Discard")
                }
            },
            dismissButton = {
                AmicaTextButton(
                    onClick = { showDiscardDialog = false }
                ) {
                    Text("Keep editing")
                }
            }
        )
    }

    AmicaScreen(
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AmicaTopBar(
            title = "Manage regional resources",
            onBack = goBack,
            backEnabled = !state.isSaving,
            backDescription = if (draft == null) "Back" else "Back to resources"
        )

        state.message?.let {
            Text(it, color = MaterialTheme.colorScheme.primary)
        }

        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        if (draft == null) {
            AdminResourceDropdown(
                label = "Region",
                selected = state.regionId,
                options = AdminResourceOptions.regions,
                enabled = !state.isLoading,
                onSelected = viewModel::selectRegion
            )

            Text(
                "Choose a published resource to edit. " +
                        "Saved changes appear on the user Resources page."
            )

            AmicaPrimaryButton(
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading,
                onClick = viewModel::refresh
            ) {
                Text("Refresh")
            }

            if (state.isLoading) {
                CircularProgressIndicator()
            } else if (state.error == null && state.resources.isEmpty()) {
                Text("No published resources found in this region.")
            }

            state.resources.forEach { resource ->
                AmicaCardSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            resource.name.ifBlank { "Unnamed resource" },
                            style = MaterialTheme.typography.titleMedium
                        )

                        if (resource.isDemo) {
                            Text("DEMO — fictional service")
                        }

                        Text(resource.summary)

                        AmicaTextButton(
                            onClick = { viewModel.edit(resource) }
                        ) {
                            Text("Edit resource")
                        }
                    }
                }
            }
        } else {
            Text(
                text = AdminResourceOptions.regions[state.regionId].orEmpty(),
                style = MaterialTheme.typography.titleMedium
            )

            if (draft.isDemo) {
                Text("DEMO — fictional service")
            }

            Text("Fields marked * are required.")

            ResourceEditorField(
                "Name *", draft.name, !state.isSaving
            ) {
                viewModel.updateDraft(draft.copy(name = it))
            }

            AdminResourceDropdown(
                label = "Category *",
                selected = draft.need,
                options = AdminResourceOptions.needs,
                enabled = !state.isSaving,
                onSelected = {
                    viewModel.updateDraft(draft.copy(need = it))
                }
            )

            ResourceEditorField(
                "Description *",
                draft.summary,
                !state.isSaving,
                multiline = true
            ) {
                viewModel.updateDraft(draft.copy(summary = it))
            }

            ResourceEditorField(
                "What to expect *",
                draft.exampleProcess,
                !state.isSaving,
                multiline = true
            ) {
                viewModel.updateDraft(draft.copy(exampleProcess = it))
            }

            Text("Contact methods *")

            AdminResourceOptions.contactMethods.forEach { (id, label) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = id in draft.contactMethods,
                        enabled = !state.isSaving,
                        onCheckedChange = { checked ->
                            val updated = if (checked) {
                                (draft.contactMethods + id).distinct()
                            } else {
                                draft.contactMethods - id
                            }

                            viewModel.updateDraft(
                                draft.copy(contactMethods = updated)
                            )
                        }
                    )
                    Text(label)
                }
            }

            ResourceEditorField(
                "Website (https://)",
                draft.websiteUrl,
                !state.isSaving
            ) {
                viewModel.updateDraft(draft.copy(websiteUrl = it))
            }

            ResourceEditorField(
                "Phone number", draft.phoneNumber, !state.isSaving
            ) {
                viewModel.updateDraft(draft.copy(phoneNumber = it))
            }

            ResourceEditorField(
                "Hours / availability", draft.hoursNote, !state.isSaving
            ) {
                viewModel.updateDraft(draft.copy(hoursNote = it))
            }

            ResourceEditorField(
                "Last reviewed", draft.lastReviewed, !state.isSaving
            ) {
                viewModel.updateDraft(draft.copy(lastReviewed = it))
            }

            Text(
                "Only change “Last reviewed” when the resource information " +
                        "has actually been checked.",
                style = MaterialTheme.typography.bodySmall
            )

            AmicaPrimaryButton(
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSaving && state.hasUnsavedChanges,
                onClick = viewModel::save
            ) {
                Text(if (state.isSaving) "Saving…" else "Save changes")
            }

            if (state.isSaving) {
                CircularProgressIndicator()
            }
        }
    }
}

@Composable
private fun ResourceEditorField(
    label: String,
    value: String,
    enabled: Boolean,
    multiline: Boolean = false,
    onChange: (String) -> Unit
) {
    AmicaTextField(
        value = value,
        onValueChange = onChange,
        label = label,
        enabled = enabled,
        singleLine = !multiline,
        minLines = if (multiline) 3 else 1
    )
}

@Composable
private fun AdminResourceDropdown(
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
                text = { Text(name) },
                onClick = {
                    expanded = false
                    onSelected(id)
                }
            )
        }
    }
}

@Preview(name = "Regional resource editor", showBackground = true, widthDp = 412, heightDp = 700)
@Composable
private fun AdminRegionalResourcesPreview() {
    AndroidAppTheme {
        AmicaScreen(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            AmicaTopBar(title = "Manage regional resources", onBack = {})
            AdminResourceDropdown(
                label = "Region",
                selected = AdminResourceOptions.regions.keys.first(),
                options = AdminResourceOptions.regions,
                enabled = true,
                onSelected = {}
            )
            ResourceEditorField("Name *", "Example service", true) {}
            ResourceEditorField("Description *", "", true, multiline = true) {}
        }
    }
}
