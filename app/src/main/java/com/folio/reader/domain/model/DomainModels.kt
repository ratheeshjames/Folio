package com.folio.reader.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ReadingThemeId(val key: String) {
    @SerialName("paper_daylight")
    PAPER_DAYLIGHT("paper_daylight"),

    @SerialName("warm_sepia")
    WARM_SEPIA("warm_sepia"),

    @SerialName("sage_eye_rest")
    SAGE_EYE_REST("sage_eye_rest"),

    @SerialName("charcoal_night")
    CHARCOAL_NIGHT("charcoal_night"),

    @SerialName("amoled_midnight")
    AMOLED_MIDNIGHT("amoled_midnight"),
}

@Serializable
enum class BlockSpacingMode(val key: String) {
    @SerialName("compact")
    COMPACT("compact"),

    @SerialName("balanced")
    BALANCED("balanced"),

    @SerialName("relaxed")
    RELAXED("relaxed"),
}

@Serializable
enum class TypefaceFamily(val key: String) {
    @SerialName("noto_sans")
    NOTO_SANS("noto_sans"),

    @SerialName("noto_serif")
    NOTO_SERIF("noto_serif"),

    @SerialName("jetbrains_mono")
    JETBRAINS_MONO("jetbrains_mono"),
}

@Serializable
enum class MarginPresetDp(val dp: Int) {
    COMPACT(12),
    BALANCED(18),
    RELAXED(26);

    companion object {
        val allowedValues: Set<Int> = entries.map { it.dp }.toSet()

        fun fromDp(value: Int): MarginPresetDp =
            entries.minByOrNull { kotlin.math.abs(it.dp - value) } ?: BALANCED
    }
}

@Serializable
enum class SmartFilter(val key: String) {
    @SerialName("all")
    ALL("all"),

    @SerialName("favorites")
    FAVORITES("favorites"),

    @SerialName("unread")
    UNREAD("unread"),

    @SerialName("in_progress")
    IN_PROGRESS("in_progress"),

    @SerialName("recent")
    RECENT("recent"),
}

@Serializable
enum class SortOption(val key: String) {
    @SerialName("updated_desc")
    UPDATED_DESC("updated_desc"),

    @SerialName("title_asc")
    TITLE_ASC("title_asc"),

    @SerialName("progress_desc")
    PROGRESS_DESC("progress_desc"),

    @SerialName("opened_desc")
    OPENED_DESC("opened_desc"),
}

@Serializable
enum class AnnotationKind(val key: String) {
    @SerialName("bookmark")
    BOOKMARK("bookmark"),

    @SerialName("highlight")
    HIGHLIGHT("highlight"),

    @SerialName("note")
    NOTE("note"),
}

@Serializable
enum class EnvironmentKind(val key: String) {
    @SerialName("theorem")
    THEOREM("theorem"),

    @SerialName("lemma")
    LEMMA("lemma"),

    @SerialName("proof")
    PROOF("proof"),

    @SerialName("definition")
    DEFINITION("definition"),

    @SerialName("example")
    EXAMPLE("example"),

    @SerialName("remark")
    REMARK("remark"),

    @SerialName("callout")
    CALLOUT("callout"),

    @SerialName("code")
    CODE("code"),
}

@Serializable
enum class ColorModel {
    @SerialName("RGB")
    RGB,

    @SerialName("rgb")
    rgb,

    @SerialName("HTML")
    HTML,

    @SerialName("gray")
    gray,
}

@Serializable
data class RgbColor(
    val red: Int,
    val green: Int,
    val blue: Int,
) {
    init {
        require(red in 0..255) { "Red channel must be in 0..255, was $red" }
        require(green in 0..255) { "Green channel must be in 0..255, was $green" }
        require(blue in 0..255) { "Blue channel must be in 0..255, was $blue" }
    }

    fun toHex(): String = "#%02X%02X%02X".format(red, green, blue)
}

@Serializable
data class ReadingTheme(
    val id: ReadingThemeId,
    val displayName: String,
    val backgroundHex: String,
    val foregroundHex: String,
    val accentHex: String,
    val isDark: Boolean,
    val minContrast: Float,
)

