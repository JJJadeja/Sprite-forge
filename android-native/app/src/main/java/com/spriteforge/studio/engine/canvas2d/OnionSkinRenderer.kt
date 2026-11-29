package com.spriteforge.studio.engine.canvas2d

import android.graphics.Bitmap
import android.graphics.Color
import com.spriteforge.studio.domain.model.SpriteFrame
import kotlin.math.roundToInt

data class OnionSkinGhost(
    val bitmap: Bitmap,
    val alpha: Float,
    val isForward: Boolean,
    val distance: Int
)

object OnionSkinRenderer {

    fun buildAdjacentComposite(
        frames: List<SpriteFrame>,
        targetIndex: Int,
        width: Int,
        height: Int,
        palette: List<Int> = emptyList()
    ): Bitmap? {
        val frame = frames.getOrNull(targetIndex) ?: return null
        return PixelRasterizer.compositeLayers(
            layers = frame.layers,
            width = width,
            height = height,
            palette = palette
        )
    }

    fun buildOnionGhosts(
        frames: List<SpriteFrame>,
        activeIndex: Int,
        width: Int,
        height: Int,
        settings: OnionSkinSettings,
        palette: List<Int> = emptyList()
    ): Pair<List<OnionSkinGhost>, List<OnionSkinGhost>> {
        if (!settings.enabled || frames.isEmpty()) {
            return emptyList<OnionSkinGhost>() to emptyList()
        }

        val safe = settings.clamped()
        val backwardGhosts = ArrayList<OnionSkinGhost>(safe.backwardFrameRange)
        val forwardGhosts = ArrayList<OnionSkinGhost>(safe.forwardFrameRange)

        for (dist in safe.backwardFrameRange downTo 1) {
            val targetIdx = activeIndex - dist
            if (targetIdx !in frames.indices) continue
            val alpha = safe.opacityForOffset(dist, isForward = false)
            if (alpha <= 0f) continue
            val rawBmp = buildAdjacentComposite(frames, targetIdx, width, height, palette) ?: continue
            val bmp = if (safe.tintColorsEnabled) {
                val tint = if (dist == 1) 0xFF38BDF8.toInt() else 0xFF818CF8.toInt()
                tintOnionBitmap(rawBmp, tint)
            } else {
                rawBmp
            }
            backwardGhosts.add(
                OnionSkinGhost(
                    bitmap = bmp,
                    alpha = alpha,
                    isForward = false,
                    distance = dist
                )
            )
        }

        for (dist in safe.forwardFrameRange downTo 1) {
            val targetIdx = activeIndex + dist
            if (targetIdx !in frames.indices) continue
            val alpha = safe.opacityForOffset(dist, isForward = true)
            if (alpha <= 0f) continue
            val rawBmp = buildAdjacentComposite(frames, targetIdx, width, height, palette) ?: continue
            val bmp = if (safe.tintColorsEnabled) {
                val tint = if (dist == 1) 0xFF34D399.toInt() else 0xFFF59E0B.toInt()
                tintOnionBitmap(rawBmp, tint)
            } else {
                rawBmp
            }
            forwardGhosts.add(
                OnionSkinGhost(
                    bitmap = bmp,
                    alpha = alpha,
                    isForward = true,
                    distance = dist
                )
            )
        }

        return backwardGhosts to forwardGhosts
    }

    private fun tintOnionBitmap(source: Bitmap, tintColor: Int): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val tr = Color.red(tintColor)
        val tg = Color.green(tintColor)
        val tb = Color.blue(tintColor)
        for (i in pixels.indices) {
            val argb = pixels[i]
            val a = Color.alpha(argb)
            if (a == 0) continue
            val r = (Color.red(argb) * 0.35f + tr * 0.65f).roundToInt().coerceIn(0, 255)
            val g = (Color.green(argb) * 0.35f + tg * 0.65f).roundToInt().coerceIn(0, 255)
            val b = (Color.blue(argb) * 0.35f + tb * 0.65f).roundToInt().coerceIn(0, 255)
            pixels[i] = Color.argb(a, r, g, b)
        }
        source.setPixels(pixels, 0, w, 0, 0, w, h)
        return source
    }
}
