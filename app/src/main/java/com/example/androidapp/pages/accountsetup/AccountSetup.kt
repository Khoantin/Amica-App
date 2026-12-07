package com.example.androidapp.pages.accountsetup

import android.net.Uri
import android.util.Patterns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.R
import com.example.androidapp.data.TrustedContact
import com.example.androidapp.pages.resources.SituationNeed
import com.example.androidapp.pages.weather.PASSCODE_LENGTH
import com.example.androidapp.repository.SettingsRepository
import com.example.androidapp.repository.UserDocument
import com.example.androidapp.security.PrivacyDialogFocus
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.ui.theme.AmicaCoral
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme
import com.example.androidapp.utils.getFileNameFromUri
import java.io.File
import java.util.UUID


// ---------------------------------------------------------
// STATE
// ---------------------------------------------------------

data class AccountSetupState(
    val accountType: String? = null,
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val address: String = "",
    val username: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val uploadedDocuments: List<String> = emptyList(),
    val trustedContacts: List<TrustedContact> = emptyList(),
    // Saved only to this phone (SituationRepository), never to the profile.
    val situation: Set<SituationNeed> = emptySet()
)


// ---------------------------------------------------------
// BACK BUTTON
// ---------------------------------------------------------

@Composable
fun AccountSetupBackButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            tint = AmicaTeal,
            modifier = Modifier.size(24.dp)
        )
    }
}


// ---------------------------------------------------------
// LANDING
// ---------------------------------------------------------

@Composable
fun AccountLandingStep(
    onLoginClick: () -> Unit = {},
    onCreateAccountClick: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Spacer(
            modifier = Modifier.weight(0.8f)
        )

        Image(
            painter = painterResource(
                id = R.drawable.amica_logo
            ),
            contentDescription = "Amica Logo",
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(horizontal = 26.dp)
        )

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        Text(
            text = "A private space for support, safety and connection.",
            fontSize = 14.sp,
            color = AmicaMutedInk,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 30.dp)
        )

        Spacer(
            modifier = Modifier.weight(1f)
        )

        Button(
            onClick = onLoginClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AmicaTeal,
                contentColor = Color.White
            )
        ) {
            Text(
                text = "Log In",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(
            modifier = Modifier.height(12.dp)
        )

        OutlinedButton(
            onClick = onCreateAccountClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(28.dp)
        ) {
            Text(
                text = "Create Account",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = AmicaTeal
            )
        }

        Spacer(
            modifier = Modifier.height(52.dp)
        )
    }
}


// ---------------------------------------------------------
// ACCOUNT TYPE
// ---------------------------------------------------------

@Composable
fun AccountTypeStep(
    selectedAccountType: String? = null,
    onAccountTypeSelected: (String) -> Unit = {},
    onBackClick: () -> Unit = {},
    onContinueClick: () -> Unit = {},
    onAdminClick: () -> Unit = {}
) {
    var showError by remember {
        mutableStateOf(false)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp)
    ) {

        Spacer(
            modifier = Modifier.height(6.dp)
        )

        AccountSetupBackButton(
            onClick = onBackClick
        )

        Text(
            text = "Create your account",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = AmicaTeal
        )

        Spacer(
            modifier = Modifier.height(5.dp)
        )

        Text(
            text = "Choose how you'll use Amica.",
            fontSize = 14.sp,
            color = AmicaMutedInk
        )

        Spacer(
            modifier = Modifier.height(18.dp)
        )

        AccountTypeOption(
            title = "Personal Account",
            subtitle = "I'm using Amica for myself",
            selected = selectedAccountType == "Normal User",
            onClick = {
                onAccountTypeSelected("Normal User")
                showError = false
            }
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )

        AccountTypeOption(
            title = "Support Account",
            subtitle = "I'm here to support someone",
            selected = selectedAccountType == "Support User",
            onClick = {
                onAccountTypeSelected("Support User")
                showError = false
            }
        )

        if (
            showError &&
            selectedAccountType == null
        ) {
            Spacer(
                modifier = Modifier.height(8.dp)
            )

            Text(
                text = "Please select an account type",
                color = MaterialTheme.colorScheme.error,
                fontSize = 13.sp
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End
        ) {

            Text(
                text = "Administrator?",
                fontSize = 13.sp,
                color = AmicaMutedInk
            )

            Text(
                text = "Log in",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = AmicaTeal,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .clickable {
                        onAdminClick()
                    }
                    .padding(vertical = 1.dp)
            )
        }
        Spacer(
            modifier = Modifier.weight(1f)
        )

        Button(
            onClick = {
                if (selectedAccountType == null) {
                    showError = true
                } else {
                    onContinueClick()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AmicaTeal,
                contentColor = Color.White
            )
        ) {
            Text(
                text = "Continue",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(
            modifier = Modifier.height(24.dp)
        )
    }
}


// ---------------------------------------------------------
// ACCOUNT TYPE OPTION
// ---------------------------------------------------------

@Composable
fun AccountTypeOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onClick()
            },
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            color =
                if (selected) {
                    AmicaCoral.copy(alpha = 0.45f)
                } else {
                    AmicaTeal.copy(
                        alpha = 0.18f
                    )
                }
        ),
        colors = CardDefaults.cardColors(
            containerColor =
                if (selected) {
                    AmicaPeach
                } else {
                    AmicaSurface
                }
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation =
                if (selected) {
                    3.dp
                } else {
                    1.dp
                }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 20.dp,
                    vertical = 16.dp
                )
        ) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = AmicaTeal
            )

            Spacer(
                modifier = Modifier.height(3.dp)
            )

            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = AmicaMutedInk
            )

        }
    }
}


