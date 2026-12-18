package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode {
    DARK,
    LIGHT,
    AUTO
}

enum class AccentPalette(
    val displayName: String,
    val swatchDark: Color,
    val swatchLight: Color
) {
    CORAL("Coral", DarkPrimary, LightPrimary),
    TEAL("Teal", DarkTertiary, LightTertiary),
    MINT("Mint", DarkSuccess, LightSuccess),
    ROSE("Rose", DarkSecondary, LightSecondary),
    ROYAL_BLUE("Blue", AccentBlueDark, AccentBlueLight),
    INDIGO("Indigo", AccentIndigoDark, AccentIndigoLight),
    VIOLET("Violet", AccentVioletDark, AccentVioletLight),
    AMBER_GOLD("Amber", AccentAmberDark, AccentAmberLight),
    CRIMSON("Crimson", AccentCrimsonDark, AccentCrimsonLight),
    CYAN_SKY("Cyan", AccentCyanDark, AccentCyanLight),
    CUSTOM("Custom", Color(0xFFFFB5A0), Color(0xFFA43716))
}

enum class ButtonColorStyle(
    val displayName: String,
    val swatchDark: Color,
    val swatchLight: Color
) {
    MATCH_ACCENT("Match Accent", DarkPrimary, LightPrimary),
    CORAL("Coral", DarkPrimary, LightPrimary),
    TEAL("Teal", DarkTertiary, LightTertiary),
    MINT("Mint", DarkSuccess, LightSuccess),
    ROSE("Rose", DarkSecondary, LightSecondary),
    ROYAL_BLUE("Blue", AccentBlueDark, AccentBlueLight),
    INDIGO("Indigo", AccentIndigoDark, AccentIndigoLight),
    VIOLET("Violet", AccentVioletDark, AccentVioletLight),
    AMBER_GOLD("Amber", AccentAmberDark, AccentAmberLight),
    CRIMSON("Crimson", AccentCrimsonDark, AccentCrimsonLight),
    CYAN_SKY("Cyan", AccentCyanDark, AccentCyanLight),
    MONO_CONTRAST("Mono", Color(0xFFF3F4F6), Color(0xFF18181B)),
    CUSTOM("Custom", Color(0xFF8AB4FF), Color(0xFF1D5CE0))
}

enum class BackgroundStyle(
    val label: String,
    val darkPreview: Color,
    val lightPreview: Color
) {
    DEFAULT("Warm Default", DarkBackground, LightBackground),
    AMOLED_BLACK("AMOLED Black", AmoledDarkBackground, AmoledLightBackground),
    MIDNIGHT_SLATE("Midnight Slate", SlateDarkBackground, SlateLightBackground),
    WARM_ESPRESSO("Warm Espresso", EspressoDarkBackground, EspressoLightBackground),
    FOREST_DUSK("Forest Dusk", ForestDarkBackground, ForestLightBackground),
    DEEP_OCEAN("Deep Ocean", OceanDarkBackground, OceanLightBackground),
    PLUM_NOIR("Plum Noir", PlumDarkBackground, PlumLightBackground),
    CHARCOAL("Charcoal", CharcoalDarkBackground, CharcoalLightBackground),
    CUSTOM("Custom", Color(0xFF101828), Color(0xFFF2F6FC))
}

enum class CardStyle(val label: String) {
    DEFAULT("Filled"),
    ELEVATED("Elevated"),
    OUTLINED("Outlined"),
    TINTED("Tinted")
}

private data class SurfacePaletteTokens(
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val surfaceDim: Color,
    val surfaceBright: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val outlineVariant: Color,
    val cardContainer: Color
)

private data class AccentTokens(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color
)

fun contrastingContentColor(background: Color): Color {
    return if (background.luminance() > 0.42f) Color(0xFF141214) else Color(0xFFFFFFFF)
}

fun colorFromHexLong(argbHex: Long, fallback: Color): Color {
    return runCatching {
        val normalized = (argbHex and 0x00FFFFFFL) or 0xFF000000L
        Color(normalized.toInt())
    }.getOrElse { fallback }
}

