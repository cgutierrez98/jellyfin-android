package com.carlos.jellyfinclient.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object JellyfinColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF141414)
    val SurfaceElevated = Color(0xFF222222)
    val Glass = Color(0xD9141414)
    val Border = Color(0x1EFFFFFF)
    val BorderStrong = Color(0x33FFFFFF)
    val Primary = Color(0xFFE50914)
    val PrimaryDark = Color(0xFFB20710)
    val PrimarySoft = Color(0x33E50914)
    val PrimaryLight = Color(0xFFFF4D57)
    val OnBackground = Color(0xFFFFFFFF)
    val OnSurfaceSecondary = Color(0xFFD4D4D4)
    val Muted = Color(0xFFA3A3A3)
    val Star = Color(0xFFFBBF24)
    val Error = Color(0xFFFF6B6B)
    val Success = Color(0xFF46D369)
}

private val JellyfinDarkScheme = darkColorScheme(
    primary = JellyfinColors.Primary,
    onPrimary = Color.White,
    primaryContainer = JellyfinColors.PrimarySoft,
    onPrimaryContainer = JellyfinColors.PrimaryLight,
    secondary = Color.White,
    background = JellyfinColors.Background,
    onBackground = JellyfinColors.OnBackground,
    surface = JellyfinColors.Surface,
    onSurface = JellyfinColors.OnBackground,
    surfaceVariant = JellyfinColors.SurfaceElevated,
    onSurfaceVariant = JellyfinColors.Muted,
    outline = JellyfinColors.Border,
    error = JellyfinColors.Error,
)

private val JellyfinTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp,
        color = JellyfinColors.OnBackground,
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        color = JellyfinColors.OnBackground,
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
        color = JellyfinColors.OnBackground,
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        color = JellyfinColors.OnBackground,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = JellyfinColors.OnBackground,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = JellyfinColors.Muted,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
        color = JellyfinColors.Muted,
    ),
)

@Composable
fun JellyfinTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JellyfinDarkScheme,
        typography = JellyfinTypography,
        content = content,
    )
}
