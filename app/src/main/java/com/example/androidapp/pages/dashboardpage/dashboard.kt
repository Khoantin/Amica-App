package com.example.androidapp.pages.dashboardpage

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.androidapp.R
import com.example.androidapp.pages.quickexit.ExitButtonViewModel
import com.example.androidapp.pages.staffmessaging.UnreadBadge
import com.example.androidapp.ui.components.AmicaCard
import com.example.androidapp.ui.components.AmicaEmergencyButton
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaShapes
import com.example.androidapp.ui.components.AmicaSubtitle
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTitle
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme
import java.time.LocalDateTime
import kotlinx.coroutines.delay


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
    onLocationClick: () -> Unit = {},
    onEmergencyClick: () -> Unit = {},
    onEmergencyInboxClick: () -> Unit = {},
    emergencyUnread: Int = 0,
    onQuickExit: () -> Unit = {},
    displayName: String = ""
) {

    LaunchedEffect(exitButtonViewModel.quickExitRequested) {

        if (exitButtonViewModel.quickExitRequested) {

            onQuickExit()

            exitButtonViewModel
                .clearQuickExitRequest()
        }
    }


    AmicaScreen(modifier = modifier) {

        DashboardHeader(displayName = displayName)

        Spacer(Modifier.height(20.dp))

        // EMERGENCY

        AmicaEmergencyButton(
            text = "Emergency",
            icon = Icons.Outlined.WarningAmber,
            onClick = onEmergencyClick,
            modifier = Modifier
                .fillMaxWidth()
                .gentlePulse(glow = AmicaBurntOrange)
        )

        Spacer(Modifier.height(TileSpacing))

        UniformTileGrid {

            // Alerts received from contacts
            Box {
                DashboardTile(
                    title = "Emergency inbox",
                    subtitle = "Alerts from people who trust you",
                    icon = Icons.Outlined.NotificationsActive,
                    outline = AmicaTeal,
                    modifier = Modifier.fillMaxSize(),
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

            DashboardTile(
                title = "Notes",
                subtitle = "Notes and incidents",
                icon = Icons.Outlined.EditNote,
                outline = AmicaTeal,
                onClick = onNotesClick
            )

            DashboardTile(
                title = "Messages",
                subtitle = "Stay connected",
                icon = Icons.Outlined.ChatBubbleOutline,
                outline = AmicaTeal,
                onClick = onMessagesClick
            )

            DashboardTile(
                title = "Contacts",
                subtitle = "Your trusted people",
                icon = Icons.Outlined.PeopleOutline,
                outline = AmicaTeal,
                onClick = onContactsClick
            )

            DashboardTile(
                title = "Resources",
                subtitle = "Find local support",
                icon = Icons.Outlined.MenuBook,
                outline = AmicaTeal,
                onClick = onResourcesClick
            )

            DashboardTile(
                title = "Documents",
                subtitle = "Files and sharing",
                icon = Icons.Outlined.FolderOpen,
                outline = AmicaTeal,
                onClick = onDocumentsClick
            )

            DashboardTile(
                title = "Location",
                subtitle = "Share or view locations",
                icon = Icons.Filled.LocationOn,
                outline = AmicaTeal,
                onClick = onLocationClick
            )

            // Always last
            DashboardTile(
                title = "Settings",
                subtitle = "Manage settings",
                icon = Icons.Outlined.Settings,
                outline = AmicaTeal,
                onClick = onSettingsClick
            )
        }
    }
}


// ---------------------------------------------------------
// HEADER
// ---------------------------------------------------------

@Composable
private fun DashboardHeader(displayName: String) {

    var now by remember { mutableStateOf(LocalDateTime.now()) }

    // Keeps the greeting and date right while the dashboard stays open.
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(30_000L)
        }
    }

    DashboardHeaderContent(
        title = DashboardGreeting.title(now.hour, displayName),
        date = DashboardGreeting.dateLine(now.toLocalDate())
    )
}


@Composable
private fun DashboardHeaderContent(
    title: String,
    date: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            AmicaTitle(title)
            Spacer(Modifier.height(4.dp))
            AmicaSubtitle(date)
        }

        Image(
            painter = painterResource(R.drawable.amica_icon),
            contentDescription = null,
            modifier = Modifier
                .padding(start = 16.dp)
                .size(48.dp)
        )
    }
}


// ---------------------------------------------------------
// TILES
// ---------------------------------------------------------

/** Two columns where every tile is as tall as the tallest one needs to be. */
@Composable
private fun UniformTileGrid(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier.fillMaxWidth()
    ) { measurables, constraints ->

        val columns = 2
        val gap = TileSpacing.roundToPx()
        val tileWidth = (constraints.maxWidth - gap * (columns - 1)) / columns
        val tileHeight = measurables.maxOfOrNull { it.maxIntrinsicHeight(tileWidth) } ?: 0
        val rows = (measurables.size + columns - 1) / columns

        val tiles = measurables.map {
            it.measure(Constraints.fixed(tileWidth, tileHeight))
        }

        layout(
            width = constraints.maxWidth,
            height = rows * tileHeight + gap * (rows - 1).coerceAtLeast(0)
        ) {
            tiles.forEachIndexed { index, tile ->
                tile.placeRelative(
                    x = (index % columns) * (tileWidth + gap),
                    y = (index / columns) * (tileHeight + gap)
                )
            }
        }
    }
}


private val TileSpacing = 16.dp


@Composable
internal fun DashboardTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    outline: Color? = null,
    onClick: () -> Unit
) {
    AmicaCard(
        onClick = onClick,
        // Drawn over the card's edge, so the pressed and focused fill still shows.
        modifier = modifier
            .heightIn(min = 172.dp)
            .then(
                if (outline != null) {
                    Modifier.border(1.dp, outline, AmicaShapes.Card)
                } else {
                    Modifier
                }
            ),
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
    heightDp = 1100,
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
            displayName = "Sam",
            emergencyUnread = 2
        )
    }
}

@Preview(
    showBackground = true,
    backgroundColor = 0xFFFFF7F3,
    widthDp = 412,
    name = "Dashboard header"
)
@Composable
private fun DashboardHeaderPreview() {

    AndroidAppTheme {

        DashboardHeaderContent(
            title = "Good afternoon, Alexandra",
            date = "Wednesday, November 25"
        )
    }
}

private fun unreadAlertsDescription(count: Int) =
    if (count == 1) "1 unread alert" else "$count unread alerts"
