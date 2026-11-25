package com.example.androidapp.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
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
    AlertDialog(
        modifier = modifier.trackPrivacyInteraction(),
        onDismissRequest = onDismissRequest,
        shape = AmicaShapes.Dialog,
        containerColor = AmicaCream,
        titleContentColor = AmicaTeal,
        textContentColor = AmicaInk,
        title = {
            PrivacyDialogFocus()
            Text(title, style = AmicaText.DialogTitle)
        },
        text = content,
        confirmButton = confirmButton,
        dismissButton = dismissButton
    )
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
