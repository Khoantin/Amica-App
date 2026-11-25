package com.example.androidapp.pages.supportlinking

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.androidapp.data.SupportLink
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaCardSurface
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaAlertDialog
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaTopBar
import androidx.compose.ui.tooling.preview.Preview
import com.example.androidapp.ui.theme.AndroidAppTheme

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

    AmicaScreen(
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AmicaTopBar(
            title = "Linked Users",
            subtitle = "Manage your support connections " +
                    "and send connection requests.",
            onBack = onBackClick
        )

        // ACCEPTED CONNECTIONS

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

        // PENDING CONNECTION REQUESTS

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

        // SEND A REQUEST USING A PAIRING CODE

        Text(
            text = "Connect with a User",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )

        Text(
            text = "Enter the 6-digit pairing code shared by " +
                    "the person you want to support. They must " +
                    "approve your request before you are connected.",
            style = MaterialTheme.typography.bodyMedium
        )

        AmicaTextField(
            value = viewModel.pairingCode,
            onValueChange = viewModel::updatePairingCode,
            enabled = !viewModel.isSubmitting && !viewModel.needsRetry,
            label = "Pairing Code",
            placeholder = "Enter 6-digit code",
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword
            )
        )

        Text(
            text = "${viewModel.pairingCode.length}/6 digits",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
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

        AmicaPrimaryButton(
            onClick = viewModel::sendLinkRequest,
            enabled = viewModel.pairingCode.length == 6 &&
                    !viewModel.isSubmitting &&
                    viewModel.removingLinkId == null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                when {
                    viewModel.isSubmitting -> "Sending..."
                    viewModel.needsRetry -> "Retry Same Request"
                    else -> "Send Request"
                }
            )
        }

        if (viewModel.isSubmitting) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth()
            )
        }

        Text(
            text = if (viewModel.needsRetry) {
                "The result was not confirmed. Retry the same request " +
                        "before entering another code."
            } else {
                "Sending a request does not grant access. " +
                        "The User must approve it first."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // REJECTED REQUESTS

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

                AmicaSecondaryButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        connectionToRemove = connection
                    },
                    enabled = viewModel.removingLinkId == null &&
                            !viewModel.isSubmitting &&
                            !viewModel.needsRetry
                ) {
                    Text("Remove Declined Request")
                }
            }
        }
    }

    // REMOVE CONNECTION CONFIRMATION

    connectionToRemove?.let { connection ->
        val isPending = connection.status == "pending"
        val isRejected = connection.status == "rejected"

        AmicaAlertDialog(
            onDismissRequest = {
                if (viewModel.removingLinkId == null) {
                    connectionToRemove = null
                }
            },
            title = {
                Text(
                    when {
                        isRejected -> "Remove Declined Request?"
                        isPending -> "Cancel Request?"
                        else -> "Disconnect User?"
                    }
                )
            },
            text = {
                Text(
                    when {
                        isRejected ->
                            "Remove this declined request? Any new request " +
                                    "will still require the User's approval."

                        isPending ->
                            "Cancel this pending connection request?"

                        else ->
                            "Disconnect this user? They will no longer " +
                                    "appear in your linked users list."
                    }
                )
            },
            confirmButton = {
                AmicaTextButton(
                    enabled = viewModel.removingLinkId == null &&
                            !viewModel.isSubmitting &&
                            !viewModel.needsRetry,
                    onClick = {
                        viewModel.removeConnection(connection.id)
                    }
                ) {
                    Text(
                        when {
                            viewModel.removingLinkId == connection.id ->
                                "Removing..."

                            isRejected -> "Remove"
                            isPending -> "Cancel Request"
                            else -> "Disconnect"
                        }
                    )
                }
            },
            dismissButton = {
                AmicaTextButton(
                    enabled = viewModel.removingLinkId == null,
                    onClick = {
                        connectionToRemove = null
                    }
                ) {
                    Text("Go Back")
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
            viewModel.successMessage == "Connection removed successfully."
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
    AmicaCardSurface(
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
                AmicaSecondaryButton(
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

@Preview(name = "Linked users", showBackground = true, widthDp = 412, heightDp = 700)
@Composable
private fun SupportConnectionsPreview() {
    val link = SupportLink(
        id = "preview",
        userId = "preview-user",
        supportId = "preview-support",
        status = "accepted"
    )
    AndroidAppTheme {
        AmicaScreen(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AmicaTopBar(
                title = "Linked Users",
                subtitle = "Manage your support connections and send connection requests.",
                onBack = {}
            )
            SupportConnectionCard(link, "Connected", onRemoveClick = {})
            SupportConnectionCard(link.copy(status = "pending"), "Awaiting User Approval", onRemoveClick = {})
        }
    }
}
