package com.example.androidapp.pages.messagingpage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.androidapp.data.ChatConversation
import com.example.androidapp.data.contactType

/**
 * Everyone this account can message: one entry per accepted support link,
 * including archived and deleted chats. Picking one opens that conversation.
 */
@Composable
fun NewConversationScreen(
    contacts: List<ChatConversation>,
    onBack: () -> Unit,
    onContactSelected: (ChatConversation) -> Unit
) {
    var searchText by remember { mutableStateOf("") }
    val filtered = contacts
        .filter { it.otherName.contains(searchText.trim(), ignoreCase = true) }
        .sortedBy { it.otherName.lowercase() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Amica.Background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TextButton(onClick = onBack) {
                Text("← Back", color = Amica.Teal, fontWeight = FontWeight.SemiBold)
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "New conversation",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Amica.Teal
                )
                Text(
                    "You can message accounts you're connected with through support pairing.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Amica.TextSoft
                )
            }

            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = { Text("Search contacts", color = Amica.TextSoft) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = Amica.Orange)
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Amica.Card,
                    unfocusedContainerColor = Amica.Card,
                    focusedBorderColor = Amica.Orange,
                    unfocusedBorderColor = Amica.Orange.copy(alpha = 0.6f),
                    focusedTextColor = Amica.TextMain,
                    unfocusedTextColor = Amica.TextMain,
                    cursorColor = Amica.Orange
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (filtered.isEmpty()) {
                if (contacts.isEmpty()) {
                    InfoCard(
                        title = "No contacts yet",
                        body = "Complete support pairing and approve the request first."
                    )
                } else {
                    InfoCard(
                        title = "No contacts found",
                        body = "Try a different name."
                    )
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { contact ->
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Amica.Card),
                        border = BorderStroke(1.dp, Amica.CardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onContactSelected(contact) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ContactAvatar(contact.otherName)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                contact.otherName,
                                fontWeight = FontWeight.Bold,
                                color = Amica.TextMain,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            AccountBadge(contact.contactType())
                        }
                    }
                }
            }
        }
    }
}