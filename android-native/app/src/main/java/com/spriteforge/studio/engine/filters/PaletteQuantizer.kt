package com.spriteforge.studio.engine.filters

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.roundToInt

/**
 * Offline retro palette quantizer & ordered Bayer dithering processor.
 */
object PaletteQuantizer {

    // 4x4 normalized threshold matrix scaled into [0, 15] for 1px ordered dithering
    private val BAYER_MATRIX_4X4 = arrayOf(
        intArrayOf(0, 8, 2, 10),
        intArrayOf(12, 4, 14, 6),
        intArrayOf(3, 11, 1, 9),
        intArrayOf(15, 7, 13, 5)
    )

    data class QuantizedResult(
        val bitmap: Bitmap,
        val palette: IntArray
    )

    /**
     * Quantizes a Bitmap using iterative K-Means clustering (defaults to a 32-color palette).
     * Transparent pixels (alpha < 128) remain fully transparent and are excluded from clustering.
     */
    fun quantizeKMeans(
        source: Bitmap,
        paletteSize: Int = 32,
        maxIterations: Int = 15
    ): QuantizedResult {
        val kTarget = paletteSize.coerceAtLeast(1)
        val width = source.width
        val height = source.height
        val srcPixels = IntArray(width * height)
        source.getPixels(srcPixels, 0, width, 0, 0, width, height)

        // Collect unique opaque RGB samples along with frequency counts for fast weighted K-Means
        val colorCounts = LinkedHashMap<Int, Int>(4096)
        for (argb in srcPixels) {
            if (Color.alpha(argb) < 128) continue
            val opaque = argb or (0xFF shl 24)
            colorCounts[opaque] = (colorCounts[opaque] ?: 0) + 1
        }

        val outPixels = IntArray(srcPixels.size)
        if (colorCounts.isEmpty()) {
            val emptyBmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            return QuantizedResult(emptyBmp, IntArray(0))
        }

        val uniqueColors = colorCounts.keys.toIntArray()
        val weights = IntArray(uniqueColors.size) { i -> colorCounts[uniqueColors[i]] ?: 1 }

        val palette = if (uniqueColors.size <= kTarget) {
            uniqueColors.copyOf()
        } else {
            runKMeansClustering(uniqueColors, weights, kTarget, maxIterations)
        }

        // Map every source pixel to its nearest K-Means centroid
        for (i in srcPixels.indices) {
            val argb = srcPixels[i]
            if (Color.alpha(argb) < 128) {
                outPixels[i] = 0
            } else {
                outPixels[i] = findNearestColor(
                    Color.red(argb),
                    Color.green(argb),
                    Color.blue(argb),
                    palette
                )
            }
        }

        val outputBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        outputBitmap.setPixels(outPixels, 0, width, 0, 0, width, height)
        return QuantizedResult(outputBitmap, palette)
    }

    /**
     * Secondary pass: applies a 1px 4x4 ordered Bayer-dithering pattern across an ARGB pixel buffer
     * and snaps each pixel to the supplied retro palette.
     */
    fun applyBayerDithering(
        pixelBuffer: IntArray,
        width: Int,
        height: Int,
        palette: IntArray,
        ditherSpread: Float = 48f
    ): IntArray {
        require(pixelBuffer.size >= width * height) {
            "Pixel buffer smaller than width * height ($width x $height)"
        }
        if (palette.isEmpty()) return pixelBuffer.copyOf()

        val result = IntArray(width * height)
        for (y in 0 until height) {
            val rowOffset = y * width
            val bayerRow = BAYER_MATRIX_4X4[y and 3]
            for (x in 0 until width) {
                val idx = rowOffset + x
                val argb = pixelBuffer[idx]
                if (Color.alpha(argb) < 128) {
                    result[idx] = 0
                    continue
                }

                // Centered 1px Bayer bias in [-0.5, +0.4375] scaled by ditherSpread
                val bayerThreshold = (bayerRow[x and 3] / 16f) - 0.5f
                val delta = bayerThreshold * ditherSpread

                val r = (Color.red(argb) + delta).roundToInt().coerceIn(0, 255)
                val g = (Color.green(argb) + delta).roundToInt().coerceIn(0, 255)
                val b = (Color.blue(argb) + delta).roundToInt().coerceIn(0, 255)

                result[idx] = findNearestColor(r, g, b, palette)
            }
        }
        return result
    }

