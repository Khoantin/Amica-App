package com.example.androidapp.pages.voicesafety

import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewTreeObserver
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.androidapp.security.LocalPrivacyExternalInteraction
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.security.voice.VoicePhraseKind
import com.example.androidapp.security.voice.VoicePhraseStore
import com.example.androidapp.security.voice.VoicePhraseTester
import com.example.androidapp.security.voice.VoicePhrases
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaTopBar
import androidx.compose.ui.tooling.preview.Preview
import com.example.androidapp.ui.theme.AndroidAppTheme

@Composable
fun VoiceSafetySettingsScreen(
    sessionStatus: String = "No voice-triggered session in this app session.",
    sessionEventId: String? = null,
    sessionBusy: Boolean = false,
    onCancelSession: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val externalInteraction = LocalPrivacyExternalInteraction.current
    val store = remember(context) { VoicePhraseStore(context) }
    val loaded = remember(store) { runCatching { store.load() } }
    var phrases by remember(store) { mutableStateOf(loaded.getOrDefault(VoicePhrases())) }
    var status by remember {
        mutableStateOf(if (loaded.isFailure) "Saved phrases could not be read. Clear them and configure them again."
        else "Test mode only. No alerts or location sharing will be triggered.")
    }
    var testing by remember { mutableStateOf(false) }
    var requestingPermission by remember { mutableStateOf(false) }
    val tester = remember(context) { VoicePhraseTester(context) }
    val rootView = LocalView.current.rootView
    val latestExternalInteraction by rememberUpdatedState(externalInteraction)
    var waitingForDownloadPrompt by remember { mutableStateOf(false) }
    val downloadGuard = remember(rootView, lifecycleOwner, tester) {
        DownloadPromptGuard(
            rootView,
            lifecycleOwner.lifecycle,
            onActiveChanged = { active ->
                waitingForDownloadPrompt = active
                latestExternalInteraction(active)
            },
            onExpired = {
                tester.cancel()
                testing = false
                status = "Download prompt wait ended. Return to the app and retry when ready."
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        requestingPermission = false
        externalInteraction(false)
        status = if (granted) "Microphone allowed. You can test your phrases now."
        else "Microphone permission denied. You can enable it in Android app settings."
    }

    DisposableEffect(lifecycleOwner, tester, downloadGuard) {
        downloadGuard.attach()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    if (downloadGuard.active) {
                        // The recognition session has already ended before the model prompt.
                        downloadGuard.noteWindowLeft()
                    } else {
                        tester.cancel()
                        if (testing) status = "Test stopped because the screen is no longer active."
                        testing = false
                    }
                }
                Lifecycle.Event.ON_RESUME -> downloadGuard.checkReturn()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            tester.cancel()
            downloadGuard.dispose()
        }
    }

    fun hasMicrophone() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun requestMicrophone() {
        requestingPermission = true
        externalInteraction(true)
        try {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } catch (_: Exception) {
            requestingPermission = false
            externalInteraction(false)
            status = "Could not request microphone permission."
        }
    }

    fun test(kind: VoicePhraseKind) {
        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        val error = if (phrases.phrase(kind).isBlank()) "Enter a phrase first." else phrases.validationError()
        if (error != null) { status = error; return }
        if (!hasMicrophone()) {
            requestMicrophone()
            return
        }
        testing = true
        status = "Starting microphone for the ${kind.label.lowercase()} phrase…"
        tester.start(
            expected = phrases.phrase(kind),
            onDownloadStarting = { downloadGuard.begin() },
            onStatus = { status = it },
            onFinished = { result ->
                testing = false
                status = result
                downloadGuard.requestFinished()
            }
        )
    }

    AmicaScreen(
        modifier = Modifier.trackPrivacyInteraction(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AmicaTopBar(
            title = "Voice Safety",
            subtitle = "Choose an English phrase for each action you want. Testing uses on-device recognition and does nothing else.",
            onBack = {
                tester.cancel()
                downloadGuard.release()
                onBack()
            }
        )
        Text("Android may show its microphone indicator or play recognition sounds. A phrase is not proof of who is speaking; access will still require your passcode.")

        Text(status, style = MaterialTheme.typography.bodyLarge)

        listOf(VoicePhraseKind.ACCESS, VoicePhraseKind.CANCEL).forEach { kind ->
            PhraseField(
                label = kind.label,
                value = phrases.phrase(kind),
                enabled = !testing && !requestingPermission && !waitingForDownloadPrompt,
                onValueChange = { value ->
                    if (value.length <= 120) {
                        phrases = when (kind) {
                            VoicePhraseKind.ACCESS -> phrases.copy(access = value)
                            VoicePhraseKind.DURESS -> phrases
                            VoicePhraseKind.CANCEL -> phrases.copy(cancel = value)
                        }
                        status = "Unsaved changes. Save phrases when ready."
                    }
                },
                onTest = { test(kind) }
            )
        }

        if (testing) {
            AmicaPrimaryButton(modifier = Modifier.fillMaxWidth(), onClick = {
                tester.cancel()
                downloadGuard.release()
                testing = false
                status = "Test stopped."
            }) { Text("Stop Test") }
        }
        AmicaPrimaryButton(modifier = Modifier.fillMaxWidth(), enabled = !testing && !requestingPermission && !waitingForDownloadPrompt, onClick = {
            val error = phrases.validationError()
            status = if (error != null) error else {
                runCatching { store.save(phrases) }.fold(
                    onSuccess = { "Phrases saved. Tap Voice in WeatherNow to use them." },
                    onFailure = { "Could not save phrases. Please try again." }
                )
            }
            // Asked for here, never on the weather cover.
            if (error == null && !hasMicrophone()) requestMicrophone()
        }) { Text("Save Phrases") }
        Text("To send an alert by voice, set your phrase in Emergency setup.")
        // Only a live session started by an earlier version.
        if (sessionEventId != null || sessionBusy) {
            Text(sessionStatus)
            AmicaPrimaryButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = onCancelSession,
                enabled = !testing && !requestingPermission && !waitingForDownloadPrompt
            ) { Text("Cancel Session") }
        }
        AmicaTextButton(enabled = !testing && !requestingPermission && !waitingForDownloadPrompt && sessionEventId == null && !sessionBusy, onClick = {
            // Keeps the alert phrase from Emergency setup, unless the file can't be read at all.
            val kept = VoicePhrases(duress = runCatching { store.load() }.getOrNull()?.duress.orEmpty())
            runCatching { if (kept.usable().isEmpty()) store.clear() else store.save(kept) }.fold(
                onSuccess = {
                    phrases = kept
                    status = "Access and cancel phrases cleared."
                },
                onFailure = { status = "Could not clear saved phrases." }
            )
        }) { Text("Clear Saved Phrases") }
    }
}

