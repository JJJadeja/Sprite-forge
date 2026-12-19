package com.spriteforge.studio.ui.editor2d

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import com.spriteforge.studio.data.local.Baked2DHandoffSeed
import com.spriteforge.studio.data.local.PaletteFileParser
import com.spriteforge.studio.data.local.ProjectStorage
import com.spriteforge.studio.data.local.SafBundleExporter
import com.spriteforge.studio.data.local.SavedProjectSummary
import com.spriteforge.studio.data.local.StudioBridge
import com.spriteforge.studio.data.local.StudioPreferences
import com.spriteforge.studio.data.local.StudioPreferencesStore
import com.spriteforge.studio.data.local.StylusButtonAction
import com.spriteforge.studio.domain.history.CommandHistory
import com.spriteforge.studio.domain.history.PixelDelta
import com.spriteforge.studio.domain.history.PixelStrokeCommand
import com.spriteforge.studio.domain.model.BayerPattern
import com.spriteforge.studio.domain.model.BuiltInPalettes
import com.spriteforge.studio.domain.model.BuiltInSkinSwap
import com.spriteforge.studio.domain.model.CanvasAnchor
import com.spriteforge.studio.domain.model.CanvasTool
import com.spriteforge.studio.domain.model.EngineExportFormat
import com.spriteforge.studio.domain.model.EngineExportProfile
import com.spriteforge.studio.domain.model.FrameBox
import com.spriteforge.studio.domain.model.FrameBoxKind
import com.spriteforge.studio.domain.model.FrameJuiceEvent
import com.spriteforge.studio.domain.model.FrameTag
import com.spriteforge.studio.domain.model.HueShiftRampGenerator
import com.spriteforge.studio.domain.model.LayerBlendMode
import com.spriteforge.studio.domain.model.PaletteSwapGenerator
import com.spriteforge.studio.domain.model.PaletteSwapMap
import com.spriteforge.studio.domain.model.PaletteTools
import com.spriteforge.studio.domain.model.PixelLayer
import com.spriteforge.studio.domain.model.PlaybackLoopMode
import com.spriteforge.studio.domain.model.RetroPalette
import com.spriteforge.studio.domain.model.ShadeDirection
import com.spriteforge.studio.domain.model.SpriteExportScale
import com.spriteforge.studio.domain.model.SpriteFrame
import com.spriteforge.studio.domain.model.SpritePoint
import com.spriteforge.studio.domain.model.SpriteProject
import com.spriteforge.studio.domain.model.SymmetryAxis
import com.spriteforge.studio.engine.audio.ChiptuneSfxEngine
import com.spriteforge.studio.engine.audio.ChiptuneSfxPreset
import com.spriteforge.studio.engine.baker3d.SpriteSheetPacker
import com.spriteforge.studio.engine.canvas2d.AutoShadeEngine
import com.spriteforge.studio.engine.canvas2d.AutoShadeLightAngle
import com.spriteforge.studio.engine.canvas2d.DestructibleShatterEngine
import com.spriteforge.studio.engine.canvas2d.FactionColorGene
import com.spriteforge.studio.engine.canvas2d.FingerPathChoreographer
import com.spriteforge.studio.engine.canvas2d.GearHeadPreset
import com.spriteforge.studio.engine.canvas2d.GearWeaponPreset
import com.spriteforge.studio.engine.canvas2d.OnionSkinGhost
import com.spriteforge.studio.engine.canvas2d.OnionSkinRenderer
import com.spriteforge.studio.engine.canvas2d.OnionSkinSettings
import com.spriteforge.studio.engine.canvas2d.PhotoToPixelConfig
import com.spriteforge.studio.engine.canvas2d.PhotoToPixelEngine
import com.spriteforge.studio.engine.canvas2d.PixelClipboard
import com.spriteforge.studio.engine.canvas2d.PixelRasterizer
import com.spriteforge.studio.engine.canvas2d.PixelSelectionRect
import com.spriteforge.studio.engine.canvas2d.ProceduralMotionPreset
import com.spriteforge.studio.engine.canvas2d.ProceduralVfxGenerator
import com.spriteforge.studio.engine.canvas2d.ProceduralVfxPreset
import com.spriteforge.studio.engine.canvas2d.ShatterStyle
import com.spriteforge.studio.engine.canvas2d.SmearDirection
import com.spriteforge.studio.engine.canvas2d.SwapGearGeneticsEngine
import com.spriteforge.studio.engine.filters.MedianCutQuantizer
import com.spriteforge.studio.engine.filters.PaletteQuantizer
import com.spriteforge.studio.engine.filters.PixelArtProcessor
import com.spriteforge.studio.engine.filters.applyBayerDitheringWithPattern
import com.spriteforge.studio.engine.filters.cycleBayerPattern
import com.spriteforge.studio.engine.filters.intensityToSpread
import com.spriteforge.studio.engine.filters.prepareDitheredLayerExport
import com.spriteforge.studio.engine.model3d.DepthSculptProfile
import com.spriteforge.studio.engine.model3d.OfflinePromptForgeEngine
import com.spriteforge.studio.engine.vision.VisionSpritePipeline
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

enum class BuiltInPixelStamp(val label: String, val size: Int, val pattern: String) {
    PLUS_3X3("Plus 3×3", 3, ".#.,###,.#."),
    DIAMOND_5X5("Diamond 5×5", 5, "..#..,###,#.."),
    SPARKLE_3X3("Sparkle", 3, "#.#,.#.,#.#");

    fun toClipboard(colorArgb: Int): PixelClipboard {
        val rows = when (this) {
            DIAMOND_5X5 -> listOf("..#..", ".###.", "#####", ".###.", "..#..")
            else -> pattern.split(",")
        }
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            val row = rows.getOrNull(y) ?: ""
            for (x in 0 until size) {
                if (row.getOrNull(x) == '#') {
                    pixels[y * size + x] = colorArgb
                }
            }
        }
        return PixelClipboard(size, size, pixels)
    }
}

data class Editor2DUiState(
    val project: SpriteProject = ProjectStorage.createBlankProject(),
    val savedProjects: List<SavedProjectSummary> = emptyList(),
    val activeFrameIndex: Int = 0,
    val activeLayerIndex: Int = 0,
    val activeTool: CanvasTool = CanvasTool.PENCIL,
    val brushSize: Int = 1,
    val shapeFilled: Boolean = false,
    val shadeDirection: ShadeDirection = ShadeDirection.DARKEN,
    val symmetry: SymmetryAxis = SymmetryAxis.NONE,
    val activeColor: Int = BuiltInPalettes.PICO8.colors[8],
    val showGrid: Boolean = true,
    val onionSkinEnabled: Boolean = false,
    val onionSkinSettings: OnionSkinSettings = OnionSkinSettings(),
    val isPlaying: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val revisionTick: Int = 0,
    val resetZoomToken: Int = 0,
    val previewIndices: List<Int> = emptyList(),
    val selectionRect: PixelSelectionRect? = null,
    val floatingSelectionBitmap: Bitmap? = null,
    val isFloatingSelection: Boolean = false,
    val hasClipboard: Boolean = false,
    val hasCustomStamp: Boolean = false,
    val activeStampLabel: String = BuiltInPixelStamp.PLUS_3X3.label,
    val exportFormat: EngineExportFormat = EngineExportFormat.SPRITEFORGE_JSON,
    val exportScale: SpriteExportScale = SpriteExportScale.SCALE_1X,
    val includeHitFlashInZip: Boolean = false,
    val cursorHudLabel: String? = null,
    val preferences: StudioPreferences = StudioPreferences(),
    val compositeBitmap: Bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888),
    val frameThumbnails: List<Bitmap> = emptyList(),
    val onionPrevBitmap: Bitmap? = null,
    val onionNextBitmap: Bitmap? = null,
    val onionBackwardGhosts: List<OnionSkinGhost> = emptyList(),
    val onionForwardGhosts: List<OnionSkinGhost> = emptyList(),
    val tileModeEnabled: Boolean = false,
    val showCenterGuides: Boolean = false,
    val showBoundsOverlay: Boolean = true,
    val referenceBitmap: Bitmap? = null,
    val referenceOpacity: Float = 0.35f,
    val referenceVisible: Boolean = true,
    val referenceScale: Float = 1.0f,
    val referenceOffsetX: Float = 0f,
    val referenceOffsetY: Float = 0f,
    val activeSkinSwapPreset: BuiltInSkinSwap? = null,
    val pendingSheetBitmap: Bitmap? = null,
    val pendingSheetName: String = "ImportedSheet",
    val activeLoopTagId: String? = null,
    val pixelPerfectEnabled: Boolean = false,
    val valueCheckGrayscale: Boolean = false,
    val tightTrimPack: Boolean = false,
    val playbackShakePx: Int = 0,
    val statusBanner: String? = null
)

private enum class SelectDragMode {
    MARQUEE,
    MOVE_FLOATING,
    RESIZE_NW,
    RESIZE_NE,
    RESIZE_SW,
    RESIZE_SE
}

class Editor2DViewModel(app: Application) : AndroidViewModel(app) {
    private val _uiState = MutableStateFlow(Editor2DUiState())
    val uiState: StateFlow<Editor2DUiState> = _uiState.asStateFlow()

    private val history = CommandHistory(60)
    private var strokeStartX = 0
    private var strokeStartY = 0
    private var shapeEndX = 0
    private var shapeEndY = 0
    private var moveOriginSnapshot: IntArray? = null
    private var clipboard: PixelClipboard? = null
    private var customStamp: PixelClipboard? = null
    private var activeBuiltInStamp: BuiltInPixelStamp? = BuiltInPixelStamp.PLUS_3X3
    private var lastStampX = Int.MIN_VALUE
    private var lastStampY = Int.MIN_VALUE
    private var floatingCutout: PixelClipboard? = null
    private var floatingBaseCutout: PixelClipboard? = null
    private var floatingRotationDeg: Float = 0f
    private var floatingUndoBaseline: IntArray? = null
    private var floatingStartRect: PixelSelectionRect? = null
    private var selectDragMode = SelectDragMode.MARQUEE
    private val activeStrokeDeltas = LinkedHashMap<Int, PixelDelta>()
    private val rawStrokePath = ArrayList<Pair<Int, Int>>()
    private var activeStrokeOverrideTool: CanvasTool? = null
    private var activeStrokeBrushOverride: Int? = null
    private var playbackJob: Job? = null
    private var autoSaveJob: Job? = null
    private var lastOpen2DRevision = 0L
    private var lastBakedTo2DRevision = 0L

    init {
        viewModelScope.launch {
            val prefs = StudioPreferencesStore.load(getApplication())
            val pendingOpen = StudioBridge.open2DCommand.value
            val pendingBaked = StudioBridge.bakedTo2DSeed.value

            when {
                pendingOpen != null && pendingOpen.revision > lastOpen2DRevision -> {
                    lastOpen2DRevision = pendingOpen.revision
                    _uiState.update {
                        it.copy(
                            brushSize = prefs.defaultBrushSize,
                            showGrid = prefs.showGridByDefault,
                            preferences = prefs
                        )
                    }
                    when {
                        pendingOpen.projectId != null -> openSavedProject(pendingOpen.projectId)
                        pendingOpen.createNewName != null -> createNewProject(pendingOpen.createNewName, pendingOpen.width, pendingOpen.height)
                    }
                }
                pendingBaked != null && pendingBaked.revision > lastBakedTo2DRevision -> {
                    lastBakedTo2DRevision = pendingBaked.revision
                    _uiState.update {
                        it.copy(
                            brushSize = prefs.defaultBrushSize,
                            showGrid = prefs.showGridByDefault,
                            preferences = prefs
                        )
                    }
                    importBakedFromBakerSeed(pendingBaked)
                }
                else -> {
                    val loaded = ProjectStorage.loadOrCreateDefault(getApplication())
                    val projects = ProjectStorage.listSavedProjects(getApplication())
                    history.clear()
                    _uiState.update {
                        it.copy(
                            project = loaded,
                            savedProjects = projects,
                            activeFrameIndex = 0,
                            activeLayerIndex = 0,
                            brushSize = prefs.defaultBrushSize,
                            showGrid = prefs.showGridByDefault,
                            preferences = prefs
                        )
                    }
                    StudioBridge.updateSharedPalette(loaded.palette)
                    refreshBitmaps()
                }
            }

            launch {
                StudioPreferencesStore.preferences.collect { collectedPrefs ->
                    _uiState.update { it.copy(preferences = collectedPrefs) }
                }
            }
            launch {
                StudioBridge.open2DCommand.collect { cmd ->
                    if (cmd != null && cmd.revision > lastOpen2DRevision) {
                        lastOpen2DRevision = cmd.revision
                        when {
                            cmd.projectId != null -> openSavedProject(cmd.projectId)
                            cmd.createNewName != null -> createNewProject(cmd.createNewName, cmd.width, cmd.height)
                        }
                    }
                }
            }
            launch {
                StudioBridge.bakedTo2DSeed.collect { seed ->
                    if (seed != null && seed.revision > lastBakedTo2DRevision) {
                        lastBakedTo2DRevision = seed.revision
                        importBakedFromBakerSeed(seed)
                    }
                }
            }
        }
    }

    fun updatePreferences(transform: (StudioPreferences) -> StudioPreferences) {
        viewModelScope.launch {
            val updated = StudioPreferencesStore.update(getApplication(), transform)
            _uiState.update {
                it.copy(
                    preferences = updated,
                    showGrid = updated.showGridByDefault
                )
            }
        }
    }

    fun selectTool(tool: CanvasTool) {
        if (tool != CanvasTool.SELECT) {
            commitFloatingSelection()
        }
        _uiState.update {
            it.copy(
                activeTool = tool,
                previewIndices = emptyList(),
                cursorHudLabel = null
            )
        }
    }

    fun clearSelection() {
        commitFloatingSelection()
        _uiState.update {
            it.copy(
                selectionRect = null,
                floatingSelectionBitmap = null,
                isFloatingSelection = false,
                cursorHudLabel = null
            )
        }
    }

    fun copySelection() {
        commitFloatingSelection()
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(st.activeLayerIndex) ?: return
        val rect = st.selectionRect ?: PixelSelectionRect(0, 0, st.project.width, st.project.height)
        clipboard = PixelRasterizer.copyRegion(layer.pixels, st.project.width, rect)
        _uiState.update {
            it.copy(
                hasClipboard = true,
                statusBanner = "Copied ${rect.width}×${rect.height} region"
            )
        }
    }

    fun cutSelection() {
        commitFloatingSelection()
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(st.activeLayerIndex) ?: return
        val rect = st.selectionRect ?: PixelSelectionRect(0, 0, st.project.width, st.project.height)
        clipboard = PixelRasterizer.copyRegion(layer.pixels, st.project.width, rect)
        val deltas = PixelRasterizer.clearRegion(layer.pixels, st.project.width, rect)
        if (deltas.isNotEmpty()) {
            history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
            refreshBitmaps()
            scheduleAutoSave()
        }
        _uiState.update {
            it.copy(
                hasClipboard = true,
                statusBanner = "Cut ${rect.width}×${rect.height} region"
            )
        }
    }

    fun clearActiveFrame() {
        commitFloatingSelection()
        val st = _uiState.value
        val frame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        val layer = frame.layers.getOrNull(st.activeLayerIndex) ?: return
        val rect = PixelSelectionRect(0, 0, st.project.width, st.project.height)
        val deltas = PixelRasterizer.clearRegion(layer.pixels, st.project.width, rect)
        if (deltas.isNotEmpty()) {
            history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
            refreshBitmaps()
            scheduleAutoSave()
            _uiState.update { it.copy(selectionRect = null, statusBanner = "Cleared layer (Undo available)") }
        } else {
            _uiState.update { it.copy(statusBanner = "Layer is already empty") }
        }
    }

