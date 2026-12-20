package com.folio.reader.ui.screens.reader

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.folio.reader.domain.model.ReaderState
import com.folio.reader.domain.model.TypographyPreferences
import com.folio.reader.ui.components.LatexWebViewCallbacks
import com.folio.reader.ui.components.LocalLatexWebView
import com.folio.reader.ui.components.ReadingRulerOverlay
import com.folio.reader.ui.components.rememberFolioHaptics
import com.folio.reader.ui.components.rememberLatexWebViewController
import com.folio.reader.ui.theme.ReadingThemePalette
import java.io.File

/**
 * Full-bleed edge-to-edge reading canvas combining the hardened offline WebView,
 * optional Reading Ruler guide, floating distraction-free controls, shared header
 * transition target, and slim progress bar.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ReaderScreen(
    documentId: String? = null,
    title: String,
    htmlPayload: String,
    palette: ReadingThemePalette,
    preferences: TypographyPreferences,
    readerState: ReaderState,
    scrollProgress: Float,
    initialScrollOffsetPx: Int = 0,
    allowedAssetRoot: File? = null,
    onBackClick: () -> Unit,
    onToggleChrome: () -> Unit,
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
    onScrollChanged: (offsetPx: Int, maxPx: Int, activeOutlineId: String?) -> Unit = { _, _, _ -> },
    onAnchorJump: (targetId: String, returnFromId: String?) -> Unit = { _, _ -> },
    onSectionToggle: (sectionId: String, collapsed: Boolean) -> Unit = { _, _ -> },
    onDiagnosticTapped: (lineNumber: Int, code: String) -> Unit = { _, _ -> },
    onBlockLongPressed: (blockId: String, excerpt: String) -> Unit = { _, _ -> },
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    modifier: Modifier = Modifier,
) {
    val webViewController = rememberLatexWebViewController()
    val haptics = rememberFolioHaptics()

    val callbacks = remember(
        onScrollChanged,
        onAnchorJump,
        onSectionToggle,
        onDiagnosticTapped,
        onBlockLongPressed,
        onToggleChrome,
        haptics,
    ) {
        object : LatexWebViewCallbacks {
            override fun onScrollChanged(offsetPx: Int, maxPx: Int, activeOutlineId: String?) {
                onScrollChanged(offsetPx, maxPx, activeOutlineId)
            }

            override fun onAnchorJump(targetId: String, returnFromId: String?) {
                onAnchorJump(targetId, returnFromId)
            }

            override fun onSectionToggle(sectionId: String, collapsed: Boolean) {
                onSectionToggle(sectionId, collapsed)
            }

            override fun onDiagnosticTapped(lineNumber: Int, code: String) {
                onDiagnosticTapped(lineNumber, code)
            }

            override fun onBlockLongPressed(blockId: String, excerpt: String) {
                haptics.longPress()
                onBlockLongPressed(blockId, excerpt)
            }

            override fun onCanvasTap() {
                onToggleChrome()
            }
        }
    }

    val rootContainerModifier = if (
        documentId != null &&
        sharedTransitionScope != null &&
        animatedVisibilityScope != null
    ) {
        with(sharedTransitionScope) {
            modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "doc_container_$documentId"),
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
    } else {
        modifier
    }

    Box(
        modifier = rootContainerModifier
            .fillMaxSize()
            .background(palette.background)
            .testTag("reader_screen_root"),
    ) {
        LocalLatexWebView(
            htmlPayload = htmlPayload,
            palette = palette,
            preferences = preferences,
            allowedAssetRoot = allowedAssetRoot,
            initialScrollOffsetPx = initialScrollOffsetPx,
            controller = webViewController,
            callbacks = callbacks,
            modifier = Modifier.fillMaxSize(),
        )

        ReadingRulerOverlay(
            enabled = preferences.readingRulerEnabled,
            accentColor = palette.accent,
            isDark = palette.isDark,
            modifier = Modifier.fillMaxSize(),
        )

        ReaderTopControls(
            documentId = documentId,
            title = title,
            palette = palette,
            readerState = readerState,
            formulaOnlyMode = preferences.formulaOnlyMode,
            onBackClick = onBackClick,
            onToggleFormulaOnly = {
                haptics.tick()
                onToggleFormulaOnly()
            },
            onToggleSearch = onToggleSearch,
            onSearchQueryChange = onSearchQueryChange,
            onToggleRawLatex = {
                haptics.tick()
                onToggleRawLatex()
            },
            onPrevMatch = onPrevMatch,
            onNextMatch = onNextMatch,
            onOpenTypography = onOpenTypography,
            onOpenOutline = onOpenOutline,
            onEditSource = onEditSource,
            onReturnJump = {
                haptics.tick()
                onReturnJump()
            },
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Slim pill reading progress bar anchored cleanly above bottom navigation inset
        LinearProgressIndicator(
            progress = { scrollProgress.coerceIn(0f, 1f) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp)
                .height(3.dp)
                .clip(CircleShape)
                .testTag("reader_progress_bar"),
            color = palette.accent,
            trackColor = palette.subtleDivider,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}
