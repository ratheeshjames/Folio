package com.folio.reader.ui.screens.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.reader.R
import com.folio.reader.domain.model.ReaderState
import com.folio.reader.ui.theme.PillShape
import com.folio.reader.ui.theme.ReadingThemePalette
import com.folio.reader.ui.theme.TabularCounterStyle

/**
 * Animated distraction-free floating chrome overlay for ReaderScreen.
 * Includes shared title transition, smooth fade/slide choreography on the top pill bar,
 * return-jump pill, and expandable in-document search strip with Raw TeX toggle.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ReaderTopControls(
    documentId: String? = null,
    title: String,
    palette: ReadingThemePalette,
    readerState: ReaderState,
    formulaOnlyMode: Boolean,
    onBackClick: () -> Unit,
    onToggleFormulaOnly: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleRawLatex: () -> Unit,
    onPrevMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onOpenTypography: () -> Unit,
    onOpenOutline: () -> Unit,
    onEditSource: () -> Unit,
    onReturnJump: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    modifier: Modifier = Modifier,
) {
    val titleSharedModifier = if (
        documentId != null &&
        sharedTransitionScope != null &&
        animatedVisibilityScope != null
    ) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "doc_title_$documentId"),
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
    } else {
        Modifier
    }

    // Subtle divider hairline used only on AMOLED true-black backgrounds for crisp spatial separation
    val pillBorder = if (palette.id == "amoled_midnight") {
        BorderStroke(1.dp, palette.subtleDivider)
    } else {
        null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedVisibility(
            visible = readerState.chromeVisible,
            enter = slideInVertically(
                initialOffsetY = { -it },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) + fadeIn(animationSpec = tween(180)),
            exit = slideOutVertically(
                targetOffsetY = { -it },
                animationSpec = tween(160),
            ) + fadeOut(animationSpec = tween(140)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Floating pill top control bar
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reader_top_pill_bar"),
                    shape = PillShape,
                    color = palette.surfaceElevated.copy(alpha = 0.96f),
                    contentColor = palette.foreground,
                    shadowElevation = if (palette.isDark) 2.dp else 4.dp,
                    border = pillBorder,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.testTag("reader_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.reader_back_desc),
                                tint = palette.foreground,
                            )
                        }

                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.foreground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = titleSharedModifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                                .semantics { heading() },
                        )

                        IconButton(
                            onClick = onToggleSearch,
                            modifier = Modifier.testTag("reader_search_toggle_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.reader_search_desc),
                                tint = if (readerState.searchBarOpen) palette.accent else palette.foreground,
                            )
                        }

                        IconButton(
                            onClick = onOpenTypography,
                            modifier = Modifier.testTag("reader_typography_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.reader_typography_label),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.foreground,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.wrapContentWidth(),
                            )
                        }

                        IconButton(
                            onClick = onOpenOutline,
                            modifier = Modifier.testTag("reader_outline_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.List,
                                contentDescription = stringResource(R.string.reader_outline_desc),
                                tint = palette.foreground,
                            )
                        }

                        IconButton(
                            onClick = onEditSource,
                            modifier = Modifier.testTag("reader_edit_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.reader_edit_desc),
                                tint = palette.foreground,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // Compact utility pill row: Formula-Only toggle & animated Return Jump pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = onToggleFormulaOnly,
                        shape = PillShape,
                        color = if (formulaOnlyMode) {
                            palette.accent
                        } else {
                            palette.surfaceElevated.copy(alpha = 0.94f)
                        },
                        contentColor = if (formulaOnlyMode) {
                            palette.background
                        } else {
                            palette.foreground
                        },
                        border = if (formulaOnlyMode) null else pillBorder,
                        shadowElevation = if (palette.isDark) 1.dp else 2.dp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .wrapContentWidth()
                            .testTag("reader_formula_only_chip"),
                    ) {
                        Row(
                            modifier = Modifier
                                .wrapContentWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Functions,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.reader_formula_only),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                                modifier = Modifier.wrapContentWidth(),
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = readerState.returnJumpStack.isNotEmpty(),
                        enter = fadeIn(tween(180)) +
                            slideInHorizontally(initialOffsetX = { -it / 2 }) +
                            scaleIn(initialScale = 0.90f),
                        exit = fadeOut(tween(140)) +
                            slideOutHorizontally(targetOffsetX = { -it / 2 }) +
                            scaleOut(targetScale = 0.90f),
                    ) {
                        Surface(
                            onClick = onReturnJump,
                            shape = PillShape,
                            color = palette.surfaceElevated.copy(alpha = 0.96f),
                            contentColor = palette.accent,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.40f)),
                            shadowElevation = if (palette.isDark) 1.dp else 2.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .wrapContentWidth()
                                .testTag("reader_return_jump_pill"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .wrapContentWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.reader_return_jump),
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
        }

        // Expandable compact in-document search strip
        AnimatedVisibility(
            visible = readerState.searchBarOpen,
            enter = slideInVertically(
                initialOffsetY = { -it / 2 },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) + fadeIn(animationSpec = tween(160)),
            exit = slideOutVertically(
                targetOffsetY = { -it / 2 },
                animationSpec = tween(140),
            ) + fadeOut(animationSpec = tween(120)),
        ) {
            val matchCount = readerState.searchMatches.size
            val activeNumber = if (matchCount > 0 && readerState.activeMatchIndex >= 0) {
                readerState.activeMatchIndex + 1
            } else {
                0
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reader_search_strip"),
                shape = RoundedCornerShape(20.dp),
                color = palette.surfaceElevated.copy(alpha = 0.98f),
                contentColor = palette.foreground,
                shadowElevation = if (palette.isDark) 2.dp else 4.dp,
                border = pillBorder,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (readerState.searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.reader_search_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.foreground.copy(alpha = 0.62f),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = readerState.searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.foreground),
                            cursorBrush = SolidColor(palette.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onNextMatch() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reader_search_input"),
                        )
                    }

                    Text(
                        text = "$activeNumber / $matchCount",
                        style = TabularCounterStyle.copy(
                            fontSize = MaterialTheme.typography.labelMedium.fontSize,
                        ),
                        color = palette.foreground.copy(alpha = 0.72f),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.wrapContentWidth(),
                    )

                    Surface(
                        onClick = onToggleRawLatex,
                        shape = PillShape,
                        color = if (readerState.searchRawLatex) {
                            palette.accent
                        } else {
                            palette.subtleDivider.copy(alpha = 0.65f)
                        },
                        contentColor = if (readerState.searchRawLatex) {
                            palette.background
                        } else {
                            palette.foreground
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .wrapContentWidth()
                            .testTag("reader_raw_tex_toggle"),
                    ) {
                        Text(
                            text = stringResource(R.string.reader_search_raw_tex),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier
                                .wrapContentWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }

                    IconButton(
                        onClick = onPrevMatch,
                        enabled = matchCount > 0,
                        modifier = Modifier.testTag("reader_search_prev"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.reader_search_prev_desc),
                            tint = palette.foreground.copy(alpha = if (matchCount > 0) 1f else 0.38f),
                        )
                    }

                    IconButton(
                        onClick = onNextMatch,
                        enabled = matchCount > 0,
                        modifier = Modifier.testTag("reader_search_next"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.reader_search_next_desc),
                            tint = palette.foreground.copy(alpha = if (matchCount > 0) 1f else 0.38f),
                        )
                    }

                    IconButton(
                        onClick = onToggleSearch,
                        modifier = Modifier.testTag("reader_search_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.reader_search_close_desc),
                            tint = palette.foreground.copy(alpha = 0.78f),
                        )
                    }
                }
            }
        }
    }
}
