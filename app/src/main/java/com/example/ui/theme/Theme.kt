package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class GoatExtendedColors(
    val isDark: Boolean = true,
    val border: Color = DarkGlassBorderMid,
    val borderBright: Color = DarkGlassBorderBright,
    val borderSubtle: Color = DarkGlassBorderSubtle,
    val glassFill: Color = DarkGlassFillClear,
    val glassFillElevated: Color = DarkGlassFillElevated,
    val glassFillSubtle: Color = DarkGlassFillSubtle,
    val glassFillSheet: Color = DarkGlassFillSheet,
    val glassFillNav: Color = DarkGlassFillNav,
    val glassSheenTop: Color = DarkGlassSheenTop,
    val glassHighlight: Color = Color.White,
    val modalScrim: Color = Color(0x5C000000),
    val gold: Color = DarkSovereignGold,
    val goldBright: Color = DarkSovereignGoldBright,
    val goldContainer: Color = DarkSovereignGoldContainer,
    val sky: Color = DarkCyberSky,
    val skyBright: Color = DarkCyberSkyBright,
    val skyContainer: Color = DarkCyberSkyContainer,
    val verified: Color = DarkEmeraldBright,
    val verifiedContainer: Color = DarkEmeraldContainer,
    val danger: Color = DarkRoseCrimson,
    val dangerContainer: Color = DarkRoseContainer,
    val textMuted: Color = DarkTextMuted,
    val snackbarBackground: Color = Color(0xB8101C30),
    val snackbarContent: Color = Color.White,
)

private val DarkExtendedColors = GoatExtendedColors()

private val LightExtendedColors = GoatExtendedColors(
    isDark = false,
    border = LightGlassBorderMid,
    borderBright = LightGlassBorderBright,
    borderSubtle = LightGlassBorderSubtle,
    glassFill = LightGlassFillClear,
    glassFillElevated = LightGlassFillElevated,
    glassFillSubtle = LightGlassFillSubtle,
    glassFillSheet = LightGlassFillSheet,
    glassFillNav = LightGlassFillNav,
    glassSheenTop = LightGlassSheenTop,
    glassHighlight = Color.White,
    modalScrim = Color(0x3D0F172A),
    gold = LightSovereignGold,
    goldBright = LightSovereignGoldBright,
    goldContainer = LightSovereignGoldContainer,
    sky = LightCyberSky,
    skyBright = LightCyberSkyBright,
    skyContainer = LightCyberSkyContainer,
    verified = LightEmeraldPrimary,
    verifiedContainer = LightEmeraldContainer,
    danger = LightRoseCrimson,
    dangerContainer = LightRoseContainer,
    textMuted = LightTextMuted,
    snackbarBackground = Color(0xDCEAF2FA),
    snackbarContent = LightTextPrimary,
)

val LocalGoatColors = staticCompositionLocalOf { DarkExtendedColors }

private val GoatDarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = DarkEmeraldBright,
    secondary = DarkSovereignGold,
    onSecondary = Color.White,
    secondaryContainer = DarkSovereignGoldContainer,
    onSecondaryContainer = DarkSovereignGoldBright,
    tertiary = DarkCyberSky,
    onTertiary = Color.White,
    tertiaryContainer = DarkCyberSkyContainer,
    onTertiaryContainer = DarkCyberSkyBright,
    background = ObsidianVoid,
    onBackground = DarkTextPrimary,
    surface = DarkGlassFillClear,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkGlassFillElevated,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = Color(0x10FFFFFF),
    surfaceContainerLow = DarkGlassFillSubtle,
    surfaceContainer = DarkGlassFillElevated,
    surfaceContainerHigh = ObsidianHighest,
    surfaceContainerHighest = Color(0xFF334B75),
    outline = DarkGlassBorderMid,
    outlineVariant = DarkGlassBorderSubtle,
    error = DarkRoseCrimson,
    onError = Color.White,
    errorContainer = DarkRoseContainer,
    onErrorContainer = Color(0xFFFFDCE3),
)

private val GoatLightColorScheme = lightColorScheme(
    primary = LightEmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = LightEmeraldContainer,
    onPrimaryContainer = LightEmeraldBright,
    secondary = LightSovereignGold,
    onSecondary = Color.White,
    secondaryContainer = LightSovereignGoldContainer,
    onSecondaryContainer = LightSovereignGoldBright,
    tertiary = LightCyberSky,
    onTertiary = Color.White,
    tertiaryContainer = LightCyberSkyContainer,
    onTertiaryContainer = LightCyberSkyBright,
    background = PearlVoid,
    onBackground = LightTextPrimary,
    surface = LightGlassFillClear,
    onSurface = LightTextPrimary,
    surfaceVariant = LightGlassFillElevated,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = Color(0x38FFFFFF),
    surfaceContainerLow = LightGlassFillSubtle,
    surfaceContainer = LightGlassFillElevated,
    surfaceContainerHigh = PearlHighest,
    surfaceContainerHighest = Color(0xFFD0E1F2),
    outline = LightGlassBorderMid,
    outlineVariant = LightGlassBorderSubtle,
    error = LightRoseCrimson,
    onError = Color.White,
    errorContainer = LightRoseContainer,
    onErrorContainer = Color(0xFF881337),
)

private val GoatShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun GoatAccountTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val colorScheme = if (darkTheme) GoatDarkColorScheme else GoatLightColorScheme

    CompositionLocalProvider(LocalGoatColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GoatTypography,
            shapes = GoatShapes,
            content = content,
        )
    }
}

object GoatTheme {
    val colors: GoatExtendedColors
        @Composable
        get() = LocalGoatColors.current
}
