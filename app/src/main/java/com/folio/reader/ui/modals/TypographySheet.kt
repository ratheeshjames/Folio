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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.reader.ui.components.rememberFolioHaptics
import com.folio.reader.domain.model.BlockSpacingMode
import com.folio.reader.domain.model.MarginPresetDp
import com.folio.reader.domain.model.ReadingThemeId
import com.folio.reader.domain.model.TypefaceFamily
import com.folio.reader.domain.model.TypographyPreferences
import com.folio.reader.ui.theme.CuratedReadingThemes
import com.folio.reader.ui.theme.PillShape
import com.folio.reader.ui.theme.ReadingThemePalette
import com.folio.reader.ui.theme.TabularCounterStyle
import kotlin.math.roundToInt

/**
 * Live reading presentation control sheet updating CSS variables without reload or scroll loss.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TypographySheet(
    preferences: TypographyPreferences,
    onPreferencesChange: (TypographyPreferences) -> Unit,
    onResetDefaults: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberFolioHaptics()

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.testTag("typography_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Reading Typography",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )

                OutlinedButton(
                    onClick = onResetDefaults,
                    shape = PillShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .wrapContentWidth()
                        .testTag("typography_reset_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .wrapContentWidth()
                            .padding(start = 6.dp),
                    )
                }
            }

            // 5 selectable Theme swatch cards
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Eye-Care Surface",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CuratedReadingThemes.forEach { palette ->
                        val themeId = ReadingThemeId.entries.find { it.key == palette.id }
                            ?: ReadingThemeId.PAPER_DAYLIGHT
                        val selected = preferences.themeId == themeId
                        ThemeSwatchCard(
                            palette = palette,
                            selected = selected,
                            onClick = {
                                haptics.tick()
                                onPreferencesChange(preferences.copy(themeId = themeId))
                            },
                        )
                    }
                }
            }

            // Sliders card with exact tabular numeral readouts
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SliderWithReadout(
                        label = "Font Size",
                        readout = "%.1f sp".format(preferences.fontSizeSp),
                        value = preferences.fontSizeSp,
                        valueRange = TypographyPreferences.MIN_FONT_SIZE_SP..TypographyPreferences.MAX_FONT_SIZE_SP,
                        steps = 21,
                        onValueChange = { raw ->
                            val snapped = ((raw * 2f).roundToInt() / 2f)
                                .coerceIn(TypographyPreferences.MIN_FONT_SIZE_SP, TypographyPreferences.MAX_FONT_SIZE_SP)
                            if (snapped != preferences.fontSizeSp) {
                                haptics.tick()
                                onPreferencesChange(preferences.copy(fontSizeSp = snapped))
                            }
                        },
                        testTag = "typography_font_size_slider",
                    )

                    SliderWithReadout(
                        label = "Line Spacing",
                        readout = "%.2f".format(preferences.lineSpacing),
                        value = preferences.lineSpacing,
                        valueRange = TypographyPreferences.MIN_LINE_SPACING..TypographyPreferences.MAX_LINE_SPACING,
                        steps = 10,
                        onValueChange = { raw ->
                            val snapped = ((raw * 20f).roundToInt() / 20f)
                                .coerceIn(TypographyPreferences.MIN_LINE_SPACING, TypographyPreferences.MAX_LINE_SPACING)
                            if (snapped != preferences.lineSpacing) {
                                haptics.tick()
                                onPreferencesChange(preferences.copy(lineSpacing = snapped))
                            }
                        },
                        testTag = "typography_line_spacing_slider",
                    )
                }
            }

            // Pill segmented controls
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PillSegmentedGroup(
                        title = "Block Spacing",
                        items = BlockSpacingMode.entries.map { mode ->
                            mode to when (mode) {
                                BlockSpacingMode.COMPACT -> "Compact"
                                BlockSpacingMode.BALANCED -> "Balanced"
                                BlockSpacingMode.RELAXED -> "Relaxed"
                            }
                        },
                        selectedItem = preferences.blockSpacing,
                        onSelect = {
                            haptics.tick()
                            onPreferencesChange(preferences.copy(blockSpacing = it))
                        },
                    )

                    PillSegmentedGroup(
                        title = "Typeface",
                        items = TypefaceFamily.entries.map { family ->
                            family to when (family) {
                                TypefaceFamily.NOTO_SANS -> "Noto Sans"
                                TypefaceFamily.NOTO_SERIF -> "Noto Serif"
                                TypefaceFamily.JETBRAINS_MONO -> "JetBrains Mono"
                            }
                        },
                        selectedItem = preferences.typeface,
                        onSelect = {
                            haptics.tick()
                            onPreferencesChange(preferences.copy(typeface = it))
                        },
                    )

                    PillSegmentedGroup(
                        title = "Horizontal Margins",
                        items = MarginPresetDp.entries.map { preset -> preset.dp to "${preset.dp} dp" },
                        selectedItem = preferences.horizontalMarginDp,
                        onSelect = {
                            haptics.tick()
                            onPreferencesChange(preferences.copy(horizontalMarginDp = it))
                        },
                    )
                }
            }

            // Toggle rows card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ToggleRow(
                        title = "Formula-Only Mode",
                        subtitle = "Hide narrative prose to focus on equations and proofs",
                        checked = preferences.formulaOnlyMode,
                        onCheckedChange = { onPreferencesChange(preferences.copy(formulaOnlyMode = it)) },
                        testTag = "toggle_formula_only",
                    )
                    ToggleRow(
                        title = "Reading Ruler",
                        subtitle = "Subtle draggable horizontal guide band",
                        checked = preferences.readingRulerEnabled,
                        onCheckedChange = { onPreferencesChange(preferences.copy(readingRulerEnabled = it)) },
                        testTag = "toggle_reading_ruler",
                    )
                    ToggleRow(
                        title = "Volume-Key Scroll",
                        subtitle = "Page smoothly with hardware volume buttons",
                        checked = preferences.volumeKeyScrollEnabled,
                        onCheckedChange = { onPreferencesChange(preferences.copy(volumeKeyScrollEnabled = it)) },
                        testTag = "toggle_volume_scroll",
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatchCard(
    palette: ReadingThemePalette,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = palette.background,
        border = BorderStroke(
            width = if (selected) 2.5.dp else 1.dp,
            color = if (selected) palette.accent else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .wrapContentWidth()
            .testTag("typography_theme_${palette.id}"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(palette.foreground),
                )
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(palette.accent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = palette.background,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
            Text(
                text = palette.displayName,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.foreground,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.wrapContentWidth(),
            )
        }
    }
}

@Composable
private fun SliderWithReadout(
    label: String,
    readout: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    testTag: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = readout,
                style = TabularCounterStyle,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun <T> PillSegmentedGroup(
    title: String,
    items: List<Pair<T, String>>,
    selectedItem: T,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEach { (item, label) ->
                val selected = item == selectedItem
                Surface(
                    onClick = { onSelect(item) },
                    shape = PillShape,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    tonalElevation = if (selected) 2.dp else 0.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .wrapContentWidth(),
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
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
