package com.spriteforge.studio.engine.filters

import android.graphics.Bitmap
import android.graphics.Color
import java.util.PriorityQueue

object MedianCutQuantizer {

    private class ColorBox(val colors: IntArray) {
        var rMin = 255; var rMax = 0
        var gMin = 255; var gMax = 0
        var bMin = 255; var bMax = 0

        init {
            for (c in colors) {
                val r = Color.red(c); val g = Color.green(c); val b = Color.blue(c)
                if (r < rMin) rMin = r; if (r > rMax) rMax = r
                if (g < gMin) gMin = g; if (g > gMax) gMax = g
                if (b < bMin) bMin = b; if (b > bMax) bMax = b
            }
        }

        val volume: Int get() = (rMax - rMin + 1) * (gMax - gMin + 1) * (bMax - bMin + 1)

        fun split(): Pair<ColorBox, ColorBox>? {
            if (colors.size < 2) return null
            val rSpan = rMax - rMin
            val gSpan = gMax - gMin
            val bSpan = bMax - bMin

            val sorted = when {
                rSpan >= gSpan && rSpan >= bSpan -> colors.sortedBy { Color.red(it) }
                gSpan >= rSpan && gSpan >= bSpan -> colors.sortedBy { Color.green(it) }
                else -> colors.sortedBy { Color.blue(it) }
            }.toIntArray()

            val mid = sorted.size / 2
            return ColorBox(sorted.copyOfRange(0, mid)) to
                ColorBox(sorted.copyOfRange(mid, sorted.size))
        }

        fun averageColor(): Int {
            var rSum = 0L; var gSum = 0L; var bSum = 0L
            for (c in colors) {
                rSum += Color.red(c)
                gSum += Color.green(c)
                bSum += Color.blue(c)
            }
            val n = colors.size.coerceAtLeast(1)
            return Color.rgb((rSum / n).toInt(), (gSum / n).toInt(), (bSum / n).toInt())
        }
    }

    fun extractPalette(source: Bitmap, targetColors: Int = 16): List<Int> {
        val pixels = IntArray(source.width * source.height)
        source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)

        val opaque = pixels.filter { Color.alpha(it) >= 128 }.distinct().toIntArray()
        if (opaque.isEmpty()) return emptyList()
        if (opaque.size <= targetColors) return opaque.toList()

        val queue = PriorityQueue<ColorBox>(compareByDescending { it.volume })
        queue.add(ColorBox(opaque))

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
        return queue.map { it.averageColor() }
    }
}
