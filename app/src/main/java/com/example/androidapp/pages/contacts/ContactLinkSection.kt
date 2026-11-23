package com.example.androidapp.pages.contacts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.androidapp.data.CONTACT_LINK_EXPLANATION

/** Link status for one trusted contact, shared by Contacts and Emergency setup. */
@Composable
fun ContactLinkSection(
    linked: Boolean,
    enabled: Boolean,
    onLink: () -> Unit,
    onUnlink: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = if (linked) "Linked app account" else "Not linked",
            style = MaterialTheme.typography.bodyMedium
        )
        if (!linked) {
            Text(
                text = CONTACT_LINK_EXPLANATION,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedButton(
            onClick = if (linked) onUnlink else onLink,
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text(if (linked) "Unlink" else "Link app account")
        }
    }
}
