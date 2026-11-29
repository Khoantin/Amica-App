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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = Amica.Card,
        labelColor = Amica.Teal,
        selectedContainerColor = Amica.Teal,
        selectedLabelColor = Color.White
    )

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
            TextButton(onClick = onBackClick) {
                Text("← Back", color = Amica.Teal, fontWeight = FontWeight.SemiBold)
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Messages",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Amica.Teal
                )
                Text(
                    "Chat with your approved connections.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Amica.TextSoft
                )
            }

            if (state.isOffline) OfflineBanner()

            state.actionError?.let { error ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        error,
                        color = Amica.Error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismissActionError) {
                        Text("Dismiss", color = Amica.Teal)
                    }
                }
            }

            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = { Text("Search conversations", color = Amica.TextSoft) },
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

            if (hasBothTypes) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(null to "All", ContactType.SUPPORT to "Support", ContactType.USER to "Users")
                        .forEach { (type, label) ->
                            FilterChip(
                                selected = typeFilter == type,
                                onClick = { onFilterChange(type) },
                                label = { Text(label) },
                                shape = RoundedCornerShape(20.dp),
                                colors = chipColors,
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = typeFilter == type,
                                    borderColor = Amica.Orange.copy(alpha = 0.6f),
                                    selectedBorderColor = Amica.Teal
                                )
                            )
                        }
                }
            }

            Button(
                onClick = onNewConversationClick,
                enabled = !state.isLoading && state.errorMessage == null,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Amica.Teal,
                    contentColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("+ New Conversation", fontWeight = FontWeight.SemiBold) }

            PrimaryTabRow(
                selectedTabIndex = if (showArchived) 1 else 0,
                containerColor = Color.Transparent,
                contentColor = Amica.Teal,
                indicator = {
                    TabRowDefaults.PrimaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(if (showArchived) 1 else 0),
                        color = Amica.Orange
                    )
                }
            ) {
                Tab(
                    selected = !showArchived,
                    onClick = { onTabChange(false) },
                    text = { Text("Chats", fontWeight = FontWeight.SemiBold) },
                    unselectedContentColor = Amica.TextSoft
                )
                Tab(
                    selected = showArchived,
                    onClick = { onTabChange(true) },
                    text = { Text("Archived", fontWeight = FontWeight.SemiBold) },
                    unselectedContentColor = Amica.TextSoft
                )
            }

            when {
                state.isLoading -> Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator(color = Amica.Teal) }

                state.errorMessage != null -> Text(state.errorMessage, color = Amica.Error)

                state.conversations.isEmpty() -> InfoCard(
                    title = "No connections yet",
                    body = "Complete support pairing and approve the request to start messaging."
                )

                filtered.isEmpty() -> InfoCard(
                    title = when {
                        searchText.isNotBlank() || typeFilter != null -> "No matches"
                        showArchived -> "Nothing archived"
                        else -> "No conversations yet"
                    },
                    body = when {
                        searchText.isNotBlank() || typeFilter != null -> "Try a different name or filter."
                        showArchived -> "Archived chats will show up here."
                        else -> "Tap New Conversation to start one."
                    }
                )

                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
}

// The soft info box from the design ("Keep your space private").
@Composable
fun InfoCard(title: String, body: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Amica.Card),
        border = BorderStroke(1.dp, Amica.CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = Amica.TextMain)
            Text(body, style = MaterialTheme.typography.bodySmall, color = Amica.TextSoft)
        }
    }
}

@Composable
fun AccountBadge(type: ContactType) {
    val isSupport = type == ContactType.SUPPORT
    val tint = if (isSupport) Amica.Teal else Amica.Orange
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Amica.Card,
        border = BorderStroke(1.dp, tint)
    ) {
        Text(
            text = if (isSupport) "Support" else "User",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun ContactAvatar(name: String) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .background(Amica.Peach, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.firstOrNull()?.uppercase() ?: "?",
            color = Amica.Teal,
            fontWeight = FontWeight.Bold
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
    val hasUnread = conversation.unreadCount > 0

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Amica.Card),
        border = BorderStroke(1.dp, if (hasUnread) Amica.Orange else Amica.CardBorder),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            ContactAvatar(conversation.otherName)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        conversation.otherName,
                        fontWeight = FontWeight.Bold,
                        color = Amica.TextMain,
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
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hasUnread) Amica.TextMain else Amica.TextSoft,
                    fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Normal
                )
                conversation.lastMessageAtMillis?.let {
                    Text(
                        formatMessageTime(it),
                        style = MaterialTheme.typography.labelSmall,
                        color = Amica.TextSoft
                    )
                }
            }
            if (hasUnread) {
                Surface(shape = RoundedCornerShape(12.dp), color = Amica.Teal) {
                    Text(
                        formatUnread(conversation.unreadCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More options", tint = Amica.TextSoft)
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
            containerColor = Amica.Background,
            title = { Text("Delete conversation?", color = Amica.Teal, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This removes the messages so far from this account. " +
                            "${conversation.otherName} keeps their copy. The chat comes " +
                            "back if a new message is sent. You can archive it instead " +
                            "if you just want it out of the way.",
                    color = Amica.TextMain
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("Delete", color = Amica.Error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel", color = Amica.Teal)
                }
            }
        )
    }
}

@Composable
fun OfflineBanner() {
    Text(
        text = "Showing cached data. Updates may be delayed until connected.",
        style = MaterialTheme.typography.bodySmall,
        color = Amica.TextSoft
    )
}
