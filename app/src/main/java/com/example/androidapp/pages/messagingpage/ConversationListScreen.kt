package com.example.androidapp.pages.messagingpage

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import com.example.androidapp.data.ContactType
import com.example.androidapp.data.contactType
import com.example.androidapp.data.filterInbox
import com.example.androidapp.data.formatMessageTime
import com.example.androidapp.data.formatUnread

@Composable
fun ConversationListScreen(
    state: InboxUiState,
    onConversationClick: (ChatConversation) -> Unit,
    onNewConversationClick: () -> Unit,
    onBackClick: () -> Unit,
    onArchive: (ChatConversation) -> Unit,
    onUnarchive: (ChatConversation) -> Unit,
    onDelete: (ChatConversation) -> Unit,
    onDismissActionError: () -> Unit,
    showArchived: Boolean,
    onTabChange: (Boolean) -> Unit,
    typeFilter: ContactType?,
    onFilterChange: (ContactType?) -> Unit
) {
    var searchText by remember { mutableStateOf("") }

    val filtered = filterInbox(
        state.conversations, state.prefs, showArchived, typeFilter, searchText
    )
    // Filters only make sense when this account talks to both kinds of account.
    val hasBothTypes = state.conversations.map { it.contactType() }.distinct().size > 1

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBackClick) { Text("Back") }

        Text(
            "Messages",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        if (state.isOffline) OfflineBanner()

        state.actionError?.let { error ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismissActionError) { Text("Dismiss") }
            }
        }

        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            placeholder = { Text("Search conversations") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (hasBothTypes) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = typeFilter == null,
                    onClick = { onFilterChange(null) },
                    label = { Text("All") }
                )
                FilterChip(
                    selected = typeFilter == ContactType.SUPPORT,
                    onClick = { onFilterChange(ContactType.SUPPORT) },
                    label = { Text("Support") }
                )
                FilterChip(
                    selected = typeFilter == ContactType.USER,
                    onClick = { onFilterChange(ContactType.USER) },
                    label = { Text("Users") }
                )
            }
        }

        Button(
            onClick = onNewConversationClick,
            enabled = !state.isLoading && state.errorMessage == null,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) { Text("+ New Conversation") }

        PrimaryTabRow(selectedTabIndex = if (showArchived) 1 else 0) {
            Tab(
                selected = !showArchived,
                onClick = { onTabChange(false) },
                text = { Text("Chats") }
            )
            Tab(
                selected = showArchived,
                onClick = { onTabChange(true) },
                text = { Text("Archived") }
            )
        }

        when {
            state.isLoading -> Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            state.errorMessage != null -> Text(
                state.errorMessage,
                color = MaterialTheme.colorScheme.error
            )

            state.conversations.isEmpty() -> Text(
                "No approved connections yet. Complete support pairing " +
                        "and approve the request to start messaging."
            )

            filtered.isEmpty() -> Text(
                when {
                    searchText.isNotBlank() || typeFilter != null -> "No matching conversations"
                    showArchived -> "No archived conversations"
                    else -> "No conversations yet. Tap New Conversation to start one."
                },
                style = MaterialTheme.typography.bodyMedium
            )

            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { conversation ->
                    ConversationRow(
                        conversation = conversation,
                        isArchived = state.prefs[conversation.id]?.archived == true,
                        onClick = { onConversationClick(conversation) },
                        onArchiveToggle = {
                            if (state.prefs[conversation.id]?.archived == true) {
                                onUnarchive(conversation)
                            } else {
                                onArchive(conversation)
                            }
                        },
                        onDelete = { onDelete(conversation) }
                    )
                }
            }
        }
    }
}

@Composable
fun AccountBadge(type: ContactType) {
    val isSupport = type == ContactType.SUPPORT
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isSupport) MaterialTheme.colorScheme.tertiaryContainer
        else MaterialTheme.colorScheme.secondaryContainer
    ) {
        Text(
            text = if (isSupport) "Support" else "User",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun ContactAvatar(name: String) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.firstOrNull()?.uppercase() ?: "?",
            color = MaterialTheme.colorScheme.onPrimary
        )
    }
}

@Composable
fun ConversationRow(
    conversation: ChatConversation,
    isArchived: Boolean,
    onClick: () -> Unit,
    onArchiveToggle: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ContactAvatar(conversation.otherName)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        conversation.otherName,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    AccountBadge(conversation.contactType())
                }
                Text(
                    conversation.lastMessage.ifBlank { "Start a conversation" },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (conversation.unreadCount > 0) {
                    Text(
                        "${formatUnread(conversation.unreadCount)} unread",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            conversation.lastMessageAtMillis?.let {
                Text(formatMessageTime(it), style = MaterialTheme.typography.labelSmall)
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More options")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(if (isArchived) "Unarchive" else "Archive") },
                        onClick = { menuOpen = false; onArchiveToggle() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete conversation") },
                        onClick = { menuOpen = false; confirmDelete = true }
                    )
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete conversation?") },
            text = {
                Text(
                    "This removes the messages so far from this account. " +
                            "${conversation.otherName} keeps their copy. The chat comes " +
                            "back if a new message is sent. You can archive it instead " +
                            "if you just want it out of the way."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun OfflineBanner() {
    Text(
        text = "Showing cached data. Updates may be delayed until connected.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
