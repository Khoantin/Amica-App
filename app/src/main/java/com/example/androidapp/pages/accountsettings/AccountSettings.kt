package com.example.androidapp.pages.accountsettings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.androidapp.security.LocalPrivacyExternalInteraction

import android.util.Patterns
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.data.CheckInTimerStore
import com.example.androidapp.data.UserRepository
import com.example.androidapp.data.toFriendlyFirestoreMessage
import com.example.androidapp.pages.emailverification.VerifyEmailCard
import com.example.androidapp.pages.emailverification.VerifyEmailCardContent
import com.example.androidapp.pages.emergency.CheckInTimerLogic
import com.example.androidapp.pages.quickexit.ExitButtonViewModel
import com.example.androidapp.pages.weather.PASSCODE_LENGTH
import com.example.androidapp.repository.AccountInformation
import com.example.androidapp.repository.SituationRepository
import com.example.androidapp.pages.resources.SITUATION_PRIVACY_NOTE
import com.example.androidapp.pages.resources.SituationChips
import com.example.androidapp.pages.resources.SituationNeed
import com.example.androidapp.security.PrivacyDialogFocus
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.ui.components.AmicaAlertDialog
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaLoading
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.material.icons.outlined.MarkEmailRead
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

// ---------------------------------------------------------
// ACCOUNT SETTINGS PAGE
// ---------------------------------------------------------

/**
 * Settings route. Holds the dialog state and talks to the view model; the
 * layout itself is [AccountSettingsContent], which previews can draw without
 * a view model.
 *
 * [onUploadedDocumentsClick] and [onDocumentPickerActiveChange] are kept for
 * AppNavigation but are no longer used: the memory-only "Uploaded personal
 * documents" dialog was removed from this page.
 */