@Serializable
data class TypographyPreferences(
    val themeId: ReadingThemeId = ReadingThemeId.PAPER_DAYLIGHT,
    val fontSizeSp: Float = DEFAULT_FONT_SIZE_SP,
    val lineSpacing: Float = DEFAULT_LINE_SPACING,
    val blockSpacing: BlockSpacingMode = BlockSpacingMode.BALANCED,
    val typeface: TypefaceFamily = TypefaceFamily.NOTO_SANS,
    val horizontalMarginDp: Int = MarginPresetDp.BALANCED.dp,
    val formulaOnlyMode: Boolean = false,
    val volumeKeyScrollEnabled: Boolean = false,
    val readingRulerEnabled: Boolean = false,
) {
    init {
        require(fontSizeSp in MIN_FONT_SIZE_SP..MAX_FONT_SIZE_SP) {
            "fontSizeSp must be within $MIN_FONT_SIZE_SP..$MAX_FONT_SIZE_SP"
        }
        require(lineSpacing in MIN_LINE_SPACING..MAX_LINE_SPACING) {
            "lineSpacing must be within $MIN_LINE_SPACING..$MAX_LINE_SPACING"
        }
        require(horizontalMarginDp in MarginPresetDp.allowedValues) {
            "horizontalMarginDp must be one of ${MarginPresetDp.allowedValues}"
        }
    }

    companion object {
        const val MIN_FONT_SIZE_SP = 13.0f
        const val DEFAULT_FONT_SIZE_SP = 16.5f
        const val MAX_FONT_SIZE_SP = 24.0f

        const val MIN_LINE_SPACING = 1.30f
        const val DEFAULT_LINE_SPACING = 1.60f
        const val MAX_LINE_SPACING = 1.85f
    }
}

@Serializable
data class Folder(
    val id: String,
    val name: String,
    val colorHex: String,
    val createdAtEpochMs: Long,
) {
    init {
        require(id.isNotBlank()) { "Folder id must not be blank" }
        val trimmed = name.trim()
        require(trimmed.length in MIN_NAME_LENGTH..MAX_NAME_LENGTH) {
            "Folder name length must be in $MIN_NAME_LENGTH..$MAX_NAME_LENGTH"
        }
    }

    val normalizedName: String
        get() = name.trim().lowercase()

    companion object {
        const val MIN_NAME_LENGTH = 1
        const val MAX_NAME_LENGTH = 60

        fun isUniqueCaseInsensitive(candidate: String, existing: Collection<Folder>, excludeId: String? = null): Boolean {
            val normalized = candidate.trim().lowercase()
            return existing.none { it.id != excludeId && it.normalizedName == normalized }
        }
    }
}

@Serializable
data class VaultDocument(
    val id: String,
    val title: String,
    val folderId: String? = null,
    val tags: List<String> = emptyList(),
    val relativeSourcePath: String,
    val assetRootPath: String? = null,
    val isFavorite: Boolean = false,
    val scrollProgress: Float = 0f,
    val scrollOffsetPx: Int = 0,
    val sectionCount: Int = 0,
    val equationCount: Int = 0,
    val lastOpenedAtEpochMs: Long? = null,
    val updatedAtEpochMs: Long,
    val createdAtEpochMs: Long,
) {
    init {
        require(id.isNotBlank()) { "Document id must not be blank" }
        require(title.trim().length in MIN_TITLE_LENGTH..MAX_TITLE_LENGTH) {
            "Document title length must be in $MIN_TITLE_LENGTH..$MAX_TITLE_LENGTH"
        }
        require(tags.size <= MAX_TAGS) { "Document may have at most $MAX_TAGS tags" }
        require(tags.all { it == it.trim().lowercase() && it.isNotEmpty() }) {
            "All tags must be normalized non-empty lowercase strings"
        }
        require(scrollProgress in 0f..1f) { "scrollProgress must be within 0f..1f" }
        require(scrollOffsetPx >= 0) { "scrollOffsetPx must be >= 0" }
        require(sectionCount >= 0) { "sectionCount must be >= 0" }
        require(equationCount >= 0) { "equationCount must be >= 0" }
    }

    companion object {
        const val MIN_TITLE_LENGTH = 1
        const val MAX_TITLE_LENGTH = 120
        const val MAX_TAGS = 20

        fun normalizeTags(rawTags: Iterable<String>): List<String> =
            rawTags.map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(MAX_TAGS)
    }
}

@Serializable
data class Annotation(
    val id: String,
    val documentId: String,
    val kind: AnnotationKind,
    val anchorId: String,
    val excerpt: String = "",
    val noteText: String = "",
    val colorHex: String? = null,
    val createdAtEpochMs: Long,
) {
    init {
        require(id.isNotBlank()) { "Annotation id must not be blank" }
        require(documentId.isNotBlank()) { "Annotation documentId must not be blank" }
        require(anchorId.isNotBlank()) { "Annotation anchorId must not be blank" }
        require(excerpt.length <= MAX_EXCERPT_LENGTH) {
            "Excerpt must be at most $MAX_EXCERPT_LENGTH characters"
        }
        require(noteText.length <= MAX_NOTE_LENGTH) {
            "Note text must be at most $MAX_NOTE_LENGTH characters"
        }
    }

    companion object {
        const val MAX_EXCERPT_LENGTH = 500
        const val MAX_NOTE_LENGTH = 2000
    }
}

@Serializable
data class MacroDefinition(
    val name: String,
    val argCount: Int = 0,
    val replacement: String,
) {
    init {
        require(name.isNotBlank()) { "Macro name must not be blank" }
        require(argCount in 0..9) { "Macro argCount must be within 0..9" }
    }
}

@Serializable
data class ColorDeclaration(
    val name: String,
    val model: ColorModel,
    val rawSpec: String,
    val resolvedRgb: RgbColor,
)

