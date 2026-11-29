package com.spriteforge.studio.engine.canvas2d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import com.spriteforge.studio.domain.history.PixelDelta
import com.spriteforge.studio.domain.model.BayerPattern
import com.spriteforge.studio.domain.model.CanvasAnchor
import com.spriteforge.studio.domain.model.LayerBlendMode
import com.spriteforge.studio.domain.model.PixelLayer
import com.spriteforge.studio.domain.model.SpriteExportScale
import com.spriteforge.studio.domain.model.SpriteFrame
import com.spriteforge.studio.domain.model.SymmetryAxis
import com.spriteforge.studio.engine.filters.PaletteQuantizer
import com.spriteforge.studio.engine.filters.applyBayerDitheringWithPattern
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin

data class PixelSelectionRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
) {
    companion object {
        fun fromDrag(
            x0: Int,
            y0: Int,
            x1: Int,
            y1: Int,
            canvasWidth: Int,
            canvasHeight: Int
        ): PixelSelectionRect {
            val left = min(x0, x1).coerceIn(0, canvasWidth - 1)
            val right = max(x0, x1).coerceIn(0, canvasWidth - 1)
            val top = min(y0, y1).coerceIn(0, canvasHeight - 1)
            val bottom = max(y0, y1).coerceIn(0, canvasHeight - 1)
            return PixelSelectionRect(
                x = left,
                y = top,
                width = (right - left + 1).coerceAtLeast(1),
                height = (bottom - top + 1).coerceAtLeast(1)
            )
        }
    }
}

data class PixelClipboard(
    val width: Int,
    val height: Int,
    val pixels: IntArray
)

object PixelRasterizer {

    fun bresenhamLine(
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int,
        width: Int,
        height: Int,
        symmetry: SymmetryAxis,
        brushSize: Int = 1,
        wrapCoordinates: Boolean = false,
        checkerOnly: Boolean = false
    ): List<Int> {
        val unique = LinkedHashSet<Int>(24)
        var cx = x0
        var cy = y0
        val dx = abs(x1 - x0)
        val dy = -abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1
        val sy = if (y0 < y1) 1 else -1
        var err = dx + dy

        val clampedBrush = brushSize.coerceIn(1, 3)
        val minOff = when (clampedBrush) {
            1 -> 0
            2 -> 0
            else -> -1
        }
        val maxOff = when (clampedBrush) {
            1 -> 0
            2 -> 1
            else -> 1
        }

        while (true) {
            for (oy in minOff..maxOff) {
                for (ox in minOff..maxOff) {
                    appendSymmetryPoints(cx + ox, cy + oy, width, height, symmetry, unique, wrapCoordinates)
                }
            }
            if (cx == x1 && cy == y1) break
            val e2 = 2 * err
            if (e2 >= dy) {
                err += dy
                cx += sx
            }
            if (e2 <= dx) {
                err += dx
                cy += sy
            }
        }
        if (!checkerOnly || width <= 0) return unique.toList()
        return unique.filter { idx ->
            val px = idx % width
            val py = idx / width
            ((px + py) and 1) == 0
        }
    }

    fun rectanglePoints(
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int,
        width: Int,
        height: Int,
        symmetry: SymmetryAxis,
        filled: Boolean,
        wrapCoordinates: Boolean = false
    ): List<Int> {
        val minX = min(x0, x1)
        val maxX = max(x0, x1)
        val minY = min(y0, y1)
        val maxY = max(y0, y1)
        val unique = LinkedHashSet<Int>()

        for (y in minY..maxY) {
            for (x in minX..maxX) {
                if (filled || x == minX || x == maxX || y == minY || y == maxY) {
                    appendSymmetryPoints(x, y, width, height, symmetry, unique, wrapCoordinates)
                }
            }
        }
        return unique.toList()
    }

    fun ellipsePoints(
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int,
        width: Int,
        height: Int,
        symmetry: SymmetryAxis,
        filled: Boolean,
        wrapCoordinates: Boolean = false
    ): List<Int> {
        val minX = min(x0, x1)
        val maxX = max(x0, x1)
        val minY = min(y0, y1)
        val maxY = max(y0, y1)
        val unique = LinkedHashSet<Int>()

        val rx = (maxX - minX) / 2.0
        val ry = (maxY - minY) / 2.0
        val cx = (minX + maxX) / 2.0
        val cy = (minY + maxY) / 2.0

        if (rx < 0.5 || ry < 0.5) {
            return rectanglePoints(x0, y0, x1, y1, width, height, symmetry, filled = true, wrapCoordinates = wrapCoordinates)
        }

        if (filled) {
            for (y in minY..maxY) {
                val dy = (y - cy) / (ry + 0.35)
                for (x in minX..maxX) {
                    val dx = (x - cx) / (rx + 0.35)
                    if (dx * dx + dy * dy <= 1.0) {
                        appendSymmetryPoints(x, y, width, height, symmetry, unique, wrapCoordinates)
                    }
                }
            }
        } else {
            val steps = max(16, ((rx + ry) * 6).toInt())
            for (i in 0..steps) {
                val angle = (2.0 * Math.PI * i) / steps
                val px = round(cx + rx * cos(angle)).toInt()
                val py = round(cy + ry * kotlin.math.sin(angle)).toInt()
                appendSymmetryPoints(px, py, width, height, symmetry, unique, wrapCoordinates)
            }
        }
        return unique.toList()
    }