private fun deriveCustomAccentTokens(seed: Color, isDark: Boolean): AccentTokens {
    val primary = if (isDark) {
        if (seed.luminance() < 0.28f) lerp(seed, Color.White, 0.45f) else seed
    } else {
        if (seed.luminance() > 0.45f) lerp(seed, Color.Black, 0.32f) else seed
    }
    val onPrimary = contrastingContentColor(primary)
    val primaryContainer = if (isDark) {
        lerp(Color(0xFF1C1C22), primary, 0.32f)
    } else {
        lerp(Color.White, primary, 0.18f)
    }
    val onPrimaryContainer = if (isDark) {
        lerp(primary, Color.White, 0.72f)
    } else {
        lerp(primary, Color.Black, 0.55f)
    }
    return AccentTokens(primary, onPrimary, primaryContainer, onPrimaryContainer)
}

private fun resolveAccentTokens(
    accent: AccentPalette,
    customAccentHex: Long,
    isDark: Boolean
): AccentTokens {
    return when (accent) {
        AccentPalette.CORAL -> if (isDark) {
            AccentTokens(DarkPrimary, DarkOnPrimary, DarkPrimaryContainer, DarkOnPrimaryContainer)
        } else {
            AccentTokens(LightPrimary, LightOnPrimary, LightPrimaryContainer, LightOnPrimaryContainer)
        }
        AccentPalette.TEAL -> if (isDark) {
            AccentTokens(DarkTertiary, DarkOnTertiary, DarkTertiaryContainer, DarkOnTertiaryContainer)
        } else {
            AccentTokens(LightTertiary, LightOnTertiary, LightTertiaryContainer, LightOnTertiaryContainer)
        }
        AccentPalette.MINT -> if (isDark) {
            AccentTokens(DarkSuccess, DarkOnSuccess, DarkSuccessContainer, DarkOnSuccessContainer)
        } else {
            AccentTokens(LightSuccess, LightOnSuccess, LightSuccessContainer, LightOnSuccessContainer)
        }
        AccentPalette.ROSE -> if (isDark) {
            AccentTokens(DarkRosePrimary, DarkRoseOnPrimary, DarkRosePrimaryContainer, DarkRoseOnPrimaryContainer)
        } else {
            AccentTokens(LightRosePrimary, LightRoseOnPrimary, LightRosePrimaryContainer, LightRoseOnPrimaryContainer)
        }
        AccentPalette.CUSTOM -> deriveCustomAccentTokens(
            seed = colorFromHexLong(customAccentHex, if (isDark) DarkPrimary else LightPrimary),
            isDark = isDark
        )
        else -> deriveCustomAccentTokens(
            seed = if (isDark) accent.swatchDark else accent.swatchLight,
            isDark = isDark
        )
    }
}

private fun resolveButtonColors(
    buttonStyle: ButtonColorStyle,
    customButtonHex: Long,
    accentTokens: AccentTokens,
    isDark: Boolean
): Pair<Color, Color> {
    if (buttonStyle == ButtonColorStyle.MATCH_ACCENT) {
        return accentTokens.primary to accentTokens.onPrimary
    }
    val container = when (buttonStyle) {
        ButtonColorStyle.CUSTOM -> {
            val raw = colorFromHexLong(customButtonHex, accentTokens.primary)
            if (isDark && raw.luminance() < 0.14f) lerp(raw, Color.White, 0.3f)
            else if (!isDark && raw.luminance() > 0.72f) lerp(raw, Color.Black, 0.3f)
            else raw
        }
        ButtonColorStyle.MONO_CONTRAST -> if (isDark) buttonStyle.swatchDark else buttonStyle.swatchLight
        else -> if (isDark) buttonStyle.swatchDark else buttonStyle.swatchLight
    }
    return container to contrastingContentColor(container)
}

