package com.spriteforge.studio.engine.baker3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.spriteforge.studio.domain.model.FrameBox
import com.spriteforge.studio.domain.model.FrameJuiceEvent
import com.spriteforge.studio.domain.model.SpritePoint
import com.spriteforge.studio.domain.model.SpriteProject
import com.spriteforge.studio.engine.canvas2d.PixelRasterizer
import kotlinx.serialization.Serializable

@Serializable
data class AtlasRect(val x: Int, val y: Int, val w: Int, val h: Int)

@Serializable
data class AtlasFrameMeta(
    val name: String,
    val direction: Int,
    val frame: Int,
    val rect: AtlasRect,
    val pivotX: Int? = null,
    val pivotY: Int? = null,
    val boxes: List<FrameBox> = emptyList(),
    val sockets: List<SpritePoint> = emptyList(),
    val juice: FrameJuiceEvent? = null,
    val trimmed: Boolean = false,
    val sourceX: Int = 0,
    val sourceY: Int = 0,
    val sourceW: Int? = null,
    val sourceH: Int? = null
)

@Serializable
data class SpriteAtlasMetadata(
    val format: String = "SpriteForgeAtlas-1.0",
    val tileWidth: Int,
    val tileHeight: Int,
    val columns: Int,
    val rows: Int,
    val trimmedAtlas: Boolean = false,
    val frames: List<AtlasFrameMeta>
)

data class BakedFrame(
    val directionIndex: Int,
    val animFrameIndex: Int,
    val bitmap: Bitmap
)

private data class TrimmedFrameInput(
    val name: String,
    val direction: Int,
    val frame: Int,
    val fullBmp: Bitmap,
    val trimX: Int,
    val trimY: Int,
    val trimW: Int,
    val trimH: Int,
    val origW: Int,
    val origH: Int,
    val trimmed: Boolean,
    val pivotX: Int? = null,
    val pivotY: Int? = null,
    val boxes: List<FrameBox> = emptyList(),
    val sockets: List<SpritePoint> = emptyList(),
    val juice: FrameJuiceEvent? = null,
    val ownsBitmap: Boolean = false
)

object SpriteSheetPacker {