@Serializable
data class OutlineItem(
    val id: String,
    val level: Int,
    val title: String,
    val rawLabel: String? = null,
    val lineNumber: Int,
) {
    init {
        require(level in 1..3) { "OutlineItem level must be within 1..3" }
        require(lineNumber >= 1) { "OutlineItem lineNumber must be >= 1" }
    }
}

@Serializable
enum class DiagnosticSeverity {
    @SerialName("warning")
    WARNING,

    @SerialName("error")
    ERROR,
}

@Serializable
data class ParseDiagnostic(
    val lineNumber: Int,
    val severity: DiagnosticSeverity,
    val code: String,
    val message: String,
    val snippet: String = "",
) {
    init {
        require(lineNumber >= 1) { "Diagnostic lineNumber must be >= 1" }
        require(snippet.length <= MAX_SNIPPET_LENGTH) {
            "Diagnostic snippet must be at most $MAX_SNIPPET_LENGTH characters"
        }
    }

    companion object {
        const val MAX_SNIPPET_LENGTH = 120
    }
}

@Serializable
enum class ParsedBlockKind {
    @SerialName("banner")
    BANNER,

    @SerialName("heading")
    HEADING,

    @SerialName("paragraph")
    PARAGRAPH,

    @SerialName("display_math")
    DISPLAY_MATH,

    @SerialName("table")
    TABLE,

    @SerialName("list")
    LIST,

    @SerialName("environment")
    ENVIRONMENT,

    @SerialName("code_block")
    CODE_BLOCK,

    @SerialName("diagnostic")
    DIAGNOSTIC,
}

@Serializable
data class ParsedBlock(
    val id: String,
    val kind: ParsedBlockKind,
    val content: String,
    val isFormulaRelevant: Boolean = false,
    val environmentKind: EnvironmentKind? = null,
    val label: String? = null,
    val lineNumber: Int = 1,
)

@Serializable
data class ParsedDocument(
    val title: String? = null,
    val author: String? = null,
    val date: String? = null,
    val macros: List<MacroDefinition> = emptyList(),
    val colors: List<ColorDeclaration> = emptyList(),
    val outline: List<OutlineItem> = emptyList(),
    val blocks: List<ParsedBlock> = emptyList(),
    val diagnostics: List<ParseDiagnostic> = emptyList(),
    val equationCount: Int = 0,
)

@Serializable
enum class SearchMatchType {
    @SerialName("prose")
    PROSE,

    @SerialName("latex_token")
    LATEX_TOKEN,
}

@Serializable
data class SearchMatch(
    val blockId: String,
    val matchType: SearchMatchType,
    val startOffset: Int,
    val endOffset: Int,
    val preview: String,
) {
    init {
        require(startOffset >= 0) { "startOffset must be >= 0" }
        require(endOffset >= startOffset) { "endOffset must be >= startOffset" }
    }
}

@Serializable
enum class ActiveScreen {
    @SerialName("vault")
    VAULT,

    @SerialName("reader")
    READER,

    @SerialName("editor")
    EDITOR,
}

@Serializable
data class VaultQueryState(
    val searchQuery: String = "",
    val activeFilter: SmartFilter = SmartFilter.ALL,
    val activeFolderId: String? = null,
    val activeTag: String? = null,
    val sortOption: SortOption = SortOption.UPDATED_DESC,
)

@Serializable
data class ReaderState(
    val chromeVisible: Boolean = true,
    val tocDrawerOpen: Boolean = false,
    val typographySheetOpen: Boolean = false,
    val searchBarOpen: Boolean = false,
    val searchQuery: String = "",
    val searchRawLatex: Boolean = false,
    val searchMatches: List<SearchMatch> = emptyList(),
    val activeMatchIndex: Int = -1,
    val returnJumpStack: List<String> = emptyList(),
    val collapsedSectionIds: Set<String> = emptySet(),
)

@Serializable
data class EditorDraft(
    val documentId: String? = null,
    val title: String = "",
    val content: String = "",
    val isDirty: Boolean = false,
    val lastSavedAtEpochMs: Long? = null,
)

@Serializable
data class AppState(
    val activeScreen: ActiveScreen = ActiveScreen.VAULT,
    val activeDocumentId: String? = null,
    val vaultQuery: VaultQueryState = VaultQueryState(),
    val readerState: ReaderState = ReaderState(),
    val editorDraft: EditorDraft = EditorDraft(),
    val typographyPreferences: TypographyPreferences = TypographyPreferences(),
)

@Serializable
data class VaultBackupManifest(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtEpochMs: Long,
    val folders: List<Folder> = emptyList(),
    val documents: List<VaultDocument> = emptyList(),
    val annotations: List<Annotation> = emptyList(),
    val typographyPreferences: TypographyPreferences = TypographyPreferences(),
) {
    init {
        require(schemaVersion == CURRENT_SCHEMA_VERSION) {
            "Unsupported backup manifest schemaVersion: $schemaVersion"
        }
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}
