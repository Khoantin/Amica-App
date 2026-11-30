package com.example.androidapp.pages.guidance

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.androidapp.data.EmergencyGuide
import com.example.androidapp.data.EmergencyGuideContent
import com.example.androidapp.pages.admin.AdminPageHeader
import com.example.androidapp.pages.admin.AdminCard
import com.example.androidapp.pages.admin.AccountStatusStyle
import com.example.androidapp.pages.admin.ErrorCard
import com.example.androidapp.pages.admin.RoleChip
import com.example.androidapp.pages.admin.StatusBadge
import com.example.androidapp.ui.components.AmicaDialog
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaLoading
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme
import java.util.UUID

// Messages from the view model that this page reacts to.
private const val SAVED_MESSAGE = "Draft saved. Readers still see the published version."
private const val UNCONFIRMED_PREFIX = "The result could not be confirmed"

private const val MAX_TITLE = 120
private const val MAX_SUMMARY = 1000
private const val MAX_STEPS_TEXT = 12012
private const val MAX_SCENARIO = 2000
private const val MAX_STEPS = 12
private const val MAX_STEP_LENGTH = 1000

private val AudienceOptions = listOf(
    "user" to "Users",
    "support" to "Support",
    "both" to "Everyone"
)

private fun audienceLabel(audience: String): String = when (audience) {
    "user" -> "Users"
    "support" -> "Support workers"
    else -> "Everyone"
}

/**
 * What the server's publish check would refuse, for display only: a summary,
 * at least one step and a practice example, each non-blank after trimming.
 */
internal fun missingForPublish(content: EmergencyGuideContent): List<String> = buildList {
    if (content.summary.isBlank()) add("a summary")
    if (content.steps.none { it.isNotBlank() }) add("at least one step")
    if (content.practiceScenario.isBlank()) add("a practice example")
}

/** "Add a summary and a practice example before publishing." */
internal fun missingMessage(missing: List<String>): String {
    val parts = when (missing.size) {
        1 -> missing[0]
        else -> missing.dropLast(1).joinToString(", ") + " and " + missing.last()
    }
    return "Add $parts before publishing."
}

/** The editor's fields, as typed. */
private data class EditorFields(
    val title: String = "",
    val summary: String = "",
    val audience: String = "both",
    val stepsText: String = "",
    val scenario: String = ""
) {
    // Same one-step-per-line conversion as before: trimmed, blank lines dropped.
    fun steps(): List<String> = stepsText.lines().map { it.trim() }.filter { it.isNotEmpty() }

    fun toContent() = EmergencyGuideContent(
        title = title,
        summary = summary,
        audience = audience,
        steps = steps(),
        practiceScenario = scenario
    )

    companion object {
        fun from(content: EmergencyGuideContent) = EditorFields(
            title = content.title,
            summary = content.summary,
            audience = content.audience,
            stepsText = content.steps.joinToString("\n"),
            scenario = content.practiceScenario
        )
    }
}

@Composable
fun AdminEmergencyGuidancePage(
    viewModel: EmergencyGuidanceViewModel,
    onBack: () -> Unit
) {
    LaunchedEffect(viewModel) {
        viewModel.start(asAdmin = true)
    }

    // Clears local drafts and previews when authentication changes.
    key(viewModel.state.sessionVersion) {
        AdminGuidanceContent(viewModel, onBack)
    }
}

