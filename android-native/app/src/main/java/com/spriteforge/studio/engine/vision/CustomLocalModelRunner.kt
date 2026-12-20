package com.spriteforge.studio.engine.vision

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.provider.OpenableColumns
import com.spriteforge.studio.data.local.ModelInputNorm
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class CustomModelSlot(val filePrefix: String, val label: String) {
    CUTOUT("cutout", "Cutout Model"),
    DEPTH("depth", "Depth Model")
}

data class ModelValidationReport(
    val isCompatible: Boolean,
    val hasWarning: Boolean,
    val summary: String
)

data class ImportedModelInfo(
    val savedPath: String,
    val displayName: String,
    val sizeMb: Double,
    val validation: ModelValidationReport
)

data class CustomModelInferenceOutcome(
    val map: FloatArray?,
    val width: Int,
    val height: Int,
    val warningOrReason: String = "",
    val elapsedMs: Long = 0L
)

/**
 * Executes user-supplied .onnx (ONNX Runtime) or .tflite (LiteRT) image-to-mask /
 * image-to-depth models stored locally on device, guarded by DeviceCapabilityGuard,
 * full Throwable catching, busy-run locking, and upfront compatibility validation.
 */
object CustomLocalModelRunner {

    private const val MODEL_DIR = "custom_models"
    private val inferenceBusy = AtomicBoolean(false)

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
        if (!cap.canSafelyRunModelMb(sizeMb) && !cap.is64Bit) {
            destFile.delete()
            error(
                "Model '$rawName' (${"%.1f".format(sizeMb)} MB) exceeds safe 32-bit limit " +
                    "(${cap.maxSafeLocalModelMb} MB). Use Standard Offline or a smaller model."
            )
        }

