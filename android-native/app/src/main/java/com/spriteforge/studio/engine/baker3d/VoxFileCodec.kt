package com.spriteforge.studio.engine.baker3d

import android.graphics.Color
import com.spriteforge.studio.domain.model.VoxelBlock
import com.spriteforge.studio.domain.model.normalizedVoxelColor
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.roundToInt

data class DecodedVoxModel(
    val gridSize: Int,
    val voxels: List<VoxelBlock>
)

object VoxFileCodec {

    private val DEFAULT_VOX_PALETTE: IntArray by lazy {
        // Fallback MagicaVoxel-inspired 256-color table if a .vox omits RGBA chunk
        IntArray(256) { idx ->
            if (idx == 0) 0
            else {
                val i = idx - 1
                val r = ((5 - (i / 36)) * 51).coerceIn(0, 255)
                val g = ((5 - ((i / 6) % 6)) * 51).coerceIn(0, 255)
                val b = ((5 - (i % 6)) * 51).coerceIn(0, 255)
                Color.rgb(r, g, b)
            }
        }
    }

    fun decodeVox(bytes: ByteArray, minGrid: Int = 12, maxGrid: Int = 16): DecodedVoxModel? {
        if (bytes.size < 20) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = ByteArray(4)
        buf.get(magic)
        if (String(magic, Charsets.US_ASCII) != "VOX ") return null
        val version = buf.int
        if (version <= 0) return null

        var sizeX = 12
        var sizeY = 12
        var sizeZ = 12
        val rawVoxels = ArrayList<IntArray>() // [x, y, z, colorIndex1Based]
        var customPalette: IntArray? = null

        fun readId(): String {
            val b = ByteArray(4)
            buf.get(b)
            return String(b, Charsets.US_ASCII)
        }

        if (buf.remaining() < 12) return null
        val rootId = readId()
        if (rootId != "MAIN") return null
        val rootContentSize = buf.int
        val rootChildrenSize = buf.int
        buf.position((buf.position() + rootContentSize).coerceAtMost(bytes.size))
        val endPos = (buf.position() + rootChildrenSize).coerceAtMost(bytes.size)

        while (buf.position() + 12 <= endPos) {
            val chunkId = readId()
            val contentSize = buf.int.coerceAtLeast(0)
            val childrenSize = buf.int.coerceAtLeast(0)
            val contentStart = buf.position()

            when (chunkId) {
                "SIZE" -> {
                    if (contentSize >= 12 && buf.remaining() >= 12) {
                        sizeX = buf.int.coerceAtLeast(1)
                        sizeY = buf.int.coerceAtLeast(1)
                        sizeZ = buf.int.coerceAtLeast(1)
                    }
                }
                "XYZI" -> {
                    if (contentSize >= 4 && buf.remaining() >= 4) {
                        val numVoxels = buf.int.coerceAtLeast(0)
                        for (i in 0 until numVoxels) {
                            if (buf.remaining() < 4) break
                            val vx = buf.get().toInt() and 0xFF
                            val vy = buf.get().toInt() and 0xFF
                            val vz = buf.get().toInt() and 0xFF
                            val ci = buf.get().toInt() and 0xFF
                            rawVoxels.add(intArrayOf(vx, vy, vz, ci))
                        }
                    }
                }
                "RGBA" -> {
                    if (contentSize >= 1024 && buf.remaining() >= 1024) {
                        val pal = IntArray(256)
                        // Chunk holds palette indices 1..255 plus trailing padding slot at 255
                        for (k in 0 until 255) {
                            val r = buf.get().toInt() and 0xFF
                            val g = buf.get().toInt() and 0xFF
                            val b = buf.get().toInt() and 0xFF
                            val a = buf.get().toInt() and 0xFF
                            pal[k + 1] = Color.argb(if (a == 0) 255 else a, r, g, b)
                        }
                        buf.int // 256th entry unused
                        customPalette = pal
                    }
                }
            }
            buf.position((contentStart + contentSize + childrenSize).coerceAtMost(endPos))
        }

        if (rawVoxels.isEmpty()) return null
        val palette = customPalette ?: DEFAULT_VOX_PALETTE
        val maxSrcDim = maxOf(sizeX, sizeY, sizeZ).coerceAtLeast(1)
        val gridSize = maxSrcDim.coerceIn(minGrid, maxGrid)
        val scale = if (maxSrcDim > gridSize) gridSize.toFloat() / maxSrcDim.toFloat() else 1f

        val offsetX = ((gridSize - (sizeX * scale)) / 2f).roundToInt().coerceAtLeast(0)
        val offsetZ = ((gridSize - (sizeY * scale)) / 2f).roundToInt().coerceAtLeast(0)

        val dedup = LinkedHashMap<Triple<Int, Int, Int>, VoxelBlock>(rawVoxels.size)
        for (entry in rawVoxels) {
            // MagicaVoxel: X=right, Y=depth, Z=up -> SpriteForge: X=right, Y=up, Z=depth
            val gx = ((entry[0] * scale).roundToInt() + offsetX).coerceIn(0, gridSize - 1)
            val gy = (entry[2] * scale).roundToInt().coerceIn(0, gridSize - 1)
            val gz = ((entry[1] * scale).roundToInt() + offsetZ).coerceIn(0, gridSize - 1)
            val cIdx = entry[3].coerceIn(1, 255)
            val argb = (palette[cIdx].takeIf { it != 0 } ?: 0xFFC0CBDC.toInt()).normalizedVoxelColor()
            dedup[Triple(gx, gy, gz)] = VoxelBlock(gx, gy, gz, argb)
        }
        return DecodedVoxModel(gridSize = gridSize, voxels = dedup.values.toList())
    }

