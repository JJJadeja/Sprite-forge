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
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max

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
    val autoMask: Int = -1 // 0..15 (N=1, E=2, S=4, W=8) when Auto-Tile is active
)

enum class TileLayerKind(val label: String) {
    GROUND("Ground"),
    PROPS("Props"),
    COLLISION("Collision")
}

enum class TileToolMode(val label: String) {
    PAINT("Paint"),
    ERASE("Erase"),
    FILL("Fill"),
    PICK("Pick")
}

data class TilemapUiState(
    val gridSize: Int = 8,
    val groundCells: List<TilePlacement?> = List(8 * 8) { null },
    val propCells: List<TilePlacement?> = List(8 * 8) { null },
    val collisionCells: List<Boolean> = List(8 * 8) { false },
    val activeLayer: TileLayerKind = TileLayerKind.GROUND,
    val showGround: Boolean = true,
    val showProps: Boolean = true,
    val showCollision: Boolean = true,
    val autoTileEnabled: Boolean = true,
    val palette: List<TileBrushEntry> = emptyList(),
    val selectedTileId: String? = null,
    val brushRotationSteps: Int = 0,
    val toolMode: TileToolMode = TileToolMode.PAINT,
    val showGrid: Boolean = true,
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
)

class TilemapViewModel(app: Application) : AndroidViewModel(app) {
    private val _uiState = MutableStateFlow(TilemapUiState())
    val uiState: StateFlow<TilemapUiState> = _uiState.asStateFlow()
    private var lastHeroRevision = 0L

