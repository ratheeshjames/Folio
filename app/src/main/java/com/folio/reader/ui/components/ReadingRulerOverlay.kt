package com.folio.reader.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.folio.reader.R
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToInt

/**
 * Optional translucent horizontal reading guide band.
 * The band itself never consumes touch events so scrolling and taps pass straight
 * through to the reading canvas; only the compact edge pill handle is draggable.
 */
@Composable
fun ReadingRulerOverlay(
    enabled: Boolean,
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    var verticalFraction by rememberSaveable { mutableFloatStateOf(0.42f) }
    val handleDesc = stringResource(R.string.reader_ruler_handle_desc)

    AnimatedVisibility(
        visible = enabled,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .testTag("reading_ruler_overlay"),
        ) {
            val density = LocalDensity.current
            val bandHeightPx = with(density) { 46.dp.toPx() }
            val maxOffsetPx = (constraints.maxHeight - bandHeightPx).coerceAtLeast(1f)
            val currentOffsetPx = (verticalFraction * maxOffsetPx).roundToInt()

            val bandTint = if (isDark) {
                accentColor.copy(alpha = 0.14f)
            } else {
                accentColor.copy(alpha = 0.10f)
            }
            val hairlineTint = accentColor.copy(alpha = if (isDark) 0.42f else 0.30f)

            // Touch-passthrough horizontal band
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(0, currentOffsetPx) }
                    .height(46.dp)
                    .background(bandTint),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(hairlineTint),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(hairlineTint),
                )
            }

            // Tiny draggable handle anchored on the trailing edge with a 48dp accessible hit area
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, currentOffsetPx - 1) }
                    .size(width = 48.dp, height = 48.dp)
                    .semantics { contentDescription = handleDesc }
                    .pointerInput(maxOffsetPx) {
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            val updatedPx = (verticalFraction * maxOffsetPx + dragAmount)
                                .coerceIn(0f, maxOffsetPx)
                            verticalFraction = updatedPx / maxOffsetPx
                        }
                    }
                    .testTag("reading_ruler_handle"),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Surface(
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .width(8.dp)
                        .height(28.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = accentColor.copy(alpha = 0.85f),
                    shadowElevation = 2.dp,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 8.dp)
                            .width(2.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.7f)),
                    )
                }
            }
        }
    }
}
