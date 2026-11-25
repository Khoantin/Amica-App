package com.example.androidapp.pages.emergency

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.pages.weather.CoverStatus
import com.example.androidapp.pages.weather.CoverStatusBar
import com.example.androidapp.pages.weather.coverHold
import com.example.androidapp.pages.weather.vibrateOnce
import com.example.androidapp.repository.HiddenTriggerRepository
import kotlinx.coroutines.delay

/** Emergency setup: the hold on the weather cover. The switch is kept on this phone only. */
@Composable
fun HiddenTriggerCard(uid: String, hasReadyContact: Boolean) {
    val context = LocalContext.current
    val settings = remember(context) { HiddenTriggerRepository(context) }
    var enabled by remember(uid) { mutableStateOf(settings.isEnabled(uid, AlertTrigger.COVER_GESTURE)) }
    HiddenTriggerContent(
        enabled = enabled,
        hasReadyContact = hasReadyContact,
        onEnabledChange = { if (settings.setEnabled(uid, AlertTrigger.COVER_GESTURE, it)) enabled = it }
    )
}

@Composable
private fun HiddenTriggerContent(enabled: Boolean, hasReadyContact: Boolean, onEnabledChange: (Boolean) -> Unit) {
    var practicing by remember { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Hidden trigger",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
                Switch(checked = enabled, onCheckedChange = onEnabledChange)
            }
            Text(
                text = "Hold the current temperature on the weather screen for 2 seconds. The phone buzzes once and " +
                        "shows \"Refreshing weather…\" with Cancel for 5 seconds. Unless you cancel, your saved message " +
                        "goes to all your ready emergency contacts, in the app and by text.",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Your location is included only if the app already has location permission. Leaving the weather " +
                        "screen doesn't cancel. After sending, it can't send again for 30 seconds. " +
                        "It also waits, for up to 2 minutes, while your last alert is still retrying, including one from the " +
                        "Send screen. Until then, trying again only shows \"Updated just now\". " +
                        "It works only while the weather cover is showing, so keep Disguise on. " +
                        "Unlock the app to see what was sent.",
                style = MaterialTheme.typography.bodySmall
            )
            if (enabled && !hasReadyContact) {
                Text(
                    text = "This won't do anything yet: save at least one contact with in-app alerts or SMS turned on.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            OutlinedButton(
                onClick = { practicing = !practicing },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(if (practicing) "End practice" else "Practice") }
            if (practicing) HiddenTriggerPractice()
        }
    }
}

/** The real hold, buzz and cancel window, with no way to reach the sending code. */
@Composable
private fun HiddenTriggerPractice() {
    val context = LocalContext.current
    var status by remember { mutableStateOf(CoverStatus.IDLE) }
    var result by remember { mutableStateOf("Hold the temperature for 2 seconds. Nothing will be sent.") }

    LaunchedEffect(status) {
        when (status) {
            CoverStatus.REFRESHING -> {
                delay(EmergencyAlertLogic.UNDO_MILLIS)
                result = "Practice only: your alert would have been sent now. Nothing was sent."
                status = CoverStatus.UPDATED
            }
            CoverStatus.UPDATED -> {
                delay(4_000)
                status = CoverStatus.IDLE
            }
            CoverStatus.IDLE -> {}
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "21°C",
            fontSize = 72.sp,
            fontWeight = FontWeight.Light,
            modifier = Modifier.coverHold {
                if (status != CoverStatus.REFRESHING) {
                    vibrateOnce(context)
                    result = "Practice only: 5 seconds to cancel."
                    status = CoverStatus.REFRESHING
                }
            }
        )
        CoverStatusBar(status) {
            result = "Practice only: cancelled. Nothing would have been sent."
            status = CoverStatus.IDLE
        }
        Text(result, style = MaterialTheme.typography.bodySmall)
    }
}

@Preview(showBackground = true)
@Composable
private fun HiddenTriggerPreview() {
    HiddenTriggerContent(enabled = true, hasReadyContact = false, onEnabledChange = {})
}
