package com.folio.reader.ui.screens.vault

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.folio.reader.R
import com.folio.reader.domain.model.Folder
import com.folio.reader.domain.model.SmartFilter
import com.folio.reader.domain.model.SortOption
import com.folio.reader.domain.model.VaultDocument
import com.folio.reader.domain.model.VaultQueryState
import com.folio.reader.ui.components.SpeedDialFab
import com.folio.reader.ui.components.rememberFolioHaptics
import com.folio.reader.ui.theme.PillShape
import com.folio.reader.ui.theme.TabularCounterStyle

/**
 * Primary Vault library screen featuring a spacious LazyColumn, single-line
 * tonal filter/sort pill strip with haptic ticks, calm empty state, and squircle SpeedDialFab.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun VaultScreen(
    documents: List<VaultDocument>,
    folders: List<Folder>,
    queryState: VaultQueryState,
    speedDialExpanded: Boolean,
    onSpeedDialExpandedChange: (Boolean) -> Unit,
    onSelectFilter: (SmartFilter) -> Unit,
    onClearFolderFilter: () -> Unit,
    onClearTagFilter: () -> Unit,
    onSelectSortOption: (SortOption) -> Unit,
    onOpenDocument: (VaultDocument) -> Unit,
    onToggleFavorite: (VaultDocument) -> Unit,
    onMoveToFolder: (VaultDocument) -> Unit,
    onEditTags: (VaultDocument) -> Unit = {},
    onEditDocument: (VaultDocument) -> Unit,
    onExportDocument: (VaultDocument) -> Unit,
    onDeleteDocument: (VaultDocument) -> Unit,
    onImportClick: () -> Unit,
    onQuickPasteClick: () -> Unit,
    onNewFolderClick: () -> Unit,
    topOverlayPadding: Dp = 88.dp,
    bottomBarPadding: Dp = 0.dp,
    headingLabel: String = "Vault",
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    modifier: Modifier = Modifier,
) {
    val folderMap = remember(folders) { folders.associateBy { it.id } }
    val activeFolder = queryState.activeFolderId?.let { folderMap[it] }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("vault_lazy_column"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = topOverlayPadding + 12.dp,
                bottom = bottomBarPadding + 104.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Spacious heading & live count row
            item(key = "vault_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = activeFolder?.name ?: queryState.activeTag?.let { "#$it" } ?: headingLabel,
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() },
                    )
                    Text(
                        text = if (documents.size == 1) "1 doc" else "${documents.size} docs",
                        style = TabularCounterStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(start = 12.dp, bottom = 4.dp),
                    )
                }
            }

            // Single-line horizontal chip & sort strip
            item(key = "vault_filter_strip") {
                VaultFilterAndSortStrip(
                    queryState = queryState,
                    activeFolderName = activeFolder?.name,
                    onSelectFilter = onSelectFilter,
                    onClearFolderFilter = onClearFolderFilter,
                    onClearTagFilter = onClearTagFilter,
                    onSelectSortOption = onSelectSortOption,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                )
            }

            if (documents.isEmpty()) {
                item(key = "vault_empty_state") {
                    val isSearchActive = queryState.searchQuery.isNotBlank() || queryState.activeTag != null
                    VaultEmptyState(
                        isSearchActive = isSearchActive,
                        onImportClick = onImportClick,
                        onQuickPasteClick = onQuickPasteClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .padding(top = 36.dp),
                    )
                }
            } else {
                items(
                    items = documents,
                    key = { it.id },
                ) { document ->
                    val folder = document.folderId?.let { folderMap[it] }
                    VaultDocumentRow(
                        document = document,
                        folderName = folder?.name,
                        folderColorHex = folder?.colorHex,
                        relativeTimeLabel = formatRelativeTime(document.lastOpenedAtEpochMs ?: document.updatedAtEpochMs),
                        onOpen = { onOpenDocument(document) },
                        onToggleFavorite = { onToggleFavorite(document) },
                        onMoveToFolder = { onMoveToFolder(document) },
                        onEditTags = { onEditTags(document) },
                        onEditSource = { onEditDocument(document) },
                        onExport = { onExportDocument(document) },
                        onDelete = { onDeleteDocument(document) },
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp),
                    )
                }
            }
        }

        SpeedDialFab(
            expanded = speedDialExpanded,
            onExpandedChange = onSpeedDialExpandedChange,
            onImportClick = onImportClick,
            onQuickPasteClick = onQuickPasteClick,
            onNewFolderClick = onNewFolderClick,
            bottomInsetPadding = bottomBarPadding,
        )
    }
}

@Composable
private fun VaultFilterAndSortStrip(
    queryState: VaultQueryState,
    activeFolderName: String?,
    onSelectFilter: (SmartFilter) -> Unit,
    onClearFolderFilter: () -> Unit,
    onClearTagFilter: () -> Unit,
    onSelectSortOption: (SortOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val haptics = rememberFolioHaptics()

    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Sort order dropdown pill chip (tonal elevation, no harsh border)
        Box(modifier = Modifier.wrapContentWidth()) {
            Surface(
                onClick = { sortMenuExpanded = true },
                shape = PillShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .wrapContentWidth()
                    .testTag("vault_sort_chip"),
            ) {
                Row(
                    modifier = Modifier
                        .wrapContentWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(sortLabelRes(queryState.sortOption)),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.wrapContentWidth(),
                    )
                }
            }

            DropdownMenu(
                expanded = sortMenuExpanded,
                onDismissRequest = { sortMenuExpanded = false },
                shape = RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                SortOption.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(sortLabelRes(option)),
                                fontWeight = if (option == queryState.sortOption) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        onClick = {
                            sortMenuExpanded = false
                            haptics.tick()
                            onSelectSortOption(option)
                        },
                    )
                }
            }
        }

        // Active folder dismissible pill
        if (activeFolderName != null) {
            DismissiblePillChip(
                label = activeFolderName,
                onDismiss = {
                    haptics.tick()
                    onClearFolderFilter()
                },
                testTag = "active_folder_chip",
            )
        }

        // Active tag dismissible pill
        queryState.activeTag?.let { tag ->
            DismissiblePillChip(
                label = "#$tag",
                onDismiss = {
                    haptics.tick()
                    onClearTagFilter()
                },
                testTag = "active_tag_chip",
            )
        }

        // Smart filter pills (pure Material 3 tonal stepping)
        val filterItems = listOf(
            SmartFilter.ALL to R.string.vault_filter_chip_all,
            SmartFilter.IN_PROGRESS to R.string.vault_filter_chip_in_progress,
            SmartFilter.FAVORITES to R.string.vault_filter_chip_favorites,
            SmartFilter.UNREAD to R.string.vault_filter_chip_unread,
            SmartFilter.RECENT to R.string.vault_filter_chip_recent,
        )
        filterItems.forEach { (filter, labelRes) ->
            val selected = activeFolderName == null && queryState.activeTag == null && queryState.activeFilter == filter
            Surface(
                onClick = {
                    haptics.tick()
                    onSelectFilter(filter)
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
                    .testTag("vault_filter_chip_${filter.key}"),
            ) {
                Text(
                    text = stringResource(labelRes),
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
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun DismissiblePillChip(
    label: String,
    onDismiss: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onDismiss,
        shape = PillShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .wrapContentWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .wrapContentWidth()
                .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.wrapContentWidth(),
            )
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.vault_clear_filter),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun VaultEmptyState(
    isSearchActive: Boolean,
    onImportClick: () -> Unit,
    onQuickPasteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.testTag("vault_empty_state"),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Image(
                painter = painterResource(
                    id = if (isSearchActive) R.drawable.ic_empty_search else R.drawable.ic_empty_vault,
                ),
                contentDescription = null,
                modifier = Modifier.size(92.dp),
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (isSearchActive) "No matching documents" else stringResource(R.string.vault_empty_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = if (isSearchActive) {
                        "Try clearing a filter or searching by title or #tag."
                    } else {
                        stringResource(R.string.vault_empty_body)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onImportClick,
                    shape = PillShape,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    modifier = Modifier
                        .wrapContentWidth()
                        .testTag("empty_import_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.vault_empty_import),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.wrapContentWidth(),
                    )
                }

                OutlinedButton(
                    onClick = onQuickPasteClick,
                    shape = PillShape,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    modifier = Modifier
                        .wrapContentWidth()
                        .testTag("empty_quick_paste_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.vault_empty_paste),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.wrapContentWidth(),
                    )
                }
            }
        }
    }
}

private fun sortLabelRes(option: SortOption): Int = when (option) {
    SortOption.UPDATED_DESC -> R.string.vault_sort_updated
    SortOption.TITLE_ASC -> R.string.vault_sort_title
    SortOption.PROGRESS_DESC -> R.string.vault_sort_progress
    SortOption.OPENED_DESC -> R.string.vault_sort_opened
}

private fun formatRelativeTime(timestampMs: Long): String {
    val diffMs = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    return when {
        minutes < 2L -> "Just now"
        minutes < 60L -> "${minutes}m ago"
        minutes < 1_440L -> "${minutes / 60L}h ago"
        minutes < 10_080L -> "${minutes / 1_440L}d ago"
        else -> "${minutes / 10_080L}w ago"
    }
}
