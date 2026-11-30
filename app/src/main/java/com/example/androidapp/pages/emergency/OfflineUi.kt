package com.example.androidapp.pages.emergency

import android.content.Intent
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.SignalCellularConnectedNoInternet0Bar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.androidapp.connectivity.Connectivity
import com.example.androidapp.security.LocalPrivacyExternalInteraction

/**
 * Texts can't go either. Opens the dialer with 911 typed in; it never calls by
 * itself. Only for the emergency screens behind the passcode, never the cover.
 */
@Composable
fun NoServiceCard(modifier: Modifier = Modifier) {
    val external = LocalPrivacyExternalInteraction.current
    var failed by remember { mutableStateOf(false) }
    // The privacy guard waits while the dialer is open.
    val dialer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { external(false) }
    Card(
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.SignalCellularConnectedNoInternet0Bar, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("No signal. 911 works even without service", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            }
            Spacer(Modifier.padding(top = 6.dp))
            Text("Texts and in-app alerts can't go right now. Any phone can call 911, even without a SIM.",
                style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.padding(top = 10.dp))
            Button(
                onClick = {
                    external(true)
                    try {
                        dialer.launch(Intent(Intent.ACTION_DIAL, "tel:911".toUri()))
                    } catch (_: Exception) {
                        external(false)
                        failed = true
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) {
                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Call 911")
            }
            Text("Opens your phone's dialer with 911 ready. You press call.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            if (failed) Text("No dialer is available. Dial 911 from your phone app.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** A one-line offline note under a screen's title. Shows nothing online, or before connectivity is known. */
@Composable
fun OfflineBanner(route: String, modifier: Modifier = Modifier) {
    val connectivity by Connectivity.state.collectAsState()
    val text = OfflineBannerLogic.text(route, connectivity.reach) ?: return
    Surface(
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CloudOff, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
