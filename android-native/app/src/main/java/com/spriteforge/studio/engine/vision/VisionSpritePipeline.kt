package com.spriteforge.studio.engine.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.spriteforge.studio.data.local.StudioPreferences
import com.spriteforge.studio.data.local.VisionPipelineMode
import com.spriteforge.studio.domain.model.VoxelBlock
import com.spriteforge.studio.domain.model.normalizedVoxelColor
import com.spriteforge.studio.engine.canvas2d.PhotoPixelMode
import com.spriteforge.studio.engine.canvas2d.PhotoToPixelConfig
import com.spriteforge.studio.engine.canvas2d.PhotoToPixelEngine
import com.spriteforge.studio.engine.canvas2d.PhotoToPixelResult
import com.spriteforge.studio.engine.filters.MedianCutQuantizer
import com.spriteforge.studio.engine.model3d.DepthSculptProfile
import com.spriteforge.studio.engine.model3d.PixelToVoxelSculptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class Photo3DSculptConfig(
    val gridSize: Int = 24,
    val profile: DepthSculptProfile = DepthSculptProfile.HERO_ROUNDED,
    val maxDepthVoxels: Int = 8,
    val symmetricZ: Boolean = true,
    val lockToActivePalette: Boolean = false
)

data class Vision2DSpriteOutcome(
    val result: PhotoToPixelResult,
    val engineLabel: String
)

data class Vision3DVoxelOutcome(
    val voxels: List<VoxelBlock>,
    val gridSize: Int,
    val palette: List<Int>,
    val engineLabel: String,
    val peakDepth: Int
)

/**
 * Unified 3-switch Gallery & Camera pipeline for both 2D Pixel Sprites and 3D Voxel Models:
 * 1) Standard Offline (Android 7+ built-in foreground cutout + relief)
 * 2) Custom Local Model (user-supplied .onnx / .tflite cutout & depth files)
 * 3) Custom Server (user-supplied endpoint URL, auto-falls back to Standard Offline)
 */
object VisionSpritePipeline {

