package com.folio.reader.ui.screens.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.reader.ui.components.rememberFolioHaptics
import com.folio.reader.ui.theme.FolioTheme
import com.folio.reader.ui.theme.PillShape

data class LatexSnippet(
    val label: String,
    val insertion: String,
    val cursorOffsetFromEnd: Int = 0,
)

val DefaultLatexSnippets: List<LatexSnippet> = listOf(
    LatexSnippet(label = "\\section{}", insertion = "\\section{}", cursorOffsetFromEnd = 1),
    LatexSnippet(
        label = "\\begin{align*}",
        insertion = "\\begin{align*}\n  \n\\end{align*}",
        cursorOffsetFromEnd = 13,
    ),
    LatexSnippet(
        label = "\\begin{theorem}",
        insertion = "\\begin{theorem}\n  \n\\end{theorem}",
        cursorOffsetFromEnd = 14,
    ),
    LatexSnippet(label = "\\frac{}{}", insertion = "\\frac{}{}", cursorOffsetFromEnd = 3),
    LatexSnippet(label = "\\label{}", insertion = "\\label{}", cursorOffsetFromEnd = 1),
    LatexSnippet(label = "\\ref{}", insertion = "\\ref{}", cursorOffsetFromEnd = 1),
    LatexSnippet(label = "\\eqref{}", insertion = "\\eqref{}", cursorOffsetFromEnd = 1),
    LatexSnippet(label = "\\cite{}", insertion = "\\cite{}", cursorOffsetFromEnd = 1),
    LatexSnippet(label = "$...$", insertion = "$$", cursorOffsetFromEnd = 1),
)

/**
 * Horizontally scrollable pill row of one-tap LaTeX snippet buttons.
 * All pills enforce single-line non-wrapping text inside an unconstrained row.
 */
@Composable
fun SnippetBar(
    onInsertSnippet: (LatexSnippet) -> Unit,
    snippets: List<LatexSnippet> = DefaultLatexSnippets,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberFolioHaptics()
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("editor_snippet_bar"),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            snippets.forEach { snippet ->
                Surface(
                    onClick = {
                        haptics.tick()
                        onInsertSnippet(snippet)
                    },
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .wrapContentWidth()
                        .testTag("snippet_${snippet.label}"),
                ) {
                    Text(
                        text = snippet.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FolioTheme.typefaces.jetbrainsMono,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .wrapContentWidth()
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}
