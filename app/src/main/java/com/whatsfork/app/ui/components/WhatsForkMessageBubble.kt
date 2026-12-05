package com.whatsfork.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CallMissed
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.data.db.OutboxStatus
import com.whatsfork.app.ui.theme.LocalWhatsForkSemantics
import com.whatsfork.app.ui.theme.WhatsForkRadii
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WhatsForkMessageBubble(
    message: MessageEntity,
    isClusteredTop: Boolean,
    isClusteredBottom: Boolean,
    onBubbleTapOrLongPress: () -> Unit,
    onFailedTap: () -> Unit,
    onUndecryptableTap: () -> Unit,
    onMediaTap: () -> Unit,
    isPlayingVoice: Boolean = false,
    quotedMessage: MessageEntity? = null,
    showSenderName: Boolean = false,
    modifier: Modifier = Modifier
) {
    val semantics = LocalWhatsForkSemantics.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val haptic = LocalHapticFeedback.current
    val hasMedia = message.mediaLabel != null || message.mediaType != null
    val effectiveLabel = message.mediaLabel ?: message.fileName ?: message.mediaType?.replaceFirstChar { it.uppercase() }

    if (message.isUnsupportedCall) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallMissed,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Voice/video call — not supported in WhatsFork",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    // 1:1 Google Messages asymmetric clustered bubble corners (20dp outer, 4dp inner)
    val bubbleShape = RoundedCornerShape(
        topStart = if (!message.fromMe && isClusteredTop) WhatsForkRadii.BubbleInner else WhatsForkRadii.BubbleOuter,
        topEnd = if (message.fromMe && isClusteredTop) WhatsForkRadii.BubbleInner else WhatsForkRadii.BubbleOuter,
        bottomStart = if (!message.fromMe && isClusteredBottom) WhatsForkRadii.BubbleInner else WhatsForkRadii.BubbleOuter,
        bottomEnd = if (message.fromMe && isClusteredBottom) WhatsForkRadii.BubbleInner else WhatsForkRadii.BubbleOuter
    )

    // Google Messages Light: solid primary outgoing + tonal surfaceContainerHigh incoming
    // Google Messages Dark: primaryContainer outgoing + tonal surfaceContainerHigh incoming
    val containerColor = when {
        message.isUndecryptable -> MaterialTheme.colorScheme.surfaceContainer
        message.fromMe && !isDark -> MaterialTheme.colorScheme.primary
        message.fromMe -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        message.isUndecryptable -> MaterialTheme.colorScheme.onSurfaceVariant
        message.fromMe && !isDark -> MaterialTheme.colorScheme.onPrimary
        message.fromMe -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = if (message.fromMe) 52.dp else 14.dp,
                end = if (message.fromMe) 14.dp else 52.dp,
                top = if (isClusteredTop) 1.dp else 4.dp,
                bottom = if (message.reactionSummary.isNotBlank()) 6.dp else if (isClusteredBottom) 1.dp else 4.dp
            ),
        horizontalAlignment = if (message.fromMe) Alignment.End else Alignment.Start
    ) {
        if (showSenderName && !message.fromMe && !isClusteredTop) {
            Text(
                text = message.senderName,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp, bottom = 2.dp)
            )
        }

        Surface(
            modifier = Modifier
                .widthIn(min = 64.dp, max = 304.dp)
                .heightIn(min = 42.dp)
                .combinedClickable(
                    onClick = {
                        when {
                            message.outboxStatus == OutboxStatus.FAILED -> onFailedTap()
                            message.isUndecryptable -> onUndecryptableTap()
                            hasMedia -> onMediaTap()
                            else -> onBubbleTapOrLongPress()
                        }
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onBubbleTapOrLongPress()
                    }
                ),
            shape = bubbleShape,
            color = containerColor,
            contentColor = contentColor
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) {
                if (message.replyToMsgId != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = contentColor.copy(alpha = 0.10f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = quotedMessage?.senderName ?: "Replied message",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = quotedMessage?.body ?: "Original message",
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.80f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (hasMedia && effectiveLabel != null) {
                    val isImage = message.mediaType == "image" || message.mediaType == "sticker"
                    val isVoice = message.mediaType == "voice" || message.mediaType == "audio"
                    val isVideo = message.mediaType == "video"

                    if (isImage && message.mediaPath != null) {
                        AsyncImage(
                            model = File(message.mediaPath),
                            contentDescription = effectiveLabel,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 240.dp)
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    } else {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = contentColor.copy(alpha = 0.10f)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                when {
                                    message.mediaDecryptProgress != null -> {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp),
                                            strokeWidth = 2.5.dp,
                                            color = contentColor
                                        )
                                    }
                                    isVoice && message.mediaPath != null -> {
                                        Icon(
                                            imageVector = if (isPlayingVoice) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (isPlayingVoice) "Pause voice note" else "Play voice note",
                                            modifier = Modifier.size(26.dp),
                                            tint = contentColor
                                        )
                                    }
                                    message.mediaPath == null -> {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = "Download media",
                                            modifier = Modifier.size(24.dp),
                                            tint = contentColor
                                        )
                                    }
                                    isVideo -> {
                                        Icon(
                                            imageVector = Icons.Rounded.Videocam,
                                            contentDescription = "Video attachment",
                                            modifier = Modifier.size(24.dp),
                                            tint = contentColor
                                        )
                                    }
                                    else -> {
                                        Icon(
                                            imageVector = Icons.Rounded.Description,
                                            contentDescription = "Document attachment",
                                            modifier = Modifier.size(24.dp),
                                            tint = contentColor
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = effectiveLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = contentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subLabel = when {
                                        message.mediaDecryptProgress != null -> "Decrypting…"
                                        message.mediaPath == null -> "Tap to download"
                                        isVoice -> if (isPlayingVoice) "Playing…" else "Tap to play"
                                        message.fileLength != null -> "${(message.fileLength / 1024L).coerceAtLeast(1)} KB"
                                        else -> null
                                    }
                                    if (subLabel != null) {
                                        Text(
                                            text = subLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = contentColor.copy(alpha = 0.78f)
                                        )
                                    }
                                }
                                if (isVoice) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = contentColor
                                    )
                                }
                            }
                        }
                    }
                }

                if (message.isUndecryptable) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.LockClock,
                            contentDescription = "Waiting for encrypted message",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (message.undecryptableTimedOut) {
                                "Couldn't decrypt — ask the sender to resend"
                            } else {
                                "Waiting for encrypted message… Tap to retry"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic
                        )
                    }
                } else {
                    val hideRedundantBody = hasMedia && (
                        message.body == effectiveLabel ||
                            message.body in setOf("[Photo]", "[Video]", "[Document]", "[Voice message]", "[Sticker]")
                    )
                    if (!hideRedundantBody) {
                        Text(
                            text = message.body,
                            style = MaterialTheme.typography.bodyLarge,
                            fontStyle = if (message.isDeleted) FontStyle.Italic else FontStyle.Normal
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(top = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (message.isEdited && !message.isDeleted) {
                        Text(
                            text = "Edited",
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.72f)
                        )
                    }
                    Text(
                        text = formatTime(message.timestampMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.76f)
                    )
                    if (message.fromMe) {
                        val (icon, tint, label) = when (message.outboxStatus) {
                            OutboxStatus.PENDING -> Triple(Icons.Rounded.AccessTime, contentColor.copy(alpha = 0.76f), "Message pending")
                            OutboxStatus.SENT -> Triple(Icons.Rounded.Check, contentColor.copy(alpha = 0.76f), "Message sent")
                            OutboxStatus.DELIVERED -> Triple(Icons.Rounded.DoneAll, contentColor.copy(alpha = 0.76f), "Message delivered")
                            OutboxStatus.READ -> Triple(
                                Icons.Rounded.DoneAll,
                                if (!isDark) contentColor else semantics.receiptRead,
                                "Message read"
                            )
                            OutboxStatus.FAILED -> Triple(Icons.Rounded.ErrorOutline, MaterialTheme.colorScheme.error, "Message failed, tap for options")
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            modifier = Modifier
                                .size(14.dp)
                                .semantics { contentDescription = label },
                            tint = tint
                        )
                    }
                }
            }
        }

        if (message.reactionSummary.isNotBlank()) {
            Surface(
                modifier = Modifier
                    .offset(y = (-6).dp)
                    .padding(horizontal = 8.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.surface)
            ) {
                Text(
                    text = message.reactionSummary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

private val timeFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
}

private fun formatTime(timestampMs: Long): String {
    return timeFormatter.get()?.format(Date(timestampMs)).orEmpty()
}
