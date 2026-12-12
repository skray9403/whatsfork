package com.whatsfork.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.outlined.AddReaction
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.whatsfork.app.ui.theme.GoogleMessagesMotion
import com.whatsfork.app.ui.theme.LocalReducedMotion
import com.whatsfork.app.ui.theme.WhatsForkRadii
import kotlinx.coroutines.delay

private val GoogleMessagesPrimaryReactions = listOf("👍", "❤️", "😂", "😮", "😢", "😡")
private val GoogleMessagesMoreReactions = listOf("🙏", "🔥", "🎉", "💯", "👏", "🤔")

/**
 * Material 3 Expressive Google Messages long-press overlay:
 * - Intercepts system Back via [BackHandler] so Back dismisses the overlay instead of exiting chat
 * - Floating reaction pill above the highlighted message bubble
 * - Two segmented M3E action capsules (24.dp outer / 6.dp inner, 2.dp gap): primary actions on top,
 *   destructive actions tinted `error` in a separate lower capsule.
 */
@Composable
fun CascadingMessageContextMenu(
    caption: String,
    fromMe: Boolean = true,
    timestampLabel: String = "",
    showPreviewPill: Boolean = true,
    primaryUrl: String? = null,
    canEdit: Boolean = false,
    canRevoke: Boolean = false,
    isStarred: Boolean = false,
    canVotePoll: Boolean = false,
    onDismiss: () -> Unit,
    onOpenLink: ((String) -> Unit)? = null,
    onCopyLink: ((String) -> Unit)? = null,
    onReply: () -> Unit = {},
    onForward: (() -> Unit)? = null,
    onSelect: (() -> Unit)? = null,
    onEdit: () -> Unit = {},
    onToggleStar: (() -> Unit)? = null,
    onVotePoll: (() -> Unit)? = null,
    onReact: (String) -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onRevokeForEveryone: () -> Unit = {},
    onInfo: () -> Unit = {}
) {
    BackHandler(enabled = true, onBack = onDismiss)

    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    var showMoreEmojis by remember { mutableStateOf(false) }

    val pillScale = remember { Animatable(if (reducedMotion) 1f else 0.84f) }
    val overlayAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            pillScale.animateTo(
                targetValue = 1f,
                animationSpec = GoogleMessagesMotion.snappySpring()
            )
        }
    }
    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            overlayAlpha.animateTo(1f, animationSpec = GoogleMessagesMotion.fadeEnterSpec(160))
        }
    }

    val activeEmojis = if (showMoreEmojis) GoogleMessagesMoreReactions else GoogleMessagesPrimaryReactions
    val bubbleAlignment = if (fromMe) Alignment.End else Alignment.Start
    val outlineBorder = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.54f * overlayAlpha.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            horizontalAlignment = bubbleAlignment
        ) {
            // 1. Floating reaction pill
            Surface(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = pillScale.value
                        scaleY = pillScale.value
                        alpha = overlayAlpha.value
                    },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = outlineBorder,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    activeEmojis.forEachIndexed { idx, emoji ->
                        val emojiScale = remember(showMoreEmojis) {
                            Animatable(if (reducedMotion) 1f else 0.55f)
                        }
                        LaunchedEffect(showMoreEmojis) {
                            if (!reducedMotion) {
                                delay(idx * 20L)
                                emojiScale.animateTo(
                                    targetValue = 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .graphicsLayer {
                                    scaleX = emojiScale.value
                                    scaleY = emojiScale.value
                                }
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onReact(emoji)
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = emoji,
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showMoreEmojis = !showMoreEmojis
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddReaction,
                            contentDescription = "More reactions",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            val shouldRenderPreview = showPreviewPill &&
                caption.isNotBlank() &&
                !(caption.startsWith("[") && caption.endsWith("]") && caption.length <= 28)

            if (shouldRenderPreview) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier
                        .widthIn(min = 64.dp, max = 304.dp)
                        .graphicsLayer { alpha = overlayAlpha.value },
                    shape = RoundedCornerShape(WhatsForkRadii.BubbleOuter),
                    color = if (fromMe) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (fromMe) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // 2. M3 Expressive segmented action cards (24.dp outer / 6.dp inner, 2.dp gap)
            Column(
                modifier = Modifier
                    .width(232.dp)
                    .graphicsLayer {
                        alpha = overlayAlpha.value
                        scaleX = 0.94f + 0.06f * overlayAlpha.value
                        scaleY = 0.94f + 0.06f * overlayAlpha.value
                    },
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Top capsule: Primary actions
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(
                        topStart = 24.dp,
                        topEnd = 24.dp,
                        bottomStart = 6.dp,
                        bottomEnd = 6.dp
                    ),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = outlineBorder,
                    shadowElevation = 4.dp
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        if (!primaryUrl.isNullOrBlank() && onOpenLink != null) {
                            ContextMenuRow(
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                label = "Open link",
                                onClick = {
                                    onOpenLink(primaryUrl)
                                    onDismiss()
                                }
                            )
                        }
                        if (!primaryUrl.isNullOrBlank() && onCopyLink != null) {
                            ContextMenuRow(
                                icon = Icons.Rounded.Link,
                                label = "Copy link",
                                onClick = {
                                    onCopyLink(primaryUrl)
                                    onDismiss()
                                }
                            )
                        }
                        ContextMenuRow(
                            icon = Icons.AutoMirrored.Rounded.Reply,
                            label = "Reply",
                            onClick = {
                                onReply()
                                onDismiss()
                            }
                        )
                        if (onForward != null) {
                            ContextMenuRow(
                                icon = Icons.AutoMirrored.Rounded.Send,
                                label = "Forward",
                                onClick = {
                                    onForward()
                                    onDismiss()
                                }
                            )
                        }
                        if (onSelect != null) {
                            ContextMenuRow(
                                icon = Icons.Outlined.CheckCircle,
                                label = "Select",
                                onClick = {
                                    onSelect()
                                    onDismiss()
                                }
                            )
                        }
                        if (canVotePoll && onVotePoll != null) {
                            ContextMenuRow(
                                icon = Icons.Rounded.Poll,
                                label = "Vote on poll",
                                onClick = {
                                    onVotePoll()
                                    onDismiss()
                                }
                            )
                        }
                        ContextMenuRow(
                            icon = Icons.Outlined.ContentCopy,
                            label = "Copy",
                            onClick = {
                                onCopy()
                                onDismiss()
                            }
                        )
                        if (onToggleStar != null) {
                            ContextMenuRow(
                                icon = if (isStarred) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                label = if (isStarred) "Unstar" else "Star",
                                onClick = {
                                    onToggleStar()
                                    onDismiss()
                                }
                            )
                        }
                        if (canEdit) {
                            ContextMenuRow(
                                icon = Icons.Outlined.Edit,
                                label = "Edit",
                                onClick = {
                                    onEdit()
                                    onDismiss()
                                }
                            )
                        }
                        ContextMenuRow(
                            icon = Icons.Outlined.Info,
                            label = "Info",
                            onClick = {
                                onDismiss()
                                onInfo()
                            }
                        )
                    }
                }

                // Bottom capsule: Destructive actions tinted error
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(
                        topStart = 6.dp,
                        topEnd = 6.dp,
                        bottomStart = 24.dp,
                        bottomEnd = 24.dp
                    ),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = outlineBorder,
                    shadowElevation = 4.dp
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        ContextMenuRow(
                            icon = Icons.Outlined.Delete,
                            label = "Delete",
                            isDestructive = true,
                            onClick = {
                                onDelete()
                                onDismiss()
                            }
                        )
                        if (canRevoke) {
                            ContextMenuRow(
                                icon = Icons.Outlined.DeleteForever,
                                label = "Delete for everyone",
                                isDestructive = true,
                                onClick = {
                                    onRevokeForEveryone()
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextMenuRow(
    icon: ImageVector,
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .bouncyPress(0.97f)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = tint
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
