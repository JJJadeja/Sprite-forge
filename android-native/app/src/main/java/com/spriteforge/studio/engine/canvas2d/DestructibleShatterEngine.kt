package com.spriteforge.studio.engine.canvas2d

import android.graphics.Color
import com.spriteforge.studio.domain.model.FrameJuiceEvent
import com.spriteforge.studio.domain.model.PixelLayer
import com.spriteforge.studio.domain.model.SpriteFrame
import com.spriteforge.studio.engine.audio.ChiptuneSfxPreset
import java.util.UUID
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ShatterStyle(val label: String, val tag: String) {
    VOXEL_CRUMBLE("Brick Crumble", "Crumble"),
    SLICE_IN_HALF("Blade Bisect", "Slice"),
    FROST_SHATTER("Ice Shatter", "Frost"),
    COIN_POP("Coin Pop", "LootPop")
}

/**
 * Engine #2: Destructible Shatter & Break Physics Lab
 * Breaks a sprite into deterministic pixel fragments with gravity, floor bounce,
 * radial impulse, frost tinting, or coin-burst sparks + automatic impact SFX.
 */
object DestructibleShatterEngine {

    private data class Chunk(
        val sx: Int,
        val sy: Int,
        val color: Int,
        val vx: Float,
        val vy: Float,
        val radius: Int
    )

    fun generateShatterFrames(
        sourceFrame: SpriteFrame,
        width: Int,
        height: Int,
        style: ShatterStyle,
        frameCount: Int = 6
    ): List<SpriteFrame> {
        val base = IntArray(width * height)
        val bmp = PixelRasterizer.compositeLayers(sourceFrame.layers, width, height)
        bmp.getPixels(base, 0, width, 0, 0, width, height)
        bmp.recycle()

        val bounds = PixelRasterizer.findContentBounds(listOf(sourceFrame), width, height)
        val cx = if (bounds != null) bounds.x + bounds.width / 2f else width / 2f
        val cy = if (bounds != null) bounds.y + bounds.height / 2f else height / 2f
        val floorY = (bounds?.let { it.y + it.height } ?: (height - 1)).coerceIn(2, height - 1).toFloat()

        // Group sprite pixels into 2x2 micro-chunks for crisp pixel physics
        val chunks = ArrayList<Chunk>()
        val step = if (width >= 48) 3 else if (width >= 24) 2 else 1
        for (y in 0 until height step step) {
            for (x in 0 until width step step) {
                val c = base[y * width + x]
                if (Color.alpha(c) < 32) continue
                val hash = ((x * 73856093) xor (y * 19349663)) and 0xFF
                val dx = x - cx
                val dy = y - cy
                val dist = hypot(dx, dy).coerceAtLeast(0.5f)

                val (vx, vy, colorOut) = when (style) {
                    ShatterStyle.VOXEL_CRUMBLE -> {
                        val spread = (dx / dist) * (1.2f + (hash % 7) * 0.35f)
                        val popY = -1.6f - (hash % 5) * 0.45f
                        Triple(spread, popY, c)
                    }
                    ShatterStyle.SLICE_IN_HALF -> {
                        val upperLeft = (dx + dy * 0.8f) < 0f
                        val svx = if (upperLeft) -2.4f else 2.4f
                        val svy = if (upperLeft) -1.8f else 0.7f
                        Triple(svx, svy, c)
                    }
                    ShatterStyle.FROST_SHATTER -> {
                        val frost = Color.argb(
                            Color.alpha(c),
                            (Color.red(c) * 0.55f + 115).roundToInt().coerceIn(0, 255),
                            (Color.green(c) * 0.7f + 78).roundToInt().coerceIn(0, 255),
                            255
                        )
                        val rSpd = 2.8f + (hash % 6) * 0.55f
                        Triple((dx / dist) * rSpd, (dy / dist) * rSpd - 0.8f, frost)
                    }
                    ShatterStyle.COIN_POP -> {
                        val gold = if ((hash and 1) == 0) 0xFFFACC15.toInt() else 0xFFF59E0B.toInt()
                        val ang = (hash / 255f) * 6.283f
                        Triple(cos(ang) * 2.5f, -3.2f + sin(ang) * 1.4f, gold)
                    }
                }
                chunks += Chunk(x, y, colorOut, vx, vy, step)
            }
        }

        if (chunks.isEmpty()) return emptyList()

        val outFrames = ArrayList<SpriteFrame>(frameCount)
        val dtStep = 0.28f
        val gravity = if (style == ShatterStyle.FROST_SHATTER) 3.4f else 6.8f

        for (f in 0 until frameCount) {
            val t = f * dtStep
            val buf = IntArray(width * height)
            val fadeAlpha = if (f >= frameCount - 2) (1f - (f - (frameCount - 3)) * 0.28f).coerceIn(0.25f, 1f) else 1f

            chunks.forEach { ch ->
                val px = (ch.sx + ch.vx * t).roundToInt()
                var pyF = ch.sy + ch.vy * t + 0.5f * gravity * t * t
                if (pyF > floorY && style != ShatterStyle.FROST_SHATTER) {
                    val over = pyF - floorY
                    pyF = floorY - (over * 0.45f)
                }
                val py = pyF.roundToInt()
                val drawColor = Color.argb(
                    (Color.alpha(ch.color) * fadeAlpha).roundToInt().coerceIn(0, 255),
                    Color.red(ch.color),
                    Color.green(ch.color),
                    Color.blue(ch.color)
                )
                for (oy in 0 until ch.radius) {
                    for (ox in 0 until ch.radius) {
                        val tx = px + ox
                        val ty = py + oy
                        if (tx in 0 until width && ty in 0 until height) {
                            buf[ty * width + tx] = drawColor
                        }
                    }
                }
            }

            // Frame 1 slice gleam line for Blade Bisect
            if (style == ShatterStyle.SLICE_IN_HALF && f == 0) {
                for (k in 0 until minOf(width, height)) {
                    val sx = k
                    val sy = height - 1 - k
                    if (sx in 0 until width && sy in 0 until height) {
                        buf[sy * width + sx] = Color.WHITE
                    }
                }
            }

            val sfx = when {
                f == 0 && style == ShatterStyle.SLICE_IN_HALF -> ChiptuneSfxPreset.SWORD_SLASH
                f == 0 && style == ShatterStyle.COIN_POP -> ChiptuneSfxPreset.COIN_PICKUP
                f == 0 -> ChiptuneSfxPreset.EXPLOSION
                f == 2 && style == ShatterStyle.VOXEL_CRUMBLE -> ChiptuneSfxPreset.HIT_IMPACT
                else -> ChiptuneSfxPreset.NONE
            }

            val juice = if (sfx != ChiptuneSfxPreset.NONE) {
                FrameJuiceEvent(
                    sfxPreset = sfx,
                    hitStopMs = if (f == 0) 70 else 0,
                    shakePx = if (f == 0) 5 else 2,
                    sparkColorHex = if (style == ShatterStyle.FROST_SHATTER) 0xFF38BDF8L else 0xFFFACC15L,
                    sparkCount = if (f == 0) 10 else 0
                )
            } else null

            outFrames += SpriteFrame(
                id = UUID.randomUUID().toString(),
                name = "${style.tag}_${f + 1}",
                durationMs = 95,
                customDurationMs = 95,
                layers = listOf(
                    PixelLayer(
                        id = UUID.randomUUID().toString(),
                        name = style.tag,
                        pixels = buf
                    )
                ),
                pivotX = sourceFrame.pivotX,
                pivotY = sourceFrame.pivotY,
                juice = juice
            )
        }
        return outFrames
    }
}
