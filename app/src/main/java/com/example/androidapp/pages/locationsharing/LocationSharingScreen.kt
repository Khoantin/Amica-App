package com.example.androidapp.pages.locationsharing

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.androidapp.data.TrustedContact
import com.example.androidapp.ui.components.AmicaDialog
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaLoading
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme

@Composable
fun LocationSharingScreen(
    onBackClick: () -> Unit,
    viewModel: LocationSharingViewModel =
        viewModel(),
    onPermissionRequestActiveChange: (Boolean) -> Unit = {}
) {
    BackHandler(onBack = onBackClick)

    val state = viewModel.uiState
    val context = LocalContext.current

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            onPermissionRequestActiveChange(false)

            val fineGranted =
                permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true

            val coarseGranted =
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

            if (fineGranted || coarseGranted) {
                viewModel.getCurrentLocation()
            } else {
                viewModel.locationPermissionDenied()
            }
        }

    fun requestOrGetLocation() {
        val fineGranted =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        val coarseGranted =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        if (fineGranted || coarseGranted) {
            viewModel.getCurrentLocation()
        } else {
            onPermissionRequestActiveChange(true)
            try {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            } catch (exception: RuntimeException) {
                onPermissionRequestActiveChange(false)
                viewModel.locationPermissionDenied()
                Toast.makeText(
                    context,
                    "Unable to request location permission. Please try again.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    LocationSharingContent(
        state = state,
        onBackClick = onBackClick,
        onToggleContact = { viewModel.toggleContact(it) },
        onSaveSelection = { viewModel.saveSelection() },
        onGetLocation = { requestOrGetLocation() },
        onStartSharing = { viewModel.startSharing() },
        onStopSharing = { viewModel.stopSharing() }
    )
}

/** Which button last ran, so its result shows in the card it belongs to. */
private enum class LastAction { SAVE, START, STOP }

@Composable
private fun LocationSharingContent(
    state: LocationSharingUiState,
    onBackClick: () -> Unit,
    onToggleContact: (String) -> Unit,
    onSaveSelection: () -> Unit,
    onGetLocation: () -> Unit,
    onStartSharing: () -> Unit,
    onStopSharing: () -> Unit,
    // Preview-only starting values. The page itself always starts with the defaults.
    initialShowConfirm: Boolean = false,
    initialFoundAt: Long? = null,
    initialStartedAt: Long? = null
) {
    var lastActionName by rememberSaveable { mutableStateOf<String?>(null) }
    val lastAction = lastActionName?.let { LastAction.valueOf(it) }
    var showConfirm by rememberSaveable { mutableStateOf(initialShowConfirm) }

    // Times for display only, measured on this phone. "Started" is known only
    // when the share was started from this visit to the page.
    var foundAt by rememberSaveable { mutableStateOf(initialFoundAt) }
    var startRequestedAt by rememberSaveable { mutableStateOf<Long?>(null) }
    var startedAt by rememberSaveable { mutableStateOf(initialStartedAt) }

    val hasLocation = state.latitude != null && state.longitude != null

    // Time of the last fix this page asked for (or first seen, if the page
    // opened with one already).
    var wasGettingLocation by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.isGettingLocation, hasLocation) {
        if (state.isGettingLocation) {
            wasGettingLocation = true
        } else {
            if (hasLocation && (wasGettingLocation || foundAt == null)) {
                foundAt = System.currentTimeMillis()
            }
            wasGettingLocation = false
        }
    }

    LaunchedEffect(state.sharingActive) {
        if (state.sharingActive) {
            if (startedAt == null) startedAt = startRequestedAt
        } else {
            startedAt = null
            startRequestedAt = null
        }
    }

    val picked = pickedContacts(state.contacts, state.selectedContactIds)
    val linkedNames = picked.filter { it.hasLinkedAccount() }.map { it.displayName() }
    val unlinkedCount = picked.count { !it.hasLinkedAccount() }

    // Results show next to the button that caused them.
    val resultsInStartArea =
        lastAction != LastAction.SAVE && (state.sharingActive || lastAction != null)

    AmicaScreen {
        AmicaTopBar(
            title = "Share my location",
            subtitle = "Choose who can see where you are.",
            onBack = onBackClick
        )

        Spacer(Modifier.height(20.dp))

        if (state.sharingActive) {
            SharingNowCard(
                linkedNames = linkedNames,
                startedAt = startedAt,
                isStopping = state.isStoppingShare,
                message = state.message.takeIf { resultsInStartArea },
                errorMessage = state.errorMessage.takeIf { resultsInStartArea },
                onStop = {
                    lastActionName = LastAction.STOP.name
                    onStopSharing()
                }
            )
            Spacer(Modifier.height(AmicaDimens.SectionSpacing))
        }

        // 1. WHO CAN SEE IT
        WhoCanSeeItCard(
            state = state,
            message = state.message.takeIf { !resultsInStartArea },
            errorMessage = state.errorMessage.takeIf { !resultsInStartArea },
            onToggleContact = onToggleContact,
            onSave = {
                lastActionName = LastAction.SAVE.name
                onSaveSelection()
            }
        )

        Spacer(Modifier.height(AmicaDimens.SectionSpacing))

        // 2. YOUR LOCATION
        YourLocationCard(
            state = state,
            hasLocation = hasLocation,
            foundAt = foundAt,
            onGetLocation = onGetLocation
        )

        // 3. START
        if (!state.sharingActive) {
            Spacer(Modifier.height(AmicaDimens.SectionSpacing))

            StartCard(
                state = state,
                hasLocation = hasLocation,
                unlinkedCount = unlinkedCount,
                message = state.message.takeIf { resultsInStartArea },
                errorMessage = state.errorMessage.takeIf { resultsInStartArea },
                onStart = { showConfirm = true }
            )
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showConfirm) {
        StartConfirmDialog(
            linkedNames = linkedNames,
            onStart = {
                showConfirm = false
                lastActionName = LastAction.START.name
                startRequestedAt = System.currentTimeMillis()
                onStartSharing()
            },
            onCancel = { showConfirm = false }
        )
    }
}

// ---------------------------------------------------------
// SHARING NOW
// ---------------------------------------------------------

@Composable
private fun SharingNowCard(
    linkedNames: List<String>,
    startedAt: Long?,
    isStopping: Boolean,
    message: String?,
    errorMessage: String?,
    onStop: () -> Unit
) {
    LocationCard(fill = AmicaTeal.copy(alpha = 0.10f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(12.dp)
                    .background(AmicaTeal, CircleShape)
            )
            Spacer(Modifier.width(10.dp))
            Text("Sharing now", style = AmicaText.Section)
        }

        val who = if (linkedNames.isEmpty()) {
            "No one you picked has a linked app account, so no one can see it."
        } else {
            "With ${joinNames(linkedNames)}."
        }
        val started = startedAt?.let { " Started ${clockTime(it)}." } ?: ""
        Text(who + started, style = AmicaText.Body)

        LocationInfoBox(
            "Keep this page open. Leaving stops updates, and they'll still see your last spot until you stop."
        )

        errorMessage?.let { LocationBanner(it, isError = true) }
        message?.let { LocationBanner(it, isError = false) }

        LocationStopButton(
            text = if (isStopping) "Stopping…" else "Stop sharing",
            enabled = !isStopping,
            onClick = onStop
        )
    }
}

// ---------------------------------------------------------
// 1. WHO CAN SEE IT
// ---------------------------------------------------------

@Composable
private fun WhoCanSeeItCard(
    state: LocationSharingUiState,
    message: String?,
    errorMessage: String?,
    onToggleContact: (String) -> Unit,
    onSave: () -> Unit
) {
    LocationCard {
        NumberedHeading(1, "Who can see it")

        when {
            state.isLoading -> AmicaLoading(text = "Loading your contacts…")

            state.contacts.isEmpty() && errorMessage != null -> LocationStateCard(
                icon = Icons.Outlined.CloudOff,
                title = "Your contacts couldn't load",
                message = errorMessage,
                isError = true,
                outlined = false
            )

            state.contacts.isEmpty() -> LocationStateCard(
                icon = Icons.Outlined.GroupAdd,
                title = "No one to share with yet",
                message = "Turn on Location and documents for a linked contact on the Contacts page.",
                outlined = false
            )

            else -> {
                if (state.sharingActive) {
                    LocationHint("You can't change who sees it while you're sharing.")
                }

                Column {
                    state.contacts.forEachIndexed { index, contact ->
                        if (index > 0) {
                            HorizontalDivider(thickness = 1.dp, color = AmicaTeal.copy(alpha = 0.15f))
                        }
                        ContactPickRow(
                            contact = contact,
                            checked = contact.id in state.selectedContactIds,
                            enabled = !state.sharingActive,
                            onToggle = { onToggleContact(contact.id) }
                        )
                    }
                }

                errorMessage?.let { LocationBanner(it, isError = true) }
                message?.let { LocationBanner(it, isError = false) }

                AmicaTextButton(
                    onClick = onSave,
                    enabled = !state.isSaving && !state.sharingActive && state.contacts.isNotEmpty(),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(if (state.isSaving) "Saving…" else "Save as my usual people")
                }
            }
        }
    }
}

/** One tap target, read as a single checkbox. */
@Composable
private fun ContactPickRow(
    contact: TrustedContact,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { onToggle() }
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
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(contact.displayName(), style = AmicaText.CardTitle)
            if (!contact.hasLinkedAccount()) {
                Text(
                    "No linked app account, so they won't see it",
                    style = AmicaText.CardBody,
                    color = AmicaBurntOrange
                )
            } else if (contact.relationship.isNotBlank()) {
                Text(contact.relationship, style = AmicaText.CardBody)
            }
        }
    }
}

