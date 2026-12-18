package com.spriteforge.studio.engine.filters

import android.graphics.Bitmap
import android.graphics.Color
import java.util.PriorityQueue
import kotlin.math.max

object MedianCutQuantizer {

    private class WeightedColor(
        val r: Int,
        val g: Int,
        val b: Int,
        val weight: Int
    ) {
        val rgb: Int get() = Color.rgb(r, g, b)
    }

    private class ColorBox(val items: List<WeightedColor>) {
        var rMin = 255; var rMax = 0
        var gMin = 255; var gMax = 0
        var bMin = 255; var bMax = 0
        var totalWeight = 0L

        init {
            for (c in items) {
                if (c.r < rMin) rMin = c.r
                if (c.r > rMax) rMax = c.r
                if (c.g < gMin) gMin = c.g
                if (c.g > gMax) gMax = c.g
                if (c.b < bMin) bMin = c.b
                if (c.b > bMax) bMax = c.b
                totalWeight += c.weight
            }
        }

        val rSpan: Int get() = rMax - rMin
        val gSpan: Int get() = gMax - gMin
        val bSpan: Int get() = bMax - bMin

        val splitScore: Long
            get() {
                val maxSpan = maxOf(rSpan, gSpan, bSpan).toLong()
                return maxSpan * totalWeight
            }

        fun split(): Pair<ColorBox, ColorBox>? {
            if (items.size < 2) return null
            val sorted = when {
                rSpan >= gSpan && rSpan >= bSpan -> items.sortedBy { it.r }
                gSpan >= rSpan && gSpan >= bSpan -> items.sortedBy { it.g }
                else -> items.sortedBy { it.b }
            }

            // Split around cumulative frequency median so large regions keep smooth ramps
            val halfWeight = totalWeight / 2L
            var acc = 0L
            var splitIdx = 1
            for (i in 0 until sorted.lastIndex) {
                acc += sorted[i].weight
                if (acc >= halfWeight) {
                    splitIdx = (i + 1).coerceIn(1, sorted.size - 1)
                    break
                }
            }
            return ColorBox(sorted.subList(0, splitIdx)) to
                ColorBox(sorted.subList(splitIdx, sorted.size))
        }

        fun averageColor(): Int {
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var wSum = 0L
            for (c in items) {
                val w = c.weight.toLong()
                rSum += c.r * w
                gSum += c.g * w
                bSum += c.b * w
                wSum += w
            }
            val n = wSum.coerceAtLeast(1L)
            return Color.rgb((rSum / n).toInt(), (gSum / n).toInt(), (bSum / n).toInt())
        }
    }

    fun extractPalette(source: Bitmap, targetColors: Int = 16): List<Int> {
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) return emptyList()
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val step = max(1, max(w, h) / 160)
        // Aggregate into 6-bit per channel buckets (18-bit key) preserving pixel frequencies
        val rAcc = HashMap<Int, Long>(1024)
        val gAcc = HashMap<Int, Long>(1024)
        val bAcc = HashMap<Int, Long>(1024)
        val wAcc = HashMap<Int, Int>(1024)

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val c = pixels[y * w + x]
                if (Color.alpha(c) >= 128) {
                    val r = Color.red(c)
                    val g = Color.green(c)
                    val b = Color.blue(c)
                    val key = ((r ushr 2) shl 12) or ((g ushr 2) shl 6) or (b ushr 2)
                    rAcc[key] = (rAcc[key] ?: 0L) + r
                    gAcc[key] = (gAcc[key] ?: 0L) + g
                    bAcc[key] = (bAcc[key] ?: 0L) + b
                    wAcc[key] = (wAcc[key] ?: 0) + 1
                }
                x += step
            }
            y += step
        }

        if (wAcc.isEmpty()) return emptyList()

        val weighted = wAcc.entries.map { (key, wt) ->
            WeightedColor(
                r = (rAcc[key]!! / wt).toInt().coerceIn(0, 255),
                g = (gAcc[key]!! / wt).toInt().coerceIn(0, 255),
                b = (bAcc[key]!! / wt).toInt().coerceIn(0, 255),
                weight = wt
            )
        }

        if (weighted.size <= targetColors) {
            return weighted.sortedByDescending { it.weight }.map { it.rgb }
        }

        val queue = PriorityQueue<ColorBox>(compareByDescending { it.splitScore })
        queue.add(ColorBox(weighted))

        while (queue.size < targetColors) {
            val widest = queue.poll() ?: break
            val split = widest.split()
            if (split == null) {
                queue.add(widest)
                break
            }
            queue.add(split.first)
            queue.add(split.second)
        }
        return queue.sortedByDescending { it.totalWeight }.map { it.averageColor() }
    }
}
