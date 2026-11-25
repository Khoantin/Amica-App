
package com.example.androidapp.pages.supportlinking

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.*
import com.example.androidapp.data.SupportLink
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaCardSurface
import com.example.androidapp.ui.components.AmicaAlertDialog
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaTopBar
import androidx.compose.ui.tooling.preview.Preview
import com.example.androidapp.ui.theme.AndroidAppTheme

@Composable
fun IncomingSupportRequestsPage(
    viewModel: IncomingSupportRequestsViewModel,
    onBackClick: () -> Unit,
    onQuickExit: () -> Unit
) {
    var connectionToRemove by remember {
        mutableStateOf<SupportLink?>(null)
    }
    BackHandler(onBack = onBackClick)

    AmicaScreen(
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AmicaTopBar(
            title = "Support Requests",
            subtitle = "Review trusted support connections. " +
                    "Only approve someone you recognize and trust.",
            onBack = onBackClick
        ) {
            AmicaTextButton(onClick = onQuickExit) {
                Text("Quick Exit")
            }
        }

        viewModel.errorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        viewModel.successMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.primary)
        }

        if (viewModel.isLoading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth()
            )
        } else {

            val pending = viewModel.requests.filter {
                it.status == "pending"
            }

            val accepted = viewModel.requests.filter {
                it.status == "accepted"
            }

            Text(
                text = "Pending Requests",
                style = MaterialTheme.typography.titleLarge
            )

            if (pending.isEmpty()) {
                Text("No pending requests.")
            }

            pending.forEach { link ->

                PendingRequestCard(
                    supportId = link.supportId,
                    enabled = !viewModel.isSubmitting,
                    onRespond = { accept ->
                        viewModel.respond(link.id, accept)
                    }
                )
            }

            HorizontalDivider()

            Text(
                text = "Approved Connections",
                style = MaterialTheme.typography.titleLarge
            )

            if (accepted.isEmpty()) {
                Text("No approved connections yet.")
            }

            accepted.forEach { link ->

                ApprovedConnectionCard(
                    supportId = link.supportId,
                    enabled = viewModel.removingLinkId == null,
                    onDisconnect = {
                        connectionToRemove = link
                    }
                )
            }
        }
    }

    connectionToRemove?.let { connection ->
        AmicaAlertDialog(
            onDismissRequest = {
                if (viewModel.removingLinkId == null) {
                    connectionToRemove = null
                }
            },
            title = {
                Text("Disconnect Support Account?")
            },
            text = {
                Text(
                    "This support account will no longer " +
                            "be linked to you."
                )
            },
            confirmButton = {
                AmicaTextButton(
                    enabled = viewModel.removingLinkId == null,
                    onClick = {
                        viewModel.removeConnection(connection.id)
                    }
                ) {
                    Text("Disconnect")
                }
            },
            dismissButton = {
                AmicaTextButton(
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
            "Support connection removed."
        ) {
            connectionToRemove = null
        }
    }

}

@Composable
private fun PendingRequestCard(
    supportId: String,
    enabled: Boolean,
    onRespond: (Boolean) -> Unit
) {
    AmicaCardSurface(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement =
                Arrangement.spacedBy(12.dp)
        ) {

            Text(
                "Support Account",
                fontWeight = FontWeight.SemiBold
            )

            Text(
                "ID: ${supportId}",
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                "This account wants to connect with you."
            )

            Row(
                horizontalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {
                AmicaPrimaryButton(
                    onClick = {
                        onRespond(true)
                    },
                    enabled = enabled
                ) {
                    Text("Accept")
                }

                AmicaSecondaryButton(
                    onClick = {
                        onRespond(false)
                    },
                    enabled = enabled
                ) {
                    Text("Reject")
                }
            }
        }
    }
}

@Composable
private fun ApprovedConnectionCard(
    supportId: String,
    enabled: Boolean,
    onDisconnect: () -> Unit
) {
    AmicaCardSurface(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                "Connected Support Account",
                fontWeight = FontWeight.SemiBold
            )

            Text(
                "ID: ${supportId}",
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                "Status: Approved",
                color = MaterialTheme.colorScheme.primary
            )
            AmicaSecondaryButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onDisconnect()
                },
                enabled = enabled
            ) {
                Text("Disconnect")
            }
        }
    }
}

@Preview(name = "Support requests", showBackground = true, widthDp = 412, heightDp = 700)
@Composable
private fun SupportRequestsPreview() {
    AndroidAppTheme {
        AmicaScreen(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AmicaTopBar(title = "Support Requests", onBack = {})
            PendingRequestCard("preview-support", enabled = true, onRespond = {})
            ApprovedConnectionCard("preview-support", enabled = true, onDisconnect = {})
        }
    }
}