@Composable
fun AccountSettingsPage(
    modifier: Modifier = Modifier,
    viewModel: AccountSettingsViewModel,
    exitButtonViewModel: ExitButtonViewModel,
    onChangePasscodeClick: () -> Unit,
    onAccountInfoClick: () -> Unit,
    onUploadedDocumentsClick: () -> Unit,
    onBackButtonClick: () -> Unit,
    onQuickExit: () -> Unit,
    onLogoutClick: () -> Unit = {},
    onDocumentPickerActiveChange: (Boolean) -> Unit = {},
    onVoiceSafetyClick: () -> Unit = {}
) {
    val settings = viewModel.settings
    val signOutContext = LocalContext.current

    var signOutWarning by remember { mutableStateOf<String?>(null) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showAccountInfoDialog by remember { mutableStateOf(false) }
    var showChangePasscodeDialog by remember { mutableStateOf(false) }
    var showFailedAttemptsDialog by remember { mutableStateOf(false) }
    var showPairingCodeDialog by remember { mutableStateOf(false) }
    var showCoverAppDialog by remember { mutableStateOf(false) }
    var showExtremePrivacyConfirm by remember { mutableStateOf(false) }
    var showDisguiseOffConfirm by remember { mutableStateOf(false) }
    var showSituationDialog by remember { mutableStateOf(false) }
    val situationRepository = remember { SituationRepository(signOutContext) }
    var situation by remember { mutableStateOf(situationRepository.load()) }
    // Off unless saved as true on users/{uid}; the server reads the same field (functions/mail.js).
    var accountEmails by remember { mutableStateOf(false) }
    var accountEmailsError by remember { mutableStateOf<String?>(null) }

    // The view model has no way to clear its error, so closing the banner
    // hides that message until a different one arrives.
    var dismissedProfileError by remember { mutableStateOf<String?>(null) }
    val visibleProfileError = viewModel.profileError?.takeIf { it != dismissedProfileError }

    LaunchedEffect(Unit) {
        viewModel.loadProfile()
        // Local read only, so the Security row can show the count and latest time.
        viewModel.refreshFailedAttempts()
        FirebaseAuth.getInstance().currentUser?.uid?.let { uid ->
            FirebaseFirestore.getInstance().collection("users").document(uid).get()
                .addOnSuccessListener { accountEmails = it.getBoolean("securityEmailOptIn") == true }
        }
    }

    // ---------------------------------------------------------
    // QUICK EXIT
    // ---------------------------------------------------------

    LaunchedEffect(exitButtonViewModel.quickExitRequested) {
        if (exitButtonViewModel.quickExitRequested) {
            onQuickExit()
            exitButtonViewModel.clearQuickExitRequest()
        }
    }

    AccountSettingsContent(
        modifier = modifier,
        settings = settings,
        isProfileLoading = viewModel.isProfileLoading,
        profileError = visibleProfileError,
        onDismissProfileError = { dismissedProfileError = viewModel.profileError },
        onBack = onBackButtonClick,
        onAccountInfoClick = {
            showAccountInfoDialog = true
            onAccountInfoClick()
        },
        onDisguiseChange = { enabled ->
            if (enabled) viewModel.updateDisguiseMode(true) else showDisguiseOffConfirm = true
        },
        onCoverAppClick = { showCoverAppDialog = true },
        onExtremePrivacyChange = { enabled ->
            if (enabled) showExtremePrivacyConfirm = true else viewModel.updateExtremePrivacy(false)
        },
        onChangeCodeClick = {
            showChangePasscodeDialog = true
            onChangePasscodeClick()
        },
        onFailedAttemptsClick = {
            viewModel.refreshFailedAttempts()
            showFailedAttemptsDialog = true
        },
        onVoiceSafetyClick = onVoiceSafetyClick,
        onSupportPairingClick = { showPairingCodeDialog = true },
        situationSummary = situationSummary(situation),
        accountEmails = accountEmails,
        accountEmailsError = accountEmailsError,
        onAccountEmailsChange = { enabled ->
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            if (uid != null) {
                accountEmails = enabled
                accountEmailsError = null
                UserRepository().updateFields(uid, mapOf("securityEmailOptIn" to enabled)) { result ->
                    result.onFailure {
                        accountEmails = !enabled
                        accountEmailsError = it.toFriendlyFirestoreMessage()
                    }
                }
            }
        },
        onSituationClick = { showSituationDialog = true },
        onSignOutClick = {
            val warning = CheckInTimerLogic.signOutWarning(
                CheckInTimerStore.load(signOutContext),
                FirebaseAuth.getInstance().currentUser?.uid
            )
            if (warning != null) signOutWarning = warning else showSignOutConfirm = true
        }
    )

    // ---------------------------------------------------------
    // DIALOGS
    // ---------------------------------------------------------

    signOutWarning?.let { warning ->
        SignOutTimerWarningDialog(
            warning = warning,
            onSignOut = {
                signOutWarning = null
                onLogoutClick()
            },
            onStay = { signOutWarning = null }
        )
    }

    if (showSignOutConfirm) {
        SignOutConfirmDialog(
            onSignOut = {
                showSignOutConfirm = false
                onLogoutClick()
            },
            onCancel = { showSignOutConfirm = false }
        )
    }

    if (showAccountInfoDialog) {
        AccountInformationDialog(
            accountInformation = settings.accountInformation,
            onDismiss = { showAccountInfoDialog = false },
            onSave = { firstName, lastName, email, phoneNumber, address ->
                viewModel.updateAccountInformation(
                    firstName = firstName,
                    lastName = lastName,
                    email = email,
                    phoneNumber = phoneNumber,
                    address = address
                )
                showAccountInfoDialog = false
            }
        )
    }

    if (showChangePasscodeDialog) {
        ChangePasscodeDialog(
            onDismiss = { showChangePasscodeDialog = false },
            onSave = { newPasscode ->
                viewModel.changeDisguisePasscode(newPasscode)
                showChangePasscodeDialog = false
            }
        )
    }

    if (showFailedAttemptsDialog) {
        FailedPasscodeAttemptsDialog(
            attempts = settings.failedPasscodeAttempts,
            onDismiss = { showFailedAttemptsDialog = false }
        )
    }

    if (showPairingCodeDialog) {
        SupportPairingCodeDialog(
            viewModel = viewModel,
            onClose = { showPairingCodeDialog = false }
        )
    }

    if (showCoverAppDialog) {
        CoverAppDialog(
            currentType = settings.coverAppType,
            onSwitch = { type ->
                viewModel.updateCoverAppType(type)
                showCoverAppDialog = false
            },
            onDismiss = { showCoverAppDialog = false }
        )
    }

    if (showExtremePrivacyConfirm) {
        ExtremePrivacyConfirmDialog(
            onTurnOn = {
                viewModel.updateExtremePrivacy(true)
                showExtremePrivacyConfirm = false
            },
            onCancel = { showExtremePrivacyConfirm = false }
        )
    }

    if (showSituationDialog) {
        SituationDialog(
            current = situation,
            onSave = { chosen ->
                runCatching { situationRepository.save(chosen) }
                situation = situationRepository.load()
                showSituationDialog = false
            },
            onDismiss = { showSituationDialog = false }
        )
    }

    if (showDisguiseOffConfirm) {
        DisguiseOffConfirmDialog(
            onTurnOff = {
                viewModel.updateDisguiseMode(false)
                showDisguiseOffConfirm = false
            },
            onCancel = { showDisguiseOffConfirm = false }
        )
    }
}

// ---------------------------------------------------------
// MAIN LAYOUT (no view model, so previews can draw it)
// ---------------------------------------------------------

@Composable
internal fun AccountSettingsContent(
    settings: AccountSettingsState,
    isProfileLoading: Boolean,
    profileError: String?,
    onDismissProfileError: () -> Unit,
    onBack: () -> Unit,
    onAccountInfoClick: () -> Unit,
    onDisguiseChange: (Boolean) -> Unit,
    onCoverAppClick: () -> Unit,
    onExtremePrivacyChange: (Boolean) -> Unit,
    onChangeCodeClick: () -> Unit,
    onFailedAttemptsClick: () -> Unit,
    onVoiceSafetyClick: () -> Unit,
    onSupportPairingClick: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier,
    situationSummary: String = situationSummary(emptySet()),
    accountEmails: Boolean = false,
    accountEmailsError: String? = null,
    onAccountEmailsChange: (Boolean) -> Unit = {},
    onSituationClick: () -> Unit = {},
    // Shows only while the email is unverified (and never in previews).
    verifyEmailCard: @Composable () -> Unit = {
        VerifyEmailCard(modifier = Modifier.padding(bottom = AmicaDimens.SectionSpacing))
    }
) {
    val context = LocalContext.current
    val externalInteraction = LocalPrivacyExternalInteraction.current
    var showPermissions by remember { mutableStateOf(false) }
    var settingsError by remember { mutableStateOf(false) }
    val permissionSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        externalInteraction(false)
    }
    val attempts = settings.failedPasscodeAttempts
    val latestAttempt = newestFirst(attempts).firstOrNull()

    // AccountSettingsState.role is never filled in by the view model yet, so
    // this hides the row only once something sets it to "support".
    val showSupportPairing = settings.role != "support"

    AmicaScreen(modifier = modifier) {

        AmicaTopBar(
            title = "Settings",
            subtitle = "Your account, privacy and safety.",
            onBack = onBack
        )

        Spacer(Modifier.height(16.dp))

        if (profileError != null) {
            SettingsBanner(
                text = profileError,
                isError = true,
                onDismiss = onDismissProfileError
            )
            Spacer(Modifier.height(12.dp))
        }

        if (isProfileLoading) {
            SettingsLoadingLine("Loading your profile…")
            Spacer(Modifier.height(12.dp))
        }

        Spacer(Modifier.height(8.dp))

        verifyEmailCard()

        // ACCOUNT
        SettingsSectionLabel("Account")
        SettingsGroupCard {
            SettingsNavRow(
                icon = Icons.Outlined.Person,
                title = "Account information",
                subtitle = accountSummary(settings.accountInformation),
                onClick = onAccountInfoClick
            )
        }

        Spacer(Modifier.height(AmicaDimens.SectionSpacing))

        // PRIVACY AND DISGUISE
        SettingsSectionLabel("Privacy and disguise")
        SettingsGroupCard {
            SettingsSwitchRow(
                icon = Icons.Outlined.VisibilityOff,
                title = "Open to cover app",
                subtitle = "Amica starts behind your cover app.",
                checked = settings.disguiseEnabled,
                onCheckedChange = onDisguiseChange
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Outlined.Cloud,
                title = "Cover app",
                subtitle = "What people see when they open the app",
                value = coverAppShortName(settings.coverAppType),
                onClick = onCoverAppClick
            )
            SettingsDivider()
            SettingsSwitchRow(
                icon = Icons.Outlined.Shield,
                title = "Extreme privacy",
                subtitle = "Leaving the app for anything closes Amica to your cover.",
                checked = settings.extremePrivacyEnabled,
                onCheckedChange = onExtremePrivacyChange
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Outlined.Shield,
                title = "Permissions and privacy",
                subtitle = "How optional permissions support features",
                onClick = { showPermissions = true }
            )
        }

        Spacer(Modifier.height(AmicaDimens.SectionSpacing))

        // SECURITY
        SettingsSectionLabel("Security")
        SettingsGroupCard {
            SettingsNavRow(
                icon = Icons.Outlined.Password,
                title = "Change private code",
                subtitle = "Your $PASSCODE_LENGTH-digit unlock code",
                onClick = onChangeCodeClick
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Outlined.History,
                title = "Failed unlock attempts",
                subtitle = latestAttempt
                    ?.let { "Latest: ${friendlyAttemptTime(it)}" }
                    ?: "No failed attempts",
                count = attempts.size.takeIf { it > 0 },
                onClick = onFailedAttemptsClick
            )
            SettingsDivider()
            SettingsSwitchRow(
                icon = Icons.Outlined.MarkEmailRead,
                title = "Account notices by email",
                subtitle = accountEmailsError ?: ("A short \"Account notice\" to your verified sign-in email when someone " +
                        "asks to connect, or your account is paused or reactivated. Off by default."),
                checked = accountEmails,
                onCheckedChange = onAccountEmailsChange
            )
        }

        Spacer(Modifier.height(AmicaDimens.SectionSpacing))

        // SAFETY
        SettingsSectionLabel("Safety")
        SettingsGroupCard {
            SettingsNavRow(
                icon = Icons.Outlined.RecordVoiceOver,
                title = "Voice safety",
                subtitle = "Set up and test your voice phrases",
                onClick = onVoiceSafetyClick
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Outlined.VolunteerActivism,
                title = "What would help most",
                subtitle = situationSummary,
                onClick = onSituationClick
            )
        }

        if (showSupportPairing) {
            Spacer(Modifier.height(AmicaDimens.SectionSpacing))

            // SUPPORT
            SettingsSectionLabel("Support")
            SettingsGroupCard {
                SettingsNavRow(
                    icon = Icons.Outlined.Handshake,
                    title = "Support pairing code",
                    subtitle = "Let a support worker connect with you",
                    onClick = onSupportPairingClick
                )
            }
        }

        Spacer(Modifier.height(32.dp))

        SettingsOutlinedButton(
            text = "Sign out",
            onClick = onSignOutClick,
            color = AmicaBurntOrange
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Signing out resets your cover and privacy settings on this phone.",
            style = AmicaText.Caption,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(16.dp))
    }

    if (showPermissions) {
        SettingsDialog(
            title = "Permissions and privacy",
            onDismissRequest = { showPermissions = false },
            confirmButton = { AmicaTextButton(onClick = { showPermissions = false }) { Text("Close") } }
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Location: used when you choose to share a location or include one in an emergency or check-in.")
                Text("Microphone: used for voice phrase setup, testing and listening when you start voice features.")
                Text("SMS: lets this phone send emergency texts when you choose that option. Carrier charges may apply.")
                Text("Notifications: show reminders and updates. Location sharing uses a foreground-service notification.")
                Text("Alarms and restart: exact alarms help schedule phone-sent check-in texts; restart access restores scheduled work.")
                Text("Screen capture: on supported Android versions, the app detects screenshots while it is visible.")
                Text("Internet and network state support online services and connection checks. Vibration provides feedback for a configured trigger.")
                Text("Opening Android settings may leave this screen. Your privacy settings continue to apply.")
                if (settingsError) Text("Could not open Android settings.")
                AmicaTextButton(onClick = {
                    externalInteraction(true)
                    try {
                        permissionSettings.launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)))
                    } catch (_: Exception) {
                        externalInteraction(false)
                        settingsError = true
                    }
                }) { Text("Open Android app settings") }
            }
        }
    }
}

