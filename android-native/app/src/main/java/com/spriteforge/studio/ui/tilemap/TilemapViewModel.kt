package com.spriteforge.studio.ui.tilemap

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spriteforge.studio.data.local.HudThemeSeed
import com.spriteforge.studio.data.local.ProjectStorage
import com.spriteforge.studio.data.local.StudioBridge
import com.spriteforge.studio.domain.model.FrameBox
import com.spriteforge.studio.domain.model.FrameJuiceEvent
import com.spriteforge.studio.engine.canvas2d.PixelRasterizer
import com.spriteforge.studio.engine.tilemap.AutoBiomeGenerator
import com.spriteforge.studio.engine.tilemap.AutoBiomeTheme
import com.spriteforge.studio.engine.tilemap.BossArchetypePreset
import com.spriteforge.studio.engine.tilemap.BossBehaviorCard
import com.spriteforge.studio.engine.tilemap.BossPatternConfig
import com.spriteforge.studio.engine.tilemap.Hd2dLightingEngine
import com.spriteforge.studio.engine.tilemap.LivingWeatherMode
import com.spriteforge.studio.engine.tilemap.PlayableHtml5Exporter
import com.spriteforge.studio.engine.tilemap.SavedMapData
import com.spriteforge.studio.engine.tilemap.SavedMapSummary
import com.spriteforge.studio.engine.tilemap.TilemapBuiltInPack
import com.spriteforge.studio.engine.tilemap.TilemapStorage
import com.spriteforge.studio.engine.tilemap.WorldMoodPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

data class TileBrushEntry(
    val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val bitmap: Bitmap,
    val isBuiltIn: Boolean
)

data class TilePlacement(
    val tileId: String,
    val rotationSteps: Int = 0,
    val autoMask: Int = -1, // 0..15 (N=1, E=2, S=4, W=8) when Auto-Tile is active
    val flipX: Boolean = false,
    val flipY: Boolean = false
)

enum class TileLayerKind(val label: String) {
    GROUND("Ground"),
    PROPS("Props"),
    OVERHEAD("Over"),
    OBJECTS("Obj"),
    COLLISION("Walls")
}

enum class TileToolMode(val label: String) {
    PAINT("Paint"),
    LINE("Line"),
    RECT("Rect"),
    BOX("Box"),
    FILL("Fill"),
    ERASE("Erase"),
    PICK("Pick"),
    SELECT("Select"),
    STAMP("Stamp")
}

enum class MapObjectType(val label: String, val badge: String, val argb: Long, val unique: Boolean) {
    HERO_SPAWN("Hero", "H", 0xFF34D399, true),
    BOSS_SPAWN("Boss", "B", 0xFFF43F5E, true),
    TORCH("Torch", "T", 0xFFFB923C, false),
    CHEST("Chest", "C", 0xFFFACC15, false),
    DOOR("Door", "D", 0xFF38BDF8, false),
    ENEMY("Enemy", "E", 0xFFC084FC, false),
    NPC("NPC", "N", 0xFFA3E635, false)
}

data class MapObjectPlacement(
    val id: String,
    val type: MapObjectType,
    val x: Int,
    val y: Int,
    val label: String = ""
)

data class MapStamp(
    val width: Int,
    val height: Int,
    val tiles: List<TilePlacement?>
)

private data class MapSnapshot(
    val gridWidth: Int,
    val gridHeight: Int,
    val groundCells: List<TilePlacement?>,
    val propCells: List<TilePlacement?>,
    val overheadCells: List<TilePlacement?>,
    val collisionCells: List<Boolean>,
    val objects: List<MapObjectPlacement>
)

data class TilemapUiState(
    val mapId: String = UUID.randomUUID().toString(),
    val mapName: String = "Untitled Map",
    val gridWidth: Int = 12,
    val gridHeight: Int = 12,
    val groundCells: List<TilePlacement?> = List(12 * 12) { null },
    val propCells: List<TilePlacement?> = List(12 * 12) { null },
    val overheadCells: List<TilePlacement?> = List(12 * 12) { null },
    val collisionCells: List<Boolean> = List(12 * 12) { false },
    val objects: List<MapObjectPlacement> = emptyList(),
    val activeLayer: TileLayerKind = TileLayerKind.GROUND,
    val showGround: Boolean = true,
    val showProps: Boolean = true,
    val showOverhead: Boolean = true,
    val showObjects: Boolean = true,
    val showCollision: Boolean = true,
    val autoTileEnabled: Boolean = true,
    val palette: List<TileBrushEntry> = emptyList(),
    val selectedTileId: String? = null,
    val brushRotationSteps: Int = 0,
    val brushFlipX: Boolean = false,
    val brushFlipY: Boolean = false,
    val mirrorX: Boolean = false,
    val mirrorY: Boolean = false,
    val scatterEnabled: Boolean = false,
    val scatterTileIds: Set<String> = emptySet(),
    val selectedObjectType: MapObjectType = MapObjectType.HERO_SPAWN,
    val activeStamp: MapStamp? = null,
    val toolMode: TileToolMode = TileToolMode.PAINT,
    val showGrid: Boolean = true,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val savedMaps: List<SavedMapSummary> = emptyList(),
    val isPlayTestMode: Boolean = false,
    val worldMood: WorldMoodPreset = WorldMoodPreset.TORCH_NIGHT,
    val hd2dTorchEnabled: Boolean = true,
    val hudTheme: HudThemeSeed? = null,
    val heroName: String = "Starter Knight",
    val heroWidth: Int = 16,
    val heroHeight: Int = 16,
    val heroBitmaps: List<Bitmap> = emptyList(),
    val heroAlbedos: List<IntArray> = emptyList(),
    val heroNormals: List<IntArray> = emptyList(),
    val heroJuiceEvents: List<FrameJuiceEvent?> = emptyList(),
    val heroBoxes: List<List<FrameBox>> = emptyList(),
    val heroDirections: Int = 1,
    val heroFrameDelayMs: Int = 140,
    val bossConfig: BossPatternConfig = BossPatternConfig(),
    val weatherMode: LivingWeatherMode = LivingWeatherMode.FIREFLIES,
    val livingTurfEnabled: Boolean = true,
    val isBusy: Boolean = false,
    val message: String? = null
) {
    val gridSize: Int get() = maxOf(gridWidth, gridHeight)
    val dimLabel: String get() = "${gridWidth}×${gridHeight}"
}

class TilemapViewModel(app: Application) : AndroidViewModel(app) {
    private val _uiState = MutableStateFlow(TilemapUiState())
    val uiState: StateFlow<TilemapUiState> = _uiState.asStateFlow()
    private var lastHeroRevision = 0L

    private val undoStack = ArrayDeque<MapSnapshot>()
    private val redoStack = ArrayDeque<MapSnapshot>()
    private val maxHistory = 40
    private var strokeSnapshotCaptured = false

