
package com.example.androidapp.pages.supportdashboard

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.androidapp.pages.staffmessaging.UnreadBadge
import com.example.androidapp.ui.theme.AndroidAppTheme
import androidx.compose.ui.unit.dp

import com.example.androidapp.pages.dashboardpage.DashboardTile
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaHomeHeader
@Composable
fun SupportDashboardPage(
    userName: String,
    onSettingsClick: () -> Unit,
    onQuickExit: () -> Unit,
    onLinkedUsersClick: () -> Unit = {},
    onMessagesClick: () -> Unit = {},
    onDocumentsClick: () -> Unit = {},
    onGuidanceClick: () -> Unit = {},
    onStaffMessagesClick: () -> Unit = {},
    staffUnread: Int = 0
) {

    AmicaScreen {

        AmicaHomeHeader(
            title = if (userName.isBlank()) {
                "Support dashboard"
            } else {
                "$userName's dashboard"
            }
        )

        Spacer(Modifier.height(20.dp))

        // FIRST ROW: LINKED USERS + MESSAGES

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement =
                Arrangement.spacedBy(16.dp)
        ) {

            DashboardTile(
                title = "Linked Users",
                subtitle = "Your trusted connections",
                icon = Icons.Outlined.PeopleOutline,
                modifier = Modifier.weight(1f),
                onClick = onLinkedUsersClick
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

        // SECOND ROW: DOCUMENTS + SETTINGS

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement =
                Arrangement.spacedBy(16.dp)
        ) {

            DashboardTile(
                title = "Shared Documents",
                subtitle = "Files shared with you",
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
        Spacer(Modifier.height(16.dp))

        // THIRD ROW: STAFF MESSAGES (half width, like the tiles above)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement =
                Arrangement.spacedBy(16.dp)
        ) {

            Box(modifier = Modifier.weight(1f)) {
                DashboardTile(
                    title = "Message administration",
                    subtitle = "Contact the admin team",
                    icon = Icons.Outlined.SupportAgent,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onStaffMessagesClick
                )

                UnreadBadge(
                    count = staffUnread,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                )
            }

            Spacer(Modifier.weight(1f))
        }

        Spacer(Modifier.height(16.dp))

        AmicaSecondaryButton(
            onClick = onGuidanceClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Emergency response guidance")
        }
    }
}


@Preview(name = "Support dashboard, unread staff messages", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun SupportDashboardStaffUnreadPreview() {
    AndroidAppTheme(dynamicColor = false) {
        SupportDashboardPage(
            userName = "Sam",
            onSettingsClick = {},
            onQuickExit = {},
            staffUnread = 2
        )
    }
}

@Preview(name = "Support dashboard", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun SupportDashboardPreview() {
    AndroidAppTheme {
        SupportDashboardPage(
            userName = "",
            onSettingsClick = {},
            onQuickExit = {}
        )
    }
}
