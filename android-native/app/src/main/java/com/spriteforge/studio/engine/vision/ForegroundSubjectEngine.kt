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
 * Standard Offline foreground subject isolation + interior-hole repair & fallback background separation
 * compatible with Android 7.0+ (minSdk 24) and zero bundled weights.
 */
object ForegroundSubjectEngine {

    fun decodeOrientedBitmap(context: Context, uri: Uri, maxDimPx: Int = 512): Bitmap {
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
            val cleaned = withContext(Dispatchers.Default) {
                hardenExistingAlphaCutout(source)
            }
            return ForegroundCutoutResult(
                bitmap = cleaned,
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
                val repaired = withContext(Dispatchers.Default) {
                    repairCutoutMaskAndHoles(cutout = neuralBmp, source = source)
                }
                neuralBmp.recycle()
                if (hasUsefulForegroundCoverage(repaired)) {
                    return ForegroundCutoutResult(
                        bitmap = repaired,
                        usedNeuralSegmenter = true,
                        note = "Standard Offline (Smart Cutout)"
                    )
                }
                repaired.recycle()
            } else {
                neuralBmp?.recycle()
            }
        }

        val (fallback, fullSceneKept) = withContext(Dispatchers.Default) {
            stripBackdropAdaptive(source)
        }
        return ForegroundCutoutResult(
            bitmap = fallback,
            usedNeuralSegmenter = false,
            note = if (fullSceneKept) {
                "Standard Offline (Full Scene Kept)"
            } else {
                "Standard Offline (Adaptive Cutout)"
            }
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
                        val fg = result.foregroundBitmap?.copy(Bitmap.Config.ARGB_8888, true)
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

    /**
     * Repairs soft/perforated cutouts (such as forehead or shirt highlight dropouts from segmenters):
     * 1) Closes 1px pinholes
     * 2) Flood-fills background strictly from outer image borders so ANY enclosed interior hole
     *    inside the subject is restored from original `source` pixels
     * 3) Filters tiny detached background confetti islands
     * 4) Outputs crisp solid alpha = 255 for surviving subject pixels (no semi-transparent interior Swiss-cheese)
     */
    fun repairCutoutMaskAndHoles(cutout: Bitmap, source: Bitmap): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val alignedCutout = if (cutout.width == w && cutout.height == h) {
            cutout
        } else {
            Bitmap.createScaledBitmap(cutout, w, h, true)
        }

        val cutPixels = IntArray(w * h)
        val srcPixels = IntArray(w * h)
        alignedCutout.getPixels(cutPixels, 0, w, 0, 0, w, h)
        source.getPixels(srcPixels, 0, w, 0, 0, w, h)
        if (alignedCutout !== cutout) {
            alignedCutout.recycle()
        }

        val fgMask = BooleanArray(w * h)
        for (i in cutPixels.indices) {
            if (Color.alpha(cutPixels[i]) >= 128) {
                fgMask[i] = true
            }
        }

        // Step 1: Close tiny 1px pinholes before running border flood-fill
        val closed = fgMask.copyOf()
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val i = row + x
                if (fgMask[i]) continue
                var n = 0
                if (fgMask[i - 1]) n++
                if (fgMask[i + 1]) n++
                if (fgMask[i - w]) n++
                if (fgMask[i + w]) n++
                if (n >= 3) closed[i] = true
            }
        }

        // Step 2: Flood-fill outer background starting strictly from image edges
        val outerBg = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        fun enqueueBg(x: Int, y: Int) {
            val idx = y * w + x
            if (!outerBg[idx] && !closed[idx]) {
                outerBg[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until w) {
            enqueueBg(x, 0)
            enqueueBg(x, h - 1)
        }
        for (y in 0 until h) {
            enqueueBg(0, y)
            enqueueBg(w - 1, y)
        }

        while (head < tail) {
            val cur = queue[head++]
            val cx = cur % w
            val cy = cur / w
            if (cx > 0) enqueueBg(cx - 1, cy)
            if (cx < w - 1) enqueueBg(cx + 1, cy)
            if (cy > 0) enqueueBg(cx, cy - 1)
            if (cy < h - 1) enqueueBg(cx, cy + 1)
        }

        // Any pixel NOT reached by outer background flood-fill is solid foreground (recovers interior holes!)
        val solidFg = BooleanArray(w * h) { idx -> !outerBg[idx] }

        // Step 3: Filter tiny detached confetti components while keeping main subject & props
        val compId = IntArray(w * h)
        val compSizes = ArrayList<Int>(16)
        compSizes.add(0) // 1-based index
        var nextComp = 1
        var largestCompSize = 0
        for (startIdx in solidFg.indices) {
            if (!solidFg[startIdx] || compId[startIdx] != 0) continue
            val cid = nextComp++
            var cHead = 0
            var cTail = 0
            compId[startIdx] = cid
            queue[cTail++] = startIdx
            while (cHead < cTail) {
                val cur = queue[cHead++]
                val cx = cur % w
                val cy = cur / w
                if (cx > 0) {
                    val ni = cur - 1
                    if (solidFg[ni] && compId[ni] == 0) { compId[ni] = cid; queue[cTail++] = ni }
                }
                if (cx < w - 1) {
                    val ni = cur + 1
                    if (solidFg[ni] && compId[ni] == 0) { compId[ni] = cid; queue[cTail++] = ni }
                }
                if (cy > 0) {
                    val ni = cur - w
                    if (solidFg[ni] && compId[ni] == 0) { compId[ni] = cid; queue[cTail++] = ni }
                }
                if (cy < h - 1) {
                    val ni = cur + w
                    if (solidFg[ni] && compId[ni] == 0) { compId[ni] = cid; queue[cTail++] = ni }
                }
            }
            compSizes.add(cTail)
            if (cTail > largestCompSize) largestCompSize = cTail
        }

        val minKeepSize = max(12, largestCompSize / 35)
        val kept = BooleanArray(w * h)
        val out = IntArray(w * h)
        for (i in out.indices) {
            val cid = compId[i]
            if (cid > 0 && compSizes[cid] >= minKeepSize) {
                kept[i] = true
                val c = srcPixels[i]
                // Recover crisp opaque source pixel colors (no darkened premultiplied edge fringe or holes)
                out[i] = 0xFF000000.toInt() or (c and 0x00FFFFFF)
            }
        }

        // Step 4: Decontaminate 1-2px outer silhouette fringe where background wall bled into hair/clothes
        defringeSilhouetteEdges(
            pixels = out,
            kept = kept,
            origCutAlpha = IntArray(w * h) { Color.alpha(cutPixels[it]) },
            srcPixels = srcPixels,
            w = w,
            h = h
        )

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(out, 0, w, 0, 0, w, h)
        }
    }

    /**
     * Replaces background-blended 1-2px outer silhouette border pixels (e.g. bright white wall halo
     * around dark hair or patterned shirts) with the average color of nearby solid interior pixels.
     * Interior pixels (eyes, teeth, collars) and genuine white clothes against white walls are preserved.
     */
    private fun defringeSilhouetteEdges(
        pixels: IntArray,
        kept: BooleanArray,
        origCutAlpha: IntArray,
        srcPixels: IntArray,
        w: Int,
        h: Int
    ) {
        val total = w * h
        val isBoundary1 = BooleanArray(total)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val idx = row + x
                if (!kept[idx]) continue
                if (x == 0 || x == w - 1 || y == 0 || y == h - 1 ||
                    !kept[idx - 1] || !kept[idx + 1] || !kept[idx - w] || !kept[idx + w]
                ) {
                    isBoundary1[idx] = true
                }
            }
        }

        // Mark pixels 2px inward from the transparent background for gentle halo check
        val isBoundary2 = BooleanArray(total)
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                if (!kept[idx] || isBoundary1[idx]) continue
                if (isBoundary1[idx - 1] || isBoundary1[idx + 1] ||
                    isBoundary1[idx - w] || isBoundary1[idx + w]
                ) {
                    isBoundary2[idx] = true
                }
            }
        }

        val cleaned = pixels.copyOf()

        fun lumaOf(c: Int): Float =
            0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)

        fun avgNeighborRgb(x: Int, y: Int, radius: Int, requireInterior: Boolean): Int {
            var sr = 0L
            var sg = 0L
            var sb = 0L
            var cnt = 0
            for (dy in -radius..radius) {
                val ny = y + dy
                if (ny !in 0 until h) continue
                val nRow = ny * w
                for (dx in -radius..radius) {
                    val nx = x + dx
                    if (nx !in 0 until w) continue
                    val nIdx = nRow + nx
                    if (!kept[nIdx]) continue
                    if (requireInterior && (isBoundary1[nIdx] || isBoundary2[nIdx])) continue
                    val nc = pixels[nIdx]
                    sr += Color.red(nc)
                    sg += Color.green(nc)
                    sb += Color.blue(nc)
                    cnt++
                }
            }
            if (cnt == 0) return 0
            return Color.argb(255, (sr / cnt).toInt(), (sg / cnt).toInt(), (sb / cnt).toInt())
        }

        fun avgOuterBgLuma(x: Int, y: Int): Float {
            var sum = 0f
            var cnt = 0
            for (dy in -3..3) {
                val ny = y + dy
                if (ny !in 0 until h) continue
                val nRow = ny * w
                for (dx in -3..3) {
                    val nx = x + dx
                    if (nx !in 0 until w) continue
                    val nIdx = nRow + nx
                    if (kept[nIdx]) continue
                    sum += lumaOf(srcPixels[nIdx])
                    cnt++
                }
            }
            return if (cnt > 0) sum / cnt else -1f
        }

        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val idx = row + x
                val b1 = isBoundary1[idx]
                val b2 = isBoundary2[idx]
                if (!b1 && !b2) continue

                val cutA = origCutAlpha[idx]
                val interiorColor = avgNeighborRgb(x, y, radius = 2, requireInterior = true)
                    .let { if (it != 0) it else avgNeighborRgb(x, y, radius = 3, requireInterior = true) }
                if (interiorColor == 0) continue

                // Always decontaminate clearly soft semi-transparent outer mask pixels
                if (b1 && cutA < 228) {
                    cleaned[idx] = interiorColor
                    continue
                }

                // For 1-2px edge pixels with high alpha, only replace if clearly contaminated by nearby outer background
                val bgL = avgOuterBgLuma(x, y)
                if (bgL < 0f) continue
                val curL = lumaOf(pixels[idx])
                val intL = lumaOf(interiorColor)
                val bgToInteriorContrast = abs(bgL - intL)
                if (bgToInteriorContrast < 42f) continue // Protect genuine white shirt against white wall

                val closerToBg = abs(curL - bgL) + (if (b1) 12f else 20f) < abs(curL - intL)
                val brightSpike = bgL > intL + 42f && curL > intL + 26f
                val darkDip = bgL < intL - 42f && curL < intL - 26f
                if (closerToBg || (b1 && (brightSpike || darkDip))) {
                    cleaned[idx] = interiorColor
                }
            }
        }
        System.arraycopy(cleaned, 0, pixels, 0, total)
    }

    private fun hardenExistingAlphaCutout(source: Bitmap): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val c = pixels[i]
            pixels[i] = if (Color.alpha(c) >= 64) {
                0xFF000000.toInt() or (c and 0x00FFFFFF)
            } else {
                0
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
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
        return ratio in 0.03f..0.95f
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
                    pixels[idx] = 0xFF000000.toInt() or (c and 0x00FFFFFF)
                }
            }
        }
        val rawMasked = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
        val repaired = repairCutoutMaskAndHoles(rawMasked, source)
        rawMasked.recycle()
        return repaired
    }

    /**
     * Pure-Kotlin multi-corner clustering + border flood-fill foreground retention
     * fallback when ML Kit dynamic model isn't cached or on non-GMS devices.
     */
    private fun stripBackdropAdaptive(source: Bitmap): Pair<Bitmap, Boolean> {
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

        val cornerSamples = ArrayList<Int>(w * 2 + h * 2)
        for (x in 0 until w step 2) {
            cornerSamples.add(pixels[x])
            cornerSamples.add(pixels[(h - 1) * w + x])
        }
        for (y in 0 until h step 2) {
            cornerSamples.add(pixels[y * w])
            cornerSamples.add(pixels[y * w + (w - 1)])
        }

        val bins = HashMap<Int, MutableList<Int>>()
        for (c in cornerSamples) {
            val key = ((Color.red(c) ushr 5) shl 6) or ((Color.green(c) ushr 5) shl 3) or (Color.blue(c) ushr 5)
            bins.getOrPut(key) { ArrayList() }.add(c)
        }
        val anchors = bins.values.sortedByDescending { it.size }.take(2).map { group ->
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

        // If borders are chaotic/busy with many different colors (multi-object room/table scene),
        // keeping the full clean frame avoids shredding subjects into floating scraps.
        val topAnchorShare = (bins.values.sortedByDescending { it.size }.take(2).sumOf { it.size }).toFloat() /
            cornerSamples.size.coerceAtLeast(1).toFloat()
        if (topAnchorShare < 0.42f) {
            val fullOut = IntArray(w * h) { i -> 0xFF000000.toInt() or (pixels[i] and 0x00FFFFFF) }
            workBmp.recycle()
            return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                setPixels(fullOut, 0, w, 0, 0, w, h)
            } to true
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

        val tolSq = 36f * 36f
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

        val totalPx = w * h
        val keptFg = totalPx - tail
        val keptRatio = keptFg.toFloat() / totalPx.coerceAtLeast(1).toFloat()

        // Connected-component check rejects fragmented confetti cutouts (e.g. shiny bowls on dark tables)
        val compId = IntArray(totalPx)
        val compSizes = ArrayList<Int>(16).apply { add(0) }
        var nextComp = 1
        var largestComp = 0
        var mediumComps = 0
        val mediumThreshold = max(16, totalPx / 100)
        for (startIdx in 0 until totalPx) {
            if (visited[startIdx] || compId[startIdx] != 0) continue
            val cid = nextComp++
            var cHead = 0
            var cTail = 0
            compId[startIdx] = cid
            queue[cTail++] = startIdx
            while (cHead < cTail) {
                val cur = queue[cHead++]
                val cx = cur % w
                val cy = cur / w
                if (cx > 0) {
                    val ni = cur - 1
                    if (!visited[ni] && compId[ni] == 0) { compId[ni] = cid; queue[cTail++] = ni }
                }
                if (cx < w - 1) {
                    val ni = cur + 1
                    if (!visited[ni] && compId[ni] == 0) { compId[ni] = cid; queue[cTail++] = ni }
                }
                if (cy > 0) {
                    val ni = cur - w
                    if (!visited[ni] && compId[ni] == 0) { compId[ni] = cid; queue[cTail++] = ni }
                }
                if (cy < h - 1) {
                    val ni = cur + w
                    if (!visited[ni] && compId[ni] == 0) { compId[ni] = cid; queue[cTail++] = ni }
                }
            }
            compSizes.add(cTail)
            if (cTail > largestComp) largestComp = cTail
            if (cTail >= mediumThreshold) mediumComps++
        }

        val isFragmented = keptFg > 0 && largestComp < (keptFg * 0.55f).toInt() && mediumComps >= 3
        val keepAll = keptRatio < 0.16f || keptRatio > 0.90f || isFragmented
        val minKeepSize = max(12, largestComp / 30)

        val out = IntArray(totalPx)
        for (i in out.indices) {
            val keep = if (keepAll) {
                true
            } else {
                val cid = compId[i]
                !visited[i] && cid > 0 && compSizes[cid] >= minKeepSize
            }
            if (keep) {
                out[i] = 0xFF000000.toInt() or (pixels[i] and 0x00FFFFFF)
            }
        }
        workBmp.recycle()
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(out, 0, w, 0, 0, w, h)
        } to keepAll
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