    fun copyRegion(pixels: IntArray, canvasWidth: Int, rect: PixelSelectionRect): PixelClipboard {
        val out = IntArray(rect.width * rect.height)
        for (ry in 0 until rect.height) {
            val sy = rect.y + ry
            for (rx in 0 until rect.width) {
                val sx = rect.x + rx
                out[ry * rect.width + rx] = pixels[sy * canvasWidth + sx]
            }
        }
        return PixelClipboard(rect.width, rect.height, out)
    }

    fun clearRegion(pixels: IntArray, canvasWidth: Int, rect: PixelSelectionRect): List<PixelDelta> {
        val deltas = ArrayList<PixelDelta>(rect.width * rect.height)
        for (ry in 0 until rect.height) {
            val sy = rect.y + ry
            for (rx in 0 until rect.width) {
                val idx = sy * canvasWidth + (rect.x + rx)
                val old = pixels[idx]
                if (old != 0) {
                    deltas.add(PixelDelta(idx, old, 0))
                    pixels[idx] = 0
                }
            }
        }
        return deltas
    }

    fun pasteClipboard(
        pixels: IntArray,
        canvasWidth: Int,
        canvasHeight: Int,
        destX: Int,
        destY: Int,
        clipboard: PixelClipboard
    ): List<PixelDelta> {
        val deltas = ArrayList<PixelDelta>()
        for (cy in 0 until clipboard.height) {
            val ty = destY + cy
            if (ty !in 0 until canvasHeight) continue
            for (cx in 0 until clipboard.width) {
                val tx = destX + cx
                if (tx !in 0 until canvasWidth) continue
                val color = clipboard.pixels[cy * clipboard.width + cx]
                if (((color ushr 24) and 0xFF) == 0) continue
                val idx = ty * canvasWidth + tx
                val old = pixels[idx]
                if (old != color) {
                    deltas.add(PixelDelta(idx, old, color))
                    pixels[idx] = color
                }
            }
        }
        return deltas
    }

    fun stampClipboard(
        pixels: IntArray,
        canvasWidth: Int,
        canvasHeight: Int,
        centerX: Int,
        centerY: Int,
        stamp: PixelClipboard,
        symmetry: SymmetryAxis = SymmetryAxis.NONE,
        wrapCoordinates: Boolean = false
    ): List<PixelDelta> {
        val deltas = ArrayList<PixelDelta>()
        val changedIdx = LinkedHashMap<Int, Pair<Int, Int>>()
        val startX = centerX - (stamp.width / 2)
        val startY = centerY - (stamp.height / 2)
        val symPoints = ArrayList<Int>(4)

        for (cy in 0 until stamp.height) {
            for (cx in 0 until stamp.width) {
                val color = stamp.pixels[cy * stamp.width + cx]
                if (((color ushr 24) and 0xFF) < 16) continue
                symPoints.clear()
                appendSymmetryPoints(
                    x = startX + cx,
                    y = startY + cy,
                    w = canvasWidth,
                    h = canvasHeight,
                    symmetry = symmetry,
                    out = symPoints,
                    wrapCoordinates = wrapCoordinates
                )
                for (idx in symPoints) {
                    val original = changedIdx[idx]?.first ?: pixels[idx]
                    if (original != color || pixels[idx] != color) {
                        changedIdx[idx] = original to color
                        pixels[idx] = color
                    }
                }
            }
        }
        for ((idx, pair) in changedIdx) {
            if (pair.first != pair.second) {
                deltas.add(PixelDelta(idx, pair.first, pair.second))
            }
        }
        return deltas
    }

    fun replaceColor(
        pixels: IntArray,
        targetArgb: Int,
        replacementArgb: Int,
        width: Int = 0,
        region: PixelSelectionRect? = null
    ): List<PixelDelta> {
        val targetOpaque = ((targetArgb ushr 24) and 0xFF) >= 16
        val targetRgb = targetArgb and 0x00FFFFFF
        if (targetArgb == replacementArgb) return emptyList()

        val deltas = ArrayList<PixelDelta>()
        if (region != null && width > 0) {
            val height = pixels.size / width
            val endX = (region.x + region.width).coerceAtMost(width)
            val endY = (region.y + region.height).coerceAtMost(height)
            for (y in region.y.coerceAtLeast(0) until endY) {
                for (x in region.x.coerceAtLeast(0) until endX) {
                    val idx = y * width + x
                    val cur = pixels[idx]
                    val matches = if (targetOpaque) {
                        (((cur ushr 24) and 0xFF) >= 16) && ((cur and 0x00FFFFFF) == targetRgb)
                    } else {
                        cur == targetArgb
                    }
                    if (matches && cur != replacementArgb) {
                        deltas.add(PixelDelta(idx, cur, replacementArgb))
                        pixels[idx] = replacementArgb
                    }
                }
            }
        } else {
            for (i in pixels.indices) {
                val cur = pixels[i]
                val matches = if (targetOpaque) {
                    (((cur ushr 24) and 0xFF) >= 16) && ((cur and 0x00FFFFFF) == targetRgb)
                } else {
                    cur == targetArgb
                }
                if (matches && cur != replacementArgb) {
                    deltas.add(PixelDelta(i, cur, replacementArgb))
                    pixels[i] = replacementArgb
                }
            }
        }
        return deltas
    }

