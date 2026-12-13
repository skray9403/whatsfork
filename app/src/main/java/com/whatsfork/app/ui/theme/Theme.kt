package com.whatsfork.app.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.whatsfork.app.data.preferences.ThemeMode

val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalExpressiveGradients = staticCompositionLocalOf { true }

@Composable
private fun animateThemeColor(target: Color, reducedMotion: Boolean): Color {
    if (reducedMotion) return target
    val animated by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 130),
        label = "themeColor"
    )
    return animated
}

@Composable
private fun ColorScheme.animated(reducedMotion: Boolean): ColorScheme = copy(
    primary = animateThemeColor(primary, reducedMotion),
    onPrimary = animateThemeColor(onPrimary, reducedMotion),
    primaryContainer = animateThemeColor(primaryContainer, reducedMotion),
    onPrimaryContainer = animateThemeColor(onPrimaryContainer, reducedMotion),
    secondary = animateThemeColor(secondary, reducedMotion),
    onSecondary = animateThemeColor(onSecondary, reducedMotion),
    secondaryContainer = animateThemeColor(secondaryContainer, reducedMotion),
    onSecondaryContainer = animateThemeColor(onSecondaryContainer, reducedMotion),
    tertiary = animateThemeColor(tertiary, reducedMotion),
    onTertiary = animateThemeColor(onTertiary, reducedMotion),
    tertiaryContainer = animateThemeColor(tertiaryContainer, reducedMotion),
    onTertiaryContainer = animateThemeColor(onTertiaryContainer, reducedMotion),
    background = animateThemeColor(background, reducedMotion),
    onBackground = animateThemeColor(onBackground, reducedMotion),
    surface = animateThemeColor(surface, reducedMotion),
    onSurface = animateThemeColor(onSurface, reducedMotion),
    surfaceVariant = animateThemeColor(surfaceVariant, reducedMotion),
    onSurfaceVariant = animateThemeColor(onSurfaceVariant, reducedMotion),
    surfaceContainerLowest = animateThemeColor(surfaceContainerLowest, reducedMotion),
    surfaceContainerLow = animateThemeColor(surfaceContainerLow, reducedMotion),
    surfaceContainer = animateThemeColor(surfaceContainer, reducedMotion),
    surfaceContainerHigh = animateThemeColor(surfaceContainerHigh, reducedMotion),
    surfaceContainerHighest = animateThemeColor(surfaceContainerHighest, reducedMotion),
    outline = animateThemeColor(outline, reducedMotion),
    outlineVariant = animateThemeColor(outlineVariant, reducedMotion),
    error = animateThemeColor(error, reducedMotion),
    onError = animateThemeColor(onError, reducedMotion),
    errorContainer = animateThemeColor(errorContainer, reducedMotion),
    onErrorContainer = animateThemeColor(onErrorContainer, reducedMotion)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WhatsForkTheme(
    themeMode: ThemeMode = ThemeMode.DYNAMIC,
    dynamicColor: Boolean = true,
    amoledBlack: Boolean = false,
    expressiveGradients: Boolean = true,
    useSystemFont: Boolean = true,
    reducedMotionOverride: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    // Read LocalConfiguration so uiMode configChanges re-evaluate dynamicDark/LightColorScheme immediately
    val uiMode = LocalConfiguration.current.uiMode
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.DYNAMIC -> systemDark
    }

    val targetColorScheme = remember(themeMode, dynamicColor, amoledBlack, useDark, uiMode, context) {
        val base = when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            useDark -> WhatsForkDarkColorScheme
            else -> WhatsForkLightColorScheme
        }
        if (useDark && amoledBlack) {
            base.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF0C0E0C),
                surfaceContainer = Color(0xFF121512),
                surfaceContainerHigh = Color(0xFF1C201C),
                surfaceContainerHighest = Color(0xFF262B26)
            )
        } else {
            base
        }
    }

    val semantics = if (useDark) DarkSemanticColors else LightSemanticColors
    val systemAnimatorScale = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
    }
    val reducedMotion = reducedMotionOverride || systemAnimatorScale == 0f
    val colorScheme = targetColorScheme.animated(reducedMotion)

    CompositionLocalProvider(
        LocalWhatsForkSemantics provides semantics,
        LocalReducedMotion provides reducedMotion,
        LocalExpressiveGradients provides expressiveGradients
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = remember(useSystemFont) { whatsForkTypography(useSystemFont) },
            shapes = WhatsForkShapes,
            motionScheme = if (reducedMotion) MotionScheme.standard() else MotionScheme.expressive(),
            content = content
        )
    }
}
