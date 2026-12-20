package com.folio.reader.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.reader.R
import com.folio.reader.ui.navigation.FolioDestination

/**
 * Pill-indicator Material 3 bottom NavigationBar anchored cleanly to bottom system insets.
 * Smoothly hides in distraction-free Reader and Editor destinations.
 */
@Composable
fun FolioBottomBar(
    visible: Boolean,
    selectedTab: FolioDestination.VaultTab,
    onSelectTab: (FolioDestination.VaultTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberFolioHaptics()
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        ) + fadeIn(animationSpec = tween(durationMillis = 180)),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(durationMillis = 180),
        ) + fadeOut(animationSpec = tween(durationMillis = 140)),
        modifier = modifier,
    ) {
        NavigationBar(
            modifier = Modifier
                .navigationBarsPadding()
                .testTag("folio_bottom_bar"),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp,
        ) {
            FolioDestination.VaultTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val (labelRes, icon) = tabAppearance(tab = tab, selected = isSelected)
                NavigationBarItem(
                    selected = isSelected,
                    onClick = {
                        haptics.tick()
                        onSelectTab(tab)
                    },
                    icon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = stringResource(labelRes),
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                        )
                    },
                    alwaysShowLabel = true,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("bottom_nav_${tab.route}"),
                )
            }
        }
    }
}

private fun tabAppearance(
    tab: FolioDestination.VaultTab,
    selected: Boolean,
): Pair<Int, ImageVector> = when (tab) {
    FolioDestination.VaultTab.All -> R.string.nav_vault to (
        if (selected) Icons.Rounded.Folder else Icons.Outlined.Folder
        )

    FolioDestination.VaultTab.InProgress -> R.string.nav_reading to (
        if (selected) Icons.AutoMirrored.Rounded.MenuBook else Icons.AutoMirrored.Outlined.MenuBook
        )

    FolioDestination.VaultTab.Favorites -> R.string.nav_favorites to (
        if (selected) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder
        )

    FolioDestination.VaultTab.Notes -> R.string.nav_notes to (
        if (selected) Icons.Rounded.Description else Icons.Outlined.Description
        )
}