// ---------------------------------------------------------
// DIALOG SHELL
// ---------------------------------------------------------

/**
 * Every Settings dialog goes through here, so each one registers with the
 * privacy focus guard and resets the inactivity timer while it's in use.
 */
@Composable
private fun SettingsDialog(
    title: String,
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    AmicaAlertDialog(
        modifier = Modifier.trackPrivacyInteraction(),
        onDismissRequest = onDismissRequest,
        title = { Text(title) },
        text = {
            PrivacyDialogFocus()
            content()
        },
        confirmButton = confirmButton,
        dismissButton = dismissButton
    )
}

@Composable
private fun CancelButton(onClick: () -> Unit, text: String = "Cancel") {
    AmicaTextButton(onClick = onClick, contentColor = AmicaMutedInk) { Text(text) }
}

// ---------------------------------------------------------
// ACCOUNT INFORMATION DIALOG
// ---------------------------------------------------------

@Composable
fun AccountInformationDialog(
    accountInformation: AccountInformation,
    onDismiss: () -> Unit,
    onSave: (
        String,
        String,
        String,
        String,
        String
    ) -> Unit,
    initialErrorMessage: String = ""
) {
    var firstName by remember(accountInformation.firstName) {
        mutableStateOf(accountInformation.firstName)
    }
    var lastName by remember(accountInformation.lastName) {
        mutableStateOf(accountInformation.lastName)
    }
    val email = accountInformation.email
    var phoneNumber by remember(accountInformation.phoneNumber) {
        mutableStateOf(accountInformation.phoneNumber)
    }
    var address by remember(accountInformation.address) {
        mutableStateOf(accountInformation.address)
    }
    var errorMessage by remember { mutableStateOf(initialErrorMessage) }

    SettingsDialog(
        title = "Account information",
        onDismissRequest = onDismiss,
        confirmButton = {
            AmicaTextButton(
                onClick = {
                    when {
                        firstName.isBlank() ->
                            errorMessage = "First name cannot be empty."

                        lastName.isBlank() ->
                            errorMessage = "Last name cannot be empty."

                        email.isBlank() ->
                            errorMessage = "Email cannot be empty."

                        !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() ->
                            errorMessage = "Please enter a valid email address."

                        else -> onSave(
                            firstName.trim(),
                            lastName.trim(),
                            email.trim(),
                            phoneNumber.trim(),
                            address.trim()
                        )
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { CancelButton(onDismiss) }
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AmicaTextField(
                value = firstName,
                onValueChange = {
                    firstName = it
                    errorMessage = ""
                },
                label = "First name",
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
            )

            AmicaTextField(
                value = lastName,
                onValueChange = {
                    lastName = it
                    errorMessage = ""
                },
                label = "Last name",
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
            )

            ReadOnlyEmail(email)

            AmicaTextField(
                value = phoneNumber,
                onValueChange = {
                    phoneNumber = it
                    errorMessage = ""
                },
                label = "Phone number",
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
            )

            AmicaTextField(
                value = address,
                onValueChange = {
                    address = it
                    errorMessage = ""
                },
                label = "Address",
                singleLine = true
            )

            if (errorMessage.isNotEmpty()) {
                SettingsBanner(text = errorMessage, isError = true, onDismiss = null)
            }
        }
    }
}

/** Email as plain text with a lock: it can't be changed here. */
@Composable
private fun ReadOnlyEmail(email: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Email", style = AmicaText.Label)
            Spacer(Modifier.height(2.dp))
            Text(email.ifBlank { "No email on file" }, style = AmicaText.Body)
        }
        Icon(
            Icons.Outlined.Lock,
            contentDescription = "Can't be changed",
            tint = AmicaMutedInk,
            modifier = Modifier.size(20.dp)
        )
    }
}

// ---------------------------------------------------------
// CHANGE PRIVATE CODE DIALOG
// ---------------------------------------------------------

@Composable
fun ChangePasscodeDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    initialErrorMessage: String = ""
) {
    var newPasscode by remember { mutableStateOf("") }
    var confirmPasscode by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf(initialErrorMessage) }

    val codeKeyboard = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
    fun digitsOnly(text: String) = text.filter { it.isDigit() }.take(PASSCODE_LENGTH)

    SettingsDialog(
        title = "Change private code",
        onDismissRequest = onDismiss,
        confirmButton = {
            AmicaTextButton(
                onClick = {
                    when {
                        newPasscode.isBlank() ->
                            errorMessage = "Enter a new code."

                        newPasscode.length != PASSCODE_LENGTH || !newPasscode.all { it.isDigit() } ->
                            errorMessage = "Your code must be exactly $PASSCODE_LENGTH digits."

                        newPasscode != confirmPasscode ->
                            errorMessage = "The codes don't match."

                        else -> onSave(newPasscode)
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { CancelButton(onDismiss) }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Enter a new $PASSCODE_LENGTH-digit code. You'll use it to unlock Amica. " +
                    "If you set a duress passcode, it's turned off and you'll need to set it again.",
                style = AmicaText.Subtitle
            )

            AmicaTextField(
                value = newPasscode,
                onValueChange = {
                    newPasscode = digitsOnly(it)
                    errorMessage = ""
                },
                label = "New code",
                singleLine = true,
                keyboardOptions = codeKeyboard,
                visualTransformation = PasswordVisualTransformation()
            )

            AmicaTextField(
                value = confirmPasscode,
                onValueChange = {
                    confirmPasscode = digitsOnly(it)
                    errorMessage = ""
                },
                label = "Confirm new code",
                singleLine = true,
                keyboardOptions = codeKeyboard,
                visualTransformation = PasswordVisualTransformation()
            )

            if (errorMessage.isNotEmpty()) {
                SettingsBanner(text = errorMessage, isError = true, onDismiss = null)
            }
        }
    }
}

// ---------------------------------------------------------
// FAILED UNLOCK ATTEMPTS DIALOG
// ---------------------------------------------------------

@Composable
fun FailedPasscodeAttemptsDialog(
    attempts: List<String>,
    onDismiss: () -> Unit,
    now: Date = Date()
) {
    SettingsDialog(
        title = if (attempts.isEmpty()) "Failed unlock attempts" else failedAttemptsTitle(attempts.size),
        onDismissRequest = onDismiss,
        confirmButton = {
            AmicaTextButton(onClick = onDismiss) { Text("Close") }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 400.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (attempts.isEmpty()) {
                Text("No failed attempts.", style = AmicaText.Body)
            } else {
                Text("Newest first. Each one is a wrong code entered on this phone.", style = AmicaText.Subtitle)
                newestFirst(attempts).forEach { timestamp ->
                    FailedPasscodeAttemptItem(timestamp = timestamp, now = now)
                }
            }
        }
    }
}

@Composable
fun FailedPasscodeAttemptItem(
    timestamp: String,
    now: Date = Date()
) {
    SettingsItemCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.Lock,
                contentDescription = null,
                tint = AmicaTeal,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(friendlyAttemptTime(timestamp, now), style = AmicaText.CardTitle)
        }
    }
}

