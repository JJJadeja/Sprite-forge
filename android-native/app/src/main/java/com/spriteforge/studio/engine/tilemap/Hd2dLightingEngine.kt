package com.spriteforge.studio.engine.tilemap

import android.graphics.Bitmap
import android.graphics.Color
import com.spriteforge.studio.engine.filters.PixelArtProcessor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class WorldMoodPreset(
    val label: String,
    val ambientR: Float,
    val ambientG: Float,
    val ambientB: Float,
    val tintStrength: Float,
    val torchIntensity: Float,
    val torchColorR: Float,
    val torchColorG: Float,
    val torchColorB: Float
) {
    DAYLIGHT("Day", 1.0f, 1.0f, 1.0f, 0.0f, 0.0f, 1.0f, 0.9f, 0.7f),
    SUNSET("Sunset", 1.05f, 0.78f, 0.62f, 0.35f, 0.65f, 1.0f, 0.72f, 0.35f),
    TORCH_NIGHT("Torch Night", 0.36f, 0.42f, 0.68f, 0.55f, 1.25f, 1.0f, 0.68f, 0.26f),
    CYBER_NEON("Cyber Neon", 0.44f, 0.48f, 0.78f, 0.52f, 1.30f, 0.22f, 0.85f, 1.0f),
    POISON_MIST("Toxic Bog", 0.48f, 0.64f, 0.44f, 0.48f, 1.10f, 0.45f, 1.0f, 0.42f)
}

/**
 * HD-2D Dynamic Normal-Map & Point-Torch Lighting Engine:
 * computes tangent-space pixel normals for baked/2D sprites and shades them dynamically
 * under directional torchlight + world mood grading inside the Tilemap Play Sandbox.
 */
object Hd2dLightingEngine {

    fun generateNormalMapFromPixels(width: Int, height: Int, pixels: IntArray): IntArray {
        if (width <= 0 || height <= 0 || pixels.isEmpty()) return IntArray(0)
        val bmp = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        val normalBmp = PixelArtProcessor.generatePixelNormalMap(bmp)
        val out = IntArray(width * height)
        normalBmp.getPixels(out, 0, width, 0, 0, width, height)
        bmp.recycle()
        normalBmp.recycle()
        return out
    }

    fun relightHeroBitmap(
        width: Int,
        height: Int,
        albedoPixels: IntArray,
        normalPixels: IntArray?,
        mood: WorldMoodPreset,
        lightDirX: Float,
        lightDirY: Float,
        torchPulse: Float = 1.0f,
        tintOverlayArgb: Int = 0
    ): Bitmap {
        val len = width * height
        val out = IntArray(len)
        val hasNorm = normalPixels != null && normalPixels.size == len

        val lLen = sqrt(lightDirX * lightDirX + lightDirY * lightDirY + 0.85f * 0.85f).coerceAtLeast(1e-4f)
        val lx = lightDirX / lLen
        val ly = lightDirY / lLen
        val lz = 0.85f / lLen
        val torchStr = mood.torchIntensity * torchPulse

        val flashR = Color.red(tintOverlayArgb)
        val flashG = Color.green(tintOverlayArgb)
        val flashB = Color.blue(tintOverlayArgb)
        val flashAlpha = ((tintOverlayArgb ushr 24) and 0xFF) / 255f

        for (i in 0 until len) {
            val c = albedoPixels[i]
            val a = (c ushr 24) and 0xFF
            if (a < 8) {
                out[i] = 0
                continue
            }

            var r = ((c ushr 16) and 0xFF).toFloat()
            var g = ((c ushr 8) and 0xFF).toFloat()
            var b = (c and 0xFF).toFloat()

            if (mood != WorldMoodPreset.DAYLIGHT) {
                var ndotl = 0.72f
                if (hasNorm) {
                    val np = normalPixels!![i]
                    val nx = (((np ushr 16) and 0xFF) / 255f) * 2f - 1f
                    val ny = (((np ushr 8) and 0xFF) / 255f) * 2f - 1f
                    val nz = ((np and 0xFF) / 255f) * 2f - 1f
                    ndotl = max(0.08f, nx * lx + ny * ly + nz * lz)
                }
                val litR = mood.ambientR + ndotl * torchStr * mood.torchColorR
                val litG = mood.ambientG + ndotl * torchStr * mood.torchColorG
                val litB = mood.ambientB + ndotl * torchStr * mood.torchColorB

                r = (r * litR).coerceIn(0f, 255f)
                g = (g * litG).coerceIn(0f, 255f)
                b = (b * litB).coerceIn(0f, 255f)
            }

            if (flashAlpha > 0.01f) {
                r = r * (1f - flashAlpha) + flashR * flashAlpha
                g = g * (1f - flashAlpha) + flashG * flashAlpha
                b = b * (1f - flashAlpha) + flashB * flashAlpha
            }

            out[i] = (a shl 24) or
                (r.roundToInt().coerceIn(0, 255) shl 16) or
                (g.roundToInt().coerceIn(0, 255) shl 8) or
                b.roundToInt().coerceIn(0, 255)
        }
        return Bitmap.createBitmap(out, width, height, Bitmap.Config.ARGB_8888)
    }

    fun applyMoodShiftToBitmap(source: Bitmap, mood: WorldMoodPreset): Bitmap {
        if (mood == WorldMoodPreset.DAYLIGHT) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
        }
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)

        for (i in src.indices) {
            val c = src[i]
            val a = (c ushr 24) and 0xFF
            if (a < 8) {
                out[i] = 0
                continue
            }
            val r = (((c ushr 16) and 0xFF) * mood.ambientR).roundToInt().coerceIn(0, 255)
            val g = (((c ushr 8) and 0xFF) * mood.ambientG).roundToInt().coerceIn(0, 255)
            val b = ((c and 0xFF) * mood.ambientB).roundToInt().coerceIn(0, 255)
            out[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }
}
