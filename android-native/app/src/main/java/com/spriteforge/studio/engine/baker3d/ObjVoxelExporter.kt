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
import java.io.BufferedOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure Kotlin offline Wavefront (.obj + .mtl) mesh exporter.
 * Uses neighbor hidden-face culling, ground-aligned Y=0 origin,
 * 6 axis-aligned vertex normals, and per-color PBR/Kd/Ks/Ke materials.
 */
object ObjVoxelExporter {

    private data class FaceDef(
        val normalIndex1Based: Int,
        val nx: Int,
        val ny: Int,
        val nz: Int,
        val v0: FloatArray,
        val v1: FloatArray,
        val v2: FloatArray,
        val v3: FloatArray
    )

    private val FACES = arrayOf(
        // 1: +Y top
        FaceDef(1, 0, 1, 0, floatArrayOf(0f, 1f, 1f), floatArrayOf(1f, 1f, 1f), floatArrayOf(1f, 1f, 0f), floatArrayOf(0f, 1f, 0f)),
        // 2: -Y bottom
        FaceDef(2, 0, -1, 0, floatArrayOf(0f, 0f, 0f), floatArrayOf(1f, 0f, 0f), floatArrayOf(1f, 0f, 1f), floatArrayOf(0f, 0f, 1f)),
        // 3: +Z front
        FaceDef(3, 0, 0, 1, floatArrayOf(0f, 0f, 1f), floatArrayOf(1f, 0f, 1f), floatArrayOf(1f, 1f, 1f), floatArrayOf(0f, 1f, 1f)),
        // 4: -Z back
        FaceDef(4, 0, 0, -1, floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 0f, 0f), floatArrayOf(0f, 1f, 0f), floatArrayOf(1f, 1f, 0f)),
        // 5: +X right
        FaceDef(5, 1, 0, 0, floatArrayOf(1f, 0f, 1f), floatArrayOf(1f, 0f, 0f), floatArrayOf(1f, 1f, 0f), floatArrayOf(1f, 1f, 1f)),
        // 6: -X left
        FaceDef(6, -1, 0, 0, floatArrayOf(0f, 0f, 0f), floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 1f, 1f), floatArrayOf(0f, 1f, 0f))
    )

    data class ObjMtlPayload(
        val objText: String,
        val mtlText: String,
        val safeName: String,
        val faceCount: Int
    )

    suspend fun exportObjZipToUri(
        context: Context,
        destUri: Uri,
        modelName: String,
        voxels: List<VoxelBlock>,
        voxelMaterials: Map<Int, VoxelMaterialProperties>
    ): Int = withContext(Dispatchers.Default) {
        val payload = buildObjAndMtl(modelName, voxels, voxelMaterials)
        withContext(Dispatchers.IO) {
            val stream = context.contentResolver.openOutputStream(destUri)
                ?: error("Could not open SAF output stream for .OBJ bundle")
            ZipOutputStream(BufferedOutputStream(stream)).use { zip ->
                zip.putNextEntry(ZipEntry("${payload.safeName}.obj"))
                zip.write(payload.objText.toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                zip.putNextEntry(ZipEntry("${payload.safeName}.mtl"))
                zip.write(payload.mtlText.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        payload.faceCount
    }

    fun buildObjAndMtl(
        modelName: String,
        voxels: List<VoxelBlock>,
        voxelMaterials: Map<Int, VoxelMaterialProperties>
    ): ObjMtlPayload {
        val safeName = modelName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "voxel_sculpt" }
        val nonEmpty = if (voxels.isEmpty()) listOf(VoxelBlock(0, 0, 0, 0xFF38BDF8.toInt())) else voxels

        var minX = Int.MAX_VALUE
        var maxX = Int.MIN_VALUE
        var minY = Int.MAX_VALUE
        var minZ = Int.MAX_VALUE
        var maxZ = Int.MIN_VALUE

        val occupied = HashSet<Triple<Int, Int, Int>>(nonEmpty.size)
        val grouped = LinkedHashMap<Pair<Int, Int>, MutableList<VoxelBlock>>()

        for (v in nonEmpty) {
            occupied.add(Triple(v.x, v.y, v.z))
            if (v.x < minX) minX = v.x
            if (v.x > maxX) maxX = v.x
            if (v.y < minY) minY = v.y
            if (v.z < minZ) minZ = v.z
            if (v.z > maxZ) maxZ = v.z

            val norm = v.colorArgb.normalizedVoxelColor()
            val props = voxelMaterials.materialFor(norm)
            val noiseTier = if (props.noise > 0.02f) {
                val h = (v.x * 73856093) xor (v.y * 19349663) xor (v.z * 83492791)
                Math.floorMod(h, 3) - 1
            } else {
                0
            }
            grouped.getOrPut(norm to noiseTier) { ArrayList() }.add(v)
        }

        val cx = (minX + maxX + 1) * 0.5f
        val cz = (minZ + maxZ + 1) * 0.5f
        val floorY = minY.toFloat()

        val objVertices = StringBuilder(nonEmpty.size * 64)
        val objFaces = StringBuilder(nonEmpty.size * 96)
        val mtlSb = StringBuilder(grouped.size * 220)
        mtlSb.append("# ShilpyPix Native Wavefront Material Library\n")

        var vCursor = 1
        var faceCount = 0

        for ((colorPair, blocks) in grouped) {
            val (colorArgb, noiseTier) = colorPair
            val hexClean = colorArgb.toHexRgbString().removePrefix("#")
            val tierTag = when {
                noiseTier < 0 -> "m1"
                noiseTier > 0 -> "p1"
                else -> "0"
            }
            val matName = "voxel_${hexClean}_$tierTag"

            var matUsed = false
            val matFaces = StringBuilder()

            for (b in blocks) {
                for (face in FACES) {
                    if (Triple(b.x + face.nx, b.y + face.ny, b.z + face.nz) in occupied) continue
                    matUsed = true
                    val verts = arrayOf(face.v0, face.v1, face.v2, face.v3)
                    for (lv in verts) {
                        val vx = b.x + lv[0] - cx
                        val vy = b.y + lv[1] - floorY
                        val vz = b.z + lv[2] - cz
                        objVertices.append(String.format(Locale.US, "v %.4f %.4f %.4f\n", vx, vy, vz))
                    }
                    val v0 = vCursor
                    val v1 = vCursor + 1
                    val v2 = vCursor + 2
                    val v3 = vCursor + 3
                    val n = face.normalIndex1Based
                    matFaces.append("f $v0//$n $v1//$n $v2//$n $v3//$n\n")
                    vCursor += 4
                    faceCount++
                }
            }

            if (matUsed) {
                objFaces.append("usemtl $matName\n")
                objFaces.append(matFaces)

                val props = voxelMaterials.materialFor(colorArgb)
                val noiseScale = (1f + noiseTier * props.noise * 0.24f).coerceIn(0.62f, 1.32f)
                val r = ((Color.red(colorArgb) / 255f) * noiseScale).coerceIn(0f, 1f)
                val g = ((Color.green(colorArgb) / 255f) * noiseScale).coerceIn(0f, 1f)
                val b = ((Color.blue(colorArgb) / 255f) * noiseScale).coerceIn(0f, 1f)
                val rough = (props.roughness + noiseTier * props.noise * 0.08f).coerceIn(0.04f, 1f)
                val spec = (0.12f + props.metallic * 0.65f).coerceIn(0.05f, 0.95f)
                val shininess = ((1f - rough) * 96f).coerceIn(4f, 128f)

                mtlSb.append("\nnewmtl $matName\n")
                mtlSb.append(String.format(Locale.US, "Ka %.4f %.4f %.4f\n", r * 0.2f, g * 0.2f, b * 0.2f))
                mtlSb.append(String.format(Locale.US, "Kd %.4f %.4f %.4f\n", r, g, b))
                mtlSb.append(String.format(Locale.US, "Ks %.4f %.4f %.4f\n", spec, spec, spec))
                mtlSb.append(String.format(Locale.US, "Ns %.2f\n", shininess))
                mtlSb.append(String.format(Locale.US, "Pr %.3f\n", rough))
                mtlSb.append(String.format(Locale.US, "Pm %.3f\n", props.metallic))
                if (props.emissive > 0.01f) {
                    val em = (props.emissive * 1.45f).coerceIn(0f, 2f)
                    mtlSb.append(String.format(Locale.US, "Ke %.4f %.4f %.4f\n", r * em, g * em, b * em))
                }
                mtlSb.append("d 1.0000\n")
                mtlSb.append("illum 2\n")
            }
        }

        val objSb = StringBuilder(objVertices.length + objFaces.length + 256)
        objSb.append("# ShilpyPix Native Wavefront OBJ\n")
        objSb.append("mtllib $safeName.mtl\n")
        objSb.append("o $safeName\n")
        objSb.append(objVertices)
        objSb.append("vn 0.0000 1.0000 0.0000\n")
        objSb.append("vn 0.0000 -1.0000 0.0000\n")
        objSb.append("vn 0.0000 0.0000 1.0000\n")
        objSb.append("vn 0.0000 0.0000 -1.0000\n")
        objSb.append("vn 1.0000 0.0000 0.0000\n")
        objSb.append("vn -1.0000 0.0000 0.0000\n")
        objSb.append(objFaces)

        return ObjMtlPayload(
            objText = objSb.toString(),
            mtlText = mtlSb.toString(),
            safeName = safeName,
            faceCount = faceCount
        )
    }
}
