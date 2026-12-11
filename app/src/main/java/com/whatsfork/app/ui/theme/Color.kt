package com.whatsfork.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// 1:1 Material 3 Expressive Google Messages warm tonal fallback palettes
// (ThemeMode.DYNAMIC uses live Android wallpaper dynamicLightColorScheme / dynamicDarkColorScheme)
val WhatsForkLightColorScheme = lightColorScheme(
    primary = Color(0xFF3F5936),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCDE5BE),
    onPrimaryContainer = Color(0xFF10210C),
    secondary = Color(0xFF4C5C45),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8E3CF),
    onSecondaryContainer = Color(0xFF131F10),
    tertiary = Color(0xFF2B5E5E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFB5E6E6),
    onTertiaryContainer = Color(0xFF002020),
    surface = Color(0xFFECEEE7),
    background = Color(0xFFECEEE7),
    onSurface = Color(0xFF141612),
    onSurfaceVariant = Color(0xFF3E4239),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F5F0),
    surfaceContainer = Color(0xFFE9EBE4),
    surfaceContainerHigh = Color(0xFFE0E3DA),
    surfaceContainerHighest = Color(0xFFD6DAD0),
    outline = Color(0xFF6B6F65),
    outlineVariant = Color(0xFFBEC2B6),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

val WhatsForkDarkColorScheme = darkColorScheme(
    primary = Color(0xFFBCE0A8),
    onPrimary = Color(0xFF1A2E14),
    primaryContainer = Color(0xFF344C2B),
    onPrimaryContainer = Color(0xFFE0F2D4),
    secondary = Color(0xFFC6D4BA),
    onSecondary = Color(0xFF23301E),
    secondaryContainer = Color(0xFF3B4A35),
    onSecondaryContainer = Color(0xFFE4F0DA),
    tertiary = Color(0xFFA6DBDB),
    onTertiary = Color(0xFF003737),
    tertiaryContainer = Color(0xFF1E5252),
    onTertiaryContainer = Color(0xFFC8F2F2),
    surface = Color(0xFF151815),
    background = Color(0xFF151815),
    onSurface = Color(0xFFF2F3ED),
    onSurfaceVariant = Color(0xFFCACFC3),
    surfaceContainerLowest = Color(0xFF0E110E),
    surfaceContainerLow = Color(0xFF1A1E1A),
    surfaceContainer = Color(0xFF1F241F),
    surfaceContainerHigh = Color(0xFF2A2F2A),
    surfaceContainerHighest = Color(0xFF353B35),
    outline = Color(0xFF969B8F),
    outlineVariant = Color(0xFF4A4F46),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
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
