package com.whatsfork.app.ui.components
import androidx.compose.foundation.clickable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.rounded.Image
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import com.whatsfork.app.util.ContactPhoneFormatter
import com.whatsfork.app.util.LinkPreviewData
import com.whatsfork.app.util.LinkPreviewFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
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
import com.whatsfork.app.util.FastTimeFormatter
import java.util.Locale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import com.whatsfork.app.ui.theme.LocalExpressiveGradients
import android.media.ExifInterface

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
    voiceProgress: Float = 0f,
    voicePlaybackSpeed: Float = 1f,
    onCycleVoiceSpeed: (() -> Unit)? = null,
    onSeekVoice: ((Float) -> Unit)? = null,
    quotedMessage: MessageEntity? = null,
    showSenderName: Boolean = false,
    senderAvatarPath: String? = null,
    onRequestSenderAvatar: (() -> Unit)? = null,
    isLatestOutgoing: Boolean = false,
    isStarred: Boolean = false,
    isMultiSelected: Boolean = false,
    linkPreviewsEnabled: Boolean = true,
    onDoubleTapReact: (() -> Unit)? = null,
    onQuotedReplyTap: (() -> Unit)? = null,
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

    // Consistent outgoing bubble colors: document/media attachments always share primaryContainer
    // so PDFs never randomly flip dark vs light in the same conversation.
    val isDocumentOrMediaAttachment = !message.mediaType.isNullOrBlank() || !message.fileName.isNullOrBlank()
    val useRichPrimary = message.fromMe && isLatestOutgoing && !isDocumentOrMediaAttachment
    val containerColor = when {
        message.isUndecryptable -> MaterialTheme.colorScheme.surfaceContainer
        useRichPrimary -> MaterialTheme.colorScheme.primary
        message.fromMe -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        message.isUndecryptable -> MaterialTheme.colorScheme.onSurfaceVariant
        useRichPrimary -> MaterialTheme.colorScheme.onPrimary
        message.fromMe -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    val isIncomingGroup = showSenderName && !message.fromMe
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val senderKey = message.senderJid.ifBlank { message.senderName }
    val senderColor = remember(senderKey, isDarkSurface) {
        groupSenderAccentColor(senderKey, isDarkSurface)
    }
    val formattedSenderName = remember(message.senderName, message.senderJid) {
        ContactPhoneFormatter.formatChatTitle(message.senderName, message.senderJid)
    }
    if (isIncomingGroup && !isClusteredBottom && onRequestSenderAvatar != null) {
        LaunchedEffect(senderKey) { onRequestSenderAvatar() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isMultiSelected) {
                    Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                } else {
                    Modifier
                }
            )
            .padding(
                start = if (message.fromMe) 56.dp else if (isIncomingGroup) 10.dp else 14.dp,
                end = if (message.fromMe) 14.dp else 56.dp,
                top = if (isClusteredTop) 1.5.dp else if (isIncomingGroup) 8.dp else 6.dp,
                bottom = if (message.reactionSummary.isNotBlank()) 6.dp else if (isClusteredBottom) 1.5.dp else 4.dp
            ),
        horizontalAlignment = if (message.fromMe) Alignment.End else Alignment.Start
    ) {
        if (isIncomingGroup && !isClusteredTop) {
            Text(
                text = formattedSenderName,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = senderColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 48.dp, bottom = 3.dp)
            )
        }

        val isSticker = message.mediaType == "sticker"
        val isImage = message.mediaType == "image" || isSticker
        val isVoice = message.mediaType == "voice" || message.mediaType == "audio"
        val isVideo = message.mediaType == "video"
        val isVisualMedia = hasMedia && (isImage || isVideo)
        val localFile = remember(message.mediaPath) {
            message.mediaPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
        }

        val bodyTrimmed = message.body.trim()
        val isRedundantMediaBody = hasMedia && (
            bodyTrimmed.isEmpty() ||
            bodyTrimmed.equals(effectiveLabel, ignoreCase = true) ||
            bodyTrimmed.equals(message.fileName, ignoreCase = true) ||
            (bodyTrimmed.startsWith("[") && bodyTrimmed.endsWith("]") && bodyTrimmed.length <= 28)
        )
        val showCaptionOrText = !message.isUndecryptable && !isRedundantMediaBody && bodyTrimmed.isNotBlank()
        val isDocOnly = hasMedia && !isVisualMedia && !isVoice && !showCaptionOrText && message.replyToMsgId == null

        val isFramelessSticker = isSticker && localFile != null && !showCaptionOrText && message.replyToMsgId == null
        val effectiveContainerColor = when {
            isFramelessSticker -> Color.Transparent
            isDocOnly -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> containerColor
        }
        val effectiveContentColor = if (isDocOnly) {
            MaterialTheme.colorScheme.onSurface
        } else {
            contentColor
        }

        val mediaAspectRatio = remember(localFile?.absolutePath, isImage) {
            if (localFile != null && isImage) {
                decodeImageAspectRatio(localFile)
            } else {
                null
            }
        }
        var videoThumbState by remember(localFile?.absolutePath, isVideo) {
            mutableStateOf<Pair<Bitmap, Float>?>(null)
        }
        if (localFile != null && isVideo) {
            LaunchedEffect(localFile.absolutePath) {
                videoThumbState = withContext(Dispatchers.IO) {
                    extractVideoThumbnailAndAspect(localFile)
                }
            }
        }
        val effectiveAspectRatio = (mediaAspectRatio ?: videoThumbState?.second)?.coerceIn(0.45f, 2.20f)
        // Compute exact aspect-preserving (width, height) within max bounds so portrait stays tall
        // and landscape stays wide without distortion or uniform box sizing.
        val (visualTargetWidth, visualTargetHeight) = remember(effectiveAspectRatio) {
            if (effectiveAspectRatio == null) {
                236.dp to 176.dp
            } else {
                val maxW = 280f
                val maxH = 360f
                val minW = 148f
                val minH = 118f
                var w = maxW
                var h = w / effectiveAspectRatio
                if (h > maxH) {
                    h = maxH
                    w = h * effectiveAspectRatio
                }
                if (w < minW) {
                    w = minW
                    h = (w / effectiveAspectRatio).coerceAtMost(maxH)
                }
                if (h < minH) {
                    h = minH
                    w = (h * effectiveAspectRatio).coerceAtMost(maxW)
                }
                w.dp to h.dp
            }
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = if (message.fromMe) Arrangement.End else Arrangement.Start
        ) {
            if (isIncomingGroup) {
                if (!isClusteredBottom) {
                    val avatarFile = remember(senderAvatarPath) {
                        senderAvatarPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
                    }
                    Surface(
                        modifier = Modifier.size(32.dp),
                        shape = CircleShape,
                        color = senderColor.copy(alpha = if (isDarkSurface) 0.24f else 0.16f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (avatarFile != null) {
                                AsyncImage(
                                    model = avatarFile,
                                    contentDescription = formattedSenderName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = formattedSenderName.firstOrNull { it.isLetterOrDigit() }
                                        ?.uppercaseChar()?.toString() ?: "?",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = senderColor
                                )
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.size(32.dp))
                }
                Spacer(Modifier.width(8.dp))
            }
        Surface(
            modifier = Modifier
                .widthIn(
                    min = when {
                        isVisualMedia -> 140.dp
                        isDocOnly -> 160.dp
                        else -> 48.dp
                    },
                    max = when {
                        isVisualMedia -> visualTargetWidth
                        isDocOnly -> 244.dp
                        else -> if (isIncomingGroup) 272.dp else 304.dp
                    }
                )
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
                    },
                    onDoubleClick = onDoubleTapReact?.let { react ->
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            react()
                        }
                    }
                ),
            shape = bubbleShape,
            color = if (LocalExpressiveGradients.current && message.fromMe && !message.isUndecryptable && !isVisualMedia && !isSticker) {
                Color.Transparent
            } else {
                effectiveContainerColor
            },
            contentColor = effectiveContentColor
        ) {
            val useExpressiveGradient = LocalExpressiveGradients.current &&
                message.fromMe && !message.isUndecryptable && !isVisualMedia && !isSticker
            val bubbleGradientBrush = if (useExpressiveGradient) {
                val start = effectiveContainerColor
                val end = if (useRichPrimary) {
                    lerp(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, 0.28f)
                } else {
                    lerp(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.tertiaryContainer, 0.35f)
                }
                Brush.linearGradient(colors = listOf(start, end))
            } else {
                null
            }
            Column(
                modifier = Modifier
                    .then(if (bubbleGradientBrush != null) Modifier.background(bubbleGradientBrush) else Modifier)
                    .padding(
                        horizontal = if (isVisualMedia || isDocOnly) 0.dp else 16.dp,
                        vertical = if (isVisualMedia || isDocOnly) 0.dp else 10.dp
                    )
            ) {
                if (message.replyToMsgId != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = if (isVisualMedia) 8.dp else 0.dp,
                                end = if (isVisualMedia) 8.dp else 0.dp,
                                top = if (isVisualMedia) 8.dp else 0.dp,
                                bottom = 6.dp
                            )
                            .then(
                                if (onQuotedReplyTap != null) {
                                    Modifier.clickable(onClick = onQuotedReplyTap)
                                } else {
                                    Modifier
                                }
                            ),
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
                    val sizeStr = message.fileLength?.takeIf { it > 0L }?.let { formatFileSize(it) }
                    val isBusy = message.mediaDecryptProgress != null ||
                        (message.fromMe && message.outboxStatus == OutboxStatus.PENDING)

                    if (isVisualMedia) {
                        // Aspect-ratio-aware edge-to-edge media canvas (portrait stays tall, landscape stays wide)
                        val visualBoxMod = when {
                            isSticker -> Modifier.size(160.dp)
                            else -> Modifier
                                .width(visualTargetWidth)
                                .height(visualTargetHeight)
                        }
                        Box(
                            modifier = visualBoxMod
                                .background(
                                    when {
                                        isSticker && localFile != null -> Color.Transparent
                                        localFile != null -> Color.Black.copy(alpha = 0.08f)
                                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (localFile != null && isImage) {
                                AsyncImage(
                                    model = localFile,
                                    contentDescription = effectiveLabel,
                                    contentScale = if (isSticker) ContentScale.Fit else ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (localFile != null && isVideo) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val vThumb = videoThumbState?.first
                                    if (vThumb != null) {
                                        Image(
                                            bitmap = vThumb.asImageBitmap(),
                                            contentDescription = effectiveLabel,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Surface(
                                        modifier = Modifier.size(56.dp),
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.56f)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Play video",
                                                tint = Color.White,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                    }
                                    if (sizeStr != null) {
                                        Surface(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(10.dp),
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.56f)
                                        ) {
                                            Text(
                                                text = "Video · $sizeStr",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                // Sleek frosted 4:3 visual media placeholder (never a document card!)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(176.dp)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Image,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f),
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                        shadowElevation = 2.dp
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (message.mediaDecryptProgress != null) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = "Loading…",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.Download,
                                                    contentDescription = "Download media",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = listOfNotNull(
                                                        if (isVideo) "Video" else "Photo",
                                                        sizeStr
                                                    ).joinToString(" · "),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Bottom-right circular upload/download progress ring over visual media
                            if (localFile != null && isBusy) {
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                        .size(32.dp),
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.56f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Single-layer sleek M3E document / voice card (zero double-nested grey boxes!)
                        val ext = (message.fileName ?: effectiveLabel)
                            .substringAfterLast('.', "")
                            .uppercase(Locale.US)
                            .take(4)
                        val isDoc = !isVoice
                        val badgeLabel = when {
                            isDoc && ext.isNotBlank() && ext.length <= 4 -> ext
                            isVoice -> "AUD"
                            else -> "FILE"
                        }
                        val metaLine = when {
                            message.mediaDecryptProgress != null -> "Downloading…"
                            isVoice -> if (isPlayingVoice) "Playing…" else (sizeStr ?: "Voice note")
                            !sizeStr.isNullOrBlank() -> sizeStr
                            else -> ext.takeIf { it.isNotBlank() } ?: "Document"
                        }
                        val docIconBg = if (isDocOnly) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            effectiveContentColor.copy(alpha = 0.14f)
                        }
                        val docIconFg = if (isDocOnly) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            effectiveContentColor
                        }

                        Row(
                            modifier = Modifier
                                .padding(
                                    horizontal = if (isDocOnly) 12.dp else 0.dp,
                                    vertical = if (isDocOnly) 11.dp else 2.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.size(40.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = docIconBg
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when {
                                        message.mediaDecryptProgress != null -> {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = docIconFg
                                            )
                                        }
                                        isVoice && message.mediaPath != null -> {
                                            Icon(
                                                imageVector = if (isPlayingVoice) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (isPlayingVoice) "Pause voice note" else "Play voice note",
                                                modifier = Modifier.size(22.dp),
                                                tint = docIconFg
                                            )
                                        }
                                        else -> {
                                            Icon(
                                                imageVector = Icons.Rounded.Description,
                                                contentDescription = "Attachment",
                                                modifier = Modifier.size(21.dp),
                                                tint = docIconFg
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.widthIn(min = if (isVoice) 116.dp else 0.dp, max = 164.dp)) {
                                Text(
                                    text = message.fileName?.takeIf { it.isNotBlank() } ?: effectiveLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = effectiveContentColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isVoice) {
                                    val barHeights = remember(message.clientMsgId) {
                                        val seed = message.clientMsgId.hashCode()
                                        List(24) { idx ->
                                            val h = ((seed * 31 + idx * 17) xor (idx * 53)) and 0x7FFFFFFF
                                            val wave = kotlin.math.sin(idx * 0.45) * 0.25 + 0.5
                                            ((h % 100) / 140f + wave.toFloat() * 0.55f).coerceIn(0.2f, 1f)
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(26.dp)
                                            .pointerInput(isPlayingVoice, onSeekVoice) {
                                                detectTapGestures { offset ->
                                                    if (isPlayingVoice && onSeekVoice != null && size.width > 0) {
                                                        onSeekVoice((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                                                    }
                                                }
                                            },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        barHeights.forEachIndexed { idx, frac ->
                                            val barProgress = (idx + 1f) / barHeights.size.toFloat()
                                            val filled = isPlayingVoice && barProgress <= voiceProgress
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height((5f + frac * 17f).dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (filled) effectiveContentColor
                                                        else effectiveContentColor.copy(alpha = 0.28f)
                                                    )
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.height(1.dp))
                                }
                                Text(
                                    text = metaLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = effectiveContentColor.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isVoice) {
                                Spacer(Modifier.width(10.dp))
                                if (isPlayingVoice && onCycleVoiceSpeed != null) {
                                    val speedLabel = when {
                                        voicePlaybackSpeed >= 1.9f -> "2x"
                                        voicePlaybackSpeed >= 1.4f -> "1.5x"
                                        else -> "1x"
                                    }
                                    Surface(
                                        onClick = onCycleVoiceSpeed,
                                        shape = CircleShape,
                                        color = effectiveContentColor.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = speedLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = effectiveContentColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = effectiveContentColor
                                    )
                                }
                            }
                        }
                    }
                }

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
                } else if (showCaptionOrText) {
                    val linkColor = if (message.fromMe && isLatestOutgoing) {
                        contentColor
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    val formattedBody = remember(message.body, linkColor) {
                        buildWhatsAppFormattedText(message.body, linkColor)
                    }
                    val uriHandler = LocalUriHandler.current
                    var textLayoutResult by remember(message.clientMsgId, message.body) {
                        mutableStateOf<TextLayoutResult?>(null)
                    }
                    Text(
                        text = formattedBody,
                        style = MaterialTheme.typography.bodyLarge.copy(color = contentColor),
                        onTextLayout = { textLayoutResult = it },
                        modifier = Modifier
                            .padding(
                                horizontal = if (isVisualMedia) 14.dp else 0.dp,
                                vertical = if (isVisualMedia) 9.dp else 0.dp
                            )
                            .pointerInput(formattedBody, message.clientMsgId, onDoubleTapReact) {
                                detectTapGestures(
                                    onDoubleTap = onDoubleTapReact?.let { react ->
                                        {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            react()
                                        }
                                    },
                                    onTap = { pos ->
                                        val offset = textLayoutResult?.getOffsetForPosition(pos)
                                        val url = offset?.let { off ->
                                            formattedBody.getStringAnnotations(tag = "URL", start = off, end = off)
                                                .firstOrNull()?.item
                                        }
                                        if (url != null) {
                                            runCatching { uriHandler.openUri(url) }
                                        } else {
                                            when {
                                                message.isUndecryptable -> onUndecryptableTap()
                                                message.outboxStatus == OutboxStatus.FAILED -> onFailedTap()
                                                hasMedia -> onMediaTap()
                                                else -> onBubbleTapOrLongPress()
                                            }
                                        }
                                    },
                                    onLongPress = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onBubbleTapOrLongPress()
                                    }
                                )
                            }
                    )
                    if (linkPreviewsEnabled && !hasMedia) {
                        val previewUrl = remember(message.body) { LinkPreviewFetcher.extractFirstHttpUrl(message.body) }
                        if (previewUrl != null) {
                            var previewData by remember(previewUrl) {
                                mutableStateOf<LinkPreviewData?>(LinkPreviewFetcher.getCached(previewUrl))
                            }
                            LaunchedEffect(previewUrl) {
                                if (previewData == null) {
                                    previewData = LinkPreviewFetcher.fetch(previewUrl)
                                }
                            }
                            previewData?.let { preview ->
                                Spacer(Modifier.height(6.dp))
                                Surface(
                                    onClick = { runCatching { uriHandler.openUri(preview.url) } },
                                    shape = RoundedCornerShape(14.dp),
                                    color = contentColor.copy(alpha = 0.10f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = preview.domain,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = contentColor.copy(alpha = 0.72f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = preview.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = contentColor,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!preview.description.isNullOrBlank()) {
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = preview.description,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = contentColor.copy(alpha = 0.78f),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (!preview.imageUrl.isNullOrBlank()) {
                                            Spacer(Modifier.width(10.dp))
                                            AsyncImage(
                                                model = preview.imageUrl,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(52.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isStarred || message.isEdited) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(
                                start = if (isVisualMedia || isDocOnly) 12.dp else 0.dp,
                                end = if (isVisualMedia || isDocOnly) 12.dp else 0.dp,
                                top = 2.dp,
                                bottom = if (isVisualMedia || isDocOnly) 6.dp else 0.dp
                            ),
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
                    OutboxStatus.PENDING -> Triple(Icons.Rounded.AccessTime, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.90f), "Message pending")
                    OutboxStatus.SENT -> Triple(Icons.Outlined.CheckCircle, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.92f), "Message sent")
                    OutboxStatus.DELIVERED -> Triple(Icons.Rounded.DoneAll, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.95f), "Message delivered")
                    OutboxStatus.READ -> Triple(Icons.Rounded.CheckCircle, MaterialTheme.colorScheme.primary, "Message read")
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

    val linkSpanStyle = SpanStyle(
        color = linkColor,
        textDecoration = TextDecoration.Underline,
        fontWeight = FontWeight.Medium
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
                    pushStringAnnotation(tag = "URL", annotation = href)
                    pushStyle(linkSpanStyle)
                    append(display)
                    pop()
                    pop()
                    if (trailingLen > 0) append(token.substring(display.length))
                }
                m.groups["email"] != null -> {
                    pushStringAnnotation(tag = "URL", annotation = "mailto:$token")
                    pushStyle(linkSpanStyle)
                    append(token)
                    pop()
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

internal fun formatBubbleTime(timestampMs: Long): String =
    FastTimeFormatter.formatTime12hLower(timestampMs)

fun extractFirstUrl(raw: String): String? {
    if (raw.isBlank()) return null
    val match = RichTokenRegex.findAll(raw).firstOrNull { it.groups["url"] != null } ?: return null
    val display = match.value.trimEnd('.', ',', ';', '!', '?')
    return if (display.startsWith("http://", ignoreCase = true) ||
        display.startsWith("https://", ignoreCase = true)
    ) display else "https://$display"
}


private fun decodeImageAspectRatio(file: File): Float? = runCatching {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, opts)
    var w = opts.outWidth
    var h = opts.outHeight
    if (w <= 0 || h <= 0) return@runCatching null
    val orientation = runCatching {
        ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    val rotated = orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
        orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
        orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
        orientation == ExifInterface.ORIENTATION_TRANSVERSE
    if (rotated) {
        val tmp = w; w = h; h = tmp
    }
    w.toFloat() / h.toFloat()
}.getOrNull()

private fun extractVideoThumbnailAndAspect(file: File): Pair<Bitmap, Float>? = runCatching {
    val mmr = MediaMetadataRetriever()
    try {
        mmr.setDataSource(file.absolutePath)
        val bmp = mmr.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return@runCatching null
        val metaW = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
        val metaH = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
        val rotation = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        var w = if (metaW != null && metaW > 0) metaW else bmp.width
        var h = if (metaH != null && metaH > 0) metaH else bmp.height
        if (rotation == 90 || rotation == 270) {
            val tmp = w; w = h; h = tmp
        }
        val ratio = if (w > 0 && h > 0) w.toFloat() / h.toFloat() else 16f / 9f
        bmp to ratio
    } finally {
        runCatching { mmr.release() }
    }
}.getOrNull()

private fun groupSenderAccentColor(key: String, isDark: Boolean): Color {
    val lightPalette = listOf(
        Color(0xFF007B83), // Teal (Google Messages "John")
        Color(0xFF9334E6), // Purple (Google Messages "Danielle Holmes")
        Color(0xFF188038), // Green (Google Messages "Mike Fischer")
        Color(0xFFD93025), // Coral Red
        Color(0xFF1A73E8), // Google Blue
        Color(0xFFE37400), // Deep Amber
        Color(0xFFD01884), // Magenta
        Color(0xFF3F51B5), // Indigo
    )
    val darkPalette = listOf(
        Color(0xFF4DD0E1), // Light Teal
        Color(0xFFD0A9F5), // Soft Purple
        Color(0xFF81C995), // Soft Green
        Color(0xFFF28B82), // Soft Coral
        Color(0xFF8AB4F8), // Soft Blue
        Color(0xFFFDD663), // Warm Amber
        Color(0xFFFF8BCB), // Soft Pink
        Color(0xFFA8C7FA), // Periwinkle
    )
    val palette = if (isDark) darkPalette else lightPalette
    val idx = (key.hashCode() and 0x7fffffff) % palette.size
    return palette[idx]
}
