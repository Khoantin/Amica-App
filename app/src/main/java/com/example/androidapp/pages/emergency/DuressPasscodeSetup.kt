package com.example.androidapp.pages.emergency

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import com.example.androidapp.ui.components.AmicaCard
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaSwitchRow
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaAlertDialog
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.androidapp.pages.weather.NumberPad
import com.example.androidapp.pages.weather.PASSCODE_LENGTH
import com.example.androidapp.pages.weather.PasscodeDots
import com.example.androidapp.repository.LocalPasswordRepository
import com.example.androidapp.repository.SettingsRepository
import com.example.androidapp.security.PrivacyDialogFocus
import com.example.androidapp.security.trackPrivacyInteraction
import kotlinx.coroutines.launch

/**
 * Emergency setup: the duress passcode. Off by default. Stored on this phone
 * only, hashed like the real passcode. Turning it on, changing it and turning
 * it off all need the real passcode.
 */
@Composable
fun DuressPasscodeCard(readyContactCount: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val real = remember(context) { LocalPasswordRepository(context) }
    val duress = remember(context) { LocalPasswordRepository.duress(context) }
    val usable = remember(context) { SettingsRepository(context).asksForPasscodeOnOpen() }
    var enabled by remember { mutableStateOf<Boolean?>(null) }
    var editing by remember { mutableStateOf<DuressEdit?>(null) }
    var practicing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { enabled = duress.hasPassword() }

    DuressPasscodeContent(
        enabled = enabled == true,
        loading = enabled == null,
        usable = usable,
        readyContactCount = readyContactCount,
        practicing = practicing,
        onEnabledChange = { editing = if (it) DuressEdit.SET else DuressEdit.TURN_OFF },
        onChange = { editing = DuressEdit.SET },
        onPractice = { practicing = !practicing },
        practice = {
            DuressPractice(readyContactCount) { entry -> DuressLogic.check(entry, real, duress) }
        }
    )

    editing?.let { edit ->
        DuressCodeDialog(
            edit = edit,
            onDismiss = { editing = null },
            onSubmit = { realCode, newCode, done ->
                scope.launch {
                    when {
                        !real.verifyPassword(realCode) -> done("That isn't your passcode.")
                        edit == DuressEdit.TURN_OFF -> {
                            duress.clearPassword()
                            enabled = false
                            practicing = false
                            editing = null
                        }
                        !DuressLogic.differsEnough(realCode, newCode) ->
                            done("Choose a code that differs from your passcode in at least 2 digits.")
                        else -> {
                            duress.savePassword(newCode)
                            enabled = true
                            editing = null
                        }
                    }
                }
            }
        )
    }
}

private enum class DuressEdit { SET, TURN_OFF }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DuressPasscodeContent(
    enabled: Boolean,
    loading: Boolean = false,
    usable: Boolean,
    readyContactCount: Int,
    practicing: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onChange: () -> Unit,
    onPractice: () -> Unit,
    practice: @Composable () -> Unit
) {
    AmicaCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AmicaIconBlock(Icons.Outlined.Lock)
                Column(Modifier.weight(1f)) {
                    Text("Duress passcode", style = AmicaText.CardTitle, modifier = Modifier.semantics { heading() })
                    Text(
                        when {
                            loading -> "Checking this phone…"
                            enabled && !usable -> "Configured · unlock mode unavailable"
                            enabled -> "Configured on this phone"
                            !usable -> "Unavailable until passcode unlock is enabled"
                            else -> "Not configured"
                        }, style = AmicaText.Caption
                    )
                }
            }
            // Can always be turned off; turned on only where it can be typed.
            AmicaSwitchRow(
                title = "Enable duress passcode",
                checked = enabled,
                enabled = !loading && (enabled || usable),
                onCheckedChange = onEnabledChange
            )
            Text(
                text = "If someone makes you unlock this app, enter your duress code instead of your passcode. The app " +
                        "opens normally, and your emergency contacts are alerted silently, in the app and by text, " +
                        "with your location if the app already has location permission. Their alert says you used a " +
                        "duress code and may not be alone.",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Until the app is locked again, the alert and anything sent after it are hidden here. Cancel " +
                        "and \"I'm okay\" only look as if they worked. On a check-in timer, \"I'm safe\" and adding time " +
                        "send the timer's alert instead. Unlock with your real passcode to see what was sent.",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Texts appear in your Messages app's sent history, which this app can't hide. Unlocking with " +
                        "the duress code again within 30 minutes doesn't send another alert.",
                style = MaterialTheme.typography.bodySmall
            )
            if (!usable) {
                Text(
                    text = "Turn on Disguise or Extreme Privacy first. Without them the app opens without asking for a " +
                            "passcode, so there's nowhere to type the duress code. Turning both off also turns this off.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (enabled && readyContactCount == 0) {
                Text(
                    text = "This won't alert anyone yet: save at least one contact with in-app alerts or SMS turned on.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (enabled) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onPractice, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(if (practicing) "End practice" else "Practice")
                    }
                    OutlinedButton(onClick = onChange, modifier = Modifier.heightIn(min = 48.dp)) { Text("Change code") }
                }
                if (practicing) {
                    Text("PRACTICE ONLY · No alert will be sent", style = AmicaText.Label)
                    practice()
                }
            }
        }
    }
}

