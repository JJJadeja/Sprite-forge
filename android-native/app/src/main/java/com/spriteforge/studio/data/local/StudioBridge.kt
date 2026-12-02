package com.spriteforge.studio.data.local

import android.net.Uri
import com.spriteforge.studio.domain.model.BuiltInPalettes
import com.spriteforge.studio.domain.model.FrameBox
import com.spriteforge.studio.domain.model.FrameJuiceEvent
import com.spriteforge.studio.domain.model.VoxelBlock
import com.spriteforge.studio.domain.model.VoxelMaterialProperties
import com.spriteforge.studio.domain.model.VoxelTemplate
import com.spriteforge.studio.engine.model3d.DepthSculptProfile
import com.spriteforge.studio.engine.model3d.PixelToVoxelSculptor
import com.spriteforge.studio.engine.tilemap.Hd2dLightingEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ExtrudedVoxelSeed(
    val revision: Long,
    val sourceName: String,
    val gridSize: Int,
    val voxels: List<VoxelBlock>,
    val palette: List<Int>,
    val profileLabel: String = DepthSculptProfile.HERO_ROUNDED.label
)

data class SculptBakeSeed(
    val revision: Long,
    val modelUri: Uri,
    val poseUris: List<Uri> = emptyList(),
    val poseDurationsMs: List<Int> = emptyList(),
    val displayName: String,
    val materials: Map<Int, VoxelMaterialProperties>,
    val palette: List<Int>
)

data class Baked2DHandoffSeed(
    val revision: Long,
    val name: String,
    val width: Int,
    val height: Int,
    val framesPixels: List<IntArray>,
    val frameDurationsMs: List<Int>,
    val directions: Int,
    val palette: List<Int>
)

data class HudThemeSeed(
    val revision: Long,
    val panelSize: Int,
    val panelPixels: IntArray,
    val insetMargin: Int,
    val glyphs: Map<Char, IntArray>,
    val fontColorArgb: Int
)

data class PlayableHeroSeed(
    val revision: Long,
    val name: String,
    val width: Int,
    val height: Int,
    val framesPixels: List<IntArray>,
    val normalFramesPixels: List<IntArray> = emptyList(),
    val frameJuiceEvents: List<FrameJuiceEvent?> = emptyList(),
    val frameBoxes: List<List<FrameBox>> = emptyList(),
    val directions: Int = 1,
    val frameDelayMs: Int = 140
)

data class Open2DCommand(
    val revision: Long,
    val projectId: String? = null,
    val createNewName: String? = null,
    val width: Int = 32,
    val height: Int = 32
)

data class Open3DCommand(
    val revision: Long,
    val voxelProjectId: String? = null,
    val template: VoxelTemplate? = null
)

/**
 * In-memory offline state bridge synchronizing active 2D sprites, 3D voxel models,
 * HD-2D normal maps, Combat Juice/Chiptune SFX events, and Font/UI HUD skins across all studio screens.
 */
object StudioBridge {
    private var extrudeSeq = 0L
    private var bakeSeq = 0L
    private var open2DSeq = 0L
    private var open3DSeq = 0L
    private var handoff2DSeq = 0L
    private var heroSeq = 0L
    private var hudSeq = 0L

    private val _extrudedSeed = MutableStateFlow<ExtrudedVoxelSeed?>(null)
    val extrudedSeed: StateFlow<ExtrudedVoxelSeed?> = _extrudedSeed.asStateFlow()

    private val _sculptBakeSeed = MutableStateFlow<SculptBakeSeed?>(null)
    val sculptBakeSeed: StateFlow<SculptBakeSeed?> = _sculptBakeSeed.asStateFlow()

    private val _open2DCommand = MutableStateFlow<Open2DCommand?>(null)
    val open2DCommand: StateFlow<Open2DCommand?> = _open2DCommand.asStateFlow()

    private val _bakedTo2DSeed = MutableStateFlow<Baked2DHandoffSeed?>(null)
    val bakedTo2DSeed: StateFlow<Baked2DHandoffSeed?> = _bakedTo2DSeed.asStateFlow()

    private val _playableHeroSeed = MutableStateFlow<PlayableHeroSeed?>(null)
    val playableHeroSeed: StateFlow<PlayableHeroSeed?> = _playableHeroSeed.asStateFlow()

    private val _sharedHudTheme = MutableStateFlow<HudThemeSeed?>(null)
    val sharedHudTheme: StateFlow<HudThemeSeed?> = _sharedHudTheme.asStateFlow()

    private val _open3DCommand = MutableStateFlow<Open3DCommand?>(null)
    val open3DCommand: StateFlow<Open3DCommand?> = _open3DCommand.asStateFlow()

    private val _sharedVoxelMaterials = MutableStateFlow<Map<Int, VoxelMaterialProperties>>(emptyMap())
    val sharedVoxelMaterials: StateFlow<Map<Int, VoxelMaterialProperties>> = _sharedVoxelMaterials.asStateFlow()

    private val _sharedPalette = MutableStateFlow<List<Int>>(BuiltInPalettes.ENDESGA32.colors)
    val sharedPalette: StateFlow<List<Int>> = _sharedPalette.asStateFlow()

    fun requestOpen2DProject(projectId: String) {
        open2DSeq += 1L
        _open2DCommand.value = Open2DCommand(revision = open2DSeq, projectId = projectId)
    }

    fun requestCreate2DProject(name: String, width: Int, height: Int) {
        open2DSeq += 1L
        _open2DCommand.value = Open2DCommand(
            revision = open2DSeq,
            createNewName = name,
            width = width,
            height = height
        )
    }

