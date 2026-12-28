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
    val proGold: Color = Color(0xFFD9B766),
)

fun paletteFor(id: RegainThemeId): RegainPalette = when (id) {
    RegainThemeId.DAYLIGHT -> RegainPalette(
        id = id,
        isLight = true,
        background = Color(0xFFF7F8F9),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFEEF0F2),
        surfaceBorder = Color(0xFFE3E6E9),
        primary = Color(0xFF137A53),
        primaryDim = Color(0xFFE1F1EA),
        onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFF3D6A9E),
        warning = Color(0xFF8F5A0C),
        danger = Color(0xFFBE3548),
        textPrimary = Color(0xFF15171A),
        textSecondary = Color(0xFF4A4F57),
        textMuted = Color(0xFF686E77),
        proGold = Color(0xFF86660F),
    )

    RegainThemeId.AURORA -> RegainPalette(
        id = id,
        isLight = false,
        background = Color(0xFF0E0F11),
        surface = Color(0xFF17181B),
        surfaceElevated = Color(0xFF212327),
        surfaceBorder = Color(0xFF27292E),
        primary = Color(0xFF4FD69C),
        primaryDim = Color(0xFF17291F),
        onPrimary = Color(0xFF06140D),
        secondary = Color(0xFF8AB4D8),
        warning = Color(0xFFE5B567),
        danger = Color(0xFFEC7A86),
        textPrimary = Color(0xFFF1F2F4),
        textSecondary = Color(0xFFB0B4BB),
        textMuted = Color(0xFF80858E),
    )

    RegainThemeId.MINIMAL_ZEN -> RegainPalette(
        id = id,
        isLight = false,
        background = Color(0xFF000000),
        surface = Color(0xFF0F0F10),
        surfaceElevated = Color(0xFF1A1A1C),
        surfaceBorder = Color(0xFF232326),
        primary = Color(0xFFEDEDEF),
        primaryDim = Color(0xFF222225),
        onPrimary = Color(0xFF0A0A0B),
        secondary = Color(0xFFA1A1AA),
        warning = Color(0xFFE0B968),
        danger = Color(0xFFE8838F),
        textPrimary = Color(0xFFF4F4F5),
        textSecondary = Color(0xFFB4B4BB),
        textMuted = Color(0xFF808088),
    )

    RegainThemeId.MIDNIGHT_SPACE -> RegainPalette(
        id = id,
        isLight = false,
        background = Color(0xFF0C0E14),
        surface = Color(0xFF141720),
        surfaceElevated = Color(0xFF1D2130),
        surfaceBorder = Color(0xFF252A39),
        primary = Color(0xFF7AA7F5),
        primaryDim = Color(0xFF1A2540),
        onPrimary = Color(0xFF081126),
        secondary = Color(0xFFAE9CE6),
        warning = Color(0xFFE5B567),
        danger = Color(0xFFEC7A8F),
        textPrimary = Color(0xFFEEF1F8),
        textSecondary = Color(0xFFAEB5C6),
        textMuted = Color(0xFF7E869A),
    )

    RegainThemeId.FOREST_RAIN -> RegainPalette(
        id = id,
        isLight = false,
        background = Color(0xFF0D110F),
        surface = Color(0xFF151B18),
        surfaceElevated = Color(0xFF1E2621),
        surfaceBorder = Color(0xFF252F29),
        primary = Color(0xFF7CC6A4),
        primaryDim = Color(0xFF1A2B22),
        onPrimary = Color(0xFF07140E),
        secondary = Color(0xFFD6B077),
        warning = Color(0xFFD6B077),
        danger = Color(0xFFDD7F85),
        textPrimary = Color(0xFFEEF3F0),
        textSecondary = Color(0xFFAFBCB5),
        textMuted = Color(0xFF7E8D85),
    )

    RegainThemeId.SUNSET_AMBER -> RegainPalette(
        id = id,
        isLight = false,
        background = Color(0xFF12100E),
        surface = Color(0xFF1B1815),
        surfaceElevated = Color(0xFF26211D),
        surfaceBorder = Color(0xFF2F2925),
        primary = Color(0xFFE8AC66),
        primaryDim = Color(0xFF312417),
        onPrimary = Color(0xFF1C1105),
        secondary = Color(0xFFDE8E82),
        warning = Color(0xFFE6C070),
        danger = Color(0xFFE57480),
        textPrimary = Color(0xFFF6F1EC),
        textSecondary = Color(0xFFBFB4AA),
        textMuted = Color(0xFF8D837A),
    )

    RegainThemeId.LAVENDER_DUSK -> RegainPalette(
        id = id,
        isLight = false,
        background = Color(0xFF100E14),
        surface = Color(0xFF18161E),
        surfaceElevated = Color(0xFF23202B),
        surfaceBorder = Color(0xFF2C2835),
        primary = Color(0xFFAD97E8),
        primaryDim = Color(0xFF261F3B),
        onPrimary = Color(0xFF140D2A),
        secondary = Color(0xFFDA9BB2),
        warning = Color(0xFFE5BD74),
        danger = Color(0xFFE77C94),
        textPrimary = Color(0xFFF2F0F7),
        textSecondary = Color(0xFFB7B2C4),
        textMuted = Color(0xFF858093),
    )

    RegainThemeId.OCEAN_DEPTH -> RegainPalette(
        id = id,
        isLight = false,
        background = Color(0xFF0B1012),
        surface = Color(0xFF12191C),
        surfaceElevated = Color(0xFF1B2427),
        surfaceBorder = Color(0xFF222D31),
        primary = Color(0xFF5CC8C0),
        primaryDim = Color(0xFF142A2A),
        onPrimary = Color(0xFF041716),
        secondary = Color(0xFF7FB2DA),
        warning = Color(0xFFE3B46C),
        danger = Color(0xFFE77C86),
        textPrimary = Color(0xFFECF3F4),
        textSecondary = Color(0xFFABBBBE),
        textMuted = Color(0xFF7A8C90),
    )

    RegainThemeId.PAPER_SEPIA -> RegainPalette(
        id = id,
        isLight = true,
        background = Color(0xFFF7F5F0),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFEEEBE3),
        surfaceBorder = Color(0xFFE4E0D6),
        primary = Color(0xFF1F6F52),
        primaryDim = Color(0xFFE2EEE8),
        onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFF3D6488),
        warning = Color(0xFF8F5A0C),
        danger = Color(0xFFB23A4A),
        textPrimary = Color(0xFF1E1D1A),
        textSecondary = Color(0xFF55524A),
        textMuted = Color(0xFF726E65),
        proGold = Color(0xFF8A6A14),
    )
}

