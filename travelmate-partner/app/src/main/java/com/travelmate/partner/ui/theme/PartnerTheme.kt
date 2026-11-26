package com.travelmate.partner.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Kế thừa bảng màu từ App Khách TravelMate để đồng bộ nhận diện thương hiệu
val TmBlue = Color(0xFF0284C7)
val TmBlueDark = Color(0xFF0F4C81)
val TmRoyalBlue = Color(0xFF2563EB)
val TmYellow = Color(0xFFF59E0B)
val TmOrange = Color(0xFFF97316)
val TmGreen = Color(0xFF16A34A)
val TmRed = Color(0xFFDC2626)
val TmBg = Color(0xFFF8FAFC)
val TmSlate = Color(0xFF0F172A)
val TmMuted = Color(0xFF64748B)
val TmBorder = Color(0xFFE2E8F0)

// Premium gradient colors
val TmGradientStart = Color(0xFF0F4C81)
val TmGradientEnd = Color(0xFF0369A1)
val TmGoldLight = Color(0xFFFBBF24)
val TmSurface = Color(0xFFFFFFFE)

private val PartnerColorScheme = lightColorScheme(
    primary = TmBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = TmBlueDark,
    secondary = TmYellow,
    onSecondary = TmSlate,
    background = TmBg,
    onBackground = TmSlate,
    surface = TmSurface,
    onSurface = TmSlate,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = TmMuted,
    error = TmRed,
    outline = TmBorder,
    outlineVariant = Color(0xFFE2E8F0)
)

private val PartnerTypography = Typography(
    headlineLarge = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, letterSpacing = (-0.5).sp, lineHeight = 32.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, letterSpacing = (-0.3).sp, lineHeight = 28.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 19.sp, letterSpacing = (-0.2).sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 14.sp)
)

@Composable
fun PartnerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PartnerColorScheme,
        typography = PartnerTypography,
        content = content
    )
}