private fun darkSurfaceTokens(style: BackgroundStyle, customBgHex: Long): SurfacePaletteTokens = when (style) {
    BackgroundStyle.DEFAULT -> SurfacePaletteTokens(
        background = DarkBackground,
        onBackground = DarkOnBackground,
        surface = DarkSurface,
        onSurface = DarkOnSurface,
        onSurfaceVariant = DarkOnSurfaceVariant,
        surfaceDim = DarkSurfaceDim,
        surfaceBright = DarkSurfaceBright,
        surfaceContainerLowest = DarkSurfaceContainerLowest,
        surfaceContainerLow = DarkSurfaceContainerLow,
        surfaceContainer = DarkSurfaceContainer,
        surfaceContainerHigh = DarkSurfaceContainerHigh,
        surfaceContainerHighest = DarkSurfaceContainerHighest,
        outlineVariant = DarkOutlineVariant,
        cardContainer = DarkSurfaceContainerLow
    )
    BackgroundStyle.AMOLED_BLACK -> SurfacePaletteTokens(
        background = AmoledDarkBackground,
        onBackground = AmoledDarkOnSurface,
        surface = AmoledDarkBackground,
        onSurface = AmoledDarkOnSurface,
        onSurfaceVariant = AmoledDarkOnSurfaceVariant,
        surfaceDim = AmoledDarkSurfaceDim,
        surfaceBright = AmoledDarkSurfaceBright,
        surfaceContainerLowest = AmoledDarkContainerLowest,
        surfaceContainerLow = AmoledDarkContainerLow,
        surfaceContainer = AmoledDarkContainer,
        surfaceContainerHigh = AmoledDarkContainerHigh,
        surfaceContainerHighest = AmoledDarkContainerHighest,
        outlineVariant = AmoledDarkOutlineVariant,
        cardContainer = AmoledDarkContainerLow
    )
    BackgroundStyle.MIDNIGHT_SLATE -> SurfacePaletteTokens(
        background = SlateDarkBackground,
        onBackground = SlateDarkOnSurface,
        surface = SlateDarkBackground,
        onSurface = SlateDarkOnSurface,
        onSurfaceVariant = SlateDarkOnSurfaceVariant,
        surfaceDim = SlateDarkSurfaceDim,
        surfaceBright = SlateDarkSurfaceBright,
        surfaceContainerLowest = SlateDarkContainerLowest,
        surfaceContainerLow = SlateDarkContainerLow,
        surfaceContainer = SlateDarkContainer,
        surfaceContainerHigh = SlateDarkContainerHigh,
        surfaceContainerHighest = SlateDarkContainerHighest,
        outlineVariant = SlateDarkOutlineVariant,
        cardContainer = SlateDarkContainerLow
    )
    BackgroundStyle.WARM_ESPRESSO -> SurfacePaletteTokens(
        background = EspressoDarkBackground,
        onBackground = EspressoDarkOnSurface,
        surface = EspressoDarkBackground,
        onSurface = EspressoDarkOnSurface,
        onSurfaceVariant = EspressoDarkOnSurfaceVariant,
        surfaceDim = EspressoDarkSurfaceDim,
        surfaceBright = EspressoDarkSurfaceBright,
        surfaceContainerLowest = EspressoDarkContainerLowest,
        surfaceContainerLow = EspressoDarkContainerLow,
        surfaceContainer = EspressoDarkContainer,
        surfaceContainerHigh = EspressoDarkContainerHigh,
        surfaceContainerHighest = EspressoDarkContainerHighest,
        outlineVariant = EspressoDarkOutlineVariant,
        cardContainer = EspressoDarkContainerLow
    )
    BackgroundStyle.FOREST_DUSK -> SurfacePaletteTokens(
        background = ForestDarkBackground,
        onBackground = ForestDarkOnSurface,
        surface = ForestDarkBackground,
        onSurface = ForestDarkOnSurface,
        onSurfaceVariant = ForestDarkOnSurfaceVariant,
        surfaceDim = ForestDarkSurfaceDim,
        surfaceBright = ForestDarkSurfaceBright,
        surfaceContainerLowest = ForestDarkContainerLowest,
        surfaceContainerLow = ForestDarkContainerLow,
        surfaceContainer = ForestDarkContainer,
        surfaceContainerHigh = ForestDarkContainerHigh,
        surfaceContainerHighest = ForestDarkContainerHighest,
        outlineVariant = ForestDarkOutlineVariant,
        cardContainer = ForestDarkContainerLow
    )
    BackgroundStyle.DEEP_OCEAN -> SurfacePaletteTokens(
        background = OceanDarkBackground,
        onBackground = OceanDarkOnSurface,
        surface = OceanDarkBackground,
        onSurface = OceanDarkOnSurface,
        onSurfaceVariant = OceanDarkOnSurfaceVariant,
        surfaceDim = OceanDarkSurfaceDim,
        surfaceBright = OceanDarkSurfaceBright,
        surfaceContainerLowest = OceanDarkContainerLowest,
        surfaceContainerLow = OceanDarkContainerLow,
        surfaceContainer = OceanDarkContainer,
        surfaceContainerHigh = OceanDarkContainerHigh,
        surfaceContainerHighest = OceanDarkContainerHighest,
        outlineVariant = OceanDarkOutlineVariant,
        cardContainer = OceanDarkContainerLow
    )
    BackgroundStyle.PLUM_NOIR -> SurfacePaletteTokens(
        background = PlumDarkBackground,
        onBackground = PlumDarkOnSurface,
        surface = PlumDarkBackground,
        onSurface = PlumDarkOnSurface,
        onSurfaceVariant = PlumDarkOnSurfaceVariant,
        surfaceDim = PlumDarkSurfaceDim,
        surfaceBright = PlumDarkSurfaceBright,
        surfaceContainerLowest = PlumDarkContainerLowest,
        surfaceContainerLow = PlumDarkContainerLow,
        surfaceContainer = PlumDarkContainer,
        surfaceContainerHigh = PlumDarkContainerHigh,
        surfaceContainerHighest = PlumDarkContainerHighest,
        outlineVariant = PlumDarkOutlineVariant,
        cardContainer = PlumDarkContainerLow
    )
    BackgroundStyle.CHARCOAL -> SurfacePaletteTokens(
        background = CharcoalDarkBackground,
        onBackground = CharcoalDarkOnSurface,
        surface = CharcoalDarkBackground,
        onSurface = CharcoalDarkOnSurface,
        onSurfaceVariant = CharcoalDarkOnSurfaceVariant,
        surfaceDim = CharcoalDarkSurfaceDim,
        surfaceBright = CharcoalDarkSurfaceBright,
        surfaceContainerLowest = CharcoalDarkContainerLowest,
        surfaceContainerLow = CharcoalDarkContainerLow,
        surfaceContainer = CharcoalDarkContainer,
        surfaceContainerHigh = CharcoalDarkContainerHigh,
        surfaceContainerHighest = CharcoalDarkContainerHighest,
        outlineVariant = CharcoalDarkOutlineVariant,
        cardContainer = CharcoalDarkContainerLow
    )
    BackgroundStyle.CUSTOM -> {
        val seed = colorFromHexLong(customBgHex, Color(0xFF1A2538))
        val bg = lerp(Color(0xFF0A0B0F), seed, 0.24f)
        val low = lerp(Color(0xFF12141B), seed, 0.28f)
        val mid = lerp(Color(0xFF181B24), seed, 0.30f)
        val high = lerp(Color(0xFF202430), seed, 0.32f)
        val highest = lerp(Color(0xFF2A2F3E), seed, 0.34f)
        SurfacePaletteTokens(
            background = bg,
            onBackground = Color(0xFFF0F2F7),
            surface = bg,
            onSurface = Color(0xFFF0F2F7),
            onSurfaceVariant = lerp(Color(0xFFC2C8D4), seed, 0.14f),
            surfaceDim = lerp(Color(0xFF06070A), seed, 0.20f),
            surfaceBright = highest,
            surfaceContainerLowest = lerp(Color(0xFF07080B), seed, 0.20f),
            surfaceContainerLow = low,
            surfaceContainer = mid,
            surfaceContainerHigh = high,
            surfaceContainerHighest = highest,
            outlineVariant = lerp(Color(0xFF343A4A), seed, 0.28f),
            cardContainer = low
        )
    }
}

