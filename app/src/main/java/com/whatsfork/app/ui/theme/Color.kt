package com.whatsfork.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlin.math.abs

// 1:1 Google Messages Material 3 tonal surfaces (Light, Dark, AMOLED #000000)
val WhatsForkLightColorScheme = lightColorScheme(
    primary = Color(0xFF0B57D0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF444746),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC2E7FF),
    onSecondaryContainer = Color(0xFF001D35),
    surface = Color(0xFFFFFFFF),
    background = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1F1F1F),
    onSurfaceVariant = Color(0xFF444746),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F6FC),
    surfaceContainer = Color(0xFFE9EEF6),
    surfaceContainerHigh = Color(0xFFE1E6EF),
    surfaceContainerHighest = Color(0xFFD7DEE9),
    outline = Color(0xFF747775),
    outlineVariant = Color(0xFFE0E3E7),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

val WhatsForkDarkColorScheme = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF0842A0),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFFC2E7FF),
    onSecondary = Color(0xFF003355),
    secondaryContainer = Color(0xFF004A77),
    onSecondaryContainer = Color(0xFFC2E7FF),
    surface = Color(0xFF111318),
    background = Color(0xFF111318),
    onSurface = Color(0xFFE2E2E9),
    onSurfaceVariant = Color(0xFFC4C6D0),
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = Color(0xFF191C22),
    surfaceContainer = Color(0xFF1E2128),
    surfaceContainerHigh = Color(0xFF282B33),
    surfaceContainerHighest = Color(0xFF333740),
    outline = Color(0xFF8E9099),
    outlineVariant = Color(0xFF2D3038),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

val WhatsForkAmoledColorScheme = WhatsForkDarkColorScheme.copy(
    surface = Color(0xFF000000),
    background = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0E1014),
    surfaceContainer = Color(0xFF16191F),
    surfaceContainerHigh = Color(0xFF20242C),
    surfaceContainerHighest = Color(0xFF2A2F39),
    errorContainer = Color(0xFF601410)
)

@Immutable
data class WhatsForkSemanticColors(
    val statusConnected: Color,
    val statusReconnecting: Color,
    val statusOffline: Color,
    val receiptRead: Color,
    val statusRingUnviewed: Color,
    val statusRingViewed: Color
)

val LightSemanticColors = WhatsForkSemanticColors(
    statusConnected = Color(0xFF146C2E),
    statusReconnecting = Color(0xFFB06000),
    statusOffline = Color(0xFFB3261E),
    receiptRead = Color(0xFF0B57D0),
    statusRingUnviewed = Color(0xFF0B57D0),
    statusRingViewed = Color(0xFFC4C7C5)
)

val DarkSemanticColors = WhatsForkSemanticColors(
    statusConnected = Color(0xFF6DD58C),
    statusReconnecting = Color(0xFFFFB74D),
    statusOffline = Color(0xFFF2B8B5),
    receiptRead = Color(0xFF7FCFFF),
    statusRingUnviewed = Color(0xFFA8C7FA),
    statusRingViewed = Color(0xFF444746)
)

val LocalWhatsForkSemantics = staticCompositionLocalOf { LightSemanticColors }

private val GoogleMessagesLightAvatars = listOf(
    Color(0xFFD3E3FD) to Color(0xFF041E49), // Blue
    Color(0xFFC4EED0) to Color(0xFF072711), // Green
    Color(0xFFFFE0B2) to Color(0xFF3E2200), // Amber
    Color(0xFFF9DEDC) to Color(0xFF410E0B), // Coral
    Color(0xFFE8DEF8) to Color(0xFF21005D), // Purple
    Color(0xFFC2E7FF) to Color(0xFF001D35), // Cyan
    Color(0xFFFFD8E4) to Color(0xFF31111D), // Rose
    Color(0xFFD7E8CD) to Color(0xFF11200E)  // Sage
)

private val GoogleMessagesDarkAvatars = listOf(
    Color(0xFF0842A0) to Color(0xFFD3E3FD),
    Color(0xFF0F5223) to Color(0xFFC4EED0),
    Color(0xFF6F3800) to Color(0xFFFFE0B2),
    Color(0xFF8C1D18) to Color(0xFFF9DEDC),
    Color(0xFF4F378B) to Color(0xFFE8DEF8),
    Color(0xFF004A77) to Color(0xFFC2E7FF),
    Color(0xFF633B48) to Color(0xFFFFD8E4),
    Color(0xFF2E4C28) to Color(0xFFD7E8CD)
)

fun googleMessagesAvatarColors(key: String, isDark: Boolean): Pair<Color, Color> {
    val palette = if (isDark) GoogleMessagesDarkAvatars else GoogleMessagesLightAvatars
    val idx = abs(key.hashCode()) % palette.size
    return palette[idx]
}
