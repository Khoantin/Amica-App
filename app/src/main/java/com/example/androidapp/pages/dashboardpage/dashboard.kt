package com.example.androidapp.pages.dashboardpage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.androidapp.pages.quickexit.ExitButtonViewModel
import com.example.androidapp.pages.staffmessaging.UnreadBadge
import com.example.androidapp.ui.components.AmicaCard
import com.example.androidapp.ui.components.AmicaEmergencyButton
import com.example.androidapp.ui.components.AmicaHomeHeader
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaText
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
    onIncomingLocationSharingClick: () -> Unit = {},
    onEmergencyClick: () -> Unit = {},
    onEmergencyInboxClick: () -> Unit = {},
    emergencyUnread: Int = 0,
    onQuickExit: () -> Unit = {},
    userName: String = ""
) {

    LaunchedEffect(exitButtonViewModel.quickExitRequested) {

        if (exitButtonViewModel.quickExitRequested) {

            onQuickExit()

            exitButtonViewModel
                .clearQuickExitRequest()
        }
    }


    AmicaScreen(modifier = modifier) {

        AmicaHomeHeader(
            title = if (userName.isBlank()) {
                "Your dashboard"
            } else {
                "$userName's dashboard"
            }
        )

        Spacer(Modifier.height(20.dp))

        // EMERGENCY

        AmicaEmergencyButton(
            text = "Emergency",
            icon = Icons.Outlined.WarningAmber,
            onClick = onEmergencyClick
        )

        Spacer(Modifier.height(TileSpacing))

        // EMERGENCY INBOX (alerts received from contacts)

        Box(modifier = Modifier.fillMaxWidth()) {
            DashboardTile(
                title = "Emergency inbox",
                subtitle = "Alerts from people who trust you",
                icon = Icons.Outlined.NotificationsActive,
                modifier = Modifier.fillMaxWidth(),
                onClick = onEmergencyInboxClick
            )

            UnreadBadge(
                count = emergencyUnread,
                description = unreadAlertsDescription(emergencyUnread),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )
        }

        Spacer(Modifier.height(TileSpacing))

        // NOTES + MESSAGES

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TileSpacing)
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

        Spacer(Modifier.height(TileSpacing))

        // CONTACTS + RESOURCES

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TileSpacing)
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

        Spacer(Modifier.height(TileSpacing))

        // DOCUMENTS + SETTINGS

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TileSpacing)
        ) {
            DashboardTile(
                title = "Documents",
                subtitle = "Files and sharing",
                icon = Icons.Outlined.FolderOpen,
                modifier = Modifier.weight(1f),
                onClick = onDocumentsClick
            )

            DashboardTile(
                title = "Settings",
                subtitle = "Manage settings",
                icon = Icons.Outlined.Settings,
                modifier = Modifier.weight(1f),
                onClick = onSettingsClick
            )
        }

        Spacer(Modifier.height(TileSpacing))

        // LOCATION SHARING

        DashboardTile(
            title = "Location Sharing",
            subtitle = "Choose who can see your location",
            icon = Icons.Outlined.PeopleOutline,
            modifier = Modifier.fillMaxWidth(),
            onClick = onLocationSharingClick
        )

        Spacer(Modifier.height(TileSpacing))

        // INCOMING LOCATION SHARES

        DashboardTile(
            title = "Incoming Locations",
            subtitle = "View locations shared with you",
            icon = Icons.Filled.LocationOn,
            modifier = Modifier.fillMaxWidth(),
            onClick = onIncomingLocationSharingClick
        )
    }
}


private val TileSpacing = 16.dp


@Composable
internal fun DashboardTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    AmicaCard(
        onClick = onClick,
        modifier = modifier.heightIn(min = 172.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AmicaIconBlock(icon)
        Spacer(Modifier.height(4.dp))
        Text(title, style = AmicaText.CardTitle)
        Text(subtitle, style = AmicaText.CardBody)
    }
}


@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 1400,
    name = "Dashboard"
)
@Composable
fun DashboardPagePreview() {

    AndroidAppTheme {

        DashboardPage(
            exitButtonViewModel = remember { ExitButtonViewModel() }
        )
    }
}


@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892,
    name = "Dashboard, named user with unread alerts"
)
@Composable
private fun DashboardPageUnreadPreview() {

    AndroidAppTheme {

        DashboardPage(
            exitButtonViewModel = remember { ExitButtonViewModel() },
            userName = "Sam",
            emergencyUnread = 2
        )
    }
}

private fun unreadAlertsDescription(count: Int) =
    if (count == 1) "1 unread alert" else "$count unread alerts"
