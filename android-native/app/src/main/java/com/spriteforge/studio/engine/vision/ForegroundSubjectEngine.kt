package com.spriteforge.studio.engine.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class ForegroundCutoutResult(
    val bitmap: Bitmap,
    val usedNeuralSegmenter: Boolean,
    val note: String
)

/**
 * Standard Offline foreground subject isolation + fallback background separation
 * compatible with Android 7.0+ (minSdk 24) and zero bundled weights.
 */
object ForegroundSubjectEngine {

    fun decodeOrientedBitmap(context: Context, uri: Uri, maxDimPx: Int = 512): Bitmap {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val maxDim = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while ((maxDim / sampleSize) > maxDimPx) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val rawBmp = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: error("Could not decode image from URI")

        val exifOrientation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val oriented = applyExifOrientation(rawBmp, exifOrientation)
        if (oriented !== rawBmp) {
            rawBmp.recycle()
        }
        return oriented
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

    suspend fun isolateForeground(
        source: Bitmap,
        preferSmartSegmenter: Boolean = true
    ): ForegroundCutoutResult {
        if (bitmapAlreadyHasAlphaCutout(source)) {
            return ForegroundCutoutResult(
                bitmap = source.copy(Bitmap.Config.ARGB_8888, false),
                usedNeuralSegmenter = false,
                note = "Existing alpha cutout preserved"
            )
        }

        if (preferSmartSegmenter) {
            val neuralBmp = runCatching {
                withTimeoutOrNull(3800L) {
                    runOnDeviceSubjectSegmenter(source)
                }
            }.getOrNull()
            if (neuralBmp != null && hasUsefulForegroundCoverage(neuralBmp)) {
                return ForegroundCutoutResult(
                    bitmap = neuralBmp,
                    usedNeuralSegmenter = true,
                    note = "Standard Offline (Smart Cutout)"
                )
            }
            neuralBmp?.recycle()
        }

        val fallback = withContext(Dispatchers.Default) {
            stripBackdropAdaptive(source)
        }
        return ForegroundCutoutResult(
            bitmap = fallback,
            usedNeuralSegmenter = false,
            note = "Standard Offline (Adaptive Cutout)"
        )
    }

    private suspend fun runOnDeviceSubjectSegmenter(source: Bitmap): Bitmap? {
        val safeBmp = if (source.width < 32 || source.height < 32) {
            Bitmap.createScaledBitmap(source, max(32, source.width), max(32, source.height), true)
        } else if (source.config != Bitmap.Config.ARGB_8888) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            source
        }
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)
        return try {
            val input = InputImage.fromBitmap(safeBmp, 0)
            suspendCancellableCoroutine { cont ->
                segmenter.process(input)
                    .addOnSuccessListener { result ->
                        val fg = result.foregroundBitmap?.let { bmp ->
                            if (bmp.config == Bitmap.Config.ARGB_8888) bmp.copy(Bitmap.Config.ARGB_8888, true) else bmp
                        }
                        if (cont.isActive) {
                            cont.resume(fg)
                        }
                    }
                    .addOnFailureListener {
                        if (cont.isActive) {
                            cont.resume(null)
                        }
                    }
            }
        } finally {
            if (safeBmp !== source) {
                safeBmp.recycle()
            }
            runCatching { segmenter.close() }
        }
    }

    private fun bitmapAlreadyHasAlphaCutout(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return false
        var transparentCount = 0
        val stepX = max(1, w / 24)
        val stepY = max(1, h / 24)
        var sampled = 0
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                if (Color.alpha(bmp.getPixel(x, y)) < 32) {
                    transparentCount++
                }
                sampled++
                x += stepX
            }
            y += stepY
        }
        return sampled > 0 && transparentCount > sampled / 12
    }

    private fun hasUsefulForegroundCoverage(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return false
        var opaque = 0
        var total = 0
        val stepX = max(1, w / 32)
        val stepY = max(1, h / 32)
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                if (Color.alpha(bmp.getPixel(x, y)) >= 64) opaque++
                total++
                x += stepX
            }
            y += stepY
        }
        if (total == 0) return false
        val ratio = opaque.toFloat() / total.toFloat()
        return ratio in 0.03f..0.94f
    }

    fun applyMaskToBitmap(source: Bitmap, mask: FloatArray, maskW: Int, maskH: Int, threshold: Float = 0.42f): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        for (y in 0 until h) {
            val my = ((y * maskH) / h).coerceIn(0, maskH - 1)
            for (x in 0 until w) {
                val mx = ((x * maskW) / w).coerceIn(0, maskW - 1)
                val m = mask[my * maskW + mx]
                val idx = y * w + x
                if (m < threshold) {
                    pixels[idx] = 0
                } else {
                    val c = pixels[idx]
                    val a = ((m.coerceIn(0f, 1f) * 255f).roundToInt()).coerceIn(180, 255)
                    pixels[idx] = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
                }
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    /**
     * Pure-Kotlin multi-corner clustering + center-biased foreground retention
     * fallback when ML Kit dynamic model isn't cached or on non-GMS devices.
     */
    private fun stripBackdropAdaptive(source: Bitmap): Bitmap {
        val maxSide = 224
        val scale = min(1f, maxSide.toFloat() / max(source.width, source.height).coerceAtLeast(1))
        val w = (source.width * scale).roundToInt().coerceIn(16, maxSide)
        val h = (source.height * scale).roundToInt().coerceIn(16, maxSide)
        val workBmp = if (w == source.width && h == source.height) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            Bitmap.createScaledBitmap(source, w, h, true)
        }
        val pixels = IntArray(w * h)
        workBmp.getPixels(pixels, 0, w, 0, 0, w, h)

        // Collect 4 corner + border reference samples so gradients on 2 sides still strip cleanly
        val cornerSamples = ArrayList<Int>(w * 2 + h * 2)
        for (x in 0 until w step 2) {
            cornerSamples.add(pixels[x])
            cornerSamples.add(pixels[(h - 1) * w + x])
        }
        for (y in 0 until h step 2) {
            cornerSamples.add(pixels[y * w])
            cornerSamples.add(pixels[y * w + (w - 1)])
        }

        // Quantize border colors into top 3 dominant backdrop anchors
        val bins = HashMap<Int, MutableList<Int>>()
        for (c in cornerSamples) {
            val key = ((Color.red(c) ushr 5) shl 6) or ((Color.green(c) ushr 5) shl 3) or (Color.blue(c) ushr 5)
            bins.getOrPut(key) { ArrayList() }.add(c)
        }
        val anchors = bins.values.sortedByDescending { it.size }.take(3).map { group ->
            var sr = 0L
            var sg = 0L
            var sb = 0L
            for (c in group) {
                sr += Color.red(c)
                sg += Color.green(c)
                sb += Color.blue(c)
            }
            val n = group.size.coerceAtLeast(1)
            Triple((sr / n).toInt(), (sg / n).toInt(), (sb / n).toInt())
        }

        fun matchesAnyAnchor(argb: Int, tolSq: Float): Boolean {
            if (Color.alpha(argb) < 32) return true
            val r = Color.red(argb)
            val g = Color.green(argb)
            val b = Color.blue(argb)
            for ((ar, ag, ab) in anchors) {
                val dr = (r - ar).toFloat()
                val dg = (g - ag).toFloat()
                val db = (b - ab).toFloat()
                if (dr * dr + dg * dg + db * db <= tolSq) return true
            }
            return false
        }

        val tolSq = 68f * 68f
        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        fun enqueue(x: Int, y: Int) {
            val idx = y * w + x
            if (!visited[idx] && matchesAnyAnchor(pixels[idx], tolSq)) {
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

        val out = pixels.copyOf()
        if (tail < (w * h * 0.94f).toInt()) {
            for (i in 0 until tail) {
                out[queue[i]] = 0
            }
        }
        workBmp.recycle()
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(out, 0, w, 0, 0, w, h)
        }
    }

    /**
     * Generates a smooth [0..1] front-facing depth relief map for Standard Offline 3D
     * using foreground distance transform + shading luminance.
     */
    fun estimateHeuristicDepthMap(rgbaBitmap: Bitmap): FloatArray {
        val w = rgbaBitmap.width.coerceAtLeast(1)
        val h = rgbaBitmap.height.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        rgbaBitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val solid = BooleanArray(w * h)
        val luma = FloatArray(w * h)
        val inf = w + h + 4
        val dist = IntArray(w * h)

        for (i in pixels.indices) {
            val c = pixels[i]
            if (Color.alpha(c) >= 32) {
                solid[i] = true
                dist[i] = inf
                luma[i] = (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f
            }
        }

        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                if (!solid[i]) continue
                var d = dist[i]
                d = if (x > 0) min(d, dist[i - 1] + 1) else 1
                d = if (y > 0) min(d, dist[i - w] + 1) else 1
                dist[i] = d
            }
        }
        for (y in h - 1 downTo 0) {
            for (x in w - 1 downTo 0) {
                val i = y * w + x
                if (!solid[i]) continue
                var d = dist[i]
                d = if (x < w - 1) min(d, dist[i + 1] + 1) else 1
                d = if (y < h - 1) min(d, dist[i + w] + 1) else 1
                dist[i] = d
            }
        }

        var maxDist = 1
        for (i in pixels.indices) {
            if (solid[i] && dist[i] > maxDist) maxDist = dist[i]
        }

        val depth = FloatArray(w * h)
        for (i in pixels.indices) {
            if (!solid[i]) continue
            val dn = (dist[i].toFloat() / maxDist.toFloat()).coerceIn(0f, 1f)
            val bulge = sqrt(dn)
            val relief = (luma[i] - 0.35f) * 0.25f
            depth[i] = (0.18f + bulge * 0.72f + relief).coerceIn(0.08f, 1f)
        }
        return depth
    }
}
