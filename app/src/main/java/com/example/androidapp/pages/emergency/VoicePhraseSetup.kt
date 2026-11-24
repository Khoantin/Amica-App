package com.example.androidapp.pages.emergency

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.androidapp.repository.HiddenTriggerRepository
import com.example.androidapp.security.LocalPrivacyExternalInteraction
import com.example.androidapp.security.voice.VOICE_PHRASE_MAX
import com.example.androidapp.security.voice.VoicePhraseStore
import com.example.androidapp.security.voice.VoicePhraseTester
import com.example.androidapp.security.voice.VoicePhrases

/** Emergency setup: the spoken phrase that sends an alert. Stored encrypted, on this phone only. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoicePhraseCard(uid: String) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val externalInteraction = LocalPrivacyExternalInteraction.current
    val settings = remember(context) { HiddenTriggerRepository(context) }
    val store = remember(context) { VoicePhraseStore(context) }
    val tester = remember(context) { VoicePhraseTester(context) }

    var saved by remember(store) { mutableStateOf(runCatching { store.load() }.getOrDefault(VoicePhrases())) }
    var phrase by remember(store) { mutableStateOf(saved.duress) }
    var enabled by remember(uid) { mutableStateOf(settings.isEnabled(uid, AlertTrigger.VOICE_DURESS)) }
    var testing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        externalInteraction(false)
        status = if (granted) "Microphone allowed. You can test your phrase now."
        else "Microphone permission is off, so the weather screen can't hear your phrase."
    }

    fun hasMicrophone() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    // Asked for here, never on the weather cover.
    fun requestMicrophone() {
        externalInteraction(true)
        try {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } catch (_: Exception) {
            externalInteraction(false)
            status = "Could not request microphone permission."
        }
    }

    DisposableEffect(lifecycleOwner, tester) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && testing) {
                tester.cancel()
                testing = false
                status = "Test stopped."
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            tester.cancel()
        }
    }

    fun save() {
        // Re-read, so a phrase changed in Voice Safety since is kept.
        val current = runCatching { store.load() }.getOrNull()
        if (current == null) {
            status = "Saved phrases could not be read. Clear them in Voice Safety, then save again."
            return
        }
        val updated = current.copy(duress = phrase.trim())
        val problem = VoicePhrases.duressError(updated.duress) ?: updated.validationError()
        if (problem != null) {
            status = problem
            return
        }
        runCatching { store.save(updated) }.onSuccess {
            saved = updated
            phrase = updated.duress
            status = "Phrase saved on this phone."
            if (!hasMicrophone()) requestMicrophone()
        }.onFailure { status = "Could not save the phrase. Please try again." }
    }

    fun test() {
        val problem = VoicePhrases.duressError(phrase)
        when {
            problem != null -> status = problem
            !hasMicrophone() -> requestMicrophone()
            else -> {
                testing = true
                status = "Starting microphone…"
                tester.start(
                    expected = phrase,
                    onStatus = { status = it },
                    allowModelDownload = false,
                    onFinished = {
                        testing = false
                        status = it
                    }
                )
            }
        }
    }

    fun clear() {
        runCatching { store.save(store.load().copy(duress = "")) }.onSuccess {
            settings.setEnabled(uid, AlertTrigger.VOICE_DURESS, false)
            enabled = false
            saved = saved.copy(duress = "")
            phrase = ""
            status = "Phrase cleared."
        }.onFailure { status = "Could not clear the phrase." }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Voice phrase",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
                Switch(
                    checked = enabled,
                    // Off is always possible; on needs a usable saved phrase.
                    enabled = enabled || VoicePhrases.duressError(saved.duress) == null,
                    onCheckedChange = { if (settings.setEnabled(uid, AlertTrigger.VOICE_DURESS, it)) enabled = it }
                )
            }
            Text(
                text = "Tap Voice on the weather screen and say your phrase. The same 5-second cancel window, message, " +
                        "contacts and 60-second wait apply as for the hidden trigger. It goes to your emergency contacts, " +
                        "not your Location Sharing contacts, and doesn't start live location sharing.",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "At least 3 different words that you wouldn't say by chance. It's kept encrypted on this phone only. " +
                        "Android shows its microphone indicator and may play a sound while listening.",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedTextField(
                value = phrase,
                onValueChange = {
                    if (it.length <= VOICE_PHRASE_MAX) {
                        phrase = it
                        status = null
                    }
                },
                enabled = !testing,
                label = { Text("Your phrase") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !testing && phrase.isNotBlank() && phrase.trim() != saved.duress,
                    onClick = ::save,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Save phrase") }
                OutlinedButton(
                    enabled = testing || phrase.isNotBlank(),
                    onClick = {
                        if (testing) {
                            tester.cancel()
                            testing = false
                            status = "Test stopped."
                        } else test()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(if (testing) "Stop test" else "Test my phrase") }
                TextButton(
                    enabled = !testing && saved.duress.isNotBlank(),
                    onClick = ::clear,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Clear") }
            }
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