    fun encodeVox(voxels: List<VoxelBlock>, gridSize: Int): ByteArray {
        val colorToIdx = LinkedHashMap<Int, Int>()
        val paletteEntries = IntArray(256)
        voxels.forEach { block ->
            val norm = block.colorArgb.normalizedVoxelColor()
            if (!colorToIdx.containsKey(norm) && colorToIdx.size < 255) {
                val idx1 = colorToIdx.size + 1
                colorToIdx[norm] = idx1
                paletteEntries[idx1 - 1] = norm
            }
        }

        val sizeChunk = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(gridSize.coerceIn(1, 255))
            putInt(gridSize.coerceIn(1, 255))
            putInt(gridSize.coerceIn(1, 255))
        }.array()

        val clampedVoxels = voxels.filter {
            it.x in 0 until gridSize && it.y in 0 until gridSize && it.z in 0 until gridSize
        }
        val xyziChunk = ByteBuffer.allocate(4 + clampedVoxels.size * 4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(clampedVoxels.size)
            for (v in clampedVoxels) {
                val norm = v.colorArgb.normalizedVoxelColor()
                val idx = (colorToIdx[norm] ?: 1).coerceIn(1, 255)
                // SpriteForge (X, Y=up, Z=depth) -> MagicaVoxel (X, Z=depth, Y=up)
                put(v.x.toByte())
                put(v.z.toByte())
                put(v.y.toByte())
                put(idx.toByte())
            }
        }.array()

        val rgbaChunk = ByteBuffer.allocate(1024).order(ByteOrder.LITTLE_ENDIAN).apply {
            for (k in 0 until 256) {
                val c = paletteEntries[k]
                if (c != 0) {
                    put(Color.red(c).toByte())
                    put(Color.green(c).toByte())
                    put(Color.blue(c).toByte())
                    put(255.toByte())
                } else {
                    put(0.toByte()); put(0.toByte()); put(0.toByte()); put(0.toByte())
                }
            }
        }.array()

        fun wrapChunk(id: String, content: ByteArray): ByteArray {
            return ByteBuffer.allocate(12 + content.size).order(ByteOrder.LITTLE_ENDIAN).apply {
                put(id.toByteArray(Charsets.US_ASCII))
                putInt(content.size)
                putInt(0)
                put(content)
            }.array()
        }

        val childrenBytes = ByteArrayOutputStream().apply {
            write(wrapChunk("SIZE", sizeChunk))
            write(wrapChunk("XYZI", xyziChunk))
            write(wrapChunk("RGBA", rgbaChunk))
        }.toByteArray()

        val mainHeader = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("VOX ".toByteArray(Charsets.US_ASCII))
            putInt(150)
            put("MAIN".toByteArray(Charsets.US_ASCII))
            putInt(0)
            putInt(childrenBytes.size)
        }.array()

        return ByteArrayOutputStream(mainHeader.size + childrenBytes.size).apply {
            write(mainHeader)
            write(childrenBytes)
        }.toByteArray()
    }
}
