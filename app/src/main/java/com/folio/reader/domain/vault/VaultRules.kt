package com.folio.reader.domain.vault

import com.folio.reader.domain.model.Folder
import com.folio.reader.domain.model.MarginPresetDp
import com.folio.reader.domain.model.SmartFilter
import com.folio.reader.domain.model.SortOption
import com.folio.reader.domain.model.TypographyPreferences
import com.folio.reader.domain.model.VaultDocument
import com.folio.reader.domain.model.VaultQueryState

/**
 * Pure domain rules for Vault filtering, deterministic sorting, progress math,
 * typography clamping, tag normalization, and folder validation. Zero Android imports.
 */
object VaultRules {

    sealed interface FolderValidationResult {
        data object Valid : FolderValidationResult
        data class Invalid(val reason: String) : FolderValidationResult
    }

    fun filterAndSortDocuments(
        docs: List<VaultDocument>,
        query: VaultQueryState,
    ): List<VaultDocument> {
        val search = query.searchQuery.trim().lowercase().removePrefix("#")

        val filtered = docs.filter { doc ->
            val folderOk = query.activeFolderId == null || doc.folderId == query.activeFolderId
            val tagOk = query.activeTag == null || doc.tags.contains(query.activeTag.trim().lowercase())
            val searchOk = search.isEmpty() ||
                doc.title.lowercase().contains(search) ||
                doc.tags.any { it.contains(search) }

            val filterOk = when (query.activeFilter) {
                SmartFilter.ALL -> true
                SmartFilter.FAVORITES -> doc.isFavorite
                SmartFilter.UNREAD -> doc.scrollProgress == 0f
                SmartFilter.IN_PROGRESS -> doc.scrollProgress > 0f && doc.scrollProgress < 1f
                SmartFilter.RECENT -> doc.lastOpenedAtEpochMs != null
            }

            folderOk && tagOk && searchOk && filterOk
        }

        val comparator: Comparator<VaultDocument> = when (query.sortOption) {
            SortOption.UPDATED_DESC -> compareByDescending<VaultDocument> { it.updatedAtEpochMs }
                .thenBy { it.id }

            SortOption.TITLE_ASC -> compareBy<VaultDocument> { it.title.lowercase() }
                .thenBy { it.id }

            SortOption.PROGRESS_DESC -> compareByDescending<VaultDocument> { it.scrollProgress }
                .thenBy { it.id }

            SortOption.OPENED_DESC -> compareByDescending<VaultDocument> { it.lastOpenedAtEpochMs ?: Long.MIN_VALUE }
                .thenBy { it.id }
        }

        return filtered.sortedWith(comparator)
    }

    fun computeReadingProgress(scrollOffsetPx: Int, maxScrollOffsetPx: Int): Float {
        if (maxScrollOffsetPx <= 0) return 1.0f
        val ratio = scrollOffsetPx.toFloat() / maxScrollOffsetPx.toFloat()
        if (ratio.isNaN() || ratio.isInfinite()) return 0.0f
        return ratio.coerceIn(0.0f, 1.0f)
    }

    fun clampTypographyPreferences(
        fontSizeSp: Float,
        lineSpacing: Float,
        horizontalMarginDp: Int,
        base: TypographyPreferences = TypographyPreferences(),
    ): TypographyPreferences {
        val safeFontSize = fontSizeSp
            .takeIf { it.isFinite() }
            ?.coerceIn(TypographyPreferences.MIN_FONT_SIZE_SP, TypographyPreferences.MAX_FONT_SIZE_SP)
            ?: TypographyPreferences.DEFAULT_FONT_SIZE_SP
        val safeLineSpacing = lineSpacing
            .takeIf { it.isFinite() }
            ?.coerceIn(TypographyPreferences.MIN_LINE_SPACING, TypographyPreferences.MAX_LINE_SPACING)
            ?: TypographyPreferences.DEFAULT_LINE_SPACING
        val safeMargin = MarginPresetDp.fromDp(horizontalMarginDp).dp

        return base.copy(
            fontSizeSp = safeFontSize,
            lineSpacing = safeLineSpacing,
            horizontalMarginDp = safeMargin,
        )
    }

    fun clampTypographyPreferences(prefs: TypographyPreferences): TypographyPreferences =
        clampTypographyPreferences(
            fontSizeSp = prefs.fontSizeSp,
            lineSpacing = prefs.lineSpacing,
            horizontalMarginDp = prefs.horizontalMarginDp,
            base = prefs,
        )

    fun normalizeTags(rawTags: Iterable<String>): List<String> =
        VaultDocument.normalizeTags(rawTags)

    fun validateFolderName(
        name: String,
        existingFolders: List<Folder>,
        editingId: String? = null,
    ): FolderValidationResult {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return FolderValidationResult.Invalid("Folder name cannot be empty.")
        }
        if (trimmed.length > Folder.MAX_NAME_LENGTH) {
            return FolderValidationResult.Invalid("Folder name must be at most ${Folder.MAX_NAME_LENGTH} characters.")
        }
        if (!Folder.isUniqueCaseInsensitive(trimmed, existingFolders, excludeId = editingId)) {
            return FolderValidationResult.Invalid("A folder named \"$trimmed\" already exists.")
        }
        return FolderValidationResult.Valid
    }
}
