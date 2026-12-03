package com.whatsfork.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Zero-gradient fallback palettes matching DESIGN_SYSTEM.md (Light, Dark, AMOLED #000000)
val WhatsForkLightColorScheme = lightColorScheme(
    primary = Color(0xFF0B57D0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF444746),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE1E3E1),
    onSecondaryContainer = Color(0xFF1F1F1F),
    surface = Color(0xFFF8F9FA),
    onSurface = Color(0xFF1F1F1F),
    onSurfaceVariant = Color(0xFF444746),
    surfaceContainerLow = Color(0xFFF1F3F4),
    surfaceContainer = Color(0xFFE8EAED),
    surfaceContainerHigh = Color(0xFFDCE1E8),
    outline = Color(0xFFC4C7C5),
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
    secondary = Color(0xFFC4C7C5),
    onSecondary = Color(0xFF2D2F31),
    secondaryContainer = Color(0xFF33363C),
    onSecondaryContainer = Color(0xFFE3E3E3),
    surface = Color(0xFF121316),
    onSurface = Color(0xFFE3E3E3),
    onSurfaceVariant = Color(0xFFC4C7C5),
    surfaceContainerLow = Color(0xFF1A1C20),
    surfaceContainer = Color(0xFF22252A),
    surfaceContainerHigh = Color(0xFF2B2F36),
    outline = Color(0xFF444746),
    outlineVariant = Color(0xFF2D3036),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

val WhatsForkAmoledColorScheme = WhatsForkDarkColorScheme.copy(
    surface = Color(0xFF000000),
    background = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0D0E10),
    surfaceContainer = Color(0xFF16181C),
    surfaceContainerHigh = Color(0xFF1F2228),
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