@Composable
private fun AdminGuidanceContent(
    viewModel: EmergencyGuidanceViewModel,
    onBack: () -> Unit
) {
    val state = viewModel.state

    var editor by remember { mutableStateOf<EmergencyGuide?>(null) }
    var fields by remember { mutableStateOf(EditorFields()) }

    var preview by remember { mutableStateOf<EmergencyGuide?>(null) }
    var withdrawal by remember { mutableStateOf<EmergencyGuide?>(null) }
    var confirmDiscard by remember { mutableStateOf(false) }

    // Display only: which guide the last Save was for, and whether back was
    // pressed mid-save.
    var lastSavedGuideId by remember { mutableStateOf<String?>(null) }
    var backWhileSaving by remember { mutableStateOf(false) }
    // Which guide the last Publish press was for, so a failure can offer "Edit draft".
    var lastPublishGuideId by remember { mutableStateOf<String?>(null) }

    val busy = state.isLoading || state.isSaving

    val original = editor?.content
    val dirty = original != null && fields != EditorFields.from(original)

    fun openEditor(guide: EmergencyGuide) {
        lastPublishGuideId = null
        editor = guide
        fields = EditorFields.from(guide.content)
        confirmDiscard = false
        viewModel.clearMessages()
    }

    val handleBack: () -> Unit = {
        when {
            // Never leave mid-save; say so instead of ignoring the press.
            state.isSaving -> backWhileSaving = true
            confirmDiscard -> confirmDiscard = false
            withdrawal != null -> withdrawal = null
            preview != null -> preview = null
            editor != null && dirty -> confirmDiscard = true
            editor != null -> editor = null
            else -> onBack()
        }
    }

    BackHandler(onBack = handleBack)

    LaunchedEffect(state.isSaving) {
        if (!state.isSaving) backWhileSaving = false
    }

    // Only confirmed successful mutations close the current editor.
    var previousCompleted by remember {
        mutableStateOf(state.completedChanges)
    }

    LaunchedEffect(state.completedChanges) {
        if (state.completedChanges != previousCompleted) {
            previousCompleted = state.completedChanges
            editor = null
            preview = null
            withdrawal = null
            confirmDiscard = false
        }
    }

    // "Preview and publish" on the save banner: the reloaded guide, so the
    // preview is of the saved draft and its latest revision.
    val savedGuide = lastSavedGuideId
        ?.takeIf { state.success == SAVED_MESSAGE && !busy && editor == null && preview == null }
        ?.let { id -> state.guides.find { it.id == id } }

    // "Edit draft" on a failed publish, only while that guide is still loaded.
    val failedPublishGuide = lastPublishGuideId
        ?.takeIf { state.error != null && !state.isSaving }
        ?.let { id -> state.guides.find { it.id == id } }

    AdminGuidanceScaffold(
        state = state,
        backWhileSaving = backWhileSaving,
        errorAction = failedPublishGuide?.let { guide ->
            "Edit draft" to {
                preview = null
                openEditor(guide)
            }
        },
        backEnabled = true,
        showRefresh = editor == null && preview == null,
        onBack = handleBack,
        onRefresh = { viewModel.refresh() },
        onDismissMessages = { viewModel.clearMessages() },
        showErrorBanner = !(editor == null && preview == null && state.guides.isEmpty() && !busy),
        successAction = savedGuide?.let { guide ->
            "Preview and publish" to {
                viewModel.clearMessages()
                preview = guide
            }
        }
    ) {
        val currentPreview = preview
        val currentEditor = editor

        when {
            currentPreview != null -> PublishPreview(
                guide = currentPreview,
                busy = busy,
                onPublish = {
                    lastPublishGuideId = currentPreview.id
                    viewModel.publish(currentPreview)
                },
                onEditDraft = {
                    preview = null
                    openEditor(currentPreview)
                },
                onBackWithoutPublishing = { preview = null }
            )

            currentEditor != null -> GuideEditor(
                isNew = currentEditor.revision == 0L,
                fields = fields,
                busy = busy,
                isSaving = state.isSaving,
                showUnconfirmedHint = state.error?.startsWith(UNCONFIRMED_PREFIX) == true,
                onFieldsChange = { fields = it },
                onCancel = {
                    if (dirty) confirmDiscard = true else editor = null
                },
                onSave = {
                    lastPublishGuideId = null
                    lastSavedGuideId = currentEditor.id
                    viewModel.save(
                        id = currentEditor.id,
                        revision = currentEditor.revision,
                        content = fields.toContent()
                    )
                }
            )

            else -> GuideLibrary(
                state = state,
                busy = busy,
                onCreate = {
                    openEditor(
                        EmergencyGuide(
                            id = UUID.randomUUID().toString(),
                            content = EmergencyGuideContent()
                        )
                    )
                },
                onRetry = { viewModel.refresh() },
                onEdit = { openEditor(it) },
                onPreview = {
                    lastPublishGuideId = null
                    viewModel.clearMessages()
                    preview = it
                },
                onWithdraw = {
                    lastPublishGuideId = null
                    viewModel.clearMessages()
                    withdrawal = it
                }
            )
        }
    }

    if (confirmDiscard) {
        DiscardDialog(
            onDiscard = {
                confirmDiscard = false
                editor = null
            },
            onKeepEditing = { confirmDiscard = false }
        )
    }

    withdrawal?.let { guide ->
        WithdrawDialog(
            guide = guide,
            busy = busy,
            error = state.error,
            onWithdraw = { viewModel.withdraw(guide) },
            onKeep = { withdrawal = null }
        )
    }
}