val LocalRegainPalette = staticCompositionLocalOf { paletteFor(RegainThemeId.DAYLIGHT) }

private val RegainTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Light, fontSize = 48.sp, lineHeight = 54.sp, letterSpacing = (-1).sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 28.sp, lineHeight = 35.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.2.sp),
)

@Composable
fun RegainTheme(
    themeId: RegainThemeId = RegainThemeId.DAYLIGHT,
    content: @Composable () -> Unit,
) {
    val palette = paletteFor(themeId)
    val base = if (palette.isLight) lightColorScheme() else darkColorScheme()
    val colorScheme = base.copy(
        primary = palette.primary,
        onPrimary = palette.onPrimary,
        primaryContainer = palette.primaryDim,
        onPrimaryContainer = palette.textPrimary,
        secondary = palette.secondary,
        secondaryContainer = palette.surfaceElevated,
        onSecondaryContainer = palette.textPrimary,
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        surfaceContainerLowest = palette.background,
        surfaceContainerLow = palette.surface,
        surfaceContainer = palette.surface,
        surfaceContainerHigh = palette.surface,
        surfaceContainerHighest = palette.surfaceElevated,
        surfaceTint = palette.surface,
        outline = palette.surfaceBorder,
        outlineVariant = palette.surfaceBorder,
        error = palette.danger,
    )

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
