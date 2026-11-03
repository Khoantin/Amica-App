package com.example.androidapp.pages.contacts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.androidapp.data.TrustedContact
import com.example.androidapp.ui.theme.AndroidAppTheme

@Composable
fun ContactsPage(
    modifier: Modifier = Modifier,
    viewModel: ContactsViewModel = viewModel(),
    onBackButtonClick: () -> Unit = {}
) {
    val state = viewModel.state
    ContactsContent(
        modifier = modifier,
        state = state,
        onBackButtonClick = onBackButtonClick,
        onSaveContact = { viewModel.saveContact(it) },
        onDeleteContact = { viewModel.deleteContact(it) }
    )
}

@Composable
fun ContactsContent(
    modifier: Modifier = Modifier,
    state: ContactsUiState,
    onBackButtonClick: () -> Unit = {},
    onSaveContact: (TrustedContact) -> Unit = {},
    onDeleteContact: (String) -> Unit = {}
) {
    var showDialog by remember { mutableStateOf(false) }
    var selectedContact by remember { mutableStateOf<TrustedContact?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onBackButtonClick,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)
            ) {
                Text(
                    text = "←",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Text(
                text = "Contacts",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                selectedContact = null
                showDialog = true
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = "+ Add Contact", fontWeight = FontWeight.SemiBold)
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (state.contacts.isEmpty()) {
            Text(
                text = "No contacts added yet.",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.tertiary
            )
        } else {
            state.contacts.forEach { contact ->
                ContactCard(
                    contact = contact,
                    onEdit = {
                        selectedContact = contact
                        showDialog = true
                    },
                    onDelete = {
                        onDeleteContact(contact.id)
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        if (!state.errorMessage.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = state.errorMessage,
                color = MaterialTheme.colorScheme.error,
                fontSize = 14.sp
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showDialog) {
        ContactDialog(
            contact = selectedContact,
            onDismiss = { showDialog = false },
            onSave = { contact ->
                onSaveContact(contact)
                showDialog = false
            }
        )
    }
}

@Composable
fun ContactCard(
    contact: TrustedContact,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = contact.name,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit Contact",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete Contact",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Phone Number: ${contact.phoneNumber}",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.tertiary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Relationship: ${contact.relationship}",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.tertiary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Location access: ${if (contact.accessGiven) "Yes" else "No"}",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.tertiary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Safe to stay: ${if (contact.safeToStay) "Yes" else "No"}",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.tertiary
            )
            if (contact.privateNotes.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Private Notes: ${contact.privateNotes}",
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
fun ContactDialog(
    contact: TrustedContact?,
    onDismiss: () -> Unit,
    onSave: (TrustedContact) -> Unit
) {
    var name by remember { mutableStateOf(contact?.name ?: "") }
    var phoneNumber by remember { mutableStateOf(contact?.phoneNumber ?: "") }
    var relationship by remember { mutableStateOf(contact?.relationship ?: "") }
    var privateNotes by remember { mutableStateOf(contact?.privateNotes ?: "") }
    var accessGiven by remember { mutableStateOf(contact?.accessGiven ?: false) }
    var safeToStay by remember { mutableStateOf(contact?.safeToStay ?: false) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (contact == null) "Add Contact" else "Edit Contact",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = "" },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it; error = "" },
                    label = { Text("Phone Number") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = relationship,
                    onValueChange = { relationship = it; error = "" },
                    label = { Text("Relationship") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = privateNotes,
                    onValueChange = { privateNotes = it },
                    label = { Text("Private Notes") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Location access",
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Switch(
                        checked = accessGiven,
                        onCheckedChange = { accessGiven = it }
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Safe to stay",
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Switch(
                        checked = safeToStay,
                        onCheckedChange = { safeToStay = it }
                    )
                }
                if (error.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 14.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isBlank() || phoneNumber.isBlank() || relationship.isBlank()) {
                        error = "All fields must be filled."
                    } else {
                        onSave(
                            TrustedContact(
                                id = contact?.id ?: "",
                                name = name.trim(),
                                phoneNumber = phoneNumber.trim(),
                                relationship = relationship.trim(),
                                accessGiven = accessGiven,
                                linkedUserId = contact?.linkedUserId,
                                privateNotes = privateNotes.trim(),
                                safeToStay = safeToStay
                            )
                        )
                    }
                }
            ) {
                Text(
                    text = if (contact == null) "Add" else "Save",
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cancel",
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    )
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Composable
fun ContactsPagePreview() {
    AndroidAppTheme {
        ContactsContent(
            state = ContactsUiState(
                contacts = emptyList(),
                isLoading = false
            )
        )
    }
}