    init {
        refreshPalette()
        refreshSavedMaps()
        val defaultHero = createStarterKnightFrames()
        val defaultAlbedos = defaultHero.map { bmp ->
            IntArray(bmp.width * bmp.height).also { arr ->
                bmp.getPixels(arr, 0, bmp.width, 0, 0, bmp.width, bmp.height)
            }
        }
        val defaultNormals = defaultAlbedos.map { px ->
            Hd2dLightingEngine.generateNormalMapFromPixels(16, 16, px)
        }
        _uiState.update {
            it.copy(
                heroBitmaps = defaultHero,
                heroWidth = 16,
                heroHeight = 16,
                heroAlbedos = defaultAlbedos,
                heroNormals = defaultNormals
            )
        }
        viewModelScope.launch {
            StudioBridge.playableHeroSeed.collect { seed ->
                if (seed != null && seed.revision > lastHeroRevision) {
                    lastHeroRevision = seed.revision
                    val (bmps, normals) = withContext(Dispatchers.Default) {
                        val bList = seed.framesPixels.map { px ->
                            Bitmap.createBitmap(px, seed.width, seed.height, Bitmap.Config.ARGB_8888)
                        }
                        val nList = if (seed.normalFramesPixels.size == seed.framesPixels.size) {
                            seed.normalFramesPixels
                        } else {
                            seed.framesPixels.map { px ->
                                Hd2dLightingEngine.generateNormalMapFromPixels(seed.width, seed.height, px)
                            }
                        }
                        bList to nList
                    }
                    _uiState.update { cur ->
                        cur.heroBitmaps.forEach { if (!it.isRecycled) it.recycle() }
                        cur.copy(
                            heroName = seed.name,
                            heroWidth = seed.width,
                            heroHeight = seed.height,
                            heroBitmaps = bmps,
                            heroAlbedos = seed.framesPixels,
                            heroNormals = normals,
                            heroJuiceEvents = seed.frameJuiceEvents,
                            heroBoxes = seed.frameBoxes,
                            heroDirections = seed.directions,
                            heroFrameDelayMs = seed.frameDelayMs,
                            message = "Test Stage Hero: ${seed.name}"
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            StudioBridge.sharedHudTheme.collect { hud ->
                if (hud != null) {
                    _uiState.update { it.copy(hudTheme = hud) }
                }
            }
        }
    }

    // ---- History (Undo / Redo) ----

    private fun captureSnapshot(st: TilemapUiState = _uiState.value): MapSnapshot = MapSnapshot(
        gridWidth = st.gridWidth,
        gridHeight = st.gridHeight,
        groundCells = st.groundCells,
        propCells = st.propCells,
        overheadCells = st.overheadCells,
        collisionCells = st.collisionCells,
        objects = st.objects
    )

    private fun pushUndoSnapshot(snapshot: MapSnapshot = captureSnapshot()) {
        if (undoStack.size >= maxHistory) undoStack.removeFirst()
        undoStack.addLast(snapshot)
        redoStack.clear()
        _uiState.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = false) }
    }

    fun beginGesture() {
        strokeSnapshotCaptured = false
    }

    fun endGesture() {
        strokeSnapshotCaptured = false
    }

    private fun ensureStrokeUndoRecorded() {
        if (!strokeSnapshotCaptured) {
            pushUndoSnapshot()
            strokeSnapshotCaptured = true
        }
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val current = captureSnapshot()
        val prev = undoStack.removeLast()
        if (redoStack.size >= maxHistory) redoStack.removeFirst()
        redoStack.addLast(current)
        _uiState.update {
            it.copy(
                gridWidth = prev.gridWidth,
                gridHeight = prev.gridHeight,
                groundCells = prev.groundCells,
                propCells = prev.propCells,
                overheadCells = prev.overheadCells,
                collisionCells = prev.collisionCells,
                objects = prev.objects,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                message = "Undo"
            )
        }
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val current = captureSnapshot()
        val next = redoStack.removeLast()
        if (undoStack.size >= maxHistory) undoStack.removeFirst()
        undoStack.addLast(current)
        _uiState.update {
            it.copy(
                gridWidth = next.gridWidth,
                gridHeight = next.gridHeight,
                groundCells = next.groundCells,
                propCells = next.propCells,
                overheadCells = next.overheadCells,
                collisionCells = next.collisionCells,
                objects = next.objects,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                message = "Redo"
            )
        }
    }

    // ---- Saved Maps (Local JSON library) ----

    fun refreshSavedMaps() {
        viewModelScope.launch {
            val list = TilemapStorage.listMaps(getApplication())
            _uiState.update { it.copy(savedMaps = list) }
        }
    }

    fun saveCurrentMap(nameInput: String) {
        val st = _uiState.value
        val cleanName = nameInput.trim().ifBlank { st.mapName.ifBlank { "Untitled Map" } }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val saved = TilemapStorage.saveMap(
                getApplication(),
                SavedMapData(
                    id = st.mapId,
                    name = cleanName,
                    gridWidth = st.gridWidth,
                    gridHeight = st.gridHeight,
                    groundCells = st.groundCells,
                    propCells = st.propCells,
                    overheadCells = st.overheadCells,
                    collisionCells = st.collisionCells,
                    objects = st.objects,
                    worldMood = st.worldMood,
                    weatherMode = st.weatherMode,
                    autoTileEnabled = st.autoTileEnabled,
                    hd2dTorchEnabled = st.hd2dTorchEnabled,
                    livingTurfEnabled = st.livingTurfEnabled,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            val list = TilemapStorage.listMaps(getApplication())
            _uiState.update {
                it.copy(
                    mapId = saved.id,
                    mapName = saved.name,
                    savedMaps = list,
                    isBusy = false,
                    message = "Saved \"${saved.name}\" (${saved.gridWidth}×${saved.gridHeight})"
                )
            }
        }
    }

    fun saveCurrentMapAsCopy(nameInput: String) {
        val st = _uiState.value
        val newId = UUID.randomUUID().toString()
        _uiState.update { it.copy(mapId = newId) }
        saveCurrentMap(nameInput.ifBlank { "${st.mapName} Copy" })
    }

    fun loadSavedMap(id: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val loaded = TilemapStorage.loadMap(getApplication(), id)
            if (loaded == null) {
                _uiState.update { it.copy(isBusy = false, message = "Could not load map") }
                return@launch
            }
            pushUndoSnapshot()
            _uiState.update {
                it.copy(
                    mapId = loaded.id,
                    mapName = loaded.name,
                    gridWidth = loaded.gridWidth,
                    gridHeight = loaded.gridHeight,
                    groundCells = loaded.groundCells,
                    propCells = loaded.propCells,
                    overheadCells = loaded.overheadCells,
                    collisionCells = loaded.collisionCells,
                    objects = loaded.objects,
                    worldMood = loaded.worldMood,
                    weatherMode = loaded.weatherMode,
                    autoTileEnabled = loaded.autoTileEnabled,
                    hd2dTorchEnabled = loaded.hd2dTorchEnabled,
                    livingTurfEnabled = loaded.livingTurfEnabled,
                    isBusy = false,
                    message = "Loaded \"${loaded.name}\" (${loaded.gridWidth}×${loaded.gridHeight})"
                )
            }
        }
    }

    fun deleteSavedMap(id: String) {
        viewModelScope.launch {
            TilemapStorage.deleteMap(getApplication(), id)
            val list = TilemapStorage.listMaps(getApplication())
            _uiState.update { it.copy(savedMaps = list, message = "Deleted saved map") }
        }
    }

    fun createNewMap(width: Int = 12, height: Int = 12) {
        val gw = width.coerceIn(8, 64)
        val gh = height.coerceIn(8, 64)
        val total = gw * gh
        pushUndoSnapshot()
        _uiState.update {
            it.copy(
                mapId = UUID.randomUUID().toString(),
                mapName = "Untitled Map",
                gridWidth = gw,
                gridHeight = gh,
                groundCells = List(total) { null },
                propCells = List(total) { null },
                overheadCells = List(total) { null },
                collisionCells = List(total) { false },
                objects = emptyList(),
                message = "New ${gw}×${gh} map"
            )
        }
    }

    // ---- Palette ----

    fun refreshPalette() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val loaded = withContext(Dispatchers.IO) {
                val app = getApplication<Application>()
                val entries = ArrayList<TileBrushEntry>()
                entries += TilemapBuiltInPack.createBuiltInTiles()

                val summaries = ProjectStorage.listSavedProjects(app)
                for (summary in summaries) {
                    val proj = ProjectStorage.loadProjectById(app, summary.id) ?: continue
                    val maxFrames = proj.frames.size.coerceAtMost(8)
                    for (frameIdx in 0 until maxFrames) {
                        val frame = proj.frames[frameIdx]
                        val bmp = PixelRasterizer.compositeLayers(
                            layers = frame.layers,
                            width = proj.width,
                            height = proj.height,
                            palette = proj.palette
                        )
                        if (hasOpaquePixels(bmp)) {
                            val label = if (proj.frames.size > 1) {
                                "${proj.name} #${frameIdx + 1}"
                            } else {
                                proj.name
                            }
                            entries += TileBrushEntry(
                                id = "proj_${proj.id}_$frameIdx",
                                name = label,
                                width = proj.width,
                                height = proj.height,
                                bitmap = bmp,
                                isBuiltIn = false
                            )
                        } else {
                            bmp.recycle()
                        }
                    }
                }
                entries
            }

            _uiState.update { st ->
                val prevSelected = st.selectedTileId
                val nextSelected = loaded.firstOrNull { it.id == prevSelected }?.id
                    ?: loaded.firstOrNull()?.id
                val existingBiomeTiles = st.palette.filter { it.id.startsWith("biome_") }
                val merged = existingBiomeTiles + loaded.filterNot { entry -> existingBiomeTiles.any { it.id == entry.id } }
                st.copy(
                    palette = merged,
                    selectedTileId = nextSelected,
                    isBusy = false
                )
            }
        }
    }

    // ---- Layer / Tool / Transform / Symmetry Controls ----

    fun selectActiveLayer(layer: TileLayerKind) {
        _uiState.update { st ->
            val nextTool = if (layer == TileLayerKind.OBJECTS &&
                st.toolMode !in setOf(TileToolMode.PAINT, TileToolMode.ERASE, TileToolMode.PICK)
            ) TileToolMode.PAINT else st.toolMode
            st.copy(activeLayer = layer, toolMode = nextTool)
        }
    }

    fun toggleLayerVisibility(layer: TileLayerKind) {
        _uiState.update { st ->
            when (layer) {
                TileLayerKind.GROUND -> st.copy(showGround = !st.showGround)
                TileLayerKind.PROPS -> st.copy(showProps = !st.showProps)
                TileLayerKind.OVERHEAD -> st.copy(showOverhead = !st.showOverhead)
                TileLayerKind.OBJECTS -> st.copy(showObjects = !st.showObjects)
                TileLayerKind.COLLISION -> st.copy(showCollision = !st.showCollision)
            }
        }
    }

    fun toggleAutoTile() {
        _uiState.update { st ->
            val next = !st.autoTileEnabled
            st.copy(
                autoTileEnabled = next,
                message = if (next) "4-Bit Auto-Tile edge bevels On" else "4-Bit Auto-Tile Off"
            )
        }
    }

    fun selectTile(tileId: String) {
        _uiState.update { st ->
            if (st.scatterEnabled) {
                val nextSet = if (tileId in st.scatterTileIds) {
                    st.scatterTileIds - tileId
                } else {
                    st.scatterTileIds + tileId
                }
                st.copy(
                    selectedTileId = tileId,
                    scatterTileIds = if (nextSet.isEmpty()) setOf(tileId) else nextSet,
                    toolMode = if (st.toolMode == TileToolMode.ERASE || st.toolMode == TileToolMode.PICK) {
                        TileToolMode.PAINT
                    } else st.toolMode
                )
            } else {
                st.copy(
                    selectedTileId = tileId,
                    toolMode = if (st.toolMode in setOf(TileToolMode.ERASE, TileToolMode.PICK, TileToolMode.STAMP, TileToolMode.SELECT)) {
                        TileToolMode.PAINT
                    } else st.toolMode
                )
            }
        }
    }

    fun selectTool(mode: TileToolMode) {
        _uiState.update { st ->
            if (mode == TileToolMode.STAMP && st.activeStamp == null) {
                st.copy(message = "Use Select to drag and copy a stamp first")
            } else {
                st.copy(toolMode = mode)
            }
        }
    }

    fun selectObjectType(type: MapObjectType) {
        _uiState.update {
            it.copy(
                selectedObjectType = type,
                activeLayer = TileLayerKind.OBJECTS,
                toolMode = TileToolMode.PAINT
            )
        }
    }

    fun rotateBrush90() {
        _uiState.update { st -> st.copy(brushRotationSteps = (st.brushRotationSteps + 1) and 3) }
    }

    fun toggleBrushFlipX() {
        _uiState.update { st ->
            val next = !st.brushFlipX
            st.copy(brushFlipX = next, message = if (next) "Brush Flip H On" else "Brush Flip H Off")
        }
    }

