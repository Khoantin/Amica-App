
package com.example.androidapp.pages.supportlinking

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.androidapp.data.SupportLink
import androidx.compose.runtime.*

@Composable
fun SupportLinkingPage(
    viewModel: SupportLinkingViewModel,
    onBackClick: () -> Unit,
    onQuickExit: () -> Unit
) {
    var connectionToRemove by remember {
    mutableStateOf<SupportLink?>(null)
}
    BackHandler(onBack = onBackClick)

    val accepted = viewModel.connections.filter {
        it.status == "accepted"
    }

    val pending = viewModel.connections.filter {
        it.status == "pending"
    }

    val rejected = viewModel.connections.filter {
        it.status == "rejected"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onBackClick) {
                Text("Back")
            }

            TextButton(onClick = onQuickExit) {
                Text("Quick Exit")
            }
        }

        Text(
            text = "Linked Users",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Manage your support connections " +
                    "and send connection requests.",
            style = MaterialTheme.typography.bodyMedium
        )

        // -------------------------------------------------
        // ACCEPTED CONNECTIONS
        // -------------------------------------------------

        Text(
            text = "Connected Users (${accepted.size})",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )

        if (viewModel.isLoadingConnections) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth()
            )
        } else {

            viewModel.connectionsError?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (accepted.isEmpty()) {
                Text("No accepted connections yet.")
            }

            accepted.forEach { connection ->
                SupportConnectionCard(
                    connection = connection,
                    statusLabel = "Connected",
                    onRemoveClick = {
                        connectionToRemove = connection
                    }
                )
            }
        }

        HorizontalDivider()

        // -------------------------------------------------
        // PENDING CONNECTION REQUESTS
        // -------------------------------------------------

        Text(
            text = "Pending Requests (${pending.size})",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )

        if (!viewModel.isLoadingConnections) {

            if (pending.isEmpty()) {
                Text("No pending requests.")
            }
            pending.forEach { connection ->
                SupportConnectionCard(
                    connection = connection,
                    statusLabel = "Awaiting User Approval",
                    onRemoveClick = {
                        connectionToRemove = connection
                    }
                )
            }
        }

        HorizontalDivider()

        // -------------------------------------------------
        // SEND A NEW REQUEST
        // -------------------------------------------------

        Text(
            text = "Connect with a User",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )

        Text(
            text = "Enter the User ID of the person " +
                    "you want to support. They must approve " +
                    "your request before you are connected.",
            style = MaterialTheme.typography.bodyMedium
        )

        OutlinedTextField(
            value = viewModel.userId,
            onValueChange = viewModel::updateUserId,
            label = { Text("User ID") },
            placeholder = { Text("Enter Firebase User ID") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None
            ),
            modifier = Modifier.fillMaxWidth()
        )

        viewModel.errorMessage?.let { error ->
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error
            )
        }

        viewModel.successMessage?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Button(
            onClick = viewModel::sendLinkRequest,
            enabled = !viewModel.isSubmitting &&
                    viewModel.userId.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (viewModel.isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Text("Send Request")
            }
        }

        // -------------------------------------------------
        // REJECTED REQUESTS
        // -------------------------------------------------

        if (rejected.isNotEmpty()) {

            HorizontalDivider()

            Text(
                text = "Declined Requests",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            rejected.forEach { connection ->
                SupportConnectionCard(
                    connection = connection,
                    statusLabel = "Declined"
                )
            }
        }
    }

    connectionToRemove?.let { connection ->
        val isPending = connection.status == "pending"

        AlertDialog(
            onDismissRequest = {
                if (viewModel.removingLinkId == null) {
                    connectionToRemove = null
                }
            },
            title = {
                Text(
                    if (isPending) "Cancel Request?"
                    else "Disconnect User?"
                )
            },
            text = {
                Text(
                    if (isPending) {
                        "Cancel this pending connection request?"
                    } else {
                        "Disconnect this user? They will no longer " +
                                "appear in your linked users list."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = viewModel.removingLinkId == null,
                    onClick = {
                        viewModel.removeConnection(connection.id)
                    }
                ) {
                    Text(
                        if (isPending) "Cancel Request"
                        else "Disconnect"
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = viewModel.removingLinkId == null,
                    onClick = {
                        connectionToRemove = null
                    }
                ) {
                    Text("Keep Connection")
                }
            }
        )
    }

    LaunchedEffect(
        connectionToRemove?.id,
        viewModel.removingLinkId,
        viewModel.successMessage
    ) {
        if (
            connectionToRemove != null &&
            viewModel.removingLinkId == null &&
            viewModel.successMessage ==
            "Connection removed successfully."
        ) {
            connectionToRemove = null
        }
    }

}


@Composable
private fun SupportConnectionCard(
    connection: SupportLink,
    statusLabel: String,
    onRemoveClick: (() -> Unit)? = null
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Normal User",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = "User ID: ${connection.userId}",
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                text = "Status: $statusLabel",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )

            if (onRemoveClick != null) {
                OutlinedButton(
                    onClick = onRemoveClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (connection.status == "pending") {
                            "Cancel Request"
                        } else {
                            "Disconnect"
                        }
                    )
                }
            }
        }
    }
}
