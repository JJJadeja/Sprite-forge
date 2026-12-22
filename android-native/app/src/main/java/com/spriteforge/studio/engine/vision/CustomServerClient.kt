package com.spriteforge.studio.engine.vision

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.Base64
import com.spriteforge.studio.data.local.CustomServerFormat
import com.spriteforge.studio.data.local.StudioPreferences
import com.spriteforge.studio.domain.model.VoxelBlock
import com.spriteforge.studio.domain.model.normalizedVoxelColor
import com.spriteforge.studio.engine.baker3d.VoxFileCodec
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

sealed class CustomServerResult {
    data class SpriteBitmap(val bitmap: Bitmap, val label: String) : CustomServerResult()
    data class DepthAndForeground(val foreground: Bitmap?, val depthMap: FloatArray, val depthW: Int, val depthH: Int, val label: String) : CustomServerResult()
    data class VoxelPayload(val voxels: List<VoxelBlock>, val gridSize: Int, val label: String) : CustomServerResult()
    data class Fallback(val reason: String) : CustomServerResult()
}

/**
 * Brand-neutral Bring-Your-Own endpoint client.
 * Never hardcodes external URLs or vendor keys; safely falls back offline on any error.
 */
object CustomServerClient {

    fun sendPhotoRequest(
        source: Bitmap,
        targetMode: String, // "2d_sprite" or "3d_voxel"
        targetWidth: Int,
        targetHeight: Int,
        prefs: StudioPreferences
    ): CustomServerResult {
        val rawUrl = prefs.customServerUrl.trim()
        if (rawUrl.isEmpty()) {
            return CustomServerResult.Fallback("Custom Server URL not set")
        }
        if (!rawUrl.startsWith("https://", ignoreCase = true)) {
            return CustomServerResult.Fallback("Custom Server URL must use https://")
        }

        return runCatching {
            val resized = resizeForUpload(source, maxDim = 512)
            val pngBytes = ByteArrayOutputStream().use { baos ->
                resized.compress(Bitmap.CompressFormat.PNG, 95, baos)
                baos.toByteArray()
            }
            if (resized !== source) resized.recycle()

            val payloadJson = JSONObject().apply {
                put("mode", targetMode)
                put("format", prefs.customServerFormat.name.lowercase())
                put("targetWidth", targetWidth)
                put("targetHeight", targetHeight)
                put("imageBase64", Base64.encodeToString(pngBytes, Base64.NO_WRAP))
            }.toString()

            val conn = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 35_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "*/*")
                val key = prefs.customServerApiKey.trim()
                if (key.isNotEmpty()) {
                    val header = prefs.customServerHeaderName.trim().ifBlank { "Authorization" }
                    val value = if (header.equals("Authorization", ignoreCase = true) && !key.contains(' ')) {
                        "Bearer $key"
                    } else {
                        key
                    }
                    setRequestProperty(header, value)
                }
            }

