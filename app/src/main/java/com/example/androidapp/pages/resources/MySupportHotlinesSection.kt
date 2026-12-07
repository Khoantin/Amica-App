package com.example.androidapp.pages.resources

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.androidapp.data.SupportHotline
import com.example.androidapp.data.SupportHotlineRepository
import com.example.androidapp.data.toFriendlyFirestoreMessage
import com.example.androidapp.ui.components.AmicaLoading
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaSwitchRow
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaCream
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme

@Composable
internal fun MySupportHotlinesSection(
    uid: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onQuickExit: () -> Unit
) {
    key(uid) {
        MySupportHotlinesContent(uid, expanded, onExpandedChange, onQuickExit)
    }
}

@Composable
private fun MySupportHotlinesContent(
    uid: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onQuickExit: () -> Unit
) {
    val repository = remember { SupportHotlineRepository() }

    var hotlines by remember {
        mutableStateOf<List<SupportHotline>>(emptyList())
    }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(0) }
    var adding by remember { mutableStateOf(false) }

    DisposableEffect(uid, retry) {
        var disposed = false

        loading = true
        loadError = null
        hotlines = emptyList()

        val registration = repository.observeHotlines(uid) { result ->
            if (!disposed) {
                result.onSuccess {
                    hotlines = it
                    loading = false
                    loadError = null
                }.onFailure {
                    hotlines = emptyList()
                    loading = false
                    loadError = it.toFriendlyFirestoreMessage()
                }
            }
        }

        onDispose {
            disposed = true
            registration.remove()
        }
    }

    HotlinesCard(
        count = if (loading || loadError != null) null else hotlines.size,
        expanded = expanded,
        onExpandedChange = onExpandedChange
    ) {
        Text(
            text = "Save hotline names and numbers for your own reference.",
            style = AmicaText.Subtitle
        )

        if (adding) {
            HotlineEditor(
                title = "Add a support hotline",
                onCancel = { adding = false },
                onSave = { draft, complete ->
                    repository.addHotline(
                        uid = uid,
                        name = draft.name,
                        phoneNumber = draft.phoneNumber,
                        notes = draft.notes,
                        hoursNote = draft.hoursNote,
                        open24x7 = draft.open24x7,
                        onResult = complete
                    )
                },
                onSaved = { adding = false }
            )
        } else {
            AmicaSecondaryButton(modifier = Modifier.fillMaxWidth(), onClick = { adding = true }) {
                Text("Add hotline")
            }
        }

        when {
            loading -> {
                HotlinesLoading()
            }

            loadError != null -> {
                HotlinesError(
                    message = loadError.orEmpty(),
                    onRetry = { retry++ }
                )
            }

            hotlines.isEmpty() -> {
                HotlinesEmpty()
            }

            else -> {
                hotlines.forEach { hotline ->
                    key(hotline.id) {
                        SavedHotlineCard(
                            hotline = hotline,
                            onUpdate = { draft, complete ->
                                repository.updateHotline(
                                    uid = uid,
                                    hotlineId = hotline.id,
                                    name = draft.name,
                                    phoneNumber = draft.phoneNumber,
                                    notes = draft.notes,
                                    hoursNote = draft.hoursNote,
                                    open24x7 = draft.open24x7,
                                    onResult = complete
                                )
                            },
                            onDelete = { complete ->
                                repository.deleteHotline(
                                    uid = uid,
                                    hotlineId = hotline.id,
                                    onResult = complete
                                )
                            },
                            onQuickExit = onQuickExit
                        )
                    }
                }
            }
        }
    }
}

/** [count] is null until the hotlines have loaded. */
@Composable
private fun HotlinesCard(
    count: Int?,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    CollapsibleCard(
        title = if (count == null) {
            "My support hotlines"
        } else {
            "My support hotlines · $count"
        },
        icon = Icons.Outlined.Phone,
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        content = content
    )
}

@Composable
private fun HotlinesLoading() {
    AmicaLoading(text = "Loading your hotlines…")
}

@Composable
private fun HotlinesError(
    message: String,
    onRetry: () -> Unit
) {
    Text(
        message,
        color = AmicaBurntOrange
    )
    AmicaTextButton(onClick = onRetry) {
        Text("Retry")
    }
}

@Composable
private fun HotlinesEmpty() {
    Text(
        text = "You haven’t added any hotlines yet.",
        style = AmicaText.Subtitle
    )
}