    fun toggleBrushFlipY() {
        _uiState.update { st ->
            val next = !st.brushFlipY
            st.copy(brushFlipY = next, message = if (next) "Brush Flip V On" else "Brush Flip V Off")
        }
    }

    fun toggleMirrorX() {
        _uiState.update { st ->
            val next = !st.mirrorX
            st.copy(mirrorX = next, message = if (next) "Mirror X symmetry On" else "Mirror X Off")
        }
    }

    fun toggleMirrorY() {
        _uiState.update { st ->
            val next = !st.mirrorY
            st.copy(mirrorY = next, message = if (next) "Mirror Y symmetry On" else "Mirror Y Off")
        }
    }

    fun toggleScatterMode() {
        _uiState.update { st ->
            val next = !st.scatterEnabled
            val seedSet = if (next && st.scatterTileIds.isEmpty() && st.selectedTileId != null) {
                setOf(st.selectedTileId)
            } else st.scatterTileIds
            st.copy(
                scatterEnabled = next,
                scatterTileIds = seedSet,
                message = if (next) "Scatter ON — tap tiles to add to random mix" else "Scatter Off"
            )
        }
    }

    fun toggleGrid() {
        _uiState.update { it.copy(showGrid = !it.showGrid) }
    }

    fun clearActiveStamp() {
        _uiState.update {
            it.copy(
                activeStamp = null,
                toolMode = if (it.toolMode == TileToolMode.STAMP) TileToolMode.PAINT else it.toolMode
            )
        }
    }

    // ---- Quick Auto-Collision ----

    fun autoMarkSelectedTileSolid() {
        val st = _uiState.value
        val tileId = st.selectedTileId ?: run {
            _uiState.update { it.copy(message = "Select a tile first") }
            return
        }
        val gw = st.gridWidth
        val gh = st.gridHeight
        var count = 0
        val mutable = st.collisionCells.toMutableList()
        for (i in 0 until gw * gh) {
            if (st.groundCells.getOrNull(i)?.tileId == tileId ||
                st.propCells.getOrNull(i)?.tileId == tileId
            ) {
                if (!mutable[i]) {
                    mutable[i] = true
                    count++
                }
            }
        }
        if (count == 0) {
            _uiState.update { it.copy(message = "No new cells matched selected tile") }
            return
        }
        pushUndoSnapshot()
        val tileName = st.palette.firstOrNull { it.id == tileId }?.name ?: "tile"
        _uiState.update {
            it.copy(
                collisionCells = mutable,
                showCollision = true,
                message = "Marked $count $tileName cells solid"
            )
        }
    }

    fun autoMarkSuggestedSolids() {
        val st = _uiState.value
        val solidIds = TilemapBuiltInPack.solidSuggestionIds
        val gw = st.gridWidth
        val gh = st.gridHeight
        val mutable = st.collisionCells.toMutableList()
        var count = 0
        for (i in 0 until gw * gh) {
            val gId = st.groundCells.getOrNull(i)?.tileId
            val pId = st.propCells.getOrNull(i)?.tileId
            if ((gId != null && gId in solidIds) || (pId != null && pId in solidIds)) {
                if (!mutable[i]) {
                    mutable[i] = true
                    count++
                }
            }
        }
        if (count == 0) {
            _uiState.update { it.copy(message = "All walls/water/rocks already marked solid") }
            return
        }
        pushUndoSnapshot()
        _uiState.update {
            it.copy(
                collisionCells = mutable,
                showCollision = true,
                message = "Auto-walled $count solid tiles"
            )
        }
    }

    fun clearCollisionLayer() {
        val st = _uiState.value
        if (st.collisionCells.none { it }) return
        pushUndoSnapshot()
        _uiState.update {
            it.copy(
                collisionCells = List(st.gridWidth * st.gridHeight) { false },
                message = "Cleared collision walls"
            )
        }
    }

    // ---- Stage / Mood / Boss Controls ----

    fun togglePlayTestMode() {
        _uiState.update { st ->
            val next = !st.isPlayTestMode
            st.copy(
                isPlayTestMode = next,
                message = if (next) "HD-2D Play Stage (${st.heroName})" else "Returned to Tilemap Editor"
            )
        }
    }

    fun selectWorldMood(mood: WorldMoodPreset) {
        _uiState.update { it.copy(worldMood = mood, message = "World Mood: ${mood.label}") }
    }

    fun toggleHd2dTorch() {
        _uiState.update { st ->
            val next = !st.hd2dTorchEnabled
            st.copy(
                hd2dTorchEnabled = next,
                message = if (next) "HD-2D Dynamic Torchlight On" else "HD-2D Torchlight Off"
            )
        }
    }

    fun selectWeatherMode(mode: LivingWeatherMode) {
        _uiState.update { it.copy(weatherMode = mode, message = "Living Weather: ${mode.label}") }
    }

    fun toggleLivingTurf() {
        _uiState.update { st ->
            val next = !st.livingTurfEnabled
            st.copy(
                livingTurfEnabled = next,
                message = if (next) "Interactive Grass & Water Ripples On" else "Living Turf Off"
            )
        }
    }

    fun selectBossArchetype(archetype: BossArchetypePreset) {
        _uiState.update { st ->
            st.copy(
                bossConfig = st.bossConfig.copy(
                    archetype = archetype,
                    cards = archetype.defaultCards,
                    phase2Enrage = archetype.defaultPhase2Enrage
                ),
                message = "Boss AI: ${archetype.label} (${archetype.maxHp} HP)"
            )
        }
    }

    fun cycleBossCard(index: Int) {
        _uiState.update { st ->
            val curCards = st.bossConfig.cards.toMutableList()
            if (index !in curCards.indices) return@update st
            val nextCard = curCards[index].next()
            curCards[index] = nextCard
            st.copy(
                bossConfig = st.bossConfig.copy(cards = curCards),
                message = "Pattern #${index + 1}: ${nextCard.label}"
            )
        }
    }

    fun addBossCard() {
        _uiState.update { st ->
            val cur = st.bossConfig.cards
            if (cur.size >= 6) return@update st
            val appended = cur + BossBehaviorCard.DASH_LUNGE
            st.copy(
                bossConfig = st.bossConfig.copy(cards = appended),
                message = "Added Pattern Card #${appended.size}"
            )
        }
    }

    fun removeLastBossCard() {
        _uiState.update { st ->
            val cur = st.bossConfig.cards
            if (cur.size <= 1) return@update st
            st.copy(
                bossConfig = st.bossConfig.copy(cards = cur.dropLast(1)),
                message = "Removed last Pattern Card"
            )
        }
    }

    fun togglePhase2Enrage() {
        _uiState.update { st ->
            val next = !st.bossConfig.phase2Enrage
            st.copy(
                bossConfig = st.bossConfig.copy(phase2Enrage = next),
                message = if (next) "Boss Phase 2 Enrage On" else "Boss Phase 2 Enrage Off"
            )
        }
    }

    fun toggleSelectedSpriteAsBoss() {
        _uiState.update { st ->
            val selectedId = st.selectedTileId ?: return@update st
            val nextId = if (st.bossConfig.bossSpriteTileId == selectedId) null else selectedId
            val name = st.palette.firstOrNull { it.id == selectedId }?.name ?: "Sprite"
            st.copy(
                bossConfig = st.bossConfig.copy(bossSpriteTileId = nextId),
                message = if (nextId != null) "Boss Sprite set to $name" else "Boss uses procedural pixel boss"
            )
        }
    }

    // ---- Biomes ----

    fun applyBiomeTheme(theme: AutoBiomeTheme) {
        val st = _uiState.value
        pushUndoSnapshot()
        viewModelScope.launch {
            val pack = withContext(Dispatchers.Default) {
                AutoBiomeGenerator.synthesizeBiomeFromTheme(theme, st.gridWidth, st.gridHeight)
            }
            val newIds = pack.generatedTiles.map { it.id }.toSet()
            val mergedPalette = pack.generatedTiles + st.palette.filterNot { it.id in newIds }
            _uiState.update { cur ->
                cur.copy(
                    palette = mergedPalette,
                    selectedTileId = pack.generatedTiles.firstOrNull()?.id ?: cur.selectedTileId,
                    groundCells = pack.groundCells,
                    propCells = pack.propCells,
                    overheadCells = pack.overheadCells.ifEmpty { List(cur.gridWidth * cur.gridHeight) { null } },
                    collisionCells = pack.collisionCells,
                    objects = pack.objects,
                    autoTileEnabled = true,
                    toolMode = TileToolMode.PAINT,
                    message = "Auto-Biome: ${theme.label} (${pack.generatedTiles.size} tiles)"
                )
            }
        }
    }

    fun synthesizeBiomeFromSelectedTile() {
        val st = _uiState.value
        val seedTile = st.palette.firstOrNull { it.id == st.selectedTileId }
        if (seedTile == null) {
            _uiState.update { it.copy(message = "Select a tile first to grow a biome from it") }
            return
        }
        pushUndoSnapshot()
        viewModelScope.launch {
            val pack = withContext(Dispatchers.Default) {
                AutoBiomeGenerator.synthesizeBiomeFromSeedBitmap(seedTile.name, seedTile.bitmap, st.gridWidth, st.gridHeight)
            }
            val newIds = pack.generatedTiles.map { it.id }.toSet()
            val mergedPalette = pack.generatedTiles + st.palette.filterNot { it.id in newIds }
            _uiState.update { cur ->
                cur.copy(
                    palette = mergedPalette,
                    selectedTileId = pack.generatedTiles.firstOrNull()?.id ?: cur.selectedTileId,
                    groundCells = pack.groundCells,
                    propCells = pack.propCells,
                    overheadCells = pack.overheadCells.ifEmpty { List(cur.gridWidth * cur.gridHeight) { null } },
                    collisionCells = pack.collisionCells,
                    objects = pack.objects,
                    autoTileEnabled = true,
                    toolMode = TileToolMode.PAINT,
                    message = "Grew Auto-Biome from ${seedTile.name}"
                )
            }
        }
    }

    // ---- Grid Resize & Clear ----

