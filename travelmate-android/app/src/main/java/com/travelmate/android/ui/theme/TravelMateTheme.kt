package com.travelmate.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val TmBlue = Color(0xFF0284C7)
val TmBlueDark = Color(0xFF0F4C81)
val TmRoyalBlue = Color(0xFF2563EB)
val TmYellow = Color(0xFFF59E0B)
val TmOrange = Color(0xFFF97316)
val TmGreen = Color(0xFF16A34A)
val TmBg = Color(0xFFF8FAFC)
val TmSlate = Color(0xFF0F172A)
val TmMuted = Color(0xFF64748B)
val TmBorder = Color(0xFFE2E8F0)

private val TravelMateColorScheme = lightColorScheme(
    primary = TmBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = TmBlueDark,
    secondary = TmYellow,
    onSecondary = TmSlate,
    background = TmBg,
    onBackground = TmSlate,
    surface = Color.White,
    onSurface = TmSlate,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = TmMuted,
    error = Color(0xFFDC2626)
)

@Composable
fun TravelMateTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TravelMateColorScheme,
        content = content
    )
}