    fun flipRegion(
        pixels: IntArray,
        canvasWidth: Int,
        rect: PixelSelectionRect,
        horizontal: Boolean
    ): List<PixelDelta> {
        val snap = copyRegion(pixels, canvasWidth, rect)
        val deltas = ArrayList<PixelDelta>()
        for (ry in 0 until rect.height) {
            for (rx in 0 until rect.width) {
                val srcRx = if (horizontal) rect.width - 1 - rx else rx
                val srcRy = if (horizontal) ry else rect.height - 1 - ry
                val newColor = snap.pixels[srcRy * rect.width + srcRx]
                val idx = (rect.y + ry) * canvasWidth + (rect.x + rx)
                val oldColor = pixels[idx]
                if (oldColor != newColor) {
                    deltas.add(PixelDelta(idx, oldColor, newColor))
                    pixels[idx] = newColor
                }
            }
        }
        return deltas
    }

    fun rotateRegion90Cw(
        pixels: IntArray,
        canvasWidth: Int,
        canvasHeight: Int,
        rect: PixelSelectionRect
    ): List<PixelDelta> {
        val snap = copyRegion(pixels, canvasWidth, rect)
        val deltas = ArrayList<PixelDelta>()
        val changedIdx = LinkedHashMap<Int, Pair<Int, Int>>()

        // Clear source region first
        for (ry in 0 until rect.height) {
            for (rx in 0 until rect.width) {
                val idx = (rect.y + ry) * canvasWidth + (rect.x + rx)
                changedIdx[idx] = pixels[idx] to 0
                pixels[idx] = 0
            }
        }

        val cx = rect.x + rect.width / 2f
        val cy = rect.y + rect.height / 2f
        val rotatedW = rect.height
        val rotatedH = rect.width
        val destOriginX = round(cx - rotatedW / 2f).toInt()
        val destOriginY = round(cy - rotatedH / 2f).toInt()

        for (ry in 0 until rect.height) {
            for (rx in 0 until rect.width) {
                val color = snap.pixels[ry * rect.width + rx]
                val newRx = rect.height - 1 - ry
                val newRy = rx
                val tx = destOriginX + newRx
                val ty = destOriginY + newRy
                if (tx in 0 until canvasWidth && ty in 0 until canvasHeight) {
                    val idx = ty * canvasWidth + tx
                    val original = changedIdx[idx]?.first ?: pixels[idx]
                    changedIdx[idx] = original to color
                    pixels[idx] = color
                }
            }
        }

        for ((idx, pair) in changedIdx) {
            if (pair.first != pair.second) {
                deltas.add(PixelDelta(idx, pair.first, pair.second))
            }
        }
        return deltas
    }

    fun scaleClipboardNearest(
        clipboard: PixelClipboard,
        newWidth: Int,
        newHeight: Int
    ): PixelClipboard {
        val dstW = newWidth.coerceAtLeast(1)
        val dstH = newHeight.coerceAtLeast(1)
        if (dstW == clipboard.width && dstH == clipboard.height) return clipboard
        val out = IntArray(dstW * dstH)
        for (y in 0 until dstH) {
            val srcY = ((y * clipboard.height) / dstH).coerceIn(0, clipboard.height - 1)
            for (x in 0 until dstW) {
                val srcX = ((x * clipboard.width) / dstW).coerceIn(0, clipboard.width - 1)
                out[y * dstW + x] = clipboard.pixels[srcY * clipboard.width + srcX]
            }
        }
        return PixelClipboard(dstW, dstH, out)
    }