    suspend fun processUriTo2DSprite(
        context: Context,
        uri: android.net.Uri,
        activePalette: List<Int>,
        config: PhotoToPixelConfig,
        prefs: StudioPreferences
    ): Vision2DSpriteOutcome {
        val oriented = withContext(Dispatchers.IO) {
            ForegroundSubjectEngine.decodeOrientedBitmap(context, uri, maxDimPx = 512)
        }
        return try {
            // Raw scene or paper sketch does not want background-object cutout segmentation
            if (config.mode != PhotoPixelMode.PHOTO_SPRITE) {
                val res = withContext(Dispatchers.Default) {
                    PhotoToPixelEngine.convertBitmapToPixelArt(oriented, activePalette, config)
                }
                return Vision2DSpriteOutcome(res, "Offline (${config.mode.label})")
            }

            when (prefs.visionMode) {
                VisionPipelineMode.CUSTOM_SERVER -> {
                    val serverResp = withContext(Dispatchers.IO) {
                        CustomServerClient.sendPhotoRequest(
                            source = oriented,
                            targetMode = "2d_sprite",
                            targetWidth = config.targetWidth,
                            targetHeight = config.targetHeight,
                            prefs = prefs
                        )
                    }
                    when (serverResp) {
                        is CustomServerResult.SpriteBitmap -> {
                            val res = withContext(Dispatchers.Default) {
                                PhotoToPixelEngine.convertBitmapToPixelArt(serverResp.bitmap, activePalette, config)
                            }
                            serverResp.bitmap.recycle()
                            Vision2DSpriteOutcome(res, serverResp.label)
                        }
                        is CustomServerResult.DepthAndForeground -> {
                            val fg = serverResp.foreground ?: ForegroundSubjectEngine.isolateForeground(
                                oriented, prefs.smartCutoutEnabled
                            ).bitmap
                            val res = withContext(Dispatchers.Default) {
                                PhotoToPixelEngine.convertBitmapToPixelArt(
                                    source = fg,
                                    activePalette = activePalette,
                                    config = config,
                                    skipBackgroundStrip = true
                                )
                            }
                            fg.recycle()
                            Vision2DSpriteOutcome(res, serverResp.label)
                        }
                        is CustomServerResult.VoxelPayload -> {
                            val fallback = runStandardOffline2D(oriented, activePalette, config, prefs)
                            Vision2DSpriteOutcome(fallback.result, "Offline Fallback (3D payload ignored in 2D)")
                        }
                        is CustomServerResult.Fallback -> {
                            val fallback = runStandardOffline2D(oriented, activePalette, config, prefs)
                            Vision2DSpriteOutcome(fallback.result, "Offline Fallback (${serverResp.reason})")
                        }
                    }
                }

                VisionPipelineMode.CUSTOM_LOCAL_MODEL -> {
                    val cutoutOutcome = if (prefs.customCutoutModelPath.isBlank()) {
                        CustomModelInferenceOutcome(null, 0, 0, "No cutout model selected")
                    } else {
                        withTimeoutOrNull(12_000L) {
                            withContext(Dispatchers.Default) {
                                CustomLocalModelRunner.runSpatialMapInference(
                                    context = context,
                                    modelPath = prefs.customCutoutModelPath,
                                    source = oriented,
                                    isDepthOutput = false,
                                    inputNorm = prefs.customModelInputNorm
                                )
                            }
                        } ?: CustomModelInferenceOutcome(null, 0, 0, "Timed out (>12s)")
                    }
                    if (cutoutOutcome.map != null) {
                        val maskedBmp = ForegroundSubjectEngine.applyMaskToBitmap(
                            source = oriented,
                            mask = cutoutOutcome.map,
                            maskW = cutoutOutcome.width,
                            maskH = cutoutOutcome.height
                        )
                        val res = withContext(Dispatchers.Default) {
                            PhotoToPixelEngine.convertBitmapToPixelArt(
                                source = maskedBmp,
                                activePalette = activePalette,
                                config = config,
                                skipBackgroundStrip = true
                            )
                        }
                        maskedBmp.recycle()
                        val shortName = prefs.customCutoutModelName.substringBefore(" (").ifBlank { "Cutout" }
                        Vision2DSpriteOutcome(res, "Custom Local ($shortName · ${cutoutOutcome.elapsedMs}ms)")
                    } else {
                        val fallback = runStandardOffline2D(oriented, activePalette, config, prefs)
                        val reason = cutoutOutcome.warningOrReason.ifBlank { "Model incompatible" }
                        Vision2DSpriteOutcome(fallback.result, "${fallback.engineLabel} · ⚠ Cutout: $reason")
                    }
                }

                VisionPipelineMode.STANDARD_OFFLINE -> {
                    runStandardOffline2D(oriented, activePalette, config, prefs)
                }
            }
        } finally {
            oriented.recycle()
        }
    }