// ---------------------------------------------------------
// SUPPORT PAIRING CODE DIALOG
// ---------------------------------------------------------

/** Ticks the countdown once a second and reads the code state from the view model. */
@Composable
private fun SupportPairingCodeDialog(
    viewModel: AccountSettingsViewModel,
    onClose: () -> Unit
) {
    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = System.currentTimeMillis()
            delay(1000L)
        }
    }

    SupportPairingCodeDialogContent(
        code = viewModel.pairingCode,
        expiresAt = viewModel.pairingCodeExpiresAt,
        generating = viewModel.isGeneratingPairingCode,
        generationError = viewModel.pairingCodeError,
        currentTime = currentTime,
        onGenerate = {
            currentTime = System.currentTimeMillis()
            viewModel.generatePairingCode()
        },
        onClose = onClose
    )
}

@Composable
internal fun SupportPairingCodeDialogContent(
    code: String?,
    expiresAt: Long?,
    generating: Boolean,
    generationError: String?,
    currentTime: Long,
    onGenerate: () -> Unit,
    onClose: () -> Unit
) {
    val remainingMillis = expiresAt?.let { (it - currentTime).coerceAtLeast(0L) } ?: 0L
    val isExpired = expiresAt != null && remainingMillis == 0L

    SettingsDialog(
        title = "Support pairing code",
        onDismissRequest = onClose,
        confirmButton = {
            AmicaTextButton(enabled = !generating, onClick = onGenerate) {
                Text(
                    when {
                        generating -> "Generating…"
                        code != null -> "Generate new code"
                        else -> "Generate code"
                    }
                )
            }
        },
        dismissButton = { CancelButton(onClose, text = "Close") }
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Share this code with the support worker you want to connect with. " +
                    "You must approve their request before you're connected.",
                style = AmicaText.Body
            )

            when {
                generating -> AmicaLoading(text = "Generating your code…")

                code != null && expiresAt != null && !isExpired -> {
                    SettingsItemCard(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = code,
                            style = AmicaText.Title,
                            fontSize = 32.sp,
                            letterSpacing = 6.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                        SettingsChip("Expires in ${countdownText(remainingMillis)}")
                        Spacer(Modifier.height(4.dp))
                    }
                }

                isExpired -> Text("Your pairing code has expired.", style = AmicaText.Body)

                generationError == null -> Text("Tap Generate code to get started.", style = AmicaText.Body)
            }

            generationError?.let { message ->
                SettingsBanner(text = message, isError = true, onDismiss = null)
            }

            SettingsInfoBox(
                "Works once and expires after 10 minutes. A new code replaces the old one. " +
                    "Wait 30 seconds between codes. Closing this doesn't cancel the code or a pending request. " +
                    "This display does not update when someone uses it."
            )
        }
    }
}

