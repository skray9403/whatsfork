package com.whatsfork.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.whatsfork.app.ui.theme.LocalReducedMotion
import kotlin.math.max
import kotlin.math.min

enum class RootTab(val label: String) {
    CHATS("Chats"),
    STATUS("Status"),
    SETTINGS("Settings")
}

data class DockSpec(
    val leftW: Float,
    val leftGap: Float,
    val centerW: Float,
    val rightGap: Float,
    val rightW: Float,
    val leftIconMorph: Float,
    val isRoot: Boolean,
    val centerTitle: String = "",
    val showFab: Boolean = false
)

fun lerpDockSpec(a: DockSpec, b: DockSpec, t: Float): DockSpec {
    val p = t.coerceIn(0f, 1f)
    return DockSpec(
        leftW = lerp(a.leftW, b.leftW, p),
        leftGap = lerp(a.leftGap, b.leftGap, p),
        centerW = lerp(a.centerW, b.centerW, p),
        rightGap = lerp(a.rightGap, b.rightGap, p),
        rightW = lerp(a.rightW, b.rightW, p),
        leftIconMorph = lerp(a.leftIconMorph, b.leftIconMorph, p),
        isRoot = if (p < 0.5f) a.isRoot else b.isRoot,
        centerTitle = if (p < 0.5f) a.centerTitle else b.centerTitle,
        showFab = if (p < 0.5f) a.showFab else b.showFab
    )
}

object WhatsForkDockSpecs {
    fun root(tab: RootTab): DockSpec = DockSpec(
        leftW = 0f,
        leftGap = 0f,
        centerW = if (tab == RootTab.SETTINGS) 324f else 260f,
        rightGap = if (tab == RootTab.SETTINGS) 0f else 8f,
        rightW = if (tab == RootTab.SETTINGS) 0f else 56f,
        leftIconMorph = 0f,
        isRoot = true,
        showFab = tab != RootTab.SETTINGS
    )

    fun subPage(title: String, hasRightAction: Boolean): DockSpec = DockSpec(
        leftW = 52f,
        leftGap = 8f,
        centerW = if (hasRightAction) 204f else 264f,
        rightGap = if (hasRightAction) 8f else 0f,
        rightW = if (hasRightAction) 52f else 0f,
        leftIconMorph = 0f,
        isRoot = false,
        centerTitle = title,
        showFab = false
    )
}

