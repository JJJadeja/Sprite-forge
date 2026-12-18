package com.spriteforge.studio.engine.canvas2d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.spriteforge.studio.domain.model.BayerPattern
import com.spriteforge.studio.domain.model.OutlineShaderMode
import com.spriteforge.studio.engine.filters.MedianCutQuantizer
import com.spriteforge.studio.engine.filters.PixelArtProcessor
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class PhotoPixelMode(val label: String, val hint: String) {
    PHOTO_SPRITE("Photo Sprite", "Auto-removes backdrop, smooths & snaps to crisp pixel art"),
    SKETCH_LINEART("Paper Sketch", "Extracts dark pencil/ink linework & drops paper shadows"),
    RAW_POSTERIZE("Full Scene", "Keeps full background, quantizes directly to retro palette")
}

data class PhotoToPixelConfig(
    val mode: PhotoPixelMode = PhotoPixelMode.PHOTO_SPRITE,
    val targetWidth: Int = 64,
    val targetHeight: Int = 64,
    val bgTolerance: Float = 0.22f,
    val ditherStrength: Float = 0.0f,
    val lockToActivePalette: Boolean = false,
    val addChromaticOutline: Boolean = true
)

data class PhotoToPixelResult(
    val pixels: IntArray,
    val width: Int,
    val height: Int,
    val extractedPalette: List<Int>
)

/**
 * Pure Kotlin Android 7.0+ (minSdk 24) Photo & Paper-Sketch to Pixel Art converter.
 * Decodes photos cleanly using BitmapFactory downsampling, strips studio/paper backgrounds
 * via border flood-fill or adaptive local luminance thresholding, and outputs mixel-free pixel art.
 */
object PhotoToPixelEngine {

    fun decodeAndConvertFromUri(
        context: Context,
        uri: Uri,
        activePalette: List<Int>,
        config: PhotoToPixelConfig
    ): PhotoToPixelResult {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            error("Camera or image capture was empty — please try again")
        }
        val maxDim = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while ((maxDim / sampleSize) > 512) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val rawBmp = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: error("Could not open or decode image")