// ---------------------------------------------------------
// COVER APP DIALOG
// ---------------------------------------------------------

/** Settings row subtitle: the answers, or a hint when there are none. */
internal fun situationSummary(chips: Set<SituationNeed>): String =
    if (chips.isEmpty()) "Optional. Stays on this phone."
    else SituationNeed.entries.filter { it in chips }.joinToString(", ") { it.label }

@Composable
internal fun SituationDialog(
    current: Set<SituationNeed>,
    onSave: (Set<SituationNeed>) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember(current) { mutableStateOf(current) }

    SettingsDialog(
        title = "What would help most right now?",
        onDismissRequest = onDismiss,
        confirmButton = {
            AmicaTextButton(onClick = { onSave(selected) }) { Text("Save") }
        },
        dismissButton = {
            Row {
                AmicaTextButton(enabled = current.isNotEmpty(), onClick = { onSave(emptySet()) }) { Text("Clear") }
                CancelButton(onDismiss)
            }
        }
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(SITUATION_PRIVACY_NOTE, style = AmicaText.Subtitle)
            SituationChips(selected = selected, onChange = { selected = it })
        }
    }
}

@Composable
internal fun CoverAppDialog(
    currentType: String,
    onSwitch: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val current = if (currentType == COVER_IDLE_CLICKER) COVER_IDLE_CLICKER else COVER_WEATHER
    var selected by remember(current) { mutableStateOf(current) }

    SettingsDialog(
        title = "Choose your cover app",
        onDismissRequest = onDismiss,
        confirmButton = {
            AmicaTextButton(
                enabled = selected != current,
                onClick = { onSwitch(selected) }
            ) { Text("Switch cover") }
        },
        dismissButton = { CancelButton(onDismiss) }
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("This is what anyone sees when they open the app.", style = AmicaText.Subtitle)

            Column(
                modifier = Modifier.selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsRadioCard(
                    title = "Weather forecast",
                    subtitle = "A working weather app",
                    selected = selected == COVER_WEATHER,
                    onSelect = { selected = COVER_WEATHER }
                )
                SettingsRadioCard(
                    title = "Gem Miner idle clicker",
                    subtitle = "A simple tap-to-mine game",
                    selected = selected == COVER_IDLE_CLICKER,
                    onSelect = { selected = COVER_IDLE_CLICKER }
                )
            }

            SettingsInfoBox(
                "Some voice and hidden alerts may not work with the game cover. " +
                    "Check Emergency setup after switching."
            )
        }
    }
}

