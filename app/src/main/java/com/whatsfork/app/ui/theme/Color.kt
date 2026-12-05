package com.whatsfork.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// 1:1 Material 3 Expressive Google Messages warm tonal fallback palettes
// (ThemeMode.DYNAMIC uses live Android wallpaper dynamicLightColorScheme / dynamicDarkColorScheme)
val WhatsForkLightColorScheme = lightColorScheme(
    primary = Color(0xFF4F6346),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5E6C7),
    onPrimaryContainer = Color(0xFF1A2815),
    secondary = Color(0xFF56624F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E5D7),
    onSecondaryContainer = Color(0xFF1B2317),
    tertiary = Color(0xFF386666),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFBCEBEB),
    onTertiaryContainer = Color(0xFF002020),
    surface = Color(0xFFF3F3EE),
    background = Color(0xFFF3F3EE),
    onSurface = Color(0xFF1B1C18),
    onSurfaceVariant = Color(0xFF45483F),
    surfaceContainerLowest = Color(0xFFFCFDF9),
    surfaceContainerLow = Color(0xFFF6F6F1),
    surfaceContainer = Color(0xFFEFEEE9),
    surfaceContainerHigh = Color(0xFFE9E9E3),
    surfaceContainerHighest = Color(0xFFE3E3DC),
    outline = Color(0xFF75786E),
    outlineVariant = Color(0xFFC5C8BC),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

val WhatsForkDarkColorScheme = darkColorScheme(
    primary = Color(0xFFB5CFA6),
    onPrimary = Color(0xFF22351B),
    primaryContainer = Color(0xFF384C30),
    onPrimaryContainer = Color(0xFFD5E6C7),
    secondary = Color(0xFFBECAB3),
    onSecondary = Color(0xFF283323),
    secondaryContainer = Color(0xFF3E4A38),
    onSecondaryContainer = Color(0xFFDAE6CE),
    tertiary = Color(0xFFA0CFCF),
    onTertiary = Color(0xFF003737),
    tertiaryContainer = Color(0xFF1E4E4E),
    onTertiaryContainer = Color(0xFFBCEBEB),
    surface = Color(0xFF121411),
    background = Color(0xFF121411),
    onSurface = Color(0xFFE3E3DC),
    onSurfaceVariant = Color(0xFFC4C8BC),
    surfaceContainerLowest = Color(0xFF0D0F0C),
    surfaceContainerLow = Color(0xFF1A1C18),
    surfaceContainer = Color(0xFF1E201C),
    surfaceContainerHigh = Color(0xFF282B26),
    surfaceContainerHighest = Color(0xFF333630),
    outline = Color(0xFF8E9286),
    outlineVariant = Color(0xFF44483E),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

val WhatsForkAmoledColorScheme = WhatsForkDarkColorScheme.copy(
    surface = Color(0xFF000000),
    background = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0D0F0C),
    surfaceContainer = Color(0xFF141612),
    surfaceContainerHigh = Color(0xFF1D201B),
    surfaceContainerHighest = Color(0xFF272A24),
    errorContainer = Color(0xFF601410)
)

@Immutable
data class WhatsForkSemanticColors(
    val statusConnected: Color,
    val statusReconnecting: Color,
    val statusOffline: Color,
    val receiptRead: Color,
    val encryptionAccent: Color,
    val swipeArchiveBg: Color,
    val swipeDeleteBg: Color,
    val statusRingUnviewed: Color,
    val statusRingViewed: Color
)

val LightSemanticColors = WhatsForkSemanticColors(
    statusConnected = Color(0xFF1E8E3E),
    statusReconnecting = Color(0xFFB06000),
    statusOffline = Color(0xFFB3261E),
    receiptRead = Color(0xFF4F6346),
    encryptionAccent = Color(0xFF1E8E3E),
    swipeArchiveBg = Color(0xFF386666),
    swipeDeleteBg = Color(0xFFB3261E),
    statusRingUnviewed = Color(0xFF4F6346),
    statusRingViewed = Color(0xFFC5C8BC)
)

val DarkSemanticColors = WhatsForkSemanticColors(
    statusConnected = Color(0xFF81C995),
    statusReconnecting = Color(0xFFFDD663),
    statusOffline = Color(0xFFF2B8B5),
    receiptRead = Color(0xFFB5CFA6),
    encryptionAccent = Color(0xFF81C995),
    swipeArchiveBg = Color(0xFFA0CFCF),
    swipeDeleteBg = Color(0xFFF2B8B5),
    statusRingUnviewed = Color(0xFFB5CFA6),
    statusRingViewed = Color(0xFF44483E)
)

val LocalWhatsForkSemantics = staticCompositionLocalOf { LightSemanticColors }

private val GoogleMessagesLightAvatars = listOf(
    Color(0xFFE7E8E2) to Color(0xFF61645C),
    Color(0xFFD5E6C7) to Color(0xFF283A21),
    Color(0xFFD3E3FD) to Color(0xFF041E49),
    Color(0xFFFFE0B2) to Color(0xFF3E2200),
    Color(0xFFF9DEDC) to Color(0xFF410E0B),
    Color(0xFFE8DEF8) to Color(0xFF21005D),
    Color(0xFFC2E7FF) to Color(0xFF001D35),
    Color(0xFFFFD8E4) to Color(0xFF31111D)
)

private val GoogleMessagesDarkAvatars = listOf(
    Color(0xFF2D302A) to Color(0xFFC4C8BC),
    Color(0xFF384C30) to Color(0xFFD5E6C7),
    Color(0xFF0842A0) to Color(0xFFD3E3FD),
    Color(0xFF6F3800) to Color(0xFFFFE0B2),
    Color(0xFF8C1D18) to Color(0xFFF9DEDC),
    Color(0xFF4F378B) to Color(0xFFE8DEF8),
    Color(0xFF004A77) to Color(0xFFC2E7FF),
    Color(0xFF633B48) to Color(0xFFFFD8E4)
)

fun googleMessagesAvatarColors(key: String, isDark: Boolean): Pair<Color, Color> {
    val palette = if (isDark) GoogleMessagesDarkAvatars else GoogleMessagesLightAvatars
    val idx = (key.hashCode() and 0x7fffffff) % palette.size
    return palette[idx]
}