        val exifOrientation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val orientedBmp = applyExifOrientation(rawBmp, exifOrientation)
        return try {
            convertBitmapToPixelArt(orientedBmp, activePalette, config)
        } finally {
            if (orientedBmp !== rawBmp) {
                orientedBmp.recycle()
            }
            rawBmp.recycle()
        }
    }

    private fun applyExifOrientation(bmp: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bmp
        }
        return runCatching {
            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
        }.getOrDefault(bmp)
    }

    fun convertBitmapToPixelArt(
        source: Bitmap,
        activePalette: List<Int>,
        config: PhotoToPixelConfig
    ): PhotoToPixelResult {
        val tw = config.targetWidth.coerceIn(8, 128)
        val th = config.targetHeight.coerceIn(8, 128)

        // Work on a bounded <= 224px intermediate bitmap for fast CPU execution on Android 7+
        val maxWork = 224
        val scaleDown = min(1f, maxWork.toFloat() / max(source.width, source.height).coerceAtLeast(1))
        val workW = (source.width * scaleDown).roundToInt().coerceIn(tw, maxWork)
        val workH = (source.height * scaleDown).roundToInt().coerceIn(th, maxWork)
        val scaled = Bitmap.createScaledBitmap(source, workW, workH, true)
        val workPixels = IntArray(workW * workH)
        scaled.getPixels(workPixels, 0, workW, 0, 0, workW, workH)
        if (scaled !== source) scaled.recycle()

        val processedWork = when (config.mode) {
            PhotoPixelMode.SKETCH_LINEART -> extractSketchLineArt(workPixels, workW, workH)
            PhotoPixelMode.PHOTO_SPRITE -> {
                val stripped = stripBorderBackgroundAndSmooth(
                    workPixels, workW, workH, config.bgTolerance.coerceIn(0.05f, 0.50f)
                )
                val opaqueCount = stripped.count { Color.alpha(it) >= 32 }
                val base = if (opaqueCount < max(12, (workW * workH) / 60)) {
                    edgePreservingSmooth3x3(workPixels, workW, workH)
                } else {
                    stripped
                }
                // Second edge-preserving smoothing pass removes sensor noise while keeping eyes/edges crisp
                edgePreservingSmooth3x3(base, workW, workH)
            }
            PhotoPixelMode.RAW_POSTERIZE -> edgePreservingSmooth3x3(workPixels, workW, workH)
        }

        val enhancedWork = if (config.mode == PhotoPixelMode.SKETCH_LINEART) {
            processedWork
        } else {
            enhanceClarityAndColor(processedWork, workW, workH)
        }

        // Crop tight bounding box when background was stripped so small subjects fill the sprite tile
        val (croppedPixels, cropW, cropH) = if (config.mode != PhotoPixelMode.RAW_POSTERIZE) {
            cropTightNonEmpty(enhancedWork, workW, workH)
        } else {
            Triple(enhancedWork, workW, workH)
        }

        val letterboxed = fitIntoTargetGrid(croppedPixels, cropW, cropH, tw, th)
        val workingBmp = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888).apply {
            setPixels(letterboxed, 0, tw, 0, 0, tw, th)
        }

        val resolvedPalette = if (config.lockToActivePalette && activePalette.isNotEmpty()) {
            activePalette
        } else {
            val targetColorCount = when {
                min(tw, th) >= 64 -> 32
                min(tw, th) >= 48 -> 24
                else -> 20
            }
            MedianCutQuantizer.extractPalette(workingBmp, targetColorCount).ifEmpty { activePalette }
        }

        val useOutline = config.addChromaticOutline &&
            config.mode == PhotoPixelMode.PHOTO_SPRITE &&
            min(tw, th) >= 32
        val outlineMode = if (useOutline) OutlineShaderMode.CHROMATIC_DARK else OutlineShaderMode.OFF

        val finalBmp = if (config.mode == PhotoPixelMode.SKETCH_LINEART) {
            workingBmp
        } else {
            PixelArtProcessor.pixelizeAndOutline(
                source = workingBmp,
                targetWidth = tw,
                targetHeight = th,
                palette = resolvedPalette,
                ditherStrength = config.ditherStrength.coerceIn(0f, 0.7f),
                ditherPattern = if (config.ditherStrength > 0.02f) BayerPattern.BAYER_2X2 else BayerPattern.NONE,
                outlineColor = if (useOutline) Color.BLACK else null,
                outlineMode = outlineMode,
                paletteLocked = resolvedPalette.isNotEmpty(),
                enableAmbientOcclusion = false,
                enableFloorShadow = false
            ).also { workingBmp.recycle() }
        }

        val outPixels = IntArray(tw * th)
        finalBmp.getPixels(outPixels, 0, tw, 0, 0, tw, th)
        val outPalette = MedianCutQuantizer.extractPalette(finalBmp, 24)
        finalBmp.recycle()

        return PhotoToPixelResult(
            pixels = outPixels,
            width = tw,
            height = th,
            extractedPalette = outPalette.ifEmpty { resolvedPalette }
        )
    }

    /**
     * Subtle unsharp clarity + balanced midtone contrast so camera portraits & props
     * quantize into clean pixel art without blotchy skin patches.
     */
    private fun enhanceClarityAndColor(pixels: IntArray, w: Int, h: Int): IntArray {
        val out = IntArray(w * h)
        val hsv = FloatArray(3)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                val c = pixels[idx]
                val a = Color.alpha(c)
                if (a < 32) continue

                val cr = Color.red(c)
                val cg = Color.green(c)
                val cb = Color.blue(c)

                var sr = 0
                var sg = 0
                var sb = 0
                var cnt = 0
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val nx = x + dx
                        val ny = y + dy
                        if (nx !in 0 until w || ny !in 0 until h) continue
                        val nc = pixels[ny * w + nx]
                        if (Color.alpha(nc) < 32) continue
                        sr += Color.red(nc)
                        sg += Color.green(nc)
                        sb += Color.blue(nc)
                        cnt++
                    }
                }
                val mr = if (cnt > 0) sr / cnt else cr
                val mg = if (cnt > 0) sg / cnt else cg
                val mb = if (cnt > 0) sb / cnt else cb

                val sharpR = (cr + ((cr - mr) * 0.22f)).roundToInt().coerceIn(0, 255)
                val sharpG = (cg + ((cg - mg) * 0.22f)).roundToInt().coerceIn(0, 255)
                val sharpB = (cb + ((cb - mb) * 0.22f)).roundToInt().coerceIn(0, 255)

                Color.colorToHSV(Color.rgb(sharpR, sharpG, sharpB), hsv)
                hsv[1] = (hsv[1] * 1.07f).coerceIn(0f, 1f)
                val v = hsv[2]
                hsv[2] = (0.03f + v * 0.97f).let {
                    if (it < 0.5f) it * 0.98f else (it + (it - 0.5f) * 0.08f)
                }.coerceIn(0f, 1f)

                out[idx] = Color.HSVToColor(255, hsv)
            }
        }
        return out
    }

    private fun extractSketchLineArt(pixels: IntArray, w: Int, h: Int): IntArray {
        val luma = FloatArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val a = Color.alpha(c)
            if (a < 32) {
                luma[i] = 255f
            } else {
                luma[i] = 0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)
            }
        }

        // Integral image for fast O(1) adaptive paper threshold (eliminates uneven phone camera shadow)
        val stride = w + 1
        val integral = DoubleArray((w + 1) * (h + 1))
        for (y in 0 until h) {
            var rowSum = 0.0
            for (x in 0 until w) {
                rowSum += luma[y * w + x]
                integral[(y + 1) * stride + (x + 1)] = integral[y * stride + (x + 1)] + rowSum
            }
        }

        val radius = max(5, min(w, h) / 14)
        val rawInk = BooleanArray(w * h)
        for (y in 0 until h) {
            val y0 = max(0, y - radius)
            val y1 = min(h - 1, y + radius)
            for (x in 0 until w) {
                val x0 = max(0, x - radius)
                val x1 = min(w - 1, x + radius)
                val area = ((x1 - x0 + 1) * (y1 - y0 + 1)).toDouble()
                val sum = integral[(y1 + 1) * stride + (x1 + 1)] -
                    integral[y0 * stride + (x1 + 1)] -
                    integral[(y1 + 1) * stride + x0] +
                    integral[y0 * stride + x0]
                val localMean = (sum / area).toFloat()
                val pxLuma = luma[y * w + x]
                // Ink is noticeably darker than surrounding paper mean
                if (pxLuma < localMean - 18f && pxLuma < 205f) {
                    rawInk[y * w + x] = true
                }
            }
        }

        // Despeckle isolated 1px dots while preserving continuous pencil strokes
        val out = IntArray(w * h)
        val inkColor = 0xFF141824.toInt()
        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                if (!rawInk[idx]) continue
                var neighbors = 0
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = x + dx
                        val ny = y + dy
                        if (nx in 0 until w && ny in 0 until h && rawInk[ny * w + nx]) {
                            neighbors++
                        }
                    }
                }
                if (neighbors >= 1) {
                    out[idx] = inkColor
                }
            }
        }
        return out
    }

    private fun stripBorderBackgroundAndSmooth(
        pixels: IntArray,
        w: Int,
        h: Int,
        tolerance: Float
    ): IntArray {
        val smoothed = edgePreservingSmooth3x3(pixels, w, h)
        // Check if already transparent
        var alreadyHasTransparency = false
        for (p in smoothed) {
            if (Color.alpha(p) < 64) {
                alreadyHasTransparency = true
                break
            }
        }
        if (alreadyHasTransparency) return smoothed

        // Estimate backdrop color from border median/mean
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var count = 0
        for (x in 0 until w) {
            val top = smoothed[x]
            val bot = smoothed[(h - 1) * w + x]
            sumR += Color.red(top) + Color.red(bot)
            sumG += Color.green(top) + Color.green(bot)
            sumB += Color.blue(top) + Color.blue(bot)
            count += 2
        }
        for (y in 1 until h - 1) {
            val left = smoothed[y * w]
            val right = smoothed[y * w + (w - 1)]
            sumR += Color.red(left) + Color.red(right)
            sumG += Color.green(left) + Color.green(right)
            sumB += Color.blue(left) + Color.blue(right)
            count += 2
        }
        val bgR = (sumR / count.coerceAtLeast(1)).toInt()
        val bgG = (sumG / count.coerceAtLeast(1)).toInt()
        val bgB = (sumB / count.coerceAtLeast(1)).toInt()

        val maxDist = (tolerance * 441.67f).coerceAtLeast(22f)
        val maxDistSq = maxDist * maxDist

        fun matchesBg(argb: Int): Boolean {
            if (Color.alpha(argb) < 32) return true
            val dr = (Color.red(argb) - bgR).toFloat()
            val dg = (Color.green(argb) - bgG).toFloat()
            val db = (Color.blue(argb) - bgB).toFloat()
            return (dr * dr + dg * dg + db * db) <= maxDistSq
        }

        // Flood fill from all 4 outer edges so matching interior colors (like white eyes) stay intact
        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        fun enqueue(x: Int, y: Int) {
            val idx = y * w + x
            if (!visited[idx] && matchesBg(smoothed[idx])) {
                visited[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until w) {
            enqueue(x, 0)
            enqueue(x, h - 1)
        }
        for (y in 0 until h) {
            enqueue(0, y)
            enqueue(w - 1, y)
        }

        while (head < tail) {
            val cur = queue[head++]
            val cx = cur % w
            val cy = cur / w
            if (cx > 0) enqueue(cx - 1, cy)
            if (cx < w - 1) enqueue(cx + 1, cy)
            if (cy > 0) enqueue(cx, cy - 1)
            if (cy < h - 1) enqueue(cx, cy + 1)
        }

        // Safety: if border flood-fill stripped >94% of pixels, subject blended with border; keep original
        if (tail >= (w * h * 0.94f).toInt()) {
            return smoothed
        }

        val out = smoothed.copyOf()
        for (i in 0 until tail) {
            out[queue[i]] = 0
        }
        return out
    }

    private fun edgePreservingSmooth3x3(pixels: IntArray, w: Int, h: Int): IntArray {
        val out = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val c = pixels[y * w + x]
                val a = Color.alpha(c)
                if (a < 32) continue
                val cr = Color.red(c)
                val cg = Color.green(c)
                val cb = Color.blue(c)
                var sr = cr * 2
                var sg = cg * 2
                var sb = cb * 2
                var wt = 2

                for (dy in -1..1) {
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = x + dx
                        val ny = y + dy
                        if (nx !in 0 until w || ny !in 0 until h) continue
                        val nc = pixels[ny * w + nx]
                        if (Color.alpha(nc) < 32) continue
                        val diff = abs(Color.red(nc) - cr) + abs(Color.green(nc) - cg) + abs(Color.blue(nc) - cb)
                        if (diff < 85) {
                            sr += Color.red(nc)
                            sg += Color.green(nc)
                            sb += Color.blue(nc)
                            wt++
                        }
                    }
                }
                out[y * w + x] = Color.argb(a, sr / wt, sg / wt, sb / wt)
            }
        }
        return out
    }

    private fun cropTightNonEmpty(pixels: IntArray, w: Int, h: Int): Triple<IntArray, Int, Int> {
        var minX = w
        var maxX = -1
        var minY = h
        var maxY = -1
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (Color.alpha(pixels[y * w + x]) >= 32) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return Triple(pixels, w, h)
        val cw = (maxX - minX + 1).coerceAtLeast(1)
        val ch = (maxY - minY + 1).coerceAtLeast(1)
        val cropped = IntArray(cw * ch)
        for (y in 0 until ch) {
            System.arraycopy(pixels, (minY + y) * w + minX, cropped, y * cw, cw)
        }
        return Triple(cropped, cw, ch)
    }

    private fun fitIntoTargetGrid(
        src: IntArray,
        sw: Int,
        sh: Int,
        tw: Int,
        th: Int
    ): IntArray {
        val margin = max(1, min(tw, th) / 14)
        val availW = (tw - margin * 2).coerceAtLeast(4)
        val availH = (th - margin * 2).coerceAtLeast(4)
        val ratio = min(availW.toFloat() / sw.toFloat(), availH.toFloat() / sh.toFloat())
        val drawW = (sw * ratio).roundToInt().coerceIn(1, tw)
        val drawH = (sh * ratio).roundToInt().coerceIn(1, th)
        val offX = (tw - drawW) / 2
        val offY = (th - drawH) / 2

        val out = IntArray(tw * th)
        for (dy in 0 until drawH) {
            val sy0 = ((dy * sh) / drawH).coerceIn(0, sh - 1)
            val sy1 = (((dy + 1) * sh) / drawH).coerceIn(sy0 + 1, sh)
            for (dx in 0 until drawW) {
                val sx0 = ((dx * sw) / drawW).coerceIn(0, sw - 1)
                val sx1 = (((dx + 1) * sw) / drawW).coerceIn(sx0 + 1, sw)

                var rSum = 0L
                var gSum = 0L
                var bSum = 0L
                var opaqueCount = 0
                var totalCount = 0
                for (sy in sy0 until sy1) {
                    val rowOff = sy * sw
                    for (sx in sx0 until sx1) {
                        totalCount++
                        val c = src[rowOff + sx]
                        if (Color.alpha(c) >= 32) {
                            rSum += Color.red(c)
                            gSum += Color.green(c)
                            bSum += Color.blue(c)
                            opaqueCount++
                        }
                    }
                }
                if (opaqueCount > 0 && opaqueCount * 2 >= totalCount) {
                    out[(offY + dy) * tw + (offX + dx)] = Color.argb(
                        255,
                        (rSum / opaqueCount).toInt(),
                        (gSum / opaqueCount).toInt(),
                        (bSum / opaqueCount).toInt()
                    )
                }
            }
        }
        return out
    }
}