// ---------------------------------------------------------
// PERSONAL INFORMATION
// ---------------------------------------------------------

@Composable
fun PersonalInformationStep(
    firstName: String = "",
    onFirstNameChange: (String) -> Unit = {},

    lastName: String = "",
    onLastNameChange: (String) -> Unit = {},

    email: String = "",
    onEmailChange: (String) -> Unit = {},

    phoneNumber: String = "",
    onPhoneNumberChange: (String) -> Unit = {},

    address: String = "",
    onAddressChange: (String) -> Unit = {},

    username: String = "",
    onUsernameChange: (String) -> Unit = {},

    password: String = "",
    onPasswordChange: (String) -> Unit = {},

    confirmPassword: String = "",
    onConfirmPasswordChange: (String) -> Unit = {},

    onBackClick: () -> Unit = {},
    onNextClick: () -> Unit = {}
) {
    var showErrors by remember {
        mutableStateOf(false)
    }

    val isFirstNameError =
        showErrors && firstName.isBlank()

    val isLastNameError =
        showErrors && lastName.isBlank()

    val isPhoneError =
        showErrors && phoneNumber.isBlank()

    val isAddressError =
        showErrors && address.isBlank()

    val isUsernameError =
        showErrors && username.isBlank()

    val isEmailError =
        showErrors &&
                !Patterns.EMAIL_ADDRESS
                    .matcher(email.trim())
                    .matches()

    val isPasswordError =
        showErrors &&
                password.length < 8

    val isConfirmPasswordError =
        showErrors &&
                (
                        confirmPassword.isBlank() ||
                                confirmPassword != password
                        )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                MaterialTheme.colorScheme.background
            )
            .safeDrawingPadding()
            .verticalScroll(
                rememberScrollState()
            )
            .padding(horizontal = 24.dp)
    ) {

        Spacer(
            modifier = Modifier.height(6.dp)
        )

        AccountSetupBackButton(
            onClick = onBackClick
        )

        Text(
            text = "Create your account",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = AmicaTeal
        )

        Spacer(
            modifier = Modifier.height(4.dp)
        )

        Text(
            text = "Tell us a little about yourself.",
            fontSize = 14.sp,
            color = AmicaMutedInk
        )

        Spacer(
            modifier = Modifier.height(16.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement =
                Arrangement.SpaceBetween
        ) {
            Text(
                text = "Personal information",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = AmicaTeal
            )

            Text(
                text = "Step 1 of 3",
                fontSize = 13.sp,
                color = AmicaMutedInk
            )
        }

        Spacer(
            modifier = Modifier.height(7.dp)
        )

        LinearProgressIndicator(
            progress = {
                0.33f
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp),
            color = AmicaTeal,
            trackColor =
                AmicaTeal.copy(
                    alpha = 0.10f
                )
        )

        Spacer(
            modifier = Modifier.height(20.dp)
        )


        // ABOUT YOU

        Text(
            text = "About you",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = AmicaTeal
        )

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        AccountSetupTextField(
            value = firstName,
            onValueChange = onFirstNameChange,
            label = "First name *",
            isError = isFirstNameError,
            errorMessage =
                if (isFirstNameError) {
                    "First name cannot be empty"
                } else {
                    null
                }
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )

        AccountSetupTextField(
            value = lastName,
            onValueChange = onLastNameChange,
            label = "Last name *",
            isError = isLastNameError,
            errorMessage =
                if (isLastNameError) {
                    "Last name cannot be empty"
                } else {
                    null
                }
        )

        Spacer(
            modifier = Modifier.height(22.dp)
        )


        // CONTACT DETAILS

        Text(
            text = "Contact details",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = AmicaTeal
        )

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        AccountSetupTextField(
            value = email,
            onValueChange = onEmailChange,
            label = "Email *",
            isError = isEmailError,
            errorMessage =
                if (isEmailError) {
                    "Enter a valid email address"
                } else {
                    null
                }
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )

        AccountSetupTextField(
            value = phoneNumber,
            onValueChange = onPhoneNumberChange,
            label = "Phone number *",
            isError = isPhoneError,
            errorMessage =
                if (isPhoneError) {
                    "Phone number cannot be empty"
                } else {
                    null
                }
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )

        AccountSetupTextField(
            value = address,
            onValueChange = onAddressChange,
            label = "Address *",
            isError = isAddressError,
            errorMessage =
                if (isAddressError) {
                    "Address cannot be empty"
                } else {
                    null
                }
        )

        Spacer(
            modifier = Modifier.height(22.dp)
        )


        // ACCOUNT SECURITY

        Text(
            text = "Account security",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = AmicaTeal
        )

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        AccountSetupTextField(
            value = username,
            onValueChange = onUsernameChange,
            label = "Username *",
            isError = isUsernameError,
            errorMessage =
                if (isUsernameError) {
                    "Username cannot be empty"
                } else {
                    null
                }
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )

        AccountSetupTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = "Password *",
            isPassword = true,
            isError = isPasswordError,
            errorMessage =
                if (isPasswordError) {
                    "Password must be at least 8 characters"
                } else {
                    null
                }
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )

        AccountSetupTextField(
            value = confirmPassword,
            onValueChange = onConfirmPasswordChange,
            label = "Confirm password *",
            isPassword = true,
            isError = isConfirmPasswordError,
            errorMessage =
                if (isConfirmPasswordError) {
                    if (confirmPassword.isBlank()) {
                        "Confirm password cannot be empty"
                    } else {
                        "Passwords do not match"
                    }
                } else {
                    null
                }
        )

        Spacer(
            modifier = Modifier.height(24.dp)
        )

        Button(
            onClick = {
                if (
                    firstName.isBlank() ||
                    lastName.isBlank() ||
                    !Patterns.EMAIL_ADDRESS
                        .matcher(email.trim())
                        .matches() ||
                    phoneNumber.isBlank() ||
                    address.isBlank() ||
                    username.isBlank() ||
                    password.length < 8 ||
                    confirmPassword != password
                ) {
                    showErrors = true
                } else {
                    onNextClick()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AmicaTeal,
                contentColor = Color.White
            )
        ) {
            Text(
                text = "Next",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(
            modifier = Modifier.height(24.dp)
        )
    }
}


// ---------------------------------------------------------
// DOCUMENTS
// ---------------------------------------------------------

@Composable
fun DocumentsStep(
    uploadedDocuments: List<String> = emptyList(),
    onAddDocument: (String) -> Unit = {},
    onRemoveDocument: (String) -> Unit = {},
    onBackClick: () -> Unit = {},
    onNextClick: () -> Unit = {},
    onDocumentPickerActiveChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current

    var selectedDocumentType by remember {
        mutableStateOf<String?>(null)
    }

    var pendingDocumentType by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    val filePickerLauncher =
        rememberLauncherForActivityResult(
            contract =
                ActivityResultContracts.GetContent()
        ) { uri: Uri? ->

            onDocumentPickerActiveChange(false)

            try {
                if (uri != null) {
                    val fileName =
                        getFileNameFromUri(
                            context,
                            uri
                        ) ?: "Selected File"

                    val type =
                        pendingDocumentType ?: "Document"

                    try {
                        val destFile =
                            File(
                                context.filesDir,
                                "doc_${System.currentTimeMillis()}_$fileName"
                            )

                        context.contentResolver
                            .openInputStream(uri)
                            ?.use { input ->

                                destFile
                                    .outputStream()
                                    .use { output ->

                                        input.copyTo(output)
                                    }
                            }

                        if (destFile.exists()) {
                            val userDoc =
                                UserDocument(
                                    id =
                                        UUID.randomUUID()
                                            .toString(),
                                    name = fileName,
                                    type = type,
                                    storagePath =
                                        destFile.absolutePath,
                                    onlineUrl = null,
                                    uploadedAt =
                                        System.currentTimeMillis(),
                                    sharedWithSupport = false
                                )

                            SettingsRepository(context)
                                .addUploadedDocument(
                                    userDoc
                                )

                            onAddDocument(
                                "$type|$fileName|${destFile.absolutePath}"
                            )
                        } else {
                            onAddDocument(
                                "$type: $fileName"
                            )
                        }
                    } catch (_: Exception) {
                        onAddDocument(
                            "$type: $fileName"
                        )
                    }
                }
            } finally {
                pendingDocumentType = null
            }
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                MaterialTheme.colorScheme.background
            )
            .safeDrawingPadding()
            .padding(horizontal = 24.dp)
    ) {

        Spacer(
            modifier = Modifier.height(6.dp)
        )

        AccountSetupBackButton(
            onClick = onBackClick
        )

        Text(
            text = "Create your account",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = AmicaTeal
        )

        Spacer(
            modifier = Modifier.height(4.dp)
        )

        Text(
            text = "Add important documents now or skip this step.",
            fontSize = 14.sp,
            color = AmicaMutedInk
        )

        Spacer(
            modifier = Modifier.height(16.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement =
                Arrangement.SpaceBetween
        ) {
            Text(
                text = "Documents",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = AmicaTeal
            )

            Text(
                text = "Step 2 of 3",
                fontSize = 13.sp,
                color = AmicaMutedInk
            )
        }

        Spacer(
            modifier = Modifier.height(7.dp)
        )

        LinearProgressIndicator(
            progress = {
                0.66f
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp),
            color = AmicaTeal,
            trackColor =
                AmicaTeal.copy(
                    alpha = 0.10f
                )
        )

        Spacer(
            modifier = Modifier.height(22.dp)
        )

        Text(
            text = "Add documents",
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = AmicaTeal
        )

        Text(
            text = "Optional",
            fontSize = 13.sp,
            color = AmicaMutedInk
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )

        DocumentUploadOption(
            title = "Upload ID",
            onClick = {
                selectedDocumentType = "ID"
            }
        )

        Spacer(
            modifier = Modifier.height(8.dp)
        )

        DocumentUploadOption(
            title = "Upload Passport",
            onClick = {
                selectedDocumentType =
                    "Passport"
            }
        )

        Spacer(
            modifier = Modifier.height(8.dp)
        )

        DocumentUploadOption(
            title = "Additional document",
            onClick = {
                selectedDocumentType =
                    "Additional Document"
            }
        )

        Spacer(
            modifier = Modifier.height(20.dp)
        )

        Text(
            text = "Uploaded documents",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = AmicaTeal
        )

        Spacer(
            modifier = Modifier.height(8.dp)
        )

        if (uploadedDocuments.isEmpty()) {
            Text(
                text = "No documents uploaded yet.",
                fontSize = 14.sp,
                color = AmicaMutedInk
            )
        } else {
            uploadedDocuments.forEach { document ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    horizontalArrangement =
                        Arrangement.SpaceBetween,
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {
                    Text(
                        text = "✓  $document",
                        fontSize = 14.sp,
                        color = AmicaTeal,
                        modifier =
                            Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = {
                            onRemoveDocument(document)
                        }
                    ) {
                        Icon(
                            imageVector =
                                Icons.Outlined.Delete,
                            contentDescription =
                                "Remove Document",
                            tint =
                                MaterialTheme
                                    .colorScheme.error
                        )
                    }
                }
            }
        }

        Spacer(
            modifier = Modifier.weight(1f)
        )

        Button(
            onClick = onNextClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AmicaTeal,
                contentColor = Color.White
            )
        ) {
            Text(
                text = "Next",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(
            modifier = Modifier.height(24.dp)
        )
    }

    if (selectedDocumentType != null) {
        DocumentUploadDialog(
            documentType =
                selectedDocumentType!!,
            onDismiss = {
                selectedDocumentType = null
            },
            onAddFile = {
                pendingDocumentType =
                    selectedDocumentType

                selectedDocumentType = null

                onDocumentPickerActiveChange(true)

                try {
                    filePickerLauncher.launch("*/*")
                } catch (_: RuntimeException) {
                    onDocumentPickerActiveChange(false)
                    pendingDocumentType = null

                    Toast.makeText(
                        context,
                        "Unable to open the file picker. Please try again.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }
}


// ---------------------------------------------------------
// DOCUMENT UPLOAD OPTION
// ---------------------------------------------------------

@Composable
fun DocumentUploadOption(
    title: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = RoundedCornerShape(14.dp),
        color = AmicaSurface,
        border = BorderStroke(
            width = 1.dp,
            color =
                AmicaTeal.copy(
                    alpha = 0.18f
                )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment =
                Alignment.CenterVertically
        ) {
            Text(
                text = "+  $title",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = AmicaTeal
            )
        }
    }
}


// ---------------------------------------------------------
// DOCUMENT UPLOAD DIALOG
// ---------------------------------------------------------

@Composable
fun DocumentUploadDialog(
    documentType: String,
    onDismiss: () -> Unit,
    onAddFile: () -> Unit
) {
    AlertDialog(
        modifier =
            Modifier.trackPrivacyInteraction(),
        onDismissRequest = onDismiss,

        title = {
            Text(
                text = "Upload $documentType",
                fontWeight = FontWeight.Bold,
                color = AmicaTeal
            )
        },

        text = {
            PrivacyDialogFocus()

            Text(
                text =
                    "Choose a file to add to your account.",
                color = AmicaMutedInk
            )
        },

        confirmButton = {
            TextButton(
                onClick = onAddFile
            ) {
                Text(
                    text = "Add File",
                    color = AmicaTeal
                )
            }
        },

        dismissButton = {
            TextButton(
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
// CONTACTS
// ---------------------------------------------------------

@Composable
fun TrustedContactsStep(
    trustedContacts: List<TrustedContact> =
        emptyList(),
    isSubmitting: Boolean = false,
    errorMessage: String? = null,
    onAddContact: (TrustedContact) -> Unit = {},
    onBackClick: () -> Unit = {},
    onFinishClick: () -> Unit = {}
) {
    var showAddContactDialog by remember {
        mutableStateOf(false)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                MaterialTheme.colorScheme.background
            )
            .safeDrawingPadding()
            .verticalScroll(
                rememberScrollState()
            )
            .padding(horizontal = 24.dp)
    ) {

        Spacer(
            modifier = Modifier.height(6.dp)
        )

        AccountSetupBackButton(
            onClick = onBackClick
        )

        Text(
            text = "Create your account",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = AmicaTeal
        )

        Spacer(
            modifier = Modifier.height(4.dp)
        )

        Text(
            text =
                "Add people you want connected to your account.",
            fontSize = 14.sp,
            color = AmicaMutedInk
        )

        Spacer(
            modifier = Modifier.height(16.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement =
                Arrangement.SpaceBetween
        ) {
            Text(
                text = "Contacts",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = AmicaTeal
            )

            Text(
                text = "Step 3 of 3",
                fontSize = 13.sp,
                color = AmicaMutedInk
            )
        }

        Spacer(
            modifier = Modifier.height(7.dp)
        )

        LinearProgressIndicator(
            progress = {
                1f
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp),
            color = AmicaTeal,
            trackColor =
                AmicaTeal.copy(
                    alpha = 0.10f
                )
        )

        Spacer(
            modifier = Modifier.height(22.dp)
        )

        Text(
            text = "Add contacts",
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = AmicaTeal
        )

        Text(
            text = "Optional",
            fontSize = 13.sp,
            color = AmicaMutedInk
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )

        Surface(
            onClick = {
                showAddContactDialog = true
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            color = AmicaSurface,
            border = BorderStroke(
                width = 1.dp,
                color =
                    AmicaTeal.copy(
                        alpha = 0.18f
                    )
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment =
                    Alignment.CenterVertically
            ) {
                Text(
                    text = "+  Add contact",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AmicaTeal
                )
            }
        }

        Spacer(
            modifier = Modifier.height(18.dp)
        )

        if (trustedContacts.isEmpty()) {
            Text(
                text = "No contacts added yet.",
                fontSize = 14.sp,
                color = AmicaMutedInk
            )
        } else {
            trustedContacts.forEach { contact ->
                TrustedContactCard(
                    contact = contact
                )

                Spacer(
                    modifier =
                        Modifier.height(10.dp)
                )
            }
        }

        if (errorMessage != null) {
            Spacer(
                modifier = Modifier.height(12.dp)
            )

            Text(
                text = errorMessage,
                color =
                    MaterialTheme.colorScheme.error,
                fontSize = 14.sp
            )
        }

        Spacer(
            modifier = Modifier.weight(1f)
        )

        Button(
            onClick = onFinishClick,
            enabled = !isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AmicaTeal,
                contentColor = Color.White
            )
        ) {
            Text(
                text =
                    if (isSubmitting) {
                        "Creating account..."
                    } else {
                        "Finish"
                    },
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(
            modifier = Modifier.height(24.dp)
        )
    }

    if (showAddContactDialog) {
        AddTrustedContactDialog(
            onDismiss = {
                showAddContactDialog = false
            },
            onAddContact = { newContact ->
                onAddContact(newContact)
                showAddContactDialog = false
            }
        )
    }
}


// ---------------------------------------------------------
// CONTACT CARD
// ---------------------------------------------------------

@Composable
fun TrustedContactCard(
    contact: TrustedContact
) {
    Card(
        modifier =
            Modifier.fillMaxWidth(),
        shape =
            RoundedCornerShape(14.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = AmicaSurface
            ),
        border =
            BorderStroke(
                width = 1.dp,
                color =
                    AmicaTeal.copy(
                        alpha = 0.14f
                    )
            )
    ) {
        Column(
            modifier =
                Modifier.padding(15.dp)
        ) {
            Text(
                text = contact.name,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = AmicaTeal
            )

            Spacer(
                modifier = Modifier.height(6.dp)
            )

            Text(
                text =
                    "Phone: ${contact.phoneNumber}",
                fontSize = 14.sp,
                color = AmicaMutedInk
            )

            Spacer(
                modifier = Modifier.height(3.dp)
            )

            Text(
                text =
                    "Relationship: ${contact.relationship}",
                fontSize = 14.sp,
                color = AmicaMutedInk
            )

            Spacer(
                modifier = Modifier.height(3.dp)
            )

            Text(
                text =
                    if (contact.accessGiven) {
                        "Access given: Yes"
                    } else {
                        "Access given: No"
                    },
                fontSize = 14.sp,
                color = AmicaMutedInk
            )
        }
    }
}


// ---------------------------------------------------------
// ADD CONTACT DIALOG
// ---------------------------------------------------------

@Composable
fun AddTrustedContactDialog(
    onDismiss: () -> Unit,
    onAddContact: (TrustedContact) -> Unit
) {
    var name by remember {
        mutableStateOf("")
    }

    var phoneNumber by remember {
        mutableStateOf("")
    }

    var relationship by remember {
        mutableStateOf("")
    }

    var accessGiven by remember {
        mutableStateOf(false)
    }

    AlertDialog(
        modifier =
            Modifier.trackPrivacyInteraction(),
        onDismissRequest = onDismiss,

        title = {
            Text(
                text = "Add Contact",
                fontWeight = FontWeight.Bold,
                color = AmicaTeal
            )
        },

        text = {
            PrivacyDialogFocus()

            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                    },
                    label = {
                        Text("Name")
                    },
                    modifier =
                        Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(
                    modifier =
                        Modifier.height(10.dp)
                )

                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = {
                        phoneNumber = it
                    },
                    label = {
                        Text("Phone Number")
                    },
                    modifier =
                        Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(
                    modifier =
                        Modifier.height(10.dp)
                )

                OutlinedTextField(
                    value = relationship,
                    onValueChange = {
                        relationship = it
                    },
                    label = {
                        Text("Relationship")
                    },
                    modifier =
                        Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(
                    modifier =
                        Modifier.height(14.dp)
                )

                Row(
                    modifier =
                        Modifier.fillMaxWidth(),
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {
                    Text(
                        text = "Give access",
                        modifier =
                            Modifier.weight(1f),
                        color = AmicaMutedInk
                    )

                    Switch(
                        checked = accessGiven,
                        onCheckedChange = {
                            accessGiven = it
                        }
                    )
                }
            }
        },

        confirmButton = {
            TextButton(
                onClick = {
                    if (
                        name.isNotBlank() &&
                        phoneNumber.isNotBlank() &&
                        relationship.isNotBlank()
                    ) {
                        onAddContact(
                            TrustedContact(
                                name = name,
                                phoneNumber =
                                    phoneNumber,
                                relationship =
                                    relationship,
                                accessGiven =
                                    accessGiven
                            )
                        )
                    }
                }
            ) {
                Text(
                    text = "Add Contact",
                    color = AmicaTeal
                )
            }
        },

        dismissButton = {
            TextButton(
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
// REUSABLE INPUT FIELD
// ---------------------------------------------------------

@Composable
fun AccountSetupTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isPassword: Boolean = false,
    isError: Boolean = false,
    errorMessage: String? = null
) {
    var passwordVisible by remember {
        mutableStateOf(false)
    }

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {

        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color =
                if (isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    AmicaTeal
                }
        )

        Spacer(
            modifier = Modifier.height(6.dp)
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(12.dp),

            // Same peach used everywhere else
            color = AmicaSurface,

            border =
                if (isError) {
                    BorderStroke(
                        width = 1.dp,
                        color =
                            MaterialTheme
                                .colorScheme.error
                    )
                } else {
                    BorderStroke(
                        width = 1.dp,
                        color =
                            AmicaTeal.copy(
                                alpha = 0.15f
                            )
                    )
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment =
                    Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier =
                        Modifier.weight(1f),
                    singleLine = true,
                    textStyle =
                        TextStyle(
                            fontSize = 16.sp,
                            color = AmicaTeal
                        ),
                    cursorBrush =
                        SolidColor(
                            AmicaTeal
                        ),
                    visualTransformation =
                        if (
                            isPassword &&
                            !passwordVisible
                        ) {
                            PasswordVisualTransformation()
                        } else {
                            VisualTransformation.None
                        }
                )

                if (isPassword) {
                    IconButton(
                        onClick = {
                            passwordVisible =
                                !passwordVisible
                        }
                    ) {
                        Icon(
                            imageVector =
                                if (passwordVisible) {
                                    Icons.Outlined
                                        .VisibilityOff
                                } else {
                                    Icons.Outlined
                                        .Visibility
                                },
                            contentDescription =
                                if (passwordVisible) {
                                    "Hide password"
                                } else {
                                    "Show password"
                                },
                            tint = AmicaMutedInk
                        )
                    }
                } else if (
                    value.isNotBlank() &&
                    !isError
                ) {
                    Icon(
                        imageVector =
                            Icons.Outlined.CheckCircle,
                        contentDescription =
                            "Valid",
                        tint = AmicaTeal,
                        modifier =
                            Modifier.size(21.dp)
                    )
                }
            }
        }

        if (
            isError &&
            errorMessage != null
        ) {
            Spacer(
                modifier = Modifier.height(4.dp)
            )

            Text(
                text = errorMessage,
                fontSize = 12.sp,
                color =
                    MaterialTheme
                        .colorScheme.error
            )
        }
    }
}


// ---------------------------------------------------------
// ACCOUNT CREATED
// ---------------------------------------------------------
@Composable
fun AccountCreatedStep(
    onGoToLoginClick: () -> Unit = {}
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                MaterialTheme.colorScheme.background
            )
            .padding(horizontal = 28.dp),

        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Spacer(
            modifier = Modifier.weight(0.8f)
        )


        // -------------------------------------------------
        // SUCCESS ICON
        // -------------------------------------------------

        Surface(
            modifier = Modifier.size(88.dp),

            shape = RoundedCornerShape(44.dp),

            color = AmicaSurface,

            border = BorderStroke(
                width = 1.dp,
                color = AmicaTeal.copy(
                    alpha = 0.15f
                )
            )
        ) {

            Icon(
                imageVector = Icons.Outlined.CheckCircle,

                contentDescription = "Account created",

                tint = AmicaTeal,

                modifier = Modifier
                    .padding(21.dp)
                    .fillMaxSize()
            )
        }


        Spacer(
            modifier = Modifier.height(24.dp)
        )


        // -------------------------------------------------
        // TITLE
        // -------------------------------------------------

        Text(
            text = "Account created!",

            fontSize = 29.sp,

            fontWeight = FontWeight.Bold,

            color = AmicaTeal,

            textAlign = TextAlign.Center
        )


        Spacer(
            modifier = Modifier.height(8.dp)
        )


        Text(
            text = "Your Amica account is ready. There’s just one more step to keep your private space secure.",

            fontSize = 14.sp,

            color = AmicaMutedInk,

            textAlign = TextAlign.Center,

            modifier = Modifier.padding(
                horizontal = 8.dp
            )
        )


        Spacer(
            modifier = Modifier.height(26.dp)
        )


        // -------------------------------------------------
        // PRIVATE CODE CARD
        // -------------------------------------------------

        Surface(
            modifier = Modifier.fillMaxWidth(),

            shape = RoundedCornerShape(18.dp),

            color = AmicaSurface,

            border = BorderStroke(
                width = 1.dp,
                color = AmicaTeal.copy(
                    alpha = 0.14f
                )
            )
        ) {

            Column(
                modifier = Modifier.padding(
                    horizontal = 18.dp,
                    vertical = 18.dp
                )
            ) {

                Text(
                    text = "Create your $PASSCODE_LENGTH-digit private code",

                    fontSize = 16.sp,

                    fontWeight = FontWeight.SemiBold,

                    color = AmicaTeal
                )


                Spacer(
                    modifier = Modifier.height(6.dp)
                )


                Text(
                    text = "You’ll use this code whenever you enter Amica, helping keep your private space protected.",

                    fontSize = 13.sp,

                    color = AmicaMutedInk
                )
            }
        }


        Spacer(
            modifier = Modifier.weight(1f)
        )


        // -------------------------------------------------
        // NEXT BUTTON
        // -------------------------------------------------

        Button(
            onClick = onGoToLoginClick,

            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),

            shape = RoundedCornerShape(28.dp),

            colors = ButtonDefaults.buttonColors(
                containerColor = AmicaTeal,
                contentColor = Color.White
            )
        ) {

            Text(
                text = "Set Up Private Code",

                fontSize = 17.sp,

                fontWeight = FontWeight.SemiBold
            )
        }


        Spacer(
            modifier = Modifier.height(32.dp)
        )
    }
}

// ---------------------------------------------------------
// PREVIEWS
// ---------------------------------------------------------

@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892
)
@Composable
fun AccountLandingStepPreview() {
    AndroidAppTheme {
        AccountLandingStep()
    }
}


@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892
)
@Composable
fun AccountTypeStepPreview() {
    AndroidAppTheme {
        AccountTypeStep()
    }
}


@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892
)
@Composable
fun PersonalInformationStepPreview() {
    AndroidAppTheme {
        PersonalInformationStep()
    }
}


@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892
)
@Composable
fun DocumentsStepPreview() {
    AndroidAppTheme {
        DocumentsStep()
    }
}


@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892
)
@Composable
fun TrustedContactsStepPreview() {
    AndroidAppTheme {
        TrustedContactsStep()
    }
}


@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892
)
@Composable
fun AccountCreatedStepPreview() {
    AndroidAppTheme {
        AccountCreatedStep()
    }
}