@Composable
private fun PhraseField(
    label: String,
    value: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    onTest: () -> Unit
) {
    AmicaTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        label = "$label phrase",
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
    )
    AmicaSecondaryButton(
        onClick = onTest,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("Test $label Phrase")
    }
}

/** A bounded exception for the model-download system window, never ordinary listening. */
private class DownloadPromptGuard(
    private val view: View,
    private val lifecycle: Lifecycle,
    private val onActiveChanged: (Boolean) -> Unit,
    private val onExpired: () -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private var observer: ViewTreeObserver? = null
    private var windowLeft = false
    var active = false
        private set

    private val listener = ViewTreeObserver.OnWindowFocusChangeListener { focused ->
        if (active) {
            if (!focused) noteWindowLeft() else checkReturn()
        }
    }

    fun attach() {
        observer = view.viewTreeObserver.also { it.addOnWindowFocusChangeListener(listener) }
    }

    fun begin() {
        handler.removeCallbacksAndMessages(null)
        windowLeft = false
        active = true
        onActiveChanged(true)
        // A service may never return a result; do not leave privacy exceptions enabled forever.
        handler.postDelayed({
            if (active) {
                release()
                onExpired()
            }
        }, 120_000L)
    }

    fun noteWindowLeft() { if (active) windowLeft = true }

    fun checkReturn() {
        handler.post {
            if (active && windowLeft && view.hasWindowFocus() &&
                lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                release()
            }
        }
    }

    fun requestFinished() {
        if (!active) return
        // Downloads can finish without showing a window. If one is open, retain the
        // exception until focus returns, rather than causing an exit behind the prompt.
        handler.postDelayed({
            if (active && view.hasWindowFocus() &&
                lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                release()
            }
        }, 500L)
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        if (active) {
            active = false
            windowLeft = false
            onActiveChanged(false)
        }
    }

    fun dispose() {
        observer?.takeIf { it.isAlive }?.removeOnWindowFocusChangeListener(listener)
        observer = null
        release()
    }
}

@Preview(name = "Voice safety", showBackground = true, widthDp = 412, heightDp = 700)
@Composable
private fun VoiceSafetyPreview() {
    AndroidAppTheme {
        AmicaScreen(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AmicaTopBar(
                title = "Voice Safety",
                subtitle = "Choose an English phrase for each action you want.",
                onBack = {}
            )
            PhraseField("Access", "example phrase", true, {}, {})
            PhraseField("Cancel", "", false, {}, {})
            AmicaPrimaryButton(onClick = {}, modifier = Modifier.fillMaxWidth()) {
                Text("Save Phrases")
            }
        }
    }
}
