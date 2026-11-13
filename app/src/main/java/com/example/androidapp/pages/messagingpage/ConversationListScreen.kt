package com.example.androidapp.pages.messagingpage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

enum class ContactType { SUPPORT, TRUSTED }

data class Conversation(
    val id: Int,
    val name: String,
    val lastMessage: String,
    val time: String,
    val isArchived: Boolean = false,
    val contactType: ContactType = ContactType.TRUSTED
)

val sampleConversations = listOf(
    Conversation(1, "Alex Chen", "See you tomorrow!", "2:30 PM", contactType = ContactType.TRUSTED),
    Conversation(2, "Sam Patel", "Thanks for the update", "Yesterday", contactType = ContactType.SUPPORT),
    Conversation(3, "Jordan Lee", "Can you send the document?", "Mon", isArchived = true, contactType = ContactType.TRUSTED)
)

@Composable
fun ConversationListScreen(
    conversations: List<Conversation> = sampleConversations,
    onConversationClick: (Conversation) -> Unit = {},
    onNewConversationClick: () -> Unit = {},
    onDelete: (Conversation) -> Unit = {},
    onArchive: (Conversation) -> Unit = {},
    onUnarchive: (Conversation) -> Unit = {},
    startOnArchived: Boolean = false,
    onTabChange: (Boolean) -> Unit = {},
    startFilter: ContactType? = null,
    onFilterChange: (ContactType?) -> Unit = {}
) {
    var searchText by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(startOnArchived) }
    var typeFilter by remember { mutableStateOf(startFilter) }

    val filtered = conversations.filter {
        it.isArchived == showArchived &&
                (typeFilter == null || it.contactType == typeFilter) &&
                it.name.contains(searchText, ignoreCase = true)
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Messages", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            placeholder = { Text("Search conversations") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = typeFilter == null,
                onClick = { typeFilter = null; onFilterChange(null) },
                label = { Text("All") }
            )
            FilterChip(
                selected = typeFilter == ContactType.SUPPORT,
                onClick = { typeFilter = ContactType.SUPPORT; onFilterChange(ContactType.SUPPORT) },
                label = { Text("Support") }
            )
            FilterChip(
                selected = typeFilter == ContactType.TRUSTED,
                onClick = { typeFilter = ContactType.TRUSTED; onFilterChange(ContactType.TRUSTED) },
                label = { Text("Trusted") }
            )
        }
        Spacer(Modifier.height(12.dp))

        Button(
            onClick = onNewConversationClick,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) { Text("+ New Conversation") }
        Spacer(Modifier.height(12.dp))

        PrimaryTabRow(selectedTabIndex = if (showArchived) 1 else 0) {
            Tab(
                selected = !showArchived,
                onClick = { showArchived = false; onTabChange(false) },
                text = { Text("Chats") }
            )
            Tab(
                selected = showArchived,
                onClick = { showArchived = true; onTabChange(true) },
                text = { Text("Archived") }
            )
        }
        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            Text(
                if (showArchived) "No archived conversations" else "No conversations yet",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered, key = { it.id }) { conversation ->
                ConversationRow(
                    conversation = conversation,
                    onClick = { onConversationClick(conversation) },
                    onArchiveToggle = {
                        if (conversation.isArchived) onUnarchive(conversation) else onArchive(conversation)
                    },
                    onDelete = { onDelete(conversation) }
                )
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
            text = if (isSupport) "Support" else "Trusted",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun ConversationRow(
    conversation: Conversation,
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
            Box(
                modifier = Modifier.size(44.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(conversation.name.first().toString(), color = MaterialTheme.colorScheme.onPrimary)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(conversation.name, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    AccountBadge(conversation.contactType)
                }
                Text(
                    conversation.lastMessage,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Text(conversation.time, style = MaterialTheme.typography.labelSmall)
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More options")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(if (conversation.isArchived) "Unarchive" else "Archive") },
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
                Text("This will permanently delete your conversation with ${conversation.name}. You can archive it instead if you just want it out of the way.")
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

@Preview(showBackground = true)
@Composable
fun ConversationListPreview() {
    ConversationListScreen()
}