    fun generatePixelOutline(
        pixels: IntArray,
        width: Int,
        height: Int,
        outlineColor: Int,
        region: PixelSelectionRect? = null,
        includeDiagonals: Boolean = false
    ): List<PixelDelta> {
        val snap = pixels.copyOf()
        val deltas = ArrayList<PixelDelta>()
        val startX = region?.x ?: 0
        val endX = if (region != null) (region.x + region.width).coerceAtMost(width) else width
        val startY = region?.y ?: 0
        val endY = if (region != null) (region.y + region.height).coerceAtMost(height) else height

        for (y in startY until endY) {
            for (x in startX until endX) {
                val idx = y * width + x
                if (((snap[idx] ushr 24) and 0xFF) >= 64) continue

                var touches =
                    (x > 0 && ((snap[idx - 1] ushr 24) and 0xFF) >= 64) ||
                    (x < width - 1 && ((snap[idx + 1] ushr 24) and 0xFF) >= 64) ||
                    (y > 0 && ((snap[idx - width] ushr 24) and 0xFF) >= 64) ||
                    (y < height - 1 && ((snap[idx + width] ushr 24) and 0xFF) >= 64)

                if (!touches && includeDiagonals) {
                    touches =
                        (x > 0 && y > 0 && ((snap[idx - width - 1] ushr 24) and 0xFF) >= 64) ||
                        (x < width - 1 && y > 0 && ((snap[idx - width + 1] ushr 24) and 0xFF) >= 64) ||
                        (x > 0 && y < height - 1 && ((snap[idx + width - 1] ushr 24) and 0xFF) >= 64) ||
                        (x < width - 1 && y < height - 1 && ((snap[idx + width + 1] ushr 24) and 0xFF) >= 64)
                }

                if (touches && pixels[idx] != outlineColor) {
                    deltas.add(PixelDelta(idx, pixels[idx], outlineColor))
                    pixels[idx] = outlineColor
                }
            }
        }
        return deltas
    }

    fun generateChromaticOutline(
        pixels: IntArray,
        width: Int,
        height: Int,
        region: PixelSelectionRect? = null
    ): List<PixelDelta> {
        val snap = pixels.copyOf()
        val deltas = ArrayList<PixelDelta>()
        val startX = region?.x ?: 0
        val endX = if (region != null) (region.x + region.width).coerceAtMost(width) else width
        val startY = region?.y ?: 0
        val endY = if (region != null) (region.y + region.height).coerceAtMost(height) else height
        val hsv = FloatArray(3)

        for (y in startY until endY) {
            for (x in startX until endX) {
                val idx = y * width + x
                if (((snap[idx] ushr 24) and 0xFF) >= 64) continue

                val neighbor = when {
                    x > 0 && ((snap[idx - 1] ushr 24) and 0xFF) >= 64 -> snap[idx - 1]
                    x < width - 1 && ((snap[idx + 1] ushr 24) and 0xFF) >= 64 -> snap[idx + 1]
                    y > 0 && ((snap[idx - width] ushr 24) and 0xFF) >= 64 -> snap[idx - width]
                    y < height - 1 && ((snap[idx + width] ushr 24) and 0xFF) >= 64 -> snap[idx + width]
                    else -> 0
                }
                if (neighbor != 0) {
                    Color.colorToHSV(neighbor, hsv)
                    hsv[0] = (hsv[0] + 18f) % 360f
                    hsv[1] = (hsv[1] * 1.15f + 0.08f).coerceIn(0f, 1f)
                    hsv[2] = (hsv[2] * 0.36f).coerceIn(0.08f, 0.42f)
                    val contourColor = Color.HSVToColor(hsv)
                    if (pixels[idx] != contourColor) {
                        deltas.add(PixelDelta(idx, pixels[idx], contourColor))
                        pixels[idx] = contourColor
                    }
                }
            }
        }
        return deltas
    }

    fun generateDropShadow(
        pixels: IntArray,
        width: Int,
        height: Int,
        dx: Int = 1,
        dy: Int = 1,
        shadowColor: Int = Color.argb(120, 12, 16, 32),
        region: PixelSelectionRect? = null
    ): List<PixelDelta> {
        val snap = pixels.copyOf()
        val deltas = ArrayList<PixelDelta>()
        val startX = region?.x ?: 0
        val endX = if (region != null) (region.x + region.width).coerceAtMost(width) else width
        val startY = region?.y ?: 0
        val endY = if (region != null) (region.y + region.height).coerceAtMost(height) else height

        for (y in startY until endY) {
            for (x in startX until endX) {
                val srcX = x - dx
                val srcY = y - dy
                if (srcX !in 0 until width || srcY !in 0 until height) continue
                val destIdx = y * width + x
                if (((snap[destIdx] ushr 24) and 0xFF) >= 32) continue
                val srcAlpha = (snap[srcY * width + srcX] ushr 24) and 0xFF
                if (srcAlpha >= 64 && pixels[destIdx] != shadowColor) {
                    deltas.add(PixelDelta(destIdx, pixels[destIdx], shadowColor))
                    pixels[destIdx] = shadowColor
                }
            }
        }
        return deltas
    }

