package com.carlos.jellyfinclient.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class AppSkin(val id: String, val displayName: String, val description: String) {
    NETFLIX("netflix", "Crimson", "Estilo oscuro clásico"),
    DISNEY("disney", "Disney+", "Azul noche profundo"),
    PRIME("prime", "Prime Video", "Pizarra y cian"),
    APPLE_TV("apple_tv", "Apple TV+", "Minimalista y cristal"),
    ;

    companion object {
        fun fromId(id: String?): AppSkin =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NETFLIX
    }
}

data class SkinPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val glass: Color,
    val border: Color,
    val borderStrong: Color,
    val primary: Color,
    val primaryDark: Color,
    val primarySoft: Color,
    val primaryLight: Color,
    val onBackground: Color = Color(0xFFFFFFFF),
    val onSurfaceSecondary: Color = Color(0xFFD4D4D4),
    val muted: Color = Color(0xFFA3A3A3),
    val star: Color = Color(0xFFFBBF24),
    val error: Color = Color(0xFFFF6B6B),
    val success: Color = Color(0xFF46D369),
) {
    companion object {
        val Netflix = SkinPalette(
            background = Color(0xFF000000),
            surface = Color(0xFF141414),
            surfaceElevated = Color(0xFF222222),
            glass = Color(0xD9141414),
            border = Color(0x1EFFFFFF),
            borderStrong = Color(0x33FFFFFF),
            primary = Color(0xFFE50914),
            primaryDark = Color(0xFFB20710),
            primarySoft = Color(0x33E50914),
            primaryLight = Color(0xFFFF4D57),
        )

        val Disney = SkinPalette(
            background = Color(0xFF040714),
            surface = Color(0xFF0F162B),
            surfaceElevated = Color(0xFF1A2542),
            glass = Color(0xD90F162B),
            border = Color(0x2688B0FF),
            borderStrong = Color(0x4088B0FF),
            primary = Color(0xFF0063E5),
            primaryDark = Color(0xFF0048A8),
            primarySoft = Color(0x380063E5),
            primaryLight = Color(0xFF4CA3FF),
            onSurfaceSecondary = Color(0xFFD6E2FF),
            muted = Color(0xFF9BA8C7),
            star = Color(0xFFFFD166),
        )

        val Prime = SkinPalette(
            background = Color(0xFF0F171E),
            surface = Color(0xFF1A242F),
            surfaceElevated = Color(0xFF253241),
            glass = Color(0xD91A242F),
            border = Color(0x24FFFFFF),
            borderStrong = Color(0x3B00A8E1),
            primary = Color(0xFF00A8E1),
            primaryDark = Color(0xFF007EA8),
            primarySoft = Color(0x3300A8E1),
            primaryLight = Color(0xFF55D0FA),
            onSurfaceSecondary = Color(0xFFD4E2EC),
            muted = Color(0xFF93A8B8),
            star = Color(0xFFFF9900),
        )

        val AppleTv = SkinPalette(
            background = Color(0xFF0A0A0C),
            surface = Color(0xFF16161A),
            surfaceElevated = Color(0xFF242429),
            glass = Color(0xCC18181D),
            border = Color(0x28FFFFFF),
            borderStrong = Color(0x45FFFFFF),
            primary = Color(0xFF0A84FF),
            primaryDark = Color(0xFF0060DF),
            primarySoft = Color(0x2EFFFFFF),
            primaryLight = Color(0xFFF5F5F7),
            onSurfaceSecondary = Color(0xFFE5E5EA),
            muted = Color(0xFF98989F),
            star = Color(0xFFF5F5F7),
        )

        fun forSkin(skin: AppSkin): SkinPalette = when (skin) {
            AppSkin.NETFLIX -> Netflix
            AppSkin.DISNEY -> Disney
            AppSkin.PRIME -> Prime
            AppSkin.APPLE_TV -> AppleTv
        }
    }
}

object JellyfinColors {
    var activeSkin: AppSkin by mutableStateOf(AppSkin.NETFLIX)
        private set

    var activePalette: SkinPalette by mutableStateOf(SkinPalette.Netflix)
        private set

    fun applySkin(skin: AppSkin) {
        activeSkin = skin
        activePalette = SkinPalette.forSkin(skin)
    }

    val Background: Color get() = activePalette.background
    val Surface: Color get() = activePalette.surface
    val SurfaceElevated: Color get() = activePalette.surfaceElevated
    val Glass: Color get() = activePalette.glass
    val Border: Color get() = activePalette.border
    val BorderStrong: Color get() = activePalette.borderStrong
    val Primary: Color get() = activePalette.primary
    val PrimaryDark: Color get() = activePalette.primaryDark
    val PrimarySoft: Color get() = activePalette.primarySoft
    val PrimaryLight: Color get() = activePalette.primaryLight
    val OnBackground: Color get() = activePalette.onBackground
    val OnSurfaceSecondary: Color get() = activePalette.onSurfaceSecondary
    val Muted: Color get() = activePalette.muted
    val Star: Color get() = activePalette.star
    val Error: Color get() = activePalette.error
    val Success: Color get() = activePalette.success
}

@Composable
fun JellyfinTheme(
    skin: AppSkin = AppSkin.NETFLIX,
    content: @Composable () -> Unit,
) {
    JellyfinColors.applySkin(skin)
    val palette = SkinPalette.forSkin(skin)

    val colorScheme = darkColorScheme(
        primary = palette.primary,
        onPrimary = Color.White,
        primaryContainer = palette.primarySoft,
        onPrimaryContainer = palette.primaryLight,
        secondary = Color.White,
        background = palette.background,
        onBackground = palette.onBackground,
        surface = palette.surface,
        onSurface = palette.onBackground,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.muted,
        outline = palette.border,
        error = palette.error,
    )

    val typography = Typography(
        headlineMedium = TextStyle(
            fontSize = 26.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.5).sp,
            color = palette.onBackground,
        ),
        headlineSmall = TextStyle(
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp,
            color = palette.onBackground,
        ),
        titleLarge = TextStyle(
            fontSize = 19.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
            color = palette.onBackground,
        ),
        titleMedium = TextStyle(
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.onBackground,
        ),
        bodyMedium = TextStyle(
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = palette.onBackground,
        ),
        bodySmall = TextStyle(
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = palette.muted,
        ),
        labelMedium = TextStyle(
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.2.sp,
            color = palette.muted,
        ),
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        content = content,
    )
}