// ---------------------------------------------------------
// LAYOUT PIECES (no view model, so previews can draw them)
// ---------------------------------------------------------

@Composable
private fun AdminGuidanceScaffold(
    state: EmergencyGuidanceState,
    backWhileSaving: Boolean,
    errorAction: Pair<String, () -> Unit>? = null,
    backEnabled: Boolean,
    showRefresh: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onDismissMessages: () -> Unit,
    showErrorBanner: Boolean,
    successAction: Pair<String, () -> Unit>?,
    content: @Composable () -> Unit
) {
    AmicaScreen(verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
        AdminPageHeader(
            title = "Emergency guidance",
            subtitle = "Guides for users and support workers. This page doesn't send alerts.",
            onBack = onBack,
            backEnabled = backEnabled,
            backDescription = "Admin dashboard",
            actions = {
                if (showRefresh) {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !(state.isLoading || state.isSaving)
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh guides", tint = AmicaTeal)
                    }
                }
            }
        )

        if (state.isSaving) {
            GuideProgressLine("Saving changes…")
        }

        if (backWhileSaving) {
            GuideBanner("Saving… please wait.", isError = false)
        }

        state.error?.takeIf { showErrorBanner }?.let {
            GuideBanner(
                it,
                isError = true,
                onDismiss = onDismissMessages,
                actionLabel = errorAction?.first,
                onAction = errorAction?.second
            )
        }

        state.success?.let {
            GuideBanner(
                it,
                isError = false,
                onDismiss = onDismissMessages,
                actionLabel = successAction?.first,
                onAction = successAction?.second
            )
        }

        Spacer(Modifier.height(4.dp))

        content()

        Spacer(Modifier.height(8.dp))
    }
}

private fun statusStyle(guide: EmergencyGuide): AccountStatusStyle = when {
    !guide.isPublished -> AccountStatusStyle(
        "Draft", AmicaMutedInk.copy(alpha = 0.12f), AmicaMutedInk, AmicaMutedInk
    )
    guide.hasUnpublishedChanges -> AccountStatusStyle(
        "Published · unsaved changes", AmicaPeach, AmicaBurntOrange, AmicaBurntOrange
    )
    else -> AccountStatusStyle(
        "Published", AmicaTeal.copy(alpha = 0.12f), AmicaTeal, AmicaTeal
    )
}

