package com.folio.reader

import com.folio.reader.domain.model.Annotation
import com.folio.reader.domain.model.AnnotationKind
import com.folio.reader.domain.model.ColorModel
import com.folio.reader.domain.model.Folder
import com.folio.reader.domain.model.MarginPresetDp
import com.folio.reader.domain.model.ReadingThemeId
import com.folio.reader.domain.model.RgbColor
import com.folio.reader.domain.model.TypographyPreferences
import com.folio.reader.domain.model.VaultBackupManifest
import com.folio.reader.domain.model.VaultDocument
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainModelsTest {

    private val json = Json { encodeDefaults = true }

    @Test
    fun `typography preferences enforce defaults and valid ranges`() {
        val defaults = TypographyPreferences()
        assertEquals(ReadingThemeId.PAPER_DAYLIGHT, defaults.themeId)
        assertEquals(16.5f, defaults.fontSizeSp, 0.001f)
        assertEquals(1.60f, defaults.lineSpacing, 0.001f)
        assertEquals(MarginPresetDp.BALANCED.dp, defaults.horizontalMarginDp)
        assertFalse(defaults.formulaOnlyMode)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `typography preferences reject out of range font size`() {
        TypographyPreferences(fontSizeSp = 28f)
    }

    @Test
    fun `vault document tag normalization trims lowercases deduplicates and caps at 20`() {
        val raw = (1..25).map { "  Tag_$it " } + listOf("tag_1", "   ")
        val normalized = VaultDocument.normalizeTags(raw)
        assertEquals(20, normalized.size)
        assertEquals("tag_1", normalized.first())
        assertTrue(normalized.all { it == it.lowercase() && it == it.trim() })
    }

    @Test
    fun `folder uniqueness check is case insensitive`() {
        val existing = listOf(
            Folder(id = "1", name = "Real Analysis", colorHex = "#2B5B84", createdAtEpochMs = 1L),
        )
        assertFalse(Folder.isUniqueCaseInsensitive(" real analysis ", existing))
        assertTrue(Folder.isUniqueCaseInsensitive("Topology", existing))
        assertTrue(Folder.isUniqueCaseInsensitive("Real Analysis", existing, excludeId = "1"))
    }

    @Test
    fun `backup manifest round trips with schema version 2`() {
        val manifest = VaultBackupManifest(
            exportedAtEpochMs = 123456L,
            folders = listOf(
                Folder(id = "f1", name = "Algebra", colorHex = "#2F6349", createdAtEpochMs = 100L),
            ),
            documents = listOf(
                VaultDocument(
                    id = "d1",
                    title = "Spectral Theorem",
                    folderId = "f1",
                    tags = listOf("algebra", "proofs"),
                    relativeSourcePath = "vault/d1.tex",
                    scrollProgress = 0.45f,
                    scrollOffsetPx = 320,
                    sectionCount = 4,
                    equationCount = 12,
                    updatedAtEpochMs = 200L,
                    createdAtEpochMs = 100L,
                ),
            ),
            annotations = listOf(
                Annotation(
                    id = "a1",
                    documentId = "d1",
                    kind = AnnotationKind.HIGHLIGHT,
                    anchorId = "sec_2",
                    excerpt = "Every compact self-adjoint operator...",
                    noteText = "Review proof before exam.",
                    colorHex = "#D5E5F4",
                    createdAtEpochMs = 250L,
                ),
            ),
        )
        assertEquals(2, manifest.schemaVersion)
        val encoded = json.encodeToString(manifest)
        val decoded = json.decodeFromString<VaultBackupManifest>(encoded)
        assertEquals(manifest, decoded)
        assertEquals("#2B5B84", RgbColor(43, 91, 132).toHex())
        assertEquals(ColorModel.HTML, ColorModel.valueOf("HTML"))
    }
}
