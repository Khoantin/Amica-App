package com.example.androidapp.pages.voicesafety

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.androidapp.repository.SettingsRepository
import com.example.androidapp.security.LocalPrivacyExternalInteraction
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.security.voice.VOICE_PHRASE_MAX
import com.example.androidapp.security.voice.VoicePhraseKind
import com.example.androidapp.security.voice.VoicePhraseStore
import com.example.androidapp.security.voice.VoicePhraseTester
import com.example.androidapp.security.voice.VoicePhrases
import com.example.androidapp.ui.components.AmicaDialog
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme

/** A page-level message (load, save, clear, microphone). */
internal data class PageMessage(val text: String, val isError: Boolean)

private const val UNREADABLE_MESSAGE =
    "Your saved phrases couldn't be read. Clear them, then set them up again."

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

    // What's on the phone now, for the Saved / Not set / Unsaved chips.
    var savedPhrases by remember(store) { mutableStateOf(loaded.getOrDefault(VoicePhrases())) }
    // True until a save or clear succeeds after the file couldn't be read.
    var unreadable by remember(store) { mutableStateOf(loaded.isFailure) }

    var pageMessage by remember { mutableStateOf<PageMessage?>(null) }
    val testMessages = remember { mutableStateMapOf<VoicePhraseKind, String>() }

    var testingKind by remember { mutableStateOf<VoicePhraseKind?>(null) }
    val testing = testingKind != null
    var requestingPermission by remember { mutableStateOf(false) }
    val tester = remember(context) { VoicePhraseTester(context) }
    val rootView = LocalView.current.rootView
    val latestExternalInteraction by rememberUpdatedState(externalInteraction)
    var waitingForDownloadPrompt by remember { mutableStateOf(false) }

    var showClearConfirm by remember { mutableStateOf(false) }
    var showSaveConfirm by remember { mutableStateOf(false) }

    // Read-only: the existing getter, so the page can warn on the game cover.
    val coverIsGame = remember(context) {
        runCatching { SettingsRepository(context).getCoverAppType() }.getOrNull() == "IDLE_CLICKER"
    }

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
                testingKind?.let {
                    testMessages[it] = "Download prompt wait ended. Return to the app and retry when ready."
                }
                testingKind = null
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        requestingPermission = false
        externalInteraction(false)
        pageMessage = if (granted) {
            PageMessage("Microphone allowed. You can test your phrases now.", isError = false)
        } else {
            PageMessage("Microphone permission denied. You can turn it on in your phone's app settings.", isError = true)
        }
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
                        testingKind?.let {
                            testMessages[it] = "Test stopped because the screen is no longer active."
                        }
                        testingKind = null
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
            pageMessage = PageMessage("Couldn't ask for microphone access.", isError = true)
        }
    }

    fun test(kind: VoicePhraseKind) {
        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        val error = if (phrases.phrase(kind).isBlank()) "Enter a phrase first." else phrases.validationError()
        if (error != null) { testMessages[kind] = error; return }
        if (!hasMicrophone()) {
            requestMicrophone()
            return
        }
        testingKind = kind
        testMessages[kind] = "Starting the microphone…"
        tester.start(
            expected = phrases.phrase(kind),
            onDownloadStarting = { downloadGuard.begin() },
            onStatus = { testMessages[kind] = it },
            onFinished = { result ->
                testingKind = null
                testMessages[kind] = result
                downloadGuard.requestFinished()
            }
        )
    }

    fun stopTest() {
        val kind = testingKind
        tester.cancel()
        downloadGuard.release()
        testingKind = null
        if (kind != null) testMessages[kind] = "Test stopped."
    }

    fun save() {
        pageMessage = runCatching { store.save(phrases) }.fold(
            onSuccess = {
                savedPhrases = phrases
                unreadable = false
                PageMessage("Phrases saved. Tap Voice on the weather cover to use them.", isError = false)
            },
            onFailure = { PageMessage("Couldn't save your phrases. Please try again.", isError = true) }
        )
        // Asked for here, never on the weather cover.
        if (pageMessage?.isError == false && !hasMicrophone()) requestMicrophone()
    }

    fun clear() {
        // Keeps the alert phrase from Emergency setup, unless the file can't be read at all.
        val kept = VoicePhrases(duress = runCatching { store.load() }.getOrNull()?.duress.orEmpty())
        runCatching { if (kept.usable().isEmpty()) store.clear() else store.save(kept) }.fold(
            onSuccess = {
                phrases = kept
                savedPhrases = kept
                unreadable = false
                testMessages.clear()
                pageMessage = PageMessage("Unlock and cancel phrases cleared.", isError = false)
            },
            onFailure = { pageMessage = PageMessage("Couldn't clear your saved phrases.", isError = true) }
        )
    }

    val controlsEnabled = !testing && !requestingPermission && !waitingForDownloadPrompt

    VoiceSafetyContent(
        modifier = Modifier.trackPrivacyInteraction(),
        phrases = phrases,
        savedPhrases = savedPhrases,
        unreadable = unreadable,
        coverIsGame = coverIsGame,
        pageMessage = pageMessage ?: if (unreadable) PageMessage(UNREADABLE_MESSAGE, isError = true) else null,
        testMessages = testMessages,
        testingKind = testingKind,
        controlsEnabled = controlsEnabled,
        sessionStatus = sessionStatus,
        showSession = sessionEventId != null || sessionBusy,
        sessionBusy = sessionBusy,
        clearEnabled = controlsEnabled && sessionEventId == null && !sessionBusy,
        onBack = {
            tester.cancel()
            downloadGuard.release()
            onBack()
        },
        onPhraseChange = { kind, value ->
            if (value.length <= VOICE_PHRASE_MAX) {
                phrases = when (kind) {
                    VoicePhraseKind.ACCESS -> phrases.copy(access = value)
                    VoicePhraseKind.DURESS -> phrases
                    VoicePhraseKind.CANCEL -> phrases.copy(cancel = value)
                }
            }
        },
        onTest = { test(it) },
        onStopTest = { stopTest() },
        onSave = {
            val error = phrases.validationError()
            when {
                error != null -> pageMessage = PageMessage(error, isError = true)
                unreadable -> showSaveConfirm = true
                else -> save()
            }
        },
        onCancelSession = onCancelSession,
        onClear = { showClearConfirm = true }
    )

    if (showClearConfirm) {
        ClearConfirmDialog(
            unreadable = unreadable,
            onClear = {
                showClearConfirm = false
                clear()
            },
            onCancel = { showClearConfirm = false }
        )
    }

    if (showSaveConfirm) {
        SaveOverUnreadableDialog(
            onSave = {
                showSaveConfirm = false
                save()
            },
            onCancel = { showSaveConfirm = false }
        )
    }
}