    init {
        refreshPalette()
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

    fun refreshPalette() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val loaded = withContext(Dispatchers.IO) {
                val app = getApplication<Application>()
                val entries = ArrayList<TileBrushEntry>()
                entries += createBuiltInTiles()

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
                st.copy(
                    palette = loaded,
                    selectedTileId = nextSelected,
                    isBusy = false
                )
            }
        }
    }

    fun selectActiveLayer(layer: TileLayerKind) {
        _uiState.update { it.copy(activeLayer = layer) }
    }

    fun toggleLayerVisibility(layer: TileLayerKind) {
        _uiState.update { st ->
            when (layer) {
                TileLayerKind.GROUND -> st.copy(showGround = !st.showGround)
                TileLayerKind.PROPS -> st.copy(showProps = !st.showProps)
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
        _uiState.update {
            it.copy(
                selectedTileId = tileId,
                toolMode = if (it.toolMode == TileToolMode.ERASE || it.toolMode == TileToolMode.PICK) {
                    TileToolMode.PAINT
                } else {
                    it.toolMode
                }
            )
        }
    }

    fun selectTool(mode: TileToolMode) {
        _uiState.update { it.copy(toolMode = mode) }
    }

    fun rotateBrush90() {
        _uiState.update { st ->
            val next = (st.brushRotationSteps + 1) and 3
            st.copy(brushRotationSteps = next)
        }
    }

    fun toggleGrid() {
        _uiState.update { it.copy(showGrid = !it.showGrid) }
    }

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

    fun applyBiomeTheme(theme: AutoBiomeTheme) {
        val st = _uiState.value
        viewModelScope.launch {
            val pack = withContext(Dispatchers.Default) {
                AutoBiomeGenerator.synthesizeBiomeFromTheme(theme, st.gridSize)
            }
            val newIds = pack.generatedTiles.map { it.id }.toSet()
            val mergedPalette = pack.generatedTiles + st.palette.filterNot { it.id in newIds }
            _uiState.update { cur ->
                cur.copy(
                    palette = mergedPalette,
                    selectedTileId = pack.generatedTiles.firstOrNull()?.id ?: cur.selectedTileId,
                    groundCells = pack.groundCells,
                    propCells = pack.propCells,
                    collisionCells = pack.collisionCells,
                    autoTileEnabled = true,
                    toolMode = TileToolMode.PAINT,
                    message = "Auto-Biome: ${theme.label} (${pack.generatedTiles.size} cohesive tiles)"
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
        viewModelScope.launch {
            val pack = withContext(Dispatchers.Default) {
                AutoBiomeGenerator.synthesizeBiomeFromSeedBitmap(seedTile.name, seedTile.bitmap, st.gridSize)
            }
            val newIds = pack.generatedTiles.map { it.id }.toSet()
            val mergedPalette = pack.generatedTiles + st.palette.filterNot { it.id in newIds }
            _uiState.update { cur ->
                cur.copy(
                    palette = mergedPalette,
                    selectedTileId = pack.generatedTiles.firstOrNull()?.id ?: cur.selectedTileId,
                    groundCells = pack.groundCells,
                    propCells = pack.propCells,
                    collisionCells = pack.collisionCells,
                    autoTileEnabled = true,
                    toolMode = TileToolMode.PAINT,
                    message = "Grew 4-part Auto-Biome from ${seedTile.name}"
                )
            }
        }
    }

    fun setGridSize(newSize: Int) {
        val clamped = newSize.coerceIn(8, 16)
        _uiState.update { st ->
            if (st.gridSize == clamped) return@update st
            val oldSize = st.gridSize
            val nextGround = MutableList<TilePlacement?>(clamped * clamped) { null }
            val nextProps = MutableList<TilePlacement?>(clamped * clamped) { null }
            val nextCol = MutableList(clamped * clamped) { false }
            val copyBound = minOf(oldSize, clamped)
            for (y in 0 until copyBound) {
                for (x in 0 until copyBound) {
                    val srcIdx = y * oldSize + x
                    val dstIdx = y * clamped + x
                    nextGround[dstIdx] = st.groundCells.getOrNull(srcIdx)
                    nextProps[dstIdx] = st.propCells.getOrNull(srcIdx)
                    nextCol[dstIdx] = st.collisionCells.getOrNull(srcIdx) ?: false
                }
            }
            st.copy(
                gridSize = clamped,
                groundCells = nextGround,
                propCells = nextProps,
                collisionCells = nextCol,
                message = "Tilemap grid: ${clamped}×${clamped}"
            )
        }
    }

    fun clearMap() {
        _uiState.update { st ->
            val total = st.gridSize * st.gridSize
            st.copy(
                groundCells = List(total) { null },
                propCells = List(total) { null },
                collisionCells = List(total) { false },
                message = "Cleared all tilemap layers"
            )
        }
    }

    fun interactWithCell(x: Int, y: Int, isDrag: Boolean = false, forceErase: Boolean = false) {
        val st = _uiState.value
        val n = st.gridSize
        if (x !in 0 until n || y !in 0 until n) return
        val idx = y * n + x
        val effectiveMode = if (forceErase) TileToolMode.ERASE else st.toolMode

        if (st.activeLayer == TileLayerKind.COLLISION) {
            interactCollisionLayer(idx, x, y, n, isDrag, effectiveMode)
            return
        }

        val currentList = if (st.activeLayer == TileLayerKind.GROUND) st.groundCells else st.propCells
        fun commitLayer(updated: List<TilePlacement?>, nextSelectedTile: String? = st.selectedTileId, nextRot: Int = st.brushRotationSteps, nextMode: TileToolMode = st.toolMode, msg: String? = null) {
            _uiState.update { cur ->
                val base = if (st.activeLayer == TileLayerKind.GROUND) {
                    cur.copy(groundCells = updated)
                } else {
                    cur.copy(propCells = updated)
                }
                base.copy(
                    selectedTileId = nextSelectedTile,
                    brushRotationSteps = nextRot,
                    toolMode = nextMode,
                    message = msg ?: cur.message
                )
            }
        }

        when (effectiveMode) {
            TileToolMode.PAINT -> {
                val brushId = st.selectedTileId ?: return
                val placement = TilePlacement(
                    tileId = brushId,
                    rotationSteps = st.brushRotationSteps and 3,
                    autoMask = if (st.autoTileEnabled) 0 else -1
                )
                val cur = currentList[idx]
                if (cur?.tileId == placement.tileId && cur.rotationSteps == placement.rotationSteps && (cur.autoMask >= 0) == (placement.autoMask >= 0)) {
                    return
                }
                val mutable = currentList.toMutableList()
                mutable[idx] = placement
                if (st.autoTileEnabled) recomputeAutoMasksAround(mutable, n, x, y)
                commitLayer(mutable)
            }

            TileToolMode.ERASE -> {
                if (currentList[idx] == null) return
                val mutable = currentList.toMutableList()
                mutable[idx] = null
                if (st.autoTileEnabled) recomputeAutoMasksAround(mutable, n, x, y)
                commitLayer(mutable)
            }

            TileToolMode.FILL -> {
                if (isDrag) return
                val brushId = st.selectedTileId ?: return
                val targetTileId = currentList[idx]?.tileId
                if (targetTileId == brushId && currentList[idx]?.rotationSteps == (st.brushRotationSteps and 3)) return
                val mutable = currentList.toMutableList()
                val queue = ArrayDeque<Int>()
                val visited = BooleanArray(n * n)
                queue.addLast(idx)
                visited[idx] = true
                while (queue.isNotEmpty()) {
                    val cur = queue.removeFirst()
                    mutable[cur] = TilePlacement(
                        tileId = brushId,
                        rotationSteps = st.brushRotationSteps and 3,
                        autoMask = if (st.autoTileEnabled) 0 else -1
                    )
                    val cx = cur % n
                    val cy = cur / n
                    val neighbors = intArrayOf(
                        if (cx > 0) cur - 1 else -1,
                        if (cx < n - 1) cur + 1 else -1,
                        if (cy > 0) cur - n else -1,
                        if (cy < n - 1) cur + n else -1
                    )
                    for (nb in neighbors) {
                        if (nb >= 0 && !visited[nb] && mutable[nb]?.tileId == targetTileId) {
                            visited[nb] = true
                            queue.addLast(nb)
                        }
                    }
                }
                if (st.autoTileEnabled) {
                    for (py in 0 until n) {
                        for (px in 0 until n) {
                            recomputeCellMask(mutable, n, px, py)
                        }
                    }
                }
                commitLayer(mutable)
            }

            TileToolMode.PICK -> {
                val picked = currentList[idx] ?: return
                commitLayer(
                    updated = currentList,
                    nextSelectedTile = picked.tileId,
                    nextRot = picked.rotationSteps and 3,
                    nextMode = TileToolMode.PAINT,
                    msg = "Picked tile (${picked.rotationSteps * 90}°)"
                )
            }
        }
    }

    private fun interactCollisionLayer(idx: Int, x: Int, y: Int, n: Int, isDrag: Boolean, effectiveMode: TileToolMode) {
        val st = _uiState.value
        val curList = st.collisionCells
        when (effectiveMode) {
            TileToolMode.PAINT -> {
                if (curList[idx]) return
                val mutable = curList.toMutableList()
                mutable[idx] = true
                _uiState.update { it.copy(collisionCells = mutable, showCollision = true) }
            }
            TileToolMode.ERASE -> {
                if (!curList[idx]) return
                val mutable = curList.toMutableList()
                mutable[idx] = false
                _uiState.update { it.copy(collisionCells = mutable) }
            }
            TileToolMode.FILL -> {
                if (isDrag) return
                val targetVal = curList[idx]
                val nextVal = !targetVal
                val mutable = curList.toMutableList()
                val queue = ArrayDeque<Int>()
                val visited = BooleanArray(n * n)
                queue.addLast(idx)
                visited[idx] = true
                while (queue.isNotEmpty()) {
                    val cur = queue.removeFirst()
                    mutable[cur] = nextVal
                    val cx = cur % n
                    val cy = cur / n
                    val neighbors = intArrayOf(
                        if (cx > 0) cur - 1 else -1,
                        if (cx < n - 1) cur + 1 else -1,
                        if (cy > 0) cur - n else -1,
                        if (cy < n - 1) cur + n else -1
                    )
                    for (nb in neighbors) {
                        if (nb >= 0 && !visited[nb] && mutable[nb] == targetVal) {
                            visited[nb] = true
                            queue.addLast(nb)
                        }
                    }
                }
                _uiState.update { it.copy(collisionCells = mutable, showCollision = true) }
            }
            TileToolMode.PICK -> {
                val msg = if (curList[idx]) "Collision cell: SOLID" else "Collision cell: OPEN"
                _uiState.update { it.copy(message = msg) }
            }
        }
    }

    private fun recomputeAutoMasksAround(list: MutableList<TilePlacement?>, n: Int, cx: Int, cy: Int) {
        val coords = arrayOf(
            cx to cy,
            cx to (cy - 1),
            (cx + 1) to cy,
            cx to (cy + 1),
            (cx - 1) to cy
        )
        for ((px, py) in coords) {
            if (px in 0 until n && py in 0 until n) {
                recomputeCellMask(list, n, px, py)
            }
        }
    }

    private fun recomputeCellMask(list: MutableList<TilePlacement?>, n: Int, x: Int, y: Int) {
        val idx = y * n + x
        val cell = list[idx] ?: return
        if (cell.autoMask < 0) return
        var mask = 0
        if (y > 0 && list[(y - 1) * n + x]?.tileId == cell.tileId) mask = mask or 1
        if (x < n - 1 && list[y * n + (x + 1)]?.tileId == cell.tileId) mask = mask or 2
        if (y < n - 1 && list[(y + 1) * n + x]?.tileId == cell.tileId) mask = mask or 4
        if (x > 0 && list[y * n + (x - 1)]?.tileId == cell.tileId) mask = mask or 8
        list[idx] = cell.copy(autoMask = mask)
    }

    fun exportMapPng(destUri: Uri) {
        val st = _uiState.value
        val paletteMap = st.palette.associateBy { it.id }
        val cellPx = (st.palette.maxOfOrNull { max(it.width, it.height) } ?: 16).coerceIn(16, 64)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            runCatching {
                val outBmp = withContext(Dispatchers.Default) {
                    renderCompositeMapBitmap(st.gridSize, cellPx, st.groundCells, st.propCells, paletteMap)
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
                _uiState.update {
                    it.copy(isBusy = false, message = "Exported layered tilemap PNG ($dims)")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isBusy = false, message = err.message ?: "Tilemap PNG export failed")
                }
            }
        }
    }

    fun exportMapJson(destUri: Uri) {
        val st = _uiState.value
        val cellPx = (st.palette.maxOfOrNull { max(it.width, it.height) } ?: 16).coerceIn(16, 64)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            runCatching {
                val jsonText = withContext(Dispatchers.Default) {
                    buildTilemapJson(st.gridSize, cellPx, st.groundCells, st.propCells, st.collisionCells, st.palette)
                }
                withContext(Dispatchers.IO) {
                    val stream = getApplication<Application>().contentResolver.openOutputStream(destUri)
                        ?: error("Could not open SAF output stream")
                    BufferedOutputStream(stream).use { out ->
                        out.write(jsonText.toByteArray(Charsets.UTF_8))
                    }
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(isBusy = false, message = "Exported multi-layer JSON (${st.gridSize}×${st.gridSize})")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isBusy = false, message = err.message ?: "Tilemap JSON export failed")
                }
            }
        }
    }

    fun exportMapTmx(destUri: Uri) {
        val st = _uiState.value
        val cellPx = (st.palette.maxOfOrNull { max(it.width, it.height) } ?: 16).coerceIn(16, 64)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            runCatching {
                val tmxText = withContext(Dispatchers.Default) {
                    buildTmxXml(st.gridSize, cellPx, st.groundCells, st.propCells, st.collisionCells, st.palette)
                }
                withContext(Dispatchers.IO) {
                    val stream = getApplication<Application>().contentResolver.openOutputStream(destUri)
                        ?: error("Could not open SAF output stream")
                    BufferedOutputStream(stream).use { out ->
                        out.write(tmxText.toByteArray(Charsets.UTF_8))
                    }
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(isBusy = false, message = "Exported Tiled .TMX (${st.gridSize}×${st.gridSize})")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isBusy = false, message = err.message ?: "TMX export failed")
                }
            }
        }
    }

    fun exportMapGodotTscn(destUri: Uri) {
        val st = _uiState.value
        val cellPx = (st.palette.maxOfOrNull { max(it.width, it.height) } ?: 16).coerceIn(16, 64)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            runCatching {
                val tscnText = withContext(Dispatchers.Default) {
                    buildGodotTscn(
                        gridSize = st.gridSize,
                        cellPx = cellPx,
                        groundCells = st.groundCells,
                        propCells = st.propCells,
                        collisionCells = st.collisionCells,
                        palette = st.palette,
                        heroName = st.heroName
                    )
                }
                withContext(Dispatchers.IO) {
                    val stream = getApplication<Application>().contentResolver.openOutputStream(destUri)
                        ?: error("Could not open SAF output stream")
                    BufferedOutputStream(stream).use { out ->
                        out.write(tscnText.toByteArray(Charsets.UTF_8))
                    }
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(isBusy = false, message = "Exported Godot 4 .TSCN scene (${st.gridSize}×${st.gridSize})")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isBusy = false, message = err.message ?: "Godot .tscn export failed")
                }
            }
        }
    }

    fun exportMapBundleZip(destUri: Uri) {
        val st = _uiState.value
        val paletteMap = st.palette.associateBy { it.id }
        val cellPx = (st.palette.maxOfOrNull { max(it.width, it.height) } ?: 16).coerceIn(16, 64)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            runCatching {
                withContext(Dispatchers.IO) {
                    val outBmp = renderCompositeMapBitmap(st.gridSize, cellPx, st.groundCells, st.propCells, paletteMap)
                    val moodBmp = Hd2dLightingEngine.applyMoodShiftToBitmap(outBmp, st.worldMood)
                    val jsonText = buildTilemapJson(st.gridSize, cellPx, st.groundCells, st.propCells, st.collisionCells, st.palette)
                    val tmxText = buildTmxXml(st.gridSize, cellPx, st.groundCells, st.propCells, st.collisionCells, st.palette)
                    val tscnText = buildGodotTscn(
                        gridSize = st.gridSize,
                        cellPx = cellPx,
                        groundCells = st.groundCells,
                        propCells = st.propCells,
                        collisionCells = st.collisionCells,
                        palette = st.palette,
                        heroName = st.heroName
                    )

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
                            gridSize = st.gridSize,
                            groundCells = st.groundCells,
                            propCells = st.propCells,
                            collisionCells = st.collisionCells,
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
                _uiState.update {
                    it.copy(isBusy = false, message = "Exported Tilemap ZIP (+ playable_game.html & ${st.palette.size} tiles)")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isBusy = false, message = err.message ?: "Tilemap ZIP export failed")
                }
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
                        gridSize = st.gridSize,
                        groundCells = st.groundCells,
                        propCells = st.propCells,
                        collisionCells = st.collisionCells,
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
                    BufferedOutputStream(stream).use { out ->
                        out.write(htmlText.toByteArray(Charsets.UTF_8))
                    }
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(isBusy = false, message = "Exported Playable HTML5 Game (${st.bossConfig.archetype.label})")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isBusy = false, message = err.message ?: "HTML5 Game export failed")
                }
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    private fun renderCompositeMapBitmap(
        gridSize: Int,
        cellPx: Int,
        groundCells: List<TilePlacement?>,
        propCells: List<TilePlacement?>,
        paletteMap: Map<String, TileBrushEntry>
    ): Bitmap {
        val outW = gridSize * cellPx
        val outH = gridSize * cellPx
        val outPixels = IntArray(outW * outH)
        val cachedTilePixels = HashMap<String, IntArray>()

        fun compositeLayer(layerCells: List<TilePlacement?>) {
            for (gy in 0 until gridSize) {
                for (gx in 0 until gridSize) {
                    val cell = layerCells.getOrNull(gy * gridSize + gx) ?: continue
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
                        val ny = (py * bh) / cellPx
                        for (px in 0 until cellPx) {
                            val nx = (px * bw) / cellPx
                            val sx: Int
                            val sy: Int
                            when (rot) {
                                1 -> {
                                    sx = ny.coerceIn(0, bw - 1)
                                    sy = (bh - 1 - nx).coerceIn(0, bh - 1)
                                }
                                2 -> {
                                    sx = (bw - 1 - nx).coerceIn(0, bw - 1)
                                    sy = (bh - 1 - ny).coerceIn(0, bh - 1)
                                }
                                3 -> {
                                    sx = (bw - 1 - ny).coerceIn(0, bw - 1)
                                    sy = nx.coerceIn(0, bh - 1)
                                }
                                else -> {
                                    sx = nx.coerceIn(0, bw - 1)
                                    sy = ny.coerceIn(0, bh - 1)
                                }
                            }
                            var c = srcPx[sy * bw + sx]
                            val a = Color.alpha(c)
                            if (a >= 16) {
                                // Subtle 4-bit auto-tile exposed edge highlight / shadow bevel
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
        gridSize: Int,
        cellPx: Int,
        groundCells: List<TilePlacement?>,
        propCells: List<TilePlacement?>,
        collisionCells: List<Boolean>,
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
            for (y in 0 until gridSize) {
                for (x in 0 until gridSize) {
                    val cell = cells.getOrNull(y * gridSize + x) ?: continue
                    arr.put(
                        JSONObject().apply {
                            put("x", x)
                            put("y", y)
                            put("tileId", cell.tileId)
                            put("rotationDeg", (cell.rotationSteps and 3) * 90)
                            if (cell.autoMask >= 0) put("autoTileMask", cell.autoMask)
                        }
                    )
                }
            }
            return arr
        }

        val collisionRows = JSONArray()
        for (y in 0 until gridSize) {
            val row = JSONArray()
            for (x in 0 until gridSize) {
                row.put(if (collisionCells.getOrNull(y * gridSize + x) == true) 1 else 0)
            }
            collisionRows.put(row)
        }

        return JSONObject().apply {
            put("app", "ShilpyPix Native Studio")
            put("gridWidth", gridSize)
            put("gridHeight", gridSize)
            put("tileSizePx", cellPx)
            put("palette", paletteJson)
            put("groundPlacements", encodeTileLayer(groundCells))
            put("propPlacements", encodeTileLayer(propCells))
            put("collisionGrid", collisionRows)
        }.toString(2)
    }

    private fun buildTmxXml(
        gridSize: Int,
        cellPx: Int,
        groundCells: List<TilePlacement?>,
        propCells: List<TilePlacement?>,
        collisionCells: List<Boolean>,
        palette: List<TileBrushEntry>
    ): String {
        val gidByTileId = palette.mapIndexed { index, entry -> entry.id to (index + 1L) }.toMap()
        val collisionGid = palette.size + 1L

        fun toTmxGid(placement: TilePlacement?): Long {
            if (placement == null) return 0L
            val baseGid = gidByTileId[placement.tileId] ?: return 0L
            // Tiled rotation flags: bit31 H, bit30 V, bit29 D
            val flags = when (placement.rotationSteps and 3) {
                1 -> 0xA0000000L // 90 deg CW: H + D
                2 -> 0xC0000000L // 180 deg: H + V
                3 -> 0x60000000L // 270 deg CW: V + D
                else -> 0L
            }
            return baseGid or flags
        }

        fun formatCsv(values: List<Long>): String {
            val sb = StringBuilder()
            for (y in 0 until gridSize) {
                for (x in 0 until gridSize) {
                    val idx = y * gridSize + x
                    sb.append(values[idx])
                    if (idx < values.lastIndex) sb.append(",")
                }
                sb.append("\n")
            }
            return sb.toString()
        }

        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<map version=\"1.10\" tiledversion=\"1.10.2\" orientation=\"orthogonal\" renderorder=\"right-down\" width=\"$gridSize\" height=\"$gridSize\" tilewidth=\"$cellPx\" tileheight=\"$cellPx\" infinite=\"0\" nextlayerid=\"4\" nextobjectid=\"1\">\n")
        sb.append(" <tileset firstgid=\"1\" name=\"ShilpyPixPalette\" tilewidth=\"$cellPx\" tileheight=\"$cellPx\" tilecount=\"${palette.size + 1}\" columns=\"${(palette.size + 1).coerceAtLeast(1)}\">\n")
        palette.forEachIndexed { idx, entry ->
            val safeName = entry.name.replace("\"", "'").replace("&", "&amp;")
            sb.append("  <tile id=\"$idx\" type=\"$safeName\"/>\n")
        }
        sb.append("  <tile id=\"${palette.size}\" type=\"CollisionSolid\"/>\n")
        sb.append(" </tileset>\n")

        sb.append(" <layer id=\"1\" name=\"Ground\" width=\"$gridSize\" height=\"$gridSize\">\n")
        sb.append("  <data encoding=\"csv\">\n")
        sb.append(formatCsv((0 until gridSize * gridSize).map { toTmxGid(groundCells.getOrNull(it)) }))
        sb.append("  </data>\n")
        sb.append(" </layer>\n")

        sb.append(" <layer id=\"2\" name=\"Props\" width=\"$gridSize\" height=\"$gridSize\">\n")
        sb.append("  <data encoding=\"csv\">\n")
        sb.append(formatCsv((0 until gridSize * gridSize).map { toTmxGid(propCells.getOrNull(it)) }))
        sb.append("  </data>\n")
        sb.append(" </layer>\n")

        sb.append(" <layer id=\"3\" name=\"Collision\" width=\"$gridSize\" height=\"$gridSize\">\n")
        sb.append("  <data encoding=\"csv\">\n")
        sb.append(formatCsv((0 until gridSize * gridSize).map { if (collisionCells.getOrNull(it) == true) collisionGid else 0L }))
        sb.append("  </data>\n")
        sb.append(" </layer>\n")
        sb.append("</map>\n")
        return sb.toString()
    }

    private fun buildGodotTscn(
        gridSize: Int,
        cellPx: Int,
        groundCells: List<TilePlacement?>,
        propCells: List<TilePlacement?>,
        collisionCells: List<Boolean>,
        palette: List<TileBrushEntry>,
        heroName: String
    ): String {
        val idByTile = palette.mapIndexed { idx, entry -> entry.id to idx }.toMap()
        val sb = StringBuilder()
        sb.append("[gd_scene format=3]\n\n")
        sb.append("[sub_resource type=\"TileSet\" id=\"TileSet_shilpypix\"]\n")
        sb.append("tile_size = Vector2i($cellPx, $cellPx)\n\n")

        sb.append("[node name=\"ShilpyPixStage\" type=\"Node2D\"]\n")
        sb.append("metadata/grid_size = $gridSize\n")
        sb.append("metadata/tile_size_px = $cellPx\n")
        sb.append("metadata/palette_count = ${palette.size}\n\n")

        fun writeTileLayerNode(nodeName: String, cells: List<TilePlacement?>) {
            sb.append("[node name=\"$nodeName\" type=\"TileMapLayer\" parent=\".\"]\n")
            sb.append("tile_set = SubResource(\"TileSet_shilpypix\")\n")
            val entries = ArrayList<String>()
            for (y in 0 until gridSize) {
                for (x in 0 until gridSize) {
                    val cell = cells.getOrNull(y * gridSize + x) ?: continue
                    val idx = idByTile[cell.tileId] ?: continue
                    entries.add("\"$x,$y:$idx:${cell.rotationSteps and 3}\"")
                }
            }
            sb.append("metadata/cells = [").append(entries.joinToString(", ")).append("]\n\n")
        }

        writeTileLayerNode("GroundLayer", groundCells)
        writeTileLayerNode("PropsLayer", propCells)

        sb.append("[node name=\"CollisionLayer\" type=\"TileMapLayer\" parent=\".\"]\n")
        sb.append("tile_set = SubResource(\"TileSet_shilpypix\")\n")
        val solids = ArrayList<String>()
        for (y in 0 until gridSize) {
            for (x in 0 until gridSize) {
                if (collisionCells.getOrNull(y * gridSize + x) == true) {
                    solids.add("Vector2i($x, $y)")
                }
            }
        }
        sb.append("metadata/solid_cells = [").append(solids.joinToString(", ")).append("]\n\n")

        val safeHero = heroName.replace("\"", "'").ifBlank { "Hero" }
        val spawnPx = (gridSize * cellPx) / 2
        sb.append("[node name=\"$safeHero\" type=\"CharacterBody2D\" parent=\".\"]\n")
        sb.append("position = Vector2($spawnPx, $spawnPx)\n")
        return sb.toString()
    }

    private fun hasOpaquePixels(bmp: Bitmap): Boolean {
        val px = IntArray(bmp.width * bmp.height)
        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        return px.any { ((it ushr 24) and 0xFF) >= 16 }
    }

    private fun createBuiltInTiles(): List<TileBrushEntry> = listOf(
        makeStarterTile("builtin_grass", "Grass", ::paintGrassTile),
        makeStarterTile("builtin_stone", "Stone", ::paintStoneTile),
        makeStarterTile("builtin_water", "Water", ::paintWaterTile),
        makeStarterTile("builtin_brick", "Brick", ::paintBrickTile)
    )

    private fun makeStarterTile(
        id: String,
        name: String,
        painter: (Int, Int) -> Int
    ): TileBrushEntry {
        val size = 16
        val px = IntArray(size * size) { idx -> painter(idx % size, idx / size) }
        val bmp = Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
        return TileBrushEntry(
            id = id,
            name = name,
            width = size,
            height = size,
            bitmap = bmp,
            isBuiltIn = true
        )
    }

    private fun paintGrassTile(x: Int, y: Int): Int {
        val h = ((x * 73856093) xor (y * 19349663)) and 0xFF
        val base = 0xFF2F855A.toInt()
        val mid = 0xFF38A169.toInt()
        val hi = 0xFF68D391.toInt()
        val dark = 0xFF22543D.toInt()
        return when {
            (x + y * 3) % 11 == 0 -> hi
            h < 42 -> dark
            h < 120 -> mid
            else -> base
        }
    }

    private fun paintStoneTile(x: Int, y: Int): Int {
        val isSeam = x == 0 || y == 0 || (y == 8) || (x == 8 && y < 8) || (x == 4 && y >= 8)
        if (isSeam) return 0xFF334155.toInt()
        if (x == 1 || y == 1 || y == 9) return 0xFF94A3B8.toInt()
        if (x == 15 || y == 15 || y == 7) return 0xFF475569.toInt()
        val h = ((x * 37) xor (y * 91)) and 7
        return if (h == 0) 0xFF475569.toInt() else 0xFF64748B.toInt()
    }

    private fun paintWaterTile(x: Int, y: Int): Int {
        val wave = ((x + (y / 4) * 3) % 8 == 0 && (y % 4 == 1)) || ((x + 4) % 8 == 0 && y % 4 == 3)
        if (wave) return 0xFF7DD3FC.toInt()
        val shimmer = ((x * 13 + y * 29) % 17) == 0
        if (shimmer) return 0xFF38BDF8.toInt()
        return if ((y % 4) == 0) 0xFF0369A1.toInt() else 0xFF0284C7.toInt()
    }

    private fun paintBrickTile(x: Int, y: Int): Int {
        val row = y / 4
        val rowY = y % 4
        val brickX = (x + (row and 1) * 4) % 8
        if (rowY == 0 || brickX == 0) return 0xFF451A03.toInt()
        if (rowY == 1 || brickX == 1) return 0xFFEA580C.toInt()
        return if (((x + y) % 5) == 0) 0xFF9A3412.toInt() else 0xFFC2410C.toInt()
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
