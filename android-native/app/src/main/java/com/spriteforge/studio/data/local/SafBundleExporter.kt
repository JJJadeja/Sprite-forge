package com.spriteforge.studio.data.local

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.spriteforge.studio.domain.model.EngineExportFormat
import com.spriteforge.studio.domain.model.FrameTag
import com.spriteforge.studio.domain.model.SpriteExportScale
import com.spriteforge.studio.domain.model.SpriteProject
import com.spriteforge.studio.engine.baker3d.AtlasRect
import com.spriteforge.studio.engine.baker3d.SpriteAtlasMetadata
import com.spriteforge.studio.engine.canvas2d.PixelRasterizer
import com.spriteforge.studio.engine.filters.AnimatedGifExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object SafBundleExporter {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportZipBundle(
        context: Context,
        destUri: Uri,
        spriteSheet: Bitmap,
        atlasMetadata: SpriteAtlasMetadata,
        project: SpriteProject? = null,
        exportFormat: EngineExportFormat = EngineExportFormat.SPRITEFORGE_JSON,
        frameDurationsMs: List<Int> = emptyList(),
        frameTags: List<FrameTag> = project?.frameTags ?: emptyList(),
        normalSheet: Bitmap? = null,
        variantSheets: Map<String, Bitmap> = emptyMap(),
        flashSheet: Bitmap? = null,
        emissiveSheet: Bitmap? = null,
        exportScale: SpriteExportScale = SpriteExportScale.SCALE_1X
    ) = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(destUri)
            ?: error("Could not open SAF output stream")
        val baseName = (project?.name ?: "spriteforge_atlas")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        val sheetName = "${baseName}_sheet.png"
        val scaledMain = PixelRasterizer.scaleBitmapForExport(spriteSheet, exportScale)
        val scaledNormal = normalSheet?.let { PixelRasterizer.scaleBitmapForExport(it, exportScale) }
        val scaledFlash = flashSheet?.let { PixelRasterizer.scaleBitmapForExport(it, exportScale) }
        val scaledEmissive = emissiveSheet?.let { PixelRasterizer.scaleBitmapForExport(it, exportScale) }
        val scaleFactor = exportScale.factor.coerceAtLeast(1)
        val scaledMeta = if (scaleFactor > 1) {
            atlasMetadata.copy(
                tileWidth = atlasMetadata.tileWidth * scaleFactor,
                tileHeight = atlasMetadata.tileHeight * scaleFactor,
                frames = atlasMetadata.frames.map { f ->
                    f.copy(
                        rect = AtlasRect(
                            f.rect.x * scaleFactor,
                            f.rect.y * scaleFactor,
                            f.rect.w * scaleFactor,
                            f.rect.h * scaleFactor
                        ),
                        pivotX = f.pivotX?.let { it * scaleFactor },
                        pivotY = f.pivotY?.let { it * scaleFactor },
                        boxes = f.boxes.map { b ->
                            b.copy(
                                x = b.x * scaleFactor,
                                y = b.y * scaleFactor,
                                w = b.w * scaleFactor,
                                h = b.h * scaleFactor
                            )
                        },
                        sockets = f.sockets.map { s ->
                            s.copy(x = s.x * scaleFactor, y = s.y * scaleFactor)
                        },
                        sourceX = f.sourceX * scaleFactor,
                        sourceY = f.sourceY * scaleFactor,
                        sourceW = f.sourceW?.let { it * scaleFactor },
                        sourceH = f.sourceH?.let { it * scaleFactor }
                    )
                }
            )
        } else {
            atlasMetadata
        }

        try {
            ZipOutputStream(BufferedOutputStream(stream)).use { zip ->
                zip.putNextEntry(ZipEntry(sheetName))
                scaledMain.compress(Bitmap.CompressFormat.PNG, 100, zip)
                zip.closeEntry()

                if (scaledNormal != null) {
                    zip.putNextEntry(ZipEntry("${baseName}_n.png"))
                    scaledNormal.compress(Bitmap.CompressFormat.PNG, 100, zip)
                    zip.closeEntry()
                }

                if (scaledFlash != null) {
                    zip.putNextEntry(ZipEntry("${baseName}_flash.png"))
                    scaledFlash.compress(Bitmap.CompressFormat.PNG, 100, zip)
                    zip.closeEntry()
                }

                if (scaledEmissive != null) {
                    zip.putNextEntry(ZipEntry("${baseName}_e.png"))
                    scaledEmissive.compress(Bitmap.CompressFormat.PNG, 100, zip)
                    zip.closeEntry()
                }

                variantSheets.forEach { (slug, variantBmp) ->
                    val cleanSlug = slug.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "skin" }
                    val scaledVariant = PixelRasterizer.scaleBitmapForExport(variantBmp, exportScale)
                    zip.putNextEntry(ZipEntry("${baseName}_${cleanSlug}.png"))
                    scaledVariant.compress(Bitmap.CompressFormat.PNG, 100, zip)
                    zip.closeEntry()
                    scaledVariant.recycle()
                }

                val metaEntryName = "$baseName${exportFormat.fileSuffix}"
                val metaText = formatAtlasMetadata(
                    meta = scaledMeta,
                    sheetWidth = scaledMain.width,
                    sheetHeight = scaledMain.height,
                    imageFileName = sheetName,
                    format = exportFormat,
                    frameDurationsMs = frameDurationsMs,
                    frameTags = frameTags
                )
                zip.putNextEntry(ZipEntry(metaEntryName))
                zip.write(metaText.toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                if (project != null) {
                    zip.putNextEntry(ZipEntry("$baseName.spx2d"))
                    zip.write(json.encodeToString(project).toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
            }
        } finally {
            scaledMain.recycle()
            scaledNormal?.recycle()
            scaledFlash?.recycle()
            scaledEmissive?.recycle()
        }
    }

    fun formatAtlasMetadata(
        meta: SpriteAtlasMetadata,
        sheetWidth: Int,
        sheetHeight: Int,
        imageFileName: String,
        format: EngineExportFormat,
        frameDurationsMs: List<Int> = emptyList(),
        frameTags: List<FrameTag> = emptyList()
    ): String = when (format) {
        EngineExportFormat.SPRITEFORGE_JSON -> json.encodeToString(meta)

        EngineExportFormat.UNITY_JSON -> {
            val framesArr = JSONArray()
            meta.frames.forEach { f ->
                val srcW = f.sourceW ?: f.rect.w
                val srcH = f.sourceH ?: f.rect.h
                val obj = JSONObject().apply {
                    put("filename", f.name)
                    put(
                        "frame",
                        JSONObject().apply {
                            put("x", f.rect.x)
                            put("y", f.rect.y)
                            put("w", f.rect.w)
                            put("h", f.rect.h)
                        }
                    )
                    put("rotated", false)
                    put("trimmed", f.trimmed)
                    put(
                        "spriteSourceSize",
                        JSONObject().apply {
                            put("x", f.sourceX)
                            put("y", f.sourceY)
                            put("w", f.rect.w)
                            put("h", f.rect.h)
                        }
                    )
                    put(
                        "sourceSize",
                        JSONObject().apply {
                            put("w", srcW)
                            put("h", srcH)
                        }
                    )
                    if (f.pivotX != null && f.pivotY != null) {
                        val pxNorm = (f.pivotX.toDouble() / f.rect.w.coerceAtLeast(1)).coerceIn(0.0, 1.0)
                        val pyNorm = (f.pivotY.toDouble() / f.rect.h.coerceAtLeast(1)).coerceIn(0.0, 1.0)
                        put(
                            "pivot",
                            JSONObject().apply {
                                put("x", pxNorm)
                                put("y", pyNorm)
                                put("pixelX", f.pivotX)
                                put("pixelY", f.pivotY)
                            }
                        )
                    }
                    if (f.boxes.isNotEmpty()) {
                        val boxesArr = JSONArray()
                        f.boxes.forEach { box ->
                            boxesArr.put(
                                JSONObject().apply {
                                    put("name", box.name)
                                    put("kind", box.kind.name)
                                    put("x", box.x)
                                    put("y", box.y)
                                    put("w", box.w)
                                    put("h", box.h)
                                }
                            )
                        }
                        put("boxes", boxesArr)
                    }
                    if (f.sockets.isNotEmpty()) {
                        val socketsArr = JSONArray()
                        f.sockets.forEach { pt ->
                            socketsArr.put(
                                JSONObject().apply {
                                    put("name", pt.name)
                                    put("x", pt.x)
                                    put("y", pt.y)
                                }
                            )
                        }
                        put("sockets", socketsArr)
                    }
                    f.juice?.let { j ->
                        put(
                            "juice",
                            JSONObject().apply {
                                put("sfx", j.sfxPreset.name)
                                put("hitStopMs", j.hitStopMs)
                                put("shakePx", j.shakePx)
                                put("sparkCount", j.sparkCount)
                                put("sparkColorHex", String.format(Locale.US, "#%06X", (j.sparkColorHex and 0xFFFFFFL).toInt()))
                            }
                        )
                    }
                }
                framesArr.put(obj)
            }
            val root = JSONObject().apply {
                put("frames", framesArr)
                put(
                    "meta",
                    JSONObject().apply {
                        put("app", "ShilpyPix Native Studio")
                        put("version", "1.0")
                        put("image", imageFileName)
                        put("format", "RGBA8888")
                        put(
                            "size",
                            JSONObject().apply {
                                put("w", sheetWidth)
                                put("h", sheetHeight)
                            }
                        )
                        put("scale", "1")
                        if (frameTags.isNotEmpty()) {
                            val tagsArr = JSONArray()
                            frameTags.forEach { tag ->
                                tagsArr.put(
                                    JSONObject().apply {
                                        put("name", tag.name)
                                        put("from", tag.fromFrame)
                                        put("to", tag.toFrame)
                                        put("direction", "forward")
                                    }
                                )
                            }
                            put("frameTags", tagsArr)
                        }
                    }
                )
            }
            root.toString(2)
        }

        EngineExportFormat.GODOT_TRES -> {
            val sb = StringBuilder()
            sb.append("[gd_resource type=\"SpriteFrames\" load_steps=")
                .append(meta.frames.size + 2)
                .append(" format=3]\n\n")
            sb.append("[ext_resource type=\"Texture2D\" path=\"res://")
                .append(imageFileName)
                .append("\" id=\"1_atlas\"]\n\n")

            meta.frames.forEachIndexed { idx, f ->
                val subId = "AtlasTexture_${idx + 1}"
                sb.append("[sub_resource type=\"AtlasTexture\" id=\"$subId\"]\n")
                sb.append("atlas = ExtResource(\"1_atlas\")\n")
                sb.append(
                    String.format(
                        Locale.US,
                        "region = Rect2(%d, %d, %d, %d)\n",
                        f.rect.x,
                        f.rect.y,
                        f.rect.w,
                        f.rect.h
                    )
                )
                if (f.trimmed) {
                    val fullW = f.sourceW ?: f.rect.w
                    val fullH = f.sourceH ?: f.rect.h
                    val padW = (fullW - f.rect.w).coerceAtLeast(0)
                    val padH = (fullH - f.rect.h).coerceAtLeast(0)
                    sb.append(
                        String.format(
                            Locale.US,
                            "margin = Rect2(%d, %d, %d, %d)\n",
                            f.sourceX,
                            f.sourceY,
                            padW,
                            padH
                        )
                    )
                }
                sb.append("\n")
            }

            sb.append("[resource]\n")
            sb.append("animations = [")
            val animClips = if (frameTags.isNotEmpty()) {
                frameTags.map { tag ->
                    val start = tag.fromFrame.coerceIn(0, (meta.frames.size - 1).coerceAtLeast(0))
                    val end = tag.toFrame.coerceIn(start, (meta.frames.size - 1).coerceAtLeast(0))
                    tag.name to (start..end).toList()
                }
            } else {
                listOf("default" to meta.frames.indices.toList())
            }
            animClips.forEachIndexed { clipIdx, (clipName, indices) ->
                sb.append("{\n\"frames\": [\n")
                indices.forEachIndexed { pos, frameIdx ->
                    val durScale = frameDurationsMs.getOrNull(frameIdx)?.let { (it / 125f).coerceIn(0.2f, 8.0f) } ?: 1.0f
                    val durStr = String.format(Locale.US, "%.2f", durScale)
                    sb.append("{\n\"duration\": $durStr,\n\"texture\": SubResource(\"AtlasTexture_${frameIdx + 1}\")\n}")
                    if (pos < indices.lastIndex) sb.append(",")
                    sb.append("\n")
                }
                val safeName = clipName.replace("\"", "_")
                sb.append("],\n\"loop\": true,\n\"name\": &\"$safeName\",\n\"speed\": 8.0\n}")
                if (clipIdx < animClips.lastIndex) sb.append(", ")
            }
            sb.append("]\n")
            val annotatedFrames = meta.frames.filter { it.pivotX != null || it.boxes.isNotEmpty() || it.sockets.isNotEmpty() || it.juice != null }
            if (annotatedFrames.isNotEmpty()) {
                sb.append("\n; ShilpyPix Gameplay & Combat Juice Annotations\n")
                annotatedFrames.forEach { f ->
                    val pivotLabel = if (f.pivotX != null && f.pivotY != null) "pivot=(${f.pivotX},${f.pivotY})" else ""
                    val boxLabel = f.boxes.joinToString(",") { "${it.kind.name}:${it.name}[${it.x},${it.y},${it.w},${it.h}]" }
                    val sockLabel = f.sockets.joinToString(",") { "${it.name}(${it.x},${it.y})" }
                    val juiceLabel = f.juice?.let { j -> "sfx=${j.sfxPreset.name},hitStop=${j.hitStopMs}ms,shake=${j.shakePx}px,sparks=${j.sparkCount}" } ?: ""
                    sb.append("; frame=${f.name} $pivotLabel boxes=[$boxLabel] sockets=[$sockLabel] juice=[$juiceLabel]\n")
                }
            }
            sb.toString()
        }

        EngineExportFormat.PHASER_JSON -> {
            val phaserFrames = JSONArray()
            meta.frames.forEachIndexed { idx, f ->
                val srcW = f.sourceW ?: f.rect.w
                val srcH = f.sourceH ?: f.rect.h
                phaserFrames.put(
                    JSONObject().apply {
                        put("filename", f.name)
                        put("rotated", false)
                        put("trimmed", f.trimmed)
                        put("sourceSize", JSONObject().apply {
                            put("w", srcW)
                            put("h", srcH)
                        })
                        put("spriteSourceSize", JSONObject().apply {
                            put("x", f.sourceX)
                            put("y", f.sourceY)
                            put("w", f.rect.w)
                            put("h", f.rect.h)
                        })
                        put("frame", JSONObject().apply {
                            put("x", f.rect.x)
                            put("y", f.rect.y)
                            put("w", f.rect.w)
                            put("h", f.rect.h)
                        })
                        put("duration", frameDurationsMs.getOrNull(idx) ?: 125)
                        f.juice?.let { j ->
                            put("juice", JSONObject().apply {
                                put("sfx", j.sfxPreset.name)
                                put("hitStopMs", j.hitStopMs)
                                put("shakePx", j.shakePx)
                                put("sparkCount", j.sparkCount)
                            })
                        }
                    }
                )
            }
            val texturesArr = JSONArray().apply {
                put(
                    JSONObject().apply {
                        put("image", imageFileName)
                        put("format", "RGBA8888")
                        put("size", JSONObject().apply {
                            put("w", sheetWidth)
                            put("h", sheetHeight)
                        })
                        put("scale", 1)
                        put("frames", phaserFrames)
                    }
                )
            }
            JSONObject().apply {
                put("textures", texturesArr)
                put("meta", JSONObject().apply {
                    put("app", "ShilpyPix Native Studio")
                    put("version", "3.0")
                    put("trimmedAtlas", meta.trimmedAtlas)
                })
            }.toString(2)
        }

        EngineExportFormat.GAMEMAKER_STRIP -> {
            val firstRect = meta.frames.firstOrNull()?.rect
            val tileW = firstRect?.w ?: meta.tileWidth
            val tileH = firstRect?.h ?: meta.tileHeight
            val stripFrames = JSONArray()
            meta.frames.forEachIndexed { idx, f ->
                val durMs = frameDurationsMs.getOrNull(idx) ?: 125
                stripFrames.put(
                    JSONObject().apply {
                        put("index", idx)
                        put("name", f.name)
                        put("x", f.rect.x)
                        put("y", f.rect.y)
                        put("w", f.rect.w)
                        put("h", f.rect.h)
                        put("trimmed", f.trimmed)
                        put("sourceX", f.sourceX)
                        put("sourceY", f.sourceY)
                        put("durationMs", durMs)
                        if (f.pivotX != null && f.pivotY != null) {
                            put("pivotX", f.pivotX)
                            put("pivotY", f.pivotY)
                        }
                        if (f.boxes.isNotEmpty()) {
                            val bArr = JSONArray()
                            f.boxes.forEach { b ->
                                bArr.put(
                                    JSONObject().apply {
                                        put("name", b.name)
                                        put("kind", b.kind.name)
                                        put("x", b.x)
                                        put("y", b.y)
                                        put("w", b.w)
                                        put("h", b.h)
                                    }
                                )
                            }
                            put("boxes", bArr)
                        }
                        if (f.sockets.isNotEmpty()) {
                            val sArr = JSONArray()
                            f.sockets.forEach { s ->
                                sArr.put(
                                    JSONObject().apply {
                                        put("name", s.name)
                                        put("x", s.x)
                                        put("y", s.y)
                                    }
                                )
                            }
                            put("sockets", sArr)
                        }
                        f.juice?.let { j ->
                            put("juice", JSONObject().apply {
                                put("sfx", j.sfxPreset.name)
                                put("hitStopMs", j.hitStopMs)
                                put("shakePx", j.shakePx)
                                put("sparkCount", j.sparkCount)
                            })
                        }
                    }
                )
            }
            val animationsArr = JSONArray()
            frameTags.forEach { tag ->
                animationsArr.put(
                    JSONObject().apply {
                        put("name", tag.name)
                        put("startFrame", tag.fromFrame)
                        put("endFrame", tag.toFrame)
                    }
                )
            }
            JSONObject().apply {
                put("app", "ShilpyPix Native Studio")
                put("engine", "GameMaker")
                put("image", imageFileName)
                put("frameCount", meta.frames.size)
                put("frameWidth", tileW)
                put("frameHeight", tileH)
                put("sheetWidth", sheetWidth)
                put("sheetHeight", sheetHeight)
                put("columns", meta.columns)
                put("rows", meta.rows)
                put("frames", stripFrames)
                if (animationsArr.length() > 0) {
                    put("animations", animationsArr)
                }
            }.toString(2)
        }
    }

    suspend fun exportGifAnimation(
        context: Context,
        destUri: Uri,
        frames: List<Bitmap>,
        delayMs: Int,
        exportScale: SpriteExportScale = SpriteExportScale.SCALE_1X
    ) = exportGifAnimationWithDelays(
        context = context,
        destUri = destUri,
        frames = frames,
        frameDelaysMs = List(frames.size) { delayMs },
        exportScale = exportScale
    )

    suspend fun exportGifAnimationWithDelays(
        context: Context,
        destUri: Uri,
        frames: List<Bitmap>,
        frameDelaysMs: List<Int>,
        exportScale: SpriteExportScale = SpriteExportScale.SCALE_1X
    ) = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(destUri)
            ?: error("Could not open SAF output stream for GIF")
        val scaledFrames = if (exportScale == SpriteExportScale.SCALE_1X) {
            frames
        } else {
            frames.map { PixelRasterizer.scaleBitmapForExport(it, exportScale) }
        }
        try {
            stream.use { out ->
                AnimatedGifExporter.exportAnimatedGif(scaledFrames, frameDelaysMs, out)
            }
        } finally {
            if (exportScale != SpriteExportScale.SCALE_1X) {
                scaledFrames.forEach { it.recycle() }
            }
        }
    }

    suspend fun exportLayerPng(
        context: Context,
        destUri: Uri,
        layerBitmap: Bitmap
    ) = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(destUri)
            ?: error("Could not open SAF output stream for layer PNG")
        BufferedOutputStream(stream).use { out ->
            layerBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    suspend fun importProjectFromZipOrSforge(context: Context, srcUri: Uri): SpriteProject? =
        withContext(Dispatchers.IO) {
            val rawBytes = context.contentResolver.openInputStream(srcUri)?.use { it.readBytes() }
                ?: return@withContext null

            if (rawBytes.isNotEmpty() && rawBytes[0].toInt().toChar() == '{') {
                return@withContext runCatching {
                    json.decodeFromString<SpriteProject>(rawBytes.toString(Charsets.UTF_8))
                }.getOrNull()
            }

            ZipInputStream(BufferedInputStream(rawBytes.inputStream())).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && (entry.name.endsWith(".spx2d", ignoreCase = true) || entry.name.endsWith(".sforge", ignoreCase = true))) {
                        val content = zip.readBytes().toString(Charsets.UTF_8)
                        return@withContext runCatching {
                            json.decodeFromString<SpriteProject>(content)
                        }.getOrNull()
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            null
        }
}
