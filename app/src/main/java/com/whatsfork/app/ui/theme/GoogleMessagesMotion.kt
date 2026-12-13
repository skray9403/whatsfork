package com.whatsfork.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Featherlight 120Hz motion curves & springs.
 *
 * Tuned for immediate, zero-inertia response on high-refresh OLED displays:
 * - Fast-settling decelerate curve without a long syrupy tail
 * - Crisp, near-critically-damped high-stiffness springs (no sluggish wobble)
 */
object GoogleMessagesMotion {
    val EmphasizedDecelerate = CubicBezierEasing(0.18f, 0.90f, 0.22f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.40f, 0.0f, 1.0f, 1.0f)
    val StandardEasing = CubicBezierEasing(0.20f, 0.0f, 0.0f, 1.0f)

    fun <T> enterSpec(durationMillis: Int = 180): TweenSpec<T> =
        tween(durationMillis = durationMillis, easing = EmphasizedDecelerate)

    fun <T> exitSpec(durationMillis: Int = 125): TweenSpec<T> =
        tween(durationMillis = durationMillis, easing = EmphasizedAccelerate)

    fun <T> fadeEnterSpec(durationMillis: Int = 110): TweenSpec<T> =
        tween(durationMillis = durationMillis, easing = EmphasizedDecelerate)

    fun <T> fadeExitSpec(durationMillis: Int = 80): TweenSpec<T> =
        tween(durationMillis = durationMillis, easing = EmphasizedAccelerate)

    fun <T> spatialSpring(): SpringSpec<T> =
        spring(dampingRatio = 0.92f, stiffness = 1150f)

    fun <T> snappySpring(): SpringSpec<T> =
        spring(dampingRatio = 0.90f, stiffness = 1500f)

    fun <T> effectsSpring(): SpringSpec<T> =
        spring(dampingRatio = 1.0f, stiffness = 2200f)
}