private fun lightSurfaceTokens(style: BackgroundStyle, customBgHex: Long): SurfacePaletteTokens = when (style) {
    BackgroundStyle.DEFAULT -> SurfacePaletteTokens(
        background = LightBackground,
        onBackground = LightOnBackground,
        surface = LightSurface,
        onSurface = LightOnSurface,
        onSurfaceVariant = LightOnSurfaceVariant,
        surfaceDim = LightSurfaceDim,
        surfaceBright = LightSurfaceBright,
        surfaceContainerLowest = LightSurfaceContainerLowest,
        surfaceContainerLow = LightSurfaceContainerLow,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceContainerHigh,
        surfaceContainerHighest = LightSurfaceContainerHighest,
        outlineVariant = LightOutlineVariant,
        cardContainer = LightSurfaceContainerLowest
    )
    BackgroundStyle.AMOLED_BLACK -> SurfacePaletteTokens(
        background = AmoledLightBackground,
        onBackground = AmoledLightOnSurface,
        surface = AmoledLightBackground,
        onSurface = AmoledLightOnSurface,
        onSurfaceVariant = AmoledLightOnSurfaceVariant,
        surfaceDim = AmoledLightSurfaceDim,
        surfaceBright = AmoledLightSurfaceBright,
        surfaceContainerLowest = AmoledLightContainerLowest,
        surfaceContainerLow = AmoledLightContainerLow,
        surfaceContainer = AmoledLightContainer,
        surfaceContainerHigh = AmoledLightContainerHigh,
        surfaceContainerHighest = AmoledLightContainerHighest,
        outlineVariant = AmoledLightOutlineVariant,
        cardContainer = AmoledLightContainerLow
    )
    BackgroundStyle.MIDNIGHT_SLATE -> SurfacePaletteTokens(
        background = SlateLightBackground,
        onBackground = SlateLightOnSurface,
        surface = SlateLightBackground,
        onSurface = SlateLightOnSurface,
        onSurfaceVariant = SlateLightOnSurfaceVariant,
        surfaceDim = SlateLightSurfaceDim,
        surfaceBright = SlateLightSurfaceBright,
        surfaceContainerLowest = SlateLightContainerLowest,
        surfaceContainerLow = SlateLightContainerLow,
        surfaceContainer = SlateLightContainer,
        surfaceContainerHigh = SlateLightContainerHigh,
        surfaceContainerHighest = SlateLightContainerHighest,
        outlineVariant = SlateLightOutlineVariant,
        cardContainer = SlateLightContainerLowest
    )
    BackgroundStyle.WARM_ESPRESSO -> SurfacePaletteTokens(
        background = EspressoLightBackground,
        onBackground = EspressoLightOnSurface,
        surface = EspressoLightBackground,
        onSurface = EspressoLightOnSurface,
        onSurfaceVariant = EspressoLightOnSurfaceVariant,
        surfaceDim = EspressoLightSurfaceDim,
        surfaceBright = EspressoLightSurfaceBright,
        surfaceContainerLowest = EspressoLightContainerLowest,
        surfaceContainerLow = EspressoLightContainerLow,
        surfaceContainer = EspressoLightContainer,
        surfaceContainerHigh = EspressoLightContainerHigh,
        surfaceContainerHighest = EspressoLightContainerHighest,
        outlineVariant = EspressoLightOutlineVariant,
        cardContainer = EspressoLightContainerLowest
    )
    BackgroundStyle.FOREST_DUSK -> SurfacePaletteTokens(
        background = ForestLightBackground,
        onBackground = ForestLightOnSurface,
        surface = ForestLightBackground,
        onSurface = ForestLightOnSurface,
        onSurfaceVariant = ForestLightOnSurfaceVariant,
        surfaceDim = ForestLightSurfaceDim,
        surfaceBright = ForestLightSurfaceBright,
        surfaceContainerLowest = ForestLightContainerLowest,
        surfaceContainerLow = ForestLightContainerLow,
        surfaceContainer = ForestLightContainer,
        surfaceContainerHigh = ForestLightContainerHigh,
        surfaceContainerHighest = ForestLightContainerHighest,
        outlineVariant = ForestLightOutlineVariant,
        cardContainer = ForestLightContainerLowest
    )
    BackgroundStyle.DEEP_OCEAN -> SurfacePaletteTokens(
        background = OceanLightBackground,
        onBackground = OceanLightOnSurface,
        surface = OceanLightBackground,
        onSurface = OceanLightOnSurface,
        onSurfaceVariant = OceanLightOnSurfaceVariant,
        surfaceDim = OceanLightSurfaceDim,
        surfaceBright = OceanLightSurfaceBright,
        surfaceContainerLowest = OceanLightContainerLowest,
        surfaceContainerLow = OceanLightContainerLow,
        surfaceContainer = OceanLightContainer,
        surfaceContainerHigh = OceanLightContainerHigh,
        surfaceContainerHighest = OceanLightContainerHighest,
        outlineVariant = OceanLightOutlineVariant,
        cardContainer = OceanLightContainerLowest
    )
    BackgroundStyle.PLUM_NOIR -> SurfacePaletteTokens(
        background = PlumLightBackground,
        onBackground = PlumLightOnSurface,
        surface = PlumLightBackground,
        onSurface = PlumLightOnSurface,
        onSurfaceVariant = PlumLightOnSurfaceVariant,
        surfaceDim = PlumLightSurfaceDim,
        surfaceBright = PlumLightSurfaceBright,
        surfaceContainerLowest = PlumLightContainerLowest,
        surfaceContainerLow = PlumLightContainerLow,
        surfaceContainer = PlumLightContainer,
        surfaceContainerHigh = PlumLightContainerHigh,
        surfaceContainerHighest = PlumLightContainerHighest,
        outlineVariant = PlumLightOutlineVariant,
        cardContainer = PlumLightContainerLowest
    )
    BackgroundStyle.CHARCOAL -> SurfacePaletteTokens(
        background = CharcoalLightBackground,
        onBackground = CharcoalLightOnSurface,
        surface = CharcoalLightBackground,
        onSurface = CharcoalLightOnSurface,
        onSurfaceVariant = CharcoalLightOnSurfaceVariant,
        surfaceDim = CharcoalLightSurfaceDim,
        surfaceBright = CharcoalLightSurfaceBright,
        surfaceContainerLowest = CharcoalLightContainerLowest,
        surfaceContainerLow = CharcoalLightContainerLow,
        surfaceContainer = CharcoalLightContainer,
        surfaceContainerHigh = CharcoalLightContainerHigh,
        surfaceContainerHighest = CharcoalLightContainerHighest,
        outlineVariant = CharcoalLightOutlineVariant,
        cardContainer = CharcoalLightContainerLowest
    )
    BackgroundStyle.CUSTOM -> {
        val seed = colorFromHexLong(customBgHex, Color(0xFF4F7AC7))
        val bg = lerp(Color(0xFFFAFBFD), seed, 0.12f)
        val low = lerp(Color(0xFFF3F5FA), seed, 0.16f)
        val mid = lerp(Color(0xFFEBEEF6), seed, 0.20f)
        val high = lerp(Color(0xFFE1E6F0), seed, 0.24f)
        val highest = lerp(Color(0xFFD7DDEA), seed, 0.28f)
        SurfacePaletteTokens(
            background = bg,
            onBackground = Color(0xFF151821),
            surface = bg,
            onSurface = Color(0xFF151821),
            onSurfaceVariant = lerp(Color(0xFF4C5261), seed, 0.15f),
            surfaceDim = high,
            surfaceBright = Color.White,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = low,
            surfaceContainer = mid,
            surfaceContainerHigh = high,
            surfaceContainerHighest = highest,
            outlineVariant = lerp(Color(0xFFC9D0DC), seed, 0.24f),
            cardContainer = Color.White
        )
    }
}

