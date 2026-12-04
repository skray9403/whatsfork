package com.whatsfork.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.whatsfork.app.bridge.ConnectionState
import com.whatsfork.app.bridge.WaContact
import com.whatsfork.app.data.db.ChatEntity
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.data.repository.HistorySyncUiState
import com.whatsfork.app.ui.components.FloatingIconPill
import com.whatsfork.app.ui.components.FloatingPillHeader
import com.whatsfork.app.ui.theme.WhatsForkRadii
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatsRoot(
    chats: List<ChatEntity>,
    archivedCount: Int,
    historySyncState: HistorySyncUiState,
    connectionState: ConnectionState,
    listState: LazyListState,
    onChatClick: (String) -> Unit,
    onSearchClick: () -> Unit,
    onArchivedClick: () -> Unit,
    onDiagnosticsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        FloatingPillHeader(
            title = "WhatsFork",
            subtitle = when (connectionState) {
                ConnectionState.CONNECTED -> "Connected"
                ConnectionState.RECONNECTING -> "Reconnecting…"
                ConnectionState.CLIENT_OUTDATED_405 -> "405 Update"
                ConnectionState.STOPPED -> "Offline"
            },
            statusColor = when (connectionState) {
                ConnectionState.CONNECTED -> MaterialTheme.colorScheme.primary
                ConnectionState.RECONNECTING -> MaterialTheme.colorScheme.tertiary
                ConnectionState.CLIENT_OUTDATED_405, ConnectionState.STOPPED -> MaterialTheme.colorScheme.error
            },
            trailingContent = {
                FloatingIconPill(
                    icon = Icons.Rounded.Search,
                    description = "Search chats",
                    onClick = onSearchClick
                )
            }
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Finding 7: Dedicated 405 ClientOutdated banner
            if (connectionState == ConnectionState.CLIENT_OUTDATED_405) {
                item(key = "banner_405") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clickable(onClick = onDiagnosticsClick),
                        shape = RoundedCornerShape(WhatsForkRadii.BannerCard),
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Update, contentDescription = null)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Protocol update required (405)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Reconnect backoff paused. Update WhatsFork to reconnect.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }

            // Finding 6: Non-blocking HistorySync linear progress
            if (historySyncState.isSyncing) {
                item(key = "banner_sync") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        shape = RoundedCornerShape(WhatsForkRadii.BannerCard),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Syncing history… ${historySyncState.syncedChats}/${historySyncState.totalChats} chats (${historySyncState.syncedMessages} messages)",
                                style = MaterialTheme.typography.labelLarge
                            )
                            val progress = if (historySyncState.totalChats > 0) {
                                historySyncState.syncedChats.toFloat() / historySyncState.totalChats
                            } else {
                                0f
                            }
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (archivedCount > 0) {
                item(key = "archived_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(onClick = onArchivedClick)
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Archive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = "Archived",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = archivedCount.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (chats.isEmpty()) {
                item(key = "empty_chats") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp),
                        shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                modifier = Modifier.size(52.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Text(
                                text = "No chats synced yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "WhatsApp history syncs automatically in the background, or tap + to message any number right away.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FilledTonalButton(
                                onClick = onDiagnosticsClick,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Check Sync Status")
                            }
                        }
                    }
                }
            } else {
                items(chats, key = { it.jid }) { chat ->
                    ChatRow(chat = chat, onClick = { onChatClick(chat.jid) })
                }
            }
        }
    }
}

@Composable
fun ChatRow(
    chat: ChatEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Chat with ${chat.displayName}" },
        shape = RoundedCornerShape(WhatsForkRadii.GroupedInner),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onClick
    ) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(48.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = chat.displayName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = chat.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (chat.unreadCount > 0) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(chat.lastMessageTimestampMs)),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (chat.unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = chat.lastMessagePreview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (chat.isMuted) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.NotificationsOff,
                        contentDescription = "Muted",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (chat.isPinned) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (chat.unreadCount > 0) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = chat.unreadCount.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
fun SearchScreen(
    chats: List<ChatEntity>,
    matchedMessages: List<MessageEntity> = emptyList(),
    onQueryChange: (String) -> Unit,
    onChatClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }

    Column(modifier = modifier.fillMaxSize()) {
        FloatingPillHeader(
            title = "Search",
            leadingIcon = Icons.Rounded.ArrowBack,
            onLeadingClick = onBack
        )
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    onQueryChange(it)
                },
                label = { Text("Search messages or contacts") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Messages", "Unread", "Groups").forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter) }
                    )
                }
            }
        }

        val filteredChats = remember(chats, selectedFilter) {
            when (selectedFilter) {
                "Messages" -> emptyList()
                "Unread" -> chats.filter { it.unreadCount > 0 }
                "Groups" -> chats.filter { it.isGroup }
                else -> chats
            }
        }
        val showMessages = query.isNotBlank() && (selectedFilter == "All" || selectedFilter == "Messages")

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (filteredChats.isNotEmpty()) {
                items(filteredChats, key = { "chat_${it.jid}" }) { chat ->
                    ChatRow(chat = chat, onClick = { onChatClick(chat.jid) })
                }
            }
            if (showMessages && matchedMessages.isNotEmpty()) {
                item(key = "fts_header") {
                    Text(
                        text = "Messages (${matchedMessages.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    )
                }
                items(matchedMessages, key = { "msg_${it.clientMsgId}" }) { msg ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        onClick = { onChatClick(msg.chatJid) }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(
                                text = msg.senderName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = msg.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ContactPickerScreen(
    chats: List<ChatEntity>,
    onSelectChat: (String) -> Unit,
    onBack: () -> Unit,
    contacts: List<WaContact> = emptyList(),
    onStartChatByPhone: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var phoneInput by remember { mutableStateOf("") }
    val digitsCount = phoneInput.count { it.isDigit() }

    Column(modifier = modifier.fillMaxSize()) {
        FloatingPillHeader(
            title = "New Chat",
            leadingIcon = Icons.Rounded.ArrowBack,
            onLeadingClick = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "phone_entry_card") {
                Surface(
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Message any number",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { phoneInput = it },
                            label = { Text("Phone number with country code") },
                            placeholder = { Text("+919876543210") },
                            leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onStartChatByPhone(phoneInput.trim()) },
                            enabled = digitsCount >= 7,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Start Chat")
                        }
                    }
                }
            }
            if (contacts.isNotEmpty()) {
                item(key = "contacts_hdr") {
                    Text(
                        text = "WhatsApp Contacts",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(contacts, key = { "contact_${it.jid}" }) { contact ->
                    ChatRow(
                        chat = ChatEntity(
                            jid = contact.jid,
                            displayName = contact.name,
                            phoneNumber = contact.phone,
                            lastMessagePreview = "+${contact.phone}",
                            lastMessageTimestampMs = System.currentTimeMillis()
                        ),
                        onClick = { onSelectChat(contact.jid) }
                    )
                }
            }
            if (chats.isNotEmpty()) {
                item(key = "recent_hdr") {
                    Text(
                        text = "Recent Chats",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(chats, key = { it.jid }) { chat ->
                    ChatRow(chat = chat, onClick = { onSelectChat(chat.jid) })
                }
            }
        }
    }
}

@Composable
fun ArchivedChatsScreen(
    archivedChats: List<ChatEntity>,
    onChatClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        FloatingPillHeader(
            title = "Archived",
            leadingIcon = Icons.Rounded.ArrowBack,
            onLeadingClick = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp)
        ) {
            items(archivedChats, key = { it.jid }) { chat ->
                ChatRow(chat = chat, onClick = { onChatClick(chat.jid) })
            }
        }
    }
}
