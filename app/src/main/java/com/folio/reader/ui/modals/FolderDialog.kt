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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.folio.reader.domain.model.Folder
import com.folio.reader.ui.theme.PillShape
import com.folio.reader.ui.theme.TabularCounterStyle

val CuratedFolderColors: List<String> = listOf(
    "#2B5B84",
    "#2F6349",
    "#7A4E24",
    "#5E7368",
    "#6B4E71",
    "#8C4A42",
)

/**
 * Create or rename a subject folder with case-insensitive uniqueness validation
 * and a curated color swatch picker.
 */
@Composable
fun FolderDialog(
    existingFolders: List<Folder>,
    editingFolder: Folder? = null,
    onConfirm: (name: String, colorHex: String) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var name by rememberSaveable(editingFolder?.id) { mutableStateOf(editingFolder?.name ?: "") }
    var colorHex by rememberSaveable(editingFolder?.id) {
        mutableStateOf(editingFolder?.colorHex ?: CuratedFolderColors.first())
    }

    val trimmed = name.trim()
    val isDuplicate = trimmed.isNotEmpty() &&
        !Folder.isUniqueCaseInsensitive(trimmed, existingFolders, excludeId = editingFolder?.id)
    val isValid = trimmed.length in Folder.MIN_NAME_LENGTH..Folder.MAX_NAME_LENGTH && !isDuplicate

    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("folder_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = if (editingFolder == null) "New Folder" else "Rename Folder",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(Folder.MAX_NAME_LENGTH) },
                        label = { Text("Folder name") },
                        singleLine = true,
                        isError = isDuplicate,
                        supportingText = {
                            if (isDuplicate) {
                                Text("A folder with that name already exists.")
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("folder_name_input"),
                    )
                    Text(
                        text = "${trimmed.length} / ${Folder.MAX_NAME_LENGTH}",
                        style = TabularCounterStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.End),
                    )
                }

                // Curated color swatches
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CuratedFolderColors.forEach { hex ->
                        val selected = colorHex.equals(hex, ignoreCase = true)
                        val color = parseHex(hex, MaterialTheme.colorScheme.primary)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { colorHex = hex }
                                .testTag("folder_color_$hex"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 34.dp else 28.dp)
                                    .clip(CircleShape)
                                    .background(color),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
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
                        onClick = { onConfirm(trimmed, colorHex) },
                        enabled = isValid,
                        shape = PillShape,
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .wrapContentWidth()
                            .testTag("folder_confirm_button"),
                    ) {
                        Text(
                            text = if (editingFolder == null) "Create" else "Save",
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

/**
 * Dialog for moving a Vault document to a different folder or Unfiled.
 */
@Composable
fun MoveToFolderDialog(
    documentTitle: String,
    currentFolderId: String?,
    folders: List<Folder>,
    onSelectFolder: (folderId: String?) -> Unit,
    onDismissRequest: () -> Unit,
) {
    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("move_folder_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Move to Folder",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = documentTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FolderPickerOption(
                        label = "Unfiled",
                        dotColor = MaterialTheme.colorScheme.outlineVariant,
                        selected = currentFolderId == null,
                        onClick = {
                            onSelectFolder(null)
                            onDismissRequest()
                        },
                    )
                    folders.forEach { folder ->
                        FolderPickerOption(
                            label = folder.name,
                            dotColor = parseHex(folder.colorHex, MaterialTheme.colorScheme.primary),
                            selected = currentFolderId == folder.id,
                            onClick = {
                                onSelectFolder(folder.id)
                                onDismissRequest()
                            },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onDismissRequest,
                        shape = PillShape,
                        modifier = Modifier.wrapContentWidth(),
                    ) {
                        Text(
                            text = "Close",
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

/**
 * Confirmation dialog clarifying cascading removal of annotations and local source files.
 */
@Composable
fun DeleteDocumentDialog(
    documentTitle: String,
    onConfirmDelete: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("delete_document_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Delete Document?",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "\"$documentTitle\" along with its local source file, highlights, bookmarks, and notes will be permanently removed from this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                            onConfirmDelete()
                            onDismissRequest()
                        },
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .wrapContentWidth()
                            .testTag("confirm_delete_button"),
                    ) {
                        Text(
                            text = "Delete",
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

@Composable
private fun FolderPickerOption(
    label: String,
    dotColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PillShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun parseHex(hex: String, fallback: Color): Color {
    val cleaned = hex.removePrefix("#")
    return try {
        val value = cleaned.toLong(16)
        if (cleaned.length == 6) Color(0xFF000000L or value) else Color(value)
    } catch (_: NumberFormatException) {
        fallback
    }
}