// ---------------------------------------------------------
// LAYOUT (no store, tester or view model, so previews can draw it)
// ---------------------------------------------------------

private fun phraseState(current: String, saved: String): PhraseState = when {
    current != saved -> PhraseState.UNSAVED
    current.isBlank() -> PhraseState.NOT_SET
    else -> PhraseState.SAVED
}

@Composable
private fun VoiceSafetyContent(
    phrases: VoicePhrases,
    savedPhrases: VoicePhrases,
    unreadable: Boolean,
    coverIsGame: Boolean,
    pageMessage: PageMessage?,
    testMessages: Map<VoicePhraseKind, String>,
    testingKind: VoicePhraseKind?,
    controlsEnabled: Boolean,
    sessionStatus: String,
    showSession: Boolean,
    sessionBusy: Boolean,
    clearEnabled: Boolean,
    onBack: () -> Unit,
    onPhraseChange: (VoicePhraseKind, String) -> Unit,
    onTest: (VoicePhraseKind) -> Unit,
    onStopTest: () -> Unit,
    onSave: () -> Unit,
    onCancelSession: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val states = listOf(VoicePhraseKind.ACCESS, VoicePhraseKind.CANCEL).associateWith {
        phraseState(phrases.phrase(it), savedPhrases.phrase(it))
    }

    AmicaScreen(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)
    ) {
        AmicaTopBar(
            title = "Voice safety",
            subtitle = "Say a phrase on the weather cover to unlock Amica or cancel an alert.",
            onBack = onBack
        )

        Spacer(Modifier.height(4.dp))

        if (coverIsGame) {
            VoiceInfoBox(
                "Your cover app is the game, so voice won't work. Switch to Weather in Settings to use it.",
                warning = true
            )
        } else {
            VoiceInfoBox("Voice only works when your cover app is Weather. Testing here never sends anything.")
        }

        pageMessage?.let {
            VoiceMessageBox(it.text, if (it.isError) MessageTone.ERROR else MessageTone.SUCCESS)
        }

        // What each phrase does.
        VoiceCard(outline = AmicaMutedInk.copy(alpha = 0.5f)) {
            VoiceCardTitle("Your three phrases")
            PhraseExplainer("Unlock", "opens your private code screen. It never skips the code.")
            PhraseExplainer("Cancel", "stops a hidden alert. Anyone who knows it can cancel one.")
            PhraseExplainer("Alert", "sends a hidden alert. You set it in Emergency setup.")
            Text(
                "Android may show its microphone indicator or play a sound. A phrase isn't proof of who's speaking.",
                style = AmicaText.Caption
            )
        }

        PhraseCard(
            kind = VoicePhraseKind.ACCESS,
            title = "Unlock phrase",
            hint = "Avoid everyday words people might say to a weather app.",
            value = phrases.access,
            state = states.getValue(VoicePhraseKind.ACCESS),
            message = testMessages[VoicePhraseKind.ACCESS],
            testingKind = testingKind,
            controlsEnabled = controlsEnabled,
            onValueChange = { onPhraseChange(VoicePhraseKind.ACCESS, it) },
            onTest = { onTest(VoicePhraseKind.ACCESS) },
            onStopTest = onStopTest
        )

        PhraseCard(
            kind = VoicePhraseKind.CANCEL,
            title = "Cancel phrase",
            hint = "Stops a hidden alert that is counting down or already sent.",
            value = phrases.cancel,
            state = states.getValue(VoicePhraseKind.CANCEL),
            message = testMessages[VoicePhraseKind.CANCEL],
            testingKind = testingKind,
            controlsEnabled = controlsEnabled,
            onValueChange = { onPhraseChange(VoicePhraseKind.CANCEL, it) },
            onTest = { onTest(VoicePhraseKind.CANCEL) },
            onStopTest = onStopTest
        )

        AmicaPrimaryButton(
            text = "Save phrases",
            onClick = onSave,
            enabled = controlsEnabled,
            modifier = Modifier.fillMaxWidth()
        )

        if (states.values.any { it == PhraseState.UNSAVED }) {
            Text(
                "You have unsaved changes.",
                style = AmicaText.Caption,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Only a live session started by an earlier version.
        if (showSession) {
            VoiceCard(outline = AmicaBurntOrange) {
                VoiceCardTitle("Earlier voice alert")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (sessionBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = AmicaTeal,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(sessionStatus, style = AmicaText.Body)
                }
                VoiceOutlinedButton(
                    text = "Cancel session",
                    onClick = onCancelSession,
                    enabled = controlsEnabled,
                    color = AmicaBurntOrange
                )
            }
        }

        AmicaTextButton(
            onClick = onClear,
            enabled = clearEnabled,
            contentColor = AmicaBurntOrange,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) { Text("Clear unlock and cancel phrases") }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PhraseExplainer(name: String, rest: String) {
    Text(
        text = buildAnnotatedString {
            pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = AmicaTeal))
            append(name)
            pop()
            append(" ")
            append(rest)
        },
        style = AmicaText.Body
    )
}

@Composable
private fun PhraseCard(
    kind: VoicePhraseKind,
    title: String,
    hint: String,
    value: String,
    state: PhraseState,
    message: String?,
    testingKind: VoicePhraseKind?,
    controlsEnabled: Boolean,
    onValueChange: (String) -> Unit,
    onTest: () -> Unit,
    onStopTest: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    val testingThis = testingKind == kind
    val name = title.lowercase()

    VoiceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VoiceCardTitle(title, Modifier.weight(1f))
            PhraseStateChip(state)
        }

        Text(hint, style = AmicaText.Caption)

        AmicaTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = controlsEnabled,
            label = title,
            singleLine = true,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailing = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        imageVector = if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (visible) "Hide $name" else "Show $name",
                        tint = AmicaMutedInk
                    )
                }
            }
        )

        if (testingThis) {
            VoiceOutlinedButton(text = "Stop test", onClick = onStopTest, color = AmicaBurntOrange)
        } else {
            VoiceOutlinedButton(text = "Test", onClick = onTest, enabled = controlsEnabled)
        }

        message?.let {
            VoiceMessageBox(
                text = friendlyTestMessage(it),
                tone = testMessageTone(it, inProgress = testingThis)
            )
        }
    }
}

