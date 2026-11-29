package com.example.ui.theme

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
data class FolioExtendedColors(
    val success: Color,
    val successContainer: Color,
    val media: Color,
    val mediaContainer: Color,
    val subtleBorder: Color,
    val elevatedSurface: Color,
    val copyAccent: Color,
    val copyContainer: Color,
    val cutAccent: Color,
    val cutContainer: Color,
    val folderAccent: Color,
    val folderContainer: Color
)

private val LightExtendedColors = FolioExtendedColors(
    success = EmeraldDropLight,
    successContainer = EmeraldDropContainerLight,
    media = PeriwinkleMediaLight,
    mediaContainer = PeriwinkleMediaContainerLight,
    subtleBorder = SkyBorderSubtle,
    elevatedSurface = SkyTintSurfaceHigh,
    copyAccent = AzureSecondary,
    copyContainer = AzureContainer,
    cutAccent = CoralCutLight,
    cutContainer = CoralCutContainerLight,
    folderAccent = SkyPrimary,
    folderContainer = SkyPrimaryContainer
)

private val DarkExtendedColors = FolioExtendedColors(
    success = EmeraldDropDark,
    successContainer = EmeraldDropContainerDark,
    media = PeriwinkleMediaDark,
    mediaContainer = PeriwinkleMediaContainerDark,
    subtleBorder = MidnightOutlineSubtle,
    elevatedSurface = MidnightSurfaceHigh,
    copyAccent = AzureDarkSecondary,
    copyContainer = AzureDarkContainer,
    cutAccent = CoralCutDark,
    cutContainer = CoralCutContainerDark,
    folderAccent = SkyDarkPrimary,
    folderContainer = SkyDarkPrimaryContainer
)

val LocalFolioColors = staticCompositionLocalOf { LightExtendedColors }

private val CBirdLightColorScheme = lightColorScheme(
    primary = SkyPrimary,
    onPrimary = SkyOnPrimary,
    primaryContainer = SkyPrimaryContainer,
    onPrimaryContainer = SkyOnPrimaryContainer,
    secondary = AzureSecondary,
    onSecondary = AzureOnSecondary,
    secondaryContainer = AzureContainer,
    onSecondaryContainer = AzureOnContainer,
    tertiary = CoralCutLight,
    onTertiary = Color.White,
    tertiaryContainer = CoralCutContainerLight,
    onTertiaryContainer = CoralOnContainerLight,
    background = CloudCanvasBg,
    onBackground = DeepNavyInk,
    surface = PureWhiteSurface,
    onSurface = DeepNavyInk,
    surfaceVariant = SkyMistSurface,
    onSurfaceVariant = SlateBlueInk,
    surfaceContainerLowest = PureWhiteSurface,
    surfaceContainerLow = CloudCanvasBg,
    surfaceContainer = SkyMistSurface,
    surfaceContainerHigh = PureWhiteSurface,
    surfaceContainerHighest = SkyTintSurfaceHigh,
    outline = SkyBorderStrong,
    outlineVariant = SkyBorderSubtle,
    error = CoralCutLight,
    onError = Color.White,
    errorContainer = CoralCutContainerLight,
    onErrorContainer = CoralOnContainerLight
)

private val CBirdDarkColorScheme = darkColorScheme(
    primary = SkyDarkPrimary,
    onPrimary = SkyDarkOnPrimary,
    primaryContainer = SkyDarkPrimaryContainer,
    onPrimaryContainer = SkyDarkOnContainer,
    secondary = AzureDarkSecondary,
    onSecondary = AzureDarkOnSecondary,
    secondaryContainer = AzureDarkContainer,
    onSecondaryContainer = AzureDarkOnContainer,
    tertiary = CoralCutDark,
    onTertiary = CoralOnTertiaryDark,
    tertiaryContainer = CoralCutContainerDark,
    onTertiaryContainer = CoralOnContainerDark,
    background = MidnightBg,
    onBackground = IceInkPrimary,
    surface = MidnightSurface,
    onSurface = IceInkPrimary,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = IceInkSecondary,
    surfaceContainerLowest = MidnightBg,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = MidnightSurfaceVariant,
    surfaceContainerHigh = MidnightSurfaceHigh,
    surfaceContainerHighest = MidnightOutline,
    outline = MidnightOutline,
    outlineVariant = MidnightOutlineSubtle,
    error = CoralCutDark,
    onError = CoralOnTertiaryDark,
    errorContainer = CoralCutContainerDark,
    onErrorContainer = CoralOnContainerDark
)

val FolioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object FolioThemeTokens {
    val extended: FolioExtendedColors
        @Composable
        get() = LocalFolioColors.current
}

@Composable
fun FolioTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CBirdDarkColorScheme else CBirdLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalFolioColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FolioTypography,
            shapes = FolioShapes,
            content = content
        )
    }
}
