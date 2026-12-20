package com.folio.reader

import androidx.compose.ui.graphics.Color
import com.folio.reader.ui.theme.AmoledMidnightPalette
import com.folio.reader.ui.theme.CharcoalNightPalette
import com.folio.reader.ui.theme.CuratedReadingThemes
import com.folio.reader.ui.theme.PaperDaylightPalette
import com.folio.reader.ui.theme.SageEyeRestPalette
import com.folio.reader.ui.theme.WarmSepiaPalette
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FolioThemeTest {

    @Test
    fun `curated reading themes contain all five eye-care palettes`() {
        assertEquals(5, CuratedReadingThemes.size)
        assertEquals(
            listOf(
                PaperDaylightPalette.id,
                WarmSepiaPalette.id,
                SageEyeRestPalette.id,
                CharcoalNightPalette.id,
                AmoledMidnightPalette.id,
            ),
            CuratedReadingThemes.map { it.id },
        )
    }

    @Test
    fun `all reading themes meet minimum foreground contrast ratios`() {
        CuratedReadingThemes.forEach { palette ->
            val ratio = contrastRatio(palette.foreground, palette.background)
            assertTrue(
                "Expected ${palette.displayName} contrast $ratio >= ${palette.minContrast}",
                ratio >= palette.minContrast,
            )
        }
    }

    @Test
    fun `all reading themes meet accent contrast and avoid AMOLED halation`() {
        CuratedReadingThemes.forEach { palette ->
            val accentRatio = contrastRatio(palette.accent, palette.background)
            assertTrue(
                "Expected ${palette.displayName} accent contrast $accentRatio >= 4.5",
                accentRatio >= 4.5f,
            )
        }
        // AMOLED Midnight uses softened off-white ink on true black to prevent halation artifacts
        assertTrue(
            "AMOLED Midnight foreground should avoid harsh pure white",
            AmoledMidnightPalette.foreground != Color.White,
        )
        assertTrue(
            "AMOLED Midnight elevated surface should remain subtly lifted above pure black",
            AmoledMidnightPalette.surfaceElevated != Color.Black,
        )
    }

    private fun contrastRatio(first: Color, second: Color): Float {
        val l1 = relativeLuminance(first)
        val l2 = relativeLuminance(second)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    private fun relativeLuminance(color: Color): Float {
        fun linearize(channel: Float): Float =
            if (channel <= 0.03928f) channel / 12.92f
            else ((channel + 0.055f) / 1.055f).pow(2.4f)

        return 0.2126f * linearize(color.red) +
            0.7152f * linearize(color.green) +
            0.0722f * linearize(color.blue)
    }
}