// ---------------------------------------------------------
// CONFIRMATIONS
// ---------------------------------------------------------

@Composable
internal fun ExtremePrivacyConfirmDialog(onTurnOn: () -> Unit, onCancel: () -> Unit) {
    SettingsDialog(
        title = "Turn on extreme privacy?",
        onDismissRequest = onCancel,
        confirmButton = { AmicaTextButton(onClick = onTurnOn) { Text("Turn on") } },
        dismissButton = { CancelButton(onCancel) }
    ) {
        Text(
            "From now on, if you switch apps, take a call or pull down notifications, " +
                "Amica closes to your cover. You'll need your private code to get back in.",
            style = AmicaText.Body
        )
    }
}

@Composable
internal fun DisguiseOffConfirmDialog(onTurnOff: () -> Unit, onCancel: () -> Unit) {
    SettingsDialog(
        title = "Open straight to your private code?",
        onDismissRequest = onCancel,
        confirmButton = { AmicaTextButton(onClick = onTurnOff) { Text("Turn off cover") } },
        dismissButton = { CancelButton(onCancel) }
    ) {
        Text(
            "Amica will open to a lock screen instead of your cover app. " +
                "Anyone who opens it will see it's locked.",
            style = AmicaText.Body
        )
    }
}

@Composable
internal fun SignOutConfirmDialog(onSignOut: () -> Unit, onCancel: () -> Unit) {
    SettingsDialog(
        title = "Sign out?",
        onDismissRequest = onCancel,
        confirmButton = {
            AmicaTextButton(onClick = onSignOut, contentColor = AmicaBurntOrange) { Text("Sign out") }
        },
        dismissButton = { CancelButton(onCancel) }
    ) {
        Text("Your cover app and privacy settings will reset on this phone.", style = AmicaText.Body)
    }
}

