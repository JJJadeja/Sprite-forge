package com.spriteforge.studio.engine.filters

import android.graphics.Bitmap
import android.graphics.Color
import com.spriteforge.studio.domain.model.BayerPattern
import com.spriteforge.studio.domain.model.OutlineShaderMode
import kotlin.math.roundToInt

object PixelArtProcessor {

    private val BAYER_2X2 = arrayOf(
        intArrayOf(0, 2),
        intArrayOf(3, 1)
    )

    private val BAYER_4X4 = arrayOf(
        intArrayOf(0, 8, 2, 10),
        intArrayOf(12, 4, 14, 6),
        intArrayOf(3, 11, 1, 9),
        intArrayOf(15, 7, 13, 5)
    )

    private val BAYER_8X8 = arrayOf(
        intArrayOf(0, 32, 8, 40, 2, 34, 10, 42),
        intArrayOf(48, 16, 56, 24, 50, 18, 58, 26),
        intArrayOf(12, 44, 4, 36, 14, 46, 6, 38),
        intArrayOf(60, 28, 52, 20, 62, 30, 54, 22),
        intArrayOf(3, 35, 11, 43, 1, 33, 9, 41),
        intArrayOf(51, 19, 59, 27, 49, 17, 57, 25),
        intArrayOf(15, 47, 7, 39, 13, 45, 5, 37),
        intArrayOf(63, 31, 55, 23, 61, 29, 53, 21)
    )

