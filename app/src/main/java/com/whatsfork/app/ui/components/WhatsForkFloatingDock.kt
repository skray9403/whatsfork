package com.whatsfork.app.ui.components
import com.whatsfork.app.ui.theme.GoogleMessagesMotion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.whatsfork.app.ui.theme.LocalExpressiveGradients

enum class RootTab(val label: String) {
    CHATS("Chats"),
    STATUS("Updates"),
    SETTINGS("Settings")
}

/**
 * Single-layer, borderless Google Messages-inspired detached floating tab pills (`Chats` + `Updates`).
 * Active tab expands into a tinted Dynamic Color pill (`primaryContainer`) with an outlined icon and
 * Medium-weight label; inactive tab contracts into a neutral 56.dp tonal circle (`surfaceContainerHigh`)
 * with open space between the two elements. Hides smoothly on scroll down (ADNS-style).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WhatsForkFloatingDock(
    activeTab: RootTab,
    onSelectTab: (RootTab) -> Unit,
    onActionClick: () -> Unit = {},
    unreadChatsCount: Int = 0,
    isScrolled: Boolean = false,
    visible: Boolean = true,
    pillModifier: Modifier = Modifier,
    fabModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    val fadeSurface = MaterialTheme.colorScheme.surfaceContainerLowest
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        fadeSurface.copy(alpha = 0.72f),
                        fadeSurface.copy(alpha = 0.96f)
                    )
                )
            )
            .navigationBarsPadding()
            .padding(top = 14.dp, bottom = 10.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                animationSpec = GoogleMessagesMotion.snappySpring(),
                initialOffsetY = { it + 48 }
            ) + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
            exit = slideOutVertically(
                animationSpec = GoogleMessagesMotion.snappySpring(),
                targetOffsetY = { it + 48 }
            ) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
        ) {
            Row(
                modifier = pillModifier,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DetachedDockTabPill(
                    label = "Chats",
                    icon = if (activeTab == RootTab.CHATS) Icons.Rounded.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                    selected = activeTab == RootTab.CHATS,
                    badgeCount = unreadChatsCount,
                    isDark = isDark,
                    onClick = { onSelectTab(RootTab.CHATS) }
                )
                DetachedDockTabPill(
                    label = "Updates",
                    icon = if (activeTab == RootTab.STATUS) Icons.Rounded.DonutLarge else Icons.Outlined.DonutLarge,
                    selected = activeTab == RootTab.STATUS,
                    badgeCount = 0,
                    isDark = isDark,
                    onClick = { onSelectTab(RootTab.STATUS) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DetachedDockTabPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Int,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val expressiveGradients = LocalExpressiveGradients.current
    val haptic = LocalHapticFeedback.current

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = GoogleMessagesMotion.snappySpring(),
        label = "dock_pill_scale_$label"
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = GoogleMessagesMotion.effectsSpring(),
        label = "dock_pill_bg_$label"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = GoogleMessagesMotion.effectsSpring(),
        label = "dock_pill_fg_$label"
    )
    val hPad by animateDpAsState(
        targetValue = if (selected) 20.dp else 0.dp,
        animationSpec = GoogleMessagesMotion.effectsSpring(),
        label = "dock_pill_hpad_$label"
    )

    Box(
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    ) {
        val usePillGradient = selected && expressiveGradients
        val pillGradientBrush = if (usePillGradient) {
            Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primaryContainer,
                    lerp(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.tertiaryContainer, 0.38f)
                )
            )
        } else {
            null
        }
        val specularBorder = if (usePillGradient) {
            BorderStroke(
                width = 0.75.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = if (isDark) 0.24f else 0.16f),
                        Color.Transparent
                    )
                )
            )
        } else {
            null
        }
        Surface(
            modifier = Modifier
                .height(56.dp)
                .widthIn(min = 56.dp)
                .semantics {
                    contentDescription = if (badgeCount > 0) "$label tab, $badgeCount unread" else "$label tab"
                    this.selected = selected
                },
            shape = CircleShape,
            color = if (usePillGradient) Color.Transparent else containerColor,
            border = specularBorder,
            shadowElevation = if (isDark) 2.dp else 1.dp
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .then(if (pillGradientBrush != null) Modifier.background(pillGradientBrush) else Modifier)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = {
                            if (!selected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onClick()
                        }
                    )
                    .padding(horizontal = hPad.coerceAtLeast(0.dp)),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(22.dp)
                    )
                    AnimatedVisibility(
                        visible = selected,
                        enter = expandHorizontally(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) +
                            fadeIn(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
                        exit = shrinkHorizontally(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) +
                            fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec())
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = label,
                                color = contentColor,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.1.sp,
                                maxLines = 1
                            )
                        }
                    }
                    if (badgeCount > 0 && selected) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            modifier = Modifier.heightIn(min = 18.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
        if (badgeCount > 0 && !selected) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .heightIn(min = 18.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 1.dp
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