/** Asks for the real passcode, then the new duress code twice (or only the passcode, to turn it off). */
@Composable
private fun DuressCodeDialog(edit: DuressEdit, onDismiss: () -> Unit, onSubmit: (String, String, (String) -> Unit) -> Unit) {
    var realCode by remember { mutableStateOf("") }
    var newCode by remember { mutableStateOf("") }
    var confirmCode by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }

    @Composable
    fun CodeField(label: String, value: String, onValue: (String) -> Unit) = AmicaTextField(
        value = value,
        onValueChange = { typed -> onValue(typed.filter { it.isDigit() }.take(PASSCODE_LENGTH)); error = null },
        label = label,
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth()
    )

    AmicaAlertDialog(
        modifier = Modifier.trackPrivacyInteraction(),
        onDismissRequest = onDismiss,
        title = { Text(if (edit == DuressEdit.TURN_OFF) "Turn off duress passcode" else "Set duress passcode") },
        text = {
            PrivacyDialogFocus()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Enter your normal passcode to verify this change.", style = AmicaText.CardBody)
                CodeField("Your passcode", realCode) { realCode = it }
                if (edit == DuressEdit.SET) {
                    CodeField("Duress code ($PASSCODE_LENGTH digits)", newCode) { newCode = it }
                    CodeField("Duress code again", confirmCode) { confirmCode = it }
                    Text(
                        "It must differ from your passcode in at least 2 digits, so a typo can't send an alert.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !checking, onClick = {
                error = when {
                    realCode.length != PASSCODE_LENGTH -> "Enter your $PASSCODE_LENGTH-digit passcode."
                    edit == DuressEdit.SET && newCode.length != PASSCODE_LENGTH -> "The duress code must be $PASSCODE_LENGTH digits."
                    edit == DuressEdit.SET && newCode != confirmCode -> "The duress codes don't match."
                    else -> null
                }
                if (error == null) {
                    checking = true
                    onSubmit(realCode, newCode) { message ->
                        error = message
                        checking = false
                    }
                }
            }) { Text(if (edit == DuressEdit.TURN_OFF) "Turn off" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** The real keypad and the real check of both codes, with no way to reach the sending code. */
@Composable
private fun DuressPractice(readyContactCount: Int, check: suspend (String) -> UnlockResult) {
    val scope = rememberCoroutineScope()
    var entry by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("Type a code and press the arrow. Nothing will be sent.") }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PasscodeDots(enteredDigits = entry.length)
        Text(result, style = MaterialTheme.typography.bodySmall)
        NumberPad(
            onNumberClick = { if (entry.length < PASSCODE_LENGTH) entry += it },
            onBackspaceClick = { entry = entry.dropLast(1) },
            onConfirmClick = {
                val typed = entry
                entry = ""
                scope.launch { result = practiceResult(check(typed), readyContactCount) }
            }
        )
    }
}

/** What Practice says about a typed code. */
internal fun practiceResult(result: UnlockResult, readyContactCount: Int): String = when (result) {
    UnlockResult.REAL -> "That's your normal passcode. The app would open as usual."
    UnlockResult.DURESS -> "That's your duress code. The app would open as usual and alert " +
            "$readyContactCount contact${if (readyContactCount == 1) "" else "s"}. Practice only: nothing was sent."
    UnlockResult.WRONG -> "That's neither code. The app would stay locked."
}

@Preview(showBackground = true)
@Composable
private fun DuressPasscodePreview() {
    DuressPasscodeContent(enabled = true, usable = true, readyContactCount = 2, practicing = false,
        onEnabledChange = {}, onChange = {}, onPractice = {}, practice = {})
}
