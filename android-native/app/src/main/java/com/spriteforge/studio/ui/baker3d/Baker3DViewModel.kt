package com.spriteforge.studio.ui.baker3d

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spriteforge.studio.data.local.SafBundleExporter
import com.spriteforge.studio.data.local.StudioBridge
import com.spriteforge.studio.data.local.VoxelStorage
import com.spriteforge.studio.domain.model.BakeConfig
import com.spriteforge.studio.domain.model.BayerPattern
import com.spriteforge.studio.domain.model.BuiltInPalettes
import com.spriteforge.studio.domain.model.BuiltInSkinSwap
import com.spriteforge.studio.domain.model.CameraPreset
import com.spriteforge.studio.domain.model.EngineExportFormat
import com.spriteforge.studio.domain.model.EngineExportProfile
import com.spriteforge.studio.domain.model.OutlineShaderMode
import com.spriteforge.studio.domain.model.PaletteSwapGenerator
import com.spriteforge.studio.domain.model.RetroPalette
import com.spriteforge.studio.domain.model.SpriteExportScale
import com.spriteforge.studio.domain.model.VoxelKeyframe
import com.spriteforge.studio.domain.model.VoxelMaterialPreset
import com.spriteforge.studio.domain.model.materialFor
import com.spriteforge.studio.domain.model.normalizedVoxelColor
import com.spriteforge.studio.domain.model.toHexRgbString
import com.spriteforge.studio.engine.baker3d.FilamentOffscreenBaker
import com.spriteforge.studio.engine.baker3d.GlbVoxelExporter
import com.spriteforge.studio.engine.baker3d.SpriteAtlasMetadata
import com.spriteforge.studio.engine.baker3d.SpriteBaker
import com.spriteforge.studio.engine.baker3d.SpriteSheetPacker
import com.spriteforge.studio.engine.filters.MedianCutQuantizer
import com.spriteforge.studio.engine.filters.PixelArtProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class Baker3DUiState(
    val modelUri: Uri? = null,
    val poseUris: List<Uri> = emptyList(),
    val poseDurationsMs: List<Int> = emptyList(),
    val modelDisplayName: String? = null,
    val isCustomExternalGlb: Boolean = false,
    val config: BakeConfig = BakeConfig(),
    val palette: List<Int> = BuiltInPalettes.ENDESGA32.colors,
    val selectedMaterialColor: Int = BuiltInPalettes.ENDESGA32.colors.first().normalizedVoxelColor(),
    val isBaking: Boolean = false,
    val bakeCompleted: Int = 0,
    val bakeTotal: Int = 0,
    val bakedSheet: Bitmap? = null,
    val skinPreviewSheet: Bitmap? = null,
    val activeSkinPreset: BuiltInSkinSwap? = null,
    val bakedNormalSheet: Bitmap? = null,
    val bakedEmissiveSheet: Bitmap? = null,
    val includeNormalMapInZip: Boolean = true,
    val includeEmissiveInZip: Boolean = false,
    val includeSkinVariantsInZip: Boolean = false,
    val includeFlashInZip: Boolean = false,
    val tightTrimPack: Boolean = false,
    val gifActiveDirectionOnly: Boolean = false,
    val exportScale: SpriteExportScale = SpriteExportScale.SCALE_1X,
    val atlasMetadata: SpriteAtlasMetadata? = null,
    val frameDelaysMs: Map<Int, Int> = emptyMap(),
    val selectedInspectorCell: Int? = null,
    val hasPendingRebake: Boolean = false,
    val message: String? = null
) {
    val effectiveBakedSheet: Bitmap?
        get() = skinPreviewSheet ?: bakedSheet
}

private data class BakedBundleResult(
    val sheet: Bitmap,
    val meta: SpriteAtlasMetadata,
    val normalSheet: Bitmap,
    val emissiveSheet: Bitmap
)

class Baker3DViewModel(app: Application) : AndroidViewModel(app) {
    private val baker = FilamentOffscreenBaker(app)
    private val _uiState = MutableStateFlow(Baker3DUiState())
    val uiState: StateFlow<Baker3DUiState> = _uiState.asStateFlow()

    private var lastSculptRevision = 0L