    fun setGridDimensions(newWidth: Int, newHeight: Int) {
        val nw = newWidth.coerceIn(8, 64)
        val nh = newHeight.coerceIn(8, 64)
        val st = _uiState.value
        if (st.gridWidth == nw && st.gridHeight == nh) return
        pushUndoSnapshot()
        _uiState.update { cur ->
            val ow = cur.gridWidth
            val oh = cur.gridHeight
            val total = nw * nh
            val nextGround = MutableList<TilePlacement?>(total) { null }
            val nextProps = MutableList<TilePlacement?>(total) { null }
            val nextOverhead = MutableList<TilePlacement?>(total) { null }
            val nextCol = MutableList(total) { false }
            val copyW = min(ow, nw)
            val copyH = min(oh, nh)
            for (y in 0 until copyH) {
                for (x in 0 until copyW) {
                    val srcIdx = y * ow + x
                    val dstIdx = y * nw + x
                    nextGround[dstIdx] = cur.groundCells.getOrNull(srcIdx)
                    nextProps[dstIdx] = cur.propCells.getOrNull(srcIdx)
                    nextOverhead[dstIdx] = cur.overheadCells.getOrNull(srcIdx)
                    nextCol[dstIdx] = cur.collisionCells.getOrNull(srcIdx) ?: false
                }
            }
            val keptObjects = cur.objects.filter { it.x in 0 until nw && it.y in 0 until nh }
            cur.copy(
                gridWidth = nw,
                gridHeight = nh,
                groundCells = nextGround,
                propCells = nextProps,
                overheadCells = nextOverhead,
                collisionCells = nextCol,
                objects = keptObjects,
                message = "Tilemap grid: ${nw}×${nh}"
            )
        }
    }

    fun setGridSize(newSize: Int) = setGridDimensions(newSize, newSize)

    fun clearMap() {
        val st = _uiState.value
        val hasAnything = st.groundCells.any { it != null } ||
            st.propCells.any { it != null } ||
            st.overheadCells.any { it != null } ||
            st.collisionCells.any { it } ||
            st.objects.isNotEmpty()
        if (!hasAnything) return
        pushUndoSnapshot()
        val total = st.gridWidth * st.gridHeight
        _uiState.update { cur ->
            cur.copy(
                groundCells = List(total) { null },
                propCells = List(total) { null },
                overheadCells = List(total) { null },
                collisionCells = List(total) { false },
                objects = emptyList(),
                message = "Cleared all tilemap layers"
            )
        }
    }

    // ---- Drawing & Symmetry Helpers ----

    private fun mirroredCoords(x: Int, y: Int, gw: Int, gh: Int, mirX: Boolean, mirY: Boolean): List<Pair<Int, Int>> {
        val pts = LinkedHashSet<Pair<Int, Int>>(4)
        pts.add(x to y)
        if (mirX) pts.add((gw - 1 - x) to y)
        if (mirY) pts.add(x to (gh - 1 - y))
        if (mirX && mirY) pts.add((gw - 1 - x) to (gh - 1 - y))
        return pts.filter { it.first in 0 until gw && it.second in 0 until gh }
    }

    private fun pickBrushTileId(st: TilemapUiState): String? {
        if (st.scatterEnabled && st.scatterTileIds.isNotEmpty()) {
            val list = st.scatterTileIds.toList()
            return list[Random.nextInt(list.size)]
        }
        return st.selectedTileId
    }

    private fun currentTileLayerList(st: TilemapUiState): List<TilePlacement?> = when (st.activeLayer) {
        TileLayerKind.GROUND -> st.groundCells
        TileLayerKind.PROPS -> st.propCells
        TileLayerKind.OVERHEAD -> st.overheadCells
        else -> st.groundCells
    }

    private fun applyTileLayer(st: TilemapUiState, updated: List<TilePlacement?>): TilemapUiState = when (st.activeLayer) {
        TileLayerKind.GROUND -> st.copy(groundCells = updated)
        TileLayerKind.PROPS -> st.copy(propCells = updated)
        TileLayerKind.OVERHEAD -> st.copy(overheadCells = updated)
        else -> st
    }

    fun interactWithCell(x: Int, y: Int, isDrag: Boolean = false, forceErase: Boolean = false) {
        val st = _uiState.value
        val gw = st.gridWidth
        val gh = st.gridHeight
        if (x !in 0 until gw || y !in 0 until gh) return
        val effectiveMode = if (forceErase) TileToolMode.ERASE else st.toolMode

        if (st.activeLayer == TileLayerKind.OBJECTS) {
            interactObjectsLayer(x, y, effectiveMode)
            return
        }

        if (st.activeLayer == TileLayerKind.COLLISION) {
            interactCollisionLayer(x, y, gw, gh, isDrag, effectiveMode)
            return
        }

        when (effectiveMode) {
            TileToolMode.PAINT -> {
                val targets = mirroredCoords(x, y, gw, gh, st.mirrorX, st.mirrorY)
                val currentList = currentTileLayerList(st)
                val mutable = currentList.toMutableList()
                var changed = false
                for ((tx, ty) in targets) {
                    val brushId = pickBrushTileId(st) ?: continue
                    val flipXMir = if (st.mirrorX && tx != x) !st.brushFlipX else st.brushFlipX
                    val flipYMir = if (st.mirrorY && ty != y) !st.brushFlipY else st.brushFlipY
                    val placement = TilePlacement(
                        tileId = brushId,
                        rotationSteps = st.brushRotationSteps and 3,
                        autoMask = if (st.autoTileEnabled) 0 else -1,
                        flipX = flipXMir,
                        flipY = flipYMir
                    )
                    val idx = ty * gw + tx
                    val cur = mutable[idx]
                    val same = cur?.tileId == placement.tileId &&
                        cur.rotationSteps == placement.rotationSteps &&
                        cur.flipX == placement.flipX &&
                        cur.flipY == placement.flipY &&
                        (cur.autoMask >= 0) == (placement.autoMask >= 0)
                    if (!same || st.scatterEnabled && !isDrag) {
                        if (!changed) ensureStrokeUndoRecorded()
                        mutable[idx] = placement
                        if (st.autoTileEnabled) recomputeAutoMasksAround(mutable, gw, gh, tx, ty)
                        changed = true
                    }
                }
                if (changed) _uiState.update { cur -> applyTileLayer(cur, mutable) }
            }

            TileToolMode.ERASE -> {
                val targets = mirroredCoords(x, y, gw, gh, st.mirrorX, st.mirrorY)
                val currentList = currentTileLayerList(st)
                val mutable = currentList.toMutableList()
                var changed = false
                for ((tx, ty) in targets) {
                    val idx = ty * gw + tx
                    if (mutable[idx] != null) {
                        if (!changed) ensureStrokeUndoRecorded()
                        mutable[idx] = null
                        if (st.autoTileEnabled) recomputeAutoMasksAround(mutable, gw, gh, tx, ty)
                        changed = true
                    }
                }
                if (changed) _uiState.update { cur -> applyTileLayer(cur, mutable) }
            }

            TileToolMode.FILL -> {
                if (isDrag) return
                val brushId = pickBrushTileId(st) ?: return
                val currentList = currentTileLayerList(st)
                val startIdx = y * gw + x
                val targetTileId = currentList[startIdx]?.tileId
                if (!st.scatterEnabled &&
                    targetTileId == brushId &&
                    currentList[startIdx]?.rotationSteps == (st.brushRotationSteps and 3) &&
                    currentList[startIdx]?.flipX == st.brushFlipX &&
                    currentList[startIdx]?.flipY == st.brushFlipY
                ) return

                ensureStrokeUndoRecorded()
                val mutable = currentList.toMutableList()
                val queue = ArrayDeque<Int>()
                val visited = BooleanArray(gw * gh)
                queue.addLast(startIdx)
                visited[startIdx] = true
                while (queue.isNotEmpty()) {
                    val curIdx = queue.removeFirst()
                    val chosenId = if (st.scatterEnabled && st.scatterTileIds.isNotEmpty()) {
                        val list = st.scatterTileIds.toList()
                        list[Random.nextInt(list.size)]
                    } else brushId
                    mutable[curIdx] = TilePlacement(
                        tileId = chosenId,
                        rotationSteps = st.brushRotationSteps and 3,
                        autoMask = if (st.autoTileEnabled) 0 else -1,
                        flipX = st.brushFlipX,
                        flipY = st.brushFlipY
                    )
                    val cx = curIdx % gw
                    val cy = curIdx / gw
                    if (cx > 0 && !visited[curIdx - 1] && mutable[curIdx - 1]?.tileId == targetTileId) {
                        visited[curIdx - 1] = true; queue.addLast(curIdx - 1)
                    }
                    if (cx < gw - 1 && !visited[curIdx + 1] && mutable[curIdx + 1]?.tileId == targetTileId) {
                        visited[curIdx + 1] = true; queue.addLast(curIdx + 1)
                    }
                    if (cy > 0 && !visited[curIdx - gw] && mutable[curIdx - gw]?.tileId == targetTileId) {
                        visited[curIdx - gw] = true; queue.addLast(curIdx - gw)
                    }
                    if (cy < gh - 1 && !visited[curIdx + gw] && mutable[curIdx + gw]?.tileId == targetTileId) {
                        visited[curIdx + gw] = true; queue.addLast(curIdx + gw)
                    }
                }
                if (st.autoTileEnabled) recomputeAllAutoMasks(mutable, gw, gh)
                _uiState.update { cur -> applyTileLayer(cur, mutable) }
            }

            TileToolMode.PICK -> {
                if (isDrag) return
                val picked = currentTileLayerList(st).getOrNull(y * gw + x) ?: return
                _uiState.update {
                    it.copy(
                        selectedTileId = picked.tileId,
                        brushRotationSteps = picked.rotationSteps and 3,
                        brushFlipX = picked.flipX,
                        brushFlipY = picked.flipY,
                        toolMode = TileToolMode.PAINT,
                        message = "Picked tile (${picked.rotationSteps * 90}°)"
                    )
                }
            }

            TileToolMode.STAMP -> {
                if (isDrag) return
                val stamp = st.activeStamp ?: return
                ensureStrokeUndoRecorded()
                val mutable = currentTileLayerList(st).toMutableList()
                for (sy in 0 until stamp.height) {
                    for (sx in 0 until stamp.width) {
                        val tx = x + sx
                        val ty = y + sy
                        if (tx !in 0 until gw || ty !in 0 until gh) continue
                        val tile = stamp.tiles.getOrNull(sy * stamp.width + sx) ?: continue
                        mutable[ty * gw + tx] = tile
                    }
                }
                if (st.autoTileEnabled) recomputeAllAutoMasks(mutable, gw, gh)
                _uiState.update { cur -> applyTileLayer(cur, mutable) }
            }

            else -> Unit // LINE, RECT, BOX, SELECT commit on drag release
        }
    }

