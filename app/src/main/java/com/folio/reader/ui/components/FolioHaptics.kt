package com.folio.reader.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView

/**
 * Lightweight tactile feedback helper wrapping [LocalHapticFeedback] and [View] haptic
 * constants with API-level guards so older devices gracefully fall back without crashing.
 */
@Stable
class FolioHaptics(
    private val hapticFeedback: HapticFeedback,
    private val view: View,
) {
    /**
     * Light detent tick for filter chips, theme swatches, typography step snaps,
     * and return-jump pill taps.
     */
    fun tick() {
        val handled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            safePerformViewHaptic(HapticFeedbackConstants.SEGMENT_TICK)
        } else {
            safePerformViewHaptic(HapticFeedbackConstants.CLOCK_TICK)
        }
        if (!handled) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    /**
     * Distinct tactile press for Squircle FAB expand/collapse, Speed Dial sub-action
     * selections, and favorite toggles.
     */
    fun press() {
        val handled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            safePerformViewHaptic(HapticFeedbackConstants.CONTEXT_CLICK)
        } else {
            safePerformViewHaptic(HapticFeedbackConstants.VIRTUAL_KEY)
        }
        if (!handled) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    /**
     * Confirm feedback for annotation creation and draft save completion.
     */
    fun confirm() {
        val handled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            safePerformViewHaptic(HapticFeedbackConstants.CONFIRM)
        } else {
            safePerformViewHaptic(HapticFeedbackConstants.LONG_PRESS)
        }
        if (!handled) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    /**
     * Long-press tactile response for document row long-presses and canvas block grabs.
     */
    fun longPress() {
        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    private fun safePerformViewHaptic(constant: Int): Boolean {
        return try {
            view.performHapticFeedback(constant)
        } catch (_: Exception) {
            false
        }
    }
}

@Composable
fun rememberFolioHaptics(): FolioHaptics {
    val hapticFeedback = LocalHapticFeedback.current
    val view = LocalView.current
    return remember(hapticFeedback, view) {
        FolioHaptics(hapticFeedback = hapticFeedback, view = view)
    }
}
