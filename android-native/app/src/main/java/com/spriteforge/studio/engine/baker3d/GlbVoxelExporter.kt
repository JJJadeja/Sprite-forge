package com.spriteforge.studio.engine.baker3d

import android.content.Context
import android.graphics.Color
import android.net.Uri
import com.spriteforge.studio.domain.model.VoxelBlock
import com.spriteforge.studio.domain.model.VoxelMaterialProperties
import com.spriteforge.studio.domain.model.materialFor
import com.spriteforge.studio.domain.model.normalizedVoxelColor
import com.spriteforge.studio.domain.model.toHexRgbString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.pow

/**
 * Pure Kotlin offline glTF 2.0 binary (.glb) mesh & PBR material exporter.
 * Performs neighbor hidden-face culling and groups geometry by quantized voxel color
 * with per-color PBR metallic/roughness properties.
 */
object GlbVoxelExporter {

    private data class FaceDef(
        val nx: Int,
        val ny: Int,
        val nz: Int,
        val v0: FloatArray,
        val v1: FloatArray,
        val v2: FloatArray,
        val v3: FloatArray
    )

    private val FACES = arrayOf(
        // +Y top
        FaceDef(0, 1, 0, floatArrayOf(0f, 1f, 1f), floatArrayOf(1f, 1f, 1f), floatArrayOf(1f, 1f, 0f), floatArrayOf(0f, 1f, 0f)),
        // -Y bottom
        FaceDef(0, -1, 0, floatArrayOf(0f, 0f, 0f), floatArrayOf(1f, 0f, 0f), floatArrayOf(1f, 0f, 1f), floatArrayOf(0f, 0f, 1f)),
        // +Z front
        FaceDef(0, 0, 1, floatArrayOf(0f, 0f, 1f), floatArrayOf(1f, 0f, 1f), floatArrayOf(1f, 1f, 1f), floatArrayOf(0f, 1f, 1f)),
        // -Z back
        FaceDef(0, 0, -1, floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 0f, 0f), floatArrayOf(0f, 1f, 0f), floatArrayOf(1f, 1f, 0f)),
        // +X right
        FaceDef(1, 0, 0, floatArrayOf(1f, 0f, 1f), floatArrayOf(1f, 0f, 0f), floatArrayOf(1f, 1f, 0f), floatArrayOf(1f, 1f, 1f)),
        // -X left
        FaceDef(-1, 0, 0, floatArrayOf(0f, 0f, 0f), floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 1f, 1f), floatArrayOf(0f, 1f, 0f))
    )

    suspend fun exportGlbToUri(
        context: Context,
        destUri: Uri,
        voxels: List<VoxelBlock>,
        voxelMaterials: Map<Int, VoxelMaterialProperties>
    ) = withContext(Dispatchers.Default) {
        val bytes = buildGlbBytes(voxels, voxelMaterials)
        withContext(Dispatchers.IO) {
            val out = context.contentResolver.openOutputStream(destUri)
                ?: error("Could not open output stream for GLB")
            out.use { it.write(bytes) }
        }
    }

    suspend fun writeTempBakeGlb(
        context: Context,
        voxels: List<VoxelBlock>,
        voxelMaterials: Map<Int, VoxelMaterialProperties>,
        fileName: String = "voxel_sculpt_bake.glb"
    ): Uri = withContext(Dispatchers.Default) {
        val bytes = buildGlbBytes(voxels, voxelMaterials)
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "models").apply { mkdirs() }
            File(dir, fileName).apply { writeBytes(bytes) }
        }
        Uri.fromFile(file)
    }

    suspend fun writeMultiPoseBakeGlbs(
        context: Context,
        poseVoxelFrames: List<List<VoxelBlock>>,
        voxelMaterials: Map<Int, VoxelMaterialProperties>
    ): List<Uri> = withContext(Dispatchers.Default) {
        val nonEmptyPoses = if (poseVoxelFrames.isEmpty()) listOf(emptyList()) else poseVoxelFrames
        val byteFrames = nonEmptyPoses.map { pose -> buildGlbBytes(pose, voxelMaterials) }
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "models").apply { mkdirs() }
            byteFrames.mapIndexed { idx, bytes ->
                val f = File(dir, "voxel_pose_$idx.glb").apply { writeBytes(bytes) }
                Uri.fromFile(f)
            }
        }
    }

    fun buildGlbBytes(
        voxels: List<VoxelBlock>,
        voxelMaterials: Map<Int, VoxelMaterialProperties>
    ): ByteArray {
        val nonEmpty = if (voxels.isEmpty()) listOf(VoxelBlock(0, 0, 0, 0xFF38BDF8.toInt())) else voxels

        var minX = Int.MAX_VALUE
        var maxX = Int.MIN_VALUE
        var minY = Int.MAX_VALUE
        var maxY = Int.MIN_VALUE
        var minZ = Int.MAX_VALUE
        var maxZ = Int.MIN_VALUE
        val occupied = HashSet<Triple<Int, Int, Int>>(nonEmpty.size)
        val grouped = LinkedHashMap<Pair<Int, Int>, MutableList<VoxelBlock>>()

        for (v in nonEmpty) {
            occupied.add(Triple(v.x, v.y, v.z))
            if (v.x < minX) minX = v.x
            if (v.x > maxX) maxX = v.x
            if (v.y < minY) minY = v.y
            if (v.y > maxY) maxY = v.y
            if (v.z < minZ) minZ = v.z
            if (v.z > maxZ) maxZ = v.z
            val norm = v.colorArgb.normalizedVoxelColor()
            val props = voxelMaterials.materialFor(norm)
            val noiseTier = if (props.noise > 0.02f) {
                val h = ((v.x * 73856093) xor (v.y * 19349663) xor (v.z * 83492791))
                (Math.floorMod(h, 3)) - 1 // -1, 0, +1
            } else {
                0
            }
            grouped.getOrPut(norm to noiseTier) { ArrayList() }.add(v)
        }

        val cx = (minX + maxX + 1) * 0.5f
        val cy = (minY + maxY + 1) * 0.5f
        val cz = (minZ + maxZ + 1) * 0.5f

        val posFloats = ArrayList<Float>(nonEmpty.size * 48)
        val normFloats = ArrayList<Float>(nonEmpty.size * 48)
        val indexInts = ArrayList<Int>(nonEmpty.size * 36)

        val primMinPos = floatArrayOf(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE)
        val primMaxPos = floatArrayOf(-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)

        data class PrimRange(
            val colorArgb: Int,
            val noiseTier: Int,
            val startIndex: Int,
            val indexCount: Int
        )

        val primRanges = ArrayList<PrimRange>(grouped.size)
        var vertexCursor = 0

        for ((colorPair, blocks) in grouped) {
            val (colorArgb, noiseTier) = colorPair
            val startIdx = indexInts.size
            for (b in blocks) {
                for (face in FACES) {
                    if (Triple(b.x + face.nx, b.y + face.ny, b.z + face.nz) in occupied) continue
                    val quadVerts = arrayOf(face.v0, face.v1, face.v2, face.v3)
                    for (localV in quadVerts) {
                        val px = b.x + localV[0] - cx
                        val py = b.y + localV[1] - cy
                        val pz = b.z + localV[2] - cz
                        posFloats.add(px)
                        posFloats.add(py)
                        posFloats.add(pz)

                        if (px < primMinPos[0]) primMinPos[0] = px
                        if (py < primMinPos[1]) primMinPos[1] = py
                        if (pz < primMinPos[2]) primMinPos[2] = pz
                        if (px > primMaxPos[0]) primMaxPos[0] = px
                        if (py > primMaxPos[1]) primMaxPos[1] = py
                        if (pz > primMaxPos[2]) primMaxPos[2] = pz

                        normFloats.add(face.nx.toFloat())
                        normFloats.add(face.ny.toFloat())
                        normFloats.add(face.nz.toFloat())
                    }
                    indexInts.add(vertexCursor)
                    indexInts.add(vertexCursor + 1)
                    indexInts.add(vertexCursor + 2)
                    indexInts.add(vertexCursor)
                    indexInts.add(vertexCursor + 2)
                    indexInts.add(vertexCursor + 3)
                    vertexCursor += 4
                }
            }
            val count = indexInts.size - startIdx
            if (count > 0) {
                primRanges.add(PrimRange(colorArgb, noiseTier, startIdx, count))
            }
        }

        val posByteLen = posFloats.size * 4
        val normByteLen = normFloats.size * 4
        val idxByteLen = indexInts.size * 4
        val rawBinLen = posByteLen + normByteLen + idxByteLen
        val paddedBinLen = (rawBinLen + 3) and -4

        val binBuffer = ByteBuffer.allocate(paddedBinLen).order(ByteOrder.LITTLE_ENDIAN)
        for (f in posFloats) binBuffer.putFloat(f)
        for (f in normFloats) binBuffer.putFloat(f)
        for (idx in indexInts) binBuffer.putInt(idx)
        while (binBuffer.position() < paddedBinLen) binBuffer.put(0)

        val accessors = JSONArray()
        // 0: POSITION
        accessors.put(
            JSONObject().apply {
                put("bufferView", 0)
                put("componentType", 5126) // FLOAT
                put("count", vertexCursor)
                put("type", "VEC3")
                put("min", JSONArray(primMinPos.map { it.toDouble() }))
                put("max", JSONArray(primMaxPos.map { it.toDouble() }))
            }
        )
        // 1: NORMAL
        accessors.put(
            JSONObject().apply {
                put("bufferView", 1)
                put("componentType", 5126) // FLOAT
                put("count", vertexCursor)
                put("type", "VEC3")
            }
        )

        val bufferViews = JSONArray()
        bufferViews.put(JSONObject().apply {
            put("buffer", 0)
            put("byteOffset", 0)
            put("byteLength", posByteLen)
            put("target", 34962) // ARRAY_BUFFER
        })
        bufferViews.put(JSONObject().apply {
            put("buffer", 0)
            put("byteOffset", posByteLen)
            put("byteLength", normByteLen)
            put("target", 34962)
        })
        bufferViews.put(JSONObject().apply {
            put("buffer", 0)
            put("byteOffset", posByteLen + normByteLen)
            put("byteLength", idxByteLen)
            put("target", 34963) // ELEMENT_ARRAY_BUFFER
        })

        val materials = JSONArray()
        val primitives = JSONArray()

        primRanges.forEachIndexed { i, prim ->
            val accessorIdx = 2 + i
            accessors.put(
                JSONObject().apply {
                    put("bufferView", 2)
                    put("byteOffset", prim.startIndex * 4)
                    put("componentType", 5125) // UNSIGNED_INT
                    put("count", prim.indexCount)
                    put("type", "SCALAR")
                }
            )

            val props = voxelMaterials.materialFor(prim.colorArgb)
            val noiseScale = (1f + prim.noiseTier * props.noise * 0.24f).coerceIn(0.62f, 1.32f)
            val sr = ((Color.red(prim.colorArgb) / 255f) * noiseScale).coerceIn(0f, 1f)
            val sg = ((Color.green(prim.colorArgb) / 255f) * noiseScale).coerceIn(0f, 1f)
            val sb = ((Color.blue(prim.colorArgb) / 255f) * noiseScale).coerceIn(0f, 1f)
            val r = srgbToLinear(sr)
            val g = srgbToLinear(sg)
            val b = srgbToLinear(sb)

            materials.put(
                JSONObject().apply {
                    put("name", "voxel_${prim.colorArgb.toHexRgbString()}_n${prim.noiseTier}")
                    put(
                        "pbrMetallicRoughness",
                        JSONObject().apply {
                            put("baseColorFactor", JSONArray(listOf(r, g, b, 1.0)))
                            put("metallicFactor", props.metallic.toDouble())
                            put("roughnessFactor", (props.roughness + prim.noiseTier * props.noise * 0.08f).coerceIn(0.04f, 1f).toDouble())
                        }
                    )
                    if (props.emissive > 0.01f) {
                        val emScale = (props.emissive * 1.45).coerceIn(0.0, 2.0)
                        put(
                            "emissiveFactor",
                            JSONArray(
                                listOf(
                                    (r * emScale).coerceIn(0.0, 1.0),
                                    (g * emScale).coerceIn(0.0, 1.0),
                                    (b * emScale).coerceIn(0.0, 1.0)
                                )
                            )
                        )
                    }
                }
            )

            primitives.put(
                JSONObject().apply {
                    put("attributes", JSONObject().apply {
                        put("POSITION", 0)
                        put("NORMAL", 1)
                    })
                    put("indices", accessorIdx)
                    put("material", i)
                }
            )
        }

        val gltfJson = JSONObject().apply {
            put("asset", JSONObject().apply {
                put("version", "2.0")
                put("generator", "SpriteForge Native Kotlin GLB Exporter")
            })
            put("scene", 0)
            put("scenes", JSONArray().put(JSONObject().put("nodes", JSONArray().put(0))))
            put("nodes", JSONArray().put(JSONObject().apply {
                put("name", "VoxelSculpt")
                put("mesh", 0)
            }))
            put("meshes", JSONArray().put(JSONObject().apply {
                put("name", "VoxelMesh")
                put("primitives", primitives)
            }))
            put("materials", materials)
            put("accessors", accessors)
            put("bufferViews", bufferViews)
            put("buffers", JSONArray().put(JSONObject().put("byteLength", rawBinLen)))
        }

        val jsonBytes = gltfJson.toString().toByteArray(Charsets.UTF_8)
        val paddedJsonLen = (jsonBytes.size + 3) and -4
        val totalLen = 12 + 8 + paddedJsonLen + 8 + paddedBinLen

        val out = ByteArrayOutputStream(totalLen)
        val header = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        header.putInt(0x46546C67) // "glTF"
        header.putInt(2)          // version 2
        header.putInt(totalLen)
        out.write(header.array())

        val jsonHdr = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        jsonHdr.putInt(paddedJsonLen)
        jsonHdr.putInt(0x4E4F534A) // "JSON"
        out.write(jsonHdr.array())
        out.write(jsonBytes)
        repeat(paddedJsonLen - jsonBytes.size) { out.write(0x20) }

        val binHdr = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        binHdr.putInt(paddedBinLen)
        binHdr.putInt(0x004E4942) // "BIN\0"
        out.write(binHdr.array())
        out.write(binBuffer.array())

        return out.toByteArray()
    }

    private fun srgbToLinear(c: Float): Double =
        if (c <= 0.04045f) (c / 12.92f).toDouble()
        else ((c + 0.055f) / 1.055f).toDouble().pow(2.4)
}
