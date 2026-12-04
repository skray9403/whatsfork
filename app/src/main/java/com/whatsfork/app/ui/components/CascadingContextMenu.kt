package com.whatsfork.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.whatsfork.app.ui.theme.LocalReducedMotion
import com.whatsfork.app.ui.theme.WhatsForkRadii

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
    var submenuOpen by remember { mutableStateOf(false) }
    val reducedMotion = LocalReducedMotion.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (submenuOpen) 90f else 0f,
        animationSpec = if (reducedMotion) tween(0) else tween(160),
        label = "chevronRot"
    )

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier.width(248.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (submenuOpen) 0.42f else 1f),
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
                    ContextMenuRow(
                        icon = Icons.Rounded.Mood,
                        label = "React",
                        trailingChevronRotation = chevronRotation,
                        onClick = { submenuOpen = true }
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

            if (submenuOpen) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 28.dp),
                    shape = RoundedCornerShape(WhatsForkRadii.ContextMenu),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 16.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        ContextMenuRow(
                            icon = Icons.Rounded.Mood,
                            label = "React",
                            trailingChevronRotation = 90f,
                            onClick = { submenuOpen = false }
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            listOf("👍", "❤️", "😂", "🔥", "😮", "🙏").take(4).forEach { emoji ->
                                Surface(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clickable {
                                            onReact(emoji)
                                            onDismiss()
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = emoji,
                                            style = MaterialTheme.typography.titleLarge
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
}

@Composable
private fun ContextMenuRow(
    icon: ImageVector,
    label: String,
    isDestructive: Boolean = false,
    trailingChevronRotation: Float? = null,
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
        if (trailingChevronRotation != null) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = trailingChevronRotation },
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
