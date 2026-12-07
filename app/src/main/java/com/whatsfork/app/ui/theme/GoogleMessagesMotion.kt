package com.whatsfork.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Google Messages / Material 3 Expressive motion curves & springs.
 *
 * Mirrors Google Messages' Android 15/16 transitions:
 * - Emphasized Decelerate (0.05, 0.7, 0.1, 1.0) for chat opens, sheet entrances, and photo zoom-in
 * - Emphasized Accelerate (0.3, 0.0, 0.8, 0.15) for crisp dismiss/exit
 * - Snappy zero-jank spatial springs (dampingRatio 0.82f, stiffness 480f) for gesture snap-back & sheet expand
 */
object GoogleMessagesMotion {
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val StandardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    fun <T> enterSpec(durationMillis: Int = 340): TweenSpec<T> =
        tween(durationMillis = durationMillis, easing = EmphasizedDecelerate)

    fun <T> exitSpec(durationMillis: Int = 210): TweenSpec<T> =
        tween(durationMillis = durationMillis, easing = EmphasizedAccelerate)

    fun <T> fadeEnterSpec(durationMillis: Int = 220): TweenSpec<T> =
        tween(durationMillis = durationMillis, easing = EmphasizedDecelerate)

    fun <T> fadeExitSpec(durationMillis: Int = 140): TweenSpec<T> =
        tween(durationMillis = durationMillis, easing = EmphasizedAccelerate)

    fun <T> spatialSpring(): SpringSpec<T> =
        spring(dampingRatio = 0.82f, stiffness = 480f)

    fun <T> snappySpring(): SpringSpec<T> =
        spring(dampingRatio = 0.76f, stiffness = 620f)

    fun <T> effectsSpring(): SpringSpec<T> =
        spring(dampingRatio = 1.0f, stiffness = 1200f)
}
