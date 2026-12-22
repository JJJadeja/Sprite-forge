package com.spriteforge.studio.ui.tilemap

import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.spriteforge.studio.data.local.StudioPreferencesStore
import com.spriteforge.studio.data.local.StylusButtonAction
import com.spriteforge.studio.engine.tilemap.AutoBiomeTheme
import com.spriteforge.studio.ui.navigation.StudioHeaderAction
import com.spriteforge.studio.ui.navigation.StudioModeBar
import com.spriteforge.studio.ui.navigation.StudioRoutes
import com.spriteforge.studio.ui.navigation.StudioToastBanner
import com.spriteforge.studio.ui.navigation.StudioTopHeader
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

private val MAP_SIZE_PRESETS = listOf(
    8 to 8,
    12 to 12,
    16 to 16,
    24 to 16,
    32 to 32,
    64 to 64
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TilemapScreen(
    onSwitchMode: (String) -> Unit,
    vm: TilemapViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    val prefs by StudioPreferencesStore.preferences.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var hoverTileCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var hoverTileEraser by remember { mutableStateOf(false) }
    var showClearMapConfirm by remember { mutableStateOf(false) }
    var showSaveLoadDialog by remember { mutableStateOf(false) }
    var mapToolsExpanded by remember { mutableStateOf(false) }

    // Pan & Zoom camera state for larger maps
    var camZoom by remember { mutableFloatStateOf(1f) }
    var camPanX by remember { mutableFloatStateOf(0f) }
    var camPanY by remember { mutableFloatStateOf(0f) }

    // Live drag preview state for Line / Rect / Box / Select
    var shapeStart by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var shapeEnd by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    BackHandler(enabled = state.isPlayTestMode) {
        vm.togglePlayTestMode()
    }

    val pngExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri -> if (uri != null) vm.exportMapPng(uri) }

    val jsonExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) vm.exportMapJson(uri) }

    val tmxExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri -> if (uri != null) vm.exportMapTmx(uri) }

    val tscnExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> if (uri != null) vm.exportMapGodotTscn(uri) }

    val zipExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> if (uri != null) vm.exportMapBundleZip(uri) }

    val html5Exporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri -> if (uri != null) vm.exportPlayableHtml5(uri) }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        withTimeoutOrNull(1800L) {
            snackbarHostState.showSnackbar(msg)
        }
        snackbarHostState.currentSnackbarData?.dismiss()
        vm.clearMessage()
    }

    // Reset zoom gently if switching to a brand new grid aspect ratio
    LaunchedEffect(state.gridWidth, state.gridHeight) {
        camZoom = 1f
        camPanX = 0f
        camPanY = 0f
    }

    val imagePalette = remember(state.palette) {
        state.palette.associate { it.id to it.bitmap.asImageBitmap() }
    }
    val heroImages = remember(state.heroBitmaps) {
        state.heroBitmaps.map { it.asImageBitmap() }
    }
    val objectTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    }

    val resetCamera = {
        camZoom = 1f
        camPanX = 0f
        camPanY = 0f
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) { StudioToastBanner(it) } },
        topBar = {
            Column {
                StudioTopHeader(
                    title = state.mapName.ifBlank { "Tilemap Studio" },
                    subtitle = "${state.activeLayer.label} · ${state.dimLabel} · ${state.worldMood.label}",
                    actions = {
                        StudioHeaderAction(
                            icon = Icons.Default.Undo,
                            contentDescription = "Undo",
                            enabled = state.canUndo,
                            onClick = vm::undo
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.Redo,
                            contentDescription = "Redo",
                            enabled = state.canRedo,
                            onClick = vm::redo
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.FolderOpen,
                            contentDescription = "Save & Load Maps",
                            tint = Color(0xFFFACC15),
                            onClick = {
                                vm.refreshSavedMaps()
                                showSaveLoadDialog = true
                            }
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.Refresh,
                            contentDescription = "Reload Sprite Palette",
                            onClick = vm::refreshPalette
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.PlayCircle,
                            contentDescription = "Export Playable HTML5 Game",
                            tint = Color(0xFF34D399),
                            onClick = { html5Exporter.launch("shilpypix_game_${state.gridWidth}x${state.gridHeight}.html") }
                        )
                    }
                )
                StudioModeBar(
                    activeRoute = StudioRoutes.TILEMAP,
                    onSelectMode = onSwitchMode
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Single compact scrollable layer bar + pinned Play & Clear buttons
            if (!state.isPlayTestMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TileLayerKind.entries.forEach { layer ->
                            val isSelected = state.activeLayer == layer
                            val isVisible = when (layer) {
                                TileLayerKind.GROUND -> state.showGround
                                TileLayerKind.PROPS -> state.showProps
                                TileLayerKind.OVERHEAD -> state.showOverhead
                                TileLayerKind.OBJECTS -> state.showObjects
                                TileLayerKind.COLLISION -> state.showCollision
                            }
                            val accentBg = when {
                                layer == TileLayerKind.COLLISION && isSelected -> Color(0xFF7F1D1D)
                                layer == TileLayerKind.OBJECTS && isSelected -> Color(0xFF4C1D95)
                                layer == TileLayerKind.OVERHEAD && isSelected -> Color(0xFF065F46)
                                isSelected -> Color(0xFF0369A1)
                                else -> Color(0xFF0F172A)
                            }
                            val accentBorder = when {
                                layer == TileLayerKind.COLLISION && isSelected -> Color(0xFFF87171)
                                layer == TileLayerKind.OBJECTS && isSelected -> Color(0xFFC084FC)
                                layer == TileLayerKind.OVERHEAD && isSelected -> Color(0xFF34D399)
                                isSelected -> Color(0xFF38BDF8)
                                else -> Color(0xFF1E293B)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(accentBg)
                                    .border(1.dp, accentBorder, RoundedCornerShape(8.dp))
                                    .clickable { vm.selectActiveLayer(layer) }
                                    .padding(horizontal = 7.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = layer.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (layer == TileLayerKind.COLLISION && isSelected) Color(0xFFFCA5A5) else Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(
                                    imageVector = if (isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle ${layer.label}",
                                    tint = if (isVisible) Color(0xFFE2E8F0) else Color(0xFF64748B),
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clickable { vm.toggleLayerVisibility(layer) }
                                )
                            }
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF064E3B))
                            .border(1.dp, Color(0xFF34D399).copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            .clickable(onClick = vm::togglePlayTestMode)
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = "Play Test Map",
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x22EF4444))
                            .border(1.dp, Color(0x88EF4444), RoundedCornerShape(8.dp))
                            .clickable { showClearMapConfirm = true }
                    ) {
                        Icon(
                            Icons.Default.DeleteSweep,
                            contentDescription = "Clear Entire Map",
                            tint = Color(0xFFF87171),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (state.isPlayTestMode) {
                TilemapPlaySandbox(
                    gridSize = state.gridSize,
                    gridWidth = state.gridWidth,
                    gridHeight = state.gridHeight,
                    groundCells = state.groundCells,
                    propCells = state.propCells,
                    overheadCells = state.overheadCells,
                    collisionCells = state.collisionCells,
                    objects = state.objects,
                    showGround = state.showGround,
                    showProps = state.showProps,
                    showOverhead = state.showOverhead,
                    showCollision = state.showCollision,
                    imagePalette = imagePalette,
                    worldMood = state.worldMood,
                    hd2dTorchEnabled = state.hd2dTorchEnabled,
                    hudTheme = state.hudTheme,
                    heroName = state.heroName,
                    heroWidth = state.heroWidth,
                    heroHeight = state.heroHeight,
                    heroFrames = heroImages,
                    heroAlbedos = state.heroAlbedos,
                    heroNormals = state.heroNormals,
                    heroJuiceEvents = state.heroJuiceEvents,
                    heroDirections = state.heroDirections,
                    heroFrameDelayMs = state.heroFrameDelayMs,
                    bossConfig = state.bossConfig,
                    weatherMode = state.weatherMode,
                    livingTurfEnabled = state.livingTurfEnabled,
                    onSelectWorldMood = vm::selectWorldMood,
                    onToggleHd2dTorch = vm::toggleHd2dTorch,
                    onSelectWeatherMode = vm::selectWeatherMode,
                    onToggleLivingTurf = vm::toggleLivingTurf,
                    onToggleCollisionOverlay = { vm.toggleLayerVisibility(TileLayerKind.COLLISION) },
                    onSelectBossArchetype = vm::selectBossArchetype,
                    onCycleBossCard = vm::cycleBossCard,
                    onAddBossCard = vm::addBossCard,
                    onRemoveLastBossCard = vm::removeLastBossCard,
                    onTogglePhase2Enrage = vm::togglePhase2Enrage,
                    onExportHtml5Game = { html5Exporter.launch("shilpypix_game_${state.gridWidth}x${state.gridHeight}.html") },
                    onExitPlayTest = vm::togglePlayTestMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                // Maximized map viewport with 2-finger pinch-zoom & pan
                BoxWithConstraints(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF050A14))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
                ) {
                    val gw = state.gridWidth.coerceAtLeast(1)
                    val gh = state.gridHeight.coerceAtLeast(1)
                    val availW = (maxWidth.value - 8f).coerceAtLeast(60f)
                    val availH = (maxHeight.value - 8f).coerceAtLeast(60f)
                    val fitScale = min(availW / gw.toFloat(), availH / gh.toFloat())
                    val boardW = (fitScale * gw).dp
                    val boardH = (fitScale * gh).dp

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = boardW, height = boardH)
                            .graphicsLayer(
                                scaleX = camZoom,
                                scaleY = camZoom,
                                translationX = camPanX,
                                translationY = camPanY
                            )
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.dp, Color(0xFF334155), RoundedCornerShape(6.dp))
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(
                                    state.gridWidth,
                                    state.gridHeight,
                                    state.toolMode,
                                    state.activeLayer,
                                    prefs.stylusOnlyDraw,
                                    prefs.stylusButtonAction
                                ) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val cellW = size.width.toFloat() / state.gridWidth.coerceAtLeast(1)
                                        val cellH = size.height.toFloat() / state.gridHeight.coerceAtLeast(1)
                                        val isShapeMode = state.toolMode in setOf(
                                            TileToolMode.LINE,
                                            TileToolMode.RECT,
                                            TileToolMode.BOX,
                                            TileToolMode.SELECT
                                        )

                                        var multiTouchMode = false
                                        var startedSingleDraw = false
                                        val downIsStylus = down.type == PointerType.Stylus || down.type == PointerType.Eraser
                                        val downForceErase = down.type == PointerType.Eraser ||
                                            (downIsStylus && prefs.stylusButtonAction == StylusButtonAction.ERASE &&
                                                (currentEvent.buttons.isSecondaryPressed || currentEvent.buttons.isTertiaryPressed))

                                        val startGx = floor(down.position.x / cellW).toInt()
                                        val startGy = floor(down.position.y / cellH).toInt()

                                        if (!(prefs.stylusOnlyDraw && !downIsStylus)) {
                                            if (isShapeMode && state.activeLayer != TileLayerKind.OBJECTS) {
                                                shapeStart = startGx.coerceIn(0, state.gridWidth - 1) to startGy.coerceIn(0, state.gridHeight - 1)
                                                shapeEnd = shapeStart
                                            } else {
                                                vm.beginGesture()
                                                vm.interactWithCell(startGx, startGy, isDrag = false, forceErase = downForceErase)
                                                startedSingleDraw = true
                                            }
                                        }

                                        do {
                                            val event = awaitPointerEvent()
                                            val pressed = event.changes.filter { it.pressed }
                                            if (pressed.size >= 2) {
                                                if (!multiTouchMode) {
                                                    multiTouchMode = true
                                                    shapeStart = null
                                                    shapeEnd = null
                                                    if (startedSingleDraw) vm.endGesture()
                                                }
                                                val zoomChange = event.calculateZoom()
                                                val panChange = event.calculatePan()
                                                val nextZoom = (camZoom * zoomChange).coerceIn(1f, 4.5f)
                                                val maxPanX = (size.width * (nextZoom - 1f)) * 0.55f
                                                val maxPanY = (size.height * (nextZoom - 1f)) * 0.55f
                                                camZoom = nextZoom
                                                if (nextZoom <= 1.02f) {
                                                    camPanX = 0f
                                                    camPanY = 0f
                                                } else {
                                                    camPanX = (camPanX + panChange.x * nextZoom).coerceIn(-maxPanX, maxPanX)
                                                    camPanY = (camPanY + panChange.y * nextZoom).coerceIn(-maxPanY, maxPanY)
                                                }
                                                event.changes.forEach { it.consume() }
                                                continue
                                            }

                                            if (multiTouchMode) {
                                                event.changes.forEach { it.consume() }
                                                continue
                                            }

                                            val ch = pressed.firstOrNull() ?: continue
                                            val chIsStylus = ch.type == PointerType.Stylus || ch.type == PointerType.Eraser
                                            if (prefs.stylusOnlyDraw && !chIsStylus) {
                                                ch.consume()
                                                continue
                                            }
                                            val forceErase = ch.type == PointerType.Eraser ||
                                                (chIsStylus && prefs.stylusButtonAction == StylusButtonAction.ERASE &&
                                                    (event.buttons.isSecondaryPressed || event.buttons.isTertiaryPressed))
                                            val gx = floor(ch.position.x / cellW).toInt()
                                            val gy = floor(ch.position.y / cellH).toInt()
                                            if (chIsStylus && prefs.stylusHoverCursor) {
                                                hoverTileCell = if (gx in 0 until state.gridWidth && gy in 0 until state.gridHeight) gx to gy else null
                                                hoverTileEraser = forceErase
                                            }

                                            if (isShapeMode && state.activeLayer != TileLayerKind.OBJECTS) {
                                                if (shapeStart == null) {
                                                    shapeStart = gx.coerceIn(0, state.gridWidth - 1) to gy.coerceIn(0, state.gridHeight - 1)
                                                }
                                                shapeEnd = gx.coerceIn(0, state.gridWidth - 1) to gy.coerceIn(0, state.gridHeight - 1)
                                            } else {
                                                vm.interactWithCell(gx, gy, isDrag = true, forceErase = forceErase)
                                            }
                                            ch.consume()
                                        } while (event.changes.any { it.pressed })

                                        if (!multiTouchMode && isShapeMode && state.activeLayer != TileLayerKind.OBJECTS) {
                                            val s = shapeStart
                                            val e = shapeEnd
                                            if (s != null && e != null) {
                                                vm.commitShape(state.toolMode, s.first, s.second, e.first, e.second)
                                            }
                                        }
                                        shapeStart = null
                                        shapeEnd = null
                                        vm.endGesture()
                                    }
                                }
                        ) {
                            val cellW = size.width / gw
                            val cellH = size.height / gh

                            // Checkerboard backdrop (skip fine individual cells on 64x64 for speed)
                            if (gw * gh <= 1024) {
                                val checkLight = Color(0xFF141E33)
                                val checkDark = Color(0xFF0E1628)
                                for (y in 0 until gh) {
                                    for (x in 0 until gw) {
                                        drawRect(
                                            color = if (((x + y) and 1) == 0) checkLight else checkDark,
                                            topLeft = Offset(x * cellW, y * cellH),
                                            size = Size(ceil(cellW + 0.5f), ceil(cellH + 0.5f))
                                        )
                                    }
                                }
                            } else {
                                drawRect(color = Color(0xFF10182B), size = size)
                            }

                            if (state.showGround) {
                                drawTileLayer(state.groundCells, gw, gh, cellW, cellH, imagePalette)
                            }
                            if (state.showProps) {
                                drawTileLayer(state.propCells, gw, gh, cellW, cellH, imagePalette)
                            }
                            if (state.showOverhead) {
                                drawTileLayer(state.overheadCells, gw, gh, cellW, cellH, imagePalette)
                            }

                            if (state.showCollision) {
                                val solidFill = Color(0x66EF4444)
                                val solidStroke = Color(0xCCFCA5A5)
                                for (y in 0 until gh) {
                                    for (x in 0 until gw) {
                                        if (state.collisionCells.getOrNull(y * gw + x) == true) {
                                            val left = x * cellW
                                            val top = y * cellH
                                            drawRect(
                                                color = solidFill,
                                                topLeft = Offset(left + 0.5f, top + 0.5f),
                                                size = Size((cellW - 1f).coerceAtLeast(1f), (cellH - 1f).coerceAtLeast(1f))
                                            )
                                            if (cellW >= 10f) {
                                                drawRect(
                                                    color = solidStroke,
                                                    topLeft = Offset(left + 0.5f, top + 0.5f),
                                                    size = Size((cellW - 1f).coerceAtLeast(1f), (cellH - 1f).coerceAtLeast(1f)),
                                                    style = Stroke(width = 1.2f)
                                                )
                                                drawLine(solidStroke, Offset(left + 2.5f, top + 2.5f), Offset(left + cellW - 2.5f, top + cellH - 2.5f), 1.2f)
                                                drawLine(solidStroke, Offset(left + cellW - 2.5f, top + 2.5f), Offset(left + 2.5f, top + cellH - 2.5f), 1.2f)
                                            }
                                        }
                                    }
                                }
                            }

                            if (state.showObjects && state.objects.isNotEmpty()) {
                                val radius = (min(cellW, cellH) * 0.40f).coerceIn(5f, 18f)
                                objectTextPaint.textSize = (radius * 1.15f).coerceAtLeast(8f)
                                state.objects.forEach { obj ->
                                    val cx = (obj.x + 0.5f) * cellW
                                    val cy = (obj.y + 0.5f) * cellH
                                    val badgeColor = Color(obj.type.argb)
                                    drawCircle(color = badgeColor, radius = radius, center = Offset(cx, cy))
                                    drawCircle(color = Color(0xFF020617), radius = radius, center = Offset(cx, cy), style = Stroke(width = 1.5f))
                                    drawContext.canvas.nativeCanvas.drawText(
                                        obj.type.badge,
                                        cx,
                                        cy - (objectTextPaint.descent() + objectTextPaint.ascent()) / 2f,
                                        objectTextPaint
                                    )
                                }
                            }

                            if (state.showGrid && (cellW >= 6f || camZoom >= 1.8f)) {
                                val gridColor = Color(0x3394A3B8)
                                for (i in 1 until gw) {
                                    val px = i * cellW
                                    drawLine(gridColor, Offset(px, 0f), Offset(px, size.height), strokeWidth = 0.8f)
                                }
                                for (i in 1 until gh) {
                                    val py = i * cellH
                                    drawLine(gridColor, Offset(0f, py), Offset(size.width, py), strokeWidth = 0.8f)
                                }
                            }

                            // Mirror symmetry guide lines
                            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                            if (state.mirrorX) {
                                val mx = size.width / 2f
                                drawLine(Color(0xAAFACC15), Offset(mx, 0f), Offset(mx, size.height), strokeWidth = 1.8f, pathEffect = dash)
                            }
                            if (state.mirrorY) {
                                val my = size.height / 2f
                                drawLine(Color(0xAAFACC15), Offset(0f, my), Offset(size.width, my), strokeWidth = 1.8f, pathEffect = dash)
                            }

                            // Live Line / Rect / Box / Select drag preview
                            val ps = shapeStart
                            val pe = shapeEnd
                            if (ps != null && pe != null) {
                                if (state.toolMode == TileToolMode.SELECT) {
                                    val minX = min(ps.first, pe.first)
                                    val maxX = max(ps.first, pe.first)
                                    val minY = min(ps.second, pe.second)
                                    val maxY = max(ps.second, pe.second)
                                    drawRect(
                                        color = Color(0x3338BDF8),
                                        topLeft = Offset(minX * cellW, minY * cellH),
                                        size = Size((maxX - minX + 1) * cellW, (maxY - minY + 1) * cellH)
                                    )
                                    drawRect(
                                        color = Color(0xFF38BDF8),
                                        topLeft = Offset(minX * cellW, minY * cellH),
                                        size = Size((maxX - minX + 1) * cellW, (maxY - minY + 1) * cellH),
                                        style = Stroke(width = 2.2f, pathEffect = dash)
                                    )
                                } else {
                                    val previewCells = computeShapeCells(state.toolMode, ps.first, ps.second, pe.first, pe.second)
                                    previewCells.forEach { (pxCell, pyCell) ->
                                        drawRect(
                                            color = Color(0x6638BDF8),
                                            topLeft = Offset(pxCell * cellW, pyCell * cellH),
                                            size = Size(cellW, cellH)
                                        )
                                        drawRect(
                                            color = Color(0xFF7DD3FC),
                                            topLeft = Offset(pxCell * cellW, pyCell * cellH),
                                            size = Size(cellW, cellH),
                                            style = Stroke(width = 1.2f)
                                        )
                                    }
                                }
                            }

                            if (prefs.stylusHoverCursor) {
                                hoverTileCell?.let { (hx, hy) ->
                                    val col = if (hoverTileEraser) Color(0xFFF87171) else Color(0xFF38BDF8)
                                    drawRect(
                                        color = col.copy(alpha = 0.22f),
                                        topLeft = Offset(hx * cellW, hy * cellH),
                                        size = Size(cellW, cellH)
                                    )
                                    drawRect(
                                        color = col,
                                        topLeft = Offset(hx * cellW, hy * cellH),
                                        size = Size(cellW, cellH),
                                        style = Stroke(width = 2.2f)
                                    )
                                }
                            }
                        }
                    }

                    // Floating zoom badge shown only when zoomed in or panned
                    if (camZoom > 1.04f || camPanX != 0f || camPanY != 0f) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xDD0F172A))
                                .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(8.dp))
                                .clickable { resetCamera() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${String.format("%.1f", camZoom)}× ↺",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF7DD3FC)
                            )
                        }
                    }
                }

                // Compact bottom dock for maximum editing room
                Surface(
                    color = Color(0xFF0F172A),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Tool row (horizontally scrollable) + pinned More drawer toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val visibleTools = if (state.activeLayer == TileLayerKind.OBJECTS) {
                                    listOf(TileToolMode.PAINT, TileToolMode.ERASE, TileToolMode.PICK)
                                } else {
                                    TileToolMode.entries.filter { it != TileToolMode.STAMP || state.activeStamp != null }
                                }
                                visibleTools.forEach { mode ->
                                    val selected = state.toolMode == mode
                                    val label = if (mode == TileToolMode.STAMP && state.activeStamp != null) {
                                        "Stamp ${state.activeStamp!!.width}×${state.activeStamp!!.height}"
                                    } else mode.label
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) Color(0xFF0EA5E9) else Color(0xFF1E293B))
                                            .clickable { vm.selectTool(mode) }
                                            .padding(horizontal = 9.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 10.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Color(0xFF020617) else Color.White,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (mapToolsExpanded) Color(0xFF0369A1) else Color(0xFF1E293B))
                                    .border(1.dp, if (mapToolsExpanded) Color(0xFF38BDF8) else Color(0xFF334155), RoundedCornerShape(8.dp))
                                    .clickable { mapToolsExpanded = !mapToolsExpanded }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = "More Map Tools", tint = Color(0xFF38BDF8), modifier = Modifier.size(13.dp))
                                Icon(
                                    imageVector = if (mapToolsExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                    contentDescription = "Toggle Map Tools",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        // Expandable More Tools drawer (scroll-capped so it stays comfortable on small screens)
                        AnimatedVisibility(
                            visible = mapToolsExpanded,
                            enter = expandVertically(),
                            exit = shrinkVertically()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState())
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF090F1D))
                                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Transforms, Symmetry & View
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = state.brushRotationSteps > 0,
                                        onClick = vm::rotateBrush90,
                                        leadingIcon = { Icon(Icons.Default.RotateRight, contentDescription = null, modifier = Modifier.size(13.dp)) },
                                        label = { Text("${state.brushRotationSteps * 90}°", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = state.brushFlipX,
                                        onClick = vm::toggleBrushFlipX,
                                        leadingIcon = { Icon(Icons.Default.Flip, contentDescription = null, modifier = Modifier.size(13.dp)) },
                                        label = { Text("Flip H", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = state.brushFlipY,
                                        onClick = vm::toggleBrushFlipY,
                                        label = { Text("Flip V", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = state.mirrorX,
                                        onClick = vm::toggleMirrorX,
                                        label = { Text("Mir X", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = state.mirrorY,
                                        onClick = vm::toggleMirrorY,
                                        label = { Text("Mir Y", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = state.scatterEnabled,
                                        onClick = vm::toggleScatterMode,
                                        label = {
                                            Text(
                                                if (state.scatterEnabled) "Scatter (${state.scatterTileIds.size})" else "Scatter",
                                                fontSize = 10.sp
                                            )
                                        }
                                    )
                                    FilterChip(
                                        selected = state.autoTileEnabled,
                                        onClick = vm::toggleAutoTile,
                                        leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(13.dp)) },
                                        label = { Text("Auto-Tile", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = state.showGrid,
                                        onClick = vm::toggleGrid,
                                        leadingIcon = { Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(13.dp)) },
                                        label = { Text("Grid", fontSize = 10.sp) }
                                    )
                                    if (camZoom > 1.04f) {
                                        FilterChip(
                                            selected = false,
                                            onClick = resetCamera,
                                            label = { Text("Zoom 1×", fontSize = 10.sp) }
                                        )
                                    }
                                    if (state.activeStamp != null) {
                                        FilterChip(
                                            selected = false,
                                            onClick = vm::clearActiveStamp,
                                            label = { Text("Drop Stamp", fontSize = 10.sp) }
                                        )
                                    }
                                }

                                // Map Sizes (square + wide rectangular + large worlds)
                                Text("Map Size (2-finger pinch to zoom)", fontSize = 9.sp, color = Color(0xFF94A3B8))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    MAP_SIZE_PRESETS.forEach { (pw, ph) ->
                                        FilterChip(
                                            selected = state.gridWidth == pw && state.gridHeight == ph,
                                            onClick = { vm.setGridDimensions(pw, ph) },
                                            label = { Text("${pw}×${ph}", fontSize = 10.sp) }
                                        )
                                    }
                                }

                                // Exports
                                Text("Export", fontSize = 9.sp, color = Color(0xFF94A3B8))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = false,
                                        onClick = { pngExporter.launch("tilemap_${state.gridWidth}x${state.gridHeight}.png") },
                                        label = { Text("PNG", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = { jsonExporter.launch("tilemap_${state.gridWidth}x${state.gridHeight}.json") },
                                        label = { Text("JSON", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = { tmxExporter.launch("tilemap_${state.gridWidth}x${state.gridHeight}.tmx") },
                                        label = { Text("Tiled .TMX", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = { tscnExporter.launch("tilemap_${state.gridWidth}x${state.gridHeight}.tscn") },
                                        label = { Text("Godot .TSCN", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = { zipExporter.launch("tilemap_bundle_${state.gridWidth}x${state.gridHeight}.zip") },
                                        label = { Text("ZIP Bundle", fontSize = 10.sp, color = Color(0xFF38BDF8)) }
                                    )
                                }

                                // Biomes & Boss sprite
                                Text("Auto-Biomes & Stage", fontSize = 9.sp, color = Color(0xFF94A3B8))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = false,
                                        onClick = vm::synthesizeBiomeFromSelectedTile,
                                        leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(13.dp), tint = Color(0xFFFACC15)) },
                                        label = { Text("Biome from Tile", fontSize = 10.sp, color = Color(0xFFFACC15)) }
                                    )
                                    AutoBiomeTheme.entries.forEach { theme ->
                                        FilterChip(
                                            selected = false,
                                            onClick = { vm.applyBiomeTheme(theme) },
                                            label = { Text(theme.label, fontSize = 10.sp) }
                                        )
                                    }
                                    FilterChip(
                                        selected = state.bossConfig.bossSpriteTileId != null &&
                                            state.bossConfig.bossSpriteTileId == state.selectedTileId,
                                        onClick = vm::toggleSelectedSpriteAsBoss,
                                        label = {
                                            Text(
                                                if (state.bossConfig.bossSpriteTileId != null && state.bossConfig.bossSpriteTileId == state.selectedTileId) "Boss Sprite ✓" else "Tile as Boss",
                                                fontSize = 10.sp
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        // Layer-specific bottom picker strip
                        when (state.activeLayer) {
                            TileLayerKind.COLLISION -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = false,
                                        onClick = vm::autoMarkSuggestedSolids,
                                        label = { Text("Auto-Wall Solids", fontSize = 10.sp, color = Color(0xFFFCA5A5)) }
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = vm::autoMarkSelectedTileSolid,
                                        label = { Text("Mark Selected Solid", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = vm::clearCollisionLayer,
                                        label = { Text("Clear Walls", fontSize = 10.sp) }
                                    )
                                }
                            }

                            TileLayerKind.OBJECTS -> {
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(MapObjectType.entries) { type ->
                                        val selected = state.selectedObjectType == type
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (selected) Color(0xFF1E293B) else Color(0xFF090F1D))
                                                .border(
                                                    width = if (selected) 2.dp else 1.dp,
                                                    color = if (selected) Color(type.argb) else Color(0xFF1E293B),
                                                    shape = RoundedCornerShape(9.dp)
                                                )
                                                .clickable { vm.selectObjectType(type) }
                                                .padding(horizontal = 9.dp, vertical = 7.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(type.argb))
                                            ) {
                                                Text(type.badge, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF020617))
                                            }
                                            Text(type.label, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = Color.White)
                                        }
                                    }
                                }
                            }

                            else -> {
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    items(state.palette, key = { it.id }) { entry ->
                                        val inScatter = state.scatterEnabled && entry.id in state.scatterTileIds
                                        val selected = state.selectedTileId == entry.id
                                        val borderCol = when {
                                            inScatter -> Color(0xFFFACC15)
                                            selected -> Color(0xFF38BDF8)
                                            else -> Color(0xFF1E293B)
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier
                                                .widthIn(min = 50.dp, max = 64.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (selected || inScatter) Color(0xFF1E293B) else Color(0xFF090F1D))
                                                .border(
                                                    width = if (selected || inScatter) 2.dp else 1.dp,
                                                    color = borderCol,
                                                    shape = RoundedCornerShape(9.dp)
                                                )
                                                .clickable { vm.selectTile(entry.id) }
                                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                        ) {
                                            Image(
                                                bitmap = entry.bitmap.asImageBitmap(),
                                                contentDescription = entry.name,
                                                contentScale = ContentScale.Fit,
                                                filterQuality = FilterQuality.None,
                                                modifier = Modifier.size(28.dp)
                                            )
                                            Text(
                                                text = entry.name,
                                                fontSize = 8.sp,
                                                fontWeight = if (selected || inScatter) FontWeight.Bold else FontWeight.Medium,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveLoadDialog) {
        SaveLoadMapsDialog(
            currentName = state.mapName,
            currentDimLabel = state.dimLabel,
            savedMaps = state.savedMaps,
            onSave = { name ->
                vm.saveCurrentMap(name)
                showSaveLoadDialog = false
            },
            onSaveCopy = { name ->
                vm.saveCurrentMapAsCopy(name)
                showSaveLoadDialog = false
            },
            onNewMap = {
                vm.createNewMap(state.gridWidth, state.gridHeight)
                showSaveLoadDialog = false
            },
            onLoad = { id ->
                vm.loadSavedMap(id)
                showSaveLoadDialog = false
            },
            onDelete = vm::deleteSavedMap,
            onDismiss = { showSaveLoadDialog = false }
        )
    }

    if (showClearMapConfirm) {
        AlertDialog(
            onDismissRequest = { showClearMapConfirm = false },
            containerColor = Color(0xFF0F172A),
            titleContentColor = Color(0xFFF8FAFC),
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Clear entire tilemap?", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Text(
                    "Clears all Ground, Props, Overhead, Objects, and Collision walls on this ${state.dimLabel} map. You can undo right after.",
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearMapConfirm = false
                        vm.clearMap()
                    }
                ) {
                    Text("Clear All", color = Color(0xFFF87171), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearMapConfirm = false }) {
                    Text("Cancel", fontSize = 12.sp)
                }
            }
        )
    }
}

@Composable
private fun SaveLoadMapsDialog(
    currentName: String,
    currentDimLabel: String,
    savedMaps: List<com.spriteforge.studio.engine.tilemap.SavedMapSummary>,
    onSave: (String) -> Unit,
    onSaveCopy: (String) -> Unit,
    onNewMap: () -> Unit,
    onLoad: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var nameText by remember(currentName) { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0F172A),
        titleContentColor = Color(0xFFF8FAFC),
        textContentColor = Color(0xFFCBD5E1),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Maps Library ($currentDimLabel)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Close",
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(18.dp).clickable(onClick = onDismiss)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it.take(40) },
                    label = { Text("Map name", fontSize = 11.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF38BDF8),
                        unfocusedBorderColor = Color(0xFF334155)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = { onSave(nameText) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onSaveCopy(nameText) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save Copy", fontSize = 11.sp)
                    }
                }

                TextButton(onClick = onNewMap, modifier = Modifier.align(Alignment.Start)) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFF34D399))
                    Text(" New Blank Map", fontSize = 11.sp, color = Color(0xFF34D399))
                }

                if (savedMaps.isEmpty()) {
                    Text(
                        "No saved maps yet. Name your map and tap Save to keep it offline on your device.",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )
                } else {
                    Text("Saved on device (${savedMaps.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8))
                    savedMaps.forEach { summary ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1E293B))
                                .clickable { onLoad(summary.id) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(summary.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${summary.gridWidth}×${summary.gridHeight} tiles", fontSize = 10.sp, color = Color(0xFF94A3B8))
                            }
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete ${summary.name}",
                                tint = Color(0xFFF87171),
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { onDelete(summary.id) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", fontSize = 12.sp)
            }
        }
    )
}

internal fun DrawScope.drawTileLayer(
    cells: List<TilePlacement?>,
    gridWidth: Int,
    gridHeight: Int,
    cellW: Float,
    cellH: Float,
    imagePalette: Map<String, ImageBitmap>
) {
    for (y in 0 until gridHeight) {
        for (x in 0 until gridWidth) {
            val placement = cells.getOrNull(y * gridWidth + x) ?: continue
            val imgBmp = imagePalette[placement.tileId] ?: continue
            val leftPx = (x * cellW).toInt()
            val topPx = (y * cellH).toInt()
            val rightPx = ((x + 1) * cellW).toInt()
            val bottomPx = ((y + 1) * cellH).toInt()
            val dstW = (rightPx - leftPx).coerceAtLeast(1)
            val dstH = (bottomPx - topPx).coerceAtLeast(1)
            val deg = (placement.rotationSteps and 3) * 90f
            val sx = if (placement.flipX) -1f else 1f
            val sy = if (placement.flipY) -1f else 1f

            if (deg == 0f && !placement.flipX && !placement.flipY) {
                drawImage(
                    image = imgBmp,
                    dstOffset = IntOffset(leftPx, topPx),
                    dstSize = IntSize(dstW, dstH),
                    filterQuality = FilterQuality.None
                )
            } else {
                val pivot = Offset(leftPx + dstW / 2f, topPx + dstH / 2f)
                withTransform({
                    if (deg != 0f) rotate(degrees = deg, pivot = pivot)
                    if (placement.flipX || placement.flipY) scale(scaleX = sx, scaleY = sy, pivot = pivot)
                }) {
                    drawImage(
                        image = imgBmp,
                        dstOffset = IntOffset(leftPx, topPx),
                        dstSize = IntSize(dstW, dstH),
                        filterQuality = FilterQuality.None
                    )
                }
            }

            val mask = placement.autoMask
            if (mask >= 0 && cellW >= 8f) {
                val strokeW = (cellW / 14f).coerceIn(1.2f, 3.5f)
                val hl = Color(0x55FFFFFF)
                val sh = Color(0x66000000)
                if ((mask and 1) == 0) {
                    drawLine(hl, Offset(leftPx.toFloat(), topPx + strokeW / 2f), Offset(rightPx.toFloat(), topPx + strokeW / 2f), strokeW)
                }
                if ((mask and 8) == 0) {
                    drawLine(hl, Offset(leftPx + strokeW / 2f, topPx.toFloat()), Offset(leftPx + strokeW / 2f, bottomPx.toFloat()), strokeW)
                }
                if ((mask and 4) == 0) {
                    drawLine(sh, Offset(leftPx.toFloat(), bottomPx - strokeW / 2f), Offset(rightPx.toFloat(), bottomPx - strokeW / 2f), strokeW)
                }
                if ((mask and 2) == 0) {
                    drawLine(sh, Offset(rightPx - strokeW / 2f, topPx.toFloat()), Offset(rightPx - strokeW / 2f, bottomPx.toFloat()), strokeW)
                }
            }
        }
    }
}