    fun commitShape(
        mode: TileToolMode,
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int
    ) {
        val st = _uiState.value
        val gw = st.gridWidth
        val gh = st.gridHeight
        val sx0 = x0.coerceIn(0, gw - 1)
        val sy0 = y0.coerceIn(0, gh - 1)
        val sx1 = x1.coerceIn(0, gw - 1)
        val sy1 = y1.coerceIn(0, gh - 1)

        if (mode == TileToolMode.SELECT) {
            if (st.activeLayer == TileLayerKind.COLLISION || st.activeLayer == TileLayerKind.OBJECTS) return
            val minX = min(sx0, sx1)
            val maxX = max(sx0, sx1)
            val minY = min(sy0, sy1)
            val maxY = max(sy0, sy1)
            val sw = maxX - minX + 1
            val sh = maxY - minY + 1
            val layer = currentTileLayerList(st)
            val copied = MutableList<TilePlacement?>(sw * sh) { null }
            var nonNull = 0
            for (dy in 0 until sh) {
                for (dx in 0 until sw) {
                    val cell = layer.getOrNull((minY + dy) * gw + (minX + dx))
                    copied[dy * sw + dx] = cell
                    if (cell != null) nonNull++
                }
            }
            if (nonNull == 0) {
                _uiState.update { it.copy(message = "Selection is empty") }
                return
            }
            _uiState.update {
                it.copy(
                    activeStamp = MapStamp(sw, sh, copied),
                    toolMode = TileToolMode.STAMP,
                    message = "Copied ${sw}×${sh} stamp — tap map to paste"
                )
            }
            return
        }

        val cells = computeShapeCells(mode, sx0, sy0, sx1, sy1)
        if (cells.isEmpty()) return

        if (st.activeLayer == TileLayerKind.COLLISION) {
            pushUndoSnapshot()
            val mutable = st.collisionCells.toMutableList()
            for ((cx, cy) in cells) {
                for ((tx, ty) in mirroredCoords(cx, cy, gw, gh, st.mirrorX, st.mirrorY)) {
                    mutable[ty * gw + tx] = true
                }
            }
            _uiState.update { it.copy(collisionCells = mutable, showCollision = true) }
            return
        }

        if (st.activeLayer == TileLayerKind.OBJECTS) return
        if (pickBrushTileId(st) == null) return

        pushUndoSnapshot()
        val mutable = currentTileLayerList(st).toMutableList()
        for ((cx, cy) in cells) {
            for ((tx, ty) in mirroredCoords(cx, cy, gw, gh, st.mirrorX, st.mirrorY)) {
                val chosen = pickBrushTileId(st) ?: continue
                val flipXMir = if (st.mirrorX && tx != cx) !st.brushFlipX else st.brushFlipX
                val flipYMir = if (st.mirrorY && ty != cy) !st.brushFlipY else st.brushFlipY
                mutable[ty * gw + tx] = TilePlacement(
                    tileId = chosen,
                    rotationSteps = st.brushRotationSteps and 3,
                    autoMask = if (st.autoTileEnabled) 0 else -1,
                    flipX = flipXMir,
                    flipY = flipYMir
                )
            }
        }
        if (st.autoTileEnabled) recomputeAllAutoMasks(mutable, gw, gh)
        _uiState.update { cur -> applyTileLayer(cur, mutable) }
    }

    private fun interactObjectsLayer(x: Int, y: Int, effectiveMode: TileToolMode) {
        val st = _uiState.value
        when (effectiveMode) {
            TileToolMode.ERASE -> {
                if (st.objects.none { it.x == x && it.y == y }) return
                ensureStrokeUndoRecorded()
                _uiState.update { cur ->
                    cur.copy(objects = cur.objects.filterNot { it.x == x && it.y == y })
                }
            }
            TileToolMode.PICK -> {
                val hit = st.objects.lastOrNull { it.x == x && it.y == y } ?: return
                _uiState.update {
                    it.copy(
                        selectedObjectType = hit.type,
                        toolMode = TileToolMode.PAINT,
                        message = "Picked ${hit.type.label} object"
                    )
                }
            }
            TileToolMode.PAINT -> {
                val type = st.selectedObjectType
                val existingAtSpot = st.objects.firstOrNull { it.x == x && it.y == y && it.type == type }
                if (existingAtSpot != null) return
                ensureStrokeUndoRecorded()
                val next = st.objects.toMutableList()
                if (type.unique) {
                    next.removeAll { it.type == type }
                } else {
                    next.removeAll { it.x == x && it.y == y && it.type == type }
                }
                next.add(MapObjectPlacement(UUID.randomUUID().toString(), type, x, y, type.label))
                _uiState.update { cur ->
                    cur.copy(
                        objects = next,
                        showObjects = true,
                        message = "Placed ${type.label} at ($x, $y)"
                    )
                }
            }
            else -> Unit
        }
    }

    private fun interactCollisionLayer(x: Int, y: Int, gw: Int, gh: Int, isDrag: Boolean, effectiveMode: TileToolMode) {
        val st = _uiState.value
        val curList = st.collisionCells
        val idx = y * gw + x
        when (effectiveMode) {
            TileToolMode.PAINT -> {
                val targets = mirroredCoords(x, y, gw, gh, st.mirrorX, st.mirrorY)
                val mutable = curList.toMutableList()
                var changed = false
                for ((tx, ty) in targets) {
                    val ti = ty * gw + tx
                    if (!mutable[ti]) {
                        if (!changed) ensureStrokeUndoRecorded()
                        mutable[ti] = true
                        changed = true
                    }
                }
                if (changed) _uiState.update { it.copy(collisionCells = mutable, showCollision = true) }
            }
            TileToolMode.ERASE -> {
                val targets = mirroredCoords(x, y, gw, gh, st.mirrorX, st.mirrorY)
                val mutable = curList.toMutableList()
                var changed = false
                for ((tx, ty) in targets) {
                    val ti = ty * gw + tx
                    if (mutable[ti]) {
                        if (!changed) ensureStrokeUndoRecorded()
                        mutable[ti] = false
                        changed = true
                    }
                }
                if (changed) _uiState.update { it.copy(collisionCells = mutable) }
            }
            TileToolMode.FILL -> {
                if (isDrag) return
                ensureStrokeUndoRecorded()
                val targetVal = curList[idx]
                val nextVal = !targetVal
                val mutable = curList.toMutableList()
                val queue = ArrayDeque<Int>()
                val visited = BooleanArray(gw * gh)
                queue.addLast(idx)
                visited[idx] = true
                while (queue.isNotEmpty()) {
                    val cur = queue.removeFirst()
                    mutable[cur] = nextVal
                    val cx = cur % gw
                    val cy = cur / gw
                    if (cx > 0 && !visited[cur - 1] && mutable[cur - 1] == targetVal) {
                        visited[cur - 1] = true; queue.addLast(cur - 1)
                    }
                    if (cx < gw - 1 && !visited[cur + 1] && mutable[cur + 1] == targetVal) {
                        visited[cur + 1] = true; queue.addLast(cur + 1)
                    }
                    if (cy > 0 && !visited[cur - gw] && mutable[cur - gw] == targetVal) {
                        visited[cur - gw] = true; queue.addLast(cur - gw)
                    }
                    if (cy < gh - 1 && !visited[cur + gw] && mutable[cur + gw] == targetVal) {
                        visited[cur + gw] = true; queue.addLast(cur + gw)
                    }
                }
                _uiState.update { it.copy(collisionCells = mutable, showCollision = true) }
            }
            TileToolMode.PICK -> {
                val msg = if (curList[idx]) "Collision cell: SOLID" else "Collision cell: OPEN"
                _uiState.update { it.copy(message = msg) }
            }
            else -> Unit
        }
    }

    private fun recomputeAllAutoMasks(list: MutableList<TilePlacement?>, gw: Int, gh: Int) {
        for (py in 0 until gh) {
            for (px in 0 until gw) {
                recomputeCellMask(list, gw, gh, px, py)
            }
        }
    }

    private fun recomputeAutoMasksAround(list: MutableList<TilePlacement?>, gw: Int, gh: Int, cx: Int, cy: Int) {
        val coords = arrayOf(cx to cy, cx to (cy - 1), (cx + 1) to cy, cx to (cy + 1), (cx - 1) to cy)
        for ((px, py) in coords) {
            if (px in 0 until gw && py in 0 until gh) {
                recomputeCellMask(list, gw, gh, px, py)
            }
        }
    }

    private fun recomputeCellMask(list: MutableList<TilePlacement?>, gw: Int, gh: Int, x: Int, y: Int) {
        val idx = y * gw + x
        val cell = list[idx] ?: return
        if (cell.autoMask < 0) return
        var mask = 0
        if (y > 0 && list[(y - 1) * gw + x]?.tileId == cell.tileId) mask = mask or 1
        if (x < gw - 1 && list[y * gw + (x + 1)]?.tileId == cell.tileId) mask = mask or 2
        if (y < gh - 1 && list[(y + 1) * gw + x]?.tileId == cell.tileId) mask = mask or 4
        if (x > 0 && list[y * gw + (x - 1)]?.tileId == cell.tileId) mask = mask or 8
        list[idx] = cell.copy(autoMask = mask)
    }

