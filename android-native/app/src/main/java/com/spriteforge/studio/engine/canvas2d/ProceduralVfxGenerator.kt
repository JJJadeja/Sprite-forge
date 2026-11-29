package com.spriteforge.studio.engine.canvas2d

import android.graphics.Color
import com.spriteforge.studio.domain.model.PixelLayer
import com.spriteforge.studio.domain.model.SpriteFrame
import java.util.UUID
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ProceduralMotionPreset(val label: String, val tagName: String) {
    BREATHE_BOB("Idle Breathe (4f)", "Idle"),
    WALK_BOUNCE("Walk Bounce (4f)", "Walk"),
    HIT_FLASH("Hit Flash (3f)", "Hit"),
    DISSOLVE_OUT("Dissolve Out (4f)", "Dissolve")
}

enum class ProceduralVfxPreset(val label: String, val frameCount: Int, val tagName: String) {
    CAMPFIRE_FLAME("Campfire Flame", 6, "Flame"),
    HIT_SPARK("Hit Spark", 4, "Spark"),
    SMOKE_PUFF("Smoke Puff", 5, "Smoke"),
    WATER_RIPPLE("Water Ripple", 4, "Water")
}

enum class SmearDirection(val label: String, val trailDx: Int, val trailDy: Int) {
    RIGHT("Sweep →", -1, 0),
    LEFT("Sweep ←", 1, 0),
    UP("Leap ↑", 0, 1),
    DOWN("Slam ↓", 0, -1),
    SLASH_DIAG("Slash ↗", -1, 1)
}

object ProceduralVfxGenerator {

    private val BAYER_4X4 = intArrayOf(
        0, 8, 2, 10,
        12, 4, 14, 6,
        3, 11, 1, 9,
        15, 7, 13, 5
    )

    fun generateMotionFramesFromSource(
        sourceFrame: SpriteFrame,
        width: Int,
        height: Int,
        preset: ProceduralMotionPreset
    ): List<SpriteFrame> {
        val basePixels = IntArray(width * height)
        val compositeBmp = PixelRasterizer.compositeLayers(sourceFrame.layers, width, height)
        compositeBmp.getPixels(basePixels, 0, width, 0, 0, width, height)
        compositeBmp.recycle()

        val buffers: List<Pair<Int, IntArray>> = when (preset) {
            ProceduralMotionPreset.BREATHE_BOB -> listOf(
                180 to basePixels.copyOf(),
                180 to shiftUpperHalf(basePixels, width, height, dyUpper = 1),
                180 to shiftUpperHalf(basePixels, width, height, dyUpper = 1),
                180 to basePixels.copyOf()
            )
            ProceduralMotionPreset.WALK_BOUNCE -> listOf(
                120 to basePixels.copyOf(),
                120 to PixelRasterizer.shiftPixels(basePixels, width, height, dx = 0, dy = -1),
                120 to shiftUpperHalf(basePixels, width, height, dyUpper = 1),
                120 to PixelRasterizer.shiftPixels(basePixels, width, height, dx = 0, dy = -1)
            )
            ProceduralMotionPreset.HIT_FLASH -> listOf(
                90 to tintSolid(basePixels, Color.WHITE, 1.0f),
                90 to tintSolid(basePixels, Color.WHITE, 0.5f),
                120 to basePixels.copyOf()
            )
            ProceduralMotionPreset.DISSOLVE_OUT -> listOf(
                110 to basePixels.copyOf(),
                110 to dissolveMask(basePixels, width, height, 0.35f),
                110 to dissolveMask(basePixels, width, height, 0.68f),
                130 to dissolveMask(basePixels, width, height, 0.90f)
            )
        }

        return buffers.mapIndexed { idx, (dur, buf) ->
            SpriteFrame(
                id = UUID.randomUUID().toString(),
                name = "${preset.tagName}_${idx + 1}",
                durationMs = dur,
                customDurationMs = dur,
                layers = listOf(
                    PixelLayer(
                        id = UUID.randomUUID().toString(),
                        name = "Layer 1",
                        pixels = buf
                    )
                ),
                pivotX = sourceFrame.pivotX,
                pivotY = sourceFrame.pivotY,
                boxes = sourceFrame.boxes,
                sockets = sourceFrame.sockets
            )
        }
    }

