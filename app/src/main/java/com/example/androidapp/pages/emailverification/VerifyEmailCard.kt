package com.example.androidapp.pages.emailverification

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.androidapp.data.AuthRepository
import com.example.androidapp.data.EmailVerificationLogic
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import com.example.androidapp.ui.components.AmicaTheme
import com.example.androidapp.ui.theme.AndroidAppTheme

// Last send per account for this app process, so leaving and reopening a
// screen doesn't reset the cooldown.
private object VerificationSendTracker {
    val lastSentAt = mutableMapOf<String, Long>()
}

/**
 * "Verify your email" card. Built from Material components on purpose: inside an
 * AmicaScreen it takes the Amica style, and on the emergency setup screen it
 * keeps that screen's own look.
 * Shows while the signed-in user's email isn't
 * verified, or while [forceShow] is true (the link function still saw an
 * unverified token). [onVerified] runs once the refreshed token is verified.
 */
@Composable
fun VerifyEmailCard(
    modifier: Modifier = Modifier,
    forceShow: Boolean = false,
    onVerified: () -> Unit = {}
) {
    if (LocalInspectionMode.current) return
    val auth = remember { FirebaseAuth.getInstance() }
    val repository = remember { AuthRepository(auth) }

    var uid by remember { mutableStateOf(auth.currentUser?.uid) }
    var verified by remember { mutableStateOf(repository.isEmailVerified) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener {
            uid = it.currentUser?.uid
            verified = it.currentUser?.isEmailVerified == true
            busy = false
            message = null
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val account = uid ?: return
    if (verified && !forceShow) return

    val secondsLeft = EmailVerificationLogic.cooldownSecondsLeft(
        VerificationSendTracker.lastSentAt[account], now
    )
    LaunchedEffect(secondsLeft > 0) {
        while (EmailVerificationLogic.cooldownSecondsLeft(
                VerificationSendTracker.lastSentAt[account], System.currentTimeMillis()) > 0) {
            delay(1_000)
            now = System.currentTimeMillis()
        }
        now = System.currentTimeMillis()
    }

    VerifyEmailCardContent(
        modifier = modifier,
        email = auth.currentUser?.email,
        cooldownSeconds = secondsLeft,
        busy = busy,
        message = message,
        isError = isError,
        onSend = {
            busy = true
            message = null
            repository.sendVerificationEmail { result ->
                if (auth.currentUser?.uid != account) return@sendVerificationEmail
                busy = false
                result.onSuccess {
                    VerificationSendTracker.lastSentAt[account] = System.currentTimeMillis()
                    now = System.currentTimeMillis()
                    isError = false
                    message = EmailVerificationLogic.sentMessage(auth.currentUser?.email)
                }.onFailure {
                    val failure = EmailVerificationLogic.kindOf(it)
                    if (failure == EmailVerificationLogic.Failure.TOO_MANY_REQUESTS) {
                        // Firebase is throttling too: hold the button for a full cooldown.
                        VerificationSendTracker.lastSentAt[account] = System.currentTimeMillis()
                        now = System.currentTimeMillis()
                    }
                    isError = true
                    message = EmailVerificationLogic.sendErrorMessage(failure)
                }
            }
        },
        onCheck = {
            busy = true
            message = null
            repository.refreshEmailVerification { result ->
                if (auth.currentUser?.uid != account) return@refreshEmailVerification
                busy = false
                result.onSuccess { isVerified ->
                    isError = !isVerified
                    message = EmailVerificationLogic.checkResultMessage(isVerified)
                    verified = isVerified
                    if (isVerified) onVerified()
                }.onFailure {
                    isError = true
                    message = EmailVerificationLogic.checkErrorMessage(EmailVerificationLogic.kindOf(it))
                }
            }
        }
    )
}

@Composable
fun VerifyEmailCardContent(
    email: String?,
    cooldownSeconds: Int,
    busy: Boolean,
    message: String?,
    isError: Boolean,
    onSend: () -> Unit,
    onCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Verify your email", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Verify your email to link trusted contacts." +
                        (email?.takeIf { it.isNotBlank() }?.let { " We'll send a link to $it." } ?: ""),
                style = MaterialTheme.typography.bodyMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onSend,
                    enabled = !busy && cooldownSeconds == 0,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (cooldownSeconds > 0) "Send again in ${cooldownSeconds}s" else "Send verification email")
                }
                OutlinedButton(
                    onClick = onCheck,
                    enabled = !busy,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("I've verified")
                }
            }
            message?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Verify email: ready")
@Composable
private fun VerifyEmailCardPreview() {
    AndroidAppTheme {
        AmicaTheme {
            VerifyEmailCardContent(
                email = "sam@example.com", cooldownSeconds = 0, busy = false,
                message = null, isError = false, onSend = {}, onCheck = {}
            )
        }
    }
}

@Preview(showBackground = true, name = "Verify email: sent, cooling down")
@Composable
private fun VerifyEmailCardSentPreview() {
    AndroidAppTheme {
        AmicaTheme {
            VerifyEmailCardContent(
                email = "sam@example.com", cooldownSeconds = 42, busy = false,
                message = EmailVerificationLogic.sentMessage("sam@example.com"),
                isError = false, onSend = {}, onCheck = {}
            )
        }
    }
}

@Preview(showBackground = true, name = "Verify email: too many requests")
@Composable
private fun VerifyEmailCardErrorPreview() {
    AndroidAppTheme {
        AmicaTheme {
            VerifyEmailCardContent(
                email = "sam@example.com", cooldownSeconds = 60, busy = false,
                message = "Too many requests. Wait a few minutes before sending another email.",
                isError = true, onSend = {}, onCheck = {}
            )
        }
    }
}