    // ---- Exporters (PNG, JSON, Tiled TMX, Godot 4 TSCN, ZIP, Playable HTML5) ----

    private fun safeExportCellPx(st: TilemapUiState): Int {
        val raw = (st.palette.maxOfOrNull { max(it.width, it.height) } ?: 16).coerceIn(16, 64)
        val maxDim = max(st.gridWidth, st.gridHeight)
        return when {
            maxDim >= 48 -> raw.coerceAtMost(24)
            maxDim >= 28 -> raw.coerceAtMost(32)
            else -> raw
        }
    }

    fun exportMapPng(destUri: Uri) {
        val st = _uiState.value
        val paletteMap = st.palette.associateBy { it.id }
        val cellPx = safeExportCellPx(st)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            runCatching {
                val outBmp = withContext(Dispatchers.Default) {
                    renderCompositeMapBitmap(st.gridWidth, st.gridHeight, cellPx, st.groundCells, st.propCells, st.overheadCells, paletteMap)
                }
                withContext(Dispatchers.IO) {
                    val stream = getApplication<Application>().contentResolver.openOutputStream(destUri)
                        ?: error("Could not open SAF output stream")
                    BufferedOutputStream(stream).use { out ->
                        outBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                }
                val w = outBmp.width
                val h = outBmp.height
                outBmp.recycle()
                "${w}×${h}px"
            }.onSuccess { dims ->
                _uiState.update { it.copy(isBusy = false, message = "Exported layered tilemap PNG ($dims)") }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, message = err.message ?: "Tilemap PNG export failed") }
            }
        }
    }

    fun exportMapJson(destUri: Uri) {
        val st = _uiState.value
        val cellPx = safeExportCellPx(st)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            runCatching {
                val jsonText = withContext(Dispatchers.Default) {
                    buildTilemapJson(st.gridWidth, st.gridHeight, cellPx, st.groundCells, st.propCells, st.overheadCells, st.collisionCells, st.objects, st.palette)
                }
                withContext(Dispatchers.IO) {
                    val stream = getApplication<Application>().contentResolver.openOutputStream(destUri)
                        ?: error("Could not open SAF output stream")
                    BufferedOutputStream(stream).use { out -> out.write(jsonText.toByteArray(Charsets.UTF_8)) }
                }
            }.onSuccess {
                _uiState.update { it.copy(isBusy = false, message = "Exported multi-layer JSON (${st.dimLabel})") }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, message = err.message ?: "Tilemap JSON export failed") }
            }
        }
    }

    fun exportMapTmx(destUri: Uri) {
        val st = _uiState.value
        val cellPx = safeExportCellPx(st)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            runCatching {
                val tmxText = withContext(Dispatchers.Default) {
                    buildTmxXml(st.gridWidth, st.gridHeight, cellPx, st.groundCells, st.propCells, st.overheadCells, st.collisionCells, st.objects, st.palette)
                }
                withContext(Dispatchers.IO) {
                    val stream = getApplication<Application>().contentResolver.openOutputStream(destUri)
                        ?: error("Could not open SAF output stream")
                    BufferedOutputStream(stream).use { out -> out.write(tmxText.toByteArray(Charsets.UTF_8)) }
                }
            }.onSuccess {
                _uiState.update { it.copy(isBusy = false, message = "Exported Tiled .TMX (${st.dimLabel})") }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, message = err.message ?: "TMX export failed") }
            }
        }
    }

    fun exportMapGodotTscn(destUri: Uri) {
        val st = _uiState.value
        val cellPx = safeExportCellPx(st)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            runCatching {
                val tscnText = withContext(Dispatchers.Default) {
                    buildGodotTscn(st.gridWidth, st.gridHeight, cellPx, st.groundCells, st.propCells, st.overheadCells, st.collisionCells, st.objects, st.palette, st.heroName)
                }
                withContext(Dispatchers.IO) {
                    val stream = getApplication<Application>().contentResolver.openOutputStream(destUri)
                        ?: error("Could not open SAF output stream")
                    BufferedOutputStream(stream).use { out -> out.write(tscnText.toByteArray(Charsets.UTF_8)) }
                }
            }.onSuccess {
                _uiState.update { it.copy(isBusy = false, message = "Exported Godot 4 .TSCN scene (${st.dimLabel})") }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, message = err.message ?: "Godot .tscn export failed") }
            }
        }
    }

    fun exportMapBundleZip(destUri: Uri) {
        val st = _uiState.value
        val paletteMap = st.palette.associateBy { it.id }
        val cellPx = safeExportCellPx(st)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            runCatching {
                withContext(Dispatchers.IO) {
                    val outBmp = renderCompositeMapBitmap(st.gridWidth, st.gridHeight, cellPx, st.groundCells, st.propCells, st.overheadCells, paletteMap)
                    val moodBmp = Hd2dLightingEngine.applyMoodShiftToBitmap(outBmp, st.worldMood)
                    val jsonText = buildTilemapJson(st.gridWidth, st.gridHeight, cellPx, st.groundCells, st.propCells, st.overheadCells, st.collisionCells, st.objects, st.palette)
                    val tmxText = buildTmxXml(st.gridWidth, st.gridHeight, cellPx, st.groundCells, st.propCells, st.overheadCells, st.collisionCells, st.objects, st.palette)
                    val tscnText = buildGodotTscn(st.gridWidth, st.gridHeight, cellPx, st.groundCells, st.propCells, st.overheadCells, st.collisionCells, st.objects, st.palette, st.heroName)

                    val stream = getApplication<Application>().contentResolver.openOutputStream(destUri)
                        ?: error("Could not open SAF output stream")
                    ZipOutputStream(BufferedOutputStream(stream)).use { zip ->
                        zip.putNextEntry(ZipEntry("tilemap.png"))
                        outBmp.compress(Bitmap.CompressFormat.PNG, 100, zip)
                        zip.closeEntry()

                        if (st.worldMood != WorldMoodPreset.DAYLIGHT) {
                            zip.putNextEntry(ZipEntry("tilemap_${st.worldMood.name.lowercase()}.png"))
                            moodBmp.compress(Bitmap.CompressFormat.PNG, 100, zip)
                            zip.closeEntry()
                        }

                        zip.putNextEntry(ZipEntry("tilemap.json"))
                        zip.write(jsonText.toByteArray(Charsets.UTF_8))
                        zip.closeEntry()

                        zip.putNextEntry(ZipEntry("tilemap.tmx"))
                        zip.write(tmxText.toByteArray(Charsets.UTF_8))
                        zip.closeEntry()

                        zip.putNextEntry(ZipEntry("tilemap.tscn"))
                        zip.write(tscnText.toByteArray(Charsets.UTF_8))
                        zip.closeEntry()

                        val htmlGame = PlayableHtml5Exporter.generateHtml(
                            title = "${st.heroName} Stage",
                            gridSize = st.gridWidth,
                            gridHeight = st.gridHeight,
                            groundCells = st.groundCells,
                            propCells = st.propCells,
                            overheadCells = st.overheadCells,
                            collisionCells = st.collisionCells,
                            objects = st.objects,
                            palette = st.palette,
                            worldMood = st.worldMood,
                            hd2dTorchEnabled = st.hd2dTorchEnabled,
                            heroName = st.heroName,
                            heroFrames = st.heroBitmaps,
                            heroDirections = st.heroDirections,
                            heroFrameDelayMs = st.heroFrameDelayMs,
                            bossConfig = st.bossConfig,
                            weatherMode = st.weatherMode,
                            livingTurfEnabled = st.livingTurfEnabled
                        )
                        zip.putNextEntry(ZipEntry("playable_game.html"))
                        zip.write(htmlGame.toByteArray(Charsets.UTF_8))
                        zip.closeEntry()

                        st.palette.forEach { entry ->
                            val safeId = entry.id.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                            zip.putNextEntry(ZipEntry("tiles/$safeId.png"))
                            entry.bitmap.compress(Bitmap.CompressFormat.PNG, 100, zip)
                            zip.closeEntry()
                        }
                    }
                    outBmp.recycle()
                    moodBmp.recycle()
                }
            }.onSuccess {
                _uiState.update { it.copy(isBusy = false, message = "Exported Tilemap ZIP (+ playable_game.html & ${st.palette.size} tiles)") }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, message = err.message ?: "Tilemap ZIP export failed") }
            }
        }
    }

    fun exportPlayableHtml5(destUri: Uri) {
        val st = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            runCatching {
                val htmlText = withContext(Dispatchers.Default) {
                    PlayableHtml5Exporter.generateHtml(
                        title = "${st.heroName} vs ${st.bossConfig.archetype.label}",
                        gridSize = st.gridWidth,
                        gridHeight = st.gridHeight,
                        groundCells = st.groundCells,
                        propCells = st.propCells,
                        overheadCells = st.overheadCells,
                        collisionCells = st.collisionCells,
                        objects = st.objects,
                        palette = st.palette,
                        worldMood = st.worldMood,
                        hd2dTorchEnabled = st.hd2dTorchEnabled,
                        heroName = st.heroName,
                        heroFrames = st.heroBitmaps,
                        heroDirections = st.heroDirections,
                        heroFrameDelayMs = st.heroFrameDelayMs,
                        bossConfig = st.bossConfig,
                        weatherMode = st.weatherMode,
                        livingTurfEnabled = st.livingTurfEnabled
                    )
                }
                withContext(Dispatchers.IO) {
                    val stream = getApplication<Application>().contentResolver.openOutputStream(destUri)
                        ?: error("Could not open SAF output stream")
                    BufferedOutputStream(stream).use { out -> out.write(htmlText.toByteArray(Charsets.UTF_8)) }
                }
            }.onSuccess {
                _uiState.update { it.copy(isBusy = false, message = "Exported Playable HTML5 Game (${st.bossConfig.archetype.label})") }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, message = err.message ?: "HTML5 Game export failed") }
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    private fun renderCompositeMapBitmap(
        gridWidth: Int,
        gridHeight: Int,
        cellPx: Int,
        groundCells: List<TilePlacement?>,
        propCells: List<TilePlacement?>,
        overheadCells: List<TilePlacement?>,
        paletteMap: Map<String, TileBrushEntry>
    ): Bitmap {
        val outW = gridWidth * cellPx
        val outH = gridHeight * cellPx
        val outPixels = IntArray(outW * outH)
        val cachedTilePixels = HashMap<String, IntArray>()

        fun compositeLayer(layerCells: List<TilePlacement?>) {
            for (gy in 0 until gridHeight) {
                for (gx in 0 until gridWidth) {
                    val cell = layerCells.getOrNull(gy * gridWidth + gx) ?: continue
                    val brush = paletteMap[cell.tileId] ?: continue
                    val srcPx = cachedTilePixels.getOrPut(brush.id) {
                        IntArray(brush.width * brush.height).also { arr ->
                            brush.bitmap.getPixels(arr, 0, brush.width, 0, 0, brush.width, brush.height)
                        }
                    }
                    val rot = cell.rotationSteps and 3
                    val bw = brush.width
                    val bh = brush.height
                    val baseX = gx * cellPx
                    val baseY = gy * cellPx

                    for (py in 0 until cellPx) {
                        val rawNy = (py * bh) / cellPx
                        for (px in 0 until cellPx) {
                            val rawNx = (px * bw) / cellPx
                            // Inverse rotation first, then flip
                            var rx: Int
                            var ry: Int
                            when (rot) {
                                1 -> {
                                    rx = rawNy.coerceIn(0, bw - 1)
                                    ry = (bh - 1 - rawNx).coerceIn(0, bh - 1)
                                }
                                2 -> {
                                    rx = (bw - 1 - rawNx).coerceIn(0, bw - 1)
                                    ry = (bh - 1 - rawNy).coerceIn(0, bh - 1)
                                }
                                3 -> {
                                    rx = (bw - 1 - rawNy).coerceIn(0, bw - 1)
                                    ry = rawNx.coerceIn(0, bh - 1)
                                }
                                else -> {
                                    rx = rawNx.coerceIn(0, bw - 1)
                                    ry = rawNy.coerceIn(0, bh - 1)
                                }
                            }
                            if (cell.flipX) rx = (bw - 1 - rx).coerceIn(0, bw - 1)
                            if (cell.flipY) ry = (bh - 1 - ry).coerceIn(0, bh - 1)
                            var c = srcPx[ry * bw + rx]
                            val a = Color.alpha(c)
                            if (a >= 16) {
                                val mask = cell.autoMask
                                if (mask >= 0) {
                                    val exposedTop = (mask and 1) == 0 && py == 0
                                    val exposedLeft = (mask and 8) == 0 && px == 0
                                    val exposedBottom = (mask and 4) == 0 && py == cellPx - 1
                                    val exposedRight = (mask and 2) == 0 && px == cellPx - 1
                                    if (exposedTop || exposedLeft) {
                                        c = blendBevel(c, Color.WHITE, 0.28f)
                                    } else if (exposedBottom || exposedRight) {
                                        c = blendBevel(c, Color.BLACK, 0.32f)
                                    }
                                }
                                outPixels[(baseY + py) * outW + (baseX + px)] = c
                            }
                        }
                    }
                }
            }
        }

        compositeLayer(groundCells)
        compositeLayer(propCells)
        compositeLayer(overheadCells)
        return Bitmap.createBitmap(outPixels, outW, outH, Bitmap.Config.ARGB_8888)
    }

    private fun blendBevel(src: Int, tint: Int, amount: Float): Int {
        val a = Color.alpha(src)
        val r = (Color.red(src) * (1f - amount) + Color.red(tint) * amount).toInt().coerceIn(0, 255)
        val g = (Color.green(src) * (1f - amount) + Color.green(tint) * amount).toInt().coerceIn(0, 255)
        val b = (Color.blue(src) * (1f - amount) + Color.blue(tint) * amount).toInt().coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }

    private fun buildTilemapJson(
        gridWidth: Int,
        gridHeight: Int,
        cellPx: Int,
        groundCells: List<TilePlacement?>,
        propCells: List<TilePlacement?>,
        overheadCells: List<TilePlacement?>,
        collisionCells: List<Boolean>,
        objects: List<MapObjectPlacement>,
        palette: List<TileBrushEntry>
    ): String {
        val paletteJson = JSONArray()
        palette.forEach { entry ->
            paletteJson.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("name", entry.name)
                    put("width", entry.width)
                    put("height", entry.height)
                    put("builtIn", entry.isBuiltIn)
                }
            )
        }

        fun encodeTileLayer(cells: List<TilePlacement?>): JSONArray {
            val arr = JSONArray()
            for (y in 0 until gridHeight) {
                for (x in 0 until gridWidth) {
                    val cell = cells.getOrNull(y * gridWidth + x) ?: continue
                    arr.put(
                        JSONObject().apply {
                            put("x", x)
                            put("y", y)
                            put("tileId", cell.tileId)
                            put("rotationDeg", (cell.rotationSteps and 3) * 90)
                            if (cell.flipX) put("flipX", true)
                            if (cell.flipY) put("flipY", true)
                            if (cell.autoMask >= 0) put("autoTileMask", cell.autoMask)
                        }
                    )
                }
            }
            return arr
        }

        val collisionRows = JSONArray()
        for (y in 0 until gridHeight) {
            val row = JSONArray()
            for (x in 0 until gridWidth) {
                row.put(if (collisionCells.getOrNull(y * gridWidth + x) == true) 1 else 0)
            }
            collisionRows.put(row)
        }

        val objectsJson = JSONArray()
        objects.forEach { obj ->
            objectsJson.put(
                JSONObject().apply {
                    put("id", obj.id)
                    put("type", obj.type.name)
                    put("x", obj.x)
                    put("y", obj.y)
                    if (obj.label.isNotBlank()) put("label", obj.label)
                }
            )
        }

        return JSONObject().apply {
            put("app", "ShilpyPix Native Studio")
            put("gridWidth", gridWidth)
            put("gridHeight", gridHeight)
            put("tileSizePx", cellPx)
            put("palette", paletteJson)
            put("groundPlacements", encodeTileLayer(groundCells))
            put("propPlacements", encodeTileLayer(propCells))
            put("overheadPlacements", encodeTileLayer(overheadCells))
            put("collisionGrid", collisionRows)
            put("objects", objectsJson)
        }.toString(2)
    }

    private fun buildTmxXml(
        gridWidth: Int,
        gridHeight: Int,
        cellPx: Int,
        groundCells: List<TilePlacement?>,
        propCells: List<TilePlacement?>,
        overheadCells: List<TilePlacement?>,
        collisionCells: List<Boolean>,
        objects: List<MapObjectPlacement>,
        palette: List<TileBrushEntry>
    ): String {
        val gidByTileId = palette.mapIndexed { index, entry -> entry.id to (index + 1L) }.toMap()
        val collisionGid = palette.size + 1L

        fun toTmxGid(placement: TilePlacement?): Long {
            if (placement == null) return 0L
            val baseGid = gidByTileId[placement.tileId] ?: return 0L
            // Compose flip first, then clockwise rotation in 2D basis vectors, then match Tiled (D, V, H)
            fun rot(v: Pair<Int, Int>, steps: Int): Pair<Int, Int> = when (steps and 3) {
                1 -> -v.second to v.first
                2 -> -v.first to -v.second
                3 -> v.second to -v.first
                else -> v
            }
            val u0 = if (placement.flipX) (-1 to 0) else (1 to 0)
            val v0 = if (placement.flipY) (0 to -1) else (0 to 1)
            val u = rot(u0, placement.rotationSteps)
            val v = rot(v0, placement.rotationSteps)
            var flags = 0L
            for (mask in 0..7) {
                val h = (mask and 1) != 0
                val vr = (mask and 2) != 0
                val d = (mask and 4) != 0
                // Tiled applies D (swap x,y), then H, then V
                var tu = 1 to 0
                var tv = 0 to 1
                if (d) { tu = tu.second to tu.first; tv = tv.second to tv.first }
                if (h) { tu = -tu.first to tu.second; tv = -tv.first to tv.second }
                if (vr) { tu = tu.first to -tu.second; tv = tv.first to -tv.second }
                if (tu == u && tv == v) {
                    if (h) flags = flags or 0x80000000L
                    if (vr) flags = flags or 0x40000000L
                    if (d) flags = flags or 0x20000000L
                    break
                }
            }
            return baseGid or flags
        }

        fun formatCsv(values: List<Long>): String {
            val sb = StringBuilder()
            for (y in 0 until gridHeight) {
                for (x in 0 until gridWidth) {
                    val idx = y * gridWidth + x
                    sb.append(values[idx])
                    if (idx < values.lastIndex) sb.append(",")
                }
                sb.append("\n")
            }
            return sb.toString()
        }

        val total = gridWidth * gridHeight
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<map version=\"1.10\" tiledversion=\"1.10.2\" orientation=\"orthogonal\" renderorder=\"right-down\" width=\"$gridWidth\" height=\"$gridHeight\" tilewidth=\"$cellPx\" tileheight=\"$cellPx\" infinite=\"0\" nextlayerid=\"6\" nextobjectid=\"${objects.size + 1}\">\n")
        sb.append(" <tileset firstgid=\"1\" name=\"ShilpyPixPalette\" tilewidth=\"$cellPx\" tileheight=\"$cellPx\" tilecount=\"${palette.size + 1}\" columns=\"${(palette.size + 1).coerceAtLeast(1)}\">\n")
        palette.forEachIndexed { idx, entry ->
            val safeName = entry.name.replace("\"", "'").replace("&", "&amp;")
            sb.append("  <tile id=\"$idx\" type=\"$safeName\"/>\n")
        }
        sb.append("  <tile id=\"${palette.size}\" type=\"CollisionSolid\"/>\n")
        sb.append(" </tileset>\n")

        sb.append(" <layer id=\"1\" name=\"Ground\" width=\"$gridWidth\" height=\"$gridHeight\">\n  <data encoding=\"csv\">\n")
        sb.append(formatCsv((0 until total).map { toTmxGid(groundCells.getOrNull(it)) }))
        sb.append("  </data>\n </layer>\n")

        sb.append(" <layer id=\"2\" name=\"Props\" width=\"$gridWidth\" height=\"$gridHeight\">\n  <data encoding=\"csv\">\n")
        sb.append(formatCsv((0 until total).map { toTmxGid(propCells.getOrNull(it)) }))
        sb.append("  </data>\n </layer>\n")

        sb.append(" <layer id=\"3\" name=\"Overhead\" width=\"$gridWidth\" height=\"$gridHeight\">\n  <data encoding=\"csv\">\n")
        sb.append(formatCsv((0 until total).map { toTmxGid(overheadCells.getOrNull(it)) }))
        sb.append("  </data>\n </layer>\n")

        sb.append(" <layer id=\"4\" name=\"Collision\" width=\"$gridWidth\" height=\"$gridHeight\">\n  <data encoding=\"csv\">\n")
        sb.append(formatCsv((0 until total).map { if (collisionCells.getOrNull(it) == true) collisionGid else 0L }))
        sb.append("  </data>\n </layer>\n")

        sb.append(" <objectgroup id=\"5\" name=\"Objects\">\n")
        objects.forEachIndexed { idx, obj ->
            val safeLabel = obj.label.ifBlank { obj.type.label }.replace("\"", "'").replace("&", "&amp;")
            sb.append("  <object id=\"${idx + 1}\" name=\"$safeLabel\" type=\"${obj.type.name}\" x=\"${obj.x * cellPx}\" y=\"${obj.y * cellPx}\" width=\"$cellPx\" height=\"$cellPx\"/>\n")
        }
        sb.append(" </objectgroup>\n")
        sb.append("</map>\n")
        return sb.toString()
    }

    private fun buildGodotTscn(
        gridWidth: Int,
        gridHeight: Int,
        cellPx: Int,
        groundCells: List<TilePlacement?>,
        propCells: List<TilePlacement?>,
        overheadCells: List<TilePlacement?>,
        collisionCells: List<Boolean>,
        objects: List<MapObjectPlacement>,
        palette: List<TileBrushEntry>,
        heroName: String
    ): String {
        val idByTile = palette.mapIndexed { idx, entry -> entry.id to idx }.toMap()
        val sb = StringBuilder()
        sb.append("[gd_scene format=3]\n\n")
        sb.append("[sub_resource type=\"TileSet\" id=\"TileSet_shilpypix\"]\n")
        sb.append("tile_size = Vector2i($cellPx, $cellPx)\n\n")

        sb.append("[node name=\"ShilpyPixStage\" type=\"Node2D\"]\n")
        sb.append("metadata/grid_width = $gridWidth\n")
        sb.append("metadata/grid_height = $gridHeight\n")
        sb.append("metadata/tile_size_px = $cellPx\n")
        sb.append("metadata/palette_count = ${palette.size}\n\n")

        fun writeTileLayerNode(nodeName: String, cells: List<TilePlacement?>) {
            sb.append("[node name=\"$nodeName\" type=\"TileMapLayer\" parent=\".\"]\n")
            sb.append("tile_set = SubResource(\"TileSet_shilpypix\")\n")
            val entries = ArrayList<String>()
            for (y in 0 until gridHeight) {
                for (x in 0 until gridWidth) {
                    val cell = cells.getOrNull(y * gridWidth + x) ?: continue
                    val idx = idByTile[cell.tileId] ?: continue
                    val fx = if (cell.flipX) 1 else 0
                    val fy = if (cell.flipY) 1 else 0
                    entries.add("\"$x,$y:$idx:${cell.rotationSteps and 3}:$fx:$fy\"")
                }
            }
            sb.append("metadata/cells = [").append(entries.joinToString(", ")).append("]\n\n")
        }

        writeTileLayerNode("GroundLayer", groundCells)
        writeTileLayerNode("PropsLayer", propCells)
        writeTileLayerNode("OverheadLayer", overheadCells)

        sb.append("[node name=\"CollisionLayer\" type=\"TileMapLayer\" parent=\".\"]\n")
        sb.append("tile_set = SubResource(\"TileSet_shilpypix\")\n")
        val solids = ArrayList<String>()
        for (y in 0 until gridHeight) {
            for (x in 0 until gridWidth) {
                if (collisionCells.getOrNull(y * gridWidth + x) == true) {
                    solids.add("Vector2i($x, $y)")
                }
            }
        }
        sb.append("metadata/solid_cells = [").append(solids.joinToString(", ")).append("]\n\n")

        val heroObj = objects.firstOrNull { it.type == MapObjectType.HERO_SPAWN }
        val spawnX = if (heroObj != null) (heroObj.x + 0.5f) * cellPx else (gridWidth * cellPx) / 2f
        val spawnY = if (heroObj != null) (heroObj.y + 0.5f) * cellPx else (gridHeight * cellPx) / 2f
        val safeHero = heroName.replace("\"", "'").ifBlank { "Hero" }
        sb.append("[node name=\"$safeHero\" type=\"CharacterBody2D\" parent=\".\"]\n")
        sb.append("position = Vector2($spawnX, $spawnY)\n\n")

        objects.filterNot { it.type == MapObjectType.HERO_SPAWN }.forEachIndexed { idx, obj ->
            val nodeName = "${obj.type.name}_${idx + 1}"
            val ox = (obj.x + 0.5f) * cellPx
            val oy = (obj.y + 0.5f) * cellPx
            sb.append("[node name=\"$nodeName\" type=\"Marker2D\" parent=\".\"]\n")
            sb.append("position = Vector2($ox, $oy)\n")
            sb.append("metadata/object_type = \"${obj.type.name}\"\n\n")
        }
        return sb.toString()
    }

    private fun hasOpaquePixels(bmp: Bitmap): Boolean {
        val px = IntArray(bmp.width * bmp.height)
        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        return px.any { ((it ushr 24) and 0xFF) >= 16 }
    }

    private fun createStarterKnightFrames(): List<Bitmap> {
        val frame0 = arrayOf(
            "................",
            "......####......",
            ".....######.....",
            ".....#WWWW#.....",
            ".....#BBBB#.....",
            ".....######.....",
            "....########....",
            "...##BBBBBB##...",
            "...##BYYYYB##...",
            "....########....",
            ".....######.....",
            ".....##..##.....",
            ".....##..##.....",
            "....###..###....",
            "................",
            "................"
        )
        val frame1 = arrayOf(
            "................",
            "................",
            "......####......",
            ".....######.....",
            ".....#WWWW#.....",
            ".....#BBBB#.....",
            ".....######.....",
            "....########....",
            "...##BBBBBB##...",
            "...##BYYYYB##...",
            "....########....",
            ".....######.....",
            "....##....##....",
            "....###...###...",
            "................",
            "................"
        )
        fun renderAscii(rows: Array<String>): Bitmap {
            val px = IntArray(16 * 16)
            for (y in 0 until 16) {
                val r = rows[y]
                for (x in 0 until 16) {
                    px[y * 16 + x] = when (r[x]) {
                        '#' -> 0xFFCBD5E1.toInt()
                        'W' -> 0xFFFFFFFF.toInt()
                        'B' -> 0xFF0284C7.toInt()
                        'Y' -> 0xFFFACC15.toInt()
                        else -> 0
                    }
                }
            }
            return Bitmap.createBitmap(px, 16, 16, Bitmap.Config.ARGB_8888)
        }
        return listOf(renderAscii(frame0), renderAscii(frame1))
    }

    override fun onCleared() {
        super.onCleared()
        _uiState.value.palette.forEach { entry ->
            if (!entry.bitmap.isRecycled) entry.bitmap.recycle()
        }
        _uiState.value.heroBitmaps.forEach { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
    }
}

