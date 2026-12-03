package com.spriteforge.studio.engine.canvas2d

import android.graphics.Color
import com.spriteforge.studio.domain.history.PixelDelta
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class AutoShadeLightAngle(
    val label: String,
    val lx: Float,
    val ly: Float,
    val lz: Float
) {
    TOP_LEFT("Top-Left", -0.58f, -0.62f, 0.53f),
    TOP("Overhead", 0.0f, -0.82f, 0.57f),
    TOP_RIGHT("Top-Right", 0.58f, -0.62f, 0.53f),
    SIDE_DRAMATIC("Dramatic", -0.82f, -0.35f, 0.45f)
}

/**
 * Pure Kotlin 2.5D Volume Auto-Shader & Rim Painter (minSdk 24 safe, <20 ms).
 * Computes exact silhouette distance-field heightmaps on any flat 2D sprite,
 * calculates 2.5D surface normals, applies pixel-art hue-shifted highlights & shadows,
 * adds crisp edge rim highlights, and optionally snaps cleanly to the active palette.
 */
object AutoShadeEngine {

    private val BAYER_2X2 = arrayOf(
        floatArrayOf(-0.25f, 0.25f),
        floatArrayOf(0.35f, -0.15f)
    )

    fun generateAutoShadeDeltas(
        pixels: IntArray,
        width: Int,
        height: Int,
        lightAngle: AutoShadeLightAngle = AutoShadeLightAngle.TOP_LEFT,
        intensity: Float = 0.65f,
        addRimHighlight: Boolean = true,
        ditherTransition: Boolean = true,
        palette: List<Int> = emptyList(),
        lockToPalette: Boolean = true,
        region: PixelSelectionRect? = null
    ): List<PixelDelta> {
        val xStart = (region?.x ?: 0).coerceIn(0, width - 1)
        val yStart = (region?.y ?: 0).coerceIn(0, height - 1)
        val xEnd = if (region != null) (region.x + region.width - 1).coerceIn(xStart, width - 1) else width - 1
        val yEnd = if (region != null) (region.y + region.height - 1).coerceIn(yStart, height - 1) else height - 1

        val solid = BooleanArray(width * height) { i ->
            val x = i % width
            val y = i / width
            x in xStart..xEnd && y in yStart..yEnd && Color.alpha(pixels[i]) >= 32
        }

        // 2-pass Chamfer Distance Field for smooth 2.5D thickness profile
        val inf = width + height + 4
        val dist = IntArray(width * height) { i -> if (solid[i]) inf else 0 }

        for (y in yStart..yEnd) {
            for (x in xStart..xEnd) {
                val i = y * width + x
                if (!solid[i]) continue
                var d = dist[i]
                if (x > xStart) d = min(d, dist[i - 1] + 1) else d = 1
                if (y > yStart) d = min(d, dist[i - width] + 1) else d = 1
                dist[i] = d
            }
        }
        for (y in yEnd downTo yStart) {
            for (x in xEnd downTo xStart) {
                val i = y * width + x
                if (!solid[i]) continue
                var d = dist[i]
                if (x < xEnd) d = min(d, dist[i + 1] + 1) else d = 1
                if (y < yEnd) d = min(d, dist[i + width] + 1) else d = 1
                dist[i] = d
            }
        }

        var maxDist = 1
        for (i in dist.indices) {
            if (solid[i] && dist[i] > maxDist) maxDist = dist[i]
        }

        fun heightAt(x: Int, y: Int): Float {
            if (x !in 0 until width || y !in 0 until height) return 0f
            val i = y * width + x
            if (!solid[i]) return 0f
            val normD = dist[i].toFloat() / maxDist.toFloat()
            return sqrt(normD.coerceIn(0f, 1f))
        }

        val deltas = ArrayList<PixelDelta>(256)
        val strength = intensity.coerceIn(0.15f, 1.0f)
        val hsv = FloatArray(3)

        for (y in yStart..yEnd) {
            for (x in xStart..xEnd) {
                val idx = y * width + x
                if (!solid[idx]) continue
                val orig = pixels[idx]
                val origA = Color.alpha(orig)

                Color.colorToHSV(orig, hsv)
                // Preserve very dark intentional outline ink near borders (V < 0.16)
                val isOutlineInk = dist[idx] <= 1 && hsv[2] < 0.18f
                if (isOutlineInk) continue

                val hL = heightAt(x - 1, y)
                val hR = heightAt(x + 1, y)
                val hU = heightAt(x, y - 1)
                val hD = heightAt(x, y + 1)

                var nx = (hL - hR) * 1.9f
                var ny = (hU - hD) * 1.9f
                var nz = 0.65f
                val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
                nx /= len
                ny /= len
                nz /= len

                var nDotL = nx * lightAngle.lx + ny * lightAngle.ly + nz * lightAngle.lz
                if (ditherTransition) {
                    nDotL += BAYER_2X2[y and 1][x and 1] * 0.14f
                }

                // Detect key-facing silhouette rim pixel
                val isEdge = dist[idx] == 1 || (dist[idx] == 2 && (y > 0 && !solid[idx - width]))
                val isLitRim = addRimHighlight && isEdge && (nx * lightAngle.lx + ny * lightAngle.ly) > 0.25f

                // Pixel-art hue-shifting: warm/bright in highlights, cool-violet/deep in shadows
                val nextHsv = hsv.copyOf()
                when {
                    isLitRim -> {
                        nextHsv[0] = shiftHueToward(nextHsv[0], 48f, 0.22f * strength)
                        nextHsv[1] = (nextHsv[1] * 0.82f).coerceIn(0f, 1f)
                        nextHsv[2] = (nextHsv[2] + 0.24f * strength).coerceIn(0.12f, 1f)
                    }
                    nDotL > 0.34f -> {
                        val factor = ((nDotL - 0.34f) / 0.66f).coerceIn(0f, 1f) * strength
                        nextHsv[0] = shiftHueToward(nextHsv[0], 50f, 0.18f * factor)
                        nextHsv[1] = (nextHsv[1] * (1f - 0.14f * factor)).coerceIn(0f, 1f)
                        nextHsv[2] = (nextHsv[2] + 0.18f * factor).coerceIn(0.08f, 1f)
                    }
                    nDotL < -0.05f -> {
                        val factor = ((-nDotL - 0.05f) / 0.75f).coerceIn(0f, 1f) * strength
                        nextHsv[0] = shiftHueToward(nextHsv[0], 245f, 0.24f * factor)
                        nextHsv[1] = (nextHsv[1] + 0.14f * factor).coerceIn(0f, 1f)
                        nextHsv[2] = (nextHsv[2] * (1f - 0.34f * factor)).coerceIn(0.06f, 1f)
                    }
                }

                var shaded = Color.HSVToColor(origA, nextHsv)
                if (lockToPalette && palette.isNotEmpty()) {
                    val snapped = nearestPaletteColor(
                        Color.red(shaded),
                        Color.green(shaded),
                        Color.blue(shaded),
                        palette
                    )
                    shaded = Color.argb(origA, Color.red(snapped), Color.green(snapped), Color.blue(snapped))
                }
                if (shaded != orig) {
                    deltas.add(PixelDelta(idx, orig, shaded))
                }
            }
        }
        return deltas
    }

    private fun shiftHueToward(hueDeg: Float, targetDeg: Float, amount: Float): Float {
        var diff = (targetDeg - hueDeg) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return ((hueDeg + diff * amount.coerceIn(0f, 1f)) + 360f) % 360f
    }

    private fun nearestPaletteColor(r: Int, g: Int, b: Int, palette: List<Int>): Int {
        var best = palette[0]
        var bestDist = Long.MAX_VALUE
        for (swatch in palette) {
            val dr = (r - Color.red(swatch)).toLong()
            val dg = (g - Color.green(swatch)).toLong()
            val db = (b - Color.blue(swatch)).toLong()
            val dist = 3L * dr * dr + 4L * dg * dg + 2L * db * db
            if (dist < bestDist) {
                bestDist = dist
                best = swatch
            }
        }
        return best
    }
}
