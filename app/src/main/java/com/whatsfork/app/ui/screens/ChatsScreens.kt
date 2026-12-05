package com.whatsfork.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.content.ContextCompat
import com.whatsfork.app.util.ContactPhoneFormatter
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import java.io.File
import com.whatsfork.app.bridge.ConnectionState
import com.whatsfork.app.bridge.WaContact
import com.whatsfork.app.data.db.ChatEntity
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.data.preferences.UserPreferences
import com.whatsfork.app.data.repository.HistorySyncUiState
import com.whatsfork.app.ui.components.FloatingPillHeader
import com.whatsfork.app.ui.theme.LocalWhatsForkSemantics
import com.whatsfork.app.ui.theme.WhatsForkRadii
import com.whatsfork.app.ui.theme.googleMessagesAvatarColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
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
    onStartChatClick: () -> Unit = {},
    onStatusClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onPinChats: (Set<String>, Boolean) -> Unit = { _, _ -> },
    onMuteChats: (Set<String>, Boolean) -> Unit = { _, _ -> },
    onArchiveChats: (Set<String>) -> Unit = {},
    onDeleteChats: (Set<String>) -> Unit = {},
    prefs: UserPreferences = UserPreferences(),
    avatarPaths: Map<String, String> = emptyMap(),
    onRequestAvatar: (String) -> Unit = {},
    onSyncContacts: suspend () -> Int = { 0 },
    modifier: Modifier = Modifier
) {
    var activeFilter by remember { mutableStateOf("All") }
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var selectedJids by remember { mutableStateOf<Set<String>>(emptySet()) }
    val inSelectionMode = selectedJids.isNotEmpty()
    val semantics = LocalWhatsForkSemantics.current
    val scope = rememberCoroutineScope()
    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                val count = onSyncContacts()
                Toast.makeText(
                    context,
                    if (count > 0) "Synced contacts ($count chats updated)" else "Contacts synced",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else {
            Toast.makeText(context, "Contacts permission denied", Toast.LENGTH_SHORT).show()
        }
    }
    val triggerContactSync: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            scope.launch {
                val count = onSyncContacts()
                Toast.makeText(
                    context,
                    if (count > 0) "Synced contacts ($count chats updated)" else "Contacts already up to date",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else {
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }
    val statusDotColor = when (connectionState) {
        ConnectionState.CONNECTED -> semantics.statusConnected
        ConnectionState.RECONNECTING -> semantics.statusReconnecting
        ConnectionState.CLIENT_OUTDATED_405, ConnectionState.STOPPED -> semantics.statusOffline
    }
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 80
        }
    }
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val sizeSpatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntSize>()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Contextual selection top bar OR normal WhatsFork top bar on `surfaceContainer`
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (inSelectionMode) {
                    val selectedChats = chats.filter { it.jid in selectedJids }
                    val allPinned = selectedChats.isNotEmpty() && selectedChats.all { it.isPinned }
                    val allMuted = selectedChats.isNotEmpty() && selectedChats.all { it.isMuted }

                    IconButton(onClick = { selectedJids = emptySet() }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear selection",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${selectedJids.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        onPinChats(selectedJids, !allPinned)
                        selectedJids = emptySet()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = if (allPinned) "Unpin" else "Pin",
                            tint = if (allPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        onMuteChats(selectedJids, !allMuted)
                        selectedJids = emptySet()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = if (allMuted) "Unmute" else "Mute",
                            tint = if (allMuted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        onArchiveChats(selectedJids)
                        selectedJids = emptySet()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Archive,
                            contentDescription = "Archive",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        onDeleteChats(selectedJids)
                        selectedJids = emptySet()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable(onClick = onDiagnosticsClick)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "WhatsFork",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                    }

                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier.semantics { contentDescription = "Search conversations" }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.width(2.dp))

                    // Profile / Settings circular avatar with crisp Material You ring
                    val ownAvatarPath = avatarPaths["me"]
                    LaunchedEffect(Unit) { onRequestAvatar("me") }
                    Surface(
                        modifier = Modifier
                            .size(36.dp)
                            .semantics { contentDescription = "Settings and profile" },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                        onClick = onSettingsClick
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (!ownAvatarPath.isNullOrBlank()) {
                                AsyncImage(
                                    model = File(ownAvatarPath),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 1:1 M3E rounded-top elevated conversation sheet (`surfaceContainerLowest`)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(
                    topStart = WhatsForkRadii.SheetTop,
                    topEnd = WhatsForkRadii.SheetTop
                ),
                color = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 128.dp)
                ) {
                    if (connectionState == ConnectionState.CLIENT_OUTDATED_405) {
                        item(key = "banner_405") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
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
                                        Text(
                                            text = "WhatsApp protocol update required (405)",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "Update WhatsFork to continue syncing. Tap for diagnostics.",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (historySyncState.isSyncing) {
                        item(key = "banner_sync") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(WhatsForkRadii.BannerCard),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        val syncProgress = if (historySyncState.totalChats > 0) (historySyncState.syncedChats.toFloat() / historySyncState.totalChats.toFloat()).coerceIn(0f, 1f) else 0f
                                        Text(
                                            text = "Syncing history (${historySyncState.syncedMessages} msgs)",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            text = "${(syncProgress * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    val barProgress = if (historySyncState.totalChats > 0) (historySyncState.syncedChats.toFloat() / historySyncState.totalChats.toFloat()).coerceIn(0f, 1f) else 0f
                                    LinearProgressIndicator(
                                        progress = { barProgress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape)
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
                                    .heightIn(min = 52.dp)
                                    .clickable(onClick = onArchivedClick)
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Archive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(16.dp))
                                Text(
                                    text = "Archived",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = archivedCount.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    item(key = "list_filter_chips") {
                        val chipLabels = remember(prefs.customLists) {
                            buildList {
                                add("All")
                                add("Unread")
                                add("Favourites")
                                add("Groups")
                                add("People")
                                addAll(prefs.customLists.keys.sorted())
                            }
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(chipLabels, key = { it }) { label ->
                                FilterChip(
                                    selected = activeFilter == label,
                                    onClick = { activeFilter = label },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    val visibleChats = when (activeFilter) {
                        "All" -> chats
                        "Unread" -> chats.filter { it.unreadCount > 0 }
                        "Favourites" -> chats.filter { it.jid in prefs.favouriteChatJids }
                        "Groups" -> chats.filter { it.isGroup }
                        "People" -> chats.filter { !it.isGroup }
                        else -> {
                            val jids = prefs.customLists[activeFilter].orEmpty()
                            chats.filter { it.jid in jids }
                        }
                    }

                    if (visibleChats.isEmpty()) {
                        item(key = "empty_chats") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 24.dp),
                                shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier.size(56.dp),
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
                                        text = "No conversations yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "WhatsApp history syncs automatically in the background, or tap Start chat below.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(visibleChats, key = { it.jid }) { chat ->
                            val isSelected = chat.jid in selectedJids
                            ChatRow(
                                chat = chat,
                                avatarPath = avatarPaths[chat.jid],
                                onRequestAvatar = { onRequestAvatar(chat.jid) },
                                isSelected = isSelected,
                                onClick = {
                                    if (inSelectionMode) {
                                        selectedJids = if (isSelected) selectedJids - chat.jid else selectedJids + chat.jid
                                    } else {
                                        onChatClick(chat.jid)
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectedJids = if (isSelected) selectedJids - chat.jid else selectedJids + chat.jid
                                }
                            )
                        }
                    }
                }
            }
        }

        // Unclipped scroll-to-top pill floating cleanly above the unified Yumeiro dock
        AnimatedVisibility(
            visible = isScrolled,
            enter = scaleIn(animationSpec = spatialSpec, initialScale = 0.7f) + fadeIn(),
            exit = scaleOut(animationSpec = spatialSpec, targetScale = 0.7f) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 86.dp)
        ) {
            Box(modifier = Modifier.padding(10.dp)) {
                Surface(
                    modifier = Modifier
                        .size(42.dp)
                        .semantics { contentDescription = "Scroll to top" },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 4.dp,
                    onClick = { scope.launch { listState.animateScrollToItem(0) } }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 1:1 2026 Google Messages conversation row: 48dp circular avatar, bold unread title & 2-line preview,
 * short date/time stacked above a compact circular/pill unread count badge.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatRow(
    chat: ChatEntity,
    onClick: () -> Unit,
    avatarPath: String? = null,
    onRequestAvatar: (() -> Unit)? = null,
    isSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(chat.jid) { onRequestAvatar?.invoke() }
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val (avatarBg, avatarFg) = googleMessagesAvatarColors(chat.jid, isDark)
    val isUnread = chat.unreadCount > 0
    val formattedTitle = remember(chat.displayName, chat.jid, chat.phoneNumber) {
        ContactPhoneFormatter.formatChatTitle(chat.displayName, chat.jid, chat.phoneNumber)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                else androidx.compose.ui.graphics.Color.Transparent
            )
            .semantics { contentDescription = "Chat with $formattedTitle" }
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .heightIn(min = 76.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(48.dp),
            shape = CircleShape,
            color = if (isSelected) MaterialTheme.colorScheme.primary else avatarBg
        ) {
            Box(contentAlignment = Alignment.Center) {
                when {
                    isSelected -> Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                    !avatarPath.isNullOrBlank() -> AsyncImage(
                        model = File(avatarPath),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    chat.isGroup -> Icon(
                        imageVector = Icons.Rounded.Group,
                        contentDescription = null,
                        tint = avatarFg,
                        modifier = Modifier.size(24.dp)
                    )
                    formattedTitle.firstOrNull()?.isLetter() == true -> Text(
                        text = formattedTitle.take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        color = avatarFg
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = avatarFg,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formattedTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatRelativeChatTime(chat.lastMessageTimestampMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = chat.lastMessagePreview,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (chat.isMuted) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = "Muted",
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (chat.isPinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isUnread) {
                        Surface(
                            modifier = Modifier.heightIn(min = 20.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (chat.unreadCount > 99) "99+" else chat.unreadCount.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatRelativeChatTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = timestampMs }
    val diffDays = ((now.timeInMillis - then.timeInMillis) / (24L * 60L * 60L * 1000L)).toInt()
    return when {
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR) ->
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMs)).lowercase(Locale.getDefault())
        diffDays in 0..6 ->
            SimpleDateFormat("EEE", Locale.getDefault()).format(Date(timestampMs))
        else ->
            SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(timestampMs))
    }
}

@Composable
fun SearchScreen(
    chats: List<ChatEntity>,
    matchedMessages: List<MessageEntity> = emptyList(),
    onQueryChange: (String) -> Unit = {},
    onChatClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Search",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(
                topStart = WhatsForkRadii.SheetTop,
                topEnd = WhatsForkRadii.SheetTop
            ),
            color = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            onQueryChange(it)
                        },
                        placeholder = { Text("Search messages or contacts") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("All", "Unread", "Groups").forEach { chip ->
                            FilterChip(
                                selected = selectedFilter == chip,
                                onClick = { selectedFilter = chip },
                                label = { Text(chip) }
                            )
                        }
                    }
                }

                val filteredChats = chats.filter { chat ->
                    val matchesQuery = query.isBlank() ||
                        chat.displayName.contains(query, ignoreCase = true) ||
                        chat.lastMessagePreview.contains(query, ignoreCase = true)
                    val matchesChip = when (selectedFilter) {
                        "Unread" -> chat.unreadCount > 0
                        "Groups" -> chat.isGroup
                        else -> true
                    }
                    matchesQuery && matchesChip
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 40.dp)
                ) {
                    if (filteredChats.isNotEmpty()) {
                        items(filteredChats, key = { "chat_${it.jid}" }) { chat ->
                            ChatRow(chat = chat, onClick = { onChatClick(chat.jid) })
                        }
                    }
                    if (query.isNotBlank() && matchedMessages.isNotEmpty()) {
                        item(key = "messages_header") {
                            Text(
                                text = "Messages (${matchedMessages.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        items(matchedMessages, key = { "msg_${it.clientMsgId}" }) { msg ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 3.dp),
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
    var query by remember { mutableStateOf("") }
    val cleanQuery = query.trim()
    val qLower = cleanQuery.lowercase()
    val digitsOnly = cleanQuery.filter { it.isDigit() }

    val matchingChats = remember(chats, qLower) {
        if (qLower.isEmpty()) chats.take(25)
        else chats.filter {
            it.displayName.lowercase().contains(qLower) ||
                it.phoneNumber.contains(qLower) ||
                it.jid.contains(qLower)
        }
    }
    val matchingContacts = remember(contacts, qLower) {
        if (qLower.isEmpty()) contacts.take(40)
        else contacts.filter {
            it.name.lowercase().contains(qLower) ||
                it.phone.contains(qLower) ||
                it.jid.contains(qLower)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Start chat",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search name, chat, or enter phone number") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(
                topStart = WhatsForkRadii.SheetTop,
                topEnd = WhatsForkRadii.SheetTop
            ),
            color = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 40.dp)
            ) {
                if (digitsOnly.length >= 7) {
                    item(key = "direct_phone_action") {
                        val formatted = ContactPhoneFormatter.formatPhoneNumber(digitsOnly)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clickable { onStartChatByPhone(cleanQuery) },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(40.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Phone,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Message $formatted",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Start a new WhatsApp chat with this number",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }

                if (matchingChats.isNotEmpty()) {
                    item(key = "recent_chats_header") {
                        Text(
                            text = "Existing chats",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                    }
                    items(matchingChats, key = { "chat_${it.jid}" }) { chat ->
                        ChatRow(chat = chat, onClick = { onSelectChat(chat.jid) })
                    }
                }

                if (matchingContacts.isNotEmpty()) {
                    item(key = "contacts_header") {
                        Text(
                            text = "Contacts",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                    }
                    items(matchingContacts, key = { "contact_${it.jid}" }) { contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectChat(contact.jid) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.size(44.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = contact.name.take(1).uppercase().ifBlank { "?" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ContactPhoneFormatter.formatChatTitle(contact.name, contact.jid, contact.phone),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = ContactPhoneFormatter.formatPhoneNumber(contact.phone.ifBlank { contact.jid })
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatRelativeChatTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = timestampMs }
    val diffDays = ((now.timeInMillis - then.timeInMillis) / (24L * 60L * 60L * 1000L)).toInt()
    return when {
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR) ->
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMs)).lowercase(Locale.getDefault())
        diffDays in 0..6 ->
            SimpleDateFormat("EEE", Locale.getDefault()).format(Date(timestampMs))
        else ->
            SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(timestampMs))
    }
}

@Composable
fun SearchScreen(
    chats: List<ChatEntity>,
    matchedMessages: List<MessageEntity> = emptyList(),
    onQueryChange: (String) -> Unit = {},
    onChatClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Search",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(
                topStart = WhatsForkRadii.SheetTop,
                topEnd = WhatsForkRadii.SheetTop
            ),
            color = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            onQueryChange(it)
                        },
                        placeholder = { Text("Search messages or contacts") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("All", "Unread", "Groups").forEach { chip ->
                            FilterChip(
                                selected = selectedFilter == chip,
                                onClick = { selectedFilter = chip },
                                label = { Text(chip) }
                            )
                        }
                    }
                }

                val filteredChats = chats.filter { chat ->
                    val matchesQuery = query.isBlank() ||
                        chat.displayName.contains(query, ignoreCase = true) ||
                        chat.lastMessagePreview.contains(query, ignoreCase = true)
                    val matchesChip = when (selectedFilter) {
                        "Unread" -> chat.unreadCount > 0
                        "Groups" -> chat.isGroup
                        else -> true
                    }
                    matchesQuery && matchesChip
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 40.dp)
                ) {
                    if (filteredChats.isNotEmpty()) {
                        items(filteredChats, key = { "chat_${it.jid}" }) { chat ->
                            ChatRow(chat = chat, onClick = { onChatClick(chat.jid) })
                        }
                    }
                    if (query.isNotBlank() && matchedMessages.isNotEmpty()) {
                        item(key = "messages_header") {
                            Text(
                                text = "Messages (${matchedMessages.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        items(matchedMessages, key = { "msg_${it.clientMsgId}" }) { msg ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 3.dp),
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Start chat",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(
                topStart = WhatsForkRadii.SheetTop,
                topEnd = WhatsForkRadii.SheetTop
            ),
            color = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 40.dp)
            ) {
                item(key = "phone_entry_card") {
                    Surface(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Message by Phone Number",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Enter a number with country code (e.g. +919876543210) to start a chat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = { phoneInput = it },
                                label = { Text("Phone number with country code") },
                                leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (digitsCount >= 7) {
                                        onStartChatByPhone(phoneInput)
                                    }
                                },
                                enabled = digitsCount >= 7,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Start chat")
                            }
                        }
                    }
                }
                if (contacts.isNotEmpty()) {
                    item(key = "contacts_hdr") {
                        Text(
                            text = "WhatsApp contacts",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    items(contacts, key = { "contact_${it.jid}" }) { contact ->
                        ChatRow(
                            chat = ChatEntity(
                                jid = contact.jid,
                                displayName = contact.name,
                                phoneNumber = contact.phone,
                                lastMessagePreview = contact.phone,
                                lastMessageTimestampMs = 0L
                            ),
                            onClick = { onSelectChat(contact.jid) }
                        )
                    }
                }
                if (chats.isNotEmpty()) {
                    item(key = "recent_hdr") {
                        Text(
                            text = "Recent conversations",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    items(chats, key = { it.jid }) { chat ->
                        ChatRow(chat = chat, onClick = { onSelectChat(chat.jid) })
                    }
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
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Archived",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(
                topStart = WhatsForkRadii.SheetTop,
                topEnd = WhatsForkRadii.SheetTop
            ),
            color = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp)
            ) {
                items(archivedChats, key = { it.jid }) { chat ->
                    ChatRow(chat = chat, onClick = { onChatClick(chat.jid) })
                }
            }
        }
    }
}
