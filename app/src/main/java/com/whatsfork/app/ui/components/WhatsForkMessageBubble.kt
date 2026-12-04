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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CallMissed
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.data.db.OutboxStatus
import com.whatsfork.app.ui.theme.LocalWhatsForkSemantics
import com.whatsfork.app.ui.theme.WhatsForkRadii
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
    modifier: Modifier = Modifier
) {
    val semantics = LocalWhatsForkSemantics.current

    // Finding 13: Unsupported call item rendered as calm system pill
    if (message.isUnsupportedCall) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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

    val bubbleShape = RoundedCornerShape(
        topStart = if (!message.fromMe && isClusteredTop) WhatsForkRadii.BubbleInner else WhatsForkRadii.BubbleOuter,
        topEnd = if (message.fromMe && isClusteredTop) WhatsForkRadii.BubbleInner else WhatsForkRadii.BubbleOuter,
        bottomStart = if (!message.fromMe && isClusteredBottom) WhatsForkRadii.BubbleInner else WhatsForkRadii.BubbleOuter,
        bottomEnd = if (message.fromMe && isClusteredBottom) WhatsForkRadii.BubbleInner else WhatsForkRadii.BubbleOuter
    )

    val containerColor = when {
        message.isUndecryptable -> MaterialTheme.colorScheme.surfaceContainer
        message.fromMe -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = when {
        message.isUndecryptable -> MaterialTheme.colorScheme.onSurfaceVariant
        message.fromMe -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalAlignment = if (message.fromMe) Alignment.End else Alignment.Start
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 72.dp, max = 300.dp)
                .heightIn(min = 48.dp)
                .combinedClickable(
                    onClick = {
                        when {
                            message.outboxStatus == OutboxStatus.FAILED -> onFailedTap()
                            message.isUndecryptable -> onUndecryptableTap()
                            message.mediaLabel != null -> onMediaTap()
                            else -> onBubbleTapOrLongPress()
                        }
                    },
                    onLongClick = onBubbleTapOrLongPress
                ),
            shape = bubbleShape,
            color = containerColor,
            contentColor = contentColor
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (message.mediaLabel != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (message.mediaPath != null) {
                                AsyncImage(
                                    model = message.mediaPath,
                                    contentDescription = message.mediaLabel,
                                    modifier = Modifier.size(44.dp)
                                )
                            } else if (message.mediaDecryptProgress != null) {
                                CircularProgressIndicator(
                                    progress = { message.mediaDecryptProgress },
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 3.dp
                                )
                            } else {
                                val isDoc = message.mediaLabel.contains("doc", ignoreCase = true) ||
                                    message.mediaLabel.contains(".pdf", ignoreCase = true) ||
                                    message.mediaLabel.contains(".txt", ignoreCase = true) ||
                                    message.mediaLabel.contains(".zip", ignoreCase = true)
                                Icon(
                                    imageVector = if (isDoc) Icons.Rounded.LockClock else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isDoc) "Document attachment" else "Decrypt media",
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = message.mediaLabel,
                                style = MaterialTheme.typography.bodyMedium
                            )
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
                    Text(
                        text = message.body,
                        style = MaterialTheme.typography.bodyLarge,
                        fontStyle = if (message.isDeleted) FontStyle.Italic else FontStyle.Normal
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(top = 4.dp),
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
                        color = contentColor.copy(alpha = 0.78f)
                    )
                    if (message.fromMe) {
                        val (icon, tint, label) = when (message.outboxStatus) {
                            OutboxStatus.PENDING -> Triple(Icons.Rounded.AccessTime, contentColor.copy(alpha = 0.78f), "Message pending")
                            OutboxStatus.SENT -> Triple(Icons.Rounded.Check, contentColor.copy(alpha = 0.78f), "Message sent")
                            OutboxStatus.DELIVERED -> Triple(Icons.Rounded.DoneAll, contentColor.copy(alpha = 0.78f), "Message delivered")
                            OutboxStatus.READ -> Triple(Icons.Rounded.DoneAll, semantics.receiptRead, "Message read")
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
                modifier = Modifier.padding(top = 2.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