    fun pixelizeAndOutline(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        palette: List<Int>,
        ditherStrength: Float = 0.25f,
        ditherPattern: BayerPattern = BayerPattern.BAYER_4X4,
        outlineColor: Int? = Color.BLACK,
        outlineMode: OutlineShaderMode = if (outlineColor != null) OutlineShaderMode.FLAT_BLACK else OutlineShaderMode.OFF,
        outlineTintColor: Int = Color.BLACK,
        paletteLocked: Boolean = true,
        enableAmbientOcclusion: Boolean = false,
        enableFloorShadow: Boolean = false
    ): Bitmap {
        val isDownscale = source.width > targetWidth || source.height > targetHeight
        val small = Bitmap.createScaledBitmap(source, targetWidth, targetHeight, isDownscale)
        val pixels = IntArray(targetWidth * targetHeight)
        small.getPixels(pixels, 0, targetWidth, 0, 0, targetWidth, targetHeight)
        if (small !== source) {
            small.recycle()
        }

        if (enableAmbientOcclusion) {
            applyFakeAmbientOcclusion(pixels, targetWidth, targetHeight)
        }

        val matrix = when (ditherPattern) {
            BayerPattern.NONE -> null
            BayerPattern.BAYER_2X2 -> BAYER_2X2
            BayerPattern.BAYER_4X4 -> BAYER_4X4
            BayerPattern.BAYER_8X8 -> BAYER_8X8
        }
        val dimMask = (matrix?.size ?: 1) - 1
        val matrixCells = ((matrix?.size ?: 1) * (matrix?.size ?: 1)).toFloat()

        for (y in 0 until targetHeight) {
            for (x in 0 until targetWidth) {
                val idx = y * targetWidth + x
                val argb = pixels[idx]
                if (Color.alpha(argb) < 128) {
                    pixels[idx] = 0
                    continue
                }

                val bias = if (matrix != null && ditherStrength > 0.01f) {
                    (matrix[y and dimMask][x and dimMask] / matrixCells - 0.5f) * 44f * ditherStrength
                } else {
                    0f
                }
                val r = (Color.red(argb) + bias).roundToInt().coerceIn(0, 255)
                val g = (Color.green(argb) + bias).roundToInt().coerceIn(0, 255)
                val b = (Color.blue(argb) + bias).roundToInt().coerceIn(0, 255)

                pixels[idx] = if (paletteLocked && palette.isNotEmpty()) {
                    nearestPaletteColor(r, g, b, palette)
                } else {
                    // Keep full 24-bit True Color shading when palette lock is off
                    Color.rgb(r, g, b)
                }
            }
        }

        val effectiveMode = if (outlineColor == null && outlineMode == OutlineShaderMode.FLAT_BLACK) {
            OutlineShaderMode.OFF
        } else {
            outlineMode
        }

        if (effectiveMode != OutlineShaderMode.OFF) {
            val outlined = pixels.copyOf()
            for (y in 0 until targetHeight) {
                for (x in 0 until targetWidth) {
                    val idx = y * targetWidth + x
                    if (pixels[idx] != 0) continue

                    val neighborColor = when {
                        x > 0 && pixels[idx - 1] != 0 -> pixels[idx - 1]
                        x < targetWidth - 1 && pixels[idx + 1] != 0 -> pixels[idx + 1]
                        y > 0 && pixels[idx - targetWidth] != 0 -> pixels[idx - targetWidth]
                        y < targetHeight - 1 && pixels[idx + targetWidth] != 0 -> pixels[idx + targetWidth]
                        else -> 0
                    }

                    if (neighborColor != 0) {
                        outlined[idx] = when (effectiveMode) {
                            OutlineShaderMode.OFF -> 0
                            OutlineShaderMode.FLAT_BLACK -> outlineColor ?: Color.BLACK
                            OutlineShaderMode.TINT -> outlineTintColor
                            OutlineShaderMode.CHROMATIC_DARK -> computeChromaticOutline(
                                neighborArgb = neighborColor,
                                palette = palette,
                                paletteLocked = paletteLocked
                            )
                        }
                    }
                }
            }
            System.arraycopy(outlined, 0, pixels, 0, pixels.size)
        }

        if (enableFloorShadow) {
            applySoftFloorShadow(pixels, targetWidth, targetHeight)
        }

        return Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, targetWidth, 0, 0, targetWidth, targetHeight)
        }
    }

    private fun computeChromaticOutline(
        neighborArgb: Int,
        palette: List<Int>,
        paletteLocked: Boolean
    ): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(neighborArgb, hsv)
        // Cool shift hue subtly toward deep indigo-violet & reduce value for pixel-art hue-shifted contour
        hsv[0] = (hsv[0] + 18f) % 360f
        hsv[1] = (hsv[1] * 1.15f + 0.08f).coerceIn(0f, 1f)
        hsv[2] = (hsv[2] * 0.36f).coerceIn(0.08f, 0.42f)
        val darkened = Color.HSVToColor(hsv)
        return if (paletteLocked && palette.isNotEmpty()) {
            nearestPaletteColor(Color.red(darkened), Color.green(darkened), Color.blue(darkened), palette)
        } else {
            darkened
        }
    }

    private fun applyFakeAmbientOcclusion(pixels: IntArray, w: Int, h: Int) {
        val snap = pixels.copyOf()
        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                val argb = snap[idx]
                if (Color.alpha(argb) < 128) continue

                var occludedCount = 0
                if (y > 0 && Color.alpha(snap[idx - w]) >= 128) occludedCount++
                if (x > 0 && Color.alpha(snap[idx - 1]) >= 128) occludedCount++
                if (x < w - 1 && Color.alpha(snap[idx + 1]) >= 128) occludedCount++
                if (y > 0 && x > 0 && Color.alpha(snap[idx - w - 1]) >= 128) occludedCount++
                if (y > 0 && x < w - 1 && Color.alpha(snap[idx - w + 1]) >= 128) occludedCount++

                val topCovered = y > 0 && Color.alpha(snap[idx - w]) >= 128
                if (topCovered && occludedCount >= 4) {
                    val darken = if (occludedCount >= 5) 0.80f else 0.89f
                    val r = (Color.red(argb) * darken).roundToInt().coerceIn(0, 255)
                    val g = (Color.green(argb) * darken).roundToInt().coerceIn(0, 255)
                    val b = (Color.blue(argb) * darken).roundToInt().coerceIn(0, 255)
                    pixels[idx] = Color.argb(Color.alpha(argb), r, g, b)
                }
            }
        }
    }

    private fun applySoftFloorShadow(pixels: IntArray, w: Int, h: Int) {
        var minX = w
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val rowOff = y * w
            for (x in 0 until w) {
                if (Color.alpha(pixels[rowOff + x]) >= 128) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < 0) return

        val cx = (minX + maxX) / 2f
        val rx = ((maxX - minX + 1) * 0.48f).coerceAtLeast(2.5f)
        val shadowY = (maxY + 1).coerceAtMost(h - 1)
        val ry = ((h / 18f)).coerceIn(1.2f, 3.0f)

        val minSy = (shadowY - ry.roundToInt()).coerceAtLeast(0)
        val maxSy = (shadowY + ry.roundToInt()).coerceAtMost(h - 1)
        for (y in minSy..maxSy) {
            val dy = (y - shadowY) / ry
            for (x in (cx - rx - 1).toInt().coerceAtLeast(0)..(cx + rx + 1).toInt().coerceAtMost(w - 1)) {
                val dx = (x - cx) / rx
                val distSq = dx * dx + dy * dy
                if (distSq <= 1f) {
                    val idx = y * w + x
                    if (Color.alpha(pixels[idx]) == 0) {
                        val alpha = ((1f - distSq) * 110f).roundToInt().coerceIn(28, 110)
                        pixels[idx] = Color.argb(alpha, 8, 12, 24)
                    }
                }
            }
        }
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

    /**
     * Generates a pixel-art tangent-space normal map from luminance + silhouette depth gradients
     * for 2D lit shaders in Godot, Unity, and GameMaker.
     */
    fun generatePixelNormalMap(source: Bitmap): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)

        fun heightAt(x: Int, y: Int): Float {
            if (x !in 0 until w || y !in 0 until h) return 0f
            val argb = pixels[y * w + x]
            val a = Color.alpha(argb)
            if (a < 32) return 0f
            val luma = (0.299f * Color.red(argb) + 0.587f * Color.green(argb) + 0.114f * Color.blue(argb)) / 255f
            return 0.35f + luma * 0.65f
        }

        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                val alpha = Color.alpha(pixels[idx])
                if (alpha < 32) {
                    out[idx] = 0
                    continue
                }
                val hL = heightAt(x - 1, y)
                val hR = heightAt(x + 1, y)
                val hU = heightAt(x, y - 1)
                val hD = heightAt(x, y + 1)

                var nx = (hL - hR) * 1.45f
                var ny = (hD - hU) * 1.45f
                var nz = 1.0f
                val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
                nx /= len
                ny /= len
                nz /= len

                val r = ((nx * 0.5f + 0.5f) * 255f).roundToInt().coerceIn(0, 255)
                val g = ((ny * 0.5f + 0.5f) * 255f).roundToInt().coerceIn(0, 255)
                val b = ((nz * 0.5f + 0.5f) * 255f).roundToInt().coerceIn(128, 255)
                out[idx] = Color.argb(alpha, r, g, b)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * Casts a crisp 1-2px pixel-art emissive glow halo around luminous/emissive swatches
     * so neon visors, magic runes, and vents pop cleanly in 2D sprite sheets.
     */
    fun applyEmissivePixelBloom(
        bitmap: Bitmap,
        emissiveSwatches: Set<Int> = emptySet(),
        intensity: Float = 0.55f
    ): Bitmap {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        val src = IntArray(w * h)
        bitmap.getPixels(src, 0, w, 0, 0, w, h)
        val out = src.copyOf()
        val clampIntensity = intensity.coerceIn(0.1f, 1.0f)

        val normSwatches = emissiveSwatches.map { it or 0xFF000000.toInt() }
        val hsv = FloatArray(3)
        val emitterMask = BooleanArray(src.size)

        for (i in src.indices) {
            val argb = src[i]
            val a = Color.alpha(argb)
            if (a < 128) continue
            val r = Color.red(argb)
            val g = Color.green(argb)
            val b = Color.blue(argb)
            val isEmitter = if (normSwatches.isNotEmpty()) {
                normSwatches.any { s ->
                    val dr = r - Color.red(s)
                    val dg = g - Color.green(s)
                    val db = b - Color.blue(s)
                    dr * dr + dg * dg + db * db <= 26 * 26
                }
            } else {
                Color.colorToHSV(argb, hsv)
                hsv[2] >= 0.80f && hsv[1] >= 0.42f
            }
            if (isEmitter) emitterMask[i] = true
        }

        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                if (!emitterMask[idx]) continue
                val emitColor = src[idx]
                val er = Color.red(emitColor)
                val eg = Color.green(emitColor)
                val eb = Color.blue(emitColor)

                for (dy in -2..2) {
                    for (dx in -2..2) {
                        if (dx == 0 && dy == 0) continue
                        val distSq = dx * dx + dy * dy
                        if (distSq > 4) continue
                        val nx = x + dx
                        val ny = y + dy
                        if (nx !in 0 until w || ny !in 0 until h) continue
                        val nIdx = ny * w + nx
                        if (emitterMask[nIdx]) continue

                        val falloff = if (distSq <= 1) 0.58f else if (distSq <= 2) 0.34f else 0.16f
                        val strength = falloff * clampIntensity
                        val cur = out[nIdx]
                        val curA = Color.alpha(cur)
                        if (curA < 64) {
                            val haloAlpha = (strength * 210f).roundToInt().coerceIn(20, 220)
                            if (haloAlpha > curA) {
                                out[nIdx] = Color.argb(haloAlpha, er, eg, eb)
                            }
                        } else {
                            val nr = (Color.red(cur) + er * strength * 0.65f).roundToInt().coerceIn(0, 255)
                            val ng = (Color.green(cur) + eg * strength * 0.65f).roundToInt().coerceIn(0, 255)
                            val nb = (Color.blue(cur) + eb * strength * 0.65f).roundToInt().coerceIn(0, 255)
                            out[nIdx] = Color.argb(curA, nr, ng, nb)
                        }
                    }
                }
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    fun alignSpriteBottomCenter(bitmap: Bitmap): Bitmap {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        val src = IntArray(w * h)
        bitmap.getPixels(src, 0, w, 0, 0, w, h)
        var minX = w
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if (Color.alpha(src[row + x]) >= 32) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < 0) return bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val spriteCenterX = (minX + maxX) / 2
        val targetCenterX = w / 2
        val dx = targetCenterX - spriteCenterX
        val dy = (h - 2).coerceAtLeast(0) - maxY
        if (dx == 0 && dy == 0) return bitmap.copy(Bitmap.Config.ARGB_8888, false)

        val aligned = IntArray(w * h)
        for (y in 0 until h) {
            val ny = y + dy
            if (ny !in 0 until h) continue
            for (x in 0 until w) {
                val nx = x + dx
                if (nx !in 0 until w) continue
                aligned[ny * w + nx] = src[y * w + x]
            }
        }
        return Bitmap.createBitmap(aligned, w, h, Bitmap.Config.ARGB_8888)
    }

    fun createSilhouetteFlashBitmap(source: Bitmap, flashArgb: Int = Color.WHITE): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val fr = Color.red(flashArgb)
        val fg = Color.green(flashArgb)
        val fb = Color.blue(flashArgb)
        val out = IntArray(w * h) { i ->
            val a = Color.alpha(src[i])
            if (a >= 16) Color.argb(a, fr, fg, fb) else 0
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    fun generateEmissiveMaskBitmap(
        source: Bitmap,
        emissiveSwatches: Set<Int> = emptySet()
    ): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val normSwatches = emissiveSwatches.map { it or 0xFF000000.toInt() }
        val hsv = FloatArray(3)
        val out = IntArray(w * h)

        for (i in src.indices) {
            val argb = src[i]
            val a = Color.alpha(argb)
            if (a < 64) continue
            val r = Color.red(argb)
            val g = Color.green(argb)
            val b = Color.blue(argb)
            val matches = if (normSwatches.isNotEmpty()) {
                normSwatches.any { s ->
                    val dr = r - Color.red(s)
                    val dg = g - Color.green(s)
                    val db = b - Color.blue(s)
                    dr * dr + dg * dg + db * db <= 28 * 28
                }
            } else {
                Color.colorToHSV(argb, hsv)
                hsv[2] >= 0.80f && hsv[1] >= 0.42f
            }
            if (matches) {
                out[i] = Color.argb(a, r, g, b)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }
}