    fun packBakedFrames(
        frames: List<BakedFrame>,
        tileW: Int,
        tileH: Int,
        columns: Int
    ): Pair<Bitmap, SpriteAtlasMetadata> {
        val safeCols = columns.coerceAtLeast(1)
        val rows = ((frames.size + safeCols - 1) / safeCols).coerceAtLeast(1)
        val atlas = Bitmap.createBitmap(safeCols * tileW, rows * tileH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(atlas)
        val paint = Paint().apply { isFilterBitmap = false }
        val meta = ArrayList<AtlasFrameMeta>(frames.size)

        frames.forEachIndexed { idx, item ->
            val col = idx % safeCols
            val row = idx / safeCols
            val x = col * tileW
            val y = row * tileH
            canvas.drawBitmap(item.bitmap, x.toFloat(), y.toFloat(), paint)
            meta.add(
                AtlasFrameMeta(
                    name = "dir_${item.directionIndex}_frame_${item.animFrameIndex}",
                    direction = item.directionIndex,
                    frame = item.animFrameIndex,
                    rect = AtlasRect(x, y, tileW, tileH),
                    trimmed = false,
                    sourceX = 0,
                    sourceY = 0,
                    sourceW = tileW,
                    sourceH = tileH
                )
            )
        }

        return atlas to SpriteAtlasMetadata(
            tileWidth = tileW,
            tileHeight = tileH,
            columns = safeCols,
            rows = rows,
            trimmedAtlas = false,
            frames = meta
        )
    }

    fun packTrimmedBakedFrames(
        frames: List<BakedFrame>,
        tileW: Int,
        tileH: Int
    ): Pair<Bitmap, SpriteAtlasMetadata> {
        val inputs = frames.map { item ->
            val bounds = computeOpaqueBounds(item.bitmap)
            TrimmedFrameInput(
                name = "dir_${item.directionIndex}_frame_${item.animFrameIndex}",
                direction = item.directionIndex,
                frame = item.animFrameIndex,
                fullBmp = item.bitmap,
                trimX = bounds.x,
                trimY = bounds.y,
                trimW = bounds.w,
                trimH = bounds.h,
                origW = tileW,
                origH = tileH,
                trimmed = bounds.w < tileW || bounds.h < tileH || bounds.x > 0 || bounds.y > 0,
                ownsBitmap = false
            )
        }
        return packShelfTrimmed(inputs, tileW, tileH)
    }

    fun packProjectFrames(project: SpriteProject): Pair<Bitmap, SpriteAtlasMetadata> {
        val frameCount = project.frames.size.coerceAtLeast(1)
        val atlas = Bitmap.createBitmap(
            frameCount * project.width,
            project.height,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(atlas)
        val paint = Paint().apply { isFilterBitmap = false }
        val meta = ArrayList<AtlasFrameMeta>(frameCount)

        project.frames.forEachIndexed { idx, frame ->
            val bmp = PixelRasterizer.compositeLayers(
                layers = frame.layers,
                width = project.width,
                height = project.height,
                palette = project.palette
            )
            val x = idx * project.width
            canvas.drawBitmap(bmp, x.toFloat(), 0f, paint)
            bmp.recycle()
            meta.add(
                AtlasFrameMeta(
                    name = frame.name.ifBlank { "frame_$idx" },
                    direction = 0,
                    frame = idx,
                    rect = AtlasRect(x, 0, project.width, project.height),
                    pivotX = frame.pivotX,
                    pivotY = frame.pivotY,
                    boxes = frame.boxes,
                    sockets = frame.sockets,
                    juice = frame.juice,
                    trimmed = false,
                    sourceX = 0,
                    sourceY = 0,
                    sourceW = project.width,
                    sourceH = project.height
                )
            )
        }

        return atlas to SpriteAtlasMetadata(
            tileWidth = project.width,
            tileHeight = project.height,
            columns = frameCount,
            rows = 1,
            trimmedAtlas = false,
            frames = meta
        )
    }

    fun packTrimmedProjectFrames(project: SpriteProject): Pair<Bitmap, SpriteAtlasMetadata> {
        val inputs = project.frames.mapIndexed { idx, frame ->
            val bmp = PixelRasterizer.compositeLayers(
                layers = frame.layers,
                width = project.width,
                height = project.height,
                palette = project.palette
            )
            val bounds = computeOpaqueBounds(bmp)
            TrimmedFrameInput(
                name = frame.name.ifBlank { "frame_$idx" },
                direction = 0,
                frame = idx,
                fullBmp = bmp,
                trimX = bounds.x,
                trimY = bounds.y,
                trimW = bounds.w,
                trimH = bounds.h,
                origW = project.width,
                origH = project.height,
                trimmed = bounds.w < project.width || bounds.h < project.height || bounds.x > 0 || bounds.y > 0,
                pivotX = frame.pivotX,
                pivotY = frame.pivotY,
                boxes = frame.boxes,
                sockets = frame.sockets,
                juice = frame.juice,
                ownsBitmap = true
            )
        }
        return packShelfTrimmed(inputs, project.width, project.height)
    }

    private fun packShelfTrimmed(
        inputs: List<TrimmedFrameInput>,
        defaultW: Int,
        defaultH: Int
    ): Pair<Bitmap, SpriteAtlasMetadata> {
        if (inputs.isEmpty()) {
            val emptyBmp = Bitmap.createBitmap(defaultW.coerceAtLeast(1), defaultH.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            return emptyBmp to SpriteAtlasMetadata(
                tileWidth = defaultW,
                tileHeight = defaultH,
                columns = 1,
                rows = 1,
                trimmedAtlas = true,
                frames = emptyList()
            )
        }

        val totalArea = inputs.sumOf { (it.trimW + 1) * (it.trimH + 1) }.coerceAtLeast(1)
        val maxSingleW = inputs.maxOf { it.trimW }.coerceAtLeast(1)
        val targetWidth = maxOf(
            maxSingleW,
            kotlin.math.ceil(kotlin.math.sqrt(totalArea.toDouble()) * 1.25).toInt()
        )

        val indexed = inputs.mapIndexed { originalIndex, item -> originalIndex to item }
            .sortedWith(compareByDescending<Pair<Int, TrimmedFrameInput>> { it.second.trimH }.thenByDescending { it.second.trimW })

        val placements = arrayOfNulls<AtlasRect>(inputs.size)
        var cursorX = 0
        var cursorY = 0
        var shelfH = 0
        var usedW = 1
        var usedH = 1
        val padding = 1

        for ((origIdx, item) in indexed) {
            if (cursorX > 0 && cursorX + item.trimW > targetWidth) {
                cursorX = 0
                cursorY += shelfH + padding
                shelfH = 0
            }
            placements[origIdx] = AtlasRect(cursorX, cursorY, item.trimW, item.trimH)
            usedW = maxOf(usedW, cursorX + item.trimW)
            usedH = maxOf(usedH, cursorY + item.trimH)
            cursorX += item.trimW + padding
            shelfH = maxOf(shelfH, item.trimH)
        }

        val atlas = Bitmap.createBitmap(usedW.coerceAtLeast(1), usedH.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(atlas)
        val paint = Paint().apply { isFilterBitmap = false }
        val meta = ArrayList<AtlasFrameMeta>(inputs.size)

        inputs.forEachIndexed { idx, item ->
            val dst = placements[idx] ?: AtlasRect(0, 0, item.trimW, item.trimH)
            val srcRect = android.graphics.Rect(item.trimX, item.trimY, item.trimX + item.trimW, item.trimY + item.trimH)
            val dstRect = android.graphics.Rect(dst.x, dst.y, dst.x + dst.w, dst.y + dst.h)
            canvas.drawBitmap(item.fullBmp, srcRect, dstRect, paint)
            if (item.ownsBitmap) item.fullBmp.recycle()
            meta.add(
                AtlasFrameMeta(
                    name = item.name,
                    direction = item.direction,
                    frame = item.frame,
                    rect = dst,
                    pivotX = item.pivotX,
                    pivotY = item.pivotY,
                    boxes = item.boxes,
                    sockets = item.sockets,
                    juice = item.juice,
                    trimmed = item.trimmed,
                    sourceX = item.trimX,
                    sourceY = item.trimY,
                    sourceW = item.origW,
                    sourceH = item.origH
                )
            )
        }

        return atlas to SpriteAtlasMetadata(
            tileWidth = defaultW,
            tileHeight = defaultH,
            columns = inputs.size,
            rows = 1,
            trimmedAtlas = true,
            frames = meta
        )
    }

    private fun computeOpaqueBounds(bmp: Bitmap): AtlasRect {
        val w = bmp.width.coerceAtLeast(1)
        val h = bmp.height.coerceAtLeast(1)
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val rowOff = y * w
            for (x in 0 until w) {
                val a = (px[rowOff + x] ushr 24) and 0xFF
                if (a >= 8) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        return if (maxX < minX || maxY < minY) {
            AtlasRect(0, 0, 1, 1)
        } else {
            AtlasRect(minX, minY, (maxX - minX + 1).coerceAtLeast(1), (maxY - minY + 1).coerceAtLeast(1))
        }
    }
}