// ---------------------------------------------------------
// 2. YOUR LOCATION
// ---------------------------------------------------------

@Composable
private fun YourLocationCard(
    state: LocationSharingUiState,
    hasLocation: Boolean,
    foundAt: Long?,
    onGetLocation: () -> Unit
) {
    LocationCard {
        NumberedHeading(2, "Your location")

        if (hasLocation) {
            LocationChip(
                text = foundAt?.let { "Location found at ${clockTime(it)}" } ?: "Location found",
                showDot = true
            )
        } else {
            LocationHint("Amica gets your exact location from this phone. It isn't shown on screen.")
        }

        state.locationError?.let {
            LocationBanner(friendlyLocationError(it), isError = true)
        }

        AmicaSecondaryButton(
            text = when {
                state.isGettingLocation -> "Getting your location…"
                hasLocation -> "Update location"
                else -> "Get current location"
            },
            icon = Icons.Outlined.MyLocation,
            onClick = onGetLocation,
            enabled = !state.isGettingLocation && !state.sharingActive,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ---------------------------------------------------------
// 3. START
// ---------------------------------------------------------

@Composable
private fun StartCard(
    state: LocationSharingUiState,
    hasLocation: Boolean,
    unlinkedCount: Int,
    message: String?,
    errorMessage: String?,
    onStart: () -> Unit
) {
    val hasSelection = state.selectedContactIds.isNotEmpty()
    val enabled = !state.isStartingShare && hasSelection && hasLocation

    LocationCard {
        NumberedHeading(3, "Start")

        LocationInfoBox(
            "Your location only updates while this page is open. If you leave, people see where you last were."
        )

        if (unlinkedCount > 0) {
            Text(
                "$unlinkedCount of the people you picked won't see your location.",
                style = AmicaText.CardBody,
                color = AmicaBurntOrange,
                fontWeight = FontWeight.Medium
            )
        }

        errorMessage?.let { LocationBanner(it, isError = true) }
        message?.let { LocationBanner(it, isError = false) }

        AmicaPrimaryButton(
            text = if (state.isStartingShare) "Starting…" else "Start sharing",
            onClick = onStart,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth()
        )

        if (!enabled && !state.isStartingShare) {
            startDisabledReason(hasSelection, hasLocation)?.let { LocationHint(it) }
        }
    }
}

@Composable
private fun StartConfirmDialog(
    linkedNames: List<String>,
    onStart: () -> Unit,
    onCancel: () -> Unit
) {
    // AmicaDialog applies trackPrivacyInteraction() and PrivacyDialogFocus().
    AmicaDialog(
        title = "Share your exact location?",
        onDismissRequest = onCancel,
        confirmButton = {
            AmicaTextButton(onClick = onStart) { Text("Start sharing") }
        },
        dismissButton = {
            AmicaTextButton(onClick = onCancel, contentColor = AmicaMutedInk) { Text("Cancel") }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (linkedNames.isEmpty()) {
                    "No one you picked has a linked app account, so no one will see it."
                } else {
                    "${joinNames(linkedNames)} will see where you are until you tap Stop sharing."
                },
                style = AmicaText.Body
            )
        }
    }
}

// ---------------------------------------------------------
// PREVIEWS
// ---------------------------------------------------------

private val PreviewContacts = listOf(
    TrustedContact(id = "a", name = "Sarah Cole", relationship = "Friend", accessGiven = true, linkedUserId = "uid-a"),
    TrustedContact(id = "b", name = "Priya Shah", relationship = "Sister", accessGiven = true, linkedUserId = "uid-b"),
    TrustedContact(id = "c", name = "Lee Park", relationship = "Neighbour", accessGiven = true, linkedUserId = null)
)

private val PreviewFoundAt = System.currentTimeMillis() - 4 * 60_000L

@Composable
private fun Preview(
    state: LocationSharingUiState,
    showConfirm: Boolean = false,
    foundAt: Long? = null,
    startedAt: Long? = null
) {
    AndroidAppTheme {
        LocationSharingContent(
            state = state,
            onBackClick = {},
            onToggleContact = {},
            onSaveSelection = {},
            onGetLocation = {},
            onStartSharing = {},
            onStopSharing = {},
            initialShowConfirm = showConfirm,
            initialFoundAt = foundAt,
            initialStartedAt = startedAt
        )
    }
}

@Preview(name = "01 Share · loading", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun LoadingPreview() = Preview(LocationSharingUiState(isLoading = true))

@Preview(name = "02 Share · empty", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun EmptyPreview() = Preview(LocationSharingUiState(isLoading = false))

@Preview(name = "03 Share · load error", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun LoadErrorPreview() = Preview(
    LocationSharingUiState(
        isLoading = false,
        errorMessage = "Couldn't reach the server. Check your connection and try again."
    )
)

@Preview(name = "04 Share · list with an unlinked contact", showBackground = true, widthDp = 412, heightDp = 1200)
@Composable
private fun ListPreview() = Preview(
    LocationSharingUiState(
        isLoading = false,
        contacts = PreviewContacts,
        selectedContactIds = setOf("a", "c")
    )
)

@Preview(name = "05 Share · location found, ready", showBackground = true, widthDp = 412, heightDp = 1200)
@Composable
private fun FoundPreview() = Preview(
    LocationSharingUiState(
        isLoading = false,
        contacts = PreviewContacts,
        selectedContactIds = setOf("a", "b", "c"),
        latitude = 53.5461,
        longitude = -113.4938
    ),
    foundAt = PreviewFoundAt
)

@Preview(name = "06 Share · Start disabled with reason", showBackground = true, widthDp = 412, heightDp = 1200)
@Composable
private fun DisabledStartPreview() = Preview(
    LocationSharingUiState(
        isLoading = false,
        contacts = PreviewContacts,
        locationError = "Location permission is required to share your location."
    )
)

@Preview(name = "07 Share · confirmation", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun ConfirmPreview() = Preview(
    LocationSharingUiState(
        isLoading = false,
        contacts = PreviewContacts,
        selectedContactIds = setOf("a", "b", "c"),
        latitude = 53.5461,
        longitude = -113.4938
    ),
    showConfirm = true,
    foundAt = PreviewFoundAt
)

@Preview(name = "08 Share · sharing now", showBackground = true, widthDp = 412, heightDp = 1300)
@Composable
private fun SharingPreview() = Preview(
    LocationSharingUiState(
        isLoading = false,
        contacts = PreviewContacts,
        selectedContactIds = setOf("a", "b"),
        latitude = 53.5461,
        longitude = -113.4938,
        sharingActive = true,
        message = "Live location sharing started."
    ),
    foundAt = PreviewFoundAt,
    startedAt = PreviewFoundAt
)
