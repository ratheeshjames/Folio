package com.folio.reader.ui.theme

import android.content.Context
import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Local typeface mappings loaded strictly offline from `res/font/`.
 * Gracefully falls back to platform font families if static `.ttf` binaries
 * have not yet been copied into `app/src/main/res/font/`.
 *
 * Expected local font filenames (see `app/src/main/assets/ASSETS_README.md`):
 * - `noto_sans_regular.ttf`, `noto_sans_medium.ttf`, `noto_sans_semibold.ttf`, `noto_sans_bold.ttf`
 * - `noto_serif_regular.ttf`, `noto_serif_semibold.ttf`, `noto_serif_bold.ttf`
 * - `jetbrains_mono_regular.ttf`, `jetbrains_mono_medium.ttf`, `jetbrains_mono_bold.ttf`
 */
@Immutable
data class ReaderTypefaceProviders(
    val notoSans: FontFamily = FontFamily.SansSerif,
    val notoSerif: FontFamily = FontFamily.Serif,
    val jetbrainsMono: FontFamily = FontFamily.Monospace,
) {
    fun resolve(key: String): FontFamily = when (key) {
        KEY_NOTO_SANS -> notoSans
        KEY_NOTO_SERIF -> notoSerif
        KEY_JETBRAINS_MONO -> jetbrainsMono
        else -> notoSans
    }

    companion object {
        const val KEY_NOTO_SANS = "noto_sans"
        const val KEY_NOTO_SERIF = "noto_serif"
        const val KEY_JETBRAINS_MONO = "jetbrains_mono"
    }
}

val DefaultReaderTypefaceProviders = ReaderTypefaceProviders()

/**
 * Dynamically resolves bundled local `.ttf` resources inside `res/font/` without
 * failing compilation when binaries are omitted, and never downloads remote fonts.
 */
@Composable
fun rememberBundledReaderTypefaces(): ReaderTypefaceProviders {
    val context = LocalContext.current
    return remember(context) {
        ReaderTypefaceProviders(
            notoSans = loadBundledFontFamily(
                context = context,
                candidates = listOf(
                    "noto_sans_regular" to FontWeight.Normal,
                    "noto_sans_medium" to FontWeight.Medium,
                    "noto_sans_semibold" to FontWeight.SemiBold,
                    "noto_sans_bold" to FontWeight.Bold,
                ),
                fallback = FontFamily.SansSerif,
            ),
            notoSerif = loadBundledFontFamily(
                context = context,
                candidates = listOf(
                    "noto_serif_regular" to FontWeight.Normal,
                    "noto_serif_semibold" to FontWeight.SemiBold,
                    "noto_serif_bold" to FontWeight.Bold,
                ),
                fallback = FontFamily.Serif,
            ),
            jetbrainsMono = loadBundledFontFamily(
                context = context,
                candidates = listOf(
                    "jetbrains_mono_regular" to FontWeight.Normal,
                    "jetbrains_mono_medium" to FontWeight.Medium,
                    "jetbrains_mono_bold" to FontWeight.Bold,
                ),
                fallback = FontFamily.Monospace,
            ),
        )
    }
}

private fun loadBundledFontFamily(
    context: Context,
    candidates: List<Pair<String, FontWeight>>,
    fallback: FontFamily,
): FontFamily {
    val fonts = candidates.mapNotNull { (resName, weight) ->
        val resId = context.resources.getIdentifier(resName, "font", context.packageName)
        if (resId != 0) Font(resId = resId, weight = weight) else null
    }
    return if (fonts.isNotEmpty()) FontFamily(fonts) else fallback
}

// Clean geometric sans-serif chrome family; swaps cleanly once bundled local font binaries are added.
val FolioChromeFontFamily: FontFamily = FontFamily.SansSerif

// Feature flag for tabular lining numerals used in page counters, timers, and timestamps.
const val TABULAR_NUMERALS_FEATURE = "tnum"

fun TextStyle.withTabularNumerals(): TextStyle = copy(fontFeatureSettings = TABULAR_NUMERALS_FEATURE)

val TabularCounterStyle = TextStyle(
    fontFamily = FolioChromeFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 13.sp,
    lineHeight = 18.sp,
    letterSpacing = 0.2.sp,
    fontFeatureSettings = TABULAR_NUMERALS_FEATURE,
)

val FolioTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FolioChromeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 52.sp,
        lineHeight = 58.sp,
        letterSpacing = (-1.0).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = FolioChromeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 42.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.5).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = FolioChromeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FolioChromeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FolioChromeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FolioChromeFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FolioChromeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FolioChromeFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FolioChromeFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FolioChromeFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FolioChromeFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.15.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FolioChromeFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FolioChromeFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FolioChromeFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FolioChromeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp,
    ),
)