    suspend fun processUriTo3DVoxel(
        context: Context,
        uri: android.net.Uri,
        activePalette: List<Int>,
        sculptConfig: Photo3DSculptConfig,
        prefs: StudioPreferences
    ): Vision3DVoxelOutcome {
        val oriented = withContext(Dispatchers.IO) {
            ForegroundSubjectEngine.decodeOrientedBitmap(context, uri, maxDimPx = 512)
        }
        return try {
            when (prefs.visionMode) {
                VisionPipelineMode.CUSTOM_SERVER -> {
                    val serverResp = withContext(Dispatchers.IO) {
                        CustomServerClient.sendPhotoRequest(
                            source = oriented,
                            targetMode = "3d_voxel",
                            targetWidth = sculptConfig.gridSize,
                            targetHeight = sculptConfig.gridSize,
                            prefs = prefs
                        )
                    }
                    when (serverResp) {
                        is CustomServerResult.VoxelPayload -> {
                            val palette = serverResp.voxels.map { it.colorArgb.normalizedVoxelColor() }.distinct().take(48)
                            Vision3DVoxelOutcome(
                                voxels = serverResp.voxels,
                                gridSize = serverResp.gridSize,
                                palette = palette.ifEmpty { activePalette },
                                engineLabel = serverResp.label,
                                peakDepth = serverResp.gridSize / 2
                            )
                        }
                        is CustomServerResult.DepthAndForeground -> {
                            val fg = serverResp.foreground ?: ForegroundSubjectEngine.isolateForeground(
                                oriented, prefs.smartCutoutEnabled
                            ).bitmap
                            val sculpted = withContext(Dispatchers.Default) {
                                sculptForegroundWithDepth(
                                    foreground = fg,
                                    depthMap = serverResp.depthMap,
                                    depthW = serverResp.depthW,
                                    depthH = serverResp.depthH,
                                    activePalette = activePalette,
                                    config = sculptConfig
                                )
                            }
                            fg.recycle()
                            sculpted.copy(engineLabel = serverResp.label)
                        }
                        is CustomServerResult.SpriteBitmap -> {
                            val depth = withContext(Dispatchers.Default) {
                                ForegroundSubjectEngine.estimateHeuristicDepthMap(serverResp.bitmap)
                            }
                            val sculpted = withContext(Dispatchers.Default) {
                                sculptForegroundWithDepth(
                                    foreground = serverResp.bitmap,
                                    depthMap = depth,
                                    depthW = serverResp.bitmap.width,
                                    depthH = serverResp.bitmap.height,
                                    activePalette = activePalette,
                                    config = sculptConfig
                                )
                            }
                            serverResp.bitmap.recycle()
                            sculpted.copy(engineLabel = serverResp.label)
                        }
                        is CustomServerResult.Fallback -> {
                            val fallback = runStandardOffline3D(oriented, activePalette, sculptConfig, prefs)
                            fallback.copy(engineLabel = "Offline Fallback (${serverResp.reason})")
                        }
                    }
                }

                VisionPipelineMode.CUSTOM_LOCAL_MODEL -> {
                    val cutoutOutcome = if (prefs.customCutoutModelPath.isBlank()) {
                        CustomModelInferenceOutcome(null, 0, 0, "No cutout model selected")
                    } else {
                        withTimeoutOrNull(12_000L) {
                            withContext(Dispatchers.Default) {
                                CustomLocalModelRunner.runSpatialMapInference(
                                    context = context,
                                    modelPath = prefs.customCutoutModelPath,
                                    source = oriented,
                                    isDepthOutput = false,
                                    inputNorm = prefs.customModelInputNorm
                                )
                            }
                        } ?: CustomModelInferenceOutcome(null, 0, 0, "Timed out (>12s)")
                    }
                    val fgOutcome = if (cutoutOutcome.map != null) {
                        ForegroundSubjectEngine.applyMaskToBitmap(
                            source = oriented,
                            mask = cutoutOutcome.map,
                            maskW = cutoutOutcome.width,
                            maskH = cutoutOutcome.height
                        ) to "Custom Cutout (${cutoutOutcome.elapsedMs}ms)"
                    } else {
                        val std = ForegroundSubjectEngine.isolateForeground(oriented, prefs.smartCutoutEnabled)
                        val warn = if (prefs.customCutoutModelPath.isNotBlank()) {
                            " · ⚠ Cutout: ${cutoutOutcome.warningOrReason.ifBlank { "failed" }}"
                        } else ""
                        std.bitmap to "${std.note}$warn"
                    }

                    val depthOutcome = if (prefs.customDepthModelPath.isBlank()) {
                        CustomModelInferenceOutcome(null, 0, 0, "No depth model selected")
                    } else {
                        withTimeoutOrNull(12_000L) {
                            withContext(Dispatchers.Default) {
                                CustomLocalModelRunner.runSpatialMapInference(
                                    context = context,
                                    modelPath = prefs.customDepthModelPath,
                                    source = oriented,
                                    isDepthOutput = true,
                                    inputNorm = prefs.customModelInputNorm
                                )
                            }
                        } ?: CustomModelInferenceOutcome(null, 0, 0, "Timed out (>12s)")
                    }

                    val outcome = if (depthOutcome.map != null) {
                        val finalDepth = if (prefs.invertCustomDepth) {
                            FloatArray(depthOutcome.map.size) { idx -> (1f - depthOutcome.map[idx]).coerceIn(0f, 1f) }
                        } else {
                            depthOutcome.map
                        }
                        val shortName = prefs.customDepthModelName.substringBefore(" (").ifBlank { "Depth" }
                        val invTag = if (prefs.invertCustomDepth) ", inverted" else ""
                        withContext(Dispatchers.Default) {
                            sculptForegroundWithDepth(
                                foreground = fgOutcome.first,
                                depthMap = finalDepth,
                                depthW = depthOutcome.width,
                                depthH = depthOutcome.height,
                                activePalette = activePalette,
                                config = sculptConfig
                            )
                        }.copy(
                            engineLabel = "Custom Local ($shortName · ${depthOutcome.elapsedMs}ms$invTag)"
                        )
                    } else {
                        val heuristic = withContext(Dispatchers.Default) {
                            ForegroundSubjectEngine.estimateHeuristicDepthMap(fgOutcome.first)
                        }
                        val depthWarn = if (prefs.customDepthModelPath.isNotBlank()) {
                            " · ⚠ Depth: ${depthOutcome.warningOrReason.ifBlank { "failed" }}"
                        } else ""
                        withContext(Dispatchers.Default) {
                            sculptForegroundWithDepth(
                                foreground = fgOutcome.first,
                                depthMap = heuristic,
                                depthW = fgOutcome.first.width,
                                depthH = fgOutcome.first.height,
                                activePalette = activePalette,
                                config = sculptConfig
                            )
                        }.copy(engineLabel = "${fgOutcome.second}$depthWarn")
                    }
                    fgOutcome.first.recycle()
                    outcome
                }

                VisionPipelineMode.STANDARD_OFFLINE -> {
                    runStandardOffline3D(oriented, activePalette, sculptConfig, prefs)
                }
            }
        } finally {
            oriented.recycle()
        }
    }

