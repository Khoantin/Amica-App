package com.example.androidapp.pages.accountsetup

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.ui.theme.AndroidAppTheme


// ---------------------------------------------------------
// DATA CLASSES
// ---------------------------------------------------------

data class TrustedContact(
    val name: String,
    val phoneNumber: String,
    val relationship: String,
    val accessGiven: Boolean
)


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

    val trustedContacts: List<TrustedContact> = emptyList()
)


// ---------------------------------------------------------
// REUSABLE BACK BUTTON
// ---------------------------------------------------------

@Composable
fun AccountSetupBackButton(
    onClick: () -> Unit
) {

    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(
            horizontal = 0.dp,
            vertical = 8.dp
        )
    ) {

        Text(
            text = "←",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}


// ---------------------------------------------------------
// LANDING SCREEN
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

        Spacer(modifier = Modifier.weight(1f))

        Text(
            text = "D.E.A.L.S.",
            fontSize = 40.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Direct Emergency Access to Local Support",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.tertiary
        )

        Spacer(modifier = Modifier.weight(1f))

        OutlinedButton(
            onClick = onLoginClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {

            Text(
                text = "Log In",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onCreateAccountClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {

            Text(
                text = "Create Account",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(48.dp))
    }
}


// ---------------------------------------------------------
// ACCOUNT TYPE SCREEN
// ---------------------------------------------------------

@Composable
fun AccountTypeStep(
    selectedAccountType: String? = null,
    onAccountTypeSelected: (String) -> Unit = {},
    onBackClick: () -> Unit = {},
    onContinueClick: () -> Unit = {}
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 24.dp)
    ) {

        Spacer(modifier = Modifier.height(16.dp))

        AccountSetupBackButton(
            onClick = onBackClick
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Create Account",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(80.dp))

        Text(
            text = "What type of account?",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(24.dp))

        AccountTypeOption(
            title = "Normal User",
            selected = selectedAccountType == "Normal User",
            onClick = {
                onAccountTypeSelected("Normal User")
            }
        )

        AccountTypeOption(
            title = "Support User",
            selected = selectedAccountType == "Support User",
            onClick = {
                onAccountTypeSelected("Support User")
            }
        )

        AccountTypeOption(
            title = "Administrator",
            selected = selectedAccountType == "Administrator",
            onClick = {
                onAccountTypeSelected("Administrator")
            }
        )

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = onContinueClick,
            enabled = selectedAccountType != null,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {

            Text(
                text = "Continue",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}


// ---------------------------------------------------------
// ACCOUNT TYPE OPTION
// ---------------------------------------------------------

@Composable
fun AccountTypeOption(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onClick()
            }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        RadioButton(
            selected = selected,
            onClick = onClick
        )

        Text(
            text = title,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.tertiary
        )
    }
}


// ---------------------------------------------------------
// PERSONAL INFORMATION SCREEN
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {

        Spacer(modifier = Modifier.height(16.dp))

        AccountSetupBackButton(
            onClick = onBackClick
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Create Account",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(20.dp))

        LinearProgressIndicator(
            progress = {
                0.33f
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "Personal Information",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(20.dp))

        AccountSetupTextField(
            value = firstName,
            onValueChange = onFirstNameChange,
            label = "First Name *"
        )

        Spacer(modifier = Modifier.height(12.dp))

        AccountSetupTextField(
            value = lastName,
            onValueChange = onLastNameChange,
            label = "Last Name *"
        )

        Spacer(modifier = Modifier.height(12.dp))

        AccountSetupTextField(
            value = email,
            onValueChange = onEmailChange,
            label = "Email"
        )

        Spacer(modifier = Modifier.height(12.dp))

        AccountSetupTextField(
            value = phoneNumber,
            onValueChange = onPhoneNumberChange,
            label = "Phone Number *"
        )

        Spacer(modifier = Modifier.height(12.dp))

        AccountSetupTextField(
            value = address,
            onValueChange = onAddressChange,
            label = "Address *"
        )

        Spacer(modifier = Modifier.height(12.dp))

        AccountSetupTextField(
            value = username,
            onValueChange = onUsernameChange,
            label = "Username *"
        )

        Spacer(modifier = Modifier.height(12.dp))

        AccountSetupTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = "Password *",
            isPassword = true
        )

        Spacer(modifier = Modifier.height(12.dp))

        AccountSetupTextField(
            value = confirmPassword,
            onValueChange = onConfirmPasswordChange,
            label = "Confirm Password *",
            isPassword = true
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onNextClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {

            Text(
                text = "Next",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}


// ---------------------------------------------------------
// DOCUMENTS SCREEN
// ---------------------------------------------------------

@Composable
fun DocumentsStep(
    uploadedDocuments: List<String> = emptyList(),
    onAddDocument: (String) -> Unit = {},
    onBackClick: () -> Unit = {},
    onNextClick: () -> Unit = {}
) {

    var selectedDocumentType by remember {
        mutableStateOf<String?>(null)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 24.dp)
    ) {

        Spacer(modifier = Modifier.height(16.dp))

        AccountSetupBackButton(
            onClick = onBackClick
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Create Account",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(20.dp))

        LinearProgressIndicator(
            progress = {
                0.66f
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "Documents",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Optional",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.tertiary
        )

        Spacer(modifier = Modifier.height(24.dp))

        DocumentUploadOption(
            title = "Upload ID",
            onClick = {
                selectedDocumentType = "ID"
            }
        )

        DocumentUploadOption(
            title = "Upload Passport",
            onClick = {
                selectedDocumentType = "Passport"
            }
        )

        DocumentUploadOption(
            title = "Additional documents",
            onClick = {
                selectedDocumentType = "Additional Document"
            }
        )

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "Uploaded documents",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (uploadedDocuments.isEmpty()) {

            Text(
                text = "No documents uploaded yet.",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.tertiary
            )

        } else {

            uploadedDocuments.forEach { document ->

                Text(
                    text = "✓ $document",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = onNextClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {

            Text(
                text = "Next",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }


    if (selectedDocumentType != null) {

        DocumentUploadDialog(
            documentType = selectedDocumentType!!,

            onDismiss = {
                selectedDocumentType = null
            },

            onAddFile = {

                onAddDocument(
                    selectedDocumentType!!
                )

                selectedDocumentType = null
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onClick()
            }
            .padding(vertical = 14.dp)
    ) {

        Text(
            text = "+ $title",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}


// ---------------------------------------------------------
// DOCUMENT UPLOAD POPUP
// ---------------------------------------------------------

@Composable
fun DocumentUploadDialog(
    documentType: String,
    onDismiss: () -> Unit,
    onAddFile: () -> Unit
) {

    AlertDialog(
        onDismissRequest = onDismiss,

        title = {

            Text(
                text = "Upload $documentType",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        },

        text = {

            Text(
                text = "Choose a file to add to your account.",
                color = MaterialTheme.colorScheme.tertiary
            )
        },

        confirmButton = {

            TextButton(
                onClick = onAddFile
            ) {

                Text(
                    text = "Add File",
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },

        dismissButton = {

            TextButton(
                onClick = onDismiss
            ) {

                Text(
                    text = "Cancel",
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    )
}


// ---------------------------------------------------------
// TRUSTED CONTACTS SCREEN
// ---------------------------------------------------------

@Composable
fun TrustedContactsStep(
    trustedContacts: List<TrustedContact> = emptyList(),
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
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {

        Spacer(modifier = Modifier.height(16.dp))

        AccountSetupBackButton(
            onClick = onBackClick
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Create Account",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(20.dp))

        LinearProgressIndicator(
            progress = {
                1f
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "Add Trusted Contacts",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Optional",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.tertiary
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "+ Add contacts",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    showAddContactDialog = true
                }
                .padding(vertical = 14.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        if (trustedContacts.isEmpty()) {

            Text(
                text = "No trusted contacts added yet.",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.tertiary
            )

        } else {

            trustedContacts.forEach { contact ->

                TrustedContactCard(
                    contact = contact
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onFinishClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {

            Text(
                text = "Finish",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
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
// TRUSTED CONTACT CARD
// ---------------------------------------------------------

@Composable
fun TrustedContactCard(
    contact: TrustedContact
) {

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium
            )
            .padding(16.dp)
    ) {

        Text(
            text = contact.name,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Phone Number: ${contact.phoneNumber}",
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.tertiary
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Relationship: ${contact.relationship}",
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.tertiary
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text =
                if (contact.accessGiven) {
                    "Access given: Yes"
                } else {
                    "Access given: No"
                },
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.tertiary
        )
    }
}


// ---------------------------------------------------------
// ADD TRUSTED CONTACT POPUP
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
        onDismissRequest = onDismiss,

        title = {

            Text(
                text = "Add Trusted Contact",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        },

        text = {

            Column {

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                    },
                    label = {
                        Text("Name")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = {
                        phoneNumber = it
                    },
                    label = {
                        Text("Phone Number")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = relationship,
                    onValueChange = {
                        relationship = it
                    },
                    label = {
                        Text("Relationship")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Text(
                        text = "Give access",
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.tertiary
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
                                phoneNumber = phoneNumber,
                                relationship = relationship,
                                accessGiven = accessGiven
                            )
                        )
                    }
                }
            ) {

                Text(
                    text = "Add Contact",
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },

        dismissButton = {

            TextButton(
                onClick = onDismiss
            ) {

                Text(
                    text = "Cancel",
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    )
}


// ---------------------------------------------------------
// REUSABLE TEXT FIELD
// ---------------------------------------------------------

@Composable
fun AccountSetupTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isPassword: Boolean = false
) {

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,

        label = {

            Text(
                text = label,
                color = MaterialTheme.colorScheme.tertiary
            )
        },

        modifier = Modifier.fillMaxWidth(),

        singleLine = true,

        visualTransformation =
            if (isPassword) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            }
    )
}


// ---------------------------------------------------------
// ACCOUNT CREATED SCREEN
// ---------------------------------------------------------

@Composable
fun AccountCreatedStep(
    onGoToLoginClick: () -> Unit = {}
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Text(
            text = "✓",
            fontSize = 90.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Account Created!",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "You can now log in to your account",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.tertiary
        )

        Spacer(modifier = Modifier.height(48.dp))

        Button(
            onClick = onGoToLoginClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {

            Text(
                text = "Go To Login",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}


// ---------------------------------------------------------
// ACCOUNT SETUP FLOW
// ---------------------------------------------------------

@Composable
fun AccountSetupFlow() {

    var currentStep by remember {
        mutableStateOf(-1)
    }

    // All setup information is stored here.
    // This keeps the information when moving backward and forward.
    var setupState by remember {
        mutableStateOf(AccountSetupState())
    }


    when (currentStep) {

        // -------------------------------------------------
        // LANDING
        // -------------------------------------------------

        -1 -> {

            AccountLandingStep(
                onLoginClick = {
                    // Login page can be connected later.
                },

                onCreateAccountClick = {
                    currentStep = 0
                }
            )
        }


        // -------------------------------------------------
        // ACCOUNT TYPE
        // -------------------------------------------------

        0 -> {

            AccountTypeStep(
                selectedAccountType = setupState.accountType,

                onAccountTypeSelected = { accountType ->

                    setupState =
                        setupState.copy(
                            accountType = accountType
                        )
                },

                onBackClick = {
                    currentStep = -1
                },

                onContinueClick = {
                    currentStep = 1
                }
            )
        }


        // -------------------------------------------------
        // PERSONAL INFORMATION
        // -------------------------------------------------

        1 -> {

            PersonalInformationStep(
                firstName = setupState.firstName,

                onFirstNameChange = {
                    setupState =
                        setupState.copy(
                            firstName = it
                        )
                },

                lastName = setupState.lastName,

                onLastNameChange = {
                    setupState =
                        setupState.copy(
                            lastName = it
                        )
                },

                email = setupState.email,

                onEmailChange = {
                    setupState =
                        setupState.copy(
                            email = it
                        )
                },

                phoneNumber = setupState.phoneNumber,

                onPhoneNumberChange = {
                    setupState =
                        setupState.copy(
                            phoneNumber = it
                        )
                },

                address = setupState.address,

                onAddressChange = {
                    setupState =
                        setupState.copy(
                            address = it
                        )
                },

                username = setupState.username,

                onUsernameChange = {
                    setupState =
                        setupState.copy(
                            username = it
                        )
                },

                password = setupState.password,

                onPasswordChange = {
                    setupState =
                        setupState.copy(
                            password = it
                        )
                },

                confirmPassword = setupState.confirmPassword,

                onConfirmPasswordChange = {
                    setupState =
                        setupState.copy(
                            confirmPassword = it
                        )
                },

                onBackClick = {
                    currentStep = 0
                },

                onNextClick = {
                    currentStep = 2
                }
            )
        }


        // -------------------------------------------------
        // DOCUMENTS
        // -------------------------------------------------

        2 -> {

            DocumentsStep(
                uploadedDocuments =
                    setupState.uploadedDocuments,

                onAddDocument = { document ->

                    setupState =
                        setupState.copy(
                            uploadedDocuments =
                                setupState.uploadedDocuments + document
                        )
                },

                onBackClick = {
                    currentStep = 1
                },

                onNextClick = {
                    currentStep = 3
                }
            )
        }


        // -------------------------------------------------
        // TRUSTED CONTACTS
        // -------------------------------------------------

        3 -> {

            TrustedContactsStep(
                trustedContacts =
                    setupState.trustedContacts,

                onAddContact = { contact ->

                    setupState =
                        setupState.copy(
                            trustedContacts =
                                setupState.trustedContacts + contact
                        )
                },

                onBackClick = {
                    currentStep = 2
                },

                onFinishClick = {
                    currentStep = 4
                }
            )
        }


        // -------------------------------------------------
        // ACCOUNT CREATED
        // -------------------------------------------------

        4 -> {

            AccountCreatedStep(
                onGoToLoginClick = {

                    // Reset finished account setup
                    setupState = AccountSetupState()

                    currentStep = -1
                }
            )
        }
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


@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892
)
@Composable
fun AccountSetupFlowPreview() {

    AndroidAppTheme {
        AccountSetupFlow()
    }
}