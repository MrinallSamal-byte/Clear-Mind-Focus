package com.regain.clone.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.regain.clone.data.model.RegainThemeId

@Immutable
data class RegainPalette(
    val id: RegainThemeId,
    val isLight: Boolean,
    val background: Color,
    val backgroundAlt: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceBorder: Color,
    val primary: Color,
    val primaryDim: Color,
    val onPrimary: Color,
    val secondary: Color,
    val warning: Color,
    val danger: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val proGold: Color = Color(0xFFFFC845),
    val glowTop: Color,
    val glowBottom: Color,
)

fun paletteFor(id: RegainThemeId): RegainPalette = when (id) {
    RegainThemeId.AURORA -> RegainPalette(
        id = id,
        isLight = false,
        background = Color(0xFF0A0E14),
        backgroundAlt = Color(0xFF0D141C),
        surface = Color(0xFF121A24),
        surfaceElevated = Color(0xFF192432),
        surfaceBorder = Color(0xFF233245),
        primary = Color(0xFF22E58B),
        primaryDim = Color(0xFF124633),
        onPrimary = Color(0xFF041910),
        secondary = Color(0xFF56CCF2),
        warning = Color(0xFFFFB547),
        danger = Color(0xFFFF5C72),
        textPrimary = Color(0xFFF3F7FB),
        textSecondary = Color(0xFFB5C3D4),
        textMuted = Color(0xFF7B8CA1),
        glowTop = Color(0x3322E58B),
        glowBottom = Color(0x1F56CCF2),
    )

    RegainThemeId.MINIMAL_ZEN -> RegainPalette(
        id = id,
        isLight = false,
        background = Color(0xFF000000),
        backgroundAlt = Color(0xFF080808),
        surface = Color(0xFF111214),
        surfaceElevated = Color(0xFF1B1D21),
        surfaceBorder = Color(0xFF282B31),
        primary = Color(0xFFE5EAF0),
        primaryDim = Color(0xFF2B2E34),
        onPrimary = Color(0xFF08090B),
        secondary = Color(0xFF94A3B8),
        warning = Color(0xFFFBBF24),
        danger = Color(0xFFFB7185),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFFCBD5E1),
        textMuted = Color(0xFF64748B),
        glowTop = Color(0x18FFFFFF),
        glowBottom = Color(0x0D94A3B8),
    )

    RegainThemeId.MIDNIGHT_SPACE -> RegainPalette(
        id = id,
        isLight = false,
        background = Color(0xFF060916),
        backgroundAlt = Color(0xFF0B1126),
        surface = Color(0xFF111A36),
        surfaceElevated = Color(0xFF19264A),
        surfaceBorder = Color(0xFF27396B),
        primary = Color(0xFF5B9DFF),
        primaryDim = Color(0xFF18305C),
        onPrimary = Color(0xFF041024),
        secondary = Color(0xFFA78BFA),
        warning = Color(0xFFFFC15E),
        danger = Color(0xFFFF6B8A),
        textPrimary = Color(0xFFF0F4FF),
        textSecondary = Color(0xFFB3C2E8),
        textMuted = Color(0xFF7286BA),
        glowTop = Color(0x385B9DFF),
        glowBottom = Color(0x28A78BFA),
    )

    RegainThemeId.FOREST_RAIN -> RegainPalette(
        id = id,
        isLight = false,
        background = Color(0xFF08120F),
        backgroundAlt = Color(0xFF0E1B16),
        surface = Color(0xFF13241D),
        surfaceElevated = Color(0xFF1B3329),
        surfaceBorder = Color(0xFF28483A),
        primary = Color(0xFF4FD1A5),
        primaryDim = Color(0xFF184234),
        onPrimary = Color(0xFF051811),
        secondary = Color(0xFFF5B762),
        warning = Color(0xFFF5B762),
        danger = Color(0xFFEF6C75),
        textPrimary = Color(0xFFEEF7F3),
        textSecondary = Color(0xFFB2CFC3),
        textMuted = Color(0xFF739588),
        glowTop = Color(0x304FD1A5),
        glowBottom = Color(0x1FF5B762),
    )

    RegainThemeId.SUNSET_AMBER -> RegainPalette(
        id = id,
        isLight = false,
        background = Color(0xFF130C0A),
        backgroundAlt = Color(0xFF1C120E),
        surface = Color(0xFF241712),
        surfaceElevated = Color(0xFF31201A),
        surfaceBorder = Color(0xFF472F26),
        primary = Color(0xFFFFB454),
        primaryDim = Color(0xFF4E3012),
        onPrimary = Color(0xFF1E0F02),
        secondary = Color(0xFFFF7A6B),
        warning = Color(0xFFFFC861),
        danger = Color(0xFFFF5F73),
        textPrimary = Color(0xFFFFF4EB),
        textSecondary = Color(0xFFE0C2AD),
        textMuted = Color(0xFF9F7E68),
        glowTop = Color(0x36FFB454),
        glowBottom = Color(0x24FF7A6B),
    )

    RegainThemeId.LAVENDER_DUSK -> RegainPalette(
        id = id,
        isLight = false,
        background = Color(0xFF0E0A17),
        backgroundAlt = Color(0xFF150F23),
        surface = Color(0xFF1D152E),
        surfaceElevated = Color(0xFF291E40),
        surfaceBorder = Color(0xFF3C2D59),
        primary = Color(0xFFB08CFF),
        primaryDim = Color(0xFF322354),
        onPrimary = Color(0xFF130829),
        secondary = Color(0xFFF48FB1),
        warning = Color(0xFFFFCA6B),
        danger = Color(0xFFFF6B8E),
        textPrimary = Color(0xFFF5F0FF),
        textSecondary = Color(0xFFCBBFE3),
        textMuted = Color(0xFF887BA6),
        glowTop = Color(0x36B08CFF),
        glowBottom = Color(0x22F48FB1),
    )

    RegainThemeId.OCEAN_DEPTH -> RegainPalette(
        id = id,
        isLight = false,
        background = Color(0xFF051016),
        backgroundAlt = Color(0xFF081A22),
        surface = Color(0xFF0E2530),
        surfaceElevated = Color(0xFF153443),
        surfaceBorder = Color(0xFF204B5E),
        primary = Color(0xFF2CE0D0),
        primaryDim = Color(0xFF0F4442),
        onPrimary = Color(0xFF031917),
        secondary = Color(0xFF56B4F5),
        warning = Color(0xFFFFBD59),
        danger = Color(0xFFFF667A),
        textPrimary = Color(0xFFECFBFC),
        textSecondary = Color(0xFFAAD2D9),
        textMuted = Color(0xFF6B98A2),
        glowTop = Color(0x342CE0D0),
        glowBottom = Color(0x2456B4F5),
    )

    RegainThemeId.PAPER_SEPIA -> RegainPalette(
        id = id,
        isLight = true,
        background = Color(0xFFF5EFE3),
        backgroundAlt = Color(0xFFEDE5D5),
        surface = Color(0xFFFFFCF5),
        surfaceElevated = Color(0xFFEFE7D7),
        surfaceBorder = Color(0xFFD8CCB7),
        primary = Color(0xFF157A57),
        primaryDim = Color(0xFFD6EDE3),
        onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFF2D6A9F),
        warning = Color(0xFFB46A09),
        danger = Color(0xFFC2364A),
        textPrimary = Color(0xFF1D1B16),
        textSecondary = Color(0xFF4F493E),
        textMuted = Color(0xFF7B7363),
        glowTop = Color(0x1E157A57),
        glowBottom = Color(0x142D6A9F),
    )
}

val LocalRegainPalette = staticCompositionLocalOf { paletteFor(RegainThemeId.AURORA) }

private val RegainTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 48.sp, lineHeight = 52.sp, letterSpacing = (-1.2).sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 0.4.sp),
)

@Composable
fun RegainTheme(
    themeId: RegainThemeId = RegainThemeId.AURORA,
    content: @Composable () -> Unit,
) {
    val palette = paletteFor(themeId)
    val colorScheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            secondary = palette.secondary,
            background = palette.background,
            surface = palette.surface,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.danger,
        )
    } else {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            secondary = palette.secondary,
            background = palette.background,
            surface = palette.surface,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.danger,
        )
    }

    CompositionLocalProvider(LocalRegainPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RegainTypography,
            content = content,
        )
    }
}

object RegainColors {
    val palette: RegainPalette
        @Composable get() = LocalRegainPalette.current
}
