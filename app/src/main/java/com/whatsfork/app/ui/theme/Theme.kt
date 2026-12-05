package com.whatsfork.app.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.whatsfork.app.data.preferences.ThemeMode

val LocalReducedMotion = staticCompositionLocalOf { false }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WhatsForkTheme(
    themeMode: ThemeMode = ThemeMode.DYNAMIC,
    reducedMotionOverride: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.DYNAMIC -> systemDark
    }

    val colorScheme = when {
        themeMode == ThemeMode.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDark) {
                val dyn = dynamicDarkColorScheme(context)
                // Keep dark mode true M3 tonal charcoal rather than near-AMOLED pure black
                dyn.copy(
                    background = dyn.surfaceContainerLow,
                    surface = dyn.surfaceContainerLow,
                    surfaceContainerLowest = dyn.surfaceContainerLow,
                    surfaceContainerLow = dyn.surfaceContainer,
                    surfaceContainer = dyn.surfaceContainerHigh
                )
            } else {
                dynamicLightColorScheme(context)
            }
        }
        useDark -> WhatsForkDarkColorScheme
        else -> WhatsForkLightColorScheme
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

    CompositionLocalProvider(
        LocalWhatsForkSemantics provides semantics,
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WhatsForkTypography,
            shapes = WhatsForkShapes,
            motionScheme = if (reducedMotion) MotionScheme.standard() else MotionScheme.expressive(),
            content = content
        )
    }
}
