package com.folio.reader.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

private val FolioLightColorScheme = lightColorScheme(
    primary = SlateIndigoPrimary,
    onPrimary = SlateIndigoOnPrimary,
    primaryContainer = SlateIndigoPrimaryContainer,
    onPrimaryContainer = SlateIndigoOnPrimaryContainer,
    secondary = SlateSecondary,
    onSecondary = SlateOnSecondary,
    secondaryContainer = SlateSecondaryContainer,
    onSecondaryContainer = SlateOnSecondaryContainer,
    tertiary = SageTertiary,
    onTertiary = SageOnTertiary,
    tertiaryContainer = SageTertiaryContainer,
    onTertiaryContainer = SageOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = FolioErrorLight,
    onError = FolioOnErrorLight,
    errorContainer = FolioErrorContainerLight,
    onErrorContainer = FolioOnErrorContainerLight,
)

private val FolioDarkColorScheme = darkColorScheme(
    primary = SlateIndigoPrimaryDark,
    onPrimary = SlateIndigoOnPrimaryDark,
    primaryContainer = SlateIndigoPrimaryContainerDark,
    onPrimaryContainer = SlateIndigoOnPrimaryContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = SlateOnSecondaryDark,
    secondaryContainer = SlateSecondaryContainerDark,
    onSecondaryContainer = SlateOnSecondaryContainerDark,
    tertiary = SageTertiaryDark,
    onTertiary = SageOnTertiaryDark,
    tertiaryContainer = SageTertiaryContainerDark,
    onTertiaryContainer = SageOnTertiaryContainerDark,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = FolioErrorDark,
    onError = FolioOnErrorDark,
    errorContainer = FolioErrorContainerDark,
    onErrorContainer = FolioOnErrorContainerDark,
)

val LocalReadingThemePalette = staticCompositionLocalOf<ReadingThemePalette> {
    PaperDaylightPalette
}

val LocalReaderTypefaceProviders = staticCompositionLocalOf<ReaderTypefaceProviders> {
    DefaultReaderTypefaceProviders
}

object FolioTheme {
    val readingPalette: ReadingThemePalette
        @Composable
        @ReadOnlyComposable
        get() = LocalReadingThemePalette.current

    val typefaces: ReaderTypefaceProviders
        @Composable
        @ReadOnlyComposable
        get() = LocalReaderTypefaceProviders.current
}

@Composable
fun FolioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    readingTheme: ReadingThemePalette = if (darkTheme) CharcoalNightPalette else PaperDaylightPalette,
    typefaceProviders: ReaderTypefaceProviders = DefaultReaderTypefaceProviders,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> FolioDarkColorScheme
        else -> FolioLightColorScheme
    }

    CompositionLocalProvider(
        LocalReadingThemePalette provides readingTheme,
        LocalReaderTypefaceProviders provides typefaceProviders,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FolioTypography,
            shapes = FolioShapes,
            content = content,
        )
    }
}
