package com.example.androidapp.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.DialogProperties
import com.example.androidapp.security.PrivacyDialogFocus
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.ui.theme.AmicaCream
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme

/**
 * Amica alert dialog. Registers its window with the privacy focus guard and
 * the inactivity timer, so opening it never counts as leaving the app.
 */
@Composable
fun AmicaDialog(
    title: String,
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    content: (@Composable () -> Unit)? = null
) {
    AmicaAlertDialog(
        modifier = modifier.trackPrivacyInteraction(),
        onDismissRequest = onDismissRequest,
        title = {
            PrivacyDialogFocus()
            Text(title)
        },
        text = content,
        confirmButton = confirmButton,
        dismissButton = dismissButton
    )
}

/**
 * Slot version for dialogs that already carry their own privacy hooks. It only
 * changes how the dialog looks.
 */
@Composable
fun AmicaAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties()
) {
    AmicaTheme {
        AlertDialog(
            modifier = modifier,
            onDismissRequest = onDismissRequest,
            shape = AmicaShapes.Dialog,
            containerColor = AmicaCream,
            titleContentColor = AmicaTeal,
            textContentColor = AmicaInk,
            icon = icon,
            title = title,
            text = text,
            confirmButton = confirmButton,
            dismissButton = dismissButton,
            properties = properties
        )
    }
}

@Preview
@Composable
private fun AmicaDialogPreview() {
    AndroidAppTheme {
        AmicaDialog(
            title = "Discard changes?",
            onDismissRequest = {},
            confirmButton = { AmicaTextButton("Discard", onClick = {}) },
            dismissButton = { AmicaTextButton("Keep editing", onClick = {}) }
        ) {
            Text("Your unsaved changes will be lost.", style = AmicaText.Body)
        }
    }
}
