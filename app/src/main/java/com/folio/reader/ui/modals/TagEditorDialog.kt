package com.folio.reader.ui.modals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.folio.reader.domain.model.VaultDocument
import com.folio.reader.ui.components.rememberFolioHaptics
import com.folio.reader.ui.theme.PillShape
import com.folio.reader.ui.theme.TabularCounterStyle

/**
 * Dialog for adding and removing normalized lowercase document tags (max 20).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagEditorDialog(
    initialTags: List<String>,
    onSave: (List<String>) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val haptics = rememberFolioHaptics()
    var tags by remember(initialTags) {
        mutableStateOf(VaultDocument.normalizeTags(initialTags))
    }
    var draftTag by rememberSaveable { mutableStateOf("") }
    val normalizedDraft = draftTag.trim().lowercase().removePrefix("#")
    val atLimit = tags.size >= VaultDocument.MAX_TAGS
    val canAdd = normalizedDraft.isNotEmpty() && !atLimit && !tags.contains(normalizedDraft)

    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tag_editor_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Edit Tags",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = "${tags.size} / ${VaultDocument.MAX_TAGS}",
                        style = TabularCounterStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = draftTag,
                        onValueChange = { draftTag = it },
                        label = { Text("Add tag") },
                        singleLine = true,
                        enabled = !atLimit,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tag_draft_input"),
                    )
                    IconButton(
                        onClick = {
                            if (canAdd) {
                                tags = VaultDocument.normalizeTags(tags + normalizedDraft)
                                draftTag = ""
                            }
                        },
                        enabled = canAdd,
                        modifier = Modifier.testTag("tag_add_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add tag",
                            tint = if (canAdd) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        )
                    }
                }

                if (tags.isEmpty()) {
                    Text(
                        text = "No tags yet. Tags are automatically lowercased and deduplicated.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        tags.forEach { tag ->
                            Surface(
                                onClick = {
                                    haptics.tick()
                                    tags = tags.filterNot { it == tag }
                                },
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .wrapContentWidth()
                                    .testTag("editable_tag_$tag"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .wrapContentWidth()
                                        .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "#$tag",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip,
                                        modifier = Modifier.wrapContentWidth(),
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove $tag",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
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
                        onClick = { onSave(tags) },
                        shape = PillShape,
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .wrapContentWidth()
                            .testTag("tag_save_button"),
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