// ---------------------------------------------------------
// CONFIRMATIONS (AmicaDialog applies trackPrivacyInteraction() and PrivacyDialogFocus())
// ---------------------------------------------------------

@Composable
private fun ClearConfirmDialog(unreadable: Boolean, onClear: () -> Unit, onCancel: () -> Unit) {
    AmicaDialog(
        title = "Clear your unlock and cancel phrases?",
        onDismissRequest = onCancel,
        confirmButton = {
            AmicaTextButton(onClick = onClear, contentColor = AmicaBurntOrange) { Text("Clear") }
        },
        dismissButton = {
            AmicaTextButton(onClick = onCancel, contentColor = AmicaMutedInk) { Text("Cancel") }
        }
    ) {
        Text(
            if (unreadable) {
                "Your saved phrases couldn't be read, so clearing will also remove your alert phrase " +
                    "from Emergency setup. You'll need to set it again there."
            } else {
                "Your alert phrase in Emergency setup stays."
            },
            style = AmicaText.Body
        )
    }
}

@Composable
private fun SaveOverUnreadableDialog(onSave: () -> Unit, onCancel: () -> Unit) {
    AmicaDialog(
        title = "Save your phrases?",
        onDismissRequest = onCancel,
        confirmButton = {
            AmicaTextButton(onClick = onSave, contentColor = AmicaBurntOrange) { Text("Save anyway") }
        },
        dismissButton = {
            AmicaTextButton(onClick = onCancel, contentColor = AmicaMutedInk) { Text("Cancel") }
        }
    ) {
        Text(
            "Saving now will also remove your alert phrase from Emergency setup. Set it again there afterwards.",
            style = AmicaText.Body
        )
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

// ---------------------------------------------------------
// PREVIEWS (fake state only: no store, tester, microphone or view model)
// ---------------------------------------------------------

private val SavedPreview = VoicePhrases(
    access = "silver kettle morning",
    duress = "orange lantern harbour",
    cancel = "quiet maple river"
)

@Composable
private fun Preview(
    phrases: VoicePhrases = SavedPreview,
    saved: VoicePhrases = SavedPreview,
    unreadable: Boolean = false,
    coverIsGame: Boolean = false,
    pageMessage: PageMessage? = null,
    testMessages: Map<VoicePhraseKind, String> = emptyMap(),
    testingKind: VoicePhraseKind? = null,
    showSession: Boolean = false,
    sessionStatus: String = "No voice-triggered session in this app session."
) {
    AndroidAppTheme {
        VoiceSafetyContent(
            phrases = phrases,
            savedPhrases = saved,
            unreadable = unreadable,
            coverIsGame = coverIsGame,
            pageMessage = pageMessage,
            testMessages = testMessages,
            testingKind = testingKind,
            controlsEnabled = testingKind == null,
            sessionStatus = sessionStatus,
            showSession = showSession,
            sessionBusy = false,
            clearEnabled = testingKind == null && !showSession,
            onBack = {},
            onPhraseChange = { _, _ -> },
            onTest = {},
            onStopTest = {},
            onSave = {},
            onCancelSession = {},
            onClear = {}
        )
    }
}

@Preview(name = "01 Voice · saved", showBackground = true, widthDp = 412, heightDp = 1400)
@Composable
private fun SavedPreviewScreen() = Preview(
    pageMessage = PageMessage("Phrases saved. Tap Voice on the weather cover to use them.", isError = false)
)

@Preview(name = "02 Voice · not set", showBackground = true, widthDp = 412, heightDp = 1400)
@Composable
private fun NotSetPreview() = Preview(phrases = VoicePhrases(), saved = VoicePhrases())

@Preview(name = "03 Voice · unsaved changes", showBackground = true, widthDp = 412, heightDp = 1400)
@Composable
private fun UnsavedPreview() = Preview(phrases = SavedPreview.copy(cancel = "quiet maple stream"))

@Preview(name = "04 Voice · testing (listening)", showBackground = true, widthDp = 412, heightDp = 1400)
@Composable
private fun ListeningPreview() = Preview(
    testingKind = VoicePhraseKind.ACCESS,
    testMessages = mapOf(VoicePhraseKind.ACCESS to "Listening—say your phrase now.")
)

@Preview(name = "05 Voice · match", showBackground = true, widthDp = 412, heightDp = 1400)
@Composable
private fun MatchPreview() = Preview(testMessages = mapOf(VoicePhraseKind.ACCESS to TESTER_MATCH))

@Preview(name = "06 Voice · no match", showBackground = true, widthDp = 412, heightDp = 1400)
@Composable
private fun NoMatchPreview() = Preview(
    testMessages = mapOf(VoicePhraseKind.CANCEL to "Phrase did not match. Try again in a quiet place.")
)

@Preview(name = "07 Voice · timeout", showBackground = true, widthDp = 412, heightDp = 1400)
@Composable
private fun TimeoutPreview() = Preview(
    testMessages = mapOf(VoicePhraseKind.ACCESS to "Test timed out. Tap Test to try again.")
)

@Preview(name = "08 Voice · unreadable file", showBackground = true, widthDp = 412, heightDp = 1400)
@Composable
private fun UnreadablePreview() = Preview(
    phrases = VoicePhrases(),
    saved = VoicePhrases(),
    unreadable = true,
    pageMessage = PageMessage(UNREADABLE_MESSAGE, isError = true)
)

@Preview(name = "09 Voice · game cover warning", showBackground = true, widthDp = 412, heightDp = 1400)
@Composable
private fun GameCoverPreview() = Preview(coverIsGame = true)

@Preview(name = "10 Voice · earlier voice alert", showBackground = true, widthDp = 412, heightDp = 1600)
@Composable
private fun EarlierAlertPreview() = Preview(
    showSession = true,
    sessionStatus = "Previous voice session restored."
)

@Preview(name = "11 Confirm · clear", showBackground = true, widthDp = 412, heightDp = 400)
@Composable
private fun ClearConfirmPreview() {
    AndroidAppTheme { ClearConfirmDialog(unreadable = false, onClear = {}, onCancel = {}) }
}

@Preview(name = "12 Confirm · clear, unreadable file", showBackground = true, widthDp = 412, heightDp = 450)
@Composable
private fun ClearUnreadablePreview() {
    AndroidAppTheme { ClearConfirmDialog(unreadable = true, onClear = {}, onCancel = {}) }
}

@Preview(name = "13 Confirm · save over unreadable file", showBackground = true, widthDp = 412, heightDp = 450)
@Composable
private fun SaveUnreadablePreview() {
    AndroidAppTheme { SaveOverUnreadableDialog(onSave = {}, onCancel = {}) }
}