    fun generateVfxFrames(
        width: Int,
        height: Int,
        preset: ProceduralVfxPreset
    ): List<SpriteFrame> {
        val buffers = when (preset) {
            ProceduralVfxPreset.CAMPFIRE_FLAME -> (0 until preset.frameCount).map { f ->
                buildFlameFrame(width, height, f, preset.frameCount)
            }
            ProceduralVfxPreset.HIT_SPARK -> (0 until preset.frameCount).map { f ->
                buildSparkFrame(width, height, f, preset.frameCount)
            }
            ProceduralVfxPreset.SMOKE_PUFF -> (0 until preset.frameCount).map { f ->
                buildSmokeFrame(width, height, f, preset.frameCount)
            }
            ProceduralVfxPreset.WATER_RIPPLE -> (0 until preset.frameCount).map { f ->
                buildWaterRippleFrame(width, height, f, preset.frameCount)
            }
        }
        return buffers.mapIndexed { idx, buf ->
            SpriteFrame(
                id = UUID.randomUUID().toString(),
                name = "${preset.tagName}_${idx + 1}",
                durationMs = 110,
                customDurationMs = 110,
                layers = listOf(
                    PixelLayer(
                        id = UUID.randomUUID().toString(),
                        name = preset.tagName,
                        pixels = buf
                    )
                )
            )
        }
    }

    fun generateInBetweenFrames(
        frameA: SpriteFrame,
        frameB: SpriteFrame,
        width: Int,
        height: Int,
        steps: Int = 2
    ): List<SpriteFrame> {
        val count = steps.coerceIn(1, 6)
        val pixA = IntArray(width * height)
        val bmpA = PixelRasterizer.compositeLayers(frameA.layers, width, height)
        bmpA.getPixels(pixA, 0, width, 0, 0, width, height)
        bmpA.recycle()

        val pixB = IntArray(width * height)
        val bmpB = PixelRasterizer.compositeLayers(frameB.layers, width, height)
        bmpB.getPixels(pixB, 0, width, 0, 0, width, height)
        bmpB.recycle()

        fun centroid(buf: IntArray): Pair<Float, Float> {
            var sx = 0f
            var sy = 0f
            var c = 0
            for (y in 0 until height) {
                for (x in 0 until width) {
                    if (Color.alpha(buf[y * width + x]) >= 32) {
                        sx += x
                        sy += y
                        c++
                    }
                }
            }
            return if (c == 0) (width / 2f) to (height / 2f) else (sx / c) to (sy / c)
        }

        val (cxA, cyA) = centroid(pixA)
        val (cxB, cyB) = centroid(pixB)
        val totalDx = cxB - cxA
        val totalDy = cyB - cyA

        val outFrames = ArrayList<SpriteFrame>(count)
        val hsv = FloatArray(3)
        for (step in 1..count) {
            val t = step.toFloat() / (count + 1).toFloat()
            val shiftedA = PixelRasterizer.shiftPixels(
                pixA,
                width,
                height,
                dx = (totalDx * t).roundToInt(),
                dy = (totalDy * t).roundToInt()
            )
            val shiftedB = PixelRasterizer.shiftPixels(
                pixB,
                width,
                height,
                dx = (-totalDx * (1f - t)).roundToInt(),
                dy = (-totalDy * (1f - t)).roundToInt()
            )
            val blended = IntArray(width * height)
            for (i in blended.indices) {
                val cA = shiftedA[i]
                val cB = shiftedB[i]
                val aA = Color.alpha(cA)
                val aB = Color.alpha(cB)
                val x = i % width
                val y = i / width
                val bayer = BAYER_4X4[(y and 3) * 4 + (x and 3)] / 16f
                blended[i] = when {
                    aA >= 32 && aB >= 32 -> {
                        val pickB = t >= 0.5f && bayer < t
                        val base = if (pickB) cB else cA
                        Color.colorToHSV(base, hsv)
                        if (kotlin.math.abs(totalDx) + kotlin.math.abs(totalDy) >= 2f) {
                            hsv[2] = (hsv[2] * 1.04f).coerceIn(0f, 1f)
                        }
                        Color.HSVToColor(maxOf(aA, aB), hsv)
                    }
                    aA >= 32 -> if (t < 0.72f || bayer > t) cA else 0
                    aB >= 32 -> if (t > 0.28f || bayer < t) cB else 0
                    else -> 0
                }
            }
            outFrames += SpriteFrame(
                id = UUID.randomUUID().toString(),
                name = "Tween_$step",
                durationMs = 90,
                customDurationMs = 90,
                layers = listOf(
                    PixelLayer(
                        id = UUID.randomUUID().toString(),
                        name = "Tween",
                        pixels = blended
                    )
                ),
                pivotX = frameA.pivotX,
                pivotY = frameA.pivotY
            )
        }
        return outFrames
    }