@Immutable
data class SavePocketExtendedColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val cardContainer: Color,
    val buttonContainer: Color = DarkPrimary,
    val onButtonContainer: Color = DarkOnPrimary,
    val cardStyle: CardStyle = CardStyle.DEFAULT,
    val cardBorderColor: Color = DarkOutlineVariant,
    val cardElevation: Dp = 0.dp
)

val LocalSavePocketColors = staticCompositionLocalOf {
    SavePocketExtendedColors(
        success = DarkSuccess,
        onSuccess = DarkOnSuccess,
        successContainer = DarkSuccessContainer,
        onSuccessContainer = DarkOnSuccessContainer,
        cardContainer = DarkSurfaceContainerLow,
        buttonContainer = DarkPrimary,
        onButtonContainer = DarkOnPrimary,
        cardStyle = CardStyle.DEFAULT,
        cardBorderColor = DarkOutlineVariant,
        cardElevation = 0.dp
    )
}

val SavePocketShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private fun buildDarkColorScheme(
    accentTokens: AccentTokens,
    surfaceTokens: SurfacePaletteTokens
): ColorScheme = darkColorScheme(
    primary = accentTokens.primary,
    onPrimary = accentTokens.onPrimary,
    primaryContainer = accentTokens.primaryContainer,
    onPrimaryContainer = accentTokens.onPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = surfaceTokens.background,
    onBackground = surfaceTokens.onBackground,
    surface = surfaceTokens.surface,
    onSurface = surfaceTokens.onSurface,
    surfaceVariant = surfaceTokens.surfaceContainerHigh,
    onSurfaceVariant = surfaceTokens.onSurfaceVariant,
    surfaceDim = surfaceTokens.surfaceDim,
    surfaceBright = surfaceTokens.surfaceBright,
    surfaceContainerLowest = surfaceTokens.surfaceContainerLowest,
    surfaceContainerLow = surfaceTokens.surfaceContainerLow,
    surfaceContainer = surfaceTokens.surfaceContainer,
    surfaceContainerHigh = surfaceTokens.surfaceContainerHigh,
    surfaceContainerHighest = surfaceTokens.surfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = surfaceTokens.outlineVariant
)