/** Shown instead of [SignOutConfirmDialog] while a check-in timer is running. */
@Composable
internal fun SignOutTimerWarningDialog(
    warning: String,
    onSignOut: () -> Unit,
    onStay: () -> Unit
) {
    SettingsDialog(
        title = "Your timer is still running",
        onDismissRequest = onStay,
        confirmButton = {
            AmicaTextButton(onClick = onSignOut, contentColor = AmicaBurntOrange) { Text("Sign out anyway") }
        },
        dismissButton = {
            AmicaTextButton(onClick = onStay) { Text("Stay signed in") }
        }
    ) {
        Text(warning, style = AmicaText.Body)
    }
}

// ---------------------------------------------------------
// PREVIEWS (none of these need a view model or Firebase)
// ---------------------------------------------------------

private fun previewAttempt(minutesAgo: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        .format(Date(System.currentTimeMillis() - minutesAgo * 60_000L))

private val PreviewSettings = AccountSettingsState(
    accountInformation = AccountInformation(
        firstName = "Jordan",
        lastName = "Lee",
        email = "jordan@example.com",
        phoneNumber = "780-555-0142",
        address = "10 Main Street"
    ),
    disguiseEnabled = true,
    extremePrivacyEnabled = false,
    coverAppType = COVER_WEATHER,
    failedPasscodeAttempts = listOf(previewAttempt(3 * 24 * 60), previewAttempt(26 * 60), previewAttempt(42))
)

@Composable
private fun PreviewPage(
    settings: AccountSettingsState = PreviewSettings,
    loading: Boolean = false,
    error: String? = null,
    unverified: Boolean = false
) {
    AndroidAppTheme {
        AccountSettingsContent(
            settings = settings,
            isProfileLoading = loading,
            profileError = error,
            onDismissProfileError = {},
            onBack = {},
            onAccountInfoClick = {},
            onDisguiseChange = {},
            onCoverAppClick = {},
            onExtremePrivacyChange = {},
            onChangeCodeClick = {},
            onFailedAttemptsClick = {},
            onVoiceSafetyClick = {},
            onSupportPairingClick = {},
            onSignOutClick = {},
            verifyEmailCard = {
                if (unverified) {
                    VerifyEmailCardContent(
                        email = settings.accountInformation.email,
                        cooldownSeconds = 0,
                        busy = false,
                        message = null,
                        isError = false,
                        onSend = {},
                        onCheck = {},
                        modifier = Modifier.padding(bottom = AmicaDimens.SectionSpacing)
                    )
                }
            }
        )
    }
}

@Preview(name = "01 Settings · verified email", showBackground = true, widthDp = 412, heightDp = 1300)
@Composable
private fun SettingsVerifiedPreview() = PreviewPage()

@Preview(name = "02 Settings · unverified email", showBackground = true, widthDp = 412, heightDp = 1500)
@Composable
private fun SettingsUnverifiedPreview() = PreviewPage(unverified = true)

@Preview(name = "03 Settings · error banner and loading", showBackground = true, widthDp = 412, heightDp = 1400)
@Composable
private fun SettingsErrorPreview() = PreviewPage(
    settings = PreviewSettings.copy(
        coverAppType = COVER_IDLE_CLICKER,
        extremePrivacyEnabled = true,
        failedPasscodeAttempts = emptyList()
    ),
    loading = true,
    error = "Couldn't reach the server. Check your connection and try again."
)

@Preview(name = "04 Settings · support account (no pairing row)", showBackground = true, widthDp = 412, heightDp = 1200)
@Composable
private fun SettingsSupportPreview() = PreviewPage(
    settings = PreviewSettings.copy(role = "support", accountInformation = AccountInformation())
)

@Preview(name = "05 Account information", widthDp = 412, heightDp = 800)
@Composable
private fun AccountInformationDialogPreview() {
    AndroidAppTheme {
        AccountInformationDialog(
            accountInformation = PreviewSettings.accountInformation,
            onDismiss = {},
            onSave = { _, _, _, _, _ -> }
        )
    }
}

@Preview(name = "06 Account information · error", widthDp = 412, heightDp = 800)
@Composable
private fun AccountInformationErrorPreview() {
    AndroidAppTheme {
        AccountInformationDialog(
            accountInformation = PreviewSettings.accountInformation.copy(lastName = ""),
            onDismiss = {},
            onSave = { _, _, _, _, _ -> },
            initialErrorMessage = "Last name cannot be empty."
        )
    }
}

@Preview(name = "07 Change private code", widthDp = 412, heightDp = 600)
@Composable
private fun ChangeCodePreview() {
    AndroidAppTheme { ChangePasscodeDialog(onDismiss = {}, onSave = {}) }
}

@Preview(name = "08 Change private code · error", widthDp = 412, heightDp = 600)
@Composable
private fun ChangeCodeErrorPreview() {
    AndroidAppTheme {
        ChangePasscodeDialog(onDismiss = {}, onSave = {}, initialErrorMessage = "The codes don't match.")
    }
}

@Preview(name = "09 Failed attempts", widthDp = 412, heightDp = 700)
@Composable
private fun FailedAttemptsPreview() {
    AndroidAppTheme {
        FailedPasscodeAttemptsDialog(attempts = PreviewSettings.failedPasscodeAttempts, onDismiss = {})
    }
}

@Preview(name = "10 Failed attempts · empty", widthDp = 412, heightDp = 400)
@Composable
private fun FailedAttemptsEmptyPreview() {
    AndroidAppTheme { FailedPasscodeAttemptsDialog(attempts = emptyList(), onDismiss = {}) }
}

@Composable
private fun PairingPreview(
    code: String? = null,
    remainingMillis: Long? = null,
    generating: Boolean = false,
    error: String? = null
) {
    val now = 1_000_000L
    AndroidAppTheme {
        SupportPairingCodeDialogContent(
            code = code,
            expiresAt = remainingMillis?.let { now + it },
            generating = generating,
            generationError = error,
            currentTime = now,
            onGenerate = {},
            onClose = {}
        )
    }
}

@Preview(name = "11 Pairing · start", widthDp = 412, heightDp = 700)
@Composable
private fun PairingStartPreview() = PairingPreview()

@Preview(name = "12 Pairing · generating", widthDp = 412, heightDp = 700)
@Composable
private fun PairingGeneratingPreview() = PairingPreview(generating = true)

@Preview(name = "13 Pairing · code", widthDp = 412, heightDp = 800)
@Composable
private fun PairingCodePreview() = PairingPreview(code = "K7Q4M2", remainingMillis = 9 * 60_000L + 41_000L)

@Preview(name = "14 Pairing · expired", widthDp = 412, heightDp = 700)
@Composable
private fun PairingExpiredPreview() = PairingPreview(code = "K7Q4M2", remainingMillis = 0L)

@Preview(name = "15 Pairing · error", widthDp = 412, heightDp = 700)
@Composable
private fun PairingErrorPreview() = PairingPreview(error = "Please wait 30 seconds before making a new code.")

@Preview(name = "16 Cover app", widthDp = 412, heightDp = 800)
@Composable
private fun CoverAppPreview() {
    AndroidAppTheme { CoverAppDialog(currentType = COVER_WEATHER, onSwitch = {}, onDismiss = {}) }
}

@Preview(name = "17 Confirm · extreme privacy on", widthDp = 412, heightDp = 500)
@Composable
private fun ExtremePrivacyConfirmPreview() {
    AndroidAppTheme { ExtremePrivacyConfirmDialog(onTurnOn = {}, onCancel = {}) }
}

@Preview(name = "18 Confirm · open to cover off", widthDp = 412, heightDp = 500)
@Composable
private fun DisguiseOffConfirmPreview() {
    AndroidAppTheme { DisguiseOffConfirmDialog(onTurnOff = {}, onCancel = {}) }
}

@Preview(name = "19 Confirm · sign out", widthDp = 412, heightDp = 400)
@Composable
private fun SignOutConfirmPreview() {
    AndroidAppTheme { SignOutConfirmDialog(onSignOut = {}, onCancel = {}) }
}

@Preview(name = "20 Confirm · sign out with timer", widthDp = 412, heightDp = 500)
@Composable
private fun SignOutTimerPreview() {
    AndroidAppTheme {
        SignOutTimerWarningDialog(
            warning = "Signing out doesn't stop your check-in timer. Your contacts will be alerted unless you " +
                "sign in again and check in. This phone won't remind you or send texts.",
            onSignOut = {},
            onStay = {}
        )
    }
}
