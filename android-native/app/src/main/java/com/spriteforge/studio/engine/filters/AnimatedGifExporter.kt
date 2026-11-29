package com.spriteforge.studio.engine.filters

import android.graphics.Bitmap
import android.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlin.math.abs

/**
 * Pure Kotlin offline GIF89a LZW animated sprite exporter with transparent background
 * and infinite Netscape loop support.
 */
object AnimatedGifExporter {

    suspend fun exportAnimatedGif(
        frames: List<Bitmap>,
        delayMs: Int,
        outputStream: OutputStream
    ) = exportAnimatedGif(frames, List(frames.size) { delayMs }, outputStream)

    suspend fun exportAnimatedGif(
        frames: List<Bitmap>,
        frameDelaysMs: List<Int>,
        outputStream: OutputStream
    ) = withContext(Dispatchers.Default) {
        if (frames.isEmpty()) error("No frames to export")
        val width = frames.first().width.coerceIn(1, 1024)
        val height = frames.first().height.coerceIn(1, 1024)

        withContext(Dispatchers.IO) {
            val out = outputStream
            // GIF89a header
            out.write("GIF89a".toByteArray(Charsets.US_ASCII))
            // Logical screen descriptor: width, height, flags=0 (no global CT), bg=0, aspect=0
            writeShortLe(out, width)
            writeShortLe(out, height)
            out.write(0x70) // 8-bit color resolution, no global color table
            out.write(0x00)
            out.write(0x00)

            // NETSCAPE 2.0 Application Extension (infinite loop)
            out.write(0x21)
            out.write(0xFF)
            out.write(0x0B)
            out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
            out.write(0x03)
            out.write(0x01)
            writeShortLe(out, 0) // 0 = loop forever
            out.write(0x00)

            frames.forEachIndexed { idx, bmp ->
                val delayMs = frameDelaysMs.getOrElse(idx) { 120 }
                val delayCs = (delayMs / 10).coerceIn(2, 6000)
                val scaled = if (bmp.width == width && bmp.height == height) {
                    bmp
                } else {
                    Bitmap.createScaledBitmap(bmp, width, height, false)
                }
                writeFrameBlock(out, scaled, width, height, delayCs)
                if (scaled !== bmp) scaled.recycle()
            }

            // GIF Trailer
            out.write(0x3B)
            out.flush()
        }
    }

    private fun writeFrameBlock(
        out: OutputStream,
        bmp: Bitmap,
        width: Int,
        height: Int,
        delayCs: Int
    ) {
        val pixels = IntArray(width * height)
        bmp.getPixels(pixels, 0, width, 0, 0, width, height)

        // Build local palette of up to 255 opaque colors; index 0 is reserved for transparency
        val uniqueColors = LinkedHashMap<Int, Int>(256)
        for (p in pixels) {
            val a = (p ushr 24) and 0xFF
            if (a < 64) continue
            val rgb = p or 0xFF000000.toInt()
            if (!uniqueColors.containsKey(rgb) && uniqueColors.size < 255) {
                uniqueColors[rgb] = uniqueColors.size + 1
            }
        }

        val paletteList = IntArray(256)
        for ((rgb, idx) in uniqueColors) {
            paletteList[idx] = rgb
        }

        // Graphic Control Extension: disposal = 2 (restore bg), transparent flag = 1, transparent index = 0
        out.write(0x21)
        out.write(0xF9)
        out.write(0x04)
        out.write(0x09) // 000 010 (restore to bg) 0 1 (transparent)
        writeShortLe(out, delayCs)
        out.write(0x00) // transparent index 0
        out.write(0x00)

        // Image Descriptor
        out.write(0x2C)
        writeShortLe(out, 0)
        writeShortLe(out, 0)
        writeShortLe(out, width)
        writeShortLe(out, height)
        out.write(0x87) // Local color table flag = 1, size = 7 -> 2^(7+1) = 256 entries

        // Local Color Table (256 * 3 bytes)
        for (i in 0 until 256) {
            val c = paletteList[i]
            out.write(Color.red(c))
            out.write(Color.green(c))
            out.write(Color.blue(c))
        }

        // Map pixels to palette indices
        val indexed = ByteArray(pixels.size)
        val paletteCount = uniqueColors.size
        for (i in pixels.indices) {
            val p = pixels[i]
            val a = (p ushr 24) and 0xFF
            if (a < 64 || paletteCount == 0) {
                indexed[i] = 0
            } else {
                val rgb = p or 0xFF000000.toInt()
                val exact = uniqueColors[rgb]
                if (exact != null) {
                    indexed[i] = exact.toByte()
                } else {
                    indexed[i] = findNearestPaletteIndex(rgb, paletteList, paletteCount).toByte()
                }
            }
        }

        // LZW Image Data
        val minCodeSize = 8
        out.write(minCodeSize)
        val lzwBytes = lzwEncode(indexed, minCodeSize)
        var offset = 0
        while (offset < lzwBytes.size) {
            val chunk = minOf(255, lzwBytes.size - offset)
            out.write(chunk)
            out.write(lzwBytes, offset, chunk)
            offset += chunk
        }
        out.write(0x00) // block terminator
    }

    private fun findNearestPaletteIndex(argb: Int, palette: IntArray, count: Int): Int {
        val r = Color.red(argb)
        val g = Color.green(argb)
        val b = Color.blue(argb)
        var bestIdx = 1
        var bestDist = Int.MAX_VALUE
        for (i in 1..count) {
            val pc = palette[i]
            val dist = abs(r - Color.red(pc)) + abs(g - Color.green(pc)) + abs(b - Color.blue(pc))
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = i
                if (dist == 0) break
            }
        }
        return bestIdx
    }

    private fun lzwEncode(pixels: ByteArray, minCodeSize: Int): ByteArray {
        val clearCode = 1 shl minCodeSize
        val eoiCode = clearCode + 1

        val out = ByteArrayOutputStream(pixels.size / 2 + 64)
        var bitBuffer = 0
        var bitCount = 0

        fun emitCode(code: Int, codeBits: Int) {
            bitBuffer = bitBuffer or (code shl bitCount)
            bitCount += codeBits
            while (bitCount >= 8) {
                out.write(bitBuffer and 0xFF)
                bitBuffer = bitBuffer ushr 8
                bitCount -= 8
            }
        }

        var codeSize = minCodeSize + 1
        var nextCode = eoiCode + 1
        val table = HashMap<Long, Int>(4096)

        emitCode(clearCode, codeSize)
        if (pixels.isEmpty()) {
            emitCode(eoiCode, codeSize)
            if (bitCount > 0) out.write(bitBuffer and 0xFF)
            return out.toByteArray()
        }

        var prefix = pixels[0].toInt() and 0xFF
        for (i in 1 until pixels.size) {
            val k = pixels[i].toInt() and 0xFF
            val key = (prefix.toLong() shl 12) or k.toLong()
            val existing = table[key]
            if (existing != null) {
                prefix = existing
            } else {
                emitCode(prefix, codeSize)
                if (nextCode < 4096) {
                    table[key] = nextCode
                    if (nextCode == (1 shl codeSize) && codeSize < 12) {
                        codeSize++
                    }
                    nextCode++
                } else {
                    emitCode(clearCode, codeSize)
                    table.clear()
                    codeSize = minCodeSize + 1
                    nextCode = eoiCode + 1
                }
                prefix = k
            }
        }

        emitCode(prefix, codeSize)
        emitCode(eoiCode, codeSize)
        if (bitCount > 0) out.write(bitBuffer and 0xFF)
        return out.toByteArray()
    }

    private fun writeShortLe(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }
}