@Composable
private fun HotlineEditor(
    title: String,
    initial: SupportHotline = SupportHotline(id = "", name = "", phoneNumber = "", notes = ""),
    onCancel: () -> Unit,
    onSave: (SupportHotline, (Result<Unit>) -> Unit) -> Unit,
    onSaved: () -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var phone by remember { mutableStateOf(initial.phoneNumber) }
    var notes by remember { mutableStateOf(initial.notes) }
    var hoursNote by remember { mutableStateOf(initial.hoursNote) }
    var open24x7 by remember { mutableStateOf(initial.open24x7) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val active = remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        active.value = true
        onDispose { active.value = false }
    }

    ResourceCard(fill = AmicaCream) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = AmicaText.CardTitle)

            AmicaTextField(
                value = name,
                onValueChange = {
                    if (it.length <= 100) name = it
                },
                label = "Hotline name",
                singleLine = true,
                enabled = !saving
            )

            AmicaTextField(
                value = phone,
                onValueChange = {
                    if (it.length <= 40) phone = it
                },
                label = "Phone number",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone
                ),
                singleLine = true,
                enabled = !saving
            )

            AmicaTextField(
                value = notes,
                onValueChange = {
                    if (it.length <= 1000) notes = it
                },
                label = "Notes (optional)",
                supportingText = "${notes.length}/1000",
                minLines = 2,
                maxLines = 4,
                enabled = !saving,
                singleLine = false
            )

            AmicaTextField(
                value = hoursNote,
                onValueChange = {
                    if (it.length <= SupportHotlineRepository.HOURS_MAX) hoursNote = it
                },
                label = "Hours (optional)",
                singleLine = true,
                enabled = !saving
            )

            AmicaSwitchRow(
                title = "Open 24/7",
                checked = open24x7,
                onCheckedChange = { open24x7 = it },
                enabled = !saving
            )

            error?.let {
                Text(it, color = AmicaBurntOrange)
            }

            if (saving) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Saving… An internet connection is required.")
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AmicaPrimaryButton(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    enabled = !saving,
                    onClick = {
                        saving = true
                        error = null

                        onSave(initial.copy(name = name, phoneNumber = phone, notes = notes,
                            hoursNote = hoursNote, open24x7 = open24x7)) { result ->
                            if (active.value) {
                                saving = false
                                result.onSuccess {
                                    onSaved()
                                }.onFailure {
                                    error = hotlineErrorMessage(it)
                                }
                            }
                        }
                    }
                ) {
                    Text(if (saving) "Saving…" else "Save hotline")
                }

                AmicaSecondaryButton(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    enabled = !saving,
                    onClick = onCancel
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}

@Composable
private fun SavedHotlineCard(
    hotline: SupportHotline,
    onUpdate: (SupportHotline, (Result<Unit>) -> Unit) -> Unit,
    onDelete: ((Result<Unit>) -> Unit) -> Unit,
    onQuickExit: () -> Unit
) {
    val context = LocalContext.current

    var editing by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }

    val active = remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        active.value = true
        onDispose { active.value = false }
    }

    // Clear a confirmation if the saved contact details change.
    LaunchedEffect(hotline.name, hotline.phoneNumber) {
        pendingAction = null
        actionError = null
    }

    if (editing) {
        HotlineEditor(
            title = "Edit support hotline",
            initial = hotline,
            onCancel = { editing = false },
            onSave = onUpdate,
            onSaved = { editing = false }
        )
    } else {
        ResourceCard(fill = AmicaCream) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    hotline.name,
                    style = AmicaText.CardTitle
                )

                Text(hotline.phoneNumber)

                if (hotline.open24x7) ResourceChip("24/7")

                if (hotline.hoursNote.isNotBlank()) {
                    Text(hotline.hoursNote, style = AmicaText.Caption)
                }

                if (hotline.notes.isNotBlank()) {
                    Text(hotline.notes)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AmicaSecondaryButton(
                        modifier = Modifier.weight(1f),
                        enabled = !deleting,
                        onClick = {
                            pendingAction = "dial"
                            actionError = null
                        }
                    ) {
                        Text("Open dialler")
                    }

                    IconButton(
                        enabled = !deleting,
                        onClick = {
                            pendingAction = null
                            actionError = null
                            editing = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit ${hotline.name}",
                            tint = AmicaTeal
                        )
                    }

                    IconButton(
                        enabled = !deleting,
                        onClick = {
                            pendingAction = "delete"
                            actionError = null
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete ${hotline.name}",
                            tint = AmicaBurntOrange
                        )
                    }
                }

                when (pendingAction) {
                    "dial" -> {
                        HorizontalDivider()

                        Text(
                            text = "Open the phone dialler?",
                            style = AmicaText.CardTitle,
                            fontWeight = FontWeight.Bold
                        )

                        InfoBox {
                            Text(
                                "This opens another app with the saved number. " +
                                        "No call is placed automatically. Amica " +
                                        "will close to your cover screen and clear any " +
                                        "unsaved forms on this page."
                            )

                            Text(
                                "Privacy protections do not cover the phone app. " +
                                        "If you place a call, it may appear in your " +
                                        "call history or phone records."
                            )
                        }

                        AmicaPrimaryButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val phone = hotline.phoneNumber

                                if (!phone.matches(
                                        Regex("[+]?[0-9]{3,15}")
                                    )
                                ) {
                                    pendingAction = null
                                    actionError =
                                        "This phone number is not valid."
                                } else {
                                    val intent = Intent(
                                        Intent.ACTION_DIAL,
                                        Uri.fromParts("tel", phone, null)
                                    )

                                    pendingAction = null

                                    val launched = try {
                                        context.startActivity(intent)
                                        true
                                    } catch (_: ActivityNotFoundException) {
                                        actionError =
                                            "No phone app is available."
                                        false
                                    } catch (_: SecurityException) {
                                        actionError =
                                            "This device could not open the dialler."
                                        false
                                    }

                                    if (launched) {
                                        onQuickExit()
                                    }
                                }
                            }
                        ) {
                            Text("Continue to dialler")
                        }

                        AmicaTextButton(
                            onClick = { pendingAction = null }
                        ) {
                            Text("Stay here")
                        }
                    }

                    "delete" -> {
                        HorizontalDivider()

                        Text(
                            text = "Delete this saved hotline?",
                            style = AmicaText.CardTitle,
                            fontWeight = FontWeight.Bold
                        )

                        InfoBox {
                            Text(
                                "This removes ${hotline.name} from your " +
                                        "personal list."
                            )
                        }

                        ConfirmDeleteButton(
                            text = if (deleting) "Deleting…" else "Delete hotline",
                            enabled = !deleting,
                            onClick = {
                                deleting = true
                                actionError = null

                                onDelete { result ->
                                    if (active.value) {
                                        deleting = false

                                        result.onSuccess {
                                            pendingAction = null
                                        }.onFailure {
                                            actionError =
                                                hotlineErrorMessage(it)
                                        }
                                    }
                                }
                            }
                        )

                        AmicaTextButton(
                            enabled = !deleting,
                            onClick = { pendingAction = null }
                        ) {
                            Text("Keep hotline")
                        }
                    }
                }

                actionError?.let {
                    Text(
                        it,
                        color = AmicaBurntOrange
                    )
                }
            }
        }
    }
}