@Composable
private fun GuideLibrary(
    state: EmergencyGuidanceState,
    busy: Boolean,
    onCreate: () -> Unit,
    onRetry: () -> Unit,
    onEdit: (EmergencyGuide) -> Unit,
    onPreview: (EmergencyGuide) -> Unit,
    onWithdraw: (EmergencyGuide) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
        AmicaPrimaryButton(
            text = "+ Create guide",
            onClick = onCreate,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        )

        when {
            state.isLoading -> GuideCard { AmicaLoading(text = "Loading guides…") }

            state.guides.isEmpty() && state.error != null && !state.isSaving -> ErrorCard(
                message = state.error,
                retryEnabled = !busy,
                onRetry = onRetry
            )

            state.guides.isEmpty() && !busy -> GuideStateCard(
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                title = "No guides yet",
                message = "Create your first draft."
            )

            else -> state.guides.forEach { guide ->
                AdminGuideCard(
                    guide = guide,
                    busy = busy,
                    onEdit = { onEdit(guide) },
                    onPreview = { onPreview(guide) },
                    onWithdraw = { onWithdraw(guide) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminGuideCard(
    guide: EmergencyGuide,
    busy: Boolean,
    onEdit: () -> Unit,
    onPreview: () -> Unit,
    onWithdraw: () -> Unit
) {
    AdminCard(padding = 12.dp, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(guide.content.title.ifBlank { "Untitled guide" }, style = AmicaText.CardTitle)

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusBadge(statusStyle(guide))
            if (missingForPublish(guide.content).isNotEmpty()) {
                GuideChip("Incomplete", fill = AmicaMutedInk.copy(alpha = 0.12f), ink = AmicaMutedInk)
            }
            GuideChip(audienceLabel(guide.content.audience), fill = AmicaTeal.copy(alpha = 0.12f))
        }

        guide.lastReviewedAtMillis?.let {
            Text("Last reviewed ${guideDate(it)}", style = AmicaText.CardBody)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GuideOutlinedButton("Edit", onClick = onEdit, enabled = !busy, modifier = Modifier.weight(1f))
            GuideOutlinedButton("Preview", onClick = onPreview, enabled = !busy, modifier = Modifier.weight(1f))
        }

        if (guide.isPublished) {
            AmicaTextButton(
                onClick = onWithdraw,
                enabled = !busy,
                contentColor = AmicaBurntOrange,
                modifier = Modifier.align(Alignment.End)
            ) { Text("Withdraw") }
        }
    }
}

@Composable
private fun GuideEditor(
    isNew: Boolean,
    fields: EditorFields,
    busy: Boolean,
    isSaving: Boolean,
    showUnconfirmedHint: Boolean,
    onFieldsChange: (EditorFields) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    val steps = fields.steps()
    val tooManySteps = steps.size > MAX_STEPS
    val longStep = steps.any { it.length > MAX_STEP_LENGTH }

    Column(verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
        Text(if (isNew) "New guide" else "Edit draft", style = AmicaText.Section)
        Text("Saving changes the draft only. Readers see it after you publish.", style = AmicaText.Subtitle)

        AdminCard(padding = 12.dp, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Guide details", style = AmicaText.CardTitle)
            AmicaTextField(
                value = fields.title,
                onValueChange = { if (it.length <= MAX_TITLE) onFieldsChange(fields.copy(title = it)) },
                enabled = !busy,
                label = "Title",
                singleLine = true,
                supportingText = "${fields.title.length} / $MAX_TITLE",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            )
            AmicaTextField(
                value = fields.summary,
                onValueChange = { if (it.length <= MAX_SUMMARY) onFieldsChange(fields.copy(summary = it)) },
                enabled = !busy,
                label = "Summary",
                minLines = 2,
                singleLine = false,
                supportingText = "${fields.summary.length} / $MAX_SUMMARY",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            )
        }

        AdminCard(padding = 12.dp, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Audience", style = AmicaText.CardTitle)
            GuideSegmentedControl(
                options = AudienceOptions,
                selected = fields.audience,
                enabled = !busy,
                onSelect = { onFieldsChange(fields.copy(audience = it)) }
            )
        }

        AdminCard(padding = 12.dp, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Guide content", style = AmicaText.CardTitle)
            AmicaTextField(
                value = fields.stepsText,
                onValueChange = { if (it.length <= MAX_STEPS_TEXT) onFieldsChange(fields.copy(stepsText = it)) },
                enabled = !busy,
                label = "Steps, one per line",
                minLines = 5,
                singleLine = false,
                supportingText = "${steps.size} of $MAX_STEPS steps",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            )
            if (tooManySteps || longStep) {
                Text(
                    buildString {
                        if (tooManySteps) append("A guide can have at most $MAX_STEPS steps. ")
                        if (longStep) append("Each step can be at most $MAX_STEP_LENGTH characters. ")
                        append("Saving will be refused until this is fixed.")
                    },
                    style = AmicaText.CardBody,
                    color = AmicaBurntOrange,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        AdminCard(padding = 12.dp, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Practice example", style = AmicaText.CardTitle)
            AmicaTextField(
                value = fields.scenario,
                onValueChange = { if (it.length <= MAX_SCENARIO) onFieldsChange(fields.copy(scenario = it)) },
                enabled = !busy,
                label = "Practice example",
                placeholder = "Use invented examples, not real case details.",
                minLines = 4,
                singleLine = false,
                supportingText = "${fields.scenario.length} / $MAX_SCENARIO",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            )
        }

        if (showUnconfirmedHint) {
            Text(
                "If a save can't be confirmed, go back to the library and refresh before trying again.",
                style = AmicaText.CardBody,
                color = AmicaBurntOrange
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GuideOutlinedButton(
                "Cancel",
                onClick = onCancel,
                enabled = !isSaving,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = AmicaDimens.ControlHeight)
            )
            AmicaPrimaryButton(
                text = "Save draft",
                onClick = onSave,
                enabled = !busy && fields.title.isNotBlank(),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PublishPreview(
    guide: EmergencyGuide,
    busy: Boolean,
    onPublish: () -> Unit,
    onEditDraft: () -> Unit,
    onBackWithoutPublishing: () -> Unit,
    initiallyReviewed: Boolean = false
) {
    val missing = missingForPublish(guide.content)
    // A fresh tick for each guide and revision shown.
    var reviewed by remember(guide.id, guide.revision) { mutableStateOf(initiallyReviewed) }

    Column(verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
        Text("Saved draft preview", style = AmicaText.Section)
        Text(
            "This is what readers will see. Publishing replaces the version they see now.",
            style = AmicaText.Subtitle
        )

        AdminCard(padding = 12.dp, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GuidancePreview(guide.content)
        }

        if (missing.isNotEmpty()) {
            GuideBanner(
                text = missingMessage(missing),
                isError = true,
                actionLabel = if (busy) null else "Edit draft",
                onAction = onEditDraft
            )
        } else Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = AmicaDimens.MinTouchTarget)
                .toggleable(
                    value = reviewed,
                    enabled = !busy,
                    role = Role.Checkbox,
                    onValueChange = { reviewed = it }
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = reviewed,
                onCheckedChange = null,
                enabled = !busy,
                colors = CheckboxDefaults.colors(
                    checkedColor = AmicaTeal,
                    uncheckedColor = AmicaMutedInk,
                    checkmarkColor = Color.White
                )
            )
            Spacer(Modifier.width(8.dp))
            Text("I've reviewed this, and the practice example is fictional.", style = AmicaText.Body)
        }

        AmicaPrimaryButton(
            text = "Publish guide",
            onClick = onPublish,
            enabled = !busy && reviewed && missing.isEmpty(),
            modifier = Modifier.fillMaxWidth()
        )

        GuideOutlinedButton(
            "Back without publishing",
            onClick = onBackWithoutPublishing,
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = AmicaDimens.ControlHeight)
        )
    }
}

// AmicaDialog applies trackPrivacyInteraction() and PrivacyDialogFocus().

@Composable
private fun DiscardDialog(onDiscard: () -> Unit, onKeepEditing: () -> Unit) {
    AmicaDialog(
        title = "Discard your changes?",
        onDismissRequest = onKeepEditing,
        confirmButton = {
            AmicaTextButton(onClick = onDiscard, contentColor = AmicaBurntOrange) { Text("Discard") }
        },
        dismissButton = {
            AmicaTextButton(onClick = onKeepEditing) { Text("Keep editing") }
        }
    ) {
        Text("The last saved draft stays as it is.", style = AmicaText.Body)
    }
}

@Composable
private fun WithdrawDialog(
    guide: EmergencyGuide,
    busy: Boolean,
    error: String?,
    onWithdraw: () -> Unit,
    onKeep: () -> Unit
) {
    AmicaDialog(
        title = "Withdraw '${guide.content.title.ifBlank { "Untitled guide" }}'?",
        onDismissRequest = { if (!busy) onKeep() },
        confirmButton = {
            AmicaTextButton(onClick = onWithdraw, enabled = !busy, contentColor = AmicaBurntOrange) {
                Text(if (busy) "Withdrawing…" else "Withdraw")
            }
        },
        dismissButton = {
            AmicaTextButton(onClick = onKeep, enabled = !busy) { Text("Keep published") }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "It will no longer appear in newly loaded guide lists, and your draft stays. " +
                    "Anyone already reading it may still see their copy until they refresh or leave.",
                style = AmicaText.Body
            )
            error?.let { GuideBanner(it, isError = true) }
        }
    }
}

// ---------------------------------------------------------
// PREVIEWS (fake state, no view model)
// ---------------------------------------------------------

private val AdminPreviewGuides = listOf(
    PreviewGuides[0].copy(hasUnpublishedChanges = true),
    PreviewGuides[1],
    EmergencyGuide(
        id = "draft",
        revision = 1,
        content = EmergencyGuideContent(title = "Safety planning basics", audience = "support")
    )
)

@Composable
private fun AdminPreview(
    state: EmergencyGuidanceState,
    backWhileSaving: Boolean = false,
    errorAction: Pair<String, () -> Unit>? = null,
    successAction: Pair<String, () -> Unit>? = null,
    content: @Composable () -> Unit
) {
    AndroidAppTheme {
        AdminGuidanceScaffold(
            state = state,
            backWhileSaving = backWhileSaving,
            errorAction = errorAction,
            backEnabled = true,
            showRefresh = true,
            onBack = {},
            onRefresh = {},
            onDismissMessages = {},
            showErrorBanner = true,
            successAction = successAction,
            content = content
        )
    }
}

@Composable
private fun LibraryFor(state: EmergencyGuidanceState) = GuideLibrary(
    state = state,
    busy = state.isLoading || state.isSaving,
    onCreate = {},
    onRetry = {},
    onEdit = {},
    onPreview = {},
    onWithdraw = {}
)

@Preview(name = "01 Admin · library, three statuses", showBackground = true, widthDp = 412, heightDp = 1300)
@Composable
private fun AdminLibraryPreview() {
    val state = EmergencyGuidanceState(guides = AdminPreviewGuides, success = SAVED_MESSAGE)
    AdminPreview(state, successAction = "Preview and publish" to {}) { LibraryFor(state) }
}

@Preview(name = "02 Admin · empty", showBackground = true, widthDp = 412, heightDp = 700)
@Composable
private fun AdminEmptyPreview() {
    val state = EmergencyGuidanceState()
    AdminPreview(state) { LibraryFor(state) }
}

@Preview(name = "03 Admin · editor, new, with warnings", showBackground = true, widthDp = 412, heightDp = 1500)
@Composable
private fun AdminEditorPreview() {
    val state = EmergencyGuidanceState(
        error = "The result could not be confirmed. Check your connection and reload before repeating the action."
    )
    AdminPreview(state) {
        GuideEditor(
            isNew = true,
            fields = EditorFields(
                title = "Leaving in a hurry",
                summary = "What to take and where to go.",
                audience = "both",
                stepsText = (1..13).joinToString("\n") { "Step $it" },
                scenario = ""
            ),
            busy = false,
            isSaving = false,
            showUnconfirmedHint = true,
            onFieldsChange = {},
            onCancel = {},
            onSave = {}
        )
    }
}

@Preview(name = "04 Admin · saving", showBackground = true, widthDp = 412, heightDp = 1300)
@Composable
private fun AdminSavingPreview() {
    val state = EmergencyGuidanceState(isSaving = true)
    AdminPreview(state, backWhileSaving = true) {
        GuideEditor(
            isNew = false,
            fields = EditorFields.from(PreviewGuides[0].content),
            busy = true,
            isSaving = true,
            showUnconfirmedHint = false,
            onFieldsChange = {},
            onCancel = {},
            onSave = {}
        )
    }
}

@Preview(name = "05 Admin · discard dialog", showBackground = true, widthDp = 412, heightDp = 400)
@Composable
private fun AdminDiscardPreview() {
    AndroidAppTheme { DiscardDialog(onDiscard = {}, onKeepEditing = {}) }
}

@Preview(name = "06 Admin · withdraw dialog", showBackground = true, widthDp = 412, heightDp = 500)
@Composable
private fun AdminWithdrawPreview() {
    AndroidAppTheme {
        WithdrawDialog(guide = PreviewGuides[0], busy = false, error = null, onWithdraw = {}, onKeep = {})
    }
}

@Preview(name = "07 Admin · preview with checkbox", showBackground = true, widthDp = 412, heightDp = 1600)
@Composable
private fun AdminPublishPreview() {
    AdminPreview(EmergencyGuidanceState(guides = AdminPreviewGuides)) {
        PublishPreview(
            guide = AdminPreviewGuides[0],
            busy = false,
            onPublish = {},
            onEditDraft = {},
            onBackWithoutPublishing = {},
            initiallyReviewed = true
        )
    }
}

@Preview(name = "08 Admin · preview with missing parts", showBackground = true, widthDp = 412, heightDp = 1300)
@Composable
private fun AdminPublishMissingPreview() {
    AdminPreview(EmergencyGuidanceState(guides = AdminPreviewGuides)) {
        PublishPreview(
            guide = AdminPreviewGuides[2],
            busy = false,
            onPublish = {},
            onEditDraft = {},
            onBackWithoutPublishing = {}
        )
    }
}

@Preview(name = "09 Admin · publish error with Edit draft", showBackground = true, widthDp = 412, heightDp = 1500)
@Composable
private fun AdminPublishErrorPreview() {
    val state = EmergencyGuidanceState(
        guides = AdminPreviewGuides,
        error = "Add at least one step before publishing."
    )
    AdminPreview(state, errorAction = "Edit draft" to {}) {
        PublishPreview(
            guide = AdminPreviewGuides[0],
            busy = false,
            onPublish = {},
            onEditDraft = {},
            onBackWithoutPublishing = {}
        )
    }
}

@Preview(name = "10 Admin · library card marked Incomplete", showBackground = true, widthDp = 412, heightDp = 600)
@Composable
private fun AdminIncompletePreview() {
    val state = EmergencyGuidanceState(guides = listOf(AdminPreviewGuides[2]))
    AdminPreview(state) { LibraryFor(state) }
}