@Composable
fun ZeroSumMorphingDock(
    currentSpec: DockSpec,
    previousSpec: DockSpec,
    predictiveBackProgress: Float,
    activeTab: RootTab,
    isScrolled: Boolean,
    visible: Boolean,
    onTabSelected: (RootTab) -> Unit,
    onFabClick: () -> Unit,
    onBackClick: () -> Unit,
    onRightActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val effectiveSpec = if (predictiveBackProgress > 0f) {
        lerpDockSpec(currentSpec, previousSpec, predictiveBackProgress)
    } else {
        currentSpec
    }

    val dockSpring = if (reducedMotion) {
        tween<Float>(durationMillis = 0)
    } else {
        spring(dampingRatio = 0.95f, stiffness = 920f)
    }

    val leftW by animateFloatAsState(effectiveSpec.leftW, dockSpring, label = "leftW")
    val leftGap by animateFloatAsState(effectiveSpec.leftGap, dockSpring, label = "leftGap")
    val centerW by animateFloatAsState(effectiveSpec.centerW, dockSpring, label = "centerW")
    val rightGap by animateFloatAsState(effectiveSpec.rightGap, dockSpring, label = "rightGap")
    val rightW by animateFloatAsState(effectiveSpec.rightW, dockSpring, label = "rightW")

    // Safari-style 0.86x scroll compaction on root tabs keeping full text labels
    val targetScale = if (effectiveSpec.isRoot && isScrolled) 0.86f else 1f
    val dockScale by animateFloatAsState(targetScale, dockSpring, label = "dockScale")
    val dockVisibilityAlpha by animateFloatAsState(
        if (visible) 1f else 0f,
        if (reducedMotion) tween(0) else tween(150),
        label = "dockAlpha"
    )
    val dockTranslateY by animateFloatAsState(
        if (visible) 0f else 96f,
        dockSpring,
        label = "dockTranslateY"
    )

    if (dockVisibilityAlpha <= 0.01f) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        val fitScale = min(1f, (maxWidth.value - 22f) / 324f)
        val combinedScale = fitScale * dockScale

        Row(
            modifier = Modifier
                .width(324.dp)
                .height(56.dp)
                .graphicsLayer {
                    scaleX = combinedScale
                    scaleY = combinedScale
                    translationY = dockTranslateY.dp.toPx()
                    alpha = dockVisibilityAlpha
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left capsule (Back / Close)
            if (leftW > 2f) {
                val leftAlpha = min(1f, leftW / 22f)
                Surface(
                    modifier = Modifier
                        .width(leftW.dp)
                        .height(52.dp)
                        .alpha(leftAlpha)
                        .semantics { contentDescription = "Navigate back" },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shadowElevation = 6.dp,
                    border = if (leftW >= 4f) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                    onClick = { if (leftW > 20f) onBackClick() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MorphingBackIcon(morph = effectiveSpec.leftIconMorph)
                    }
                }
            }

            if (leftGap > 0.5f) Spacer(Modifier.width(leftGap.dp))

            // Center capsule (Reference Floating Pill Tabs OR Sub-screen Title)
            Surface(
                modifier = Modifier
                    .width(centerW.dp)
                    .height(56.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                if (effectiveSpec.isRoot) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RootTab.entries.forEach { tab ->
                            val isSelected = tab == activeTab
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .semantics {
                                        selected = isSelected
                                        contentDescription = "${tab.label} tab"
                                    }
                                    .clickable(role = Role.Tab) { onTabSelected(tab) },
                                shape = CircleShape,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    Color.Transparent
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Reference bottom bar: active tab shows icon + label inside tonal pill; inactive is text-only
                                    if (isSelected) {
                                        Icon(
                                            imageVector = when (tab) {
                                                RootTab.CHATS -> Icons.Rounded.ChatBubble
                                                RootTab.STATUS -> Icons.Rounded.RadioButtonChecked
                                                RootTab.SETTINGS -> Icons.Rounded.Settings
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.width(5.dp))
                                    }
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = effectiveSpec.centerTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (rightGap > 0.5f) Spacer(Modifier.width(rightGap.dp))

            // Right capsule (Detached 56dp Circular Context FAB on Root, or More/Action on Sub-screens)
            if (rightW > 2f) {
                val rightAlpha = min(1f, rightW / 22f)
                val isFab = effectiveSpec.isRoot && effectiveSpec.showFab
                Surface(
                    modifier = Modifier
                        .width(rightW.dp)
                        .height(if (isFab) 56.dp else 52.dp)
                        .alpha(rightAlpha)
                        .semantics {
                            contentDescription = if (isFab) {
                                if (activeTab == RootTab.STATUS) "New status" else "New chat"
                            } else {
                                "More options"
                            }
                        },
                    shape = CircleShape,
                    color = if (isFab) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    shadowElevation = 6.dp,
                    border = if (!isFab && rightW >= 4f) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    } else {
                        null
                    },
                    onClick = {
                        if (rightW > 20f) {
                            if (isFab) onFabClick() else onRightActionClick()
                        }
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val icon = when {
                            isFab && activeTab == RootTab.STATUS -> Icons.Rounded.Edit
                            isFab -> Icons.Rounded.Add
                            else -> Icons.Rounded.MoreVert
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isFab) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MorphingBackIcon(morph: Float) {
    val tint = MaterialTheme.colorScheme.onSurface
    Canvas(modifier = Modifier.size(24.dp)) {
        val m = morph.coerceIn(0f, 1f)
        val stroke = 2.2.dp.toPx()
        val u = size.width / 24f

        drawLine(
            color = tint,
            start = Offset(lerp(19f, 18f, m) * u, lerp(12f, 6f, m) * u),
            end = Offset(lerp(5f, 6f, m) * u, lerp(12f, 18f, m) * u),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(lerp(12f, 6f, m) * u, lerp(5f, 6f, m) * u),
            end = Offset(lerp(5f, 18f, m) * u, lerp(12f, 18f, m) * u),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        val stemAlpha = max(0f, 1f - m * 2.4f)
        if (stemAlpha > 0.01f) {
            drawLine(
                color = tint.copy(alpha = stemAlpha),
                start = Offset(12f * u, 19f * u),
                end = Offset(5f * u, 12f * u),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}
