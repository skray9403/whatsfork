package com.whatsfork.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.whatsfork.app.data.db.ChatEntity
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.ui.components.CascadingMessageContextMenu
import com.whatsfork.app.ui.components.FloatingIconPill
import com.whatsfork.app.ui.components.FloatingPillHeader
import com.whatsfork.app.ui.components.WhatsForkMessageBubble
import com.whatsfork.app.ui.theme.WhatsForkRadii

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    chat: ChatEntity?,
    messages: List<MessageEntity>,
    onSendMessage: (String) -> Unit,
    onRetryFailed: (MessageEntity) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onReactMessage: (String, String) -> Unit,
    onRetryUndecryptable: (MessageEntity) -> Unit,
    onOpenMedia: (MessageEntity) -> Unit,
    onOpenChatInfo: () -> Unit,
    onBack: () -> Unit,
    showBackPill: Boolean = true,
    modifier: Modifier = Modifier
) {
    var draftText by remember { mutableStateOf("") }
    var selectedContextMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var failedSheetMsg by remember { mutableStateOf<MessageEntity?>(null) }

    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        FloatingPillHeader(
            title = chat?.displayName ?: "Chat",
            subtitle = chat?.phoneNumber,
            leadingIcon = if (showBackPill) Icons.Rounded.ArrowBack else null,
            onLeadingClick = if (showBackPill) onBack else null,
            trailingContent = {
                FloatingIconPill(
                    icon = Icons.Rounded.Info,
                    description = "Chat info",
                    onClick = onOpenChatInfo
                )
            }
        )

        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Start chatting with ${chat?.displayName ?: "this contact"}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "End-to-end encrypted on-device via whatsmeow.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            reverseLayout = true,
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            itemsIndexed(messages, key = { _, m -> m.clientMsgId }) { index, msg ->
                val newer = messages.getOrNull(index - 1)
                val older = messages.getOrNull(index + 1)
                val clusteredBottom = newer != null && newer.fromMe == msg.fromMe && !newer.isUnsupportedCall
                val clusteredTop = older != null && older.fromMe == msg.fromMe && !older.isUnsupportedCall

                WhatsForkMessageBubble(
                    message = msg,
                    isClusteredTop = clusteredTop,
                    isClusteredBottom = clusteredBottom,
                    onBubbleTapOrLongPress = { selectedContextMsg = msg },
                    onFailedTap = { failedSheetMsg = msg },
                    onUndecryptableTap = { onRetryUndecryptable(msg) },
                    onMediaTap = { onOpenMedia(msg) }
                )
            }
        }
        }

        // 52dp Pill Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (draftText.isEmpty()) {
                        Text(
                            text = "Message",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                modifier = Modifier.size(52.dp),
                shape = CircleShape,
                color = if (draftText.isNotBlank()) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                onClick = {
                    val trimmed = draftText.trim()
                    if (trimmed.isNotEmpty()) {
                        onSendMessage(trimmed)
                        draftText = ""
                    }
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = "Send message",
                        tint = if (draftText.isNotBlank()) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }

    selectedContextMsg?.let { msg ->
        CascadingMessageContextMenu(
            caption = msg.senderName,
            onDismiss = { selectedContextMsg = null },
            onReact = { emoji -> onReactMessage(msg.clientMsgId, emoji) },
            onCopy = {
                clipboard.setText(AnnotatedString(msg.body))
                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
            },
            onDelete = { onDeleteMessage(msg.clientMsgId) }
        )
    }

    // Finding 10: Failed Outbox ModalBottomSheet
    failedSheetMsg?.let { failed ->
        ModalBottomSheet(onDismissRequest = { failedSheetMsg = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Message not sent", style = MaterialTheme.typography.titleMedium)
                TextButton(
                    onClick = {
                        failedSheetMsg = null
                        onRetryFailed(failed)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Retry sending")
                }
                TextButton(
                    onClick = {
                        failedSheetMsg = null
                        onDeleteMessage(failed.clientMsgId)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp))
                    Text("Delete message", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
fun MediaViewerOverlay(
    mediaPath: String?,
    label: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (mediaPath != null) {
                AsyncImage(
                    model = mediaPath,
                    contentDescription = label,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            FloatingPillHeader(
                title = label,
                leadingIcon = Icons.Rounded.ArrowBack,
                onLeadingClick = onBack,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}

@Composable
fun ChatInfoScreen(
    chat: ChatEntity?,
    onToggleMute: (Boolean) -> Unit,
    onToggleArchive: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        FloatingPillHeader(
            title = chat?.displayName ?: "Chat Info",
            leadingIcon = Icons.Rounded.ArrowBack,
            onLeadingClick = onBack
        )
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                shape = WhatsForkRadii.groupedRowShape(0, 2),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mute notifications", style = MaterialTheme.typography.titleMedium)
                    Switch(
                        checked = chat?.isMuted == true,
                        onCheckedChange = onToggleMute
                    )
                }
            }
            Surface(
                shape = WhatsForkRadii.groupedRowShape(1, 2),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Archive chat", style = MaterialTheme.typography.titleMedium)
                    Switch(
                        checked = chat?.isArchived == true,
                        onCheckedChange = onToggleArchive
                    )
                }
            }
        }
    }
}