    /**
     * Cleans isolated 1px orphan noise specks (pixels with zero opaque cardinal neighbors)
     * and L-junction staircase jaggies inside diagonals while preserving silhouette continuity.
     */
    fun cleanupPixelJaggies(
        pixels: IntArray,
        width: Int,
        height: Int,
        region: PixelSelectionRect? = null
    ): List<PixelDelta> {
        val snap = pixels.copyOf()
        val deltas = ArrayList<PixelDelta>()
        val startX = region?.x ?: 0
        val endX = if (region != null) (region.x + region.width).coerceAtMost(width) else width
        val startY = region?.y ?: 0
        val endY = if (region != null) (region.y + region.height).coerceAtMost(height) else height

        fun isOpaque(x: Int, y: Int): Boolean {
            if (x !in 0 until width || y !in 0 until height) return false
            return ((snap[y * width + x] ushr 24) and 0xFF) >= 64
        }

        for (y in startY until endY) {
            for (x in startX until endX) {
                val idx = y * width + x
                if (!isOpaque(x, y)) continue
                val l = isOpaque(x - 1, y)
                val r = isOpaque(x + 1, y)
                val u = isOpaque(x, y - 1)
                val d = isOpaque(x, y + 1)
                val cardinalCount = (if (l) 1 else 0) + (if (r) 1 else 0) + (if (u) 1 else 0) + (if (d) 1 else 0)

                val ul = isOpaque(x - 1, y - 1)
                val ur = isOpaque(x + 1, y - 1)
                val dl = isOpaque(x - 1, y + 1)
                val dr = isOpaque(x + 1, y + 1)
                val diagCount = (if (ul) 1 else 0) + (if (ur) 1 else 0) + (if (dl) 1 else 0) + (if (dr) 1 else 0)

                val isOrphanSpeck = cardinalCount == 0 && diagCount == 0
                val isLCornerJaggie =
                    (u && r && !d && !l && !ur && dl && snap[idx] == snap[(y - 1) * width + x] && snap[idx] == snap[y * width + (x + 1)]) ||
                    (u && l && !d && !r && !ul && dr && snap[idx] == snap[(y - 1) * width + x] && snap[idx] == snap[y * width + (x - 1)]) ||
                    (d && r && !u && !l && !dr && ul && snap[idx] == snap[(y + 1) * width + x] && snap[idx] == snap[y * width + (x + 1)]) ||
                    (d && l && !u && !r && !dl && ur && snap[idx] == snap[(y + 1) * width + x] && snap[idx] == snap[y * width + (x - 1)])

                if (isOrphanSpeck || isLCornerJaggie) {
                    if (pixels[idx] != 0) {
                        deltas.add(PixelDelta(idx, pixels[idx], 0))
                        pixels[idx] = 0
                    }
                }
            }
        }
        return deltas
    }

    fun hueShiftRegion(
        pixels: IntArray,
        width: Int,
        deltaDegrees: Float,
        region: PixelSelectionRect? = null
    ): List<PixelDelta> {
        val deltas = ArrayList<PixelDelta>()
        val hsv = FloatArray(3)
        val height = if (width > 0) pixels.size / width else 0
        val startX = region?.x ?: 0
        val endX = if (region != null) (region.x + region.width).coerceAtMost(width) else width
        val startY = region?.y ?: 0
        val endY = if (region != null) (region.y + region.height).coerceAtMost(height) else height

        for (y in startY until endY) {
            for (x in startX until endX) {
                val idx = y * width + x
                val cur = pixels[idx]
                val alpha = (cur ushr 24) and 0xFF
                if (alpha < 16) continue
                Color.colorToHSV(cur, hsv)
                if (hsv[1] < 0.06f) continue
                hsv[0] = ((hsv[0] + deltaDegrees) % 360f + 360f) % 360f
                val shifted = Color.HSVToColor(alpha, hsv)
                if (shifted != cur) {
                    deltas.add(PixelDelta(idx, cur, shifted))
                    pixels[idx] = shifted
                }
            }
        }
        return deltas
    }

    fun remapToPalette(
        pixels: IntArray,
        width: Int,
        height: Int,
        palette: List<Int>,
        region: PixelSelectionRect? = null,
        ditherPattern: BayerPattern = BayerPattern.NONE,
        ditherSpread: Float = 36f
    ): List<PixelDelta> {
        if (palette.isEmpty()) return emptyList()
        val paletteArr = palette.toIntArray()
        val deltas = ArrayList<PixelDelta>()
        val targetPixels = if (ditherPattern != BayerPattern.NONE) {
            PaletteQuantizer.applyBayerDitheringWithPattern(
                pixelBuffer = pixels,
                width = width,
                height = height,
                palette = paletteArr,
                pattern = ditherPattern,
                ditherSpread = ditherSpread
            )
        } else null

        val startX = region?.x ?: 0
        val endX = if (region != null) (region.x + region.width).coerceAtMost(width) else width
        val startY = region?.y ?: 0
        val endY = if (region != null) (region.y + region.height).coerceAtMost(height) else height

        for (y in startY until endY) {
            for (x in startX until endX) {
                val idx = y * width + x
                val cur = pixels[idx]
                if (((cur ushr 24) and 0xFF) < 64) continue
                val snapped = targetPixels?.get(idx) ?: PaletteQuantizer.findNearestColor(
                    Color.red(cur),
                    Color.green(cur),
                    Color.blue(cur),
                    paletteArr
                )
                if (snapped != cur) {
                    deltas.add(PixelDelta(idx, cur, snapped))
                    pixels[idx] = snapped
                }
            }
        }
        return deltas
    }

