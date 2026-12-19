package com.spriteforge.studio.engine.baker3d

import android.graphics.Bitmap
import android.graphics.Color
import com.google.android.filament.Engine
import com.google.android.filament.IndirectLight
import com.google.android.filament.Texture
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Shared studio IBL lighting and sRGB conversion utilities for Filament offscreen baking.
 * Ensures metallic GLB assets (gold crowns, armor, swords) reflect rich bright light from
 * every camera angle instead of rendering pitch-black without a skybox/cubemap.
 */
object FilamentStudioLighting {

    private const val CUBEMAP_SIZE = 16
    private const val CUBEMAP_LEVELS = 5 // 16, 8, 4, 2, 1

    private val LINEAR_TO_SRGB_LUT: IntArray by lazy {
        IntArray(256) { i ->
            val linear = i / 255.0
            val srgb = if (linear <= 0.0031308) {
                linear * 12.92
            } else {
                1.055 * linear.pow(1.0 / 2.4) - 0.055
            }
            (srgb * 255.0).roundToInt().coerceIn(0, 255)
        }
    }

    /**
     * Builds a lightweight procedural 6-face studio softbox cubemap (RGBA8, 5 mip levels)
     * in pure Kotlin so specular metallic PBR materials gleam cleanly offline.
     */
    fun createStudioReflectionCubemap(engine: Engine): Texture? = runCatching {
        val texture = Texture.Builder()
            .width(CUBEMAP_SIZE)
            .height(CUBEMAP_SIZE)
            .levels(CUBEMAP_LEVELS)
            .sampler(Texture.Sampler.SAMPLER_CUBEMAP)
            .format(Texture.InternalFormat.RGBA8)
            .build(engine)

        for (level in 0 until CUBEMAP_LEVELS) {
            val dim = maxOf(1, CUBEMAP_SIZE shr level)
            val roughness = level.toFloat() / (CUBEMAP_LEVELS - 1).coerceAtLeast(1)
            val faceBytes = dim * dim * 4
            val buffer = ByteBuffer.allocateDirect(faceBytes * 6).order(ByteOrder.nativeOrder())
            val faceOffsets = IntArray(6)

            for (face in 0 until 6) {
                faceOffsets[face] = face * faceBytes
                for (py in 0 until dim) {
                    val v = ((py + 0.5f) / dim) * 2f - 1f
                    for (px in 0 until dim) {
                        val u = ((px + 0.5f) / dim) * 2f - 1f
                        val (dx, dy, dz) = cubemapDirection(face, u, v)
                        val (r, g, b) = sampleStudioSoftbox(dx, dy, dz, roughness)
                        buffer.put((r * 255f).roundToInt().coerceIn(0, 255).toByte())
                        buffer.put((g * 255f).roundToInt().coerceIn(0, 255).toByte())
                        buffer.put((b * 255f).roundToInt().coerceIn(0, 255).toByte())
                        buffer.put(255.toByte())
                    }
                }
            }
            buffer.rewind()
            val descriptor = Texture.PixelBufferDescriptor(
                buffer,
                Texture.Format.RGBA,
                Texture.Type.UBYTE
            )
            texture.setImage(engine, level, descriptor, faceOffsets)
        }
        texture
    }.getOrNull()

    fun createStudioIndirectLight(engine: Engine, reflectionCubemap: Texture?): IndirectLight {
        val builder = IndirectLight.Builder()
            .irradiance(1, floatArrayOf(0.96f, 0.94f, 0.90f))
            .intensity(34_000f)
        if (reflectionCubemap != null) {
            builder.reflections(reflectionCubemap)
        }
        return builder.build(engine)
    }

    /**
     * Converts raw linear RGB read back from Filament (when post-processing is disabled to
     * preserve alpha=0 cutout transparency) into proper sRGB display colors.
     */
    fun applyLinearToSrgb(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val target = if (source.isMutable) source else source.copy(Bitmap.Config.ARGB_8888, true)
        val pixels = IntArray(w * h)
        target.getPixels(pixels, 0, w, 0, 0, w, h)
        val lut = LINEAR_TO_SRGB_LUT
        for (i in pixels.indices) {
            val c = pixels[i]
            val a = Color.alpha(c)
            if (a == 0) continue
            val r = lut[Color.red(c)]
            val g = lut[Color.green(c)]
            val b = lut[Color.blue(c)]
            pixels[i] = Color.argb(a, r, g, b)
        }
        target.setPixels(pixels, 0, w, 0, 0, w, h)
        return target
    }

    private fun cubemapDirection(face: Int, u: Float, v: Float): Triple<Float, Float, Float> {
        val (x, y, z) = when (face) {
            0 -> Triple(1f, -v, -u)   // +X
            1 -> Triple(-1f, -v, u)   // -X
            2 -> Triple(u, 1f, v)     // +Y
            3 -> Triple(u, -1f, -v)   // -Y
            4 -> Triple(u, -v, 1f)    // +Z
            else -> Triple(-u, -v, -1f) // -Z
        }
        val len = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-5f)
        return Triple(x / len, y / len, z / len)
    }

    private fun sampleStudioSoftbox(
        dx: Float,
        dy: Float,
        dz: Float,
        roughness: Float
    ): Triple<Float, Float, Float> {
        // Warm overhead softbox + neutral ground bounce
        val upT = ((dy + 1f) * 0.5f).coerceIn(0f, 1f)
        var r = 0.42f + 0.52f * upT
        var g = 0.40f + 0.51f * upT
        var b = 0.36f + 0.50f * upT

        // Wrap-around bright studio horizon ring so metallic crowns/swords catch gleaming light from every angle
        val horizonBand = (1f - abs(dy - 0.15f) * 1.9f).coerceIn(0f, 1f)
        val panelA = ((dx * 0.7f + dz * 0.7f) * 0.5f + 0.5f).coerceIn(0f, 1f)
        val panelB = ((-dx * 0.7f - dz * 0.5f) * 0.5f + 0.5f).coerceIn(0f, 1f)
        val warmStrip = (panelA * panelA) * horizonBand * 0.45f
        val coolStrip = (panelB * panelB) * horizonBand * 0.32f
        val zenithBoost = (dy - 0.45f).coerceIn(0f, 0.55f) * 0.65f

        r += warmStrip * 1.05f + coolStrip * 0.72f + zenithBoost
        g += warmStrip * 0.96f + coolStrip * 0.86f + zenithBoost * 0.98f
        b += warmStrip * 0.82f + coolStrip * 1.02f + zenithBoost * 0.94f

        // Smoothly converge toward average bright studio tone on rougher mip levels
        val avgR = 0.78f
        val avgG = 0.75f
        val avgB = 0.70f
        val mix = roughness * 0.72f
        r = (r * (1f - mix) + avgR * mix).coerceIn(0f, 1f)
        g = (g * (1f - mix) + avgG * mix).coerceIn(0f, 1f)
        b = (b * (1f - mix) + avgB * mix).coerceIn(0f, 1f)
        return Triple(r, g, b)
    }
}
