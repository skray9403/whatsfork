package com.whatsfork.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Yumeiro-style compact, theme-aware, reactive 3-tab floating capsule dock
 * paired with a detached 60dp circular action FAB on the right.
 *
 * Rendered consistently across Chats, Status, and Settings with generous
 * outer padding so drop shadows are never clipped into rectangles.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WhatsForkFloatingDock(
    activeTab: RootTab,
    onSelectTab: (RootTab) -> Unit,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    // 100% opaque solid Material 3 dock surface (zero glassy alpha, zero border stroke)
    val dockBg = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val fabIcon = when (activeTab) {
        RootTab.CHATS -> Icons.Outlined.ChatBubbleOutline
        RootTab.STATUS -> Icons.Rounded.Edit
        RootTab.SETTINGS -> Icons.Rounded.Search
    }
    val fabContentDesc = when (activeTab) {
        RootTab.CHATS -> "Start chat"
        RootTab.STATUS -> "New status"
        RootTab.SETTINGS -> "Search"
    }
    val fabBg = when (activeTab) {
        RootTab.CHATS, RootTab.STATUS -> MaterialTheme.colorScheme.secondaryContainer
        RootTab.SETTINGS -> dockBg
    }
    val fabTint = when (activeTab) {
        RootTab.CHATS, RootTab.STATUS -> MaterialTheme.colorScheme.onSecondaryContainer
        RootTab.SETTINGS -> MaterialTheme.colorScheme.onSurface
    }

    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 16.dp, start = 16.dp, end = 16.dp, top = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .wrapContentWidth()
                    .height(60.dp),
                shape = RoundedCornerShape(999.dp),
                color = dockBg,
                shadowElevation = if (isDark) 10.dp else 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DockTabItem(
                        label = "Chats",
                        selectedIcon = Icons.Rounded.ChatBubble,
                        unselectedIcon = Icons.Outlined.ChatBubbleOutline,
                        selected = activeTab == RootTab.CHATS,
                        onClick = { onSelectTab(RootTab.CHATS) }
                    )
                    DockTabItem(
                        label = "Status",
                        selectedIcon = Icons.Rounded.DonutLarge,
                        unselectedIcon = Icons.Outlined.DonutLarge,
                        selected = activeTab == RootTab.STATUS,
                        onClick = { onSelectTab(RootTab.STATUS) }
                    )
                    DockTabItem(
                        label = "Settings",
                        selectedIcon = Icons.Rounded.Settings,
                        unselectedIcon = Icons.Outlined.Settings,
                        selected = activeTab == RootTab.SETTINGS,
                        onClick = { onSelectTab(RootTab.SETTINGS) }
                    )
                }
            }

            // Detached 60dp circular action FAB (matches YumeiroFloatingDock)
            val fabInteraction = remember { MutableInteractionSource() }
            val fabPressed by fabInteraction.collectIsPressedAsState()
            val fabScale by animateFloatAsState(
                targetValue = if (fabPressed) 0.88f else 1f,
                animationSpec = spatialSpec,
                label = "dock_fab_scale"
            )
            Surface(
                modifier = Modifier
                    .size(60.dp)
                    .graphicsLayer {
                        scaleX = fabScale
                        scaleY = fabScale
                    }
                    .semantics { contentDescription = fabContentDesc },
                shape = CircleShape,
                color = fabBg,
                shadowElevation = if (isDark) 10.dp else 6.dp,
                onClick = onActionClick,
                interactionSource = fabInteraction
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = fabIcon,
                        contentDescription = null,
                        tint = fabTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DockTabItem(
    label: String,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "dock_item_scale_$label"
    )
    val pillColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "dock_pill_color_$label"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "dock_content_color_$label"
    )
    val hPad by animateDpAsState(
        targetValue = if (selected) 16.dp else 12.dp,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "dock_hpad_$label"
    )

    Box(
        modifier = Modifier
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(999.dp))
            .background(pillColor)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = hPad),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            AnimatedVisibility(
                visible = selected,
                enter = expandHorizontally(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()) +
                    fadeIn(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = shrinkHorizontally(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()) +
                    fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = label,
                        color = contentColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
