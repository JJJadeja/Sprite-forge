package com.spriteforge.studio.engine.canvas2d

import android.graphics.Color
import com.spriteforge.studio.domain.model.FrameJuiceEvent
import com.spriteforge.studio.domain.model.PixelLayer
import com.spriteforge.studio.domain.model.SpriteFrame
import com.spriteforge.studio.engine.audio.ChiptuneSfxPreset
import java.util.UUID
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Engine #1: Finger-Path Puppet Choreographer
 * Records a user's drawn finger stroke across a motion pad and generates pixel-crisp
 * animation keyframes with volume-preserving squash & stretch, motion tilt, smear trails,
 * and automatic velocity-matched 8-bit chiptune SFX triggers.
 */
object FingerPathChoreographer {

    fun choreographFromPath(
        sourceFrame: SpriteFrame,
        width: Int,
        height: Int,
        rawPathNormalized: List<Pair<Float, Float>>,
        frameCount: Int = 6,
        squashStretch: Boolean = true,
        addSmearTrail: Boolean = true,
        autoAttachSfx: Boolean = true
    ): List<SpriteFrame> {
        if (rawPathNormalized.size < 2) return emptyList()
        val count = frameCount.coerceIn(3, 12)

        val base = IntArray(width * height)
        val bmp = PixelRasterizer.compositeLayers(sourceFrame.layers, width, height)
        bmp.getPixels(base, 0, width, 0, 0, width, height)
        bmp.recycle()

        // Resample normalized finger path into `count` equidistant timeline samples
        val cumDist = FloatArray(rawPathNormalized.size)
        for (i in 1 until rawPathNormalized.size) {
            val dx = rawPathNormalized[i].first - rawPathNormalized[i - 1].first
            val dy = rawPathNormalized[i].second - rawPathNormalized[i - 1].second
            cumDist[i] = cumDist[i - 1] + hypot(dx, dy)
        }
        val totalLen = cumDist.last().coerceAtLeast(0.001f)
        val samples = ArrayList<Pair<Float, Float>>(count)
        for (k in 0 until count) {
            val targetD = (k.toFloat() / (count - 1).coerceAtLeast(1)) * totalLen
            var seg = 0
            while (seg < cumDist.lastIndex - 1 && cumDist[seg + 1] < targetD) {
                seg++
            }
            val segLen = (cumDist[seg + 1] - cumDist[seg]).coerceAtLeast(1e-5f)
            val t = ((targetD - cumDist[seg]) / segLen).coerceIn(0f, 1f)
            val sx = rawPathNormalized[seg].first + (rawPathNormalized[seg + 1].first - rawPathNormalized[seg].first) * t
            val sy = rawPathNormalized[seg].second + (rawPathNormalized[seg + 1].second - rawPathNormalized[seg].second) * t
            samples += sx to sy
        }

        val originX = 0.5f
        val originY = 0.5f

        return samples.mapIndexed { idx, (nx, ny) ->
            val prev = samples[(idx - 1).coerceAtLeast(0)]
            val next = samples[(idx + 1).coerceAtMost(samples.lastIndex)]
            val vx = (next.first - prev.first) * width
            val vy = (next.second - prev.second) * height
            val speedPx = hypot(vx, vy)

            val offsetX = ((nx - originX) * width * 0.78f).roundToInt()
            val offsetY = ((ny - originY) * height * 0.78f).roundToInt()

            // Volume-preserving squash & stretch
            val stretchAmt = if (squashStretch) (speedPx * 0.032f).coerceIn(0f, 0.24f) else 0f
            val isHorizontalDom = kotlin.math.abs(vx) >= kotlin.math.abs(vy)
            val scaleX = when {
                !squashStretch -> 1f
                idx == samples.lastIndex && speedPx < 2.2f -> 1.15f // impact squash
                isHorizontalDom -> 1f + stretchAmt
                else -> 1f - stretchAmt * 0.65f
            }
            val scaleY = when {
                !squashStretch -> 1f
                idx == samples.lastIndex && speedPx < 2.2f -> 0.85f // impact squash
                isHorizontalDom -> 1f - stretchAmt * 0.65f
                else -> 1f + stretchAmt
            }

            val transformed = warpSpriteNearest(
                src = base,
                w = width,
                h = height,
                shiftX = offsetX,
                shiftY = offsetY,
                scaleX = scaleX,
                scaleY = scaleY,
                angleDeg = if (speedPx > 2.5f) (vx * 1.4f).coerceIn(-16f, 16f) else 0f
            )

            // Optional motion smear afterimage along negative velocity vector
            if (addSmearTrail && speedPx >= 2.0f) {
                val tx = if (vx > 0.6f) -1 else if (vx < -0.6f) 1 else 0
                val ty = if (vy > 0.6f) -1 else if (vy < -0.6f) 1 else 0
                val trailSteps = if (speedPx >= 4.5f) 3 else 2
                for (step in 1..trailSteps) {
                    val alphaRatio = 0.42f / step
                    for (y in 0 until height) {
                        for (x in 0 until width) {
                            val sx = x - tx * step
                            val sy = y - ty * step
                            if (sx !in 0 until width || sy !in 0 until height) continue
                            val dstIdx = y * width + x
                            if (Color.alpha(transformed[dstIdx]) >= 24) continue
                            val srcC = transformed[sy * width + sx]
                            val a = Color.alpha(srcC)
                            if (a >= 32) {
                                transformed[dstIdx] = Color.argb(
                                    (a * alphaRatio).roundToInt().coerceIn(30, 175),
                                    Color.red(srcC),
                                    Color.green(srcC),
                                    Color.blue(srcC)
                                )
                            }
                        }
                    }
                }
            }

            val juice = if (autoAttachSfx) {
                val sfx = when {
                    vy < -2.2f -> ChiptuneSfxPreset.JUMP
                    speedPx >= 4.2f -> ChiptuneSfxPreset.SWORD_SLASH
                    idx == samples.lastIndex && ny > 0.55f -> ChiptuneSfxPreset.FOOTSTEP
                    else -> ChiptuneSfxPreset.NONE
                }
                if (sfx != ChiptuneSfxPreset.NONE) {
                    FrameJuiceEvent(
                        sfxPreset = sfx,
                        shakePx = if (sfx == ChiptuneSfxPreset.SWORD_SLASH) 2 else 0,
                        sparkCount = if (sfx == ChiptuneSfxPreset.SWORD_SLASH) 4 else 0
                    )
                } else null
            } else null

            SpriteFrame(
                id = UUID.randomUUID().toString(),
                name = "Puppet_${idx + 1}",
                durationMs = if (speedPx > 3.8f) 85 else 110,
                customDurationMs = if (speedPx > 3.8f) 85 else 110,
                layers = listOf(
                    PixelLayer(
                        id = UUID.randomUUID().toString(),
                        name = "Puppet",
                        pixels = transformed
                    )
                ),
                pivotX = sourceFrame.pivotX?.let { (it + offsetX).coerceIn(0, width - 1) },
                pivotY = sourceFrame.pivotY?.let { (it + offsetY).coerceIn(0, height - 1) },
                boxes = sourceFrame.boxes,
                sockets = sourceFrame.sockets,
                juice = juice
            )
        }
    }

    private fun warpSpriteNearest(
        src: IntArray,
        w: Int,
        h: Int,
        shiftX: Int,
        shiftY: Int,
        scaleX: Float,
        scaleY: Float,
        angleDeg: Float
    ): IntArray {
        val out = IntArray(w * h)
        val cx = w / 2f
        val cy = h / 2f
        val rad = (-angleDeg * PI / 180.0)
        val cosA = kotlin.math.cos(rad).toFloat()
        val sinA = kotlin.math.sin(rad).toFloat()

        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = (x - shiftX) - cx
                val dy = (y - shiftY) - cy
                val rx = (dx * cosA - dy * sinA) / scaleX.coerceAtLeast(0.5f)
                val ry = (dx * sinA + dy * cosA) / scaleY.coerceAtLeast(0.5f)
                val sx = (rx + cx).roundToInt()
                val sy = (ry + cy).roundToInt()
                if (sx in 0 until w && sy in 0 until h) {
                    out[y * w + x] = src[sy * w + sx]
                }
            }
        }
        return out
    }
}
