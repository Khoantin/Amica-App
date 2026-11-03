package com.example.androidapp.weather

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.androidapp.security.LocalPrivacyExternalInteraction
import com.example.androidapp.security.voice.VoicePhraseKind
import com.example.androidapp.security.voice.VoicePhraseStore
import com.example.androidapp.security.voice.VoicePhraseTester

val WeatherBlue = Color(0xFF4A90E2)

@Preview
@Composable
fun WeatherScreen(
    onContactUsClick: () -> Unit = {},
    onVoiceAccess: () -> Unit = {},
    onVoiceDuress: () -> Unit = {},
    onVoiceCancel: () -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val externalInteraction = LocalPrivacyExternalInteraction.current
    val latestAccess by rememberUpdatedState(onVoiceAccess)
    val latestDuress by rememberUpdatedState(onVoiceDuress)
    val latestCancel by rememberUpdatedState(onVoiceCancel)
    val tester = remember(context) { VoicePhraseTester(context) }
    val phraseStore = remember(context) { VoicePhraseStore(context) }
    var listening by remember { mutableStateOf(false) }
    var requestingPermission by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf("") }

    fun stopListening() {
        tester.cancel()
        listening = false
        voiceStatus = ""
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        requestingPermission = false
        externalInteraction(false)
        voiceStatus = if (granted) "Microphone ready. Tap Voice again."
        else "Microphone permission is needed for voice input."
    }

    DisposableEffect(lifecycleOwner, tester) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                tester.cancel()
                listening = false
                voiceStatus = ""
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            tester.cancel()
        }
    }

    fun startListening() {
        if (listening || requestingPermission ||
            !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return

        val phrases = runCatching { phraseStore.load() }.getOrNull()
        if (phrases == null || phrases.validationError() != null) {
            voiceStatus = "Voice input isn't configured."
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            requestingPermission = true
            externalInteraction(true)
            try {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } catch (_: Exception) {
                requestingPermission = false
                externalInteraction(false)
                voiceStatus = "Could not request microphone access."
            }
            return
        }

        listening = true
        voiceStatus = "Starting microphone…"
        tester.startForPhrases(
            phrases = phrases,
            onStatus = { voiceStatus = it },
            onMatched = { kind ->

                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    voiceStatus = "Voice input ended."
                    when (kind) {
                        VoicePhraseKind.ACCESS -> {
                            voiceStatus = ""
                            latestAccess()
                        }
                        VoicePhraseKind.DURESS -> latestDuress()
                        VoicePhraseKind.CANCEL -> latestCancel()
                    }
                }
            },
            onFinished = {
                listening = false
                // Do not expose configured phrases or internal setup details on WeatherNow.
                voiceStatus = "Voice input ended."
            }
        )
    }

    Scaffold(
        bottomBar = {
            Column(modifier = Modifier.background(Color.White)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        enabled = !requestingPermission,
                        onClick = { if (listening) stopListening() else startListening() }
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null)
                        Text(if (listening) "Stop" else "Voice")
                    }
                    Text(voiceStatus, modifier = Modifier.weight(1f), color = Color.DarkGray)
                }
                WeatherBottomNavigation(
                    selectedTab = selectedTab,
                    onTabSelected = {
                        stopListening()
                        selectedTab = it
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding).background(WeatherBlue)
        ) {
            when (selectedTab) {
                0 -> WeatherHomeScreen()
                1 -> WeatherSettingsScreen(onContactUsClick = {
                    stopListening()
                    onContactUsClick()
                })
            }
        }
    }
}

@Composable
fun WeatherBottomNavigation(selectedTab: Int, onTabSelected: (Int) -> Unit) {
    NavigationBar(containerColor = Color.White) {
        NavigationBarItem(
            selected = selectedTab == 0,
            onClick = { onTabSelected(0) },
            icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
            label = { Text("Home") }
        )
        NavigationBarItem(
            selected = selectedTab == 1,
            onClick = { onTabSelected(1) },
            icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
            label = { Text("Settings") }
        )
    }
}
