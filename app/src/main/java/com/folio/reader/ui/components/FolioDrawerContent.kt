package com.folio.reader.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.reader.R
import com.folio.reader.domain.model.Folder
import com.folio.reader.domain.model.SmartFilter
import com.folio.reader.ui.theme.PillShape
import com.folio.reader.ui.theme.TabularCounterStyle

enum class DrawerUtilityAction {
    BACKUP_RESTORE,
    READING_PREFERENCES,
    OFFLINE_PRIVACY,
}

/**
 * Navigation drawer content styled with generous whitespace, pill active indicators,
 * subject folder color dots, quick-filter tags, and local vault tools.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolioDrawerContent(
    activeFilter: SmartFilter,
    activeFolderId: String?,
    activeTag: String?,
    folders: List<Folder>,
    folderCounts: Map<String, Int>,
    filterCounts: Map<SmartFilter, Int>,
    availableTags: List<String>,
    onSelectFilter: (SmartFilter) -> Unit,
    onSelectFolder: (String) -> Unit,
    onSelectTag: (String?) -> Unit,
    onNewFolderClick: () -> Unit,
    onUtilityClick: (DrawerUtilityAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberFolioHaptics()
    var foldersExpanded by rememberSaveable { mutableStateOf(true) }

    ModalDrawerSheet(
        modifier = modifier.testTag("folio_drawer_sheet"),
        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        drawerTonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Minimalist wordmark & offline indicator badge
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.drawer_wordmark),
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.semantics { heading() },
                )

                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.wrapContentWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .wrapContentWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.drawer_offline_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.wrapContentWidth(),
                        )
                    }
                }
            }

            // Smart Filters
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DrawerSectionLabel(text = stringResource(R.string.drawer_section_filters))
                Spacer(modifier = Modifier.height(4.dp))

                val filters = listOf(
                    Triple(SmartFilter.ALL, R.string.drawer_filter_all, Icons.Rounded.FolderOpen),
                    Triple(SmartFilter.FAVORITES, R.string.drawer_filter_favorites, Icons.Rounded.FavoriteBorder),
                    Triple(SmartFilter.UNREAD, R.string.drawer_filter_unread, Icons.Rounded.MarkEmailUnread),
                    Triple(SmartFilter.IN_PROGRESS, R.string.drawer_filter_in_progress, Icons.AutoMirrored.Rounded.MenuBook),
                    Triple(SmartFilter.RECENT, R.string.drawer_filter_recent, Icons.Rounded.History),
                )

                filters.forEach { (filter, labelRes, icon) ->
                    val isSelected = activeFolderId == null && activeTag == null && activeFilter == filter
                    DrawerPillItem(
                        label = stringResource(labelRes),
                        selected = isSelected,
                        count = filterCounts[filter] ?: 0,
                        leadingContent = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = { onSelectFilter(filter) },
                        modifier = Modifier.testTag("drawer_filter_${filter.key}"),
                    )
                }
            }

            // Collapsible Subject Folders
            Column(
                modifier = Modifier.animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(PillShape)
                            .clickable {
                                haptics.tick()
                                foldersExpanded = !foldersExpanded
                            }
                            .padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        DrawerSectionLabel(text = stringResource(R.string.drawer_section_folders))
                        Icon(
                            imageVector = if (foldersExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (foldersExpanded) "Collapse folders" else "Expand folders",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Surface(
                        onClick = onNewFolderClick,
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .wrapContentWidth()
                            .testTag("drawer_new_folder_button"),
                    ) {
                        Row(
                            modifier = Modifier
                                .wrapContentWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.drawer_new_folder).removePrefix("+ "),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                                modifier = Modifier.wrapContentWidth(),
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = foldersExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        folders.forEach { folder ->
                            val isSelected = activeFolderId == folder.id
                            val dotColor = parseHexColorOrFallback(
                                hex = folder.colorHex,
                                fallback = MaterialTheme.colorScheme.primary,
                            )
                            DrawerPillItem(
                                label = folder.name,
                                selected = isSelected,
                                count = folderCounts[folder.id] ?: 0,
                                leadingContent = {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(dotColor),
                                    )
                                },
                                onClick = {
                                    haptics.tick()
                                    onSelectFolder(folder.id)
                                },
                                modifier = Modifier.testTag("drawer_folder_${folder.id}"),
                            )
                        }
                    }
                }
            }

            // Tag quick-filter chips
            if (availableTags.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DrawerSectionLabel(text = stringResource(R.string.drawer_section_tags))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        availableTags.forEach { tag ->
                            val isSelected = activeTag == tag
                            Surface(
                                onClick = {
                                    haptics.tick()
                                    onSelectTag(if (isSelected) null else tag)
                                },
                                shape = PillShape,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                },
                                tonalElevation = if (isSelected) 2.dp else 0.dp,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .wrapContentWidth()
                                    .testTag("drawer_tag_$tag"),
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier
                                        .wrapContentWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Vault Utility Entries
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DrawerSectionLabel(text = stringResource(R.string.drawer_section_utilities))
                Spacer(modifier = Modifier.height(4.dp))

                DrawerUtilityRow(
                    label = stringResource(R.string.drawer_util_backup),
                    icon = Icons.Rounded.Backup,
                    onClick = { onUtilityClick(DrawerUtilityAction.BACKUP_RESTORE) },
                    modifier = Modifier.testTag("drawer_util_backup"),
                )
                DrawerUtilityRow(
                    label = stringResource(R.string.drawer_util_preferences),
                    icon = Icons.Rounded.Tune,
                    onClick = { onUtilityClick(DrawerUtilityAction.READING_PREFERENCES) },
                    modifier = Modifier.testTag("drawer_util_preferences"),
                )
                DrawerUtilityRow(
                    label = stringResource(R.string.drawer_util_privacy),
                    icon = Icons.Rounded.Shield,
                    onClick = { onUtilityClick(DrawerUtilityAction.OFFLINE_PRIVACY) },
                    modifier = Modifier.testTag("drawer_util_privacy"),
                )
            }
        }
    }
}

@Composable
private fun DrawerSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .semantics { heading() },
    )
}

@Composable
private fun DrawerPillItem(
    label: String,
    selected: Boolean,
    count: Int,
    leadingContent: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        Color.Transparent
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(PillShape)
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier.size(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            leadingContent()
        }

        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        Text(
            text = count.toString(),
            style = TabularCounterStyle,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun DrawerUtilityRow(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(PillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun parseHexColorOrFallback(hex: String, fallback: Color): Color {
    val cleaned = hex.removePrefix("#")
    if (cleaned.length != 6 && cleaned.length != 8) return fallback
    return try {
        val value = cleaned.toLong(16)
        if (cleaned.length == 6) {
            Color(0xFF000000L or value)
        } else {
            Color(value)
        }
    } catch (_: NumberFormatException) {
        fallback
    }
}
