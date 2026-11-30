package com.example.androidapp.pages.emergency

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaCream
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.androidapp.ui.components.AmicaCard
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaEmergencyButton
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaRow
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTopBar

@Composable
fun EmergencyHubScreen(
    onBack: () -> Unit,
    onPrepareAlert: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenSetup: () -> Unit
) {
    AmicaScreen(verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
        AmicaTopBar(title = "Emergency", onBack = onBack)
        Surface(color = AmicaTeal, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Your safety tools", style = AmicaText.Title, color = Color.White)
                    Text("Prepare, check in, and stay connected.", style = AmicaText.Body, color = Color.White)
                }
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(56.dp))
            }
        }
        Surface(color = AmicaBurntOrange, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
                Text("Emergency alert", style = AmicaText.Section, color = Color.White)
                Text("Review recipients, message and location before sending.", style = AmicaText.Body, color = Color.White)
                Button(
                    onClick = onPrepareAlert,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AmicaCream, contentColor = AmicaBurntOrange)
                ) { Text("Prepare alert") }
            }
        }
        BoxWithConstraints {
            val fontScale = LocalDensity.current.fontScale
            if (maxWidth >= 340.dp && fontScale <= 1.2f) {
                Row(horizontalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
                    SafetyTile("Check-in timer", "Set a check-in", Icons.Outlined.Schedule, onOpenTimer, Modifier.weight(1f))
                    SafetyTile("Emergency inbox", "View received alerts", Icons.Outlined.Inbox, onOpenInbox, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
                    SafetyDestination("Check-in timer", "Set a time to check in", Icons.Outlined.Schedule, onOpenTimer)
                    SafetyDestination("Emergency inbox", "View received alerts", Icons.Outlined.Inbox, onOpenInbox)
                }
            }
        }
        SafetyDestination("Safety settings", "Contacts and discreet tools", Icons.Outlined.Settings, onOpenSetup)
    }
}

@Composable
private fun SafetyTile(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AmicaCard(modifier = modifier, onClick = onClick) {
        AmicaIconBlock(icon)
        Text(title, style = AmicaText.CardTitle)
        Text(subtitle, style = AmicaText.CardBody)
    }
}

@Composable
private fun SafetyDestination(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    AmicaCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)
        ) {
            AmicaIconBlock(icon)
            Column(Modifier.weight(1f)) {
                Text(title, style = AmicaText.CardTitle)
                Text(subtitle, style = AmicaText.CardBody)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}
