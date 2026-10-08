package com.example.androidapp.pages.dashboardpage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.androidapp.pages.quickexit.*
import com.example.androidapp.ui.theme.AndroidAppTheme

@Composable
fun DashboardPage(
    modifier: Modifier = Modifier,
    exitButtonViewModel: ExitButtonViewModel = viewModel(),
    onSettingsClick: () -> Unit = {},
    onNotesClick: () -> Unit = {},
    onMessagesClick: () -> Unit = {},
    onContactsClick: () -> Unit = {},
    onResourcesClick: () -> Unit = {},
    onDocumentsClick: () -> Unit = {},
    onLocationSharingClick: () -> Unit = {},
    onEmergencyClick: () -> Unit = {},
    onQuickExit: () -> Unit = {},
    userName: String = "User"
) {
    LaunchedEffect(exitButtonViewModel.quickExitRequested) {
        if (exitButtonViewModel.quickExitRequested) {
            onQuickExit()
            exitButtonViewModel.clearQuickExitRequest()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
        ) {
            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Welcome, $userName",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = "Everything you need, in one place.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FilledTonalIconButton(
                    onClick = onSettingsClick
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Settings"
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text = "Your dashboard",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                DashboardTile(
                    title = "Notes",
                    subtitle = "Notes and incidents",
                    icon = Icons.Outlined.EditNote,
                    modifier = Modifier.weight(1f),
                    onClick = onNotesClick
                )

                DashboardTile(
                    title = "Messages",
                    subtitle = "Stay connected",
                    icon = Icons.Outlined.ChatBubbleOutline,
                    modifier = Modifier.weight(1f),
                    onClick = onMessagesClick
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                DashboardTile(
                    title = "Contacts",
                    subtitle = "Your trusted people",
                    icon = Icons.Outlined.PeopleOutline,
                    modifier = Modifier.weight(1f),
                    onClick = onContactsClick
                )

                DashboardTile(
                    title = "Resources",
                    subtitle = "Find local support",
                    icon = Icons.Outlined.MenuBook,
                    modifier = Modifier.weight(1f),
                    onClick = onResourcesClick
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                DashboardTile(
                    title = "Documents",
                    subtitle = "Files and sharing",
                    icon = Icons.Outlined.FolderOpen,
                    modifier = Modifier.weight(1f),
                    onClick = onDocumentsClick
                )

                DashboardTile(
                    title = "Location Sharing",
                    subtitle = "Manage access",
                    icon = Icons.Outlined.LocationOn,
                    modifier = Modifier.weight(1f),
                    onClick = onLocationSharingClick
                )
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = onEmergencyClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                contentPadding = PaddingValues(
                    horizontal = 24.dp,
                    vertical = 16.dp
                )
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp)
                )

                Spacer(Modifier.width(12.dp))

                Text(
                    text = "Emergency",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(32.dp))
        }

        QuickExitButton(
            onClick = {
                exitButtonViewModel.onExitClicked()
            }
        )
    }
}

@Composable
private fun DashboardTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 172.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(26.dp)
                )
            }

            Column {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// Separate preview: remove this function when no longer needed.
@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892
)
@Composable
fun DashboardPagePreview() {
    AndroidAppTheme {
        DashboardPage(
            exitButtonViewModel = remember {
                ExitButtonViewModel()
            },
            onSettingsClick = {},
            onNotesClick = {},
            onMessagesClick = {},
            onContactsClick = {},
            onResourcesClick = {},
            onDocumentsClick = {},
            onLocationSharingClick = {},
            onEmergencyClick = {},
            onQuickExit = {}
        )
    }
}