    private fun appendSymmetryPoints(
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        symmetry: SymmetryAxis,
        out: MutableCollection<Int>,
        wrapCoordinates: Boolean = false
    ) {
        fun addPoint(px: Int, py: Int) {
            if (wrapCoordinates && w > 0 && h > 0) {
                val wx = ((px % w) + w) % w
                val wy = ((py % h) + h) % h
                out.add(wy * w + wx)
            } else if (px in 0 until w && py in 0 until h) {
                out.add(py * w + px)
            }
        }
        addPoint(x, y)
        val mx = w - 1 - x
        val my = h - 1 - y
        when (symmetry) {
            SymmetryAxis.NONE -> Unit
            SymmetryAxis.X -> addPoint(mx, y)
            SymmetryAxis.Y -> addPoint(x, my)
            SymmetryAxis.XY -> {
                addPoint(mx, y)
                addPoint(x, my)
                addPoint(mx, my)
            }
        }
    }

    fun floodFill(
        pixels: IntArray,
        startX: Int,
        startY: Int,
        width: Int,
        height: Int,
        fillColor: Int,
        wrapCoordinates: Boolean = false
    ): List<PixelDelta> {
        if (width <= 0 || height <= 0) return emptyList()
        val sx = if (wrapCoordinates) ((startX % width) + width) % width else startX
        val sy = if (wrapCoordinates) ((startY % height) + height) % height else startY
        if (sx !in 0 until width || sy !in 0 until height) return emptyList()
        val startIdx = sy * width + sx
        val targetColor = pixels[startIdx]
        if (targetColor == fillColor) return emptyList()

        val queue = ArrayDeque<Int>()
        val visited = BooleanArray(pixels.size)
        val deltas = ArrayList<PixelDelta>()

        queue.addLast(startIdx)
        visited[startIdx] = true

        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            val x = idx % width
            val y = idx / width

            deltas.add(PixelDelta(idx, pixels[idx], fillColor))
            pixels[idx] = fillColor

            fun tryEnqueue(nx: Int, ny: Int) {
                val wx = if (wrapCoordinates) ((nx % width) + width) % width else nx
                val wy = if (wrapCoordinates) ((ny % height) + height) % height else ny
                if (wx !in 0 until width || wy !in 0 until height) return
                val nIdx = wy * width + wx
                if (!visited[nIdx] && pixels[nIdx] == targetColor) {
                    visited[nIdx] = true
                    queue.addLast(nIdx)
                }
            }
            tryEnqueue(x - 1, y)
            tryEnqueue(x + 1, y)
            tryEnqueue(x, y - 1)
            tryEnqueue(x, y + 1)
        }
        return deltas
    }

    fun shiftPixels(
        sourcePixels: IntArray,
        width: Int,
        height: Int,
        dx: Int,
        dy: Int,
        wrapCoordinates: Boolean = false
    ): IntArray {
        val moved = IntArray(width * height)
        if (width <= 0 || height <= 0) return moved
        for (y in 0 until height) {
            val destY = if (wrapCoordinates) ((y + dy) % height + height) % height else y + dy
            if (destY !in 0 until height) continue
            for (x in 0 until width) {
                val destX = if (wrapCoordinates) ((x + dx) % width + width) % width else x + dx
                if (destX !in 0 until width) continue
                moved[destY * width + destX] = sourcePixels[y * width + x]
            }
        }
        return moved
    }

    fun resizePixels(
        sourcePixels: IntArray,
        oldW: Int,
        oldH: Int,
        newW: Int,
        newH: Int,
        anchor: CanvasAnchor
    ): IntArray {
        val w = newW.coerceAtLeast(1)
        val h = newH.coerceAtLeast(1)
        val out = IntArray(w * h)
        val offsetX = when (anchor) {
            CanvasAnchor.TOP_LEFT -> 0
            CanvasAnchor.CENTER -> (w - oldW) / 2
        }
        val offsetY = when (anchor) {
            CanvasAnchor.TOP_LEFT -> 0
            CanvasAnchor.CENTER -> (h - oldH) / 2
        }
        for (sy in 0 until oldH) {
            val dy = sy + offsetY
            if (dy !in 0 until h) continue
            for (sx in 0 until oldW) {
                val dx = sx + offsetX
                if (dx !in 0 until w) continue
                out[dy * w + dx] = sourcePixels[sy * oldW + sx]
            }
        }
        return out
    }

    fun findContentBounds(
        frames: List<SpriteFrame>,
        width: Int,
        height: Int
    ): PixelSelectionRect? {
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        for (frame in frames) {
            for (layer in frame.layers) {
                for (y in 0 until height) {
                    val rowOff = y * width
                    for (x in 0 until width) {
                        val px = layer.pixels.getOrNull(rowOff + x) ?: 0
                        if (((px ushr 24) and 0xFF) >= 16) {
                            if (x < minX) minX = x
                            if (x > maxX) maxX = x
                            if (y < minY) minY = y
                            if (y > maxY) maxY = y
                        }
                    }
                }
            }
        }
        if (maxX < minX || maxY < minY) return null
        return PixelSelectionRect(
            x = minX,
            y = minY,
            width = (maxX - minX + 1).coerceAtLeast(1),
            height = (maxY - minY + 1).coerceAtLeast(1)
        )
    }

    fun cropPixels(
        sourcePixels: IntArray,
        oldW: Int,
        rect: PixelSelectionRect
    ): IntArray = copyRegion(sourcePixels, oldW, rect).pixels

    fun sampleCompositeColor(layers: List<PixelLayer>, x: Int, y: Int, width: Int): Int? {
        val idx = y * width + x
        for (i in layers.indices.reversed()) {
            val layer = layers[i]
            if (!layer.visible) continue
            val c = layer.pixels.getOrNull(idx) ?: 0
            if (c != 0) return c
        }
        return null
    }

    fun compositeLayers(
        layers: List<PixelLayer>,
        width: Int,
        height: Int,
        target: Bitmap? = null,
        palette: List<Int> = emptyList()
    ): Bitmap {
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        val out = target ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val dstPixels = IntArray(w * h)
        val paletteArray = if (palette.isNotEmpty()) palette.toIntArray() else null

        for (layer in layers) {
            if (!layer.visible || layer.opacity <= 0f) continue
            val op = layer.opacity.coerceIn(0f, 1f)
            val layerPixels = if (layer.bayerPattern != BayerPattern.NONE && paletteArray != null) {
                PaletteQuantizer.applyBayerDitheringWithPattern(
                    pixelBuffer = layer.pixels,
                    width = w,
                    height = h,
                    palette = paletteArray,
                    pattern = layer.bayerPattern,
                    ditherSpread = layer.bayerSpread
                )
            } else {
                layer.pixels
            }

            val limit = min(dstPixels.size, layerPixels.size)
            for (i in 0 until limit) {
                val src = layerPixels[i]
                val saRaw = (src ushr 24) and 0xFF
                if (saRaw == 0) continue
                val sa = ((saRaw * op) / 255f).coerceIn(0f, 1f)
                if (sa <= 0f) continue

                val sr = (src ushr 16) and 0xFF
                val sg = (src ushr 8) and 0xFF
                val sb = src and 0xFF

                val dst = dstPixels[i]
                val daRaw = (dst ushr 24) and 0xFF
                if (daRaw == 0) {
                    val outA = (sa * 255f).roundToInt().coerceIn(0, 255)
                    dstPixels[i] = (outA shl 24) or (sr shl 16) or (sg shl 8) or sb
                    continue
                }

                val dr = (dst ushr 16) and 0xFF
                val dg = (dst ushr 8) and 0xFF
                val db = dst and 0xFF

                val blendedR: Float
                val blendedG: Float
                val blendedB: Float
                when (layer.blendMode) {
                    LayerBlendMode.NORMAL -> {
                        blendedR = sr.toFloat()
                        blendedG = sg.toFloat()
                        blendedB = sb.toFloat()
                    }
                    LayerBlendMode.MULTIPLY -> {
                        blendedR = (dr * sr) / 255f
                        blendedG = (dg * sg) / 255f
                        blendedB = (db * sb) / 255f
                    }
                    LayerBlendMode.SCREEN -> {
                        blendedR = 255f - ((255f - dr) * (255f - sr)) / 255f
                        blendedG = 255f - ((255f - dg) * (255f - sg)) / 255f
                        blendedB = 255f - ((255f - db) * (255f - sb)) / 255f
                    }
                    LayerBlendMode.ADD -> {
                        blendedR = (dr + sr).coerceAtMost(255).toFloat()
                        blendedG = (dg + sg).coerceAtMost(255).toFloat()
                        blendedB = (db + sb).coerceAtMost(255).toFloat()
                    }
                }

                val da = daRaw / 255f
                val outA = (sa + da * (1f - sa)).coerceIn(0f, 1f)
                val outR = ((blendedR * sa + dr * (1f - sa))).roundToInt().coerceIn(0, 255)
                val outG = ((blendedG * sa + dg * (1f - sa))).roundToInt().coerceIn(0, 255)
                val outB = ((blendedB * sa + db * (1f - sa))).roundToInt().coerceIn(0, 255)
                val finalA = (outA * 255f).roundToInt().coerceIn(0, 255)
                dstPixels[i] = (finalA shl 24) or (outR shl 16) or (outG shl 8) or outB
            }
        }
        out.setPixels(dstPixels, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Classic EPX / Scale2x pixel-art upscaler that smooths 1px diagonal corners
     * without introducing color gradients or alpha blur.
     */
    fun scale2xBuffer(src: IntArray, w: Int, h: Int): IntArray {
        val outW = w * 2
        val outH = h * 2
        val out = IntArray(outW * outH)
        fun sample(x: Int, y: Int): Int {
            val cx = x.coerceIn(0, w - 1)
            val cy = y.coerceIn(0, h - 1)
            return src[cy * w + cx]
        }
        for (y in 0 until h) {
            for (x in 0 until w) {
                val p = sample(x, y)
                val a = sample(x, y - 1)
                val b = sample(x + 1, y)
                val c = sample(x - 1, y)
                val d = sample(x, y + 1)

                val p1 = if (c == a && c != d && a != b) a else p
                val p2 = if (a == b && a != c && b != d) b else p
                val p3 = if (d == c && d != b && c != a) c else p
                val p4 = if (b == d && b != a && d != c) d else p

                val ox = x * 2
                val oy = y * 2
                out[oy * outW + ox] = p1
                out[oy * outW + (ox + 1)] = p2
                out[(oy + 1) * outW + ox] = p3
                out[(oy + 1) * outW + (ox + 1)] = p4
            }
        }
        return out
    }

    fun scale2xBitmap(source: Bitmap): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val up = scale2xBuffer(src, w, h)
        return Bitmap.createBitmap(up, w * 2, h * 2, Bitmap.Config.ARGB_8888)
    }

    fun scaleBitmapForExport(source: Bitmap, scale: SpriteExportScale): Bitmap = when (scale) {
        SpriteExportScale.SCALE_1X -> source.copy(Bitmap.Config.ARGB_8888, false)
        SpriteExportScale.SCALE_2X -> Bitmap.createScaledBitmap(source, source.width * 2, source.height * 2, false)
        SpriteExportScale.SCALE_4X -> Bitmap.createScaledBitmap(source, source.width * 4, source.height * 4, false)
        SpriteExportScale.SCALE2X_EPX -> scale2xBitmap(source)
    }

    /**
     * RotSprite rotation: edge-preserving 4x Scale2x upscale before inverse nearest-neighbor
     * rotation back to the target pixel grid so crisp pixel edges survive arbitrary angles.
     */
    fun rotSpriteRotate(
        clip: PixelClipboard,
        angleDegrees: Float
    ): PixelClipboard {
        val normAngle = ((angleDegrees % 360f) + 360f) % 360f
        if (normAngle < 0.5f || normAngle > 359.5f) {
            return PixelClipboard(clip.width, clip.height, clip.pixels.copyOf())
        }
        val up2 = scale2xBuffer(clip.pixels, clip.width, clip.height)
        val w2 = clip.width * 2
        val h2 = clip.height * 2
        val up4 = scale2xBuffer(up2, w2, h2)
        val w4 = w2 * 2
        val h4 = h2 * 2

        val rad = Math.toRadians(normAngle.toDouble())
        val cosA = cos(rad)
        val sinA = sin(rad)
        val absCos = abs(cosA)
        val absSin = abs(sinA)

        val dstW = (clip.width * absCos + clip.height * absSin).roundToInt().coerceIn(clip.width, max(clip.width, clip.height) * 2)
        val dstH = (clip.width * absSin + clip.height * absCos).roundToInt().coerceIn(clip.height, max(clip.width, clip.height) * 2)
        val out = IntArray(dstW * dstH)

        val srcCx = clip.width / 2.0
        val srcCy = clip.height / 2.0
        val dstCx = dstW / 2.0
        val dstCy = dstH / 2.0

        for (y in 0 until dstH) {
            val dy = (y + 0.5) - dstCy
            for (x in 0 until dstW) {
                val dx = (x + 0.5) - dstCx
                val sx = (dx * cosA + dy * sinA + srcCx)
                val sy = (-dx * sinA + dy * cosA + srcCy)
                val hx = (sx * 4.0).toInt()
                val hy = (sy * 4.0).toInt()
                if (hx in 0 until w4 && hy in 0 until h4) {
                    out[y * dstW + x] = up4[hy * w4 + hx]
                }
            }
        }
        return PixelClipboard(dstW, dstH, out)
    }

    fun sliceBitmapToFrames(
        source: Bitmap,
        tileWidth: Int,
        tileHeight: Int,
        skipEmpty: Boolean = true,
        maxFrames: Int = 64
    ): List<IntArray> {
        val safeW = tileWidth.coerceIn(4, 128)
        val safeH = tileHeight.coerceIn(4, 128)
        val cols = (source.width / safeW).coerceAtLeast(1)
        val rows = (source.height / safeH).coerceAtLeast(1)
        val frames = ArrayList<IntArray>()

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (frames.size >= maxFrames) return frames
                val srcX = c * safeW
                val srcY = r * safeH
                val cropW = (source.width - srcX).coerceAtMost(safeW)
                val cropH = (source.height - srcY).coerceAtMost(safeH)
                if (cropW <= 0 || cropH <= 0) continue

                val cellPixels = IntArray(safeW * safeH)
                val rawCell = IntArray(cropW * cropH)
                source.getPixels(rawCell, 0, cropW, srcX, srcY, cropW, cropH)
                var hasOpaque = false
                for (py in 0 until cropH) {
                    for (px in 0 until cropW) {
                        val argb = rawCell[py * cropW + px]
                        if (((argb ushr 24) and 0xFF) >= 16) hasOpaque = true
                        cellPixels[py * safeW + px] = argb
                    }
                }
                if (!skipEmpty || hasOpaque) {
                    frames.add(cellPixels)
                }
            }
        }
        return frames
    }
}
