package com.example.androidapp.pages.accountsettings
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.data.CheckInTimerStore
import com.example.androidapp.pages.emergency.CheckInTimerLogic
import com.google.firebase.auth.FirebaseAuth
import com.example.androidapp.pages.emailverification.VerifyEmailCard
import android.widget.Toast
import com.example.androidapp.security.PrivacyDialogFocus

import android.net.Uri
import android.util.Patterns
import androidx.compose.material3.CircularProgressIndicator
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.pages.quickexit.ExitButtonViewModel
import com.example.androidapp.repository.AccountInformation
import com.example.androidapp.repository.UserDocument
import com.example.androidapp.ui.theme.AndroidAppTheme
import com.example.androidapp.utils.getFileNameFromUri
import java.util.UUID
import com.example.androidapp.pages.weather.PASSCODE_LENGTH
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableLongStateOf
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaCardSurface
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaAlertDialog
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.components.AmicaSectionTitle
import com.example.androidapp.ui.components.AmicaRow
import com.example.androidapp.ui.components.AmicaSwitchRow
import com.example.androidapp.ui.theme.AmicaMutedInk


// ---------------------------------------------------------
// ACCOUNT SETTINGS PAGE
// ---------------------------------------------------------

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
    var signOutWarning by remember {
        mutableStateOf<String?>(null)
    }

    signOutWarning?.let { warning ->
        AmicaAlertDialog(
            modifier = Modifier.trackPrivacyInteraction(),
            onDismissRequest = { signOutWarning = null },
            title = { Text("Your timer is still running") },
            text = {
                PrivacyDialogFocus()
                Text(warning)
            },
            confirmButton = {
                AmicaTextButton(
                    onClick = {
                    signOutWarning = null
                    onLogoutClick()
                }
                ) { Text("Sign out anyway") }
            },
            dismissButton = {
                AmicaTextButton(onClick = { signOutWarning = null }) { Text("Stay signed in") }
            }
        )
    }


    var showAccountInfoDialog by remember {
        mutableStateOf(false)
    }


    var showChangePasscodeDialog by remember {
        mutableStateOf(false)
    }


    var showUploadedDocumentsDialog by remember {
        mutableStateOf(false)
    }


    var showFailedAttemptsDialog by remember {
        mutableStateOf(false)
    }

    var showPairingCodeDialog by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(Unit) {
        viewModel.loadProfile()
    }
    // ---------------------------------------------------------
    // QUICK EXIT
    // ---------------------------------------------------------

    LaunchedEffect(
        exitButtonViewModel.quickExitRequested
    ) {

        if (exitButtonViewModel.quickExitRequested) {

            onQuickExit()

            exitButtonViewModel.clearQuickExitRequest()
        }
    }


    // ---------------------------------------------------------
    // MAIN SETTINGS PAGE
    // ---------------------------------------------------------


    AmicaScreen(modifier = modifier) {


        // -------------------------------------------------
        // HEADER
        // -------------------------------------------------

        AmicaTopBar(
            title = "Settings",
            onBack = {
                onBackButtonClick()
            }
        )


        Spacer(
            modifier = Modifier.height(24.dp)
        )

        // Shows only while the email is unverified (hidden in previews).
        VerifyEmailCard(modifier = Modifier.padding(bottom = 24.dp))


        // -------------------------------------------------
        // ACCOUNT
        // -------------------------------------------------

        SettingSectionHeader(
            title = "Account"
        )


        Spacer(
            modifier = Modifier.height(12.dp)
        )


        SettingRowItem(
            title = "Account Information",

            onClick = {

                showAccountInfoDialog = true

                onAccountInfoClick()
            }
        )


        Spacer(
            modifier = Modifier.height(12.dp)
        )


        SettingRowItem(
            title = "Change Passcode",

            onClick = {

                showChangePasscodeDialog = true

                onChangePasscodeClick()
            }
        )


        Spacer(
            modifier = Modifier.height(12.dp)
        )


        SettingRowItem(
            title = "Uploaded Personal Documents",

            onClick = {

                // Refreshes the repository-backed document list.
                // Khoan can later connect the repository to Firebase.
                viewModel.refreshUploadedDocuments()

                showUploadedDocumentsDialog = true

                onUploadedDocumentsClick()
            }
        )


        Spacer(
            modifier = Modifier.height(12.dp)
        )


        SettingRowItem(
            title = "Failed Passcode Attempts",

            onClick = {
                viewModel.refreshFailedAttempts()
                showFailedAttemptsDialog = true
            }
        )


        Spacer(modifier = Modifier.height(12.dp))

        SettingRowItem(
            title = "Support Pairing Code",
            onClick = { showPairingCodeDialog = true }
        )


        Spacer(
            modifier = Modifier.height(28.dp)
        )


        // -------------------------------------------------
        // PRIVACY & LOCATION
        // -------------------------------------------------

        SettingSectionHeader(
            title = "Privacy & Location"
        )


        Spacer(
            modifier = Modifier.height(12.dp)
        )


        SettingToggleRowItem(
            title = "Location Sharing Enabled",

            isToggled =
                settings.locationSharingEnabled,

            switched = { newValue ->

                viewModel.updateLocationSharing(
                    newValue
                )
            }
        )


        Spacer(
            modifier = Modifier.height(12.dp)
        )


        SettingToggleRowItem(
            title = "Disguised App Toggle",

            isToggled =
                settings.disguiseEnabled,

            switched = { newValue ->

                viewModel.updateDisguiseMode(
                    newValue
                )
            }
        )


        Spacer(
            modifier = Modifier.height(12.dp)
        )


        SettingRowItem(
            title = "Cover App: ${if (settings.coverAppType == "IDLE_CLICKER") "Gem Miner Idle Clicker" else "Weather Forecast"}",
            onClick = {
                val nextType = if (settings.coverAppType == "IDLE_CLICKER") "WEATHER" else "IDLE_CLICKER"
                viewModel.updateCoverAppType(nextType)
            }
        )


        Spacer(
            modifier = Modifier.height(28.dp)
        )


        SettingToggleRowItem(
            title = "Extreme Privacy",
            isToggled = settings.extremePrivacyEnabled,
            switched = { enabled ->
                viewModel.updateExtremePrivacy(enabled)
            }
        )
        AmicaTextButton(
            onClick = onVoiceSafetyClick
        ) {
            Text(
                "Voice Safety — Configure and Test"
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        // -------------------------------------------------
        // NOTIFICATIONS
        // -------------------------------------------------

        SettingSectionHeader(
            title = "Notifications"
        )


        Spacer(
            modifier = Modifier.height(12.dp)
        )


        SettingToggleRowItem(
            title = "Email Notifications",

            isToggled =
                settings.emailNotificationsEnabled,

            switched = { newValue ->

                viewModel.updateEmailNotifications(
                    newValue
                )
            }
        )
        Spacer(
            modifier = Modifier.height(12.dp)
        )

        SettingRowItem(
            title = "Log Out",
            onClick = {
                signOutWarning = CheckInTimerLogic.signOutWarning(
                    CheckInTimerStore.load(signOutContext),
                    FirebaseAuth.getInstance().currentUser?.uid
                )
                if (signOutWarning == null) onLogoutClick()
            }
        )

    }


    // ---------------------------------------------------------
    // ACCOUNT INFORMATION POPUP
    // ---------------------------------------------------------

    if (showAccountInfoDialog) {

        AccountInformationDialog(

            accountInformation =
                settings.accountInformation,

            onDismiss = {

                showAccountInfoDialog = false
            },

            onSave = {
                    firstName,
                    lastName,
                    email,
                    phoneNumber,
                    address ->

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


    // ---------------------------------------------------------
    // CHANGE PASSCODE POPUP
    // ---------------------------------------------------------

    if (showChangePasscodeDialog) {

        ChangePasscodeDialog(

            onDismiss = {

                showChangePasscodeDialog = false
            },

            onSave = { newPasscode ->

                viewModel.changeDisguisePasscode(
                    newPasscode
                )

                showChangePasscodeDialog = false
            }
        )
    }


    // ---------------------------------------------------------
    // UPLOADED DOCUMENTS POPUP
    // ---------------------------------------------------------

    if (showUploadedDocumentsDialog) {

        UploadedDocumentsDialog(
            onDocumentPickerActiveChange = onDocumentPickerActiveChange,

            documents =
                settings.uploadedDocuments,

            onAddDocument = { doc ->
                viewModel.addUploadedDocument(doc)
            },

            onDismiss = {

                showUploadedDocumentsDialog = false
            }
        )
    }


    // ---------------------------------------------------------
    // FAILED PASSCODE ATTEMPTS POPUP
    // ---------------------------------------------------------

    if (showFailedAttemptsDialog) {
        FailedPasscodeAttemptsDialog(
            attempts = settings.failedPasscodeAttempts,
            onDismiss = {
                showFailedAttemptsDialog = false
            }
        )
    }


    if (showPairingCodeDialog) {
        var currentTime by remember {
            mutableLongStateOf(System.currentTimeMillis())
        }

        LaunchedEffect(Unit) {
            while (true) {
                currentTime = System.currentTimeMillis()
                delay(1000L)
            }
        }

        val code = viewModel.pairingCode
        val expiresAt = viewModel.pairingCodeExpiresAt
        val generating = viewModel.isGeneratingPairingCode
        val generationError = viewModel.pairingCodeError

        val remainingMillis = expiresAt?.let {
            (it - currentTime).coerceAtLeast(0L)
        } ?: 0L

        val isExpired = expiresAt != null && remainingMillis == 0L
        val remainingSeconds = (remainingMillis + 999L) / 1000L
        val minutes = remainingSeconds / 60L
        val seconds = remainingSeconds % 60L

        AmicaAlertDialog(
            modifier = Modifier.trackPrivacyInteraction(),
            onDismissRequest = {
                showPairingCodeDialog = false
            },
            title = {
                Text("Support Pairing Code")
            },
            text = {
                PrivacyDialogFocus()

                Column(
                    modifier = Modifier.verticalScroll(
                        rememberScrollState()
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Share this code with the Support account " +
                                "you want to connect with. You must approve " +
                                "their request before the connection is accepted."
                    )

                    when {
                        generating -> {
                            CircularProgressIndicator()
                            Text("Generating your code...")
                        }

                        code != null &&
                                expiresAt != null &&
                                !isExpired -> {
                            Text(
                                text = code,
                                style = AmicaText.Title
                            )

                            Text(
                                text = "Expires in %02d:%02d".format(
                                    minutes,
                                    seconds
                                )
                            )

                            Text(
                                "The code can be used once. " +
                                        "This display does not update when " +
                                        "someone uses it.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        isExpired -> {
                            Text("Your pairing code has expired.")
                        }

                        generationError == null -> {
                            Text("Tap Generate Code to get started.")
                        }
                    }

                    generationError?.let { message ->
                        Text(
                            text = message,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Text(
                        "Codes expire after 10 minutes. Generating a " +
                                "new code replaces your previous code. " +
                                "Wait at least 30 seconds between generations.",
                        style = MaterialTheme.typography.bodySmall
                    )

                    Text(
                        "Closing this dialog does not cancel the code " +
                                "or a pending connection request.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                AmicaTextButton(
                    enabled = !generating,
                    onClick = {
                        currentTime = System.currentTimeMillis()
                        viewModel.generatePairingCode()
                    }
                ) {
                    Text(
                        when {
                            generating -> "Generating..."
                            code != null -> "Generate New Code"
                            else -> "Generate Code"
                        }
                    )
                }
            },
            dismissButton = {
                AmicaTextButton(
                    onClick = {
                        showPairingCodeDialog = false
                    }
                ) {
                    Text("Close")
                }
            }
        )
    }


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
    ) -> Unit
) {

    var firstName by remember(accountInformation.firstName) {
        mutableStateOf(accountInformation.firstName)
    }

    var lastName by remember(accountInformation.lastName) {
        mutableStateOf(accountInformation.lastName)
    }

    var email by remember(accountInformation.email) {
        mutableStateOf(accountInformation.email)
    }

    var phoneNumber by remember(accountInformation.phoneNumber) {
        mutableStateOf(accountInformation.phoneNumber)
    }

    var address by remember(accountInformation.address) {
        mutableStateOf(accountInformation.address)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }


    AmicaAlertDialog(
        modifier = Modifier.trackPrivacyInteraction(),
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Account Information"
            )
        },
        text = {
            PrivacyDialogFocus()

            Column(
                modifier = Modifier.verticalScroll(
                    rememberScrollState()
                )
            ) {

                AmicaTextField(
                    value = firstName,
                    onValueChange = {
                        firstName = it
                        errorMessage = ""
                    },
                    label = "First Name",
                    singleLine = true
                )


                Spacer(
                    modifier = Modifier.height(10.dp)
                )


                AmicaTextField(
                    value = lastName,
                    onValueChange = {
                        lastName = it
                        errorMessage = ""
                    },
                    label = "Last Name",
                    singleLine = true
                )


                Spacer(
                    modifier = Modifier.height(10.dp)
                )


                AmicaTextField(
                    value = email,
                    onValueChange = {},
                    readOnly = true,
                    label = "Email",
                    singleLine = true
                )


                Spacer(
                    modifier = Modifier.height(10.dp)
                )


                AmicaTextField(
                    value = phoneNumber,
                    onValueChange = {
                        phoneNumber = it
                        errorMessage = ""
                    },
                    label = "Phone Number",
                    singleLine = true
                )


                Spacer(
                    modifier = Modifier.height(10.dp)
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

                    Spacer(
                        modifier = Modifier.height(10.dp)
                    )

                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = AmicaText.Subtitle
                    )
                }
            }
        },
        confirmButton = {

            AmicaTextButton(
                onClick = {

                    when {

                        firstName.isBlank() -> {
                            errorMessage =
                                "First name cannot be empty."
                        }

                        lastName.isBlank() -> {
                            errorMessage =
                                "Last name cannot be empty."
                        }

                        email.isBlank() -> {
                            errorMessage =
                                "Email cannot be empty."
                        }

                        !Patterns.EMAIL_ADDRESS.matcher(
                            email.trim()
                        ).matches() -> {
                            errorMessage =
                                "Please enter a valid email address."
                        }

                        else -> {

                            onSave(
                                firstName.trim(),
                                lastName.trim(),
                                email.trim(),
                                phoneNumber.trim(),
                                address.trim()
                            )
                        }
                    }
                }
            ) {

                Text(
                    text = "Save"
                )
            }
        },
        dismissButton = {

            AmicaTextButton(
                onClick = onDismiss
            ) {

                Text(
                    text = "Cancel",
                    color = AmicaMutedInk
                )
            }
        }
    )
}


// ---------------------------------------------------------
// CHANGE PASSCODE DIALOG
// ---------------------------------------------------------

@Composable
fun ChangePasscodeDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {

    var newPasscode by remember {
        mutableStateOf("")
    }


    var confirmPasscode by remember {
        mutableStateOf("")
    }


    var errorMessage by remember {
        mutableStateOf("")
    }


    AmicaAlertDialog(
        modifier = Modifier.trackPrivacyInteraction(),
        onDismissRequest = onDismiss,
        title = {

            Text(
                text = "Change Passcode"
            )
        },
        text = {
            PrivacyDialogFocus()

            Column {

                Text(
                    text =
                        "Enter a new passcode for the disguised application.",
                    style = AmicaText.Subtitle
                )


                Spacer(
                    modifier =
                        Modifier.height(16.dp)
                )


                AmicaTextField(
                    value = newPasscode,
                    onValueChange = {

                        newPasscode = it

                        errorMessage = ""
                    },
                    label = "New Passcode",
                    singleLine = true,
                    visualTransformation =
                        PasswordVisualTransformation()
                )


                Spacer(
                    modifier =
                        Modifier.height(12.dp)
                )


                AmicaTextField(
                    value = confirmPasscode,
                    onValueChange = {

                        confirmPasscode = it

                        errorMessage = ""
                    },
                    label = "Confirm Passcode",
                    singleLine = true,
                    visualTransformation =
                        PasswordVisualTransformation()
                )


                if (errorMessage.isNotEmpty()) {

                    Spacer(
                        modifier =
                            Modifier.height(10.dp)
                    )


                    Text(
                        text = errorMessage,
                        color =
                            MaterialTheme.colorScheme.error,
                        style = AmicaText.Subtitle
                    )
                }
            }
        },
        confirmButton = {

            AmicaTextButton(
                onClick = {

                    when {

                        newPasscode.isBlank() -> {

                            errorMessage =
                                "Passcode cannot be empty."
                        }


                        newPasscode.length != PASSCODE_LENGTH || !newPasscode.all { it.isDigit() } -> {
                            errorMessage = "Passcode must be exactly $PASSCODE_LENGTH digits."
                        }


                        newPasscode != confirmPasscode -> {

                            errorMessage =
                                "Passcodes do not match."
                        }


                        else -> {

                            onSave(
                                newPasscode
                            )
                        }
                    }
                }
            ) {

                Text(
                    text = "Save"
                )
            }
        },
        dismissButton = {

            AmicaTextButton(
                onClick = onDismiss
            ) {

                Text(
                    text = "Cancel",
                    color = AmicaMutedInk
                )
            }
        }
    )
}


// ---------------------------------------------------------
// UPLOADED DOCUMENTS DIALOG
// ---------------------------------------------------------

@Composable
fun UploadedDocumentsDialog(
    documents: List<UserDocument>,
    onAddDocument: (UserDocument) -> Unit = {},
    onDismiss: () -> Unit,
    onDocumentPickerActiveChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        onDocumentPickerActiveChange(false)
        if (uri != null) {
            val fileName = getFileNameFromUri(context, uri) ?: "Uploaded Document"
            val extension = fileName.substringAfterLast('.', "").uppercase()
            val typeLabel = if (extension.isNotBlank() && extension != fileName) "$extension File" else "Personal Document"
            onAddDocument(
                UserDocument(
                    id = UUID.randomUUID().toString(),
                    name = fileName,
                    type = typeLabel,
                    storagePath = uri.toString()
                )
            )
        }
    }

    AmicaAlertDialog(
        modifier = Modifier.trackPrivacyInteraction(),
        onDismissRequest = onDismiss,
        title = {

            Text(
                text = "Uploaded Personal Documents"
            )
        },
        text = {
            PrivacyDialogFocus()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(
                        rememberScrollState()
                    )
            ) {

                AmicaPrimaryButton(
                    onClick = {
                        onDocumentPickerActiveChange(true)
                        try {
                            filePickerLauncher.launch("*/*")
                        } catch (exception: RuntimeException) {
                            onDocumentPickerActiveChange(false)
                            Toast.makeText(
                                context,
                                "Unable to open the file picker. Please try again.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Text(
                        text = "+ Upload New Document"
                    )
                }

                if (documents.isEmpty()) {

                    Text(
                        text =
                            "No personal documents have been uploaded yet.",
                        style = AmicaText.Body
                    )

                } else {

                    documents.forEach { document ->

                        UploadedDocumentItem(
                            document = document
                        )


                        Spacer(
                            modifier =
                                Modifier.height(12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {

            AmicaTextButton(
                onClick = onDismiss
            ) {

                Text(
                    text = "Close"
                )
            }
        }
    )
}


// ---------------------------------------------------------
// UPLOADED DOCUMENT ITEM
// ---------------------------------------------------------

@Composable
fun UploadedDocumentItem(
    document: UserDocument
) {

    AmicaCardSurface(
        modifier = Modifier.fillMaxWidth()
    ) {

        Column(
            modifier =
                Modifier.padding(16.dp)
        ) {

            Text(
                text =
                    if (document.name.isNotBlank()) {
                        document.name
                    } else {
                        "Uploaded Document"
                    },
                style = AmicaText.Section
            )


            Spacer(
                modifier =
                    Modifier.height(6.dp)
            )


            Text(
                text =
                    if (document.type.isNotBlank()) {
                        "Type: ${document.type}"
                    } else {
                        "Type: Document"
                    },
                style = AmicaText.Subtitle
            )
        }
    }
}


// ---------------------------------------------------------
// FAILED PASSCODE ATTEMPTS DIALOG
// ---------------------------------------------------------

@Composable
fun FailedPasscodeAttemptsDialog(
    attempts: List<String>,
    onDismiss: () -> Unit
) {
    AmicaAlertDialog(
        modifier = Modifier.trackPrivacyInteraction(),
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Failed Passcode Attempts"
            )
        },
        text = {
            PrivacyDialogFocus()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (attempts.isEmpty()) {
                    Text(
                        text = "No failed passcode attempts recorded.",
                        style = AmicaText.Body
                    )
                } else {
                    attempts.forEach { timestamp ->
                        FailedPasscodeAttemptItem(timestamp = timestamp)
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        },
        confirmButton = {
            AmicaTextButton(onClick = onDismiss) {
                Text(
                    text = "Close"
                )
            }
        }
    )
}


// ---------------------------------------------------------
// FAILED PASSCODE ATTEMPT ITEM
// ---------------------------------------------------------

@Composable
fun FailedPasscodeAttemptItem(
    timestamp: String
) {
    AmicaCardSurface(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "Failed Attempt",
                color = MaterialTheme.colorScheme.error,
                style = AmicaText.Section
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Time: $timestamp",
                style = AmicaText.Subtitle
            )
        }
    }
}


// ---------------------------------------------------------
// PREVIEW
// ---------------------------------------------------------

@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892
)
@Composable
fun AccountSettingsPagePreview() {

    AndroidAppTheme {

        AccountSettingsPage(

            viewModel = remember {
                AccountSettingsViewModel()
            },

            exitButtonViewModel = remember {
                ExitButtonViewModel()
            },

            onUploadedDocumentsClick = {},

            onChangePasscodeClick = {},

            onAccountInfoClick = {},

            onBackButtonClick = {},

            onQuickExit = {}
        )
    }
}


@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 600,
    name = "Settings rows"
)
@Composable
private fun SettingRowsPreview() {

    AndroidAppTheme {

        AmicaScreen {
            AmicaTopBar(title = "Settings", onBack = {})
            Spacer(Modifier.height(24.dp))
            SettingSectionHeader(title = "Account")
            Spacer(Modifier.height(12.dp))
            SettingRowItem(title = "Account Information", onClick = {})
            Spacer(Modifier.height(12.dp))
            SettingToggleRowItem(
                title = "Extreme Privacy",
                isToggled = true,
                switched = {}
            )
        }
    }
}


@Preview(
    widthDp = 412,
    heightDp = 700,
    name = "Account information"
)
@Composable
private fun AccountInformationDialogPreview() {

    AndroidAppTheme {

        AccountInformationDialog(
            accountInformation = AccountInformation(),
            onDismiss = {},
            onSave = { _, _, _, _, _ -> }
        )
    }
}


// ---------------------------------------------------------
// SECTION HEADER
// ---------------------------------------------------------

@Composable
fun SettingSectionHeader(
    title: String
) {
    AmicaSectionTitle(title)
}


// ---------------------------------------------------------
// SETTING ROW
// ---------------------------------------------------------

@Composable
fun SettingRowItem(
    title: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    AmicaRow(
        title = title,
        onClick = onClick,
        modifier = modifier
    )
}


// ---------------------------------------------------------
// TOGGLE ROW
// ---------------------------------------------------------

@Composable
fun SettingToggleRowItem(
    title: String,
    modifier: Modifier = Modifier,
    isToggled: Boolean = false,
    switched: (Boolean) -> Unit
) {
    AmicaSwitchRow(
        title = title,
        checked = isToggled,
        onCheckedChange = switched,
        modifier = modifier
    )
}


// ---------------------------------------------------------
// EMERGENCY EXIT CONTAINER
// ---------------------------------------------------------

@Composable
fun EmergencyExitContainer(
    modifier: Modifier = Modifier
) {

    Surface(
        modifier =
            modifier.fillMaxWidth(),

        color =
            Color(0xFFD9D9D9)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    vertical = 12.dp
                ),

            horizontalArrangement =
                Arrangement.SpaceEvenly,

            verticalAlignment =
                Alignment.CenterVertically
        ) {

            EmergencyExitLabel(
                label = "Exit"
            )
        }
    }
}


// ---------------------------------------------------------
// EMERGENCY EXIT LABEL
// ---------------------------------------------------------

@Composable
fun EmergencyExitLabel(
    label: String,
    modifier: Modifier = Modifier
) {

    Column(
        modifier = modifier,

        horizontalAlignment =
            Alignment.CenterHorizontally,

        verticalArrangement =
            Arrangement.Center
    ) {

        Box {}


        Spacer(
            modifier =
                Modifier.height(4.dp)
        )


        Text(
            text = label,
            fontSize = 14.sp,
            color = Color.Black
        )
    }
}