    fun clearAllWork() {
        playbackJob?.cancel()
        val st = _uiState.value
        val fresh = ProjectStorage.createBlankProject(
            name = st.project.name,
            width = st.project.width,
            height = st.project.height
        ).copy(
            id = st.project.id,
            palette = st.project.palette,
            tags = st.project.tags
        )
        history.clear()
        _uiState.update {
            it.copy(
                project = fresh,
                activeFrameIndex = 0,
                activeLayerIndex = 0,
                selectionRect = null,
                isPlaying = false,
                resetZoomToken = it.resetZoomToken + 1,
                statusBanner = "Cleared all work"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun pasteClipboard() {
        commitFloatingSelection()
        val clip = clipboard ?: return
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(st.activeLayerIndex) ?: return
        val destX = st.selectionRect?.x ?: 0
        val destY = st.selectionRect?.y ?: 0
        val baseline = layer.pixels.copyOf()
        floatingCutout = clip
        floatingBaseCutout = clip
        floatingRotationDeg = 0f
        floatingUndoBaseline = baseline
        val rect = PixelSelectionRect(
            x = destX.coerceIn(0, (st.project.width - 1).coerceAtLeast(0)),
            y = destY.coerceIn(0, (st.project.height - 1).coerceAtLeast(0)),
            width = clip.width.coerceAtMost(st.project.width),
            height = clip.height.coerceAtMost(st.project.height)
        )
        _uiState.update {
            it.copy(
                activeTool = CanvasTool.SELECT,
                selectionRect = rect,
                floatingSelectionBitmap = createFloatingBitmap(clip),
                isFloatingSelection = true,
                statusBanner = "Pasted ${clip.width}×${clip.height} — drag to position or tap Commit"
            )
        }
    }

    fun saveSelectionAsStamp() {
        commitFloatingSelection()
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(st.activeLayerIndex) ?: return
        val rect = st.selectionRect ?: PixelSelectionRect(0, 0, st.project.width, st.project.height)
        val cutout = PixelRasterizer.copyRegion(layer.pixels, st.project.width, rect)
        val hasOpaque = cutout.pixels.any { ((it ushr 24) and 0xFF) >= 16 }
        if (!hasOpaque) {
            _uiState.update { it.copy(statusBanner = "Select or draw opaque pixels first to save stamp") }
            return
        }
        customStamp = cutout
        activeBuiltInStamp = null
        _uiState.update {
            it.copy(
                hasCustomStamp = true,
                activeStampLabel = "Custom ${cutout.width}×${cutout.height}",
                activeTool = CanvasTool.STAMP,
                statusBanner = "Saved ${cutout.width}×${cutout.height} stamp — tap canvas to stamp"
            )
        }
    }

    fun selectBuiltInStamp(preset: BuiltInPixelStamp) {
        activeBuiltInStamp = preset
        _uiState.update {
            it.copy(
                activeStampLabel = preset.label,
                activeTool = CanvasTool.STAMP,
                statusBanner = "Stamp preset: ${preset.label}"
            )
        }
    }

    fun activateCustomStamp() {
        val stamp = customStamp ?: return
        activeBuiltInStamp = null
        _uiState.update {
            it.copy(
                activeStampLabel = "Custom ${stamp.width}×${stamp.height}",
                activeTool = CanvasTool.STAMP
            )
        }
    }

    fun flipStampHorizontal() {
        val st = _uiState.value
        val src = customStamp ?: activeBuiltInStamp?.toClipboard(st.activeColor) ?: return
        val flipped = IntArray(src.pixels.size)
        for (y in 0 until src.height) {
            for (x in 0 until src.width) {
                flipped[y * src.width + (src.width - 1 - x)] = src.pixels[y * src.width + x]
            }
        }
        val nextStamp = PixelClipboard(src.width, src.height, flipped)
        customStamp = nextStamp
        activeBuiltInStamp = null
        _uiState.update {
            it.copy(
                hasCustomStamp = true,
                activeStampLabel = "Custom ${nextStamp.width}×${nextStamp.height}",
                activeTool = CanvasTool.STAMP,
                statusBanner = "Flipped stamp horizontally"
            )
        }
    }

    fun commitFloatingSelection() {
        val clip = floatingCutout ?: return
        val baseline = floatingUndoBaseline
        val st = _uiState.value
        val rect = st.selectionRect
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(st.activeLayerIndex)
        if (layer != null && rect != null) {
            PixelRasterizer.pasteClipboard(
                pixels = layer.pixels,
                canvasWidth = st.project.width,
                canvasHeight = st.project.height,
                destX = rect.x,
                destY = rect.y,
                clipboard = clip
            )
            if (baseline != null) {
                val deltas = ArrayList<PixelDelta>()
                for (i in layer.pixels.indices) {
                    if (baseline[i] != layer.pixels[i]) {
                        deltas.add(PixelDelta(i, baseline[i], layer.pixels[i]))
                    }
                }
                if (deltas.isNotEmpty()) {
                    history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
                }
            }
            refreshBitmaps()
            scheduleAutoSave()
        }
        floatingCutout = null
        floatingBaseCutout = null
        floatingRotationDeg = 0f
        floatingUndoBaseline = null
        floatingStartRect = null
        _uiState.update {
            it.copy(
                floatingSelectionBitmap = null,
                isFloatingSelection = false,
                cursorHudLabel = null
            )
        }
    }

    fun applyPixelOutline(useActiveColor: Boolean = false) {
        commitFloatingSelection()
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(st.activeLayerIndex) ?: return
        val outlineArgb = if (useActiveColor) st.activeColor else 0xFF000000.toInt()
        val deltas = PixelRasterizer.generatePixelOutline(
            pixels = layer.pixels,
            width = st.project.width,
            height = st.project.height,
            outlineColor = outlineArgb,
            region = st.selectionRect
        )
        if (deltas.isNotEmpty()) {
            history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
            refreshBitmaps()
            scheduleAutoSave()
            _uiState.update { it.copy(statusBanner = "Added 1px pixel-art outline (${deltas.size} px)") }
        } else {
            _uiState.update { it.copy(statusBanner = "Draw opaque pixels first to outline") }
        }
    }

    fun applyChromaticOutline() {
        commitFloatingSelection()
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(st.activeLayerIndex) ?: return
        val deltas = PixelRasterizer.generateChromaticOutline(
            pixels = layer.pixels,
            width = st.project.width,
            height = st.project.height,
            region = st.selectionRect
        )
        if (deltas.isNotEmpty()) {
            history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
            refreshBitmaps()
            scheduleAutoSave()
            _uiState.update { it.copy(statusBanner = "Added chromatic hue-shifted outline (${deltas.size} px)") }
        } else {
            _uiState.update { it.copy(statusBanner = "Draw opaque pixels first to outline") }
        }
    }

    fun applyDropShadow(dx: Int = 1, dy: Int = 1) {
        commitFloatingSelection()
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(st.activeLayerIndex) ?: return
        val deltas = PixelRasterizer.generateDropShadow(
            pixels = layer.pixels,
            width = st.project.width,
            height = st.project.height,
            dx = dx,
            dy = dy,
            region = st.selectionRect
        )
        if (deltas.isNotEmpty()) {
            history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
            refreshBitmaps()
            scheduleAutoSave()
            _uiState.update { it.copy(statusBanner = "Added pixel drop shadow (${deltas.size} px)") }
        } else {
            _uiState.update { it.copy(statusBanner = "No empty space available for drop shadow") }
        }
    }

    fun cleanupJaggies() {
        commitFloatingSelection()
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(st.activeLayerIndex) ?: return
        val deltas = PixelRasterizer.cleanupPixelJaggies(
            pixels = layer.pixels,
            width = st.project.width,
            height = st.project.height,
            region = st.selectionRect
        )
        if (deltas.isNotEmpty()) {
            history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
            refreshBitmaps()
            scheduleAutoSave()
            _uiState.update { it.copy(statusBanner = "Cleaned ${deltas.size} orphan / L-jaggie pixels") }
        } else {
            _uiState.update { it.copy(statusBanner = "Linework already clean — zero orphans or jaggies found") }
        }
    }

    fun hueShiftActiveLayer(deltaDegrees: Float) {
        commitFloatingSelection()
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(st.activeLayerIndex) ?: return
        val deltas = PixelRasterizer.hueShiftRegion(
            pixels = layer.pixels,
            width = st.project.width,
            deltaDegrees = deltaDegrees,
            region = st.selectionRect
        )
        if (deltas.isNotEmpty()) {
            history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
            refreshBitmaps()
            scheduleAutoSave()
            val dir = if (deltaDegrees >= 0f) "+${deltaDegrees.toInt()}" else "${deltaDegrees.toInt()}"
            _uiState.update { it.copy(statusBanner = "Shifted hue ${dir}° across ${deltas.size} px") }
        }
    }

    fun remapLayerToPalette() {
        commitFloatingSelection()
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(st.activeLayerIndex) ?: return
        val deltas = PixelRasterizer.remapToPalette(
            pixels = layer.pixels,
            width = st.project.width,
            height = st.project.height,
            palette = st.project.palette,
            region = st.selectionRect,
            ditherPattern = layer.bayerPattern,
            ditherSpread = layer.bayerSpread
        )
        if (deltas.isNotEmpty()) {
            history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
            refreshBitmaps()
            scheduleAutoSave()
            _uiState.update { it.copy(statusBanner = "Snapped ${deltas.size} px to active palette") }
        } else {
            _uiState.update { it.copy(statusBanner = "Pixels already match active palette") }
        }
    }

    fun applyAutoShade(
        lightAngle: AutoShadeLightAngle = AutoShadeLightAngle.TOP_LEFT,
        intensity: Float = 0.65f,
        addRimHighlight: Boolean = true,
        ditherTransition: Boolean = true,
        lockToPalette: Boolean = true
    ) {
        commitFloatingSelection()
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(st.activeLayerIndex) ?: return
        val deltas = AutoShadeEngine.generateAutoShadeDeltas(
            pixels = layer.pixels,
            width = st.project.width,
            height = st.project.height,
            lightAngle = lightAngle,
            intensity = intensity,
            addRimHighlight = addRimHighlight,
            ditherTransition = ditherTransition,
            palette = st.project.palette,
            lockToPalette = lockToPalette,
            region = st.selectionRect
        )
        if (deltas.isNotEmpty()) {
            for (d in deltas) {
                layer.pixels[d.index] = d.newColor
            }
            history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
            refreshBitmaps()
            scheduleAutoSave()
            _uiState.update {
                it.copy(statusBanner = "Auto-Shaded ${deltas.size} px (${lightAngle.label})")
            }
        } else {
            _uiState.update { it.copy(statusBanner = "Paint opaque sprite pixels first to auto-shade") }
        }
    }

    fun forgeSpriteFromPrompt(
        prompt: String,
        variationSeed: Int = 0,
        replaceLayer: Boolean = false,
        autoShade: Boolean = false,
        addOutline: Boolean = false
    ) {
        commitFloatingSelection()
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(st.activeLayerIndex) ?: return
        val w = st.project.width
        val h = st.project.height
        val forged = OfflinePromptForgeEngine.forgeFromPrompt(prompt, variationSeed)
        var spritePixels = OfflinePromptForgeEngine.projectVoxelsTo2DSprite(forged, w, h)
        val mergedPalette = (forged.palette + st.project.palette).distinct().take(48)

        if (autoShade) {
            val shadeDeltas = AutoShadeEngine.generateAutoShadeDeltas(
                pixels = spritePixels,
                width = w,
                height = h,
                lightAngle = AutoShadeLightAngle.TOP_LEFT,
                intensity = 0.6f,
                addRimHighlight = true,
                ditherTransition = true,
                palette = mergedPalette,
                lockToPalette = false
            )
            for (sd in shadeDeltas) {
                spritePixels[sd.index] = sd.newColor
            }
        }
        if (addOutline) {
            val outlineDeltas = PixelRasterizer.generateChromaticOutline(
                pixels = spritePixels,
                width = w,
                height = h
            )
            for (od in outlineDeltas) {
                spritePixels[od.index] = od.newColor
            }
        }

        val deltas = ArrayList<PixelDelta>(w * h / 2)
        for (i in layer.pixels.indices) {
            val incoming = spritePixels[i]
            val target = if (replaceLayer) incoming else if (((incoming ushr 24) and 0xFF) >= 16) incoming else layer.pixels[i]
            if (layer.pixels[i] != target) {
                deltas.add(PixelDelta(i, layer.pixels[i], target))
                layer.pixels[i] = target
            }
        }
        if (deltas.isNotEmpty()) {
            history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
        }
        StudioBridge.updateSharedPalette(mergedPalette)
        _uiState.update { cur ->
            cur.copy(
                project = cur.project.copy(palette = mergedPalette),
                activeColor = forged.palette.firstOrNull() ?: cur.activeColor,
                statusBanner = "Built 2D ${forged.title} (${deltas.size} px)"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun convertPhotoUriToPixelLayer(
        uri: Uri,
        config: PhotoToPixelConfig,
        replaceLayer: Boolean = true,
        targetSize: Int? = null
    ) {
        commitFloatingSelection()
        val st0 = _uiState.value
        val targetFrameIdx = st0.activeFrameIndex
        val targetLayerIdx = st0.activeLayerIndex
        val targetW = (targetSize ?: st0.project.width).coerceIn(16, 128)
        val targetH = (targetSize ?: st0.project.height).coerceIn(16, 128)
        val resolvedConfig = config.copy(targetWidth = targetW, targetHeight = targetH)

        val prefs = st0.preferences

        viewModelScope.launch {
            _uiState.update { it.copy(statusBanner = "Processing photo (${prefs.visionMode.label})...") }
            runCatching {
                VisionSpritePipeline.processUriTo2DSprite(
                    context = getApplication(),
                    uri = uri,
                    activePalette = _uiState.value.project.palette,
                    config = resolvedConfig,
                    prefs = prefs
                )
            }.onSuccess { outcome ->
                val result = outcome.result
                val st = _uiState.value
                val needsResize = st.project.width != result.width || st.project.height != result.height
                val baseFrames = if (needsResize) {
                    history.clear()
                    st.project.frames.map { frame ->
                        frame.copy(
                            layers = frame.layers.map { l ->
                                l.copy(
                                    pixels = PixelRasterizer.resizePixels(
                                        sourcePixels = l.pixels,
                                        oldW = st.project.width,
                                        oldH = st.project.height,
                                        newW = result.width,
                                        newH = result.height,
                                        anchor = CanvasAnchor.CENTER
                                    )
                                )
                            }
                        )
                    }
                } else {
                    st.project.frames
                }

                val layer = baseFrames.getOrNull(targetFrameIdx)?.layers?.getOrNull(targetLayerIdx)
                    ?: return@onSuccess
                if (layer.pixels.size != result.pixels.size) return@onSuccess

                val deltas = ArrayList<PixelDelta>(result.pixels.size / 2)
                for (i in layer.pixels.indices) {
                    val incoming = result.pixels[i]
                    val target = if (replaceLayer) incoming else if (((incoming ushr 24) and 0xFF) >= 16) incoming else layer.pixels[i]
                    if (layer.pixels[i] != target) {
                        deltas.add(PixelDelta(i, layer.pixels[i], target))
                        layer.pixels[i] = target
                    }
                }
                if (deltas.isNotEmpty()) {
                    history.push(PixelStrokeCommand(targetFrameIdx, targetLayerIdx, deltas))
                }
                val nextPalette = if (!resolvedConfig.lockToActivePalette && result.extractedPalette.isNotEmpty()) {
                    (result.extractedPalette + st.project.palette).distinct().take(48).also {
                        StudioBridge.updateSharedPalette(it)
                    }
                } else {
                    st.project.palette
                }
                _uiState.update { cur ->
                    cur.copy(
                        project = cur.project.copy(
                            width = result.width,
                            height = result.height,
                            frames = baseFrames,
                            palette = nextPalette
                        ),
                        selectionRect = if (needsResize) null else cur.selectionRect,
                        resetZoomToken = if (needsResize) cur.resetZoomToken + 1 else cur.resetZoomToken,
                        statusBanner = "${outcome.engineLabel}: ${result.width}×${result.height} sprite (${deltas.size} px)"
                    )
                }
                refreshBitmaps()
                scheduleAutoSave()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(statusBanner = err.message ?: "Could not convert image to pixel art")
                }
            }
        }
    }

    fun flipSelectionHorizontal() = applyTransformOp(horizontal = true, isFlip = true)

    fun flipSelectionVertical() = applyTransformOp(horizontal = false, isFlip = true)

    fun rotateSelection90Cw() = applyTransformOp(horizontal = true, isFlip = false)

    fun rotateSelectionRotSprite(angleDegrees: Float) {
        if (angleDegrees == 0f) return
        val st = _uiState.value
        val frame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        val layer = frame.layers.getOrNull(st.activeLayerIndex) ?: return
        val w = st.project.width
        val h = st.project.height

        if (floatingCutout == null) {
            val contentRect = st.selectionRect ?: findLayerOpaqueBounds(layer.pixels, w, h)
            if (contentRect == null) {
                _uiState.update { it.copy(statusBanner = "Draw or select opaque pixels first to rotate") }
                return
            }
            floatingUndoBaseline = layer.pixels.copyOf()
            val cut = PixelRasterizer.copyRegion(layer.pixels, w, contentRect)
            floatingCutout = cut
            floatingBaseCutout = cut
            floatingRotationDeg = 0f
            floatingStartRect = contentRect
            PixelRasterizer.clearRegion(layer.pixels, w, contentRect)
            refreshBitmaps()
        }

        val base = floatingBaseCutout ?: floatingCutout ?: return
        val oldRect = st.selectionRect ?: floatingStartRect ?: PixelSelectionRect(0, 0, base.width, base.height)
        floatingRotationDeg = ((floatingRotationDeg + angleDegrees) % 360f + 360f) % 360f
        val rotated = PixelRasterizer.rotSpriteRotate(base, floatingRotationDeg)
        floatingCutout = rotated

        val centerX = oldRect.x + oldRect.width / 2
        val centerY = oldRect.y + oldRect.height / 2
        val nextW = rotated.width.coerceIn(1, w)
        val nextH = rotated.height.coerceIn(1, h)
        val nextX = (centerX - rotated.width / 2).coerceIn(0, (w - nextW).coerceAtLeast(0))
        val nextY = (centerY - rotated.height / 2).coerceIn(0, (h - nextH).coerceAtLeast(0))
        val nextRect = PixelSelectionRect(nextX, nextY, nextW, nextH)
        floatingStartRect = nextRect

        _uiState.update {
            it.copy(
                activeTool = CanvasTool.SELECT,
                selectionRect = nextRect,
                floatingSelectionBitmap = createFloatingBitmap(rotated),
                isFloatingSelection = true,
                cursorHudLabel = "Rot ${floatingRotationDeg.toInt()}° (${rotated.width}×${rotated.height})",
                statusBanner = "RotSprite rotated ${floatingRotationDeg.toInt()}° — drag or Commit"
            )
        }
    }

    private fun findLayerOpaqueBounds(pixels: IntArray, width: Int, height: Int): PixelSelectionRect? {
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if (((pixels.getOrNull(row + x) ?: 0) ushr 24) and 0xFF >= 16) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return null
        return PixelSelectionRect(minX, minY, maxX - minX + 1, maxY - minY + 1)
    }

    fun generateProceduralMotion(preset: ProceduralMotionPreset, appendFrames: Boolean = true) {
        commitFloatingSelection()
        val st = _uiState.value
        val sourceFrame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        if (PixelRasterizer.findContentBounds(listOf(sourceFrame), st.project.width, st.project.height) == null) {
            _uiState.update { it.copy(statusBanner = "Draw a sprite or use Prompt → Sprite first") }
            return
        }
        val generated = ProceduralVfxGenerator.generateMotionFramesFromSource(
            sourceFrame = sourceFrame,
            width = st.project.width,
            height = st.project.height,
            preset = preset
        )
        if (generated.isEmpty()) return
        applyGeneratedFrames(generated, preset.tagName, appendFrames, "Generated ${generated.size} ${preset.label} frames")
    }

    fun generateProceduralVfx(preset: ProceduralVfxPreset, appendFrames: Boolean = true) {
        commitFloatingSelection()
        val st = _uiState.value
        val generated = ProceduralVfxGenerator.generateVfxFrames(
            width = st.project.width,
            height = st.project.height,
            preset = preset
        )
        if (generated.isEmpty()) return
        applyGeneratedFrames(generated, preset.tagName, appendFrames, "Generated ${generated.size} ${preset.label} VFX frames")
    }

    fun generateTweenToNextFrame(steps: Int = 2) {
        commitFloatingSelection()
        val st = _uiState.value
        val frames = st.project.frames
        if (frames.size < 2) {
            _uiState.update { it.copy(statusBanner = "Need at least 2 frames to tween") }
            return
        }
        val frameA = frames.getOrNull(st.activeFrameIndex) ?: return
        val nextIdx = (st.activeFrameIndex + 1) % frames.size
        val frameB = frames[nextIdx]
        val tweens = ProceduralVfxGenerator.generateInBetweenFrames(
            frameA = frameA,
            frameB = frameB,
            width = st.project.width,
            height = st.project.height,
            steps = steps
        )
        val insertPos = st.activeFrameIndex + 1
        val nextFrames = frames.toMutableList().apply { addAll(insertPos, tweens) }
        history.clear()
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = nextFrames),
                activeFrameIndex = insertPos,
                activeLayerIndex = 0,
                selectionRect = null,
                statusBanner = "Inserted ${tweens.size} in-between frames after F${st.activeFrameIndex + 1}"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun generateSmearFrame(dir: SmearDirection) {
        commitFloatingSelection()
        val st = _uiState.value
        val sourceFrame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        if (PixelRasterizer.findContentBounds(listOf(sourceFrame), st.project.width, st.project.height) == null) {
            _uiState.update { it.copy(statusBanner = "Draw a sprite or use Prompt → Sprite first") }
            return
        }
        val smearFrame = ProceduralVfxGenerator.generateSmearFrameFromSource(
            sourceFrame = sourceFrame,
            width = st.project.width,
            height = st.project.height,
            dir = dir
        )
        val insertPos = st.activeFrameIndex + 1
        val nextFrames = st.project.frames.toMutableList().apply { add(insertPos, smearFrame) }
        history.clear()
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = nextFrames),
                activeFrameIndex = insertPos,
                activeLayerIndex = 0,
                selectionRect = null,
                statusBanner = "Added ${dir.label} smear frame at F${insertPos + 1}"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun choreographFingerPath(
        rawPathNormalized: List<Pair<Float, Float>>,
        frameCount: Int = 6,
        squashStretch: Boolean = true,
        addSmearTrail: Boolean = true,
        autoAttachSfx: Boolean = true,
        appendFrames: Boolean = true
    ) {
        commitFloatingSelection()
        val st = _uiState.value
        val sourceFrame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        val generated = FingerPathChoreographer.choreographFromPath(
            sourceFrame = sourceFrame,
            width = st.project.width,
            height = st.project.height,
            rawPathNormalized = rawPathNormalized,
            frameCount = frameCount,
            squashStretch = squashStretch,
            addSmearTrail = addSmearTrail,
            autoAttachSfx = autoAttachSfx
        )
        if (generated.isEmpty()) {
            _uiState.update { it.copy(statusBanner = "Draw a longer finger path first") }
            return
        }
        applyGeneratedFrames(
            generated = generated,
            tagName = "Puppet",
            appendFrames = appendFrames,
            banner = "Puppet Choreographer created ${generated.size} keyframes!"
        )
    }

    fun generateShatterAnimation(style: ShatterStyle, appendFrames: Boolean = true) {
        commitFloatingSelection()
        val st = _uiState.value
        val sourceFrame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        val generated = DestructibleShatterEngine.generateShatterFrames(
            sourceFrame = sourceFrame,
            width = st.project.width,
            height = st.project.height,
            style = style
        )
        if (generated.isEmpty()) {
            _uiState.update { it.copy(statusBanner = "Paint pixels first before shattering") }
            return
        }
        applyGeneratedFrames(
            generated = generated,
            tagName = style.tag,
            appendFrames = appendFrames,
            banner = "${style.label}: ${generated.size} physics break frames ready!"
        )
    }

    fun applySwapGearVariant(
        gene: FactionColorGene,
        head: GearHeadPreset,
        weapon: GearWeaponPreset,
        appendFrames: Boolean = true
    ) {
        commitFloatingSelection()
        val st = _uiState.value
        val sourceFrame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        if (PixelRasterizer.findContentBounds(listOf(sourceFrame), st.project.width, st.project.height) == null) {
            _uiState.update { it.copy(statusBanner = "Spawn or draw a base character sprite first") }
            return
        }
        val variant = SwapGearGeneticsEngine.generateSingleVariant(
            sourceFrame = sourceFrame,
            width = st.project.width,
            height = st.project.height,
            gene = gene,
            head = head,
            weapon = weapon
        )
        applyGeneratedFrames(
            generated = listOf(variant),
            tagName = "Gear",
            appendFrames = appendFrames,
            banner = "Spawned ${gene.label} (${head.label} + ${weapon.label}) variant"
        )
    }

    fun generateSwapGearSquad(appendFrames: Boolean = true) {
        commitFloatingSelection()
        val st = _uiState.value
        val sourceFrame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        if (PixelRasterizer.findContentBounds(listOf(sourceFrame), st.project.width, st.project.height) == null) {
            _uiState.update { it.copy(statusBanner = "Spawn or draw a base character sprite first") }
            return
        }
        val squad = SwapGearGeneticsEngine.generateSquadBatch(
            sourceFrame = sourceFrame,
            width = st.project.width,
            height = st.project.height
        )
        applyGeneratedFrames(
            generated = squad,
            tagName = "Squad",
            appendFrames = appendFrames,
            banner = "Swap-Gear Genetics spawned ${squad.size} faction variants!"
        )
    }

    private fun applyGeneratedFrames(
        generated: List<SpriteFrame>,
        tagName: String,
        appendFrames: Boolean,
        banner: String
    ) {
        val st = _uiState.value
        val baseFrames = if (appendFrames) st.project.frames else emptyList()
        val startIdx = baseFrames.size
        val nextFrames = baseFrames + generated
        val endIdx = nextFrames.lastIndex
        val autoTag = FrameTag(
            id = UUID.randomUUID().toString(),
            name = tagName,
            fromFrame = startIdx,
            toFrame = endIdx,
            colorHex = 0xFF34D399L
        )
        val nextTags = st.project.frameTags.filterNot { it.name.equals(tagName, ignoreCase = true) } + autoTag
        history.clear()
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = nextFrames, frameTags = nextTags),
                activeFrameIndex = startIdx,
                activeLayerIndex = 0,
                activeLoopTagId = autoTag.id,
                selectionRect = null,
                statusBanner = banner
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    private fun applyTransformOp(horizontal: Boolean, isFlip: Boolean) {
        commitFloatingSelection()
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(st.activeLayerIndex) ?: return
        val rect = st.selectionRect ?: PixelSelectionRect(0, 0, st.project.width, st.project.height)
        val deltas = if (isFlip) {
            PixelRasterizer.flipRegion(layer.pixels, st.project.width, rect, horizontal)
        } else {
            PixelRasterizer.rotateRegion90Cw(layer.pixels, st.project.width, st.project.height, rect)
        }
        if (deltas.isNotEmpty()) {
            history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
            refreshBitmaps()
            scheduleAutoSave()
        }
    }

    fun toggleShapeFilled() {
        _uiState.update { it.copy(shapeFilled = !it.shapeFilled) }
    }

    fun toggleShadeDirection() {
        _uiState.update { st ->
            val next = if (st.shadeDirection == ShadeDirection.DARKEN) ShadeDirection.LIGHTEN else ShadeDirection.DARKEN
            st.copy(shadeDirection = next, statusBanner = "Shading Pen: ${next.label}")
        }
    }

    fun resizeCanvas(newWidth: Int, newHeight: Int, anchor: CanvasAnchor) {
        commitFloatingSelection()
        val st = _uiState.value
        val w = newWidth.coerceIn(4, 128)
        val h = newHeight.coerceIn(4, 128)
        if (w == st.project.width && h == st.project.height) {
            _uiState.update { it.copy(statusBanner = "Canvas is already ${w}x$h") }
            return
        }
        val updatedFrames = st.project.frames.map { frame ->
            frame.copy(
                layers = frame.layers.map { layer ->
                    layer.copy(
                        pixels = PixelRasterizer.resizePixels(
                            sourcePixels = layer.pixels,
                            oldW = st.project.width,
                            oldH = st.project.height,
                            newW = w,
                            newH = h,
                            anchor = anchor
                        )
                    )
                }
            )
        }
        history.clear()
        _uiState.update {
            it.copy(
                project = st.project.copy(width = w, height = h, frames = updatedFrames),
                selectionRect = null,
                resetZoomToken = it.resetZoomToken + 1,
                statusBanner = "Resized canvas to ${w}x$h (${anchor.label})"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun trimTransparentBounds() {
        commitFloatingSelection()
        val st = _uiState.value
        val bounds = PixelRasterizer.findContentBounds(st.project.frames, st.project.width, st.project.height)
        if (bounds == null) {
            _uiState.update { it.copy(statusBanner = "Draw pixels first before trimming canvas") }
            return
        }
        if (bounds.x == 0 && bounds.y == 0 && bounds.width == st.project.width && bounds.height == st.project.height) {
            _uiState.update { it.copy(statusBanner = "Canvas already tightly trimmed (${bounds.width}x${bounds.height})") }
            return
        }
        val updatedFrames = st.project.frames.map { frame ->
            frame.copy(
                layers = frame.layers.map { layer ->
                    layer.copy(
                        pixels = PixelRasterizer.cropPixels(
                            sourcePixels = layer.pixels,
                            oldW = st.project.width,
                            rect = bounds
                        )
                    )
                }
            )
        }
        history.clear()
        _uiState.update {
            it.copy(
                project = st.project.copy(width = bounds.width, height = bounds.height, frames = updatedFrames),
                selectionRect = null,
                resetZoomToken = it.resetZoomToken + 1,
                statusBanner = "Trimmed canvas to ${bounds.width}x${bounds.height}"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun setFrameCustomDuration(frameIndex: Int, durationMs: Int?) {
        val st = _uiState.value
        if (frameIndex !in st.project.frames.indices) return
        val clamped = durationMs?.coerceIn(40, 800)
        val updatedFrames = st.project.frames.mapIndexed { idx, f ->
            if (idx == frameIndex) f.copy(customDurationMs = clamped) else f
        }
        _uiState.update { it.copy(project = st.project.copy(frames = updatedFrames)) }
        scheduleAutoSave()
    }

    fun cycleBrushSize() {
        _uiState.update { st ->
            val next = if (st.brushSize >= 3) 1 else st.brushSize + 1
            st.copy(brushSize = next, statusBanner = "Brush size: ${next}px")
        }
    }

    fun setBrushSize(size: Int) {
        val clamped = size.coerceIn(1, 6)
        _uiState.update { st -> st.copy(brushSize = clamped) }
    }

    fun requestResetZoom() {
        _uiState.update { it.copy(resetZoomToken = it.resetZoomToken + 1) }
    }

    fun cycleSymmetry() {
        val next = when (_uiState.value.symmetry) {
            SymmetryAxis.NONE -> SymmetryAxis.X
            SymmetryAxis.X -> SymmetryAxis.Y
            SymmetryAxis.Y -> SymmetryAxis.XY
            SymmetryAxis.XY -> SymmetryAxis.NONE
        }
        _uiState.update { it.copy(symmetry = next) }
    }

    fun setSymmetry(axis: SymmetryAxis) {
        _uiState.update { it.copy(symmetry = axis) }
    }

    fun cycleLoopMode() {
        val next = when (_uiState.value.project.loopMode) {
            PlaybackLoopMode.FORWARD -> PlaybackLoopMode.PING_PONG
            PlaybackLoopMode.PING_PONG -> PlaybackLoopMode.FORWARD
        }
        _uiState.update { it.copy(project = it.project.copy(loopMode = next)) }
        scheduleAutoSave()
    }

    fun toggleGrid() {
        _uiState.update { it.copy(showGrid = !it.showGrid) }
    }

    fun toggleTileMode() {
        _uiState.update { st ->
            val next = !st.tileModeEnabled
            st.copy(
                tileModeEnabled = next,
                statusBanner = if (next) "Tile Wrap 3×3 enabled — strokes, shapes & fill wrap" else "Tile Wrap 3×3 disabled"
            )
        }
    }

    fun toggleCenterGuides() {
        _uiState.update { st ->
            val next = !st.showCenterGuides
            st.copy(
                showCenterGuides = next,
                statusBanner = if (next) "Center Crosshair Guides On" else "Center Crosshair Guides Off"
            )
        }
    }

    fun toggleBoundsOverlay() {
        _uiState.update { st ->
            st.copy(showBoundsOverlay = !st.showBoundsOverlay)
        }
    }

    fun setFramePivot(px: Int, py: Int) {
        val st = _uiState.value
        val cx = px.coerceIn(0, st.project.width)
        val cy = py.coerceIn(0, st.project.height)
        val updatedFrames = st.project.frames.mapIndexed { idx, frame ->
            if (idx == st.activeFrameIndex) frame.copy(pivotX = cx, pivotY = cy) else frame
        }
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                showBoundsOverlay = true,
                statusBanner = "Frame F${st.activeFrameIndex + 1} pivot set to ($cx, $cy)"
            )
        }
        scheduleAutoSave()
    }

    fun clearFramePivot() {
        val st = _uiState.value
        val updatedFrames = st.project.frames.mapIndexed { idx, frame ->
            if (idx == st.activeFrameIndex) frame.copy(pivotX = null, pivotY = null) else frame
        }
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                statusBanner = "Cleared custom pivot on F${st.activeFrameIndex + 1}"
            )
        }
        scheduleAutoSave()
    }

    fun applyPivotToAllFrames() {
        val st = _uiState.value
        val active = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        val px = active.pivotX ?: (st.project.width / 2)
        val py = active.pivotY ?: st.project.height
        val updatedFrames = st.project.frames.map { f ->
            f.copy(pivotX = px, pivotY = py)
        }
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                showBoundsOverlay = true,
                statusBanner = "Applied pivot ($px, $py) to all ${updatedFrames.size} frames"
            )
        }
        scheduleAutoSave()
    }

    fun addFrameBox(
        kind: FrameBoxKind,
        name: String = kind.label,
        rect: PixelSelectionRect? = _uiState.value.selectionRect
    ) {
        val st = _uiState.value
        val w = st.project.width.coerceAtLeast(4)
        val h = st.project.height.coerceAtLeast(4)
        val boxRect = rect ?: PixelSelectionRect(
            x = (w / 4).coerceAtLeast(0),
            y = (h / 4).coerceAtLeast(0),
            width = (w / 2).coerceAtLeast(2),
            height = (h / 2).coerceAtLeast(2)
        )
        val newBox = FrameBox(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifBlank { kind.label },
            kind = kind,
            x = boxRect.x,
            y = boxRect.y,
            w = boxRect.width,
            h = boxRect.height
        )
        val updatedFrames = st.project.frames.mapIndexed { idx, f ->
            if (idx == st.activeFrameIndex) f.copy(boxes = f.boxes + newBox) else f
        }
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                showBoundsOverlay = true,
                statusBanner = "Added ${kind.label} '${newBox.name}' (${newBox.w}×${newBox.h})"
            )
        }
        scheduleAutoSave()
    }

    fun deleteFrameBox(boxId: String) {
        val st = _uiState.value
        val updatedFrames = st.project.frames.mapIndexed { idx, f ->
            if (idx == st.activeFrameIndex) f.copy(boxes = f.boxes.filterNot { it.id == boxId }) else f
        }
        _uiState.update { it.copy(project = st.project.copy(frames = updatedFrames)) }
        scheduleAutoSave()
    }

    fun addFrameSocket(name: String, x: Int, y: Int) {
        val st = _uiState.value
        val sx = x.coerceIn(0, (st.project.width - 1).coerceAtLeast(0))
        val sy = y.coerceIn(0, (st.project.height - 1).coerceAtLeast(0))
        val socket = SpritePoint(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifBlank { "socket_${(st.project.frames.getOrNull(st.activeFrameIndex)?.sockets?.size ?: 0) + 1}" },
            x = sx,
            y = sy
        )
        val updatedFrames = st.project.frames.mapIndexed { idx, f ->
            if (idx == st.activeFrameIndex) f.copy(sockets = f.sockets + socket) else f
        }
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                showBoundsOverlay = true,
                statusBanner = "Pinned socket '${socket.name}' at ($sx, $sy)"
            )
        }
        scheduleAutoSave()
    }

    fun deleteFrameSocket(socketId: String) {
        val st = _uiState.value
        val updatedFrames = st.project.frames.mapIndexed { idx, f ->
            if (idx == st.activeFrameIndex) f.copy(sockets = f.sockets.filterNot { it.id == socketId }) else f
        }
        _uiState.update { it.copy(project = st.project.copy(frames = updatedFrames)) }
        scheduleAutoSave()
    }

    fun copyRigMetadataToNextFrame() {
        val st = _uiState.value
        val cur = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        val nextIdx = st.activeFrameIndex + 1
        if (nextIdx >= st.project.frames.size) {
            _uiState.update { it.copy(statusBanner = "No next frame to copy hitboxes/pivot into") }
            return
        }
        val updatedFrames = st.project.frames.mapIndexed { idx, f ->
            if (idx == nextIdx) {
                f.copy(
                    pivotX = cur.pivotX,
                    pivotY = cur.pivotY,
                    boxes = cur.boxes.map { it.copy(id = UUID.randomUUID().toString()) },
                    sockets = cur.sockets.map { it.copy(id = UUID.randomUUID().toString()) }
                )
            } else f
        }
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                activeFrameIndex = nextIdx,
                activeLayerIndex = 0,
                statusBanner = "Copied pivot, hitboxes & sockets to F${nextIdx + 1}"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun loadReferenceImage(uri: Uri) {
        viewModelScope.launch {
            val decoded = withContext(Dispatchers.IO) {
                val resolver = getApplication<Application>().contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val maxDim = max(bounds.outWidth, bounds.outHeight)
                var sampleSize = 1
                if (maxDim > 512) {
                    while ((maxDim / sampleSize) > 512) {
                        sampleSize *= 2
                    }
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
            }
            if (decoded != null) {
                _uiState.update {
                    it.copy(
                        referenceBitmap = decoded,
                        referenceVisible = true,
                        referenceScale = 1.0f,
                        referenceOffsetX = 0f,
                        referenceOffsetY = 0f,
                        statusBanner = "Loaded reference trace (${decoded.width}x${decoded.height})"
                    )
                }
            } else {
                _uiState.update { it.copy(statusBanner = "Could not load reference image") }
            }
        }
    }

    fun setReferenceOpacity(opacity: Float) {
        _uiState.update {
            it.copy(
                referenceOpacity = opacity.coerceIn(0.05f, 0.95f),
                referenceVisible = true
            )
        }
    }

    fun setReferenceScale(scale: Float) {
        _uiState.update {
            it.copy(
                referenceScale = scale.coerceIn(0.25f, 2.5f),
                referenceVisible = true
            )
        }
    }

    fun setReferenceOffset(offsetX: Float, offsetY: Float) {
        val st = _uiState.value
        val limitX = st.project.width.toFloat().coerceAtLeast(16f)
        val limitY = st.project.height.toFloat().coerceAtLeast(16f)
        _uiState.update {
            it.copy(
                referenceOffsetX = offsetX.coerceIn(-limitX, limitX),
                referenceOffsetY = offsetY.coerceIn(-limitY, limitY),
                referenceVisible = true
            )
        }
    }

    fun resetReferenceTransform() {
        _uiState.update {
            it.copy(
                referenceScale = 1.0f,
                referenceOffsetX = 0f,
                referenceOffsetY = 0f,
                statusBanner = "Reset reference scale & offset"
            )
        }
    }

    fun samplePaletteFromReference(maxColors: Int = 12) {
        val refBmp = _uiState.value.referenceBitmap ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val sampled = MedianCutQuantizer.extractPalette(refBmp, maxColors.coerceIn(4, 24))
            if (sampled.isNotEmpty()) {
                StudioBridge.updateSharedPalette(sampled)
                _uiState.update { st ->
                    st.copy(
                        project = st.project.copy(palette = sampled),
                        activeColor = sampled.first(),
                        statusBanner = "Sampled ${sampled.size} colors from reference image"
                    )
                }
                refreshBitmaps()
                scheduleAutoSave()
            }
        }
    }

    fun toggleReferenceVisible() {
        _uiState.update { it.copy(referenceVisible = !it.referenceVisible) }
    }

    fun clearReferenceImage() {
        _uiState.update {
            it.copy(
                referenceBitmap = null,
                referenceScale = 1.0f,
                referenceOffsetX = 0f,
                referenceOffsetY = 0f,
                statusBanner = "Cleared reference image"
            )
        }
    }

    fun loadSpriteSheetForSlicing(uri: Uri) {
        viewModelScope.launch {
            val decoded = withContext(Dispatchers.IO) {
                val resolver = getApplication<Application>().contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val maxDim = max(bounds.outWidth, bounds.outHeight)
                var sampleSize = 1
                if (maxDim > 2048) {
                    while ((maxDim / sampleSize) > 2048) {
                        sampleSize *= 2
                    }
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }
            if (decoded != null) {
                val rawName = uri.lastPathSegment
                    ?.substringAfterLast('/')
                    ?.substringAfterLast(':')
                    ?.substringBeforeLast('.')
                    ?.ifBlank { "SlicedSprite" }
                    ?: "SlicedSprite"
                _uiState.update {
                    it.copy(
                        pendingSheetBitmap = decoded,
                        pendingSheetName = rawName
                    )
                }
            } else {
                _uiState.update { it.copy(statusBanner = "Could not decode PNG sprite sheet") }
            }
        }
    }

    fun clearPendingSpriteSheet() {
        _uiState.update { it.copy(pendingSheetBitmap = null) }
    }

    fun importSlicedSpriteSheet(
        tileWidth: Int,
        tileHeight: Int,
        skipEmpty: Boolean,
        extractPalette: Boolean,
        projectName: String = _uiState.value.pendingSheetName
    ) {
        val sheet = _uiState.value.pendingSheetBitmap ?: return
        val safeW = tileWidth.coerceIn(4, 128)
        val safeH = tileHeight.coerceIn(4, 128)
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                val rawFrames = PixelRasterizer.sliceBitmapToFrames(
                    source = sheet,
                    tileWidth = safeW,
                    tileHeight = safeH,
                    skipEmpty = skipEmpty,
                    maxFrames = 64
                )
                val paletteColors = if (extractPalette) {
                    MedianCutQuantizer.extractPalette(sheet, 16).ifEmpty { _uiState.value.project.palette }
                } else {
                    _uiState.value.project.palette
                }
                rawFrames to paletteColors
            }
            val (frameBuffers, paletteColors) = result
            if (frameBuffers.isEmpty()) {
                _uiState.update { it.copy(statusBanner = "No opaque frames found with ${safeW}×$safeH grid") }
                return@launch
            }
            playbackJob?.cancel()
            val newFrames = frameBuffers.mapIndexed { idx, pixels ->
                SpriteFrame(
                    id = UUID.randomUUID().toString(),
                    name = "Frame ${idx + 1}",
                    layers = listOf(
                        PixelLayer(
                            id = UUID.randomUUID().toString(),
                            name = "Imported",
                            pixels = pixels
                        )
                    )
                )
            }
            val importedProject = SpriteProject(
                id = UUID.randomUUID().toString(),
                name = projectName.trim().ifBlank { "SlicedSprite" },
                width = safeW,
                height = safeH,
                frames = newFrames,
                palette = paletteColors
            )
            ProjectStorage.saveActiveProject(getApplication(), importedProject)
            val projects = ProjectStorage.listSavedProjects(getApplication())
            history.clear()
            StudioBridge.updateSharedPalette(paletteColors)
            _uiState.update {
                it.copy(
                    project = importedProject,
                    savedProjects = projects,
                    activeFrameIndex = 0,
                    activeLayerIndex = 0,
                    activeColor = paletteColors.firstOrNull() ?: it.activeColor,
                    selectionRect = null,
                    isPlaying = false,
                    pendingSheetBitmap = null,
                    activeSkinSwapPreset = null,
                    resetZoomToken = it.resetZoomToken + 1,
                    statusBanner = "Imported ${newFrames.size} frames (${safeW}×$safeH) from PNG sheet"
                )
            }
            refreshBitmaps()
        }
    }

    fun selectSkinPreviewPreset(preset: BuiltInSkinSwap?) {
        _uiState.update { st ->
            st.copy(
                activeSkinSwapPreset = preset,
                statusBanner = if (preset == null) {
                    "Showing Base Original Colors"
                } else {
                    "Previewing Skin: ${preset.label} (Non-destructive)"
                }
            )
        }
        refreshBitmaps()
    }

    fun saveSkinVariantToProject(preset: BuiltInSkinSwap) {
        val st = _uiState.value
        val swapMap = PaletteSwapGenerator.buildPresetSwapMap(st.project.frames, st.project.palette, preset)
        val nextVariants = st.project.swapVariants.filterNot { it.id == swapMap.id } + swapMap
        _uiState.update {
            it.copy(
                project = st.project.copy(swapVariants = nextVariants),
                activeSkinSwapPreset = preset,
                statusBanner = "Saved '${preset.label}' skin variant (${nextVariants.size} total)"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun deleteSkinVariantFromProject(variantId: String) {
        val st = _uiState.value
        val nextVariants = st.project.swapVariants.filterNot { it.id == variantId }
        _uiState.update {
            it.copy(
                project = st.project.copy(swapVariants = nextVariants),
                statusBanner = "Removed saved skin variant"
            )
        }
        scheduleAutoSave()
    }

    fun bakeSkinPresetPermanently(preset: BuiltInSkinSwap) {
        commitFloatingSelection()
        val st = _uiState.value
        val nextFrames = st.project.frames.map { frame ->
            frame.copy(
                layers = frame.layers.map { layer ->
                    layer.copy(
                        pixels = PaletteSwapGenerator.applyColorMapToPixels(
                            pixels = layer.pixels,
                            colorMap = emptyMap(),
                            fallbackPreset = preset
                        )
                    )
                }
            )
        }
        val nextPalette = st.project.palette.map { c ->
            PaletteSwapGenerator.remapPixelColor(c, preset)
        }.distinct()
        history.clear()
        StudioBridge.updateSharedPalette(nextPalette)
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = nextFrames, palette = nextPalette),
                activeColor = nextPalette.firstOrNull() ?: it.activeColor,
                activeSkinSwapPreset = null,
                statusBanner = "Baked '${preset.label}' palette swap into all frames"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun buildTiled3x3PreviewBitmap(): Bitmap {
        val src = _uiState.value.compositeBitmap
        val w = src.width.coerceAtLeast(1)
        val h = src.height.coerceAtLeast(1)
        val tiled = Bitmap.createBitmap(w * 3, h * 3, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(tiled)
        val paint = android.graphics.Paint().apply { isFilterBitmap = false }
        for (ty in 0..2) {
            for (tx in 0..2) {
                canvas.drawBitmap(src, (tx * w).toFloat(), (ty * h).toFloat(), paint)
            }
        }
        return tiled
    }

    fun toggleOnionSkin() {
        _uiState.update { st ->
            val nextEnabled = !st.onionSkinSettings.enabled
            st.copy(
                onionSkinEnabled = nextEnabled,
                onionSkinSettings = st.onionSkinSettings.copy(enabled = nextEnabled)
            )
        }
        refreshBitmaps()
    }

    fun toggleOnionTintColors() {
        _uiState.update { st ->
            val nextTint = !st.onionSkinSettings.tintColorsEnabled
            st.copy(
                onionSkinSettings = st.onionSkinSettings.copy(tintColorsEnabled = nextTint)
            )
        }
        refreshBitmaps()
    }

    fun setBackwardOnionOpacity(opacity: Float) {
        _uiState.update { st ->
            st.copy(
                onionSkinSettings = st.onionSkinSettings.copy(
                    enabled = true,
                    backwardOpacity = opacity
                ).clamped(),
                onionSkinEnabled = true
            )
        }
        refreshBitmaps()
    }

    fun setForwardOnionOpacity(opacity: Float) {
        _uiState.update { st ->
            st.copy(
                onionSkinSettings = st.onionSkinSettings.copy(
                    enabled = true,
                    forwardOpacity = opacity
                ).clamped(),
                onionSkinEnabled = true
            )
        }
        refreshBitmaps()
    }

    fun setBackwardOnionRange(range: Int) {
        _uiState.update { st ->
            st.copy(
                onionSkinSettings = st.onionSkinSettings.copy(
                    enabled = true,
                    backwardFrameRange = range
                ).clamped(),
                onionSkinEnabled = true
            )
        }
        refreshBitmaps()
    }

    fun setForwardOnionRange(range: Int) {
        _uiState.update { st ->
            st.copy(
                onionSkinSettings = st.onionSkinSettings.copy(
                    enabled = true,
                    forwardFrameRange = range
                ).clamped(),
                onionSkinEnabled = true
            )
        }
        refreshBitmaps()
    }

    fun selectColor(argb: Int) {
        _uiState.update { it.copy(activeColor = argb) }
    }

    fun addColorToPalette(argb: Int) {
        val norm = argb or 0xFF000000.toInt()
        _uiState.update { st ->
            val updatedPalette = if (norm in st.project.palette) {
                st.project.palette
            } else {
                st.project.palette + norm
            }
            StudioBridge.updateSharedPalette(updatedPalette)
            st.copy(
                project = st.project.copy(palette = updatedPalette),
                activeColor = norm,
                statusBanner = "Added custom color to palette"
            )
        }
        scheduleAutoSave()
    }

    fun addRampToPalette(rampColors: List<Int>) {
        if (rampColors.isEmpty()) return
        _uiState.update { st ->
            val updated = st.project.palette.toMutableList()
            var addedCount = 0
            for (raw in rampColors) {
                val norm = raw or 0xFF000000.toInt()
                if (norm !in updated) {
                    updated.add(norm)
                    addedCount++
                }
            }
            StudioBridge.updateSharedPalette(updated)
            st.copy(
                project = st.project.copy(palette = updated),
                statusBanner = if (addedCount > 0) "Added $addedCount hue-shifted ramp swatches" else "Ramp colors already in palette"
            )
        }
        scheduleAutoSave()
    }

    fun addHueRampFromColor(baseColor: Int = _uiState.value.activeColor) {
        val ramp = HueShiftRampGenerator.generateHueShiftedRamp(baseColor, stepsEachSide = 2)
        addRampToPalette(ramp)
    }

    fun generatePaletteCycleFrames(startColor: Int, cycleLength: Int = 4) {
        commitFloatingSelection()
        val st = _uiState.value
        val palette = st.project.palette
        if (palette.size < 2) {
            _uiState.update { it.copy(statusBanner = "Need at least 2 palette colors for color cycling") }
            return
        }
        val normStart = startColor or 0xFF000000.toInt()
        val idx0 = palette.indexOfFirst { (it or 0xFF000000.toInt()) == normStart }.coerceAtLeast(0)
        val len = cycleLength.coerceIn(2, minOf(6, palette.size))
        val cycleColors = (0 until len).map { offset -> palette[(idx0 + offset) % palette.size] or 0xFF000000.toInt() }
        val sourceFrame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return

        val baseBuf = IntArray(st.project.width * st.project.height)
        val bmp = PixelRasterizer.compositeLayers(sourceFrame.layers, st.project.width, st.project.height, palette = palette)
        bmp.getPixels(baseBuf, 0, st.project.width, 0, 0, st.project.width, st.project.height)
        bmp.recycle()

        val colorToSlot = cycleColors.mapIndexed { slot, c -> (c and 0x00FFFFFF) to slot }.toMap()
        val framesOut = (0 until len).map { step ->
            val rotatedBuf = IntArray(baseBuf.size) { pxIdx ->
                val raw = baseBuf[pxIdx]
                val a = (raw ushr 24) and 0xFF
                if (a < 16) {
                    0
                } else {
                    val slot = colorToSlot[raw and 0x00FFFFFF]
                    if (slot != null) {
                        val nextColor = cycleColors[(slot + step) % len]
                        (a shl 24) or (nextColor and 0x00FFFFFF)
                    } else {
                        raw
                    }
                }
            }
            SpriteFrame(
                id = UUID.randomUUID().toString(),
                name = "Cycle_${step + 1}",
                durationMs = 110,
                customDurationMs = 110,
                layers = listOf(
                    PixelLayer(
                        id = UUID.randomUUID().toString(),
                        name = "Cycle",
                        pixels = rotatedBuf
                    )
                ),
                pivotX = sourceFrame.pivotX,
                pivotY = sourceFrame.pivotY
            )
        }
        applyGeneratedFrames(framesOut, "Cycle", appendFrames = true, banner = "Generated $len color-cycle frames")
    }

    fun applyBuiltInPalette(palette: RetroPalette) {
        _uiState.update { st ->
            st.copy(
                project = st.project.copy(palette = palette.colors),
                activeColor = palette.colors.firstOrNull() ?: st.activeColor,
                statusBanner = "Loaded ${palette.name} palette"
            )
        }
        StudioBridge.updateSharedPalette(palette.colors)
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun importPaletteFromUri(uri: Uri) {
        viewModelScope.launch {
            val colors = PaletteFileParser.importFromUri(getApplication(), uri)
            if (colors.isNotEmpty()) {
                _uiState.update { st ->
                    st.copy(
                        project = st.project.copy(palette = colors),
                        activeColor = colors.first(),
                        statusBanner = "Imported ${colors.size} palette colors"
                    )
                }
                StudioBridge.updateSharedPalette(colors)
                refreshBitmaps()
                scheduleAutoSave()
            } else {
                _uiState.update { it.copy(statusBanner = "No valid HEX/GPL colors found") }
            }
        }
    }

    fun replaceColorInActiveLayer(targetArgb: Int, replacementArgb: Int = _uiState.value.activeColor) {
        commitFloatingSelection()
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(st.activeLayerIndex) ?: return
        val deltas = PixelRasterizer.replaceColor(
            pixels = layer.pixels,
            targetArgb = targetArgb,
            replacementArgb = replacementArgb,
            width = st.project.width,
            region = st.selectionRect
        )
        if (deltas.isNotEmpty()) {
            history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
            refreshBitmaps()
            scheduleAutoSave()
            _uiState.update { it.copy(statusBanner = "Replaced ${deltas.size} px on active layer") }
        } else {
            _uiState.update { it.copy(statusBanner = "Target color not found on active layer") }
        }
    }

    fun replaceColorAcrossProject(targetArgb: Int, replacementArgb: Int = _uiState.value.activeColor) {
        commitFloatingSelection()
        val st = _uiState.value
        if (targetArgb == replacementArgb) return
        var replacedPixels = 0
        var touchedFrames = 0
        val updatedFrames = st.project.frames.map { frame ->
            var frameTouched = false
            val newLayers = frame.layers.map { layer ->
                val copyPixels = layer.pixels.copyOf()
                val deltas = PixelRasterizer.replaceColor(
                    pixels = copyPixels,
                    targetArgb = targetArgb,
                    replacementArgb = replacementArgb
                )
                if (deltas.isNotEmpty()) {
                    replacedPixels += deltas.size
                    frameTouched = true
                }
                layer.copy(pixels = copyPixels)
            }
            if (frameTouched) touchedFrames++
            frame.copy(layers = newLayers)
        }
        if (replacedPixels == 0) {
            _uiState.update { it.copy(statusBanner = "Target color not found across frames") }
            return
        }
        history.clear()
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                statusBanner = "Replaced $replacedPixels px across $touchedFrames frame(s)"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun extractUsedPalette() {
        val st = _uiState.value
        val used = PaletteTools.extractUsedColors(st.project.frames)
        if (used.isEmpty()) {
            _uiState.update { it.copy(statusBanner = "Draw pixels first to extract palette") }
            return
        }
        StudioBridge.updateSharedPalette(used)
        _uiState.update {
            it.copy(
                project = it.project.copy(palette = used),
                activeColor = used.first(),
                statusBanner = "Extracted ${used.size} used sprite colors"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun sortPaletteByHue() {
        val st = _uiState.value
        val sorted = PaletteTools.sortByHue(st.project.palette)
        StudioBridge.updateSharedPalette(sorted)
        _uiState.update {
            it.copy(
                project = it.project.copy(palette = sorted),
                statusBanner = "Sorted ${sorted.size} swatches by Hue"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun sortPaletteByLuminance() {
        val st = _uiState.value
        val sorted = PaletteTools.sortByLuminance(st.project.palette)
        StudioBridge.updateSharedPalette(sorted)
        _uiState.update {
            it.copy(
                project = it.project.copy(palette = sorted),
                statusBanner = "Sorted ${sorted.size} swatches by Luminance"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun toggleProjectTag(tag: String) {
        val clean = tag.trim().lowercase()
        if (clean.isEmpty()) return
        val updatedTags = _uiState.value.project.tags.let { existing ->
            if (clean in existing) existing - clean else existing + clean
        }
        val nextProject = _uiState.value.project.copy(tags = updatedTags)
        _uiState.update { it.copy(project = nextProject) }
        viewModelScope.launch {
            ProjectStorage.saveActiveProject(getApplication(), nextProject)
            val projects = ProjectStorage.listSavedProjects(getApplication())
            _uiState.update { it.copy(savedProjects = projects) }
        }
    }

    fun selectExportFormat(format: EngineExportFormat) {
        _uiState.update {
            it.copy(
                exportFormat = format,
                statusBanner = "Export format: ${format.label}"
            )
        }
    }

    fun applyExportProfile(profile: EngineExportProfile) {
        _uiState.update {
            it.copy(
                exportFormat = profile.format,
                statusBanner = "2D Export profile: ${profile.label} (${profile.format.label})"
            )
        }
    }

    fun selectExportScale(scale: SpriteExportScale) {
        _uiState.update {
            it.copy(
                exportScale = scale,
                statusBanner = "Export scale: ${scale.label}"
            )
        }
    }

    fun toggleIncludeHitFlashInZip() {
        _uiState.update { it.copy(includeHitFlashInZip = !it.includeHitFlashInZip) }
    }

    fun togglePixelPerfect() {
        _uiState.update { st ->
            val next = !st.pixelPerfectEnabled
            st.copy(
                pixelPerfectEnabled = next,
                statusBanner = if (next) "Pixel-Perfect Stroke On (1px L-corners removed)" else "Pixel-Perfect Stroke Off"
            )
        }
    }

    fun toggleValueCheckGrayscale() {
        _uiState.update { st ->
            val next = !st.valueCheckGrayscale
            st.copy(
                valueCheckGrayscale = next,
                statusBanner = if (next) "Value-Check Grayscale On" else "Value-Check Grayscale Off"
            )
        }
    }

    fun toggleTightTrimPack() {
        _uiState.update { st ->
            val next = !st.tightTrimPack
            st.copy(
                tightTrimPack = next,
                statusBanner = if (next) "Tight Trim Atlas Packing On" else "Uniform Frame Strip Packing"
            )
        }
    }

    fun sendSpriteToTestStage(): Boolean {
        val st = _uiState.value
        val framesPx = st.project.frames.map { f ->
            val bmp = PixelRasterizer.compositeLayers(f.layers, st.project.width, st.project.height, palette = st.project.palette)
            IntArray(st.project.width * st.project.height).also { arr ->
                bmp.getPixels(arr, 0, st.project.width, 0, 0, st.project.width, st.project.height)
                bmp.recycle()
            }
        }
        if (framesPx.isEmpty()) return false
        val delay = (1000 / st.project.fps.coerceAtLeast(1)).coerceIn(50, 400)
        StudioBridge.pushPlayableHero(
            name = st.project.name,
            width = st.project.width,
            height = st.project.height,
            framesPixels = framesPx,
            frameJuiceEvents = st.project.frames.map { it.juice },
            frameBoxes = st.project.frames.map { it.boxes },
            directions = 1,
            frameDelayMs = delay
        )
        _uiState.update { it.copy(statusBanner = "Loaded ${st.project.name} into HD-2D Tilemap Stage") }
        return true
    }

    fun refreshSavedProjects() {
        viewModelScope.launch {
            val projects = ProjectStorage.listSavedProjects(getApplication())
            _uiState.update { it.copy(savedProjects = projects) }
        }
    }

    fun createNewProject(name: String, width: Int, height: Int) {
        viewModelScope.launch {
            playbackJob?.cancel()
            val fresh = ProjectStorage.createBlankProject(
                name = name.ifBlank { "Sprite_${width}x$height" },
                width = width,
                height = height
            )
            ProjectStorage.saveActiveProject(getApplication(), fresh)
            val projects = ProjectStorage.listSavedProjects(getApplication())
            history.clear()
            _uiState.update {
                it.copy(
                    project = fresh,
                    savedProjects = projects,
                    activeFrameIndex = 0,
                    activeLayerIndex = 0,
                    selectionRect = null,
                    isPlaying = false,
                    resetZoomToken = it.resetZoomToken + 1,
                    statusBanner = "Created ${fresh.name} (${fresh.width}x${fresh.height})"
                )
            }
            StudioBridge.updateSharedPalette(fresh.palette)
            refreshBitmaps()
        }
    }

    fun openSavedProject(id: String) {
        viewModelScope.launch {
            val loaded = ProjectStorage.loadProjectById(getApplication(), id) ?: return@launch
            playbackJob?.cancel()
            ProjectStorage.saveActiveProject(getApplication(), loaded)
            history.clear()
            _uiState.update {
                it.copy(
                    project = loaded,
                    activeFrameIndex = 0,
                    activeLayerIndex = 0,
                    selectionRect = null,
                    isPlaying = false,
                    resetZoomToken = it.resetZoomToken + 1,
                    statusBanner = "Loaded ${loaded.name}"
                )
            }
            StudioBridge.updateSharedPalette(loaded.palette)
            refreshBitmaps()
        }
    }

    private fun importBakedFromBakerSeed(seed: Baked2DHandoffSeed) {
        viewModelScope.launch {
            playbackJob?.cancel()
            val expectedLen = seed.width * seed.height
            val frames = seed.framesPixels.mapIndexed { idx, px ->
                val safePixels = if (px.size == expectedLen) px.copyOf() else px.copyOf(expectedLen)
                val dur = seed.frameDurationsMs.getOrNull(idx) ?: 160
                SpriteFrame(
                    id = UUID.randomUUID().toString(),
                    name = "Baked_${idx + 1}",
                    durationMs = dur,
                    customDurationMs = dur,
                    layers = listOf(
                        PixelLayer(
                            id = UUID.randomUUID().toString(),
                            name = "Baked Layer",
                            pixels = safePixels
                        )
                    )
                )
            }
            val tags = ArrayList<FrameTag>()
            val dirs = seed.directions.coerceAtLeast(1)
            val perDir = (frames.size / dirs).coerceAtLeast(1)
            if (dirs > 1 && dirs * perDir <= frames.size) {
                for (d in 0 until dirs) {
                    val start = d * perDir
                    val end = (start + perDir - 1).coerceAtMost(frames.lastIndex)
                    tags += FrameTag(
                        id = UUID.randomUUID().toString(),
                        name = "Dir ${d + 1}",
                        fromFrame = start,
                        toFrame = end,
                        colorHex = 0xFF38BDF8L
                    )
                }
            }
            val imported = SpriteProject(
                id = UUID.randomUUID().toString(),
                name = seed.name,
                width = seed.width,
                height = seed.height,
                frames = frames,
                frameTags = tags,
                palette = seed.palette
            )
            ProjectStorage.saveActiveProject(getApplication(), imported)
            val projects = ProjectStorage.listSavedProjects(getApplication())
            history.clear()
            StudioBridge.updateSharedPalette(seed.palette)
            _uiState.update {
                it.copy(
                    project = imported,
                    savedProjects = projects,
                    activeFrameIndex = 0,
                    activeLayerIndex = 0,
                    activeColor = seed.palette.firstOrNull() ?: it.activeColor,
                    selectionRect = null,
                    isPlaying = false,
                    activeSkinSwapPreset = null,
                    resetZoomToken = it.resetZoomToken + 1,
                    statusBanner = "Imported ${frames.size} baked frames (${seed.width}×${seed.height}) from 3D Baker"
                )
            }
            refreshBitmaps()
        }
    }

    fun duplicateSavedProject(id: String) {
        viewModelScope.launch {
            val source = ProjectStorage.loadProjectById(getApplication(), id) ?: return@launch
            val copy = ProjectStorage.duplicateProject(source)
            ProjectStorage.saveActiveProject(getApplication(), copy)
            val projects = ProjectStorage.listSavedProjects(getApplication())
            history.clear()
            _uiState.update {
                it.copy(
                    project = copy,
                    savedProjects = projects,
                    activeFrameIndex = 0,
                    activeLayerIndex = 0,
                    selectionRect = null,
                    statusBanner = "Duplicated as ${copy.name}"
                )
            }
            refreshBitmaps()
        }
    }

    fun deleteSavedProject(id: String) {
        viewModelScope.launch {
            val activeId = _uiState.value.project.id
            ProjectStorage.deleteProject(getApplication(), id)
            val remaining = ProjectStorage.listSavedProjects(getApplication())
            var nextProject = _uiState.value.project
            if (activeId == id) {
                nextProject = remaining.firstOrNull()?.let { ProjectStorage.loadProjectById(getApplication(), it.id) }
                    ?: ProjectStorage.createBlankProject()
                if (remaining.isNotEmpty()) {
                    ProjectStorage.saveActiveProject(getApplication(), nextProject)
                }
                history.clear()
            }
            val projects = remaining
            _uiState.update {
                it.copy(
                    project = nextProject,
                    savedProjects = projects,
                    activeFrameIndex = if (activeId == id) 0 else it.activeFrameIndex,
                    activeLayerIndex = if (activeId == id) 0 else it.activeLayerIndex,
                    selectionRect = null,
                    statusBanner = "Deleted saved project"
                )
            }
            refreshBitmaps()
        }
    }

    fun importProjectFromUri(uri: Uri) {
        viewModelScope.launch {
            val loaded = SafBundleExporter.importProjectFromZipOrSforge(getApplication(), uri)
            if (loaded != null) {
                history.clear()
                ProjectStorage.saveActiveProject(getApplication(), loaded)
                val projects = ProjectStorage.listSavedProjects(getApplication())
                _uiState.update {
                    it.copy(
                        project = loaded,
                        savedProjects = projects,
                        activeFrameIndex = 0,
                        activeLayerIndex = 0,
                        selectionRect = null,
                        resetZoomToken = it.resetZoomToken + 1,
                        statusBanner = "Opened ${loaded.name}"
                    )
                }
                StudioBridge.updateSharedPalette(loaded.palette)
                refreshBitmaps()
            } else {
                _uiState.update { it.copy(statusBanner = "Could not read .spx2d or ZIP project") }
            }
        }
    }

    fun updateActiveFrameJuice(juice: FrameJuiceEvent?) {
        val st = _uiState.value
        val cleaned = if (juice != null && juice.sfxPreset == ChiptuneSfxPreset.NONE && juice.hitStopMs <= 0 && juice.shakePx <= 0 && juice.sparkCount <= 0) {
            null
        } else {
            juice
        }
        val updatedFrames = st.project.frames.mapIndexed { idx, f ->
            if (idx == st.activeFrameIndex) f.copy(juice = cleaned) else f
        }
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                statusBanner = if (cleaned != null) "Saved F${st.activeFrameIndex + 1} juice (${cleaned.sfxPreset.label})" else "Cleared F${st.activeFrameIndex + 1} juice"
            )
        }
        scheduleAutoSave()
    }

    fun testChiptuneSfx(preset: ChiptuneSfxPreset) {
        ChiptuneSfxEngine.play(preset)
    }

    fun extrudeActiveFrameTo3D(
        profile: DepthSculptProfile = DepthSculptProfile.HERO_ROUNDED,
        maxDepth: Int = 6,
        symmetricZ: Boolean = true
    ): Boolean {
        val st = _uiState.value
        val w = st.project.width
        val h = st.project.height
        val pixels = IntArray(w * h)
        st.compositeBitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val hasOpaque = pixels.any { ((it ushr 24) and 0xFF) >= 16 }
        if (!hasOpaque) {
            _uiState.update { it.copy(statusBanner = "Draw pixels on the active frame before sculpting to 3D") }
            return false
        }
        StudioBridge.pushExtrudeFrom2D(
            sourceName = "${st.project.name} F${st.activeFrameIndex + 1}",
            width = w,
            height = h,
            pixels = pixels,
            palette = st.project.palette,
            extrudeDepth = maxDepth,
            profile = profile,
            symmetricZ = symmetricZ
        )
        return true
    }

    private fun resolveStylusBrushSize(
        baseBrush: Int,
        isStylus: Boolean,
        pressure: Float,
        prefs: StudioPreferences
    ): Int {
        if (!isStylus || !prefs.stylusPressureSize || pressure <= 0.001f) return baseBrush
        return when {
            pressure < 0.35f -> 1
            pressure < 0.72f -> baseBrush
            else -> (baseBrush + 1).coerceAtMost(6)
        }
    }

    private fun buildStrokeHudLabel(
        st: Editor2DUiState,
        px: Int,
        py: Int,
        effectiveTool: CanvasTool,
        effectiveBrush: Int,
        isStylus: Boolean,
        pressure: Float
    ): String {
        val wx = wrapCoord(px, st.project.width, st.tileModeEnabled)
        val wy = wrapCoord(py, st.project.height, st.tileModeEnabled)
        val coords = "X:$wx Y:$wy"
        return when {
            isStylus && st.preferences.stylusPressureSize && pressure > 0.001f -> {
                val pct = (pressure.coerceIn(0.01f, 1f) * 100f).roundToInt()
                val prefix = if (effectiveTool == CanvasTool.ERASER && st.activeTool != CanvasTool.ERASER) "Erase · " else ""
                "${prefix}P:$pct% · ${effectiveBrush}px · $coords"
            }
            effectiveTool == CanvasTool.ERASER && st.activeTool != CanvasTool.ERASER -> "Pen Erase · $coords"
            else -> coords
        }
    }

    fun onStrokeStart(
        px: Int,
        py: Int,
        isStylus: Boolean = false,
        isEraserNib: Boolean = false,
        isBarrelPressed: Boolean = false,
        pressure: Float = 1f
    ) {
        val st = _uiState.value
        val frame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        val layer = frame.layers.getOrNull(st.activeLayerIndex) ?: return

        val overrideTool: CanvasTool? = when {
            isEraserNib -> CanvasTool.ERASER
            isStylus && isBarrelPressed && st.preferences.stylusButtonAction == StylusButtonAction.ERASE -> CanvasTool.ERASER
            isStylus && isBarrelPressed && st.preferences.stylusButtonAction == StylusButtonAction.EYEDROPPER -> CanvasTool.EYEDROPPER
            else -> null
        }
        activeStrokeOverrideTool = overrideTool
        val effectiveTool = overrideTool ?: st.activeTool
        val effectiveBrush = if (effectiveTool in listOf(CanvasTool.PENCIL, CanvasTool.ERASER, CanvasTool.DITHER, CanvasTool.SHADE)) {
            resolveStylusBrushSize(st.brushSize, isStylus, pressure, st.preferences)
        } else {
            st.brushSize
        }
        activeStrokeBrushOverride = effectiveBrush

        when (effectiveTool) {
            CanvasTool.SELECT -> {
                strokeStartX = px
                strokeStartY = py
                shapeEndX = px
                shapeEndY = py
                val existing = st.selectionRect
                if (existing != null) {
                    val corner = detectCornerHandle(px, py, existing)
                    if (corner != null) {
                        selectDragMode = corner
                        floatingStartRect = existing
                        return
                    }
                    val inside = px in existing.x until (existing.x + existing.width) &&
                        py in existing.y until (existing.y + existing.height)
                    if (inside) {
                        if (floatingCutout == null) {
                            floatingUndoBaseline = layer.pixels.copyOf()
                            val cut = PixelRasterizer.copyRegion(layer.pixels, st.project.width, existing)
                            floatingCutout = cut
                            floatingBaseCutout = cut
                            floatingRotationDeg = 0f
                            PixelRasterizer.clearRegion(layer.pixels, st.project.width, existing)
                            refreshBitmaps()
                        }
                        floatingStartRect = existing
                        selectDragMode = SelectDragMode.MOVE_FLOATING
                        _uiState.update {
                            it.copy(
                                floatingSelectionBitmap = floatingCutout?.let(::createFloatingBitmap),
                                isFloatingSelection = true,
                                cursorHudLabel = "Move sel (${existing.x},${existing.y})"
                            )
                        }
                        return
                    }
                }
                commitFloatingSelection()
                selectDragMode = SelectDragMode.MARQUEE
                val rect = PixelSelectionRect.fromDrag(px, py, px, py, st.project.width, st.project.height)
                _uiState.update {
                    it.copy(
                        selectionRect = rect,
                        cursorHudLabel = "Sel 1×1 at ($px,$py)"
                    )
                }
            }
            CanvasTool.EYEDROPPER -> {
                val w = st.project.width.coerceAtLeast(1)
                val h = st.project.height.coerceAtLeast(1)
                val wx = ((px % w) + w) % w
                val wy = ((py % h) + h) % h
                val sampled = PixelRasterizer.sampleCompositeColor(frame.layers, wx, wy, w)
                if (sampled != null) {
                    val keepActiveTool = overrideTool == CanvasTool.EYEDROPPER
                    val hex = String.format("#%06X", sampled and 0xFFFFFF)
                    _uiState.update {
                        it.copy(
                            activeColor = sampled,
                            activeTool = if (keepActiveTool) it.activeTool else CanvasTool.PENCIL,
                            cursorHudLabel = if (keepActiveTool) "Pick $hex" else null
                        )
                    }
                }
            }
            CanvasTool.BUCKET -> {
                val w = st.project.width.coerceAtLeast(1)
                val h = st.project.height.coerceAtLeast(1)
                val wx = ((px % w) + w) % w
                val wy = ((py % h) + h) % h
                val seedAlpha = (layer.pixels[wy * w + wx] ushr 24) and 0xFF
                if (layer.alphaLocked && seedAlpha < 16) {
                    _uiState.update { it.copy(statusBanner = "Alpha Lock active — fill only affects opaque pixels") }
                    return
                }
                val deltas = PixelRasterizer.floodFill(
                    layer.pixels, wx, wy, w, h, st.activeColor, wrapCoordinates = st.tileModeEnabled
                )
                if (deltas.isNotEmpty()) {
                    history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
                    refreshBitmaps()
                    scheduleAutoSave()
                }
            }
            CanvasTool.MOVE -> {
                strokeStartX = px
                strokeStartY = py
                moveOriginSnapshot = layer.pixels.copyOf()
                _uiState.update { it.copy(cursorHudLabel = "Move dx:0 dy:0") }
            }
            CanvasTool.LINE, CanvasTool.RECT, CanvasTool.CIRCLE -> {
                strokeStartX = px
                strokeStartY = py
                shapeEndX = px
                shapeEndY = py
                val preview = computeShapePoints(st, strokeStartX, strokeStartY, px, py)
                _uiState.update {
                    it.copy(
                        previewIndices = preview,
                        cursorHudLabel = "X:${wrapCoord(px, st.project.width, st.tileModeEnabled)} Y:${wrapCoord(py, st.project.height, st.tileModeEnabled)} · 1×1"
                    )
                }
            }
            CanvasTool.STAMP -> {
                activeStrokeDeltas.clear()
                lastStampX = px
                lastStampY = py
                stampAtPixel(px, py)
                _uiState.update {
                    it.copy(
                        cursorHudLabel = "Stamp (${wrapCoord(px, st.project.width, st.tileModeEnabled)},${wrapCoord(py, st.project.height, st.tileModeEnabled)})"
                    )
                }
            }
            CanvasTool.PENCIL, CanvasTool.DITHER, CanvasTool.SHADE, CanvasTool.ERASER -> {
                activeStrokeDeltas.clear()
                rawStrokePath.clear()
                rawStrokePath.add(px to py)
                strokeStartX = px
                strokeStartY = py
                _uiState.update {
                    it.copy(
                        cursorHudLabel = buildStrokeHudLabel(st, px, py, effectiveTool, effectiveBrush, isStylus, pressure)
                    )
                }
                paintSegment(px, py, px, py, effectiveTool, effectiveBrush)
            }
        }
    }

    fun onStrokeMove(
        px: Int,
        py: Int,
        isStylus: Boolean = false,
        isEraserNib: Boolean = false,
        isBarrelPressed: Boolean = false,
        pressure: Float = 1f
    ) {
        val st = _uiState.value
        val effectiveTool = activeStrokeOverrideTool ?: st.activeTool
        val effectiveBrush = if (effectiveTool in listOf(CanvasTool.PENCIL, CanvasTool.ERASER, CanvasTool.DITHER, CanvasTool.SHADE)) {
            val nextBrush = resolveStylusBrushSize(st.brushSize, isStylus, pressure, st.preferences)
            activeStrokeBrushOverride = nextBrush
            nextBrush
        } else {
            activeStrokeBrushOverride ?: st.brushSize
        }

        when (effectiveTool) {
            CanvasTool.EYEDROPPER -> {
                val frame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
                val w = st.project.width.coerceAtLeast(1)
                val h = st.project.height.coerceAtLeast(1)
                val wx = ((px % w) + w) % w
                val wy = ((py % h) + h) % h
                val sampled = PixelRasterizer.sampleCompositeColor(frame.layers, wx, wy, w)
                if (sampled != null) {
                    val hex = String.format("#%06X", sampled and 0xFFFFFF)
                    _uiState.update { it.copy(activeColor = sampled, cursorHudLabel = "Pick $hex") }
                }
            }
            CanvasTool.SELECT -> {
                when (selectDragMode) {
                    SelectDragMode.MARQUEE -> {
                        shapeEndX = px
                        shapeEndY = py
                        val rect = PixelSelectionRect.fromDrag(
                            strokeStartX, strokeStartY, px, py, st.project.width, st.project.height
                        )
                        _uiState.update {
                            it.copy(
                                selectionRect = rect,
                                cursorHudLabel = "Sel ${rect.width}×${rect.height}"
                            )
                        }
                    }
                    SelectDragMode.MOVE_FLOATING -> {
                        val origin = floatingStartRect ?: return
                        val dx = px - strokeStartX
                        val dy = py - strokeStartY
                        val maxX = (st.project.width - origin.width).coerceAtLeast(0)
                        val maxY = (st.project.height - origin.height).coerceAtLeast(0)
                        val nextRect = origin.copy(
                            x = (origin.x + dx).coerceIn(0, maxX),
                            y = (origin.y + dy).coerceIn(0, maxY)
                        )
                        _uiState.update {
                            it.copy(
                                selectionRect = nextRect,
                                cursorHudLabel = "Move sel (${nextRect.x},${nextRect.y})"
                            )
                        }
                    }
                    SelectDragMode.RESIZE_NW,
                    SelectDragMode.RESIZE_NE,
                    SelectDragMode.RESIZE_SW,
                    SelectDragMode.RESIZE_SE -> {
                        val origin = floatingStartRect ?: return
                        val rRight = origin.x + origin.width - 1
                        val rBottom = origin.y + origin.height - 1
                        val nextRect = when (selectDragMode) {
                            SelectDragMode.RESIZE_NW -> PixelSelectionRect.fromDrag(px, py, rRight, rBottom, st.project.width, st.project.height)
                            SelectDragMode.RESIZE_NE -> PixelSelectionRect.fromDrag(origin.x, py, px, rBottom, st.project.width, st.project.height)
                            SelectDragMode.RESIZE_SW -> PixelSelectionRect.fromDrag(px, origin.y, rRight, py, st.project.width, st.project.height)
                            else -> PixelSelectionRect.fromDrag(origin.x, origin.y, px, py, st.project.width, st.project.height)
                        }
                        val baseCut = floatingBaseCutout
                        val nextBitmap = if (baseCut != null) {
                            val scaled = PixelRasterizer.scaleClipboardNearest(baseCut, nextRect.width, nextRect.height)
                            floatingCutout = scaled
                            createFloatingBitmap(scaled)
                        } else null
                        _uiState.update {
                            it.copy(
                                selectionRect = nextRect,
                                floatingSelectionBitmap = nextBitmap ?: it.floatingSelectionBitmap,
                                cursorHudLabel = "Resize ${nextRect.width}×${nextRect.height}"
                            )
                        }
                    }
                }
            }
            CanvasTool.PENCIL, CanvasTool.DITHER, CanvasTool.SHADE, CanvasTool.ERASER -> {
                _uiState.update {
                    it.copy(
                        cursorHudLabel = buildStrokeHudLabel(st, px, py, effectiveTool, effectiveBrush, isStylus, pressure)
                    )
                }
                paintSegment(strokeStartX, strokeStartY, px, py, effectiveTool, effectiveBrush)
                if (st.pixelPerfectEnabled &&
                    (effectiveTool == CanvasTool.PENCIL || effectiveTool == CanvasTool.ERASER) &&
                    effectiveBrush == 1 &&
                    st.symmetry == SymmetryAxis.NONE &&
                    !st.tileModeEnabled
                ) {
                    applyPixelPerfectStep(px, py)
                }
                strokeStartX = px
                strokeStartY = py
            }
            CanvasTool.LINE, CanvasTool.RECT, CanvasTool.CIRCLE -> {
                shapeEndX = px
                shapeEndY = py
                val wSpan = abs(px - strokeStartX) + 1
                val hSpan = abs(py - strokeStartY) + 1
                val preview = computeShapePoints(st, strokeStartX, strokeStartY, px, py)
                _uiState.update {
                    it.copy(
                        previewIndices = preview,
                        cursorHudLabel = "X:${wrapCoord(px, st.project.width, st.tileModeEnabled)} Y:${wrapCoord(py, st.project.height, st.tileModeEnabled)} · ${wSpan}×$hSpan"
                    )
                }
            }
            CanvasTool.MOVE -> {
                val snapshot = moveOriginSnapshot ?: return
                val layer = st.project.frames
                    .getOrNull(st.activeFrameIndex)?.layers
                    ?.getOrNull(st.activeLayerIndex) ?: return
                val dx = px - strokeStartX
                val dy = py - strokeStartY
                val shifted = PixelRasterizer.shiftPixels(
                    snapshot,
                    st.project.width,
                    st.project.height,
                    dx,
                    dy,
                    wrapCoordinates = st.tileModeEnabled
                )
                System.arraycopy(shifted, 0, layer.pixels, 0, layer.pixels.size)
                _uiState.update { it.copy(cursorHudLabel = "Move dx:$dx dy:$dy") }
                refreshBitmaps()
            }
            CanvasTool.STAMP -> {
                val clip = resolveActiveStamp(st.activeColor) ?: return
                val step = max(1, (minOf(clip.width, clip.height) + 1) / 2)
                if (abs(px - lastStampX) >= step || abs(py - lastStampY) >= step) {
                    lastStampX = px
                    lastStampY = py
                    stampAtPixel(px, py)
                }
                _uiState.update {
                    it.copy(
                        cursorHudLabel = "Stamp (${wrapCoord(px, st.project.width, st.tileModeEnabled)},${wrapCoord(py, st.project.height, st.tileModeEnabled)})"
                    )
                }
            }
            else -> Unit
        }
    }

    fun onStrokeEnd() {
        val st = _uiState.value
        val effectiveTool = activeStrokeOverrideTool ?: st.activeTool
        activeStrokeOverrideTool = null
        activeStrokeBrushOverride = null

        if (effectiveTool == CanvasTool.EYEDROPPER) {
            _uiState.update { it.copy(cursorHudLabel = null) }
            return
        }

        if (effectiveTool == CanvasTool.SELECT) {
            floatingStartRect = st.selectionRect
            _uiState.update { it.copy(cursorHudLabel = null) }
            return
        }

        if (effectiveTool == CanvasTool.LINE || effectiveTool == CanvasTool.RECT || effectiveTool == CanvasTool.CIRCLE) {
            val layer = st.project.frames
                .getOrNull(st.activeFrameIndex)?.layers
                ?.getOrNull(st.activeLayerIndex)
            val points = computeShapePoints(st, strokeStartX, strokeStartY, shapeEndX, shapeEndY)
            if (layer != null && points.isNotEmpty()) {
                val deltas = ArrayList<PixelDelta>(points.size)
                for (idx in points) {
                    val prev = layer.pixels[idx]
                    if (layer.alphaLocked && ((prev ushr 24) and 0xFF) < 16) continue
                    if (prev != st.activeColor) {
                        deltas.add(PixelDelta(idx, prev, st.activeColor))
                        layer.pixels[idx] = st.activeColor
                    }
                }
                if (deltas.isNotEmpty()) {
                    history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
                    refreshBitmaps()
                    scheduleAutoSave()
                }
            }
            _uiState.update { it.copy(previewIndices = emptyList(), cursorHudLabel = null) }
            return
        }

        val snapshot = moveOriginSnapshot
        if (effectiveTool == CanvasTool.MOVE && snapshot != null) {
            moveOriginSnapshot = null
            val layer = st.project.frames
                .getOrNull(st.activeFrameIndex)?.layers
                ?.getOrNull(st.activeLayerIndex)
            if (layer != null) {
                val deltas = ArrayList<PixelDelta>()
                for (i in layer.pixels.indices) {
                    if (snapshot[i] != layer.pixels[i]) {
                        deltas.add(PixelDelta(i, snapshot[i], layer.pixels[i]))
                    }
                }
                if (deltas.isNotEmpty()) {
                    history.push(PixelStrokeCommand(st.activeFrameIndex, st.activeLayerIndex, deltas))
                    updateHistoryFlags()
                    scheduleAutoSave()
                }
            }
            _uiState.update { it.copy(cursorHudLabel = null) }
            return
        }

        if (activeStrokeDeltas.isNotEmpty()) {
            history.push(
                PixelStrokeCommand(
                    st.activeFrameIndex,
                    st.activeLayerIndex,
                    activeStrokeDeltas.values.toList()
                )
            )
            activeStrokeDeltas.clear()
            updateHistoryFlags()
            scheduleAutoSave()
        }
        _uiState.update { it.copy(cursorHudLabel = null) }
    }

    private fun wrapCoord(value: Int, size: Int, wrap: Boolean): Int {
        if (!wrap || size <= 0) return value
        return ((value % size) + size) % size
    }

    private fun computeShapePoints(
        st: Editor2DUiState,
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int
    ): List<Int> = when (st.activeTool) {
        CanvasTool.LINE -> PixelRasterizer.bresenhamLine(
            x0, y0, x1, y1, st.project.width, st.project.height, st.symmetry, st.brushSize, st.tileModeEnabled
        )
        CanvasTool.RECT -> PixelRasterizer.rectanglePoints(
            x0, y0, x1, y1, st.project.width, st.project.height, st.symmetry, st.shapeFilled, st.tileModeEnabled
        )
        CanvasTool.CIRCLE -> PixelRasterizer.ellipsePoints(
            x0, y0, x1, y1, st.project.width, st.project.height, st.symmetry, st.shapeFilled, st.tileModeEnabled
        )
        else -> emptyList()
    }

    private fun paintSegment(
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int,
        tool: CanvasTool = _uiState.value.activeTool,
        brushSize: Int = _uiState.value.brushSize
    ) {
        val st = _uiState.value
        val layer = st.project.frames
            .getOrNull(st.activeFrameIndex)?.layers
            ?.getOrNull(st.activeLayerIndex) ?: return

        val indices = PixelRasterizer.bresenhamLine(
            x0 = x0,
            y0 = y0,
            x1 = x1,
            y1 = y1,
            width = st.project.width,
            height = st.project.height,
            symmetry = st.symmetry,
            brushSize = brushSize,
            wrapCoordinates = st.tileModeEnabled,
            checkerOnly = (tool == CanvasTool.DITHER)
        )
        var changed = false
        for (idx in indices) {
            val current = layer.pixels[idx]
            if (layer.alphaLocked) {
                if (((current ushr 24) and 0xFF) < 16) continue
                if (tool == CanvasTool.ERASER) continue
            }
            val targetColor = when (tool) {
                CanvasTool.ERASER -> 0
                CanvasTool.SHADE -> {
                    if (idx in activeStrokeDeltas) continue
                    if (((current ushr 24) and 0xFF) < 16) continue
                    HueShiftRampGenerator.shiftTone(
                        current,
                        lighten = (st.shadeDirection == ShadeDirection.LIGHTEN)
                    )
                }
                else -> st.activeColor
            }
            if (current == targetColor) continue
            val existing = activeStrokeDeltas[idx]
            val original = existing?.oldColor ?: current
            activeStrokeDeltas[idx] = PixelDelta(idx, original, targetColor)
            layer.pixels[idx] = targetColor
            changed = true
        }
        if (changed) refreshBitmaps()
    }

    private fun applyPixelPerfectStep(px: Int, py: Int) {
        val last = rawStrokePath.lastOrNull()
        if (last == (px to py)) return
        rawStrokePath.add(px to py)
        if (rawStrokePath.size < 3) return
        val st = _uiState.value
        val w = st.project.width
        val h = st.project.height
        val layer = st.project.frames
            .getOrNull(st.activeFrameIndex)?.layers
            ?.getOrNull(st.activeLayerIndex) ?: return

        val c = rawStrokePath[rawStrokePath.size - 1]
        val b = rawStrokePath[rawStrokePath.size - 2]
        val a = rawStrokePath[rawStrokePath.size - 3]
        val isDiagonalAc = abs(c.first - a.first) == 1 && abs(c.second - a.second) == 1
        val isCornerB = (b.first == a.first && b.second == c.second) || (b.second == a.second && b.first == c.first)
        if (!isDiagonalAc || !isCornerB) return
        if (b.first !in 0 until w || b.second !in 0 until h) return
        val visitedBefore = (0 until rawStrokePath.size - 2).any { rawStrokePath[it] == b }
        if (visitedBefore) return

        val bIdx = b.second * w + b.first
        val delta = activeStrokeDeltas.remove(bIdx)
        if (delta != null) {
            layer.pixels[bIdx] = delta.oldColor
            rawStrokePath.removeAt(rawStrokePath.size - 2)
            refreshBitmaps()
        }
    }

    private fun resolveActiveStamp(activeColor: Int): PixelClipboard? {
        val preset = activeBuiltInStamp
        return preset?.toClipboard(activeColor) ?: customStamp
    }

    private fun stampAtPixel(px: Int, py: Int) {
        val st = _uiState.value
        val layer = st.project.frames
            .getOrNull(st.activeFrameIndex)?.layers
            ?.getOrNull(st.activeLayerIndex) ?: return
        val clip = resolveActiveStamp(st.activeColor) ?: return
        val rawDeltas = PixelRasterizer.stampClipboard(
            pixels = layer.pixels,
            canvasWidth = st.project.width,
            canvasHeight = st.project.height,
            centerX = px,
            centerY = py,
            stamp = clip,
            symmetry = st.symmetry,
            wrapCoordinates = st.tileModeEnabled
        )
        val deltas = if (layer.alphaLocked) {
            val kept = ArrayList<PixelDelta>(rawDeltas.size)
            for (d in rawDeltas) {
                if (((d.oldColor ushr 24) and 0xFF) < 16) {
                    layer.pixels[d.index] = d.oldColor
                } else {
                    kept.add(d)
                }
            }
            kept
        } else {
            rawDeltas
        }
        if (deltas.isNotEmpty()) {
            for (d in deltas) {
                val existing = activeStrokeDeltas[d.index]
                val original = existing?.oldColor ?: d.oldColor
                activeStrokeDeltas[d.index] = PixelDelta(d.index, original, d.newColor)
            }
            refreshBitmaps()
        }
    }

    fun undo() {
        val cmd = history.popUndo() ?: return
        val layer = _uiState.value.project.frames
            .getOrNull(cmd.frameIndex)?.layers
            ?.getOrNull(cmd.layerIndex) ?: return
        cmd.revert(layer.pixels)
        _uiState.update { it.copy(activeFrameIndex = cmd.frameIndex, activeLayerIndex = cmd.layerIndex) }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun redo() {
        val cmd = history.popRedo() ?: return
        val layer = _uiState.value.project.frames
            .getOrNull(cmd.frameIndex)?.layers
            ?.getOrNull(cmd.layerIndex) ?: return
        cmd.apply(layer.pixels)
        _uiState.update { it.copy(activeFrameIndex = cmd.frameIndex, activeLayerIndex = cmd.layerIndex) }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun selectFrame(index: Int) {
        if (index !in _uiState.value.project.frames.indices) return
        commitFloatingSelection()
        _uiState.update { it.copy(activeFrameIndex = index, activeLayerIndex = 0) }
        refreshBitmaps()
    }

    fun addFrame() {
        val st = _uiState.value
        val newLayer = PixelLayer(
            id = UUID.randomUUID().toString(),
            name = "Layer 1",
            pixels = IntArray(st.project.width * st.project.height)
        )
        val newFrame = SpriteFrame(
            id = UUID.randomUUID().toString(),
            name = "Frame ${st.project.frames.size + 1}",
            layers = listOf(newLayer)
        )
        val updatedFrames = st.project.frames + newFrame
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                activeFrameIndex = updatedFrames.lastIndex,
                activeLayerIndex = 0
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun duplicateFrame(index: Int = _uiState.value.activeFrameIndex) {
        val st = _uiState.value
        val source = st.project.frames.getOrNull(index) ?: return
        val copy = source.clone().copy(
            id = UUID.randomUUID().toString(),
            name = "Frame ${st.project.frames.size + 1}"
        )
        val updated = st.project.frames.toMutableList()
        updated.add(index + 1, copy)
        history.clear()
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updated),
                activeFrameIndex = index + 1,
                activeLayerIndex = 0,
                statusBanner = "Duplicated frame F${index + 1}"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun deleteFrame(index: Int = _uiState.value.activeFrameIndex) {
        val st = _uiState.value
        if (st.project.frames.size <= 1 || index !in st.project.frames.indices) return
        val updated = st.project.frames.toMutableList()
        updated.removeAt(index)
        val nextIdx = index.coerceAtMost(updated.lastIndex)
        val clampedTags = st.project.frameTags.mapNotNull { tag ->
            val from = tag.fromFrame.coerceIn(0, updated.lastIndex)
            val to = tag.toFrame.coerceIn(0, updated.lastIndex)
            if (from > to) null else tag.copy(fromFrame = from, toFrame = to)
        }
        history.clear()
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updated, frameTags = clampedTags),
                activeFrameIndex = nextIdx,
                activeLayerIndex = 0,
                statusBanner = "Removed frame"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun addFrameTag(name: String, fromFrame: Int, toFrame: Int, colorHex: Long = 0xFF38BDF8L) {
        val st = _uiState.value
        val maxIdx = st.project.frames.lastIndex.coerceAtLeast(0)
        val cleanName = name.trim().ifBlank { "Clip" }
        val start = fromFrame.coerceIn(0, maxIdx)
        val end = toFrame.coerceIn(start, maxIdx)
        val newTag = FrameTag(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            fromFrame = start,
            toFrame = end,
            colorHex = colorHex
        )
        val updatedTags = st.project.frameTags.filterNot { it.name.equals(cleanName, ignoreCase = true) } + newTag
        _uiState.update {
            it.copy(
                project = st.project.copy(frameTags = updatedTags),
                statusBanner = "Tagged $cleanName (F${start + 1}..F${end + 1})"
            )
        }
        scheduleAutoSave()
    }

    fun deleteFrameTag(tagId: String) {
        val st = _uiState.value
        val nextTags = st.project.frameTags.filterNot { it.id == tagId }
        _uiState.update {
            it.copy(
                project = st.project.copy(frameTags = nextTags),
                activeLoopTagId = if (it.activeLoopTagId == tagId) null else it.activeLoopTagId
            )
        }
        scheduleAutoSave()
    }

    fun selectFrameTag(tag: FrameTag) {
        val st = _uiState.value
        val target = tag.fromFrame.coerceIn(0, st.project.frames.lastIndex.coerceAtLeast(0))
        val nextLoopId = if (st.activeLoopTagId == tag.id) null else tag.id
        selectFrame(target)
        _uiState.update {
            it.copy(
                activeLoopTagId = nextLoopId,
                statusBanner = if (nextLoopId != null) {
                    "Loop Lock: '${tag.name}' (F${tag.fromFrame + 1}–F${tag.toFrame + 1})"
                } else {
                    "Jumped to '${tag.name}' (All frames loop)"
                }
            )
        }
    }

    fun selectLayer(layerIndex: Int) {
        val count = _uiState.value.project.frames.getOrNull(_uiState.value.activeFrameIndex)?.layers?.size ?: return
        if (layerIndex in 0 until count) {
            commitFloatingSelection()
            _uiState.update { it.copy(activeLayerIndex = layerIndex) }
        }
    }

    fun addLayer() {
        val st = _uiState.value
        val frame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        val newLayer = PixelLayer(
            id = UUID.randomUUID().toString(),
            name = "Layer ${frame.layers.size + 1}",
            pixels = IntArray(st.project.width * st.project.height)
        )
        val updatedFrames = st.project.frames.mapIndexed { idx, f ->
            if (idx == st.activeFrameIndex) f.copy(layers = f.layers + newLayer) else f
        }
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                activeLayerIndex = frame.layers.size
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun renameLayer(layerIndex: Int, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val st = _uiState.value
        val updatedFrames = st.project.frames.mapIndexed { fIdx, f ->
            if (fIdx != st.activeFrameIndex) f
            else f.copy(
                layers = f.layers.mapIndexed { lIdx, l ->
                    if (lIdx == layerIndex) l.copy(name = trimmed) else l
                }
            )
        }
        _uiState.update { it.copy(project = st.project.copy(frames = updatedFrames)) }
        scheduleAutoSave()
    }

    fun moveLayerUp(layerIndex: Int) {
        val st = _uiState.value
        val frame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        if (layerIndex >= frame.layers.lastIndex) return
        val mutable = frame.layers.toMutableList()
        val item = mutable.removeAt(layerIndex)
        mutable.add(layerIndex + 1, item)
        val updatedFrames = st.project.frames.mapIndexed { idx, f ->
            if (idx == st.activeFrameIndex) f.copy(layers = mutable) else f
        }
        history.clear()
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                activeLayerIndex = layerIndex + 1
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun moveLayerDown(layerIndex: Int) {
        val st = _uiState.value
        val frame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        if (layerIndex <= 0) return
        val mutable = frame.layers.toMutableList()
        val item = mutable.removeAt(layerIndex)
        mutable.add(layerIndex - 1, item)
        val updatedFrames = st.project.frames.mapIndexed { idx, f ->
            if (idx == st.activeFrameIndex) f.copy(layers = mutable) else f
        }
        history.clear()
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                activeLayerIndex = layerIndex - 1
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun deleteLayer(layerIndex: Int) {
        val st = _uiState.value
        val frame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        if (frame.layers.size <= 1 || layerIndex !in frame.layers.indices) return
        val mutable = frame.layers.toMutableList()
        mutable.removeAt(layerIndex)
        val updatedFrames = st.project.frames.mapIndexed { idx, f ->
            if (idx == st.activeFrameIndex) f.copy(layers = mutable) else f
        }
        history.clear()
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                activeLayerIndex = layerIndex.coerceAtMost(mutable.lastIndex),
                statusBanner = "Deleted layer"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun toggleLayerVisibility(layerIndex: Int) {
        val st = _uiState.value
        val updatedFrames = st.project.frames.mapIndexed { fIdx, f ->
            if (fIdx != st.activeFrameIndex) f
            else f.copy(
                layers = f.layers.mapIndexed { lIdx, l ->
                    if (lIdx == layerIndex) l.copy(visible = !l.visible) else l
                }
            )
        }
        _uiState.update { it.copy(project = st.project.copy(frames = updatedFrames)) }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun setLayerOpacity(layerIndex: Int, opacity: Float) {
        val st = _uiState.value
        val updatedFrames = st.project.frames.mapIndexed { fIdx, f ->
            if (fIdx != st.activeFrameIndex) f
            else f.copy(
                layers = f.layers.mapIndexed { lIdx, l ->
                    if (lIdx == layerIndex) l.copy(opacity = opacity.coerceIn(0f, 1f)) else l
                }
            )
        }
        _uiState.update { it.copy(project = st.project.copy(frames = updatedFrames)) }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun toggleLayerAlphaLock(layerIndex: Int) {
        val st = _uiState.value
        var nextState = false
        val updatedFrames = st.project.frames.mapIndexed { fIdx, f ->
            if (fIdx != st.activeFrameIndex) f
            else f.copy(
                layers = f.layers.mapIndexed { lIdx, l ->
                    if (lIdx == layerIndex) {
                        nextState = !l.alphaLocked
                        l.copy(alphaLocked = nextState)
                    } else l
                }
            )
        }
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                statusBanner = if (nextState) "Alpha Lock enabled on layer" else "Alpha Lock disabled"
            )
        }
        scheduleAutoSave()
    }

    fun setLayerBlendMode(layerIndex: Int, mode: LayerBlendMode) {
        val st = _uiState.value
        val updatedFrames = st.project.frames.mapIndexed { fIdx, f ->
            if (fIdx != st.activeFrameIndex) f
            else f.copy(
                layers = f.layers.mapIndexed { lIdx, l ->
                    if (lIdx == layerIndex) l.copy(blendMode = mode) else l
                }
            )
        }
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                statusBanner = "Layer blend: ${mode.label}"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun setLayerBayerPattern(layerIndex: Int, pattern: BayerPattern) {
        val st = _uiState.value
        val updatedFrames = st.project.frames.mapIndexed { fIdx, f ->
            if (fIdx != st.activeFrameIndex) f
            else f.copy(
                layers = f.layers.mapIndexed { lIdx, l ->
                    if (lIdx == layerIndex) l.copy(bayerPattern = pattern) else l
                }
            )
        }
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                statusBanner = if (pattern == BayerPattern.NONE) {
                    "Layer Bayer dithering disabled"
                } else {
                    "Layer Bayer ${pattern.label} dithering enabled"
                }
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun setLayerBayerSpread(layerIndex: Int, spread: Float) {
        val st = _uiState.value
        val clamped = spread.coerceIn(0f, 96f)
        val updatedFrames = st.project.frames.mapIndexed { fIdx, f ->
            if (fIdx != st.activeFrameIndex) f
            else f.copy(
                layers = f.layers.mapIndexed { lIdx, l ->
                    if (lIdx == layerIndex) l.copy(bayerSpread = clamped) else l
                }
            )
        }
        _uiState.update { it.copy(project = st.project.copy(frames = updatedFrames)) }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun cycleLayerBayerPattern(layerIndex: Int) {
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(layerIndex) ?: return
        val next = PaletteQuantizer.cycleBayerPattern(layer.bayerPattern, includeOff = false)
        setLayerBayerPattern(layerIndex, next)
    }

    fun setLayerBayerIntensity(layerIndex: Int, intensity: Float) {
        val spread = PaletteQuantizer.intensityToSpread(intensity)
        setLayerBayerSpread(layerIndex, spread)
    }

    fun exportLayerWithDither(layerIndex: Int, destUri: Uri) {
        val st = _uiState.value
        val layer = st.project.frames.getOrNull(st.activeFrameIndex)?.layers?.getOrNull(layerIndex) ?: return
        viewModelScope.launch {
            val intensity = (layer.bayerSpread / 96f).coerceIn(0f, 1f)
            val exportBmp = PaletteQuantizer.prepareDitheredLayerExport(
                layerPixels = layer.pixels,
                width = st.project.width,
                height = st.project.height,
                palette = st.project.palette,
                pattern = layer.bayerPattern,
                intensity = intensity
            )
            SafBundleExporter.exportLayerPng(getApplication(), destUri, exportBmp)
            exportBmp.recycle()
            val label = if (layer.bayerPattern == BayerPattern.NONE) "raw" else "Bayer ${layer.bayerPattern.label}"
            _uiState.update { it.copy(statusBanner = "Exported ${layer.name} ($label) PNG") }
        }
    }

    fun bakeLayerDithering(layerIndex: Int) {
        val st = _uiState.value
        val frame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        val layer = frame.layers.getOrNull(layerIndex) ?: return
        if (layer.bayerPattern == BayerPattern.NONE || st.project.palette.isEmpty()) return

        val dithered = PaletteQuantizer.applyBayerDitheringWithPattern(
            pixelBuffer = layer.pixels,
            width = st.project.width,
            height = st.project.height,
            palette = st.project.palette.toIntArray(),
            pattern = layer.bayerPattern,
            ditherSpread = layer.bayerSpread
        )

        val deltas = ArrayList<PixelDelta>()
        for (i in layer.pixels.indices) {
            if (layer.pixels[i] != dithered[i]) {
                deltas.add(PixelDelta(i, layer.pixels[i], dithered[i]))
                layer.pixels[i] = dithered[i]
            }
        }
        if (deltas.isNotEmpty()) {
            history.push(PixelStrokeCommand(st.activeFrameIndex, layerIndex, deltas))
        }

        val updatedFrames = st.project.frames.mapIndexed { fIdx, f ->
            if (fIdx != st.activeFrameIndex) f
            else f.copy(
                layers = f.layers.mapIndexed { lIdx, l ->
                    if (lIdx == layerIndex) l.copy(bayerPattern = BayerPattern.NONE) else l
                }
            )
        }
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                statusBanner = "Baked Bayer ${layer.bayerPattern.label} onto ${layer.name}"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun mergeLayerDown(layerIndex: Int) {
        val st = _uiState.value
        val frame = st.project.frames.getOrNull(st.activeFrameIndex) ?: return
        if (layerIndex <= 0 || layerIndex >= frame.layers.size) return

        val bottom = frame.layers[layerIndex - 1]
        val top = frame.layers[layerIndex]
        val mergedBitmap = PixelRasterizer.compositeLayers(
            layers = listOf(bottom, top),
            width = st.project.width,
            height = st.project.height,
            palette = st.project.palette
        )
        val mergedPixels = IntArray(st.project.width * st.project.height)
        mergedBitmap.getPixels(mergedPixels, 0, st.project.width, 0, 0, st.project.width, st.project.height)
        mergedBitmap.recycle()

        val updatedLayers = frame.layers.toMutableList()
        updatedLayers[layerIndex - 1] = bottom.copy(
            pixels = mergedPixels,
            visible = true,
            opacity = 1f,
            bayerPattern = BayerPattern.NONE
        )
        updatedLayers.removeAt(layerIndex)

        val updatedFrames = st.project.frames.mapIndexed { idx, f ->
            if (idx == st.activeFrameIndex) f.copy(layers = updatedLayers) else f
        }
        history.clear()
        _uiState.update {
            it.copy(
                project = st.project.copy(frames = updatedFrames),
                activeLayerIndex = layerIndex - 1,
                statusBanner = "Merged ${top.name} into ${bottom.name}"
            )
        }
        refreshBitmaps()
        scheduleAutoSave()
    }

    fun togglePlay() {
        val next = !_uiState.value.isPlaying
        _uiState.update { it.copy(isPlaying = next, playbackShakePx = 0) }
        playbackJob?.cancel()
        if (next) {
            playbackJob = viewModelScope.launch {
                var pingPongDir = 1
                while (_uiState.value.isPlaying) {
                    val st = _uiState.value
                    val count = st.project.frames.size.coerceAtLeast(1)
                    val activeTag = st.activeLoopTagId?.let { tid ->
                        st.project.frameTags.firstOrNull { it.id == tid }
                    }
                    val startIdx = activeTag?.fromFrame?.coerceIn(0, count - 1) ?: 0
                    val endIdx = activeTag?.toFrame?.coerceIn(startIdx, count - 1) ?: (count - 1)
                    val curFrame = st.project.frames.getOrNull(st.activeFrameIndex)
                    val curJuice = curFrame?.juice
                    if (curJuice != null) {
                        if (curJuice.sfxPreset != ChiptuneSfxPreset.NONE) {
                            ChiptuneSfxEngine.play(curJuice.sfxPreset)
                        }
                        if (curJuice.shakePx > 0) {
                            _uiState.update { it.copy(playbackShakePx = curJuice.shakePx) }
                        }
                    }
                    val defaultDelay = (1000L / st.project.fps.coerceAtLeast(1)).coerceAtLeast(25L)
                    val hitStopBonus = (curJuice?.hitStopMs ?: 0).coerceIn(0, 220).toLong()
                    val frameDelay = (curFrame?.customDurationMs?.toLong() ?: defaultDelay) + hitStopBonus
                    delay(frameDelay)
                    _uiState.update { cur ->
                        val nextFrame = if (endIdx <= startIdx) {
                            startIdx
                        } else if (cur.project.loopMode == PlaybackLoopMode.PING_PONG) {
                            var candidate = cur.activeFrameIndex + pingPongDir
                            if (candidate > endIdx) {
                                pingPongDir = -1
                                candidate = (endIdx - 1).coerceAtLeast(startIdx)
                            } else if (candidate < startIdx) {
                                pingPongDir = 1
                                candidate = (startIdx + 1).coerceAtMost(endIdx)
                            }
                            candidate
                        } else {
                            if (cur.activeFrameIndex < startIdx || cur.activeFrameIndex >= endIdx) startIdx
                            else cur.activeFrameIndex + 1
                        }
                        cur.copy(activeFrameIndex = nextFrame, playbackShakePx = 0)
                    }
                    refreshBitmaps()
                }
            }
        }
    }

    fun changeFps(fps: Int) {
        _uiState.update { it.copy(project = it.project.copy(fps = fps.coerceIn(1, 30))) }
        scheduleAutoSave()
    }

    fun buildAtlasPreviewBitmaps(): Triple<Bitmap, Bitmap, com.spriteforge.studio.engine.baker3d.SpriteAtlasMetadata> {
        val st = _uiState.value
        val (rawAtlas, meta) = if (st.tightTrimPack) {
            SpriteSheetPacker.packTrimmedProjectFrames(st.project)
        } else {
            SpriteSheetPacker.packProjectFrames(st.project)
        }
        val atlas = st.activeSkinSwapPreset?.let { preset ->
            PaletteSwapGenerator.recolorBitmap(rawAtlas, emptyMap(), preset).also { rawAtlas.recycle() }
        } ?: rawAtlas
        val normalMap = PixelArtProcessor.generatePixelNormalMap(atlas)
        return Triple(atlas, normalMap, meta)
    }

    fun exportProjectBundle(
        destUri: Uri,
        includeNormalMap: Boolean = false,
        includeSkinVariants: Boolean = false
    ) {
        viewModelScope.launch {
            val st = _uiState.value
            val (baseAtlas, meta) = if (st.tightTrimPack) {
                SpriteSheetPacker.packTrimmedProjectFrames(st.project)
            } else {
                SpriteSheetPacker.packProjectFrames(st.project)
            }
            val atlas = st.activeSkinSwapPreset?.let { preset ->
                PaletteSwapGenerator.recolorBitmap(baseAtlas, emptyMap(), preset)
            } ?: baseAtlas
            val normalBmp = if (includeNormalMap) {
                withContext(Dispatchers.Default) { PixelArtProcessor.generatePixelNormalMap(atlas) }
            } else null

            val variantSheets = LinkedHashMap<String, Bitmap>()
            if (includeSkinVariants) {
                withContext(Dispatchers.Default) {
                    val saved = st.project.swapVariants
                    if (saved.isNotEmpty()) {
                        saved.forEach { variant ->
                            val slug = variant.name.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                            variantSheets[slug] = PaletteSwapGenerator.recolorBitmap(baseAtlas, variant.colorMap)
                        }
                    } else {
                        listOf(
                            BuiltInSkinSwap.CRIMSON,
                            BuiltInSkinSwap.FROST,
                            BuiltInSkinSwap.TOXIC,
                            BuiltInSkinSwap.GOLD_BOSS
                        ).forEach { preset ->
                            variantSheets[preset.slug] = PaletteSwapGenerator.recolorBitmap(baseAtlas, emptyMap(), preset)
                        }
                    }
                }
            }
            if (baseAtlas !== atlas) {
                baseAtlas.recycle()
            }

            val flashBmp = if (st.includeHitFlashInZip) {
                withContext(Dispatchers.Default) { PixelArtProcessor.createSilhouetteFlashBitmap(atlas) }
            } else null

            val defaultDelay = (1000 / st.project.fps.coerceAtLeast(1)).coerceAtLeast(20)
            val durations = st.project.frames.map { it.customDurationMs ?: defaultDelay }
            SafBundleExporter.exportZipBundle(
                context = getApplication(),
                destUri = destUri,
                spriteSheet = atlas,
                atlasMetadata = meta,
                project = st.project,
                exportFormat = st.exportFormat,
                frameDurationsMs = durations,
                frameTags = st.project.frameTags,
                normalSheet = normalBmp,
                variantSheets = variantSheets,
                flashSheet = flashBmp,
                exportScale = st.exportScale
            )
            atlas.recycle()
            normalBmp?.recycle()
            flashBmp?.recycle()
            variantSheets.values.forEach { it.recycle() }
            val normalSuffix = if (includeNormalMap) " + _n.png" else ""
            val flashSuffix = if (st.includeHitFlashInZip) " + _flash" else ""
            val skinSuffix = if (variantSheets.isNotEmpty()) " + ${variantSheets.size} skins" else ""
            val scaleSuffix = if (st.exportScale != SpriteExportScale.SCALE_1X) " (${st.exportScale.label})" else ""
            _uiState.update { it.copy(statusBanner = "Exported PNG$normalSuffix$flashSuffix$skinSuffix$scaleSuffix + ${st.exportFormat.label} ZIP") }
        }
    }

    fun exportAnimatedGif(destUri: Uri, tagId: String? = null) {
        viewModelScope.launch {
            val st = _uiState.value
            val thumbs = st.frameThumbnails.ifEmpty { listOf(st.compositeBitmap) }
            val tag = tagId?.let { id -> st.project.frameTags.firstOrNull { it.id == id } }
            val start = tag?.fromFrame?.coerceIn(0, thumbs.lastIndex) ?: 0
            val end = tag?.toFrame?.coerceIn(start, thumbs.lastIndex) ?: thumbs.lastIndex
            val frames = thumbs.slice(start..end)
            val defaultDelay = (1000 / st.project.fps.coerceAtLeast(1)).coerceAtLeast(20)
            val delays = (start..end).map { idx -> st.project.frames.getOrNull(idx)?.customDurationMs ?: defaultDelay }
            SafBundleExporter.exportGifAnimationWithDelays(
                context = getApplication(),
                destUri = destUri,
                frames = frames,
                frameDelaysMs = delays,
                exportScale = st.exportScale
            )
            val label = tag?.name ?: "full"
            val scaleSuffix = if (st.exportScale != SpriteExportScale.SCALE_1X) " ${st.exportScale.label}" else ""
            _uiState.update { it.copy(statusBanner = "Exported ${frames.size}-frame $label$scaleSuffix GIF") }
        }
    }

    fun exportSpriteStripPng(destUri: Uri) {
        viewModelScope.launch {
            val st = _uiState.value
            val (atlas, _) = SpriteSheetPacker.packProjectFrames(st.project)
            SafBundleExporter.exportLayerPng(getApplication(), destUri, atlas)
            atlas.recycle()
            _uiState.update { it.copy(statusBanner = "Exported sprite strip PNG") }
        }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private fun refreshBitmaps() {
        val st = _uiState.value
        val frames = st.project.frames
        val activeSkin = st.activeSkinSwapPreset
        val thumbnails = frames.map { frame ->
            val raw = PixelRasterizer.compositeLayers(
                layers = frame.layers,
                width = st.project.width,
                height = st.project.height,
                palette = st.project.palette
            )
            if (activeSkin != null) {
                PaletteSwapGenerator.recolorBitmap(raw, emptyMap(), activeSkin).also { raw.recycle() }
            } else {
                raw
            }
        }
        val composite = thumbnails.getOrNull(st.activeFrameIndex) ?: return
        val syncedSettings = st.onionSkinSettings.copy(enabled = st.onionSkinEnabled)
        val (backGhosts, forwardGhosts) = OnionSkinRenderer.buildOnionGhosts(
            frames = frames,
            activeIndex = st.activeFrameIndex,
            width = st.project.width,
            height = st.project.height,
            settings = syncedSettings,
            palette = st.project.palette
        )

        _uiState.update {
            it.copy(
                compositeBitmap = composite,
                frameThumbnails = thumbnails,
                onionPrevBitmap = backGhosts.lastOrNull()?.bitmap,
                onionNextBitmap = forwardGhosts.lastOrNull()?.bitmap,
                onionBackwardGhosts = backGhosts,
                onionForwardGhosts = forwardGhosts,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                revisionTick = it.revisionTick + 1
            )
        }
    }

    private fun updateHistoryFlags() {
        _uiState.update { it.copy(canUndo = history.canUndo, canRedo = history.canRedo) }
    }

    private fun detectCornerHandle(px: Int, py: Int, rect: PixelSelectionRect): SelectDragMode? {
        if (rect.width < 2 && rect.height < 2) return null
        val left = rect.x
        val right = rect.x + rect.width - 1
        val top = rect.y
        val bottom = rect.y + rect.height - 1
        val tol = if (rect.width >= 6 && rect.height >= 6) 1 else 0
        return when {
            abs(px - left) <= tol && abs(py - top) <= tol -> SelectDragMode.RESIZE_NW
            abs(px - right) <= tol && abs(py - top) <= tol -> SelectDragMode.RESIZE_NE
            abs(px - left) <= tol && abs(py - bottom) <= tol -> SelectDragMode.RESIZE_SW
            abs(px - right) <= tol && abs(py - bottom) <= tol -> SelectDragMode.RESIZE_SE
            else -> null
        }
    }

    private fun createFloatingBitmap(clip: PixelClipboard): Bitmap {
        val bmp = Bitmap.createBitmap(clip.width.coerceAtLeast(1), clip.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        bmp.setPixels(clip.pixels, 0, clip.width, 0, 0, clip.width, clip.height)
        return bmp
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(400L)
            ProjectStorage.saveActiveProject(getApplication(), _uiState.value.project)
            val projects = ProjectStorage.listSavedProjects(getApplication())
            _uiState.update { it.copy(savedProjects = projects) }
        }
    }
}
