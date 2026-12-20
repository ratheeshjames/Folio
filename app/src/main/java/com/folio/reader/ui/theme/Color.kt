package com.folio.reader.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Slate-indigo dynamic fallback palette (Light)
val SlateIndigoPrimary = Color(0xFF2B5B84)
val SlateIndigoOnPrimary = Color(0xFFFFFFFF)
val SlateIndigoPrimaryContainer = Color(0xFFD5E5F4)
val SlateIndigoOnPrimaryContainer = Color(0xFF0E2C47)

val SlateSecondary = Color(0xFF4A6572)
val SlateOnSecondary = Color(0xFFFFFFFF)
val SlateSecondaryContainer = Color(0xFFDDE7EC)
val SlateOnSecondaryContainer = Color(0xFF1A2D36)

val SageTertiary = Color(0xFF5E7368)
val SageOnTertiary = Color(0xFFFFFFFF)
val SageTertiaryContainer = Color(0xFFDFEAE4)
val SageOnTertiaryContainer = Color(0xFF1B2B23)

val LightBackground = Color(0xFFF8F9FB)
val LightSurface = Color(0xFFF8F9FB)
val LightSurfaceVariant = Color(0xFFECEFF4)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF3F5F8)
val LightSurfaceContainer = Color(0xFFECEFF4)
val LightSurfaceContainerHigh = Color(0xFFE5E9F0)
val LightSurfaceContainerHighest = Color(0xFFDDE2EB)
val LightOnSurface = Color(0xFF1C1E21)
val LightOnSurfaceVariant = Color(0xFF4B5563)
val LightOutline = Color(0xFF7B8594)
val LightOutlineVariant = Color(0xFFD8DEE8)

// Slate-indigo dynamic fallback palette (Dark)
val SlateIndigoPrimaryDark = Color(0xFF9AC5EB)
val SlateIndigoOnPrimaryDark = Color(0xFF0F2F4B)
val SlateIndigoPrimaryContainerDark = Color(0xFF1E4466)
val SlateIndigoOnPrimaryContainerDark = Color(0xFFD5E5F4)

val SlateSecondaryDark = Color(0xFFB4C8D3)
val SlateOnSecondaryDark = Color(0xFF1F333D)
val SlateSecondaryContainerDark = Color(0xFF334954)
val SlateOnSecondaryContainerDark = Color(0xFFDDE7EC)

val SageTertiaryDark = Color(0xFFB5CEC1)
val SageOnTertiaryDark = Color(0xFF21352B)
val SageTertiaryContainerDark = Color(0xFF364E42)
val SageOnTertiaryContainerDark = Color(0xFFDFEAE4)

val DarkBackground = Color(0xFF16181D)
val DarkSurface = Color(0xFF16181D)
val DarkSurfaceVariant = Color(0xFF242832)
val DarkSurfaceContainerLowest = Color(0xFF0F1115)
val DarkSurfaceContainerLow = Color(0xFF1B1E25)
val DarkSurfaceContainer = Color(0xFF21252D)
val DarkSurfaceContainerHigh = Color(0xFF282C36)
val DarkSurfaceContainerHighest = Color(0xFF313642)
val DarkOnSurface = Color(0xFFE6E8EE)
val DarkOnSurfaceVariant = Color(0xFFA7B0BE)
val DarkOutline = Color(0xFF737C8C)
val DarkOutlineVariant = Color(0xFF2F3440)

val FolioErrorLight = Color(0xFFB3261E)
val FolioOnErrorLight = Color(0xFFFFFFFF)
val FolioErrorContainerLight = Color(0xFFF9DEDC)
val FolioOnErrorContainerLight = Color(0xFF410E0B)

val FolioErrorDark = Color(0xFFF2B8B5)
val FolioOnErrorDark = Color(0xFF601410)
val FolioErrorContainerDark = Color(0xFF8C1D18)
val FolioOnErrorContainerDark = Color(0xFFF9DEDC)

/**
 * Strongly typed eye-care palette defining a calibrated reading surface.
 */
@Immutable
data class ReadingThemePalette(
    val id: String,
    val displayName: String,
    val background: Color,
    val foreground: Color,
    val accent: Color,
    val surfaceElevated: Color,
    val subtleDivider: Color,
    val isDark: Boolean,
    val minContrast: Float,
)

val PaperDaylightPalette = ReadingThemePalette(
    id = "paper_daylight",
    displayName = "Paper Daylight",
    background = Color(0xFFFAF9F6),
    foreground = Color(0xFF1C1E21),
    accent = Color(0xFF2B5B84),
    surfaceElevated = Color(0xFFFFFFFF),
    subtleDivider = Color(0xFFE6E4DE),
    isDark = false,
    minContrast = 4.5f,
)

val WarmSepiaPalette = ReadingThemePalette(
    id = "warm_sepia",
    displayName = "Warm Sepia",
    background = Color(0xFFF4EDE1),
    foreground = Color(0xFF2B2218),
    accent = Color(0xFF7A4E24),
    surfaceElevated = Color(0xFFFAF4EB),
    subtleDivider = Color(0xFFE2D6C3),
    isDark = false,
    minContrast = 4.5f,
)

val SageEyeRestPalette = ReadingThemePalette(
    id = "sage_eye_rest",
    displayName = "Sage Eye-Rest",
    background = Color(0xFFEAF0E8),
    foreground = Color(0xFF1D2820),
    accent = Color(0xFF2F6349),
    surfaceElevated = Color(0xFFF3F7F1),
    subtleDivider = Color(0xFFD2DDD0),
    isDark = false,
    minContrast = 4.5f,
)

val CharcoalNightPalette = ReadingThemePalette(
    id = "charcoal_night",
    displayName = "Charcoal Night",
    background = Color(0xFF16181D),
    foreground = Color(0xFFE6E8EE),
    accent = Color(0xFF8AB4F8),
    surfaceElevated = Color(0xFF1F232B),
    subtleDivider = Color(0xFF2C313C),
    isDark = true,
    minContrast = 4.5f,
)

val AmoledMidnightPalette = ReadingThemePalette(
    id = "amoled_midnight",
    displayName = "AMOLED Midnight",
    background = Color(0xFF000000),
    foreground = Color(0xFFDCE0E8),
    accent = Color(0xFF91C4F2),
    surfaceElevated = Color(0xFF0E1014),
    subtleDivider = Color(0xFF1E222A),
    isDark = true,
    minContrast = 7.0f,
)

val CuratedReadingThemes: List<ReadingThemePalette> = listOf(
    PaperDaylightPalette,
    WarmSepiaPalette,
    SageEyeRestPalette,
    CharcoalNightPalette,
    AmoledMidnightPalette,
)
