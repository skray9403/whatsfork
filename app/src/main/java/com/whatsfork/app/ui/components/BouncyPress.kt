package com.whatsfork.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import com.whatsfork.app.ui.theme.LocalReducedMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Zero-recomposition Material 3 Expressive tactile spring-press feedback modifier.
 *
 * Implemented as a native [Modifier.Node] ([PointerInputModifierNode] + [LayoutModifierNode])
 * instead of deprecated `composed { ... }`, so pressing any chat row, message bubble, or button
 * runs purely on the render layer (`placeWithLayer`) at 120Hz with zero Compose recompositions.
 */
fun Modifier.bouncyPress(pressedScale: Float = 0.985f): Modifier =
    this then BouncyPressElement(pressedScale = pressedScale)

private data class BouncyPressElement(
    val pressedScale: Float
) : ModifierNodeElement<BouncyPressNode>() {
    override fun create(): BouncyPressNode = BouncyPressNode(pressedScale)

    override fun update(node: BouncyPressNode) {
        node.pressedScale = pressedScale
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "bouncyPress"
        properties["pressedScale"] = pressedScale
    }
}

private class BouncyPressNode(
    var pressedScale: Float
) : Modifier.Node(),
    PointerInputModifierNode,
    LayoutModifierNode,
    CompositionLocalConsumerModifierNode {

    private val scaleAnim = Animatable(1f)
    private var animJob: Job? = null
    private var isPressed = false

    private val pressSpring = spring<Float>(dampingRatio = 0.92f, stiffness = 2400f)
    private val releaseSpring = spring<Float>(dampingRatio = 0.88f, stiffness = 1800f)

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize
    ) {
        if (pass != PointerEventPass.Main) return
        if (currentValueOf(LocalReducedMotion)) return

        when (pointerEvent.type) {
            PointerEventType.Press -> {
                if (!isPressed) {
                    isPressed = true
                    animateScaleTo(pressedScale, pressSpring)
                }
            }
            PointerEventType.Release -> {
                val anyStillDown = pointerEvent.changes.any { it.pressed }
                if (!anyStillDown && isPressed) {
                    isPressed = false
                    animateScaleTo(1f, releaseSpring)
                }
            }
            PointerEventType.Move -> {
                if (isPressed) {
                    val anyConsumed = pointerEvent.changes.any { it.isConsumed }
                    if (anyConsumed) {
                        isPressed = false
                        animateScaleTo(1f, releaseSpring)
                    }
                }
            }
            PointerEventType.Exit -> {
                if (isPressed) {
                    isPressed = false
                    animateScaleTo(1f, releaseSpring)
                }
            }
            else -> Unit
        }
    }

    override fun onCancelPointerInput() {
        if (isPressed) {
            isPressed = false
            animateScaleTo(1f, releaseSpring)
        }
    }

    override fun onDetach() {
        animJob?.cancel()
        animJob = null
        isPressed = false
    }

    private fun animateScaleTo(target: Float, spec: androidx.compose.animation.core.AnimationSpec<Float>) {
        if (!isAttached) return
        animJob?.cancel()
        animJob = coroutineScope.launch {
            scaleAnim.animateTo(targetValue = target, animationSpec = spec)
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val s = scaleAnim.value
                scaleX = s
                scaleY = s
            }
        }
    }
}
