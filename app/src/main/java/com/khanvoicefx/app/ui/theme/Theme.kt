package com.khanvoicefx.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val KhanBlack = Color(0xFF000000)
val KhanSurface = Color(0xFF0D0D0D)
val KhanCard = Color(0xFF141414)
val KhanCardElevated = Color(0xFF1D1D1D)
val KhanBorder = Color(0xFF2C2C2C)
val KhanBorderStrong = Color(0xFF4A4A4A)
val KhanWhite = Color(0xFFFFFFFF)
val KhanOffWhite = Color(0xFFE5E5E5)
val KhanMuted = Color(0xFF9C9C9C)
val KhanSubtle = Color(0xFF616161)

private val MonochromeColorScheme = darkColorScheme(
    primary = KhanWhite,
    onPrimary = KhanBlack,
    primaryContainer = KhanCardElevated,
    onPrimaryContainer = KhanWhite,
    secondary = KhanOffWhite,
    onSecondary = KhanBlack,
    secondaryContainer = KhanCard,
    onSecondaryContainer = KhanWhite,
    background = KhanBlack,
    onBackground = KhanWhite,
    surface = KhanSurface,
    onSurface = KhanWhite,
    surfaceVariant = KhanCard,
    onSurfaceVariant = KhanMuted,
    outline = KhanBorder,
    outlineVariant = KhanBorderStrong
)

private val KhanTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        letterSpacing = 1.4.sp,
        color = KhanWhite
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        letterSpacing = 0.5.sp,
        color = KhanWhite
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = KhanOffWhite
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.6.sp,
        color = KhanMuted
    )
)

@Composable
fun KhanVoiceFxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MonochromeColorScheme,
        typography = KhanTypography,
        content = content
    )
}
