package com.folio.reader.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.folio.reader.R
import com.folio.reader.ui.theme.PillShape
import com.folio.reader.ui.theme.SquircleFabShape
import kotlinx.coroutines.delay

private data class SpeedDialActionSpec(
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String,
    val onClick: () -> Unit,
)

/**
 * Squircle speed-dial Floating Action Button with bouncy 45-degree spring rotation,
 * staggered scale/fade pill reveals, and tactile feedback.
 */
@Composable
fun SpeedDialFab(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onImportClick: () -> Unit,
    onQuickPasteClick: () -> Unit,
    onNewFolderClick: () -> Unit,
    bottomInsetPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberFolioHaptics()
    val iconRotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "fab_rotation",
    )

    // Visual order top-to-bottom; stagger reveals bottom-to-top closest to the FAB first.
    val actions = listOf(
        SpeedDialActionSpec(
            labelRes = R.string.fab_new_folder,
            icon = Icons.Rounded.CreateNewFolder,
            testTag = "speed_dial_new_folder",
            onClick = {
                haptics.press()
                onExpandedChange(false)
                onNewFolderClick()
            },
        ),
        SpeedDialActionSpec(
            labelRes = R.string.fab_quick_paste,
            icon = Icons.Rounded.ContentPaste,
            testTag = "speed_dial_quick_paste",
            onClick = {
                haptics.press()
                onExpandedChange(false)
                onQuickPasteClick()
            },
        ),
        SpeedDialActionSpec(
            labelRes = R.string.fab_import_archive,
            icon = Icons.Rounded.UploadFile,
            testTag = "speed_dial_import",
            onClick = {
                haptics.press()
                onExpandedChange(false)
                onImportClick()
            },
        ),
    )

    val itemVisibility = remember { mutableStateListOf(false, false, false) }

    LaunchedEffect(expanded) {
        if (expanded) {
            // Reveal closest-to-FAB item first (index 2 -> 1 -> 0)
            for (index in actions.lastIndex downTo 0) {
                itemVisibility[index] = true
                delay(42L)
            }
        } else {
            // Collapse top-to-bottom swiftly
            for (index in actions.indices) {
                itemVisibility[index] = false
                delay(20L)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Calm translucent scrim behind expanded actions
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(160)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.34f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            haptics.press()
                            onExpandedChange(false)
                        },
                    )
                    .testTag("speed_dial_scrim"),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = bottomInsetPadding + 16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            actions.forEachIndexed { index, spec ->
                AnimatedVisibility(
                    visible = itemVisibility[index],
                    enter = fadeIn(
                        animationSpec = tween(durationMillis = 150),
                    ) + scaleIn(
                        initialScale = 0.80f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    ) + slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    ),
                    exit = fadeOut(animationSpec = tween(110)) +
                        scaleOut(targetScale = 0.86f, animationSpec = tween(110)) +
                        slideOutVertically(targetOffsetY = { it / 3 }, animationSpec = tween(110)),
                ) {
                    SpeedDialActionRow(
                        label = stringResource(spec.labelRes),
                        icon = spec.icon,
                        onClick = spec.onClick,
                        testTag = spec.testTag,
                    )
                }
            }

            // Primary squircle FAB (RoundedCornerShape(16.dp))
            FloatingActionButton(
                onClick = {
                    haptics.press()
                    onExpandedChange(!expanded)
                },
                shape = SquircleFabShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 4.dp,
                    pressedElevation = 6.dp,
                ),
                modifier = Modifier
                    .size(56.dp)
                    .testTag("speed_dial_primary_fab"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(
                        if (expanded) R.string.fab_collapse_desc else R.string.fab_expand_desc,
                    ),
                    modifier = Modifier
                        .size(26.dp)
                        .rotate(iconRotation),
                )
            }
        }
    }
}

@Composable
private fun SpeedDialActionRow(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .wrapContentWidth()
            .testTag(testTag),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onClick,
            shape = PillShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 3.dp,
            shadowElevation = 2.dp,
            modifier = Modifier.wrapContentWidth(),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .wrapContentWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }

        // Visual 44dp rounded-square icon button inside a 48dp accessible hit area
        Box(
            modifier = Modifier
                .size(48.dp)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                tonalElevation = 3.dp,
                shadowElevation = 2.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}