            try {
                conn.outputStream.use { out ->
                    out.write(payloadJson.toByteArray(Charsets.UTF_8))
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
                if (code !in 200..299 || bytes.isEmpty()) {
                    return CustomServerResult.Fallback("Custom Server HTTP $code")
                }
                val contentType = (conn.contentType ?: "").lowercase()
                parseServerResponse(bytes, contentType, prefs.customServerFormat, targetWidth)
            } finally {
                conn.disconnect()
            }
        }.getOrElse { err ->
            CustomServerResult.Fallback(err.message ?: "Custom Server unreachable")
        }
    }

    private fun parseServerResponse(
        bytes: ByteArray,
        contentType: String,
        preferredFormat: CustomServerFormat,
        targetGridSize: Int
    ): CustomServerResult {
        // 1. Check .vox magic ("VOX ")
        if (bytes.size >= 8 && bytes[0] == 'V'.code.toByte() && bytes[1] == 'O'.code.toByte() &&
            bytes[2] == 'X'.code.toByte() && bytes[3] == ' '.code.toByte()
        ) {
            val decoded = VoxFileCodec.decodeVox(bytes)
            if (decoded != null && decoded.voxels.isNotEmpty()) {
                return CustomServerResult.VoxelPayload(decoded.voxels, decoded.gridSize, "Custom Server (.vox)")
            }
        }

        // 2. Check .glb magic ("glTF")
        if (bytes.size >= 20 && bytes[0] == 'g'.code.toByte() && bytes[1] == 'l'.code.toByte() &&
            bytes[2] == 'T'.code.toByte() && bytes[3] == 'F'.code.toByte()
        ) {
            val voxelized = voxelizeSimpleGlb(bytes, targetGridSize.coerceIn(12, 32))
            if (voxelized.isNotEmpty()) {
                return CustomServerResult.VoxelPayload(voxelized, targetGridSize.coerceIn(12, 32), "Custom Server (.glb)")
            }
        }

        // 3. Direct image bytes
        if (contentType.startsWith("image/") || isPngOrJpegHeader(bytes)) {
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bmp != null) {
                return if (preferredFormat == CustomServerFormat.DEPTH_MAP) {
                    val (depth, w, h) = bitmapToDepthArray(bmp)
                    bmp.recycle()
                    CustomServerResult.DepthAndForeground(null, depth, w, h, "Custom Server (Depth)")
                } else {
                    CustomServerResult.SpriteBitmap(bmp, "Custom Server (Image)")
                }
            }
        }

        // 4. JSON payload (supports voxels[], imageBase64, depthBase64, glbBase64, voxBase64)
        val text = bytes.toString(Charsets.UTF_8).trim()
        if (text.startsWith("{")) {
            val json = JSONObject(text)

            val voxB64 = json.optString("voxBase64", json.optString("vox_base64", ""))
            if (voxB64.isNotBlank()) {
                val decodedVox = VoxFileCodec.decodeVox(decodeBase64Payload(voxB64))
                if (decodedVox != null && decodedVox.voxels.isNotEmpty()) {
                    return CustomServerResult.VoxelPayload(decodedVox.voxels, decodedVox.gridSize, "Custom Server (.vox)")
                }
            }

            val glbB64 = json.optString("glbBase64", json.optString("glb_base64", ""))
            if (glbB64.isNotBlank()) {
                val voxelized = voxelizeSimpleGlb(decodeBase64Payload(glbB64), targetGridSize.coerceIn(12, 32))
                if (voxelized.isNotEmpty()) {
                    return CustomServerResult.VoxelPayload(voxelized, targetGridSize.coerceIn(12, 32), "Custom Server (.glb)")
                }
            }

            val voxelsArr = json.optJSONArray("voxels")
            if (voxelsArr != null && voxelsArr.length() > 0) {
                val parsed = parseJsonVoxels(voxelsArr, json.optInt("gridSize", targetGridSize).coerceIn(12, 32))
                if (parsed.first.isNotEmpty()) {
                    return CustomServerResult.VoxelPayload(parsed.first, parsed.second, "Custom Server (Voxels)")
                }
            }

            val imgB64 = json.optString(
                "imageBase64",
                json.optString("image_base64", json.optString("spriteBase64", json.optString("data", "")))
            )
            val depthB64 = json.optString("depthBase64", json.optString("depth_base64", ""))

            val decodedSprite = if (imgB64.isNotBlank()) {
                val imgBytes = decodeBase64Payload(imgB64)
                BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size)
            } else null

            if (depthB64.isNotBlank()) {
                val dBytes = decodeBase64Payload(depthB64)
                val dBmp = BitmapFactory.decodeByteArray(dBytes, 0, dBytes.size)
                if (dBmp != null) {
                    val (depth, dw, dh) = bitmapToDepthArray(dBmp)
                    dBmp.recycle()
                    return CustomServerResult.DepthAndForeground(decodedSprite, depth, dw, dh, "Custom Server (Depth)")
                }
            }

            if (decodedSprite != null) {
                if (preferredFormat == CustomServerFormat.DEPTH_MAP) {
                    val (depth, dw, dh) = bitmapToDepthArray(decodedSprite)
                    decodedSprite.recycle()
                    return CustomServerResult.DepthAndForeground(null, depth, dw, dh, "Custom Server (Depth)")
                }
                return CustomServerResult.SpriteBitmap(decodedSprite, "Custom Server")
            }
        }

        return CustomServerResult.Fallback("Unsupported response from Custom Server")
    }

    private fun decodeBase64Payload(raw: String): ByteArray {
        val clean = raw.substringAfter("base64,", raw).trim()
        return Base64.decode(clean, Base64.DEFAULT)
    }

    private fun isPngOrJpegHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isJpg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
        return isPng || isJpg
    }

    private fun bitmapToDepthArray(bmp: Bitmap): Triple<FloatArray, Int, Int> {
        val w = bmp.width.coerceAtLeast(1)
        val h = bmp.height.coerceAtLeast(1)
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        val depth = FloatArray(w * h)
        for (i in px.indices) {
            val c = px[i]
            if (Color.alpha(c) < 16) continue
            depth[i] = ((0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f)
                .coerceIn(0f, 1f)
        }
        return Triple(depth, w, h)
    }

    private fun parseJsonVoxels(arr: JSONArray, gridSize: Int): Pair<List<VoxelBlock>, Int> {
        val map = LinkedHashMap<Triple<Int, Int, Int>, VoxelBlock>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val x = obj.optInt("x", -1).coerceIn(0, gridSize - 1)
            val y = obj.optInt("y", -1).coerceIn(0, gridSize - 1)
            val z = obj.optInt("z", -1).coerceIn(0, gridSize - 1)
            val colorVal = obj.opt("color")
            val argb = when (colorVal) {
                is Number -> colorVal.toInt().normalizedVoxelColor()
                is String -> runCatching { Color.parseColor(if (colorVal.startsWith("#")) colorVal else "#$colorVal") }
                    .getOrDefault(0xFF38BDF8.toInt()).normalizedVoxelColor()
                else -> 0xFF38BDF8.toInt()
            }
            map[Triple(x, y, z)] = VoxelBlock(x, y, z, argb)
        }
        return map.values.toList() to gridSize
    }

    /**
     * Lightweight GLB 2.0 vertex-surface voxelizer so any user server returning .glb
     * geometry lands directly inside ShilpyPix's editable voxel grid.
     */
    private fun voxelizeSimpleGlb(bytes: ByteArray, gridSize: Int): List<VoxelBlock> {
        if (bytes.size < 28) return emptyList()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buf.position(12)
        var jsonText = ""
        var binBytes = ByteArray(0)
        while (buf.remaining() >= 8) {
            val chunkLen = buf.int
            val chunkType = buf.int
            if (chunkLen <= 0 || chunkLen > buf.remaining()) break
            val chunkData = ByteArray(chunkLen)
            buf.get(chunkData)
            when (chunkType) {
                0x4E4F534A -> jsonText = chunkData.toString(Charsets.UTF_8) // JSON
                0x004E4942 -> binBytes = chunkData // BIN
            }
        }
        if (jsonText.isBlank() || binBytes.isEmpty()) return emptyList()
        return runCatching {
            val root = JSONObject(jsonText)
            val accessors = root.optJSONArray("accessors") ?: return emptyList()
            val bufferViews = root.optJSONArray("bufferViews") ?: return emptyList()
            val meshes = root.optJSONArray("meshes") ?: return emptyList()
            val materials = root.optJSONArray("materials")

            val pts = ArrayList<Pair<FloatArray, Int>>()
            var minX = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            var minZ = Float.MAX_VALUE
            var maxZ = -Float.MAX_VALUE

            for (m in 0 until meshes.length()) {
                val prims = meshes.optJSONObject(m)?.optJSONArray("primitives") ?: continue
                for (p in 0 until prims.length()) {
                    val prim = prims.optJSONObject(p) ?: continue
                    val attrs = prim.optJSONObject("attributes") ?: continue
                    val posAccIdx = attrs.optInt("POSITION", -1)
                    if (posAccIdx < 0) continue

                    val posAcc = accessors.optJSONObject(posAccIdx) ?: continue
                    val posView = bufferViews.optJSONObject(posAcc.optInt("bufferView", -1)) ?: continue
                    val posCount = posAcc.optInt("count", 0)
                    val posOffset = posView.optInt("byteOffset", 0) + posAcc.optInt("byteOffset", 0)
                    val posStride = max(12, posView.optInt("byteStride", 12))

                    var baseColor = 0xFF94A3B8.toInt()
                    val matIdx = prim.optInt("material", -1)
                    if (matIdx >= 0 && materials != null) {
                        val factor = materials.optJSONObject(matIdx)
                            ?.optJSONObject("pbrMetallicRoughness")
                            ?.optJSONArray("baseColorFactor")
                        if (factor != null && factor.length() >= 3) {
                            val r = (factor.optDouble(0, 0.7) * 255.0).roundToInt().coerceIn(0, 255)
                            val g = (factor.optDouble(1, 0.7) * 255.0).roundToInt().coerceIn(0, 255)
                            val b = (factor.optDouble(2, 0.7) * 255.0).roundToInt().coerceIn(0, 255)
                            baseColor = Color.rgb(r, g, b)
                        }
                    }

                    val binBuf = ByteBuffer.wrap(binBytes).order(ByteOrder.LITTLE_ENDIAN)
                    val step = max(1, posCount / 8000)
                    var i = 0
                    while (i < posCount) {
                        val off = posOffset + i * posStride
                        if (off + 12 <= binBytes.size) {
                            binBuf.position(off)
                            val x = binBuf.float
                            val y = binBuf.float
                            val z = binBuf.float
                            if (x.isFinite() && y.isFinite() && z.isFinite()) {
                                if (x < minX) minX = x
                                if (x > maxX) maxX = x
                                if (y < minY) minY = y
                                if (y > maxY) maxY = y
                                if (z < minZ) minZ = z
                                if (z > maxZ) maxZ = z
                                pts.add(floatArrayOf(x, y, z) to baseColor)
                            }
                        }
                        i += step
                    }
                }
            }

            if (pts.isEmpty()) return emptyList()
            val span = max(maxX - minX, max(maxY - minY, maxZ - minZ)).coerceAtLeast(1e-4f)
            val usable = (gridSize - 2).coerceAtLeast(8)
            val voxelMap = LinkedHashMap<Triple<Int, Int, Int>, VoxelBlock>()
            for ((xyz, col) in pts) {
                val vx = (1 + ((xyz[0] - minX) / span) * (usable - 1)).roundToInt().coerceIn(0, gridSize - 1)
                val vy = (1 + ((xyz[1] - minY) / span) * (usable - 1)).roundToInt().coerceIn(0, gridSize - 1)
                val vz = (1 + ((xyz[2] - minZ) / span) * (usable - 1)).roundToInt().coerceIn(0, gridSize - 1)
                voxelMap[Triple(vx, vy, vz)] = VoxelBlock(vx, vy, vz, col.normalizedVoxelColor())
            }
            voxelMap.values.toList()
        }.getOrDefault(emptyList())
    }

    private fun resizeForUpload(src: Bitmap, maxDim: Int): Bitmap {
        val longest = max(src.width, src.height).coerceAtLeast(1)
        if (longest <= maxDim) return src
        val ratio = maxDim.toFloat() / longest.toFloat()
        val w = (src.width * ratio).roundToInt().coerceAtLeast(16)
        val h = (src.height * ratio).roundToInt().coerceAtLeast(16)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }
}