    init {
        viewModelScope.launch {
            StudioBridge.sharedVoxelMaterials.collect { sharedMats ->
                _uiState.update { st ->
                    if (st.config.voxelMaterials != sharedMats) {
                        st.copy(config = st.config.copy(voxelMaterials = sharedMats))
                    } else {
                        st
                    }
                }
            }
        }
        viewModelScope.launch {
            StudioBridge.sculptBakeSeed.collect { seed ->
                if (seed != null && seed.revision > lastSculptRevision) {
                    lastSculptRevision = seed.revision
                    val poseCount = seed.poseUris.size.coerceAtLeast(1)
                    _uiState.update { st ->
                        st.copy(
                            modelUri = seed.modelUri,
                            poseUris = seed.poseUris,
                            poseDurationsMs = seed.poseDurationsMs,
                            modelDisplayName = seed.displayName,
                            isCustomExternalGlb = false,
                            config = st.config.copy(
                                voxelMaterials = seed.materials,
                                framesPerDirection = if (seed.poseUris.size > 1) poseCount else st.config.framesPerDirection
                            ),
                            palette = if (seed.palette.isNotEmpty()) seed.palette else st.palette,
                            message = if (seed.poseUris.size > 1) {
                                "Loaded ${seed.displayName} (${seed.poseUris.size} keyframe poses)"
                            } else {
                                "Loaded ${seed.displayName} from 3D Voxel Studio"
                            }
                        )
                    }
                }
            }
        }
    }

    fun syncFromActive3DProject(force: Boolean = false, silent: Boolean = false) {
        val st = _uiState.value
        if (st.isBaking) return
        if (!force && st.isCustomExternalGlb && st.modelUri != null) return
        viewModelScope.launch {
            val active3D = VoxelStorage.loadOrCreateDefault(getApplication())
            val frames = if (active3D.keyframes.isNotEmpty()) {
                active3D.keyframes.filter { it.voxels.isNotEmpty() }
            } else {
                listOf(VoxelKeyframe("kf-1", "Pose 1", 180, active3D.voxels))
            }
            val poses = frames.map { it.voxels }.filter { it.isNotEmpty() }
            if (poses.isEmpty()) return@launch
            val durations = frames.map { it.durationMs }
            runCatching {
                GlbVoxelExporter.writeMultiPoseBakeGlbs(
                    context = getApplication(),
                    poseVoxelFrames = poses,
                    voxelMaterials = active3D.materials
                )
            }.onSuccess { uris ->
                val display = "${active3D.name} (${active3D.voxels.size}v).glb"
                _uiState.update { cur ->
                    cur.copy(
                        modelUri = uris.first(),
                        poseUris = uris,
                        poseDurationsMs = durations,
                        modelDisplayName = display,
                        isCustomExternalGlb = false,
                        config = cur.config.copy(
                            voxelMaterials = active3D.materials,
                            framesPerDirection = if (uris.size > 1) uris.size else cur.config.framesPerDirection
                        ),
                        palette = if (active3D.palette.isNotEmpty()) active3D.palette else cur.palette,
                        message = if (silent) cur.message else "Synced ${active3D.name} from 3D Studio"
                    )
                }
            }
        }
    }

    fun setModelUri(uri: Uri) {
        val displayName = resolveUriDisplayName(uri)
        _uiState.update {
            it.copy(
                modelUri = uri,
                poseUris = emptyList(),
                modelDisplayName = displayName,
                isCustomExternalGlb = true,
                config = it.config.copy(
                    paletteLocked = false,
                    ditherStrength = 0f,
                    enableAmbientOcclusion = false,
                    renderSize = when {
                        it.config.pixelSize >= 96 -> 512
                        it.config.pixelSize >= 64 -> 384
                        else -> 256
                    }
                ),
                hasPendingRebake = false,
                message = "Loaded $displayName (True Color)"
            )
        }
    }

    fun clearBakerWork() {
        val st = _uiState.value
        if (st.isBaking) return
        _uiState.update {
            it.copy(
                modelUri = null,
                poseUris = emptyList(),
                poseDurationsMs = emptyList(),
                modelDisplayName = null,
                isCustomExternalGlb = false,
                bakedSheet = null,
                skinPreviewSheet = null,
                activeSkinPreset = null,
                bakedNormalSheet = null,
                bakedEmissiveSheet = null,
                atlasMetadata = null,
                frameDelaysMs = emptyMap(),
                selectedInspectorCell = null,
                hasPendingRebake = false,
                message = "Cleared baker workspace"
            )
        }
    }

