package com.folio.reader.domain

import com.folio.reader.data.archive.ZipArchiveAdapter
import com.folio.reader.domain.color.WcagColorAdapter
import com.folio.reader.domain.model.ReadingTheme
import com.folio.reader.domain.model.ReadingThemeId
import com.folio.reader.domain.model.RgbColor
import com.folio.reader.domain.model.SmartFilter
import com.folio.reader.domain.model.SortOption
import com.folio.reader.domain.model.VaultDocument
import com.folio.reader.domain.model.VaultQueryState
import com.folio.reader.domain.parser.LatexLinter
import com.folio.reader.domain.parser.LatexReflowParser
import com.folio.reader.domain.vault.VaultRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainAcceptanceTests {

    private val charcoalNight = ReadingTheme(
        id = ReadingThemeId.CHARCOAL_NIGHT,
        displayName = "Charcoal Night",
        backgroundHex = "#16181D",
        foregroundHex = "#E6E8EE",
        accentHex = "#8AB4F8",
        isDark = true,
        minContrast = 4.5f,
    )

    private val paperDaylight = ReadingTheme(
        id = ReadingThemeId.PAPER_DAYLIGHT,
        displayName = "Paper Daylight",
        backgroundHex = "#FFFFFF",
        foregroundHex = "#1C1E21",
        accentHex = "#2F5B82",
        isDark = false,
        minContrast = 4.5f,
    )

    @Test
    fun printConstraintStrippingAndMathIsolation() {
        val raw = """
            \documentclass[10pt]{article}
            \begin{document}
            \begin{multicols*}{2}
            \scriptsize
            \section{Kinematics}
            Velocity relates displacement and time via ${'$'}v = \frac{dx}{dt}${'$'}.
            ${'$'}${'$'}a = \frac{dv}{dt}${'$'}${'$'}
            \end{multicols*}
            \end{document}
        """.trimIndent()

        val result = LatexReflowParser.parseLatexToReflow(raw, paperDaylight)

        assertEquals("Kinematics", result.suggestedTitle)
        assertEquals(1, result.sectionCount)
        assertEquals(1, result.equationCount)

        val joined = result.document.blocks.joinToString("\n") { it.content }
        assertFalse("Expected multicols* stripped", joined.contains("multicols*"))
        assertFalse("Expected \\scriptsize stripped", joined.contains("\\scriptsize"))
        assertTrue("Expected inline math preserved", joined.contains("${'$'}v = \\frac{dx}{dt}${'$'}"))
        assertTrue("Expected display math preserved", joined.contains("${'$'}${'$'}a = \\frac{dv}{dt}${'$'}${'$'}"))
    }

    @Test
    fun wcagDarkThemeAdaptationRaisesContrastToMinimum() {
        val darkBlue = RgbColor(red = 0x00, green = 0x00, blue = 0x80)
        val charcoalBg = WcagColorAdapter.parseHexRgb("#16181D")!!

        val initialRatio = WcagColorAdapter.contrastRatio(darkBlue, charcoalBg)
        assertTrue("Expected #000080 to fail WCAG contrast on #16181D", initialRatio < 4.5)

        val adaptedHex = WcagColorAdapter.adaptColorForTheme(
            fg = darkBlue,
            bgHex = "#16181D",
            minRatio = 4.5,
        )
        val adaptedRgb = WcagColorAdapter.parseHexRgb(adaptedHex)!!
        val adaptedRatio = WcagColorAdapter.contrastRatio(adaptedRgb, charcoalBg)

        assertTrue(
            "Expected adapted color $adaptedHex ratio $adaptedRatio >= 4.5",
            adaptedRatio >= 4.5,
        )
    }

    @Test
    fun computeReadingProgressHandlesZeroScrollRangeWithoutNaN() {
        val progress = VaultRules.computeReadingProgress(scrollOffsetPx = 0, maxScrollOffsetPx = 0)
        assertFalse("Progress must not be NaN", progress.isNaN())
        assertEquals(1.0f, progress, 0.0f)
    }

    @Test
    fun linterReportsUnmatchedMathDelimiterAndEnvironmentOnLineOne() {
        val source = "Energy is ${'$'}E = mc^2 and \\begin{align*} x = 1"
        val diagnostics = LatexLinter.lintLatexSource(source)

        val mathDiag = diagnostics.find { it.code == LatexLinter.CODE_UNMATCHED_MATH_DELIMITER }
        val envDiag = diagnostics.find { it.code == LatexLinter.CODE_UNMATCHED_ENVIRONMENT }

        assertTrue("Expected UNMATCHED_MATH_DELIMITER diagnostic", mathDiag != null)
        assertTrue("Expected UNMATCHED_ENVIRONMENT diagnostic", envDiag != null)
        assertEquals(1, mathDiag?.lineNumber)
        assertEquals(1, envDiag?.lineNumber)
    }

    @Test
    fun circularInputHaltsCleanlyWithinMaxDepth() {
        val files = mapOf(
            "a.tex" to "\\section{A}\n\\input{b.tex}",
            "b.tex" to "\\section{B}\n\\input{a.tex}",
        )
        val result = LatexReflowParser.parseLatexToReflow(
            rawSource = "\\input{a.tex}",
            theme = charcoalNight,
            resolver = { path -> files[path] },
        )

        val circular = result.diagnostics.filter { it.code == LatexReflowParser.CODE_CIRCULAR_INPUT }
        assertTrue("Expected at least one CIRCULAR_INPUT diagnostic", circular.isNotEmpty())
        assertTrue(
            "Expansion should remain bounded by MAX_INPUT_DEPTH",
            result.sectionCount <= LatexReflowParser.MAX_INPUT_DEPTH + 1,
        )
    }

    @Test
    fun smartFilteringAndDeterministicSorting() {
        val docA = VaultDocument(
            id = "doc_a",
            title = "Beta",
            relativeSourcePath = "doc_a/main.tex",
            isFavorite = true,
            scrollProgress = 0.4f,
            updatedAtEpochMs = 1_000L,
            createdAtEpochMs = 1_000L,
        )
        val docB = VaultDocument(
            id = "doc_b",
            title = "Alpha",
            relativeSourcePath = "doc_b/main.tex",
            isFavorite = false,
            scrollProgress = 0.0f,
            updatedAtEpochMs = 1_000L,
            createdAtEpochMs = 1_000L,
        )
        val docs = listOf(docA, docB)

        val inProgress = VaultRules.filterAndSortDocuments(
            docs = docs,
            query = VaultQueryState(activeFilter = SmartFilter.IN_PROGRESS),
        )
        assertEquals(listOf("doc_a"), inProgress.map { it.id })

        val unread = VaultRules.filterAndSortDocuments(
            docs = docs,
            query = VaultQueryState(activeFilter = SmartFilter.UNREAD),
        )
        assertEquals(listOf("doc_b"), unread.map { it.id })

        val tieBreakUpdated = VaultRules.filterAndSortDocuments(
            docs = docs,
            query = VaultQueryState(activeFilter = SmartFilter.ALL, sortOption = SortOption.UPDATED_DESC),
        )
        assertEquals(listOf("doc_a", "doc_b"), tieBreakUpdated.map { it.id })

        val byTitle = VaultRules.filterAndSortDocuments(
            docs = docs,
            query = VaultQueryState(activeFilter = SmartFilter.ALL, sortOption = SortOption.TITLE_ASC),
        )
        assertEquals(listOf("doc_b", "doc_a"), byTitle.map { it.id })
    }

    @Test
    fun typographyPreferencesClampOutOfBoundsValues() {
        val clamped = VaultRules.clampTypographyPreferences(
            fontSizeSp = 40f,
            lineSpacing = 0.5f,
            horizontalMarginDp = 18,
        )
        assertEquals(24.0f, clamped.fontSizeSp, 0.001f)
        assertEquals(1.30f, clamped.lineSpacing, 0.001f)
    }

    @Test
    fun zipArchiveRejectsTraversalAndAbsolutePaths() {
        assertThrows(SecurityException::class.java) {
            ZipArchiveAdapter.validateArchiveEntryPath("../evil.tex")
        }
        assertThrows(SecurityException::class.java) {
            ZipArchiveAdapter.validateArchiveEntryPath("/etc/passwd")
        }
        assertThrows(SecurityException::class.java) {
            ZipArchiveAdapter.validateArchiveEntryPath("a/../b.tex")
        }
        assertEquals(
            "chapters/intro.tex",
            ZipArchiveAdapter.validateArchiveEntryPath("chapters/./intro.tex"),
        )
    }

    @Test
    fun backupManifestRejectsFutureSchemaVersionAndAllowsUnknownFields() {
        val futureJson = """
            {
              "schemaVersion": 99,
              "exportedAtEpochMs": 1700000000000,
              "folders": [],
              "documents": [],
              "annotations": []
            }
        """.trimIndent()
        assertThrows(IllegalArgumentException::class.java) {
            ZipArchiveAdapter.parseAndValidateManifest(futureJson)
        }

        val compatibleV2Json = """
            {
              "schemaVersion": 2,
              "exportedAtEpochMs": 1700000000000,
              "futureOptionalField": "safe-to-ignore",
              "folders": [],
              "documents": [],
              "annotations": []
            }
        """.trimIndent()
        val manifest = ZipArchiveAdapter.parseAndValidateManifest(compatibleV2Json)
        assertEquals(2, manifest.schemaVersion)
        assertEquals(1_700_000_000_000L, manifest.exportedAtEpochMs)
    }
}
