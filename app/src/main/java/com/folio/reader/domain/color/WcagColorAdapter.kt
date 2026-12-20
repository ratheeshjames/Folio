package com.folio.reader.domain.color

import com.folio.reader.domain.model.ColorDeclaration
import com.folio.reader.domain.model.ColorModel
import com.folio.reader.domain.model.RgbColor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure WCAG 2.1 luminance, contrast ratio, color-model parsing, and theme-aware
 * binary-search color adaptation engine. Zero Android or I/O imports.
 */
object WcagColorAdapter {

    private val DARK_FALLBACK_TARGET = RgbColor(red = 0xE6, green = 0xE8, blue = 0xEE)
    private val LIGHT_FALLBACK_TARGET = RgbColor(red = 0x1C, green = 0x1E, blue = 0x21)

    fun relativeLuminance(rgb: RgbColor): Double {
        val r = linearizeChannel(rgb.red / 255.0)
        val g = linearizeChannel(rgb.green / 255.0)
        val b = linearizeChannel(rgb.blue / 255.0)
        return (0.2126 * r + 0.7152 * g + 0.0722 * b).coerceIn(0.0, 1.0)
    }

    fun contrastRatio(fg: RgbColor, bg: RgbColor): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return ((lighter + 0.05) / (darker + 0.05)).coerceIn(1.0, 21.0)
    }

    fun adaptColorForTheme(
        fg: RgbColor,
        bgHex: String,
        minRatio: Double = 4.5,
    ): String {
        val bg = parseHexRgb(bgHex) ?: return fg.toHex()
        if (contrastRatio(fg, bg) >= minRatio) {
            return fg.toHex()
        }

        val target = if (relativeLuminance(bg) < 0.5) {
            DARK_FALLBACK_TARGET
        } else {
            LIGHT_FALLBACK_TARGET
        }

        var low = 0.0
        var high = 1.0
        var best = target

        repeat(20) {
            val mid = (low + high) * 0.5
            val candidate = interpolateRgb(fg, target, mid)
            if (contrastRatio(candidate, bg) >= minRatio) {
                best = candidate
                high = mid
            } else {
                low = mid
            }
        }
        return best.toHex()
    }

    fun adaptColorForTheme(
        fgHex: String,
        bgHex: String,
        minRatio: Double = 4.5,
    ): String {
        val fg = parseHexRgb(fgHex) ?: return fgHex
        return adaptColorForTheme(fg = fg, bgHex = bgHex, minRatio = minRatio)
    }

    fun parseColorDeclaration(
        name: String,
        model: ColorModel,
        rawValue: String,
    ): ColorDeclaration? {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return null
        val spec = rawValue.trim()

        val resolved = when (model) {
            ColorModel.RGB -> {
                val parts = spec.split(',').map { it.trim().toIntOrNull() }
                if (parts.size != 3 || parts.any { it == null }) return null
                RgbColor(
                    red = parts[0]!!.coerceIn(0, 255),
                    green = parts[1]!!.coerceIn(0, 255),
                    blue = parts[2]!!.coerceIn(0, 255),
                )
            }

            ColorModel.rgb -> {
                val parts = spec.split(',').map { it.trim().toDoubleOrNull() }
                if (parts.size != 3 || parts.any { it == null }) return null
                RgbColor(
                    red = (parts[0]!!.coerceIn(0.0, 1.0) * 255.0).roundToInt(),
                    green = (parts[1]!!.coerceIn(0.0, 1.0) * 255.0).roundToInt(),
                    blue = (parts[2]!!.coerceIn(0.0, 1.0) * 255.0).roundToInt(),
                )
            }

            ColorModel.HTML -> {
                parseHexRgb(spec) ?: return null
            }

            ColorModel.gray -> {
                val level = spec.toDoubleOrNull() ?: return null
                val byte = (level.coerceIn(0.0, 1.0) * 255.0).roundToInt()
                RgbColor(red = byte, green = byte, blue = byte)
            }
        }

        return ColorDeclaration(
            name = cleanName,
            model = model,
            rawSpec = spec,
            resolvedRgb = resolved,
        )
    }

    fun parseHexRgb(hex: String): RgbColor? {
        val cleaned = hex.trim().removePrefix("#")
        if (cleaned.length != 6) return null
        val r = cleaned.substring(0, 2).toIntOrNull(16) ?: return null
        val g = cleaned.substring(2, 4).toIntOrNull(16) ?: return null
        val b = cleaned.substring(4, 6).toIntOrNull(16) ?: return null
        return RgbColor(red = r, green = g, blue = b)
    }

    private fun linearizeChannel(channel: Double): Double =
        if (channel <= 0.03928) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)

    private fun interpolateRgb(from: RgbColor, to: RgbColor, t: Double): RgbColor {
        val factor = t.coerceIn(0.0, 1.0)
        return RgbColor(
            red = (from.red + (to.red - from.red) * factor).roundToInt().coerceIn(0, 255),
            green = (from.green + (to.green - from.green) * factor).roundToInt().coerceIn(0, 255),
            blue = (from.blue + (to.blue - from.blue) * factor).roundToInt().coerceIn(0, 255),
        )
    }
}