    private fun runKMeansClustering(
        samples: IntArray,
        weights: IntArray,
        k: Int,
        maxIterations: Int
    ): IntArray {
        val sampleR = IntArray(samples.size) { Color.red(samples[it]) }
        val sampleG = IntArray(samples.size) { Color.green(samples[it]) }
        val sampleB = IntArray(samples.size) { Color.blue(samples[it]) }

        // Deterministic stratified initialization across luminance-sorted colors
        val sortedByLuma = samples.indices.sortedBy { i ->
            sampleR[i] * 3 + sampleG[i] * 4 + sampleB[i] * 2
        }
        val centR = IntArray(k)
        val centG = IntArray(k)
        val centB = IntArray(k)
        for (c in 0 until k) {
            val pickIdx = sortedByLuma[(c.toLong() * (sortedByLuma.size - 1) / (k - 1).coerceAtLeast(1)).toInt()]
            centR[c] = sampleR[pickIdx]
            centG[c] = sampleG[pickIdx]
            centB[c] = sampleB[pickIdx]
        }

        val assignments = IntArray(samples.size)
        val sumR = LongArray(k)
        val sumG = LongArray(k)
        val sumB = LongArray(k)
        val weightSum = LongArray(k)

        repeat(maxIterations) {
            sumR.fill(0L)
            sumG.fill(0L)
            sumB.fill(0L)
            weightSum.fill(0L)

            var changed = false
            for (i in samples.indices) {
                val r = sampleR[i]
                val g = sampleG[i]
                val b = sampleB[i]
                val w = weights[i].toLong()

                var bestCluster = 0
                var bestDist = Long.MAX_VALUE
                for (c in 0 until k) {
                    val dr = (r - centR[c]).toLong()
                    val dg = (g - centG[c]).toLong()
                    val db = (b - centB[c]).toLong()
                    val dist = 3L * dr * dr + 4L * dg * dg + 2L * db * db
                    if (dist < bestDist) {
                        bestDist = dist
                        bestCluster = c
                    }
                }

                if (assignments[i] != bestCluster) {
                    assignments[i] = bestCluster
                    changed = true
                }
                sumR[bestCluster] += r * w
                sumG[bestCluster] += g * w
                sumB[bestCluster] += b * w
                weightSum[bestCluster] += w
            }

            var moved = false
            for (c in 0 until k) {
                val totalW = weightSum[c]
                if (totalW > 0L) {
                    val nr = (sumR[c] / totalW).toInt()
                    val ng = (sumG[c] / totalW).toInt()
                    val nb = (sumB[c] / totalW).toInt()
                    if (nr != centR[c] || ng != centG[c] || nb != centB[c]) {
                        centR[c] = nr
                        centG[c] = ng
                        centB[c] = nb
                        moved = true
                    }
                }
            }

            if (!changed && !moved) return@repeat
        }

        return IntArray(k) { c -> Color.rgb(centR[c], centG[c], centB[c]) }
    }

    internal fun findNearestColor(r: Int, g: Int, b: Int, palette: IntArray): Int {
        var bestColor = palette[0]
        var bestDist = Long.MAX_VALUE
        for (c in palette) {
            val dr = (r - Color.red(c)).toLong()
            val dg = (g - Color.green(c)).toLong()
            val db = (b - Color.blue(c)).toLong()
            val dist = 3L * dr * dr + 4L * dg * dg + 2L * db * db
            if (dist < bestDist) {
                bestDist = dist
                bestColor = c
            }
        }
        return bestColor
    }
}