private fun hotlineErrorMessage(error: Throwable): String =
    if (error is IllegalArgumentException) {
        error.message ?: "Please check the entered details."
    } else {
        error.toFriendlyFirestoreMessage()
    }

@Preview(name = "Hotline editor", showBackground = true, widthDp = 412, heightDp = 700)
@Composable
private fun HotlineEditorPreview() {
    AndroidAppTheme {
        AmicaScreen {
            HotlineEditor(
                title = "Add a support hotline",
                initial = previewHotline,
                onCancel = {},
                onSave = { _, _ -> },
                onSaved = {}
            )
        }
    }
}

private val previewHotline = SupportHotline(
    id = "preview",
    name = "Example line",
    phoneNumber = "7805550100",
    notes = "Open evenings.",
    hoursNote = "Every day",
    open24x7 = true
)

@Preview(name = "Hotlines: collapsed", showBackground = true, widthDp = 412, heightDp = 160)
@Composable
private fun HotlinesCollapsedPreview() {
    AndroidAppTheme {
        AmicaScreen(bottomClearance = 16.dp) {
            Spacer(Modifier.height(16.dp))
            HotlinesCard(count = 2, expanded = false, onExpandedChange = {}) {
                HotlinesEmpty()
            }
        }
    }
}

@Preview(name = "Hotlines: expanded", showBackground = true, widthDp = 412, heightDp = 700)
@Composable
private fun HotlinesExpandedPreview() {
    AndroidAppTheme {
        AmicaScreen(bottomClearance = 16.dp) {
            Spacer(Modifier.height(16.dp))
            HotlinesCard(count = 2, expanded = true, onExpandedChange = {}) {
                listOf(
                    previewHotline,
                    previewHotline.copy(id = "preview-2", name = "Second line", notes = "")
                ).forEach { hotline ->
                    SavedHotlineCard(
                        hotline = hotline,
                        onUpdate = { _, _ -> },
                        onDelete = {},
                        onQuickExit = {}
                    )
                }
            }
        }
    }
}

@Preview(name = "Hotlines: states", showBackground = true, widthDp = 412, heightDp = 700)
@Composable
private fun HotlinesStatesPreview() {
    AndroidAppTheme {
        AmicaScreen(
            bottomClearance = 16.dp,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(1.dp))
            HotlinesCard(count = null, expanded = true, onExpandedChange = {}) {
                HotlinesLoading()
            }
            HotlinesCard(count = null, expanded = true, onExpandedChange = {}) {
                HotlinesError("No connection. Please try again.", onRetry = {})
            }
            HotlinesCard(count = 0, expanded = true, onExpandedChange = {}) {
                HotlinesEmpty()
            }
        }
    }
}