    private suspend fun runStandardOffline2D(
        oriented: Bitmap,
        activePalette: List<Int>,
        config: PhotoToPixelConfig,
        prefs: StudioPreferences
    ): Vision2DSpriteOutcome {
        val cutout = ForegroundSubjectEngine.isolateForeground(oriented, prefs.smartCutoutEnabled)
        val res = withContext(Dispatchers.Default) {
            val primary = PhotoToPixelEngine.convertBitmapToPixelArt(
                source = cutout.bitmap,
                activePalette = activePalette,
                config = config,
                skipBackgroundStrip = true
            )
            val solidCount = primary.pixels.count { android.graphics.Color.alpha(it) >= 128 }
            if (solidCount < kotlin.math.max(8, (primary.width * primary.height) / 50)) {
                PhotoToPixelEngine.convertBitmapToPixelArt(
                    source = oriented,
                    activePalette = activePalette,
                    config = config,
                    skipBackgroundStrip = true
                )
            } else {
                primary
            }
        }
        cutout.bitmap.recycle()
        return Vision2DSpriteOutcome(res, cutout.note)
    }

    private suspend fun runStandardOffline3D(
        oriented: Bitmap,
        activePalette: List<Int>,
        sculptConfig: Photo3DSculptConfig,
        prefs: StudioPreferences
    ): Vision3DVoxelOutcome {
        val cutout = ForegroundSubjectEngine.isolateForeground(oriented, prefs.smartCutoutEnabled)
        val res = withContext(Dispatchers.Default) {
            val grid = sculptConfig.gridSize.coerceIn(16, 32)
            val spriteRes = PhotoToPixelEngine.convertBitmapToPixelArt(
                source = cutout.bitmap,
                activePalette = activePalette,
                config = PhotoToPixelConfig(
                    mode = PhotoPixelMode.PHOTO_SPRITE,
                    targetWidth = grid,
                    targetHeight = grid,
                    ditherStrength = 0.0f,
                    lockToActivePalette = sculptConfig.lockToActivePalette,
                    addChromaticOutline = false,
                    preserveFineDetails = true,
                    trueColorMode = !sculptConfig.lockToActivePalette
                ),
                skipBackgroundStrip = true
            )
            if (sculptConfig.profile == DepthSculptProfile.BEVEL_CREST ||
                sculptConfig.profile == DepthSculptProfile.FLAT_SLAB
            ) {
                val sculpted = PixelToVoxelSculptor.sculptFrom2D(
                    width = spriteRes.width,
                    height = spriteRes.height,
                    pixels = spriteRes.pixels,
                    profile = sculptConfig.profile,
                    maxDepth = sculptConfig.maxDepthVoxels,
                    symmetricZ = sculptConfig.symmetricZ
                )
                Vision3DVoxelOutcome(
                    voxels = sculpted.voxels,
                    gridSize = sculpted.gridSize,
                    palette = spriteRes.extractedPalette,
                    engineLabel = cutout.note,
                    peakDepth = sculpted.peakDepth
                )
            } else {
                val depthMap = ForegroundSubjectEngine.estimateHeuristicDepthMap(cutout.bitmap)
                sculptForegroundWithDepth(
                    foreground = cutout.bitmap,
                    depthMap = depthMap,
                    depthW = cutout.bitmap.width,
                    depthH = cutout.bitmap.height,
                    activePalette = activePalette,
                    config = sculptConfig
                ).copy(engineLabel = cutout.note)
            }
        }
        cutout.bitmap.recycle()
        return res
    }

