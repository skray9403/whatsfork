package com.whatsfork.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.whatsfork.app.ui.theme.LocalReducedMotion
import com.whatsfork.app.ui.theme.WhatsForkRadii
import kotlinx.coroutines.delay

private val GoogleMessagesQuickReactions = listOf("👍", "❤️", "😂", "😮", "😢", "🙏", "🔥")

/**
 * 1:1 Google Messages reaction pill + tonal message action card with Material 3 Expressive
 * spring pop-in animation and staggered emoji entrance.
 */
@Composable
fun CascadingMessageContextMenu(
    caption: String,
    canEdit: Boolean = false,
    canRevoke: Boolean = false,
    onDismiss: () -> Unit,
    onReply: () -> Unit = {},
    onEdit: () -> Unit = {},
    onReact: (String) -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onRevokeForEveryone: () -> Unit = {}
) {
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val pillScale = remember { Animatable(if (reducedMotion) 1f else 0.82f) }
    val cardAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            pillScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }
    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            cardAlpha.animateTo(1f, animationSpec = tween(durationMillis = 160))
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.width(304.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1:1 Google Messages floating quick-reaction pill
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = pillScale.value
                        scaleY = pillScale.value
                        alpha = cardAlpha.value
                    },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GoogleMessagesQuickReactions.forEachIndexed { idx, emoji ->
                        val emojiScale = remember { Animatable(if (reducedMotion) 1f else 0.55f) }
                        LaunchedEffect(Unit) {
                            if (!reducedMotion) {
                                delay(idx * 24L)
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
                }
            }

            Spacer(Modifier.height(10.dp))

            // Material 3 tonal action sheet card
            Surface(
                modifier = Modifier
                    .width(252.dp)
                    .graphicsLayer {
                        alpha = cardAlpha.value
                        scaleX = 0.94f + 0.06f * cardAlpha.value
                        scaleY = 0.94f + 0.06f * cardAlpha.value
                    },
                shape = RoundedCornerShape(WhatsForkRadii.ContextMenu),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    ContextMenuRow(
                        icon = Icons.Rounded.Reply,
                        label = "Reply",
                        onClick = {
                            onReply()
                            onDismiss()
                        }
                    )
                    if (canEdit) {
                        ContextMenuRow(
                            icon = Icons.Rounded.Edit,
                            label = "Edit message",
                            onClick = {
                                onEdit()
                                onDismiss()
                            }
                        )
                    }
                    ContextMenuRow(
                        icon = Icons.Rounded.ContentCopy,
                        label = "Copy text",
                        onClick = {
                            onCopy()
                            onDismiss()
                        }
                    )
                    ContextMenuRow(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Delete for me",
                        isDestructive = true,
                        onClick = {
                            onDelete()
                            onDismiss()
                        }
                    )
                    if (canRevoke) {
                        ContextMenuRow(
                            icon = Icons.Rounded.DeleteForever,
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
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = tint
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = tint,
            modifier = Modifier.weight(1f)
        )
    }
}
