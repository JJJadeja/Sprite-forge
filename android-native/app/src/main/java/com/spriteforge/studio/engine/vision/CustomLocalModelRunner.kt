package com.spriteforge.studio.engine.vision

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.provider.OpenableColumns
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class CustomModelSlot(val filePrefix: String, val label: String) {
    CUTOUT("cutout", "Cutout Model"),
    DEPTH("depth", "Depth Model")
}

data class ImportedModelInfo(
    val savedPath: String,
    val displayName: String,
    val sizeMb: Double
)

/**
 * Executes user-supplied .onnx (ONNX Runtime) or .tflite (LiteRT) image-to-mask /
 * image-to-depth models stored locally on device, guarded by DeviceCapabilityGuard.
 */
object CustomLocalModelRunner {

    private const val MODEL_DIR = "custom_models"

    fun importModelFromUri(
        context: Context,
        uri: Uri,
        slot: CustomModelSlot
    ): ImportedModelInfo {
        val rawName = queryDisplayName(context, uri)
            ?.ifBlank { null }
            ?: "${slot.filePrefix}_model.onnx"
        val lower = rawName.lowercase()
        val ext = when {
            lower.endsWith(".onnx") -> "onnx"
            lower.endsWith(".tflite") || lower.endsWith(".litert") -> "tflite"
            else -> error("Unsupported file '$rawName'. Select a .onnx or .tflite model file.")
        }

        val dir = File(context.filesDir, MODEL_DIR).apply { mkdirs() }
        // Remove previous model in the same slot to prevent disk buildup
        dir.listFiles()?.forEach { f ->
            if (f.name.startsWith("${slot.filePrefix}_")) {
                f.delete()
            }
        }

        val destFile = File(dir, "${slot.filePrefix}_${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        } ?: error("Could not read selected model file")

        val sizeMb = destFile.length().toDouble() / (1024.0 * 1024.0)
        val cap = DeviceCapabilityGuard.inspect(context)
        if (!cap.canSafelyRunModelMb(sizeMb)) {
            // Keep warning clear; delete oversized file on low-RAM 32-bit devices to protect stability
            if (!cap.is64Bit) {
                destFile.delete()
                error(
                    "Model '${rawName}' (${"%.1f".format(sizeMb)} MB) exceeds safe 32-bit limit " +
                        "(${cap.maxSafeLocalModelMb} MB). Use Standard Offline or Custom Server."
                )
            }
        }

        return ImportedModelInfo(
            savedPath = destFile.absolutePath,
            displayName = rawName,
            sizeMb = sizeMb
        )
    }

    fun deleteModelFile(path: String) {
        if (path.isBlank()) return
        runCatching { File(path).delete() }
    }

    fun runSpatialMapInference(
        context: Context,
        modelPath: String,
        source: Bitmap,
        isDepthOutput: Boolean
    ): Pair<FloatArray, Pair<Int, Int>>? {
        if (modelPath.isBlank()) return null
        val file = File(modelPath)
        if (!file.exists() || !file.canRead()) return null

        val cap = DeviceCapabilityGuard.inspect(context)
        val sizeMb = file.length().toDouble() / (1024.0 * 1024.0)
        if (!cap.canSafelyRunModelMb(sizeMb) && !cap.is64Bit) {
            return null
        }

        val lower = file.name.lowercase()
        return when {
            lower.endsWith(".onnx") -> runOnnxSpatialModel(file, source, isDepthOutput)
            lower.endsWith(".tflite") || lower.endsWith(".litert") -> runLiteRtSpatialModel(file, source, isDepthOutput)
            else -> null
        }
    }

    private fun runOnnxSpatialModel(
        modelFile: File,
        source: Bitmap,
        isDepthOutput: Boolean
    ): Pair<FloatArray, Pair<Int, Int>>? {
        val env = OrtEnvironment.getEnvironment()
        val sessionOptions = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(4)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT)
        }
        return sessionOptions.use { opts ->
            env.createSession(modelFile.absolutePath, opts).use { session ->
                val inputEntry = session.inputInfo.entries.firstOrNull() ?: return null
                val inputName = inputEntry.key
                val tensorInfo = inputEntry.value.info as? TensorInfo ?: return null
                val rawShape = tensorInfo.shape

                // Determine NCHW vs NHWC & target H/W (fall back to 256x256 for dynamic axes)
                val isNhwc = rawShape.size == 4 && rawShape[3] == 3L
                val rawH = if (isNhwc) rawShape.getOrNull(1) else rawShape.getOrNull(2)
                val rawW = if (isNhwc) rawShape.getOrNull(2) else rawShape.getOrNull(3)
                val inH = (rawH?.toInt() ?: 256).let { if (it in 32..640) it else 256 }
                val inW = (rawW?.toInt() ?: 256).let { if (it in 32..640) it else 256 }

                val scaled = Bitmap.createScaledBitmap(source, inW, inH, true)
                val pixels = IntArray(inW * inH)
                scaled.getPixels(pixels, 0, inW, 0, 0, inW, inH)
                if (scaled !== source) scaled.recycle()

                val floatCount = 3 * inH * inW
                val inputByteBuf = ByteBuffer
                    .allocateDirect(floatCount * 4)
                    .order(ByteOrder.nativeOrder())
                val floatBuf: FloatBuffer = inputByteBuf.asFloatBuffer()

                // ImageNet-friendly [0..1] or centered normalization works broadly across vision models
                if (isNhwc) {
                    for (i in 0 until inW * inH) {
                        val c = pixels[i]
                        floatBuf.put((Color.red(c) / 255f - 0.485f) / 0.229f)
                        floatBuf.put((Color.green(c) / 255f - 0.456f) / 0.224f)
                        floatBuf.put((Color.blue(c) / 255f - 0.406f) / 0.225f)
                    }
                } else {
                    val planeSize = inW * inH
                    for (i in 0 until planeSize) {
                        floatBuf.put((Color.red(pixels[i]) / 255f - 0.485f) / 0.229f)
                    }
                    for (i in 0 until planeSize) {
                        floatBuf.put((Color.green(pixels[i]) / 255f - 0.456f) / 0.224f)
                    }
                    for (i in 0 until planeSize) {
                        floatBuf.put((Color.blue(pixels[i]) / 255f - 0.406f) / 0.225f)
                    }
                }
                floatBuf.rewind()

                val tensorShape = if (isNhwc) {
                    longArrayOf(1L, inH.toLong(), inW.toLong(), 3L)
                } else {
                    longArrayOf(1L, 3L, inH.toLong(), inW.toLong())
                }

                OnnxTensor.createTensor(env, floatBuf, tensorShape).use { inputTensor ->
                    session.run(mapOf(inputName to inputTensor)).use { outputs ->
                        val outTensor = outputs.get(0) as? OnnxTensor ?: return null
                        val outShape = outTensor.info.shape
                        val outBuf = outTensor.floatBuffer ?: return null
                        val rawOut = FloatArray(outBuf.remaining())
                        outBuf.get(rawOut)

                        val layout = inferOutputLayout(outShape, rawOut.size, inH, inW)
                        val extracted = collapseToSingleChannel(rawOut, layout, isDepthOutput)
                        val normalized = normalizeSpatialValues(extracted, isDepthOutput)
                        normalized to (layout.width to layout.height)
                    }
                }
            }
        }
    }

    private fun runLiteRtSpatialModel(
        modelFile: File,
        source: Bitmap,
        isDepthOutput: Boolean
    ): Pair<FloatArray, Pair<Int, Int>>? {
        val options = Interpreter.Options().apply {
            setNumThreads(4)
        }
        return Interpreter(modelFile, options).use { interpreter ->
            val inTensor = interpreter.getInputTensor(0)
            val inShape = inTensor.shape()
            val inType = inTensor.dataType()

            val isNchw = inShape.size == 4 && inShape[1] == 3
            val inH = (if (isNchw) inShape.getOrNull(2) else inShape.getOrNull(1))
                ?.let { if (it in 32..640) it else 256 } ?: 256
            val inW = (if (isNchw) inShape.getOrNull(3) else inShape.getOrNull(2))
                ?.let { if (it in 32..640) it else 256 } ?: 256

            val scaled = Bitmap.createScaledBitmap(source, inW, inH, true)
            val pixels = IntArray(inW * inH)
            scaled.getPixels(pixels, 0, inW, 0, 0, inW, inH)
            if (scaled !== source) scaled.recycle()

            val elemCount = 3 * inW * inH
            val inputBuffer = if (inType == DataType.UINT8) {
                ByteBuffer.allocateDirect(elemCount).order(ByteOrder.nativeOrder()).apply {
                    if (isNchw) {
                        for (c in pixels) put(Color.red(c).toByte())
                        for (c in pixels) put(Color.green(c).toByte())
                        for (c in pixels) put(Color.blue(c).toByte())
                    } else {
                        for (c in pixels) {
                            put(Color.red(c).toByte())
                            put(Color.green(c).toByte())
                            put(Color.blue(c).toByte())
                        }
                    }
                    rewind()
                }
            } else {
                ByteBuffer.allocateDirect(elemCount * 4).order(ByteOrder.nativeOrder()).apply {
                    val fb = asFloatBuffer()
                    if (isNchw) {
                        for (c in pixels) fb.put((Color.red(c) / 255f - 0.485f) / 0.229f)
                        for (c in pixels) fb.put((Color.green(c) / 255f - 0.456f) / 0.224f)
                        for (c in pixels) fb.put((Color.blue(c) / 255f - 0.406f) / 0.225f)
                    } else {
                        for (c in pixels) {
                            fb.put((Color.red(c) / 255f - 0.485f) / 0.229f)
                            fb.put((Color.green(c) / 255f - 0.456f) / 0.224f)
                            fb.put((Color.blue(c) / 255f - 0.406f) / 0.225f)
                        }
                    }
                    rewind()
                }
            }

            val outTensor = interpreter.getOutputTensor(0)
            val outShape = outTensor.shape()
            val outType = outTensor.dataType()
            val outElements = outShape.fold(1) { acc, dim -> acc * dim.coerceAtLeast(1) }
            val outBytesPerElem = if (outType == DataType.UINT8) 1 else 4
            val outputBuffer = ByteBuffer
                .allocateDirect(outElements * outBytesPerElem)
                .order(ByteOrder.nativeOrder())

            interpreter.run(inputBuffer, outputBuffer)
            outputBuffer.rewind()

            val rawOut = FloatArray(outElements)
            if (outType == DataType.UINT8) {
                for (i in 0 until outElements) {
                    rawOut[i] = (outputBuffer.get().toInt() and 0xFF) / 255f
                }
            } else {
                outputBuffer.asFloatBuffer().get(rawOut)
            }

            val longShape = outShape.map { it.toLong() }.toLongArray()
            val layout = inferOutputLayout(longShape, rawOut.size, inH, inW)
            val extracted = collapseToSingleChannel(rawOut, layout, isDepthOutput)
            val normalized = normalizeSpatialValues(extracted, isDepthOutput)
            normalized to (layout.width to layout.height)
        }
    }

    private data class SpatialOutputLayout(
        val height: Int,
        val width: Int,
        val channels: Int,
        val isNchw: Boolean
    )

    private fun inferOutputLayout(
        shape: LongArray,
        totalElements: Int,
        fallbackH: Int,
        fallbackW: Int
    ): SpatialOutputLayout {
        return when (shape.size) {
            4 -> {
                val d1 = shape[1].toInt().coerceAtLeast(1)
                val d2 = shape[2].toInt().coerceAtLeast(1)
                val d3 = shape[3].toInt().coerceAtLeast(1)
                // [N, C, H, W] vs [N, H, W, C]
                if (d1 <= 32 && d2 > 16 && d3 > 16 && d3 > d1) {
                    SpatialOutputLayout(height = d2, width = d3, channels = d1, isNchw = true)
                } else {
                    SpatialOutputLayout(height = d1, width = d2, channels = d3, isNchw = false)
                }
            }
            3 -> {
                val d0 = shape[0].toInt().coerceAtLeast(1)
                val d1 = shape[1].toInt().coerceAtLeast(1)
                val d2 = shape[2].toInt().coerceAtLeast(1)
                when {
                    d0 == 1 -> SpatialOutputLayout(height = d1, width = d2, channels = 1, isNchw = true)
                    d0 <= 32 && d1 > 16 && d2 > 16 -> SpatialOutputLayout(height = d1, width = d2, channels = d0, isNchw = true)
                    else -> SpatialOutputLayout(height = d0, width = d1, channels = d2, isNchw = false)
                }
            }
            2 -> SpatialOutputLayout(
                height = shape[0].toInt().coerceAtLeast(1),
                width = shape[1].toInt().coerceAtLeast(1),
                channels = 1,
                isNchw = false
            )
            else -> {
                val spatial = (fallbackH * fallbackW).coerceAtLeast(1)
                val ch = (totalElements / spatial).coerceAtLeast(1)
                SpatialOutputLayout(height = fallbackH, width = fallbackW, channels = ch, isNchw = false)
            }
        }
    }

    private fun collapseToSingleChannel(
        raw: FloatArray,
        layout: SpatialOutputLayout,
        isDepthOutput: Boolean
    ): FloatArray {
        val spatial = (layout.height * layout.width).coerceAtLeast(1)
        if (raw.size <= spatial || layout.channels <= 1) {
            return raw.copyOf(spatial)
        }
        val channels = layout.channels.coerceAtLeast(1)
        val out = FloatArray(spatial)

        fun readCh(pixelIdx: Int, ch: Int): Float {
            val rawIdx = if (layout.isNchw) ch * spatial + pixelIdx else pixelIdx * channels + ch
            return if (rawIdx in raw.indices && raw[rawIdx].isFinite()) raw[rawIdx] else 0f
        }

        if (isDepthOutput) {
            for (i in 0 until spatial) {
                out[i] = readCh(i, 0)
            }
            return out
        }

        if (channels == 2) {
            // Standard 2-class cutout [background, foreground]: compute softmax foreground prob
            for (i in 0 until spatial) {
                val bg = readCh(i, 0)
                val fg = readCh(i, 1)
                val maxLogit = max(bg, fg)
                val eBg = exp((bg - maxLogit).coerceIn(-20f, 0f))
                val eFg = exp((fg - maxLogit).coerceIn(-20f, 0f))
                out[i] = (eFg / (eBg + eFg).coerceAtLeast(1e-6f)).coerceIn(0f, 1f)
            }
            return out
        }

        // Multi-class segmentation [background=0, class1..N]: foreground = 1 - P(background)
        for (i in 0 until spatial) {
            var maxLogit = -Float.MAX_VALUE
            for (c in 0 until channels) {
                val v = readCh(i, c)
                if (v > maxLogit) maxLogit = v
            }
            var sumExp = 0f
            var bgExp = 0f
            for (c in 0 until channels) {
                val e = exp((readCh(i, c) - maxLogit).coerceIn(-20f, 0f))
                sumExp += e
                if (c == 0) bgExp = e
            }
            val bgProb = (bgExp / sumExp.coerceAtLeast(1e-6f)).coerceIn(0f, 1f)
            out[i] = (1f - bgProb).coerceIn(0f, 1f)
        }
        return out
    }

    private fun normalizeSpatialValues(values: FloatArray, isDepth: Boolean): FloatArray {
        if (values.isEmpty()) return values
        var minV = Float.MAX_VALUE
        var maxV = -Float.MAX_VALUE
        for (v in values) {
            if (v.isFinite()) {
                if (v < minV) minV = v
                if (v > maxV) maxV = v
            }
        }
        val out = FloatArray(values.size)
        val needsSigmoid = !isDepth && (minV < -0.2f || maxV > 1.2f)
        if (needsSigmoid) {
            for (i in values.indices) {
                val x = values[i].coerceIn(-12f, 12f)
                out[i] = (1f / (1f + exp(-x)))
            }
            return out
        }
        val span = (maxV - minV).coerceAtLeast(1e-5f)
        for (i in values.indices) {
            val v = if (values[i].isFinite()) values[i] else minV
            out[i] = ((v - minV) / span).coerceIn(0f, 1f)
        }
        return out
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')
    }
}
