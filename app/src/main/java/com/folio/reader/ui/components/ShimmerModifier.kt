package com.folio.reader.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Calm tonal linear-gradient shimmer modifier tuned to Material 3 surface containers.
 */
fun Modifier.shimmerEffect(
    baseColor: Color? = null,
    highlightColor: Color? = null,
): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "folio_shimmer")
    val translate by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_translate",
    )

    val resolvedBase = baseColor ?: MaterialTheme.colorScheme.surfaceContainerHigh
    val resolvedHighlight = highlightColor ?: MaterialTheme.colorScheme.surfaceContainerLowest

    val brush = Brush.linearGradient(
        colors = listOf(resolvedBase, resolvedHighlight, resolvedBase),
        start = Offset(x = translate - 240f, y = 0f),
        end = Offset(x = translate + 240f, y = 160f),
    )
    background(brush = brush)
}

/**
 * Card-shaped shimmer skeleton rendered while loading the Vault library.
 */
@Composable
fun VaultShimmerSkeleton(
    itemCount: Int = 4,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(itemCount) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .shimmerEffect(),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .height(16.dp)
                                .clip(CircleShape)
                                .shimmerEffect(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.5f)
                                .height(12.dp)
                                .clip(CircleShape)
                                .shimmerEffect(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(CircleShape)
                                .shimmerEffect(),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Calm editorial shimmer skeleton rendered while parsing large LaTeX documents.
 */
@Composable
fun ReaderShimmerSkeleton(
    backgroundColor: Color,
    tintColor: Color,
    modifier: Modifier = Modifier,
) {
    val base = tintColor.copy(alpha = 0.08f)
    val highlight = tintColor.copy(alpha = 0.16f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .padding(top = 112.dp, start = 24.dp, end = 24.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(28.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .shimmerEffect(base, highlight),
            )
            repeat(3) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(CircleShape)
                        .shimmerEffect(base, highlight),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .shimmerEffect(base, highlight),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(14.dp)
                        .clip(CircleShape)
                        .shimmerEffect(base, highlight),
                )
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .height(14.dp)
                        .clip(CircleShape)
                        .shimmerEffect(base, highlight),
                )
            }
        }
    }
}
