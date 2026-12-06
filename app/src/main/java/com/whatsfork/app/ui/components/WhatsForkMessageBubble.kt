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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.automirrored.rounded.PhoneMissed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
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
    isLatestOutgoing: Boolean = false,
    isStarred: Boolean = false,
    modifier: Modifier = Modifier
) {
    val semantics = LocalWhatsForkSemantics.current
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PhoneMissed,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = message.body.ifBlank { "Missed call (calls are not supported in WhatsFork)" },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    // 1:1 2026 Material 3 Expressive Google Messages clustered corners (22dp outer, 4dp inner)
    val bubbleShape = RoundedCornerShape(
        topStart = if (!message.fromMe && isClusteredTop) WhatsForkRadii.BubbleInner else WhatsForkRadii.BubbleOuter,
        topEnd = if (message.fromMe && isClusteredTop) WhatsForkRadii.BubbleInner else WhatsForkRadii.BubbleOuter,
        bottomStart = if (!message.fromMe && isClusteredBottom) WhatsForkRadii.BubbleInner else WhatsForkRadii.BubbleOuter,
        bottomEnd = if (message.fromMe && isClusteredBottom) WhatsForkRadii.BubbleInner else WhatsForkRadii.BubbleOuter
    )

    // Latest outgoing cluster uses rich `primary` (like 1000126107.png); earlier outgoing uses soft `primaryContainer`
    val containerColor = when {
        message.isUndecryptable -> MaterialTheme.colorScheme.surfaceContainer
        message.fromMe && isLatestOutgoing -> MaterialTheme.colorScheme.primary
        message.fromMe -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        message.isUndecryptable -> MaterialTheme.colorScheme.onSurfaceVariant
        message.fromMe && isLatestOutgoing -> MaterialTheme.colorScheme.onPrimary
        message.fromMe -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = if (message.fromMe) 56.dp else 14.dp,
                end = if (message.fromMe) 14.dp else 56.dp,
                top = if (isClusteredTop) 1.5.dp else 6.dp,
                bottom = if (message.reactionSummary.isNotBlank()) 6.dp else if (isClusteredBottom) 1.5.dp else 4.dp
            ),
        horizontalAlignment = if (message.fromMe) Alignment.End else Alignment.Start
    ) {
        if (showSenderName && !message.fromMe && !isClusteredTop) {
            Text(
                text = message.senderName,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 14.dp, bottom = 3.dp)
            )
        }

        Surface(
            modifier = Modifier
                .widthIn(min = 48.dp, max = 304.dp)
                .heightIn(min = 40.dp)
                .bouncyPress(0.97f)
                .combinedClickable(
                    onClick = {
                        when {
                            message.isUndecryptable -> onUndecryptableTap()
                            message.outboxStatus == OutboxStatus.FAILED -> onFailedTap()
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
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                if (message.replyToMsgId != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = contentColor.copy(alpha = 0.12f)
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
                                color = contentColor.copy(alpha = 0.82f),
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
                    val localFile = message.mediaPath?.let { File(it) }?.takeIf { it.exists() }

                    if (isImage && localFile != null) {
                        AsyncImage(
                            model = localFile,
                            contentDescription = effectiveLabel,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 240.dp)
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    } else {
                        val ext = (message.fileName ?: effectiveLabel)
                            .substringAfterLast('.', "")
                            .uppercase(Locale.US)
                            .take(4)
                        val isDoc = !isImage && !isVoice && !isVideo
                        val badgeLabel = when {
                            isDoc && ext.isNotBlank() && ext.length <= 4 -> ext
                            isImage -> "IMG"
                            isVideo -> "VID"
                            isVoice -> "AUD"
                            else -> "FILE"
                        }
                        val sizeStr = message.fileLength?.takeIf { it > 0L }?.let { formatFileSize(it) }
                        val actionStatus = when {
                            message.mediaDecryptProgress != null -> "Decrypting…"
                            message.mediaPath == null -> "Tap to download"
                            isVoice -> if (isPlayingVoice) "Playing…" else "Tap to play"
                            else -> "Tap to open"
                        }
                        val metaLine = listOfNotNull(
                            ext.takeIf { isDoc && it.isNotBlank() && it.length <= 4 },
                            sizeStr,
                            actionStatus
                        ).joinToString(" · ")

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = contentColor.copy(alpha = 0.10f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(42.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = contentColor.copy(alpha = 0.16f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        when {
                                            message.mediaDecryptProgress != null -> {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(20.dp),
                                                    strokeWidth = 2.5.dp,
                                                    color = contentColor
                                                )
                                            }
                                            isVoice && message.mediaPath != null -> {
                                                Icon(
                                                    imageVector = if (isPlayingVoice) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = if (isPlayingVoice) "Pause voice note" else "Play voice note",
                                                    modifier = Modifier.size(24.dp),
                                                    tint = contentColor
                                                )
                                            }
                                            isDoc && badgeLabel.length <= 4 -> {
                                                Text(
                                                    text = badgeLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = contentColor
                                                )
                                            }
                                            isVideo -> {
                                                Icon(
                                                    imageVector = Icons.Rounded.Videocam,
                                                    contentDescription = "Video attachment",
                                                    modifier = Modifier.size(22.dp),
                                                    tint = contentColor
                                                )
                                            }
                                            else -> {
                                                Icon(
                                                    imageVector = Icons.Rounded.Description,
                                                    contentDescription = "Attachment",
                                                    modifier = Modifier.size(22.dp),
                                                    tint = contentColor
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = message.fileName?.takeIf { it.isNotBlank() } ?: effectiveLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = contentColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = metaLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = contentColor.copy(alpha = 0.76f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                if (message.mediaPath == null && message.mediaDecryptProgress == null) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = "Download",
                                        modifier = Modifier.size(20.dp),
                                        tint = contentColor.copy(alpha = 0.85f)
                                    )
                                } else if (isVoice) {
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

                val bodyTrimmed = message.body.trim()
                val isRedundantMediaBody = hasMedia && (
                    bodyTrimmed.isEmpty() ||
                    bodyTrimmed.equals(effectiveLabel, ignoreCase = true) ||
                    bodyTrimmed.equals(message.fileName, ignoreCase = true) ||
                    (bodyTrimmed.startsWith("[") && bodyTrimmed.endsWith("]") && bodyTrimmed.length <= 28)
                )

                if (message.isUndecryptable) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Waiting for this message. Tap to retry.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic
                        )
                    }
                } else if (!isRedundantMediaBody && bodyTrimmed.isNotBlank()) {
                    if (hasMedia) {
                        Spacer(Modifier.height(6.dp))
                    }
                    val linkColor = if (message.fromMe && isLatestOutgoing) {
                        contentColor
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    val formattedBody = remember(message.body, linkColor) {
                        buildWhatsAppFormattedText(message.body, linkColor)
                    }
                    Text(
                        text = formattedBody,
                        style = MaterialTheme.typography.bodyLarge.copy(color = contentColor)
                    )
                }

                if (isStarred || message.isEdited) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isStarred) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Starred",
                                tint = contentColor.copy(alpha = 0.75f),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        if (message.isEdited) {
                            Text(
                                text = "Edited",
                                style = MaterialTheme.typography.labelSmall,
                                fontStyle = FontStyle.Italic,
                                color = contentColor.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }
        }

        // Overlapping floating reaction chip
        if (message.reactionSummary.isNotBlank()) {
            Surface(
                modifier = Modifier
                    .offset(y = (-6).dp)
                    .padding(horizontal = 8.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Text(
                    text = message.reactionSummary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        // 1:1 Google Messages external delivery receipt icon right below last outgoing bubble in cluster
        if (message.fromMe && !isClusteredBottom) {
            Row(
                modifier = Modifier.padding(top = 3.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val (icon, tint, label) = when (message.outboxStatus) {
                    OutboxStatus.PENDING -> Triple(Icons.Rounded.AccessTime, MaterialTheme.colorScheme.onSurfaceVariant, "Message pending")
                    OutboxStatus.SENT -> Triple(Icons.Outlined.CheckCircle, MaterialTheme.colorScheme.onSurfaceVariant, "Message sent")
                    OutboxStatus.DELIVERED -> Triple(Icons.Rounded.DoneAll, MaterialTheme.colorScheme.onSurfaceVariant, "Message delivered")
                    OutboxStatus.READ -> Triple(Icons.Rounded.CheckCircle, semantics.receiptRead, "Message read")
                    OutboxStatus.FAILED -> Triple(Icons.Rounded.ErrorOutline, MaterialTheme.colorScheme.error, "Message failed, tap for options")
                }
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier
                        .size(14.dp)
                        .semantics { contentDescription = label },
                    tint = tint
                )
            }
        }
    }
}

private val RichTokenRegex = Regex(
    """(?<url>(?:https?://|www\.)[^\s<>"'\)\]]+)|(?<email>[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,})|(?<mono>`[^`\n]+`)|(?<bold>\*[^*\n]+\*)|(?<italic>_[^_\n]+_)|(?<strike>~[^~\n]+~)""",
    RegexOption.IGNORE_CASE
)

private val StripMarkdownRegex = Regex(
    """(?<=^|[\s(\[\{"'])([*_~`])([^\s*_~`][^\n]*?[^\s*_~`]|[^\s*_~`])\1(?=$|[\s)\]\}"'.,:;!?])"""
)

fun stripWhatsAppMarkdown(raw: String): String {
    if (raw.isEmpty()) return raw
    return StripMarkdownRegex.replace(raw) { it.groupValues[2] }
        .replace(Regex("[\r\n]+"), " ")
        .trim()
}

fun buildWhatsAppFormattedText(raw: String, linkColor: Color): AnnotatedString {
    if (raw.isEmpty()) return AnnotatedString("")
    val matches = RichTokenRegex.findAll(raw).toList()
    if (matches.isEmpty()) return AnnotatedString(raw)

    val linkStyle = TextLinkStyles(
        style = SpanStyle(
            color = linkColor,
            textDecoration = TextDecoration.Underline,
            fontWeight = FontWeight.Medium
        )
    )

    return buildAnnotatedString {
        var cursor = 0
        for (m in matches) {
            val start = m.range.first
            val end = m.range.last + 1
            if (start < cursor) continue
            if (start > cursor) append(raw.substring(cursor, start))

            val token = m.value
            when {
                m.groups["url"] != null -> {
                    val display = token.trimEnd('.', ',', ';', '!', '?')
                    val trailingLen = token.length - display.length
                    val href = if (display.startsWith("http://", ignoreCase = true) ||
                        display.startsWith("https://", ignoreCase = true)
                    ) display else "https://$display"
                    pushLink(LinkAnnotation.Url(url = href, styles = linkStyle))
                    append(display)
                    pop()
                    if (trailingLen > 0) append(token.substring(display.length))
                }
                m.groups["email"] != null -> {
                    pushLink(LinkAnnotation.Url(url = "mailto:$token", styles = linkStyle))
                    append(token)
                    pop()
                }
                m.groups["bold"] != null -> {
                    pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
                    append(token.substring(1, token.length - 1))
                    pop()
                }
                m.groups["italic"] != null -> {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(token.substring(1, token.length - 1))
                    pop()
                }
                m.groups["strike"] != null -> {
                    pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                    append(token.substring(1, token.length - 1))
                    pop()
                }
                m.groups["mono"] != null -> {
                    pushStyle(SpanStyle(fontFamily = FontFamily.Monospace))
                    append(token.substring(1, token.length - 1))
                    pop()
                }
                else -> append(token)
            }
            cursor = end
        }
        if (cursor < raw.length) append(raw.substring(cursor))
    }
}

private fun formatFileSize(bytes: Long): String = when {
    bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}

internal fun formatBubbleTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMs)).lowercase(Locale.getDefault())
}
