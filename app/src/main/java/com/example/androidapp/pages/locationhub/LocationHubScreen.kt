package com.example.androidapp.pages.locationhub

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.androidapp.ui.components.AmicaCard
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.theme.AndroidAppTheme

/** Entry point for the two location screens. */
@Composable
fun LocationHubScreen(
    onBackClick: () -> Unit,
    onShareLocationClick: () -> Unit,
    onSharedWithMeClick: () -> Unit
) {
    BackHandler(onBack = onBackClick)

    AmicaScreen {

        AmicaTopBar(
            title = "Location",
            subtitle = "Share where you are, or see who's shared with you.",
            onBack = onBackClick
        )

        Spacer(Modifier.height(24.dp))

        LocationHubCard(
            title = "Share my location",
            subtitle = "Choose who can see your location",
            icon = Icons.Outlined.PeopleOutline,
            onClick = onShareLocationClick
        )

        Spacer(Modifier.height(16.dp))

        LocationHubCard(
            title = "Locations shared with me",
            subtitle = "View locations shared with you",
            icon = Icons.Filled.LocationOn,
            onClick = onSharedWithMeClick
        )
    }
}

@Composable
private fun LocationHubCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    AmicaCard(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 172.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AmicaIconBlock(icon)
        Spacer(Modifier.height(4.dp))
        Text(title, style = AmicaText.CardTitle)
        Text(subtitle, style = AmicaText.CardBody)
    }
}

@Preview(name = "Location", showBackground = true, widthDp = 412, heightDp = 892)
@Composable
private fun LocationHubPreview() {
    AndroidAppTheme {
        LocationHubScreen(
            onBackClick = {},
            onShareLocationClick = {},
            onSharedWithMeClick = {}
        )
    }
}

@Preview(
    name = "Location · large font",
    showBackground = true,
    widthDp = 412,
    heightDp = 1200,
    fontScale = 2f
)
@Composable
private fun LocationHubLargeFontPreview() {
    AndroidAppTheme {
        LocationHubScreen(
            onBackClick = {},
            onShareLocationClick = {},
            onSharedWithMeClick = {}
        )
    }
}