    private fun resolveUriDisplayName(uri: Uri): String {
        val queried = runCatching {
            getApplication<Application>().contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
        val fallback = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')
        return queried?.takeIf { it.isNotBlank() }
            ?: fallback?.takeIf { it.isNotBlank() }
            ?: "model.glb"
    }

    fun selectPreset(preset: CameraPreset) {
        _uiState.update {
            it.copy(
                config = it.config.copy(cameraPreset = preset),
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun selectExportFormat(format: EngineExportFormat) {
        _uiState.update { it.copy(config = it.config.copy(exportFormat = format)) }
    }

    fun cycleCameraPreset() {
        _uiState.update { st ->
            val next = st.config.cameraPreset.next()
            st.copy(
                config = st.config.copy(cameraPreset = next),
                hasPendingRebake = st.bakedSheet != null,
                message = "Orthographic Camera: ${next.label}"
            )
        }
    }

    fun toSpriteBakerPreset(preset: CameraPreset = _uiState.value.config.cameraPreset): SpriteBaker.Preset =
        when (preset) {
            CameraPreset.ISOMETRIC -> SpriteBaker.Preset.ISOMETRIC
            CameraPreset.TOP_DOWN -> SpriteBaker.Preset.TOP_DOWN
            CameraPreset.SIDE -> SpriteBaker.Preset.SIDE_VIEW
        }

    fun setDirections(count: Int) {
        _uiState.update {
            it.copy(
                config = it.config.copy(directions = count),
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun setPixelSize(size: Int) {
        val superRes = when {
            size >= 96 -> 512
            size >= 64 -> 384
            else -> 256
        }
        _uiState.update {
            it.copy(
                config = it.config.copy(pixelSize = size, renderSize = superRes),
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun toggleOutline() {
        _uiState.update { st ->
            val nextAdd = !st.config.addOutline
            val nextMode = if (!nextAdd) {
                OutlineShaderMode.OFF
            } else if (st.config.outlineMode == OutlineShaderMode.OFF) {
                OutlineShaderMode.CHROMATIC_DARK
            } else {
                st.config.outlineMode
            }
            st.copy(
                config = st.config.copy(addOutline = nextAdd, outlineMode = nextMode),
                hasPendingRebake = st.bakedSheet != null
            )
        }
    }

    fun selectOutlineMode(mode: OutlineShaderMode) {
        _uiState.update {
            it.copy(
                config = it.config.copy(
                    outlineMode = mode,
                    addOutline = mode != OutlineShaderMode.OFF
                ),
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun selectDitherPattern(pattern: BayerPattern) {
        _uiState.update {
            it.copy(
                config = it.config.copy(ditherPattern = pattern),
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun setDitherStrength(strength: Float) {
        _uiState.update {
            it.copy(
                config = it.config.copy(ditherStrength = strength.coerceIn(0f, 1f)),
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun togglePaletteLocked() {
        _uiState.update { st ->
            val next = !st.config.paletteLocked
            st.copy(
                config = st.config.copy(paletteLocked = next),
                hasPendingRebake = st.bakedSheet != null,
                message = if (next) "Palette-Locked quantization On" else "Free color quantization (5-bit)"
            )
        }
    }

    fun toggleRimLight() {
        _uiState.update {
            it.copy(
                config = it.config.copy(enableRimLight = !it.config.enableRimLight),
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun setKeyLightAngleDeg(deg: Float) {
        _uiState.update {
            it.copy(
                config = it.config.copy(keyLightAngleDeg = deg.coerceIn(-180f, 180f)),
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun setKeyLightElevationDeg(deg: Float) {
        _uiState.update {
            it.copy(
                config = it.config.copy(keyLightElevationDeg = deg.coerceIn(20f, 85f)),
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun selectRimLightColor(colorHex: Long) {
        _uiState.update {
            it.copy(
                config = it.config.copy(rimLightColorHex = colorHex),
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun toggleSecondaryRim() {
        _uiState.update {
            it.copy(
                config = it.config.copy(secondaryRimEnabled = !it.config.secondaryRimEnabled),
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun selectSecondaryRimColor(colorHex: Long) {
        _uiState.update {
            it.copy(
                config = it.config.copy(secondaryRimColorHex = colorHex),
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun toggleIncludeNormalMapInZip() {
        _uiState.update { it.copy(includeNormalMapInZip = !it.includeNormalMapInZip) }
    }

    fun toggleIncludeEmissiveInZip() {
        _uiState.update { it.copy(includeEmissiveInZip = !it.includeEmissiveInZip) }
    }

    fun toggleIncludeSkinVariantsInZip() {
        _uiState.update { it.copy(includeSkinVariantsInZip = !it.includeSkinVariantsInZip) }
    }

    fun toggleIncludeFlashInZip() {
        _uiState.update { it.copy(includeFlashInZip = !it.includeFlashInZip) }
    }

    fun toggleTightTrimPack() {
        _uiState.update { st ->
            val next = !st.tightTrimPack
            st.copy(
                tightTrimPack = next,
                message = if (next) "Tight Trim Packing On (Re-bake to apply)" else "Uniform Grid Packing"
            )
        }
    }

    fun toggleGifScope() {
        _uiState.update { st ->
            val next = !st.gifActiveDirectionOnly
            st.copy(
                gifActiveDirectionOnly = next,
                message = if (next) "GIF Scope: Selected Direction" else "GIF Scope: Full 360° Turnaround"
            )
        }
    }

    fun selectExportScale(scale: SpriteExportScale) {
        _uiState.update {
            it.copy(
                exportScale = scale,
                message = "Export scale: ${scale.label}"
            )
        }
    }

    fun toggleAnchorBottomCenter() {
        _uiState.update { st ->
            val next = !st.config.anchorBottomCenter
            st.copy(
                config = st.config.copy(anchorBottomCenter = next),
                hasPendingRebake = st.bakedSheet != null,
                message = if (next) "Bottom-Center Anchor Lock enabled" else "Bottom-Center Anchor Lock disabled"
            )
        }
    }

    fun toggleEmissiveBloom() {
        _uiState.update { st ->
            val next = !st.config.enableEmissiveBloom
            st.copy(
                config = st.config.copy(enableEmissiveBloom = next),
                hasPendingRebake = st.bakedSheet != null,
                message = if (next) "Emissive Pixel Bloom enabled" else "Emissive Pixel Bloom disabled"
            )
        }
    }

    fun setBloomIntensity(intensity: Float) {
        _uiState.update {
            it.copy(
                config = it.config.copy(bloomIntensity = intensity.coerceIn(0.1f, 1.0f)),
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun selectSkinPreset(preset: BuiltInSkinSwap?) {
        val st = _uiState.value
        val base = st.bakedSheet
        if (preset == null || base == null) {
            st.skinPreviewSheet?.recycle()
            _uiState.update {
                it.copy(
                    activeSkinPreset = null,
                    skinPreviewSheet = null,
                    message = if (preset == null) "Showing Base baked colors" else null
                )
            }
            return
        }
        viewModelScope.launch {
            val recolored = withContext(Dispatchers.Default) {
                PaletteSwapGenerator.recolorBitmap(base, emptyMap(), preset)
            }
            val oldPreview = _uiState.value.skinPreviewSheet
            _uiState.update {
                it.copy(
                    activeSkinPreset = preset,
                    skinPreviewSheet = recolored,
                    message = "Skin Variant Preview: ${preset.label}"
                )
            }
            if (oldPreview !== recolored) {
                oldPreview?.recycle()
            }
        }
    }

    fun toggleAmbientOcclusion() {
        _uiState.update {
            it.copy(
                config = it.config.copy(enableAmbientOcclusion = !it.config.enableAmbientOcclusion),
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun toggleFloorShadow() {
        _uiState.update {
            it.copy(
                config = it.config.copy(enableFloorShadow = !it.config.enableFloorShadow),
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun applyExportProfile(profile: EngineExportProfile) {
        _uiState.update {
            it.copy(
                config = it.config.copy(
                    exportFormat = profile.format,
                    directions = profile.directions,
                    pixelSize = profile.pixelSize
                ),
                hasPendingRebake = it.bakedSheet != null,
                message = "Applied ${profile.label} profile (${profile.directions}-Dir · ${profile.pixelSize}px)"
            )
        }
    }

    fun selectPalette(retro: RetroPalette) {
        val nextSelected = retro.colors.firstOrNull()?.normalizedVoxelColor() ?: _uiState.value.selectedMaterialColor
        _uiState.update {
            it.copy(
                palette = retro.colors,
                selectedMaterialColor = nextSelected,
                hasPendingRebake = it.bakedSheet != null
            )
        }
    }

    fun selectMaterialColor(colorArgb: Int) {
        val norm = colorArgb.normalizedVoxelColor()
        _uiState.update {
            it.copy(
                selectedMaterialColor = norm,
                config = it.config.copy(outlineTintColor = norm)
            )
        }
    }

    fun setMaterialMetallic(metallic: Float) {
        _uiState.update { st ->
            val norm = st.selectedMaterialColor.normalizedVoxelColor()
            val cur = st.config.voxelMaterials.materialFor(norm)
            val next = cur.copy(metallic = metallic).clamped()
            val updated = st.config.voxelMaterials + (norm to next)
            StudioBridge.updateSharedMaterials(updated)
            st.copy(
                config = st.config.copy(voxelMaterials = updated),
                hasPendingRebake = st.bakedSheet != null
            )
        }
    }

    fun setMaterialRoughness(roughness: Float) {
        _uiState.update { st ->
            val norm = st.selectedMaterialColor.normalizedVoxelColor()
            val cur = st.config.voxelMaterials.materialFor(norm)
            val next = cur.copy(roughness = roughness).clamped()
            val updated = st.config.voxelMaterials + (norm to next)
            StudioBridge.updateSharedMaterials(updated)
            st.copy(
                config = st.config.copy(voxelMaterials = updated),
                hasPendingRebake = st.bakedSheet != null
            )
        }
    }

    fun setMaterialEmissive(emissive: Float) {
        _uiState.update { st ->
            val norm = st.selectedMaterialColor.normalizedVoxelColor()
            val cur = st.config.voxelMaterials.materialFor(norm)
            val next = cur.copy(emissive = emissive).clamped()
            val updated = st.config.voxelMaterials + (norm to next)
            StudioBridge.updateSharedMaterials(updated)
            st.copy(
                config = st.config.copy(voxelMaterials = updated),
                hasPendingRebake = st.bakedSheet != null
            )
        }
    }

    fun setMaterialNoise(noise: Float) {
        _uiState.update { st ->
            val norm = st.selectedMaterialColor.normalizedVoxelColor()
            val cur = st.config.voxelMaterials.materialFor(norm)
            val next = cur.copy(noise = noise).clamped()
            val updated = st.config.voxelMaterials + (norm to next)
            StudioBridge.updateSharedMaterials(updated)
            st.copy(
                config = st.config.copy(voxelMaterials = updated),
                hasPendingRebake = st.bakedSheet != null
            )
        }
    }

    fun applyMaterialPreset(preset: VoxelMaterialPreset) {
        _uiState.update { st ->
            val norm = st.selectedMaterialColor.normalizedVoxelColor()
            val updated = st.config.voxelMaterials + (norm to preset.properties.clamped())
            StudioBridge.updateSharedMaterials(updated)
            st.copy(
                config = st.config.copy(voxelMaterials = updated),
                hasPendingRebake = st.bakedSheet != null,
                message = "${norm.toHexRgbString()} set to ${preset.label}"
            )
        }
    }

    fun resetSelectedMaterial() {
        _uiState.update { st ->
            val norm = st.selectedMaterialColor.normalizedVoxelColor()
            val updated = st.config.voxelMaterials - norm
            StudioBridge.updateSharedMaterials(updated)
            st.copy(
                config = st.config.copy(voxelMaterials = updated),
                hasPendingRebake = st.bakedSheet != null
            )
        }
    }

    fun resetAllMaterials() {
        StudioBridge.updateSharedMaterials(emptyMap())
        _uiState.update { st ->
            st.copy(
                config = st.config.copy(voxelMaterials = emptyMap()),
                hasPendingRebake = st.bakedSheet != null,
                message = "Cleared custom voxel color materials"
            )
        }
    }

    fun bakeSpriteSheet() {
        val st = _uiState.value
        val uri = st.modelUri ?: run {
            _uiState.update { it.copy(message = "Pick a local .glb or .gltf model first") }
            return
        }

        viewModelScope.launch {
            val effectivePoses = st.poseUris.ifEmpty { listOf(uri) }
            val cols = if (effectivePoses.size > 1) effectivePoses.size else st.config.framesPerDirection
            val totalExpected = (st.config.directions * cols).coerceAtLeast(1)
            _uiState.update {
                it.copy(
                    isBaking = true,
                    bakeCompleted = 0,
                    bakeTotal = totalExpected,
                    message = null
                )
            }
            runCatching {
                val frames = baker.bakeMultiPoseModelToSprites(effectivePoses, st.config, st.palette) { done, total ->
                    _uiState.update { cur -> cur.copy(bakeCompleted = done, bakeTotal = total) }
                }
                val packed = withContext(Dispatchers.Default) {
                    if (st.tightTrimPack) {
                        SpriteSheetPacker.packTrimmedBakedFrames(
                            frames = frames,
                            tileW = st.config.pixelSize,
                            tileH = st.config.pixelSize
                        )
                    } else {
                        SpriteSheetPacker.packBakedFrames(
                            frames = frames,
                            tileW = st.config.pixelSize,
                            tileH = st.config.pixelSize,
                            columns = cols
                        )
                    }
                }
                val hasPixels = withContext(Dispatchers.Default) {
                    hasAnyOpaquePixels(packed.first)
                }
                if (!hasPixels) {
                    frames.forEach { it.bitmap.recycle() }
                    packed.first.recycle()
                    error("Bake produced blank frames — try another camera preset or check .glb mesh bounds")
                }
                val heroFramesPixels = withContext(Dispatchers.Default) {
                    frames.map { f ->
                        IntArray(f.bitmap.width * f.bitmap.height).also { arr ->
                            f.bitmap.getPixels(arr, 0, f.bitmap.width, 0, 0, f.bitmap.width, f.bitmap.height)
                        }
                    }
                }
                val heroNormalPixels = withContext(Dispatchers.Default) {
                    frames.map { f ->
                        val nBmp = PixelArtProcessor.generatePixelNormalMap(f.bitmap)
                        IntArray(nBmp.width * nBmp.height).also { arr ->
                            nBmp.getPixels(arr, 0, nBmp.width, 0, 0, nBmp.width, nBmp.height)
                            nBmp.recycle()
                        }
                    }
                }
                frames.forEach { it.bitmap.recycle() }
                val normalSheet = withContext(Dispatchers.Default) {
                    PixelArtProcessor.generatePixelNormalMap(packed.first)
                }
                val emissiveSwatches = st.config.voxelMaterials
                    .filterValues { it.emissive >= 0.1f }
                    .keys
                val emissiveSheet = withContext(Dispatchers.Default) {
                    PixelArtProcessor.generateEmissiveMaskBitmap(packed.first, emissiveSwatches)
                }
                BakedBundleResult(
                    sheet = packed.first,
                    meta = packed.second,
                    normalSheet = normalSheet,
                    emissiveSheet = emissiveSheet
                ).also {
                    StudioBridge.pushPlayableHero(
                        name = st.modelDisplayName ?: "BakedHero",
                        width = st.config.pixelSize,
                        height = st.config.pixelSize,
                        framesPixels = heroFramesPixels,
                        normalFramesPixels = heroNormalPixels,
                        directions = st.config.directions,
                        frameDelayMs = st.poseDurationsMs.firstOrNull() ?: 160
                    )
                }
            }.onSuccess { result ->
                val sheet = result.sheet
                val meta = result.meta
                val normalSheet = result.normalSheet
                val emissiveSheet = result.emissiveSheet
                val initialDelays = if (st.poseDurationsMs.isNotEmpty()) {
                    meta.frames.mapIndexedNotNull { idx, frameMeta ->
                        st.poseDurationsMs.getOrNull(frameMeta.frame)?.let { idx to it }
                    }.toMap()
                } else {
                    emptyMap()
                }
                _uiState.value.skinPreviewSheet?.recycle()
                _uiState.value.bakedEmissiveSheet?.recycle()
                _uiState.update {
                    it.copy(
                        isBaking = false,
                        bakeCompleted = meta.frames.size,
                        bakeTotal = meta.frames.size,
                        bakedSheet = sheet,
                        skinPreviewSheet = null,
                        activeSkinPreset = null,
                        bakedNormalSheet = normalSheet,
                        bakedEmissiveSheet = emissiveSheet,
                        atlasMetadata = meta,
                        frameDelaysMs = initialDelays,
                        selectedInspectorCell = if (meta.frames.isNotEmpty()) 0 else null,
                        hasPendingRebake = false,
                        message = "Baked ${meta.frames.size} sprite frames + _n/_e maps"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isBaking = false, message = err.message ?: "3D bake failed")
                }
            }
        }
    }

    private fun hasAnyOpaquePixels(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        val row = IntArray(w)
        for (y in 0 until h) {
            bmp.getPixels(row, 0, w, 0, y, w, 1)
            for (x in row.indices) {
                if (android.graphics.Color.alpha(row[x]) >= 16) return true
            }
        }
        return false
    }

    fun selectInspectorCell(cellIndex: Int?) {
        _uiState.update { it.copy(selectedInspectorCell = cellIndex) }
    }

    fun setCellDelayMs(cellIndex: Int, delayMs: Int) {
        val clamped = delayMs.coerceIn(40, 600)
        _uiState.update { st ->
            st.copy(frameDelaysMs = st.frameDelaysMs + (cellIndex to clamped))
        }
    }

    fun applyDelayToAllCells(delayMs: Int) {
        val st = _uiState.value
        val count = st.atlasMetadata?.frames?.size ?: return
        val clamped = delayMs.coerceIn(40, 600)
        val map = (0 until count).associateWith { clamped }
        _uiState.update {
            it.copy(
                frameDelaysMs = map,
                message = "Applied ${clamped}ms timing to all $count sheet cells"
            )
        }
    }

    fun resetCellDelays() {
        _uiState.update {
            it.copy(
                frameDelaysMs = emptyMap(),
                message = "Reset all cell timings to 160ms default"
            )
        }
    }

    fun extractPaletteFromSheet() {
        val sheet = _uiState.value.bakedSheet ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val extracted = MedianCutQuantizer.extractPalette(sheet, 16)
            if (extracted.isNotEmpty()) {
                _uiState.update {
                    it.copy(palette = extracted, message = "Extracted ${extracted.size} dominant colors")
                }
            }
        }
    }

    fun exportBakedZip(destUri: Uri) {
        val st = _uiState.value
        val baseSheet = st.bakedSheet ?: return
        val exportSheet = st.effectiveBakedSheet ?: baseSheet
        val meta = st.atlasMetadata ?: return
        val durations = meta.frames.indices.map { idx -> st.frameDelaysMs[idx] ?: 160 }
        val normalToExport = if (st.includeNormalMapInZip) st.bakedNormalSheet else null
        viewModelScope.launch {
            val variantSheets = LinkedHashMap<String, Bitmap>()
            if (st.includeSkinVariantsInZip) {
                withContext(Dispatchers.Default) {
                    listOf(
                        BuiltInSkinSwap.CRIMSON,
                        BuiltInSkinSwap.FROST,
                        BuiltInSkinSwap.TOXIC,
                        BuiltInSkinSwap.GOLD_BOSS
                    ).forEach { preset ->
                        variantSheets[preset.slug] = PaletteSwapGenerator.recolorBitmap(baseSheet, emptyMap(), preset)
                    }
                }
            }
            val flashSheet = if (st.includeFlashInZip) {
                withContext(Dispatchers.Default) {
                    PixelArtProcessor.createSilhouetteFlashBitmap(exportSheet)
                }
            } else null
            val emissiveToExport = if (st.includeEmissiveInZip) st.bakedEmissiveSheet else null
            SafBundleExporter.exportZipBundle(
                context = getApplication(),
                destUri = destUri,
                spriteSheet = exportSheet,
                atlasMetadata = meta,
                project = null,
                exportFormat = st.config.exportFormat,
                frameDurationsMs = durations,
                normalSheet = normalToExport,
                variantSheets = variantSheets,
                flashSheet = flashSheet,
                emissiveSheet = emissiveToExport,
                exportScale = st.exportScale
            )
            variantSheets.values.forEach { it.recycle() }
            flashSheet?.recycle()
            val normalSuffix = if (normalToExport != null) " + _n" else ""
            val emissiveSuffix = if (emissiveToExport != null) " + _e" else ""
            val flashSuffix = if (flashSheet != null) " + _flash" else ""
            val skinSuffix = if (variantSheets.isNotEmpty()) " + ${variantSheets.size} skins" else ""
            val scaleSuffix = if (st.exportScale != SpriteExportScale.SCALE_1X) " (${st.exportScale.label})" else ""
            _uiState.update {
                it.copy(message = "Saved PNG$normalSuffix$emissiveSuffix$flashSuffix$skinSuffix$scaleSuffix + ${st.config.exportFormat.label} ZIP")
            }
        }
    }

    fun sendBakedSheetTo2DEditor(): Boolean {
        val st = _uiState.value
        val sheet = st.effectiveBakedSheet ?: return false
        val meta = st.atlasMetadata ?: return false
        if (meta.frames.isEmpty()) return false

        val tw = meta.tileWidth.coerceIn(8, 128)
        val th = meta.tileHeight.coerceIn(8, 128)
        val frameBuffers = meta.frames.map { frameMeta ->
            val r = frameMeta.rect
            val cropW = r.w.coerceAtMost(sheet.width - r.x).coerceAtLeast(1)
            val cropH = r.h.coerceAtMost(sheet.height - r.y).coerceAtLeast(1)
            val raw = IntArray(cropW * cropH)
            sheet.getPixels(raw, 0, cropW, r.x.coerceIn(0, sheet.width - 1), r.y.coerceIn(0, sheet.height - 1), cropW, cropH)
            if (cropW == tw && cropH == th) {
                raw
            } else {
                IntArray(tw * th).also { padded ->
                    val copyW = minOf(cropW, tw)
                    val copyH = minOf(cropH, th)
                    for (py in 0 until copyH) {
                        for (px in 0 until copyW) {
                            padded[py * tw + px] = raw[py * cropW + px]
                        }
                    }
                }
            }
        }
        val durations = meta.frames.indices.map { idx -> st.frameDelaysMs[idx] ?: 160 }
        val baseName = (st.modelDisplayName ?: "BakedModel")
            .substringBeforeLast('.')
            .ifBlank { "BakedSprite" } + "_2D"
        StudioBridge.pushBakedSheetTo2D(
            name = baseName,
            width = tw,
            height = th,
            framesPixels = frameBuffers,
            frameDurationsMs = durations,
            directions = st.config.directions,
            palette = st.palette
        )
        return true
    }

    fun exportTurnaroundGif(destUri: Uri, activeDirection: Int = 0) {
        val st = _uiState.value
        val sheet = st.effectiveBakedSheet ?: return
        val meta = st.atlasMetadata ?: return
        val selectedPairs = if (st.gifActiveDirectionOnly) {
            meta.frames.mapIndexed { idx, frameMeta -> idx to frameMeta }
                .filter { it.second.direction == activeDirection }
                .ifEmpty { meta.frames.mapIndexed { idx, frameMeta -> idx to frameMeta } }
        } else {
            meta.frames.mapIndexed { idx, frameMeta -> idx to frameMeta }
        }
        val delays = selectedPairs.map { (idx, _) -> st.frameDelaysMs[idx] ?: 160 }
        viewModelScope.launch {
            val tiles = withContext(Dispatchers.Default) {
                selectedPairs.map { (_, frameMeta) ->
                    val r = frameMeta.rect
                    val cropped = Bitmap.createBitmap(
                        sheet,
                        r.x.coerceIn(0, sheet.width - 1),
                        r.y.coerceIn(0, sheet.height - 1),
                        r.w.coerceAtMost(sheet.width - r.x).coerceAtLeast(1),
                        r.h.coerceAtMost(sheet.height - r.y).coerceAtLeast(1)
                    )
                    if (!frameMeta.trimmed) {
                        cropped
                    } else {
                        val fullW = (frameMeta.sourceW ?: meta.tileWidth).coerceAtLeast(1)
                        val fullH = (frameMeta.sourceH ?: meta.tileHeight).coerceAtLeast(1)
                        val canvasBmp = Bitmap.createBitmap(fullW, fullH, Bitmap.Config.ARGB_8888)
                        val c = android.graphics.Canvas(canvasBmp)
                        c.drawBitmap(cropped, frameMeta.sourceX.toFloat(), frameMeta.sourceY.toFloat(), null)
                        cropped.recycle()
                        canvasBmp
                    }
                }
            }
            SafBundleExporter.exportGifAnimationWithDelays(
                context = getApplication(),
                destUri = destUri,
                frames = tiles,
                frameDelaysMs = delays,
                exportScale = st.exportScale
            )
            tiles.forEach { it.recycle() }
            val scopeLabel = if (st.gifActiveDirectionOnly) "dir #$activeDirection" else "360°"
            val scaleSuffix = if (st.exportScale != SpriteExportScale.SCALE_1X) " ${st.exportScale.label}" else ""
            _uiState.update { it.copy(message = "Exported ${tiles.size}-frame $scopeLabel$scaleSuffix GIF") }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
