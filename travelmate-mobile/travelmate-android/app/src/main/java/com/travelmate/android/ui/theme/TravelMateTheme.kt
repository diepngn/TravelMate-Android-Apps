package com.travelmate.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val TmBlue = Color(0xFF0284C7)
val TmBlueDark = Color(0xFF0F4C81)
val TmRoyalBlue = Color(0xFF2563EB)
val TmHeroBlue = Color(0xFF168BFF)
val TmPrimaryButton = Color(0xFF086BB8)
val TmNavy = Color(0xFF0F3D75)
val TmIceBlue = Color(0xFFEAF4FF)
val TmSubtleText = Color(0xFF8A94A6)
val TmYellow = Color(0xFFF59E0B)
val TmBrandYellow = Color(0xFFFFC107)
val TmOrange = Color(0xFFF97316)
val TmGreen = Color(0xFF16A34A)
val TmBg = Color(0xFFF8FAFC)
val TmPageBg = Color(0xFFF5F7FA)
val TmSlate = Color(0xFF0F172A)
val TmTextPrimary = Color(0xFF142438)
val TmMuted = Color(0xFF64748B)
val TmBorder = Color(0xFFE2E8F0)
val TmPrice = Color(0xFFC76508)
val TmSuccess = Color(0xFF168447)
val TmError = Color(0xFFDC2626)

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
