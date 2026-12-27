package com.markali.space.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object MarkaliColors {
    val Bg = Color(0xFF050A08)
    val Surface = Color(0xFF0B1612)
    val SurfaceAlt = Color(0xFF10201A)
    val Border = Color(0xFF19352B)
    val Emerald = Color(0xFF10B981)
    val EmeraldBright = Color(0xFF34D399)
    val EmeraldDim = Color(0xFF0B3B2C)
    val TextPrimary = Color(0xFFECFDF5)
    val TextMuted = Color(0xFF8FB0A2)
    val Warning = Color(0xFFF59E0B)
    val Danger = Color(0xFFEF4444)
}

private val AppColorScheme = darkColorScheme(
    background = MarkaliColors.Bg,
    surface = MarkaliColors.Surface,
    surfaceVariant = MarkaliColors.SurfaceAlt,
    primary = MarkaliColors.Emerald,
    onPrimary = Color(0xFF031710),
    secondary = MarkaliColors.EmeraldBright,
    onSecondary = Color(0xFF031710),
    onBackground = MarkaliColors.TextPrimary,
    onSurface = MarkaliColors.TextPrimary,
    onSurfaceVariant = MarkaliColors.TextMuted,
    outline = MarkaliColors.Border,
    error = MarkaliColors.Danger
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        color = MarkaliColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = MarkaliColors.TextPrimary
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = MarkaliColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        color = MarkaliColors.TextPrimary
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        color = MarkaliColors.TextMuted
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = MarkaliColors.TextMuted
    )
)

@Composable
fun MarkaliTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        typography = AppTypography,
        content = content
    )
}
