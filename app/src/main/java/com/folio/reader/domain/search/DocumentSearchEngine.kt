package com.folio.reader.domain.search

import com.folio.reader.domain.model.ParsedBlockKind
import com.folio.reader.domain.model.ParsedDocument
import com.folio.reader.domain.model.SearchMatch
import com.folio.reader.domain.model.SearchMatchType

/**
 * Pure dual-mode search engine matching either rendered prose or raw LaTeX tokens
 * across ParsedDocument blocks. Zero Android or I/O imports.
 */
object DocumentSearchEngine {

    private val LATEX_CMD_REGEX = Regex("""\\[a-zA-Z]+""")

    fun search(
        document: ParsedDocument,
        query: String,
        searchRawLatex: Boolean,
        maxMatches: Int = 200,
    ): List<SearchMatch> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        val needle = trimmed.lowercase()
        val matches = mutableListOf<SearchMatch>()
        val matchType = if (searchRawLatex) SearchMatchType.LATEX_TOKEN else SearchMatchType.PROSE

        for (block in document.blocks) {
            if (matches.size >= maxMatches) break
            val searchable = if (searchRawLatex) {
                block.content
            } else if (block.kind == ParsedBlockKind.DISPLAY_MATH || block.kind == ParsedBlockKind.CODE_BLOCK) {
                continue
            } else {
                LATEX_CMD_REGEX.replace(block.content, " ")
            }

            val lower = searchable.lowercase()
            var start = 0
            while (matches.size < maxMatches) {
                val found = lower.indexOf(needle, startIndex = start)
                if (found < 0) break
                val end = found + needle.length
                val previewStart = (found - 24).coerceAtLeast(0)
                val previewEnd = (end + 36).coerceAtMost(searchable.length)
                val preview = searchable.substring(previewStart, previewEnd).replace('\n', ' ').trim()

                matches += SearchMatch(
                    blockId = block.id,
                    matchType = matchType,
                    startOffset = found,
                    endOffset = end,
                    preview = preview,
                )
                start = end.coerceAtLeast(found + 1)
            }
        }
        return matches
    }
}