        val report = inspectModelFile(context, destFile.absolutePath, slot)
        return ImportedModelInfo(
            savedPath = destFile.absolutePath,
            displayName = rawName,
            sizeMb = sizeMb,
            validation = report
        )
    }

    /**
     * Quickly validates an imported .onnx / .tflite file without running a heavy forward pass
     * so users immediately see whether it will work cleanly, run with a warning, or fall back.
     */
    fun inspectModelFile(
        context: Context,
        modelPath: String,
        slot: CustomModelSlot
    ): ModelValidationReport {
        if (modelPath.isBlank()) {
            return ModelValidationReport(false, false, "")
        }
        val file = File(modelPath)
        if (!file.exists() || !file.canRead()) {
            return ModelValidationReport(false, true, "✗ File missing — pick model again")
        }
        val sizeMb = file.length().toDouble() / (1024.0 * 1024.0)
        if (sizeMb < 0.01) {
            return ModelValidationReport(false, true, "✗ File is empty or corrupted")
        }

        val cap = DeviceCapabilityGuard.inspect(context)
        val sizeWarning = !cap.canSafelyRunModelMb(sizeMb)
        val lower = file.name.lowercase()
        val sizeLabel = "${"%.1f".format(sizeMb)} MB"

        return try {
            val baseReport = when {
                lower.endsWith(".onnx") -> inspectOnnxMetadata(file, slot, cap, sizeLabel)
                lower.endsWith(".tflite") || lower.endsWith(".litert") -> inspectLiteRtMetadata(file, cap, sizeLabel)
                else -> ModelValidationReport(false, true, "✗ Unsupported format — use .onnx or .tflite")
            }
            if (baseReport.isCompatible && sizeWarning) {
                ModelValidationReport(
                    isCompatible = true,
                    hasWarning = true,
                    summary = baseReport.summary.replaceFirst("✓ Ready", "⚠ Large (${cap.maxSafeLocalModelMb} MB rec.)")
                )
            } else {
                baseReport
            }
        } catch (t: Throwable) {
            val shortMsg = (t.message ?: t::class.java.simpleName).take(72)
            ModelValidationReport(
                isCompatible = false,
                hasWarning = true,
                summary = "✗ Cannot load model ($shortMsg) — will use Standard Offline"
            )
        }
    }

    private fun inspectOnnxMetadata(
        file: File,
        slot: CustomModelSlot,
        cap: DeviceVisionCapability,
        sizeLabel: String
    ): ModelValidationReport {
        val env = OrtEnvironment.getEnvironment()
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(safeThreadCount(cap))
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT)
        }
        return opts.use { sessionOpts ->
            env.createSession(file.absolutePath, sessionOpts).use { session ->
                val inEntry = session.inputInfo.entries.firstOrNull()
                    ?: return ModelValidationReport(false, true, "✗ ONNX has no input tensor")
                val inInfo = inEntry.value.info as? TensorInfo
                    ?: return ModelValidationReport(false, true, "✗ ONNX input is not a tensor")
                if (inInfo.type != OnnxJavaType.FLOAT) {
                    return ModelValidationReport(
                        false,
                        true,
                        "✗ Unsupported ONNX input (${inInfo.type}) — export FLOAT32 input (INT8 weights OK)"
                    )
                }
                val shape = inInfo.shape
                if (shape.size != 4) {
                    return ModelValidationReport(
                        false,
                        true,
                        "✗ Unsupported input rank ${shape.size}D — expected 4D image tensor"
                    )
                }
                val isNhwc = shape[3] == 3L
                val isNchw = shape[1] == 3L
                val rawH = (if (isNhwc) shape[1] else shape[2])
                val rawW = (if (isNhwc) shape[2] else shape[3])
                if (rawH > 640L || rawW > 640L) {
                    return ModelValidationReport(
                        false,
                        true,
                        "✗ Input ${rawW}×${rawH} too large for mobile CPU (max 640px)"
                    )
                }
                val outEntry = session.outputInfo.entries.firstOrNull()
                    ?: return ModelValidationReport(false, true, "✗ ONNX has no output tensor")
                val outInfo = outEntry.value.info as? TensorInfo
                    ?: return ModelValidationReport(false, true, "✗ ONNX output is not a tensor")
                if (outInfo.type != OnnxJavaType.FLOAT) {
                    return ModelValidationReport(
                        false,
                        true,
                        "✗ Unsupported ONNX output (${outInfo.type}) — expected FLOAT32 mask/depth"
                    )
                }

                val layoutLabel = when {
                    isNchw -> "NCHW"
                    isNhwc -> "NHWC"
                    else -> "4D"
                }
                val isDynamic = rawH <= 0L || rawW <= 0L
                val resolvedSize = if (isDynamic) {
                    val d = defaultDynamicDim(slot == CustomModelSlot.DEPTH, cap)
                    "${d}×${d} dynamic"
                } else {
                    "${rawW}×${rawH}"
                }
                val prefix = if (isDynamic || (!isNchw && !isNhwc)) "⚠ Works" else "✓ Ready"
                ModelValidationReport(
                    isCompatible = true,
                    hasWarning = isDynamic || (!isNchw && !isNhwc),
                    summary = "$prefix · $resolvedSize $layoutLabel FLOAT32 · $sizeLabel"
                )
            }
        }
    }

    private fun inspectLiteRtMetadata(
        file: File,
        cap: DeviceVisionCapability,
        sizeLabel: String
    ): ModelValidationReport {
        val opts = Interpreter.Options().apply {
            setNumThreads(safeThreadCount(cap))
        }
        return Interpreter(file, opts).use { interpreter ->
            val inTensor = interpreter.getInputTensor(0)
            val inShape = inTensor.shape()
            val inType = inTensor.dataType()
            if (inType != DataType.FLOAT32 && inType != DataType.UINT8 && inType != DataType.INT8) {
                return ModelValidationReport(
                    false,
                    true,
                    "✗ Unsupported TFLite input ($inType) — expected FLOAT32, UINT8, or INT8"
                )
            }
            if (inShape.size != 4) {
                return ModelValidationReport(
                    false,
                    true,
                    "✗ Unsupported TFLite input rank ${inShape.size}D — expected 4D image"
                )
            }
            val isNchw = inShape[1] == 3
            val inH = if (isNchw) inShape[2] else inShape[1]
            val inW = if (isNchw) inShape[3] else inShape[2]
            if (inH > 640 || inW > 640) {
                return ModelValidationReport(
                    false,
                    true,
                    "✗ Input ${inW}×${inH} too large for mobile CPU (max 640px)"
                )
            }

            val outTensor = interpreter.getOutputTensor(0)
            val outType = outTensor.dataType()
            if (outType != DataType.FLOAT32 && outType != DataType.UINT8 && outType != DataType.INT8) {
                return ModelValidationReport(
                    false,
                    true,
                    "✗ Unsupported TFLite output ($outType) — expected FLOAT32, UINT8, or INT8"
                )
            }
            val layoutLabel = if (isNchw) "NCHW" else "NHWC"
            ModelValidationReport(
                isCompatible = true,
                hasWarning = false,
                summary = "✓ Ready · ${inW}×${inH} $layoutLabel $inType→$outType · $sizeLabel"
            )
        }
    }

    fun deleteModelFile(path: String) {
        if (path.isBlank()) return
        runCatching { File(path).delete() }
    }

    fun runSpatialMapInference(
        context: Context,
        modelPath: String,
        source: Bitmap,
        isDepthOutput: Boolean,
        inputNorm: ModelInputNorm = ModelInputNorm.IMAGENET
    ): CustomModelInferenceOutcome {
        if (modelPath.isBlank()) {
            return CustomModelInferenceOutcome(null, 0, 0, "No model selected")
        }
        val file = File(modelPath)
        if (!file.exists() || !file.canRead()) {
            return CustomModelInferenceOutcome(null, 0, 0, "Model file missing")
        }

        val cap = DeviceCapabilityGuard.inspect(context)
        val sizeMb = file.length().toDouble() / (1024.0 * 1024.0)
        if (!cap.canSafelyRunModelMb(sizeMb) && !cap.is64Bit) {
            return CustomModelInferenceOutcome(null, 0, 0, "Model too large for 32-bit RAM")
        }

        if (!inferenceBusy.compareAndSet(false, true)) {
            return CustomModelInferenceOutcome(null, 0, 0, "Previous model run still busy")
        }

        val startMs = System.currentTimeMillis()
        return try {
            val lower = file.name.lowercase()
            val result = when {
                lower.endsWith(".onnx") -> runOnnxSpatialModel(file, source, isDepthOutput, inputNorm, cap)
                lower.endsWith(".tflite") || lower.endsWith(".litert") -> {
                    runLiteRtSpatialModel(file, source, isDepthOutput, inputNorm, cap)
                }
                else -> CustomModelInferenceOutcome(null, 0, 0, "Unsupported model format")
            }
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            result.copy(elapsedMs = elapsed)
        } catch (oom: OutOfMemoryError) {
            System.gc()
            CustomModelInferenceOutcome(null, 0, 0, "Out of memory — try a smaller model")
        } catch (t: Throwable) {
            val msg = (t.message ?: t::class.java.simpleName).replace('\n', ' ').take(60)
            CustomModelInferenceOutcome(null, 0, 0, msg)
        } finally {
            inferenceBusy.set(false)
        }
    }

    private fun safeThreadCount(cap: DeviceVisionCapability): Int {
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        return if (!cap.is64Bit || cap.totalRamMb < 3500L) {
            cores.coerceIn(1, 2)
        } else {
            cores.coerceIn(2, 4)
        }
    }

    private fun defaultDynamicDim(isDepthOutput: Boolean, cap: DeviceVisionCapability): Int {
        return when {
            // 252 is a clean multiple of 14 (18x14) so ViT depth models (e.g. Depth Anything V2) never crash
            isDepthOutput -> 252
            !cap.is64Bit || cap.totalRamMb < 3500L -> 256
            else -> 320
        }
    }

    private fun normalizeChannel(value0to255: Int, channelIdx: Int, norm: ModelInputNorm): Float {
        val x = value0to255 / 255f
        return when (norm) {
            ModelInputNorm.IMAGENET -> when (channelIdx) {
                0 -> (x - 0.485f) / 0.229f
                1 -> (x - 0.456f) / 0.224f
                else -> (x - 0.406f) / 0.225f
            }
            ModelInputNorm.RMBG_CENTERED -> x - 0.5f
            ModelInputNorm.UNIT_01 -> x
        }
    }

    private fun runOnnxSpatialModel(
        modelFile: File,
        source: Bitmap,
        isDepthOutput: Boolean,
        inputNorm: ModelInputNorm,
        cap: DeviceVisionCapability
    ): CustomModelInferenceOutcome {
        val env = OrtEnvironment.getEnvironment()
        val sessionOptions = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(safeThreadCount(cap))
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT)
        }
        return sessionOptions.use { opts ->
            env.createSession(modelFile.absolutePath, opts).use { session ->
                val inputEntry = session.inputInfo.entries.firstOrNull()
                    ?: return CustomModelInferenceOutcome(null, 0, 0, "No input tensor")
                val inputName = inputEntry.key
                val tensorInfo = inputEntry.value.info as? TensorInfo
                    ?: return CustomModelInferenceOutcome(null, 0, 0, "Input is not a tensor")
                if (tensorInfo.type != OnnxJavaType.FLOAT) {
                    return CustomModelInferenceOutcome(null, 0, 0, "Input type ${tensorInfo.type} unsupported")
                }

                val rawShape = tensorInfo.shape
                if (rawShape.size != 4) {
                    return CustomModelInferenceOutcome(null, 0, 0, "Expected 4D input tensor")
                }

                val isNhwc = rawShape[3] == 3L
                val rawH = if (isNhwc) rawShape[1] else rawShape[2]
                val rawW = if (isNhwc) rawShape[2] else rawShape[3]
                if (rawH > 640L || rawW > 640L) {
                    return CustomModelInferenceOutcome(null, 0, 0, "Input ${rawW}×${rawH} exceeds 640px")
                }
                val dynFallback = defaultDynamicDim(isDepthOutput, cap)
                val inH = if (rawH in 32L..640L) rawH.toInt() else dynFallback
                val inW = if (rawW in 32L..640L) rawW.toInt() else dynFallback

                val scaled = Bitmap.createScaledBitmap(source, inW, inH, true)
                val pixels = IntArray(inW * inH)
                scaled.getPixels(pixels, 0, inW, 0, 0, inW, inH)
                if (scaled !== source) scaled.recycle()

                val floatCount = 3 * inH * inW
                val inputByteBuf = ByteBuffer
                    .allocateDirect(floatCount * 4)
                    .order(ByteOrder.nativeOrder())
                val floatBuf: FloatBuffer = inputByteBuf.asFloatBuffer()

                if (isNhwc) {
                    for (c in pixels) {
                        floatBuf.put(normalizeChannel(Color.red(c), 0, inputNorm))
                        floatBuf.put(normalizeChannel(Color.green(c), 1, inputNorm))
                        floatBuf.put(normalizeChannel(Color.blue(c), 2, inputNorm))
                    }
                } else {
                    for (c in pixels) floatBuf.put(normalizeChannel(Color.red(c), 0, inputNorm))
                    for (c in pixels) floatBuf.put(normalizeChannel(Color.green(c), 1, inputNorm))
                    for (c in pixels) floatBuf.put(normalizeChannel(Color.blue(c), 2, inputNorm))
                }
                floatBuf.rewind()

                val tensorShape = if (isNhwc) {
                    longArrayOf(1L, inH.toLong(), inW.toLong(), 3L)
                } else {
                    longArrayOf(1L, 3L, inH.toLong(), inW.toLong())
                }

                OnnxTensor.createTensor(env, floatBuf, tensorShape).use { inputTensor ->
                    session.run(mapOf(inputName to inputTensor)).use { outputs ->
                        val outTensor = outputs.get(0) as? OnnxTensor
                            ?: return CustomModelInferenceOutcome(null, 0, 0, "Output is not a tensor")
                        val outShape = outTensor.info.shape
                        val outBuf = outTensor.floatBuffer
                            ?: return CustomModelInferenceOutcome(null, 0, 0, "Output is not FLOAT32")
                        val rawOut = FloatArray(outBuf.remaining())
                        outBuf.get(rawOut)

                        val layout = inferOutputLayout(outShape, rawOut.size, inH, inW)
                        val extracted = collapseToSingleChannel(rawOut, layout, isDepthOutput)
                        val (normalized, valid) = normalizeSpatialValuesChecked(extracted, isDepthOutput)
                        if (!valid) {
                            CustomModelInferenceOutcome(null, 0, 0, "Model returned blank/constant output")
                        } else {
                            CustomModelInferenceOutcome(normalized, layout.width, layout.height)
                        }
                    }
                }
            }
        }
    }

    private fun runLiteRtSpatialModel(
        modelFile: File,
        source: Bitmap,
        isDepthOutput: Boolean,
        inputNorm: ModelInputNorm,
        cap: DeviceVisionCapability
    ): CustomModelInferenceOutcome {
        val options = Interpreter.Options().apply {
            setNumThreads(safeThreadCount(cap))
        }
        return Interpreter(modelFile, options).use { interpreter ->
            val inTensor = interpreter.getInputTensor(0)
            val inShape = inTensor.shape()
            val inType = inTensor.dataType()
            if (inShape.size != 4) {
                return CustomModelInferenceOutcome(null, 0, 0, "Expected 4D TFLite input")
            }

            val isNchw = inShape[1] == 3
            val rawH = if (isNchw) inShape[2] else inShape[1]
            val rawW = if (isNchw) inShape[3] else inShape[2]
            if (rawH > 640 || rawW > 640) {
                return CustomModelInferenceOutcome(null, 0, 0, "Input ${rawW}×${rawH} exceeds 640px")
            }
            val inH = if (rawH in 32..640) rawH else 256
            val inW = if (rawW in 32..640) rawW else 256

            val scaled = Bitmap.createScaledBitmap(source, inW, inH, true)
            val pixels = IntArray(inW * inH)
            scaled.getPixels(pixels, 0, inW, 0, 0, inW, inH)
            if (scaled !== source) scaled.recycle()

            val elemCount = 3 * inW * inH
            val inQuant = inTensor.quantizationParams()
            val inScale = if (inQuant.scale > 0f) inQuant.scale else 1f
            val inZero = inQuant.zeroPoint

            val inputBuffer = when (inType) {
                DataType.UINT8 -> ByteBuffer.allocateDirect(elemCount).order(ByteOrder.nativeOrder()).apply {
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
                DataType.INT8 -> ByteBuffer.allocateDirect(elemCount).order(ByteOrder.nativeOrder()).apply {
                    fun quantByte(channelVal: Int, chIdx: Int): Byte {
                        val f = normalizeChannel(channelVal, chIdx, inputNorm)
                        return (f / inScale + inZero).roundToInt().coerceIn(-128, 127).toByte()
                    }
                    if (isNchw) {
                        for (c in pixels) put(quantByte(Color.red(c), 0))
                        for (c in pixels) put(quantByte(Color.green(c), 1))
                        for (c in pixels) put(quantByte(Color.blue(c), 2))
                    } else {
                        for (c in pixels) {
                            put(quantByte(Color.red(c), 0))
                            put(quantByte(Color.green(c), 1))
                            put(quantByte(Color.blue(c), 2))
                        }
                    }
                    rewind()
                }
                DataType.FLOAT32 -> ByteBuffer.allocateDirect(elemCount * 4).order(ByteOrder.nativeOrder()).apply {
                    val fb = asFloatBuffer()
                    if (isNchw) {
                        for (c in pixels) fb.put(normalizeChannel(Color.red(c), 0, inputNorm))
                        for (c in pixels) fb.put(normalizeChannel(Color.green(c), 1, inputNorm))
                        for (c in pixels) fb.put(normalizeChannel(Color.blue(c), 2, inputNorm))
                    } else {
                        for (c in pixels) {
                            fb.put(normalizeChannel(Color.red(c), 0, inputNorm))
                            fb.put(normalizeChannel(Color.green(c), 1, inputNorm))
                            fb.put(normalizeChannel(Color.blue(c), 2, inputNorm))
                        }
                    }
                    rewind()
                }
                else -> return CustomModelInferenceOutcome(null, 0, 0, "TFLite input $inType unsupported")
            }

            val outTensor = interpreter.getOutputTensor(0)
            val outShape = outTensor.shape()
            val outType = outTensor.dataType()
            val outQuant = outTensor.quantizationParams()
            val outScale = if (outQuant.scale > 0f) outQuant.scale else 1f
            val outZero = outQuant.zeroPoint
            val outElements = outShape.fold(1) { acc, dim -> acc * dim.coerceAtLeast(1) }
            val outBytesPerElem = when (outType) {
                DataType.UINT8, DataType.INT8 -> 1
                DataType.FLOAT32 -> 4
                else -> return CustomModelInferenceOutcome(null, 0, 0, "TFLite output $outType unsupported")
            }
            val outputBuffer = ByteBuffer
                .allocateDirect(outElements * outBytesPerElem)
                .order(ByteOrder.nativeOrder())

            interpreter.run(inputBuffer, outputBuffer)
            outputBuffer.rewind()

            val rawOut = FloatArray(outElements)
            when (outType) {
                DataType.UINT8 -> {
                    for (i in 0 until outElements) {
                        val u = outputBuffer.get().toInt() and 0xFF
                        rawOut[i] = if (outQuant.scale > 0f) (u - outZero) * outScale else u / 255f
                    }
                }
                DataType.INT8 -> {
                    for (i in 0 until outElements) {
                        val s = outputBuffer.get().toInt()
                        rawOut[i] = (s - outZero) * outScale
                    }
                }
                else -> outputBuffer.asFloatBuffer().get(rawOut)
            }

            val longShape = outShape.map { it.toLong() }.toLongArray()
            val layout = inferOutputLayout(longShape, rawOut.size, inH, inW)
            val extracted = collapseToSingleChannel(rawOut, layout, isDepthOutput)
            val (normalized, valid) = normalizeSpatialValuesChecked(extracted, isDepthOutput)
            if (!valid) {
                CustomModelInferenceOutcome(null, 0, 0, "Model returned blank/constant output")
            } else {
                CustomModelInferenceOutcome(normalized, layout.width, layout.height)
            }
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

    private fun normalizeSpatialValuesChecked(values: FloatArray, isDepth: Boolean): Pair<FloatArray, Boolean> {
        if (values.isEmpty()) return values to false
        var minV = Float.MAX_VALUE
        var maxV = -Float.MAX_VALUE
        var finiteCount = 0
        for (v in values) {
            if (v.isFinite()) {
                if (v < minV) minV = v
                if (v > maxV) maxV = v
                finiteCount++
            }
        }
        if (finiteCount == 0 || (maxV - minV) < 1e-4f) {
            return FloatArray(values.size) to false
        }
        val out = FloatArray(values.size)
        val needsSigmoid = !isDepth && (minV < -0.2f || maxV > 1.2f)
        if (needsSigmoid) {
            for (i in values.indices) {
                val raw = if (values[i].isFinite()) values[i] else minV
                val x = raw.coerceIn(-12f, 12f)
                out[i] = (1f / (1f + exp(-x)))
            }
            return out to true
        }
        val span = (maxV - minV).coerceAtLeast(1e-5f)
        for (i in values.indices) {
            val v = if (values[i].isFinite()) values[i] else minV
            out[i] = ((v - minV) / span).coerceIn(0f, 1f)
        }
        return out to true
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