private fun buildLightColorScheme(
    accentTokens: AccentTokens,
    surfaceTokens: SurfacePaletteTokens
): ColorScheme = lightColorScheme(
    primary = accentTokens.primary,
    onPrimary = accentTokens.onPrimary,
    primaryContainer = accentTokens.primaryContainer,
    onPrimaryContainer = accentTokens.onPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = surfaceTokens.background,
    onBackground = surfaceTokens.onBackground,
    surface = surfaceTokens.surface,
    onSurface = surfaceTokens.onSurface,
    surfaceVariant = surfaceTokens.surfaceContainerHigh,
    onSurfaceVariant = surfaceTokens.onSurfaceVariant,
    surfaceDim = surfaceTokens.surfaceDim,
    surfaceBright = surfaceTokens.surfaceBright,
    surfaceContainerLowest = surfaceTokens.surfaceContainerLowest,
    surfaceContainerLow = surfaceTokens.surfaceContainerLow,
    surfaceContainer = surfaceTokens.surfaceContainer,
    surfaceContainerHigh = surfaceTokens.surfaceContainerHigh,
    surfaceContainerHighest = surfaceTokens.surfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = surfaceTokens.outlineVariant
)

@Composable
fun SavePocketTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentPalette: AccentPalette = AccentPalette.CORAL,
    backgroundStyle: BackgroundStyle = BackgroundStyle.DEFAULT,
    customAccentHex: Long = 0xFFFFB5A0L,
    buttonColorStyle: ButtonColorStyle = ButtonColorStyle.MATCH_ACCENT,
    customButtonHex: Long = 0xFF8AB4FFL,
    customBackgroundHex: Long = 0xFF1A2538L,
    cardStyle: CardStyle = CardStyle.DEFAULT,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.AUTO -> isSystemInDarkTheme()
    }

    val surfaceTokens = if (isDark) {
        darkSurfaceTokens(backgroundStyle, customBackgroundHex)
    } else {
        lightSurfaceTokens(backgroundStyle, customBackgroundHex)
    }

    val accentTokens = resolveAccentTokens(accentPalette, customAccentHex, isDark)
    val (buttonBg, buttonOnBg) = resolveButtonColors(buttonColorStyle, customButtonHex, accentTokens, isDark)
    val colorScheme = if (isDark) {
        buildDarkColorScheme(accentTokens, surfaceTokens)
    } else {
        buildLightColorScheme(accentTokens, surfaceTokens)
    }

    val resolvedCardContainer = when (cardStyle) {
        CardStyle.DEFAULT -> surfaceTokens.cardContainer
        CardStyle.ELEVATED -> surfaceTokens.surfaceContainer
        CardStyle.OUTLINED -> surfaceTokens.surface
        CardStyle.TINTED -> lerp(surfaceTokens.cardContainer, accentTokens.primary, if (isDark) 0.12f else 0.08f)
    }
    val resolvedCardBorder = when (cardStyle) {
        CardStyle.OUTLINED -> accentTokens.primary.copy(alpha = 0.55f)
        CardStyle.ELEVATED -> surfaceTokens.outlineVariant.copy(alpha = 0.45f)
        else -> surfaceTokens.outlineVariant
    }
    val resolvedCardElevation = when (cardStyle) {
        CardStyle.ELEVATED -> 4.dp
        else -> 0.dp
    }

    val extendedColors = if (isDark) {
        SavePocketExtendedColors(
            success = DarkSuccess,
            onSuccess = DarkOnSuccess,
            successContainer = DarkSuccessContainer,
            onSuccessContainer = DarkOnSuccessContainer,
            cardContainer = resolvedCardContainer,
            buttonContainer = buttonBg,
            onButtonContainer = buttonOnBg,
            cardStyle = cardStyle,
            cardBorderColor = resolvedCardBorder,
            cardElevation = resolvedCardElevation
        )
    } else {
        SavePocketExtendedColors(
            success = LightSuccess,
            onSuccess = LightOnSuccess,
            successContainer = LightSuccessContainer,
            onSuccessContainer = LightOnSuccessContainer,
            cardContainer = resolvedCardContainer,
            buttonContainer = buttonBg,
            onButtonContainer = buttonOnBg,
            cardStyle = cardStyle,
            cardBorderColor = resolvedCardBorder,
            cardElevation = resolvedCardElevation
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    CompositionLocalProvider(LocalSavePocketColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SavePocketTypography,
            shapes = SavePocketShapes,
            content = content
        )
    }
}