    fun generateSmearFrameFromSource(
        sourceFrame: SpriteFrame,
        width: Int,
        height: Int,
        dir: SmearDirection,
        trailLength: Int = 4
    ): SpriteFrame {
        val base = IntArray(width * height)
        val bmp = PixelRasterizer.compositeLayers(sourceFrame.layers, width, height)
        bmp.getPixels(base, 0, width, 0, 0, width, height)
        bmp.recycle()

        val out = base.copyOf()
        val len = trailLength.coerceIn(2, 8)
        val hsv = FloatArray(3)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val c = base[y * width + x]
                val a = Color.alpha(c)
                if (a < 32) continue
                Color.colorToHSV(c, hsv)
                for (step in 1..len) {
                    val tx = x + dir.trailDx * step
                    val ty = y + dir.trailDy * step
                    if (tx !in 0 until width || ty !in 0 until height) continue
                    val idx = ty * width + tx
                    if (Color.alpha(out[idx]) >= 32) continue
                    // Stepped silhouette smear taper
                    if ((step > len / 2) && (((x + y) and 1) != 0)) continue
                    val falloff = 1f - (step.toFloat() / (len + 1f))
                    val streakColor = Color.HSVToColor(
                        (a * (0.45f + 0.45f * falloff)).roundToInt().coerceIn(48, 235),
                        floatArrayOf(hsv[0], (hsv[1] * 0.72f).coerceIn(0f, 1f), (hsv[2] * (0.85f + 0.25f * falloff)).coerceIn(0.2f, 1f))
                    )
                    out[idx] = streakColor
                }
            }
        }

        return SpriteFrame(
            id = UUID.randomUUID().toString(),
            name = "${sourceFrame.name}_Smear",
            durationMs = 80,
            customDurationMs = 80,
            layers = listOf(
                PixelLayer(
                    id = UUID.randomUUID().toString(),
                    name = "Smear",
                    pixels = out
                )
            ),
            pivotX = sourceFrame.pivotX,
            pivotY = sourceFrame.pivotY,
            boxes = sourceFrame.boxes,
            sockets = sourceFrame.sockets
        )
    }

    private fun shiftUpperHalf(src: IntArray, w: Int, h: Int, dyUpper: Int): IntArray {
        val out = IntArray(src.size)
        var minY = h
        var maxY = -1
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if (((src[row + x] ushr 24) and 0xFF) >= 16) {
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        val splitY = if (maxY >= minY) minY + (maxY - minY) / 2 else h / 2
        for (y in 0 until h) {
            for (x in 0 until w) {
                val c = src[y * w + x]
                if (((c ushr 24) and 0xFF) < 16) continue
                val destY = if (y <= splitY) (y + dyUpper).coerceIn(0, h - 1) else y
                out[destY * w + x] = c
            }
        }
        return out
    }

    private fun tintSolid(src: IntArray, tint: Int, strength: Float): IntArray {
        val tr = Color.red(tint)
        val tg = Color.green(tint)
        val tb = Color.blue(tint)
        val s = strength.coerceIn(0f, 1f)
        return IntArray(src.size) { i ->
            val c = src[i]
            val a = Color.alpha(c)
            if (a < 16) {
                0
            } else {
                val r = (Color.red(c) + (tr - Color.red(c)) * s).roundToInt().coerceIn(0, 255)
                val g = (Color.green(c) + (tg - Color.green(c)) * s).roundToInt().coerceIn(0, 255)
                val b = (Color.blue(c) + (tb - Color.blue(c)) * s).roundToInt().coerceIn(0, 255)
                Color.argb(a, r, g, b)
            }
        }
    }

    private fun dissolveMask(src: IntArray, w: Int, h: Int, cutoff: Float): IntArray {
        val threshold = cutoff * 16f
        return IntArray(src.size) { i ->
            val x = i % w
            val y = i / w
            val bayer = BAYER_4X4[(y and 3) * 4 + (x and 3)].toFloat()
            if (bayer < threshold) 0 else src[i]
        }
    }

    private fun buildFlameFrame(w: Int, h: Int, frameIdx: Int, total: Int): IntArray {
        val out = IntArray(w * h)
        val phase = (frameIdx.toFloat() / total) * (Math.PI * 2.0)
        val cx = w / 2f
        val baseY = (h * 0.82f).coerceAtMost(h - 2f)
        val maxH = (h * 0.62f).coerceAtLeast(6f)
        val halfW = (w * 0.24f).coerceAtLeast(3f)

        val coreYellow = Color.rgb(255, 243, 148)
        val midOrange = Color.rgb(255, 149, 38)
        val outerRed = Color.rgb(214, 52, 42)

        for (y in 0 until h) {
            if (y > baseY || y < baseY - maxH) continue
            val t = ((baseY - y) / maxH).coerceIn(0f, 1f)
            val sway = sin(phase + t * 4.2) * (t * (w * 0.12f))
            val radiusX = (halfW * (1f - t * 0.85f)).coerceAtLeast(0.8f)
            for (x in 0 until w) {
                val dx = kotlin.math.abs(x - (cx + sway.toFloat()))
                if (dx <= radiusX) {
                    val radial = dx / radiusX
                    val color = when {
                        t < 0.45f && radial < 0.48f -> coreYellow
                        t < 0.72f && radial < 0.78f -> midOrange
                        else -> outerRed
                    }
                    out[y * w + x] = color
                }
            }
        }
        // Rising spark ember
        val emberY = ((baseY - maxH * ((frameIdx + 1).toFloat() / total)).roundToInt()).coerceIn(1, h - 2)
        val emberX = (cx + cos(phase) * halfW * 0.9f).roundToInt().coerceIn(1, w - 2)
        out[emberY * w + emberX] = coreYellow
        return out
    }

    private fun buildSparkFrame(w: Int, h: Int, frameIdx: Int, total: Int): IntArray {
        val out = IntArray(w * h)
        val cx = w / 2f
        val cy = h / 2f
        val progress = (frameIdx + 0.5f) / total
        val maxLen = (minOf(w, h) * 0.44f) * progress
        val innerGap = (minOf(w, h) * 0.14f) * (progress * progress)
        val white = Color.rgb(255, 255, 255)
        val gold = Color.rgb(255, 214, 70)
        val orange = Color.rgb(255, 118, 42)

        val rays = 8
        for (ray in 0 until rays) {
            val angle = ray * (Math.PI * 2.0 / rays) + frameIdx * 0.18
            val steps = maxLen.roundToInt().coerceAtLeast(3)
            for (s in innerGap.roundToInt()..steps) {
                val px = (cx + cos(angle) * s).roundToInt()
                val py = (cy + sin(angle) * s).roundToInt()
                if (px in 0 until w && py in 0 until h) {
                    val frac = s / maxLen.coerceAtLeast(1f)
                    out[py * w + px] = when {
                        frac < 0.35f -> white
                        frac < 0.75f -> gold
                        else -> orange
                    }
                }
            }
        }
        if (frameIdx == 0) {
            for (dy in -1..1) {
                for (dx in -1..1) {
                    val px = (cx.roundToInt() + dx).coerceIn(0, w - 1)
                    val py = (cy.roundToInt() + dy).coerceIn(0, h - 1)
                    out[py * w + px] = white
                }
            }
        }
        return out
    }

    private fun buildSmokeFrame(w: Int, h: Int, frameIdx: Int, total: Int): IntArray {
        val out = IntArray(w * h)
        val t = frameIdx.toFloat() / (total - 1).coerceAtLeast(1)
        val radius = (minOf(w, h) * (0.18f + t * 0.24f)).coerceAtLeast(2f)
        val cy = h * (0.72f - t * 0.36f)
        val cx = w * (0.5f + sin(t * Math.PI).toFloat() * 0.08f)
        val lightGray = Color.rgb(218, 224, 232)
        val midGray = Color.rgb(148, 163, 184)
        val darkGray = Color.rgb(82, 95, 118)

        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - cx
                val dy = y - cy
                val d = kotlin.math.sqrt(dx * dx + dy * dy) / radius
                if (d <= 1f) {
                    val bayer = BAYER_4X4[(y and 3) * 4 + (x and 3)] / 16f
                    if (d > 1f - t * 0.45f && bayer < t * 0.75f) continue
                    out[y * w + x] = when {
                        dy < -radius * 0.25f && d < 0.75f -> lightGray
                        d < 0.78f -> midGray
                        else -> darkGray
                    }
                }
            }
        }
        return out
    }

    private fun buildWaterRippleFrame(w: Int, h: Int, frameIdx: Int, total: Int): IntArray {
        val out = IntArray(w * h)
        val cx = w / 2f
        val cy = h / 2f
        val phase = frameIdx.toFloat() / total
        val r1 = (minOf(w, h) * 0.45f) * phase
        val r2 = (minOf(w, h) * 0.45f) * ((phase + 0.5f) % 1f)
        val highlight = Color.rgb(186, 230, 253)
        val midBlue = Color.rgb(56, 189, 248)

        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = (x - cx)
                val dy = (y - cy) * 1.45f // foreshortened isometric water ring
                val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                if (kotlin.math.abs(dist - r1) <= 0.85f) {
                    out[y * w + x] = highlight
                } else if (kotlin.math.abs(dist - r2) <= 0.85f) {
                    out[y * w + x] = midBlue
                }
            }
        }
        return out
    }
}
