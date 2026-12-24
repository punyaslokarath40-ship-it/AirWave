package com.airwave.gestures.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object AirWaveColors {
    val Background = Color(0xFF0B0F14)
    val Surface = Color(0xFF121820)
    val SurfaceElevated = Color(0xFF18212C)
    val SurfaceBorder = Color(0xFF222E3D)
    val Primary = Color(0xFF10E5A3)
    val PrimaryMuted = Color(0x2610E5A3)
    val Accent = Color(0xFF38BDF8)
    val AccentMuted = Color(0x2638BDF8)
    val Warning = Color(0xFFF59E0B)
    val WarningMuted = Color(0x26F59E0B)
    val Danger = Color(0xFFF43F5E)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextTertiary = Color(0xFF64748B)
}

private val AirWaveDarkColors = darkColorScheme(
    primary = AirWaveColors.Primary,
    onPrimary = Color(0xFF031A12),
    primaryContainer = AirWaveColors.PrimaryMuted,
    onPrimaryContainer = AirWaveColors.Primary,
    secondary = AirWaveColors.Accent,
    onSecondary = Color(0xFF041A24),
    background = AirWaveColors.Background,
    onBackground = AirWaveColors.TextPrimary,
    surface = AirWaveColors.Surface,
    onSurface = AirWaveColors.TextPrimary,
    surfaceVariant = AirWaveColors.SurfaceElevated,
    onSurfaceVariant = AirWaveColors.TextSecondary,
    outline = AirWaveColors.SurfaceBorder,
    error = AirWaveColors.Danger
)

private val AirWaveTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        color = AirWaveColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        color = AirWaveColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = AirWaveColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = AirWaveColors.TextSecondary
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = AirWaveColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
        color = AirWaveColors.TextPrimary
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.3.sp,
        color = AirWaveColors.TextTertiary
    )
)

@Composable
fun AirWaveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AirWaveDarkColors,
        typography = AirWaveTypography,
        content = content
    )
}