    /**
     * Converts a foreground-isolated RGBA bitmap + spatial depth map [0..1]
     * into volumetric 3D voxels matching the target grid size cleanly.
     */
    private fun sculptForegroundWithDepth(
        foreground: Bitmap,
        depthMap: FloatArray,
        depthW: Int,
        depthH: Int,
        activePalette: List<Int>,
        config: Photo3DSculptConfig
    ): Vision3DVoxelOutcome {
        val grid = config.gridSize.coerceIn(16, 32)
        val fw = foreground.width.coerceAtLeast(1)
        val fh = foreground.height.coerceAtLeast(1)
        val fgPixels = IntArray(fw * fh)
        foreground.getPixels(fgPixels, 0, fw, 0, 0, fw, fh)

        // Crop tight around non-transparent subject pixels so it fills the 3D grid cleanly
        var minX = fw
        var maxX = -1
        var minY = fh
        var maxY = -1
        for (y in 0 until fh) {
            for (x in 0 until fw) {
                if (Color.alpha(fgPixels[y * fw + x]) >= 32) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) {
            minX = 0; maxX = fw - 1; minY = 0; maxY = fh - 1
        }
        val cropW = (maxX - minX + 1).coerceAtLeast(1)
        val cropH = (maxY - minY + 1).coerceAtLeast(1)

        val margin = 1
        val avail = (grid - margin * 2).coerceAtLeast(8)
        val scale = min(avail.toFloat() / cropW.toFloat(), avail.toFloat() / cropH.toFloat())
        val drawW = (cropW * scale).roundToInt().coerceIn(4, grid)
        val drawH = (cropH * scale).roundToInt().coerceIn(4, grid)
        val offX = (grid - drawW) / 2
        val offY = (grid - drawH) / 2
        val centerZ = grid / 2
        val maxThickness = config.maxDepthVoxels.coerceIn(2, (grid / 2).coerceAtLeast(4))

        val croppedSrc = Bitmap.createBitmap(foreground, minX, minY, cropW, cropH)
        val rawGridBitmap = if (croppedSrc.width == drawW && croppedSrc.height == drawH) {
            croppedSrc.copy(Bitmap.Config.ARGB_8888, true).also {
                if (croppedSrc !== foreground) croppedSrc.recycle()
            }
        } else {
            val scaled = Bitmap.createScaledBitmap(croppedSrc, drawW, drawH, true)
            val mutable = if (scaled.isMutable) {
                scaled
            } else {
                scaled.copy(Bitmap.Config.ARGB_8888, true).also {
                    if (scaled !== croppedSrc && scaled !== foreground) scaled.recycle()
                }
            }
            if (croppedSrc !== foreground && croppedSrc !== mutable) {
                croppedSrc.recycle()
            }
            mutable
        }

        // Gently lift shadow/midtone brightness & vibrancy so 3D directional shading matches the crisp 2D sprite
        val liftPixels = IntArray(drawW * drawH)
        rawGridBitmap.getPixels(liftPixels, 0, drawW, 0, 0, drawW, drawH)
        val hsvBuf = FloatArray(3)
        for (i in liftPixels.indices) {
            val c = liftPixels[i]
            if (Color.alpha(c) < 40) continue
            liftPixels[i] = liftVoxelColorForLighting(c, hsvBuf)
        }
        rawGridBitmap.setPixels(liftPixels, 0, drawW, 0, 0, drawW, drawH)

        val sampledDepth = FloatArray(drawW * drawH)

        for (dy in 0 until drawH) {
            val sy = (minY + (dy * cropH) / drawH).coerceIn(0, fh - 1)
            val depthY = ((sy * depthH) / fh).coerceIn(0, depthH - 1)
            for (dx in 0 until drawW) {
                val sx = (minX + (dx * cropW) / drawW).coerceIn(0, fw - 1)
                val depthX = ((sx * depthW) / fw).coerceIn(0, depthW - 1)
                sampledDepth[dy * drawW + dx] = depthMap[depthY * depthW + depthX].coerceIn(0f, 1f)
            }
        }

        val palette = if (config.lockToActivePalette && activePalette.isNotEmpty()) {
            activePalette
        } else {
            MedianCutQuantizer.extractPalette(rawGridBitmap, 32, preserveExtremes = true).ifEmpty { activePalette }
        }

        val voxelMap = LinkedHashMap<Triple<Int, Int, Int>, VoxelBlock>(drawW * drawH * 3)
        var peakDepth = 1
        for (dy in 0 until drawH) {
            for (dx in 0 until drawW) {
                val rawColor = rawGridBitmap.getPixel(dx, dy)
                if (Color.alpha(rawColor) < 40) continue

                val quantizedColor = if (palette.isNotEmpty()) {
                    nearestPaletteColor(rawColor, palette).normalizedVoxelColor()
                } else {
                    rawColor.normalizedVoxelColor()
                }

                val dVal = sampledDepth[dy * drawW + dx]
                val thickness = (1f + dVal * (maxThickness - 1f)).roundToInt().coerceIn(1, maxThickness)
                if (thickness > peakDepth) peakDepth = thickness

                val vx = (offX + dx).coerceIn(0, grid - 1)
                val vy = (offY + (drawH - 1 - dy)).coerceIn(0, grid - 1)

                if (config.symmetricZ) {
                    val zStart = (centerZ - thickness / 2).coerceIn(0, grid - 1)
                    val zEnd = (zStart + thickness - 1).coerceIn(zStart, grid - 1)
                    for (vz in zStart..zEnd) {
                        voxelMap[Triple(vx, vy, vz)] = VoxelBlock(vx, vy, vz, quantizedColor)
                    }
                } else {
                    val zStart = (centerZ - 1).coerceIn(0, grid - 1)
                    val zEnd = (zStart + thickness - 1).coerceIn(zStart, grid - 1)
                    for (vz in zStart..zEnd) {
                        voxelMap[Triple(vx, vy, vz)] = VoxelBlock(vx, vy, vz, quantizedColor)
                    }
                }
            }
        }
        rawGridBitmap.recycle()

        return Vision3DVoxelOutcome(
            voxels = voxelMap.values.toList(),
            gridSize = grid,
            palette = palette,
            engineLabel = "3D Depth Sculpt",
            peakDepth = peakDepth
        )
    }

    /**
     * Lifts dark/midtone brightness slightly and preserves natural vibrance so 3D photo sculpts
     * do not appear dark or muddy under directional voxel face lighting.
     */
    private fun liftVoxelColorForLighting(argb: Int, hsvBuf: FloatArray): Int {
        Color.colorToHSV(argb, hsvBuf)
        val v = hsvBuf[2].coerceIn(0f, 1f)
        val liftedV = (v.pow(0.82f) + 0.045f * (1f - v * 0.55f)).coerceIn(0.05f, 0.98f)
        hsvBuf[1] = (hsvBuf[1] * 1.12f).coerceIn(0f, 1f)
        hsvBuf[2] = liftedV
        return Color.HSVToColor(Color.alpha(argb), hsvBuf)
    }

    private fun nearestPaletteColor(argb: Int, palette: List<Int>): Int {
        val r = Color.red(argb)
        val g = Color.green(argb)
        val b = Color.blue(argb)
        var best = palette.first()
        var bestDist = Int.MAX_VALUE
        for (p in palette) {
            val dr = Color.red(p) - r
            val dg = Color.green(p) - g
            val db = Color.blue(p) - b
            val dist = 3 * dr * dr + 4 * dg * dg + 2 * db * db
            if (dist < bestDist) {
                bestDist = dist
                best = p
            }
        }
        return best
    }
}
