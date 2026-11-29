package com.spriteforge.studio.engine.filters

import android.graphics.Bitmap
import android.graphics.Color
import com.spriteforge.studio.domain.model.BayerPattern
import kotlin.math.roundToInt

/**
 * Extension for [PaletteQuantizer] supporting selectable 2x2, 4x4, and 8x8
 * ordered Bayer matrix dithering patterns and intensity scaling for 2D layer exports.
 */
data class LayerDitherExportConfig(
    val pattern: BayerPattern = BayerPattern.BAYER_4X4,
    val intensity: Float = 0.5f
)

private val BAYER_MATRIX_2X2 = arrayOf(
    intArrayOf(0, 2),
    intArrayOf(3, 1)
)

private val BAYER_MATRIX_4X4 = arrayOf(
    intArrayOf(0, 8, 2, 10),
    intArrayOf(12, 4, 14, 6),
    intArrayOf(3, 11, 1, 9),
    intArrayOf(15, 7, 13, 5)
)

private val BAYER_MATRIX_8X8 = arrayOf(
    intArrayOf(0, 32, 8, 40, 2, 34, 10, 42),
    intArrayOf(48, 16, 56, 24, 50, 18, 58, 26),
    intArrayOf(12, 44, 4, 36, 14, 46, 6, 38),
    intArrayOf(60, 28, 52, 20, 62, 30, 54, 22),
    intArrayOf(3, 35, 11, 43, 1, 33, 9, 41),
    intArrayOf(51, 19, 59, 27, 49, 17, 57, 25),
    intArrayOf(15, 47, 7, 39, 13, 45, 5, 37),
    intArrayOf(63, 31, 55, 23, 61, 29, 53, 21)
)

/**
 * UI-exposed helper to cycle between 2x2, 4x4, and 8x8 Bayer matrix patterns
 * (or include [BayerPattern.NONE] when toggling live layer preview).
 */
fun PaletteQuantizer.cycleBayerPattern(
    current: BayerPattern,
    includeOff: Boolean = false
): BayerPattern {
    val cycle = if (includeOff) {
        listOf(BayerPattern.NONE, BayerPattern.BAYER_2X2, BayerPattern.BAYER_4X4, BayerPattern.BAYER_8X8)
    } else {
        listOf(BayerPattern.BAYER_2X2, BayerPattern.BAYER_4X4, BayerPattern.BAYER_8X8)
    }
    val idx = cycle.indexOf(current)
    return if (idx < 0) cycle.first() else cycle[(idx + 1) % cycle.size]
}

/**
 * Maps normalized UI dithering intensity (`0f..1f`) into pixel threshold spread (`0f..96f`).
 */
fun PaletteQuantizer.intensityToSpread(intensity: Float): Float =
    (intensity.coerceIn(0f, 1f) * 96f)

/**
 * Maps threshold spread (`0f..96f`) back to normalized UI intensity (`0f..1f`).
 */
fun PaletteQuantizer.spreadToIntensity(spread: Float): Float =
    (spread / 96f).coerceIn(0f, 1f)

/**
 * Applies ordered Bayer matrix dithering using the chosen [BayerPattern] (2x2, 4x4, or 8x8)
 * across an ARGB [pixelBuffer] and snaps opaque pixels to [palette].
 */
fun PaletteQuantizer.applyBayerDitheringWithPattern(
    pixelBuffer: IntArray,
    width: Int,
    height: Int,
    palette: IntArray,
    pattern: BayerPattern,
    ditherSpread: Float = 48f
): IntArray {
    require(pixelBuffer.size >= width * height) {
        "Pixel buffer smaller than width * height ($width x $height)"
    }
    if (pattern == BayerPattern.NONE || palette.isEmpty()) {
        return pixelBuffer.copyOf()
    }

    val matrix = when (pattern) {
        BayerPattern.NONE -> return pixelBuffer.copyOf()
        BayerPattern.BAYER_2X2 -> BAYER_MATRIX_2X2
        BayerPattern.BAYER_4X4 -> BAYER_MATRIX_4X4
        BayerPattern.BAYER_8X8 -> BAYER_MATRIX_8X8
    }
    val dimMask = matrix.size - 1
    val denominator = (matrix.size * matrix.size).toFloat()

    val result = IntArray(width * height)
    for (y in 0 until height) {
        val rowOffset = y * width
        val bayerRow = matrix[y and dimMask]
        for (x in 0 until width) {
            val idx = rowOffset + x
            val argb = pixelBuffer[idx]
            val alpha = Color.alpha(argb)
            if (alpha < 128) {
                result[idx] = 0
                continue
            }

            // Center ordered matrix threshold around 0 (-0.5 .. < +0.5)
            val threshold = (bayerRow[x and dimMask] / denominator) - 0.5f
            val delta = threshold * ditherSpread

            val r = (Color.red(argb) + delta).roundToInt().coerceIn(0, 255)
            val g = (Color.green(argb) + delta).roundToInt().coerceIn(0, 255)
            val b = (Color.blue(argb) + delta).roundToInt().coerceIn(0, 255)

            result[idx] = findNearestColor(r, g, b, palette)
        }
    }
    return result
}

/**
 * Convenience [Bitmap] overload for applying selectable 2x2 / 4x4 / 8x8 Bayer dithering.
 */
fun PaletteQuantizer.applyBayerDitheringWithPattern(
    source: Bitmap,
    palette: List<Int>,
    pattern: BayerPattern,
    ditherSpread: Float = 48f
): Bitmap {
    val width = source.width
    val height = source.height
    val srcPixels = IntArray(width * height)
    source.getPixels(srcPixels, 0, width, 0, 0, width, height)

    val outPixels = applyBayerDitheringWithPattern(
        pixelBuffer = srcPixels,
        width = width,
        height = height,
        palette = palette.toIntArray(),
        pattern = pattern,
        ditherSpread = ditherSpread
    )
    val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    output.setPixels(outPixels, 0, width, 0, 0, width, height)
    return output
}

/**
 * UI-exposed 2D layer export builder: renders a single layer using the selected [BayerPattern]
 * (`2x2`, `4x4`, or `8x8`) and dithering [intensity] (`0f..1f`) into an ARGB_8888 [Bitmap].
 */
fun PaletteQuantizer.prepareDitheredLayerExport(
    layerPixels: IntArray,
    width: Int,
    height: Int,
    palette: List<Int>,
    pattern: BayerPattern,
    intensity: Float = 0.5f
): Bitmap {
    val spread = intensityToSpread(intensity)
    val finalPixels = if (pattern == BayerPattern.NONE || palette.isEmpty()) {
        layerPixels.copyOf()
    } else {
        applyBayerDitheringWithPattern(
            pixelBuffer = layerPixels,
            width = width,
            height = height,
            palette = palette.toIntArray(),
            pattern = pattern,
            ditherSpread = spread
        )
    }
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        setPixels(finalPixels, 0, width, 0, 0, width, height)
    }
}