    fun requestOpen3DProject(voxelProjectId: String) {
        open3DSeq += 1L
        _open3DCommand.value = Open3DCommand(revision = open3DSeq, voxelProjectId = voxelProjectId)
    }

    fun requestLoad3DTemplate(template: VoxelTemplate) {
        open3DSeq += 1L
        _open3DCommand.value = Open3DCommand(revision = open3DSeq, template = template)
    }

    fun pushExtrudeFrom2D(
        sourceName: String,
        width: Int,
        height: Int,
        pixels: IntArray,
        palette: List<Int>,
        extrudeDepth: Int = 6,
        profile: DepthSculptProfile = DepthSculptProfile.HERO_ROUNDED,
        symmetricZ: Boolean = true
    ) {
        val sculpted = PixelToVoxelSculptor.sculptFrom2D(
            width = width,
            height = height,
            pixels = pixels,
            profile = profile,
            maxDepth = extrudeDepth,
            symmetricZ = symmetricZ
        )

        if (palette.isNotEmpty()) {
            _sharedPalette.value = palette
        }
        extrudeSeq += 1L
        _extrudedSeed.value = ExtrudedVoxelSeed(
            revision = extrudeSeq,
            sourceName = sourceName,
            gridSize = sculpted.gridSize,
            voxels = sculpted.voxels,
            palette = if (palette.isNotEmpty()) palette else _sharedPalette.value,
            profileLabel = profile.label
        )
    }

    fun pushSculptToBaker(
        modelUri: Uri,
        displayName: String,
        materials: Map<Int, VoxelMaterialProperties>,
        palette: List<Int>,
        poseUris: List<Uri> = emptyList(),
        poseDurationsMs: List<Int> = emptyList()
    ) {
        _sharedVoxelMaterials.value = materials
        if (palette.isNotEmpty()) _sharedPalette.value = palette
        bakeSeq += 1L
        _sculptBakeSeed.value = SculptBakeSeed(
            revision = bakeSeq,
            modelUri = modelUri,
            poseUris = poseUris,
            poseDurationsMs = poseDurationsMs,
            displayName = displayName,
            materials = materials,
            palette = palette
        )
    }

    fun updateSharedMaterials(materials: Map<Int, VoxelMaterialProperties>) {
        _sharedVoxelMaterials.value = materials
    }

    fun updateSharedPalette(palette: List<Int>) {
        if (palette.isNotEmpty()) {
            _sharedPalette.value = palette
        }
    }

    fun publishHudTheme(
        panelSize: Int,
        panelPixels: IntArray,
        insetMargin: Int,
        glyphs: Map<Char, IntArray>,
        fontColorArgb: Int
    ) {
        hudSeq += 1L
        _sharedHudTheme.value = HudThemeSeed(
            revision = hudSeq,
            panelSize = panelSize,
            panelPixels = panelPixels.copyOf(),
            insetMargin = insetMargin,
            glyphs = glyphs.mapValues { it.value.copyOf() },
            fontColorArgb = fontColorArgb
        )
    }

    fun pushBakedSheetTo2D(
        name: String,
        width: Int,
        height: Int,
        framesPixels: List<IntArray>,
        frameDurationsMs: List<Int>,
        directions: Int,
        palette: List<Int>
    ) {
        if (framesPixels.isEmpty()) return
        if (palette.isNotEmpty()) _sharedPalette.value = palette
        handoff2DSeq += 1L
        _bakedTo2DSeed.value = Baked2DHandoffSeed(
            revision = handoff2DSeq,
            name = name.ifBlank { "BakedSprite" },
            width = width.coerceIn(8, 128),
            height = height.coerceIn(8, 128),
            framesPixels = framesPixels,
            frameDurationsMs = frameDurationsMs,
            directions = directions.coerceAtLeast(1),
            palette = if (palette.isNotEmpty()) palette else _sharedPalette.value
        )
        pushPlayableHero(
            name = name,
            width = width,
            height = height,
            framesPixels = framesPixels,
            directions = directions,
            frameDelayMs = frameDurationsMs.firstOrNull() ?: 140
        )
    }

    fun pushPlayableHero(
        name: String,
        width: Int,
        height: Int,
        framesPixels: List<IntArray>,
        directions: Int = 1,
        frameDelayMs: Int = 140,
        normalFramesPixels: List<IntArray> = emptyList(),
        frameJuiceEvents: List<FrameJuiceEvent?> = emptyList(),
        frameBoxes: List<List<FrameBox>> = emptyList()
    ) {
        if (framesPixels.isEmpty()) return
        val safeW = width.coerceIn(8, 128)
        val safeH = height.coerceIn(8, 128)
        val normals = if (normalFramesPixels.size == framesPixels.size) {
            normalFramesPixels
        } else {
            framesPixels.map { px -> Hd2dLightingEngine.generateNormalMapFromPixels(safeW, safeH, px) }
        }
        heroSeq += 1L
        _playableHeroSeed.value = PlayableHeroSeed(
            revision = heroSeq,
            name = name.ifBlank { "Hero" },
            width = safeW,
            height = safeH,
            framesPixels = framesPixels,
            normalFramesPixels = normals,
            frameJuiceEvents = frameJuiceEvents,
            frameBoxes = frameBoxes,
            directions = directions.coerceAtLeast(1),
            frameDelayMs = frameDelayMs.coerceIn(50, 400)
        )
    }
}