/**
 * Shared Bresenham line and rectangle/hollow-box coordinate generator for both live preview and commit.
 */
internal fun computeShapeCells(
    mode: TileToolMode,
    x0: Int,
    y0: Int,
    x1: Int,
    y1: Int
): List<Pair<Int, Int>> {
    return when (mode) {
        TileToolMode.LINE -> {
            val out = ArrayList<Pair<Int, Int>>()
            var cx = x0
            var cy = y0
            val dx = abs(x1 - x0)
            val dy = abs(y1 - y0)
            val sx = if (x0 < x1) 1 else -1
            val sy = if (y0 < y1) 1 else -1
            var err = dx - dy
            while (true) {
                out.add(cx to cy)
                if (cx == x1 && cy == y1) break
                val e2 = 2 * err
                if (e2 > -dy) { err -= dy; cx += sx }
                if (e2 < dx) { err += dx; cy += sy }
            }
            out
        }
        TileToolMode.RECT -> {
            val minX = min(x0, x1)
            val maxX = max(x0, x1)
            val minY = min(y0, y1)
            val maxY = max(y0, y1)
            val out = ArrayList<Pair<Int, Int>>((maxX - minX + 1) * (maxY - minY + 1))
            for (y in minY..maxY) {
                for (x in minX..maxX) out.add(x to y)
            }
            out
        }
        TileToolMode.BOX -> {
            val minX = min(x0, x1)
            val maxX = max(x0, x1)
            val minY = min(y0, y1)
            val maxY = max(y0, y1)
            val out = ArrayList<Pair<Int, Int>>()
            for (y in minY..maxY) {
                for (x in minX..maxX) {
                    if (x == minX || x == maxX || y == minY || y == maxY) {
                        out.add(x to y)
                    }
                }
            }
            out
        }
        TileToolMode.SELECT -> {
            val minX = min(x0, x1)
            val maxX = max(x0, x1)
            val minY = min(y0, y1)
            val maxY = max(y0, y1)
            val out = ArrayList<Pair<Int, Int>>()
            for (y in minY..maxY) {
                for (x in minX..maxX) out.add(x to y)
            }
            out
        }
        else -> emptyList()
    }
}
