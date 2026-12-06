package com.whatsfork.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MarkChatRead
import androidx.compose.material.icons.outlined.MarkChatUnread
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.whatsfork.app.data.db.ChatEntity
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.ui.theme.googleMessagesAvatarColors
import com.whatsfork.app.util.ContactPhoneFormatter
import java.io.File
import kotlin.math.roundToInt

/**
 * Material 3 Expressive Stealth Chat Peek Flyout triggered by long-pressing a chat's profile
 * picture on the Chats list. Streams live messages from Room WITHOUT marking the chat as read,
 * seated inside a Google Messages-style rounded-top two-layer surface with a bottom action strip.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChatPeekOverlay(
    chat: ChatEntity?,
    messages: List<MessageEntity>,
    avatarPath: String?,
    isFavourite: Boolean,
    onDismiss: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenChatInfo: (String) -> Unit,
    onTogglePin: (String, Boolean) -> Unit,
    onToggleMarkRead: (String, Boolean) -> Unit,
    onToggleMute: (String, Boolean) -> Unit,
    onToggleFavourite: (String, Boolean) -> Unit,
    onArchive: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    val visible = chat != null
    BackHandler(enabled = visible, onBack = onDismiss)

    var confirmDelete by remember(chat?.jid) { mutableStateOf(false) }
    var dragOffsetY by remember(chat?.jid) { mutableFloatStateOf(0f) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
        exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.42f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            initialOffsetY = { it }
        ) + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
        exit = slideOutVertically(
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            targetOffsetY = { it }
        ) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
    ) {
        val currentChat = chat ?: return@AnimatedVisibility
        val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val (avatarBg, avatarFg) = googleMessagesAvatarColors(currentChat.jid, isDark)
        val title = remember(currentChat.displayName, currentChat.jid, currentChat.phoneNumber) {
            ContactPhoneFormatter.formatChatTitle(currentChat.displayName, currentChat.jid, currentChat.phoneNumber)
        }
        val latestOutgoingId = remember(messages) { messages.lastOrNull { it.fromMe }?.clientMsgId }
        val messageById = remember(messages) {
            buildMap {
                messages.forEach { m ->
                    put(m.clientMsgId, m)
                    m.serverMsgId?.let { put(it, m) }
                }
            }
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.80f)
                    .offset { IntOffset(0, dragOffsetY.roundToInt().coerceAtLeast(0)) }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shadowElevation = 8.dp
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Draggable handle + header bar on `surfaceContainer`
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(currentChat.jid) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        if (dragOffsetY > 180f) onDismiss() else dragOffsetY = 0f
                                    },
                                    onDragCancel = { dragOffsetY = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                                    }
                                )
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close peek",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .clickable {
                                        onDismiss()
                                        onOpenChatInfo(currentChat.jid)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(36.dp),
                                    shape = CircleShape,
                                    color = avatarBg
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        when {
                                            !avatarPath.isNullOrBlank() -> AsyncImage(
                                                model = File(avatarPath),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            currentChat.isGroup -> Icon(
                                                imageVector = Icons.Rounded.Group,
                                                contentDescription = null,
                                                tint = avatarFg,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            title.firstOrNull()?.isLetter() == true -> Text(
                                                text = title.take(1).uppercase(),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = avatarFg
                                            )
                                            else -> Icon(
                                                imageVector = Icons.Rounded.Person,
                                                contentDescription = null,
                                                tint = avatarFg,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (currentChat.unreadCount > 0) {
                                            "Sneak peek · ${currentChat.unreadCount} unread"
                                        } else {
                                            "Sneak peek · won't mark as read"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    val jid = currentChat.jid
                                    onDismiss()
                                    onOpenChat(jid)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = "Open full chat",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Inner M3E white/lowest chat canvas matching Google Messages one-handed aesthetic
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        if (messages.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "WhatsApp chat with $title",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "No messages synced locally yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            val recent = remember(messages) { messages.takeLast(40).asReversed() }
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                reverseLayout = true,
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                itemsIndexed(
                                    items = recent,
                                    key = { _, m -> m.clientMsgId }
                                ) { idx, msg ->
                                    val older = recent.getOrNull(idx + 1)
                                    val newer = recent.getOrNull(idx - 1)
                                    val clusteredTop = older != null && older.fromMe == msg.fromMe &&
                                        older.senderJid == msg.senderJid &&
                                        (msg.timestampMs - older.timestampMs) < 120_000L
                                    val clusteredBottom = newer != null && newer.fromMe == msg.fromMe &&
                                        newer.senderJid == msg.senderJid &&
                                        (newer.timestampMs - msg.timestampMs) < 120_000L
                                    WhatsForkMessageBubble(
                                        message = msg,
                                        isClusteredTop = clusteredTop,
                                        isClusteredBottom = clusteredBottom,
                                        onBubbleTapOrLongPress = {
                                            val jid = currentChat.jid
                                            onDismiss()
                                            onOpenChat(jid)
                                        },
                                        onFailedTap = {},
                                        onUndecryptableTap = {},
                                        onMediaTap = {
                                            val jid = currentChat.jid
                                            onDismiss()
                                            onOpenChat(jid)
                                        },
                                        quotedMessage = msg.replyToMsgId?.let { messageById[it] },
                                        showSenderName = currentChat.isGroup,
                                        isLatestOutgoing = msg.clientMsgId == latestOutgoingId
                                    )
                                }
                            }
                        }
                    }

                    // Bottom M3E quick-action strip
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PeekActionIcon(
                                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                                label = "Open chat",
                                onClick = {
                                    val jid = currentChat.jid
                                    onDismiss()
                                    onOpenChat(jid)
                                }
                            )
                            PeekActionIcon(
                                icon = if (currentChat.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                label = if (currentChat.isPinned) "Unpin" else "Pin",
                                highlighted = currentChat.isPinned,
                                onClick = {
                                    onTogglePin(currentChat.jid, !currentChat.isPinned)
                                    onDismiss()
                                }
                            )
                            val markAsRead = currentChat.unreadCount > 0
                            PeekActionIcon(
                                icon = if (markAsRead) Icons.Outlined.MarkChatRead else Icons.Outlined.MarkChatUnread,
                                label = if (markAsRead) "Mark read" else "Mark unread",
                                onClick = {
                                    onToggleMarkRead(currentChat.jid, markAsRead)
                                    onDismiss()
                                }
                            )
                            PeekActionIcon(
                                icon = if (currentChat.isMuted) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                                label = if (currentChat.isMuted) "Unmute" else "Mute",
                                highlighted = currentChat.isMuted,
                                onClick = {
                                    onToggleMute(currentChat.jid, !currentChat.isMuted)
                                    onDismiss()
                                }
                            )
                            PeekActionIcon(
                                icon = if (isFavourite) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                                label = if (isFavourite) "Unfavourite" else "Favourite",
                                highlighted = isFavourite,
                                onClick = {
                                    onToggleFavourite(currentChat.jid, !isFavourite)
                                    onDismiss()
                                }
                            )
                            PeekActionIcon(
                                icon = Icons.Outlined.Archive,
                                label = "Archive",
                                onClick = {
                                    onArchive(currentChat.jid)
                                    onDismiss()
                                }
                            )
                            PeekActionIcon(
                                icon = Icons.Outlined.DeleteOutline,
                                label = "Delete chat",
                                tint = MaterialTheme.colorScheme.error,
                                onClick = { confirmDelete = true }
                            )
                        }
                    }
                }
            }
        }

        if (confirmDelete) {
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text("Delete chat with $title?") },
                text = { Text("This removes the chat from WhatsFork and syncs the deletion to WhatsApp.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val jid = currentChat.jid
                            confirmDelete = false
                            onDismiss()
                            onDelete(jid)
                        }
                    ) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
private fun PeekActionIcon(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    tint: Color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .bouncyPress(0.90f)
            .semantics { contentDescription = label }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}
