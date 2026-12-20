package com.folio.reader.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.folio.reader.domain.model.Annotation
import com.folio.reader.domain.model.AnnotationKind
import com.folio.reader.ui.components.rememberFolioHaptics
import com.folio.reader.ui.theme.PillShape
import com.folio.reader.ui.theme.TabularCounterStyle

private val HighlightSwatches = listOf(
    "#D5E5F4" to "Slate Tint",
    "#F6E3B4" to "Warm Amber",
    "#D7EAD8" to "Soft Sage",
    "#F4D7DC" to "Muted Rose",
    "#E3DCF4" to "Soft Iris",
)

/**
 * Dialog launched on long-press of any reading block (or editing an existing annotation).
 */
@Composable
fun AnnotationDialog(
    excerpt: String,
    initialKind: AnnotationKind = AnnotationKind.NOTE,
    initialNoteText: String = "",
    initialColorHex: String? = HighlightSwatches.first().first,
    onSave: (kind: AnnotationKind, noteText: String, colorHex: String?) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val haptics = rememberFolioHaptics()
    var selectedKind by rememberSaveable { mutableStateOf(initialKind) }
    var noteText by rememberSaveable { mutableStateOf(initialNoteText.take(Annotation.MAX_NOTE_LENGTH)) }
    var selectedColorHex by rememberSaveable { mutableStateOf(initialColorHex ?: HighlightSwatches.first().first) }
    val clampedExcerpt = excerpt.take(Annotation.MAX_EXCERPT_LENGTH)

    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("annotation_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Add Annotation",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )

                // Kind segmented pill row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AnnotationKind.entries.forEach { kind ->
                        val selected = kind == selectedKind
                        val label = when (kind) {
                            AnnotationKind.BOOKMARK -> "Bookmark"
                            AnnotationKind.HIGHLIGHT -> "Highlight"
                            AnnotationKind.NOTE -> "Note"
                        }
                        Surface(
                            onClick = {
                                haptics.tick()
                                selectedKind = kind
                            },
                            shape = PillShape,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            tonalElevation = if (selected) 2.dp else 0.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .wrapContentWidth()
                                .testTag("annotation_kind_${kind.key}"),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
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

                // WCAG-aware highlight color dots (48dp accessible hit areas)
                if (selectedKind != AnnotationKind.BOOKMARK) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HighlightSwatches.forEach { (hex, label) ->
                            val selected = selectedColorHex == hex
                            val color = parseSwatchColor(hex, MaterialTheme.colorScheme.primaryContainer)
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        haptics.tick()
                                        selectedColorHex = hex
                                    }
                                    .testTag("annotation_color_$hex"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    modifier = Modifier.size(if (selected) 34.dp else 28.dp),
                                    shape = CircleShape,
                                    color = color,
                                    border = BorderStroke(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                    ),
                                ) {
                                    if (selected) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = label,
                                                tint = Color(0xFF1C1E21),
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Read-only excerpt preview
                if (clampedExcerpt.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = clampedExcerpt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }

                // Optional multiline note input with live counter
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(Annotation.MAX_NOTE_LENGTH) },
                        label = { Text("Note (optional)") },
                        shape = RoundedCornerShape(16.dp),
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("annotation_note_input"),
                    )
                    Text(
                        text = "${noteText.length} / ${Annotation.MAX_NOTE_LENGTH}",
                        style = TabularCounterStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.End),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onDismissRequest,
                        shape = PillShape,
                        modifier = Modifier.wrapContentWidth(),
                    ) {
                        Text(
                            text = "Cancel",
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.wrapContentWidth(),
                        )
                    }
                    Button(
                        onClick = {
                            onSave(
                                selectedKind,
                                noteText.trim(),
                                if (selectedKind == AnnotationKind.BOOKMARK) null else selectedColorHex,
                            )
                        },
                        shape = PillShape,
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .wrapContentWidth()
                            .testTag("annotation_save_button"),
                    ) {
                        Text(
                            text = "Save",
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.wrapContentWidth(),
                        )
                    }
                }
            }
        }
    }
}

private fun parseSwatchColor(hex: String, fallback: Color): Color {
    val cleaned = hex.removePrefix("#")
    return try {
        val parsed = cleaned.toLong(16)
        if (cleaned.length == 6) Color(0xFF000000L or parsed) else Color(parsed)
    } catch (_: NumberFormatException) {
        fallback
    }
}
