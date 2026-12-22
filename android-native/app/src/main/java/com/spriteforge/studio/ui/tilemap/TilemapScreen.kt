package com.spriteforge.studio.ui.tilemap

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventType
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
import androidx.compose.ui.unit.min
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
    var showClearMapConfirm by remember { mutableStateOf(false) }
    var mapToolsExpanded by remember { mutableStateOf(false) }
    var hoverTileEraser by remember { mutableStateOf(false) }

    BackHandler(enabled = state.isPlayTestMode) {
        vm.togglePlayTestMode()
    }

    val pngExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) vm.exportMapPng(uri)
    }

    val jsonExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) vm.exportMapJson(uri)
    }

    val tmxExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) vm.exportMapTmx(uri)
    }

    val tscnExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) vm.exportMapGodotTscn(uri)
    }

    val zipExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) vm.exportMapBundleZip(uri)
    }

    val html5Exporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        if (uri != null) vm.exportPlayableHtml5(uri)
    }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        withTimeoutOrNull(1800L) {
            snackbarHostState.showSnackbar(msg)
        }
        snackbarHostState.currentSnackbarData?.dismiss()
        vm.clearMessage()
    }

    val imagePalette = remember(state.palette) {
        state.palette.associate { it.id to it.bitmap.asImageBitmap() }
    }
    val heroImages = remember(state.heroBitmaps) {
        state.heroBitmaps.map { it.asImageBitmap() }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) { StudioToastBanner(it) } },
        topBar = {
            Column {
                StudioTopHeader(
                    title = "Tilemap & HD-2D Stage",
                    subtitle = "${state.activeLayer.label} · ${state.gridSize}×${state.gridSize} · ${state.worldMood.label}",
                    actions = {
                        StudioHeaderAction(
                            icon = Icons.Default.Refresh,
                            contentDescription = "Reload Sprite Palette",
                            onClick = vm::refreshPalette
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.Image,
                            contentDescription = "Export Tilemap PNG",
                            onClick = { pngExporter.launch("tilemap_${state.gridSize}x${state.gridSize}.png") }
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.Archive,
                            contentDescription = "Export Bundle ZIP (PNG + JSON + TMX + HTML5)",
                            tint = Color(0xFF38BDF8),
                            onClick = { zipExporter.launch("tilemap_bundle_${state.gridSize}x${state.gridSize}.zip") }
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.PlayCircle,
                            contentDescription = "Export Playable HTML5 Game",
                            tint = Color(0xFF34D399),
                            onClick = { html5Exporter.launch("shilpypix_game_${state.gridSize}x${state.gridSize}.html") }
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.Layers,
                            contentDescription = "Export Tiled .TMX",
                            onClick = { tmxExporter.launch("tilemap_${state.gridSize}x${state.gridSize}.tmx") }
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
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Single compact top bar for layers + quick Play Test + Clear All so the map gets maximum screen space
            if (!state.isPlayTestMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TileLayerKind.entries.forEach { layer ->
                        val isSelected = state.activeLayer == layer
                        val isVisible = when (layer) {
                            TileLayerKind.GROUND -> state.showGround
                            TileLayerKind.PROPS -> state.showProps
                            TileLayerKind.COLLISION -> state.showCollision
                        }
                        val accentBg = when {
                            layer == TileLayerKind.COLLISION && isSelected -> Color(0xFF7F1D1D)
                            isSelected -> Color(0xFF0369A1)
                            else -> Color(0xFF0F172A)
                        }
                        val accentBorder = when {
                            layer == TileLayerKind.COLLISION && isSelected -> Color(0xFFF87171)
                            isSelected -> Color(0xFF38BDF8)
                            else -> Color(0xFF1E293B)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(accentBg)
                                .border(1.dp, accentBorder, RoundedCornerShape(8.dp))
                                .clickable { vm.selectActiveLayer(layer) }
                                .padding(horizontal = 6.dp, vertical = 7.dp)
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
                                    .size(13.dp)
                                    .clickable { vm.toggleLayerVisibility(layer) }
                            )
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
                    groundCells = state.groundCells,
                    propCells = state.propCells,
                    collisionCells = state.collisionCells,
                    showGround = state.showGround,
                    showProps = state.showProps,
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
                    onExportHtml5Game = { html5Exporter.launch("shilpypix_game_${state.gridSize}x${state.gridSize}.html") },
                    onExitPlayTest = vm::togglePlayTestMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                BoxWithConstraints(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    val side = min(maxWidth, maxHeight)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(side)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF0B1120))
                            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp))
                            .padding(6.dp)
                    ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(
                            state.gridSize,
                            prefs.stylusHoverCursor,
                            prefs.stylusButtonAction
                        ) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val stylus = event.changes.firstOrNull {
                                        it.type == PointerType.Stylus || it.type == PointerType.Eraser
                                    }
                                    if (stylus != null) {
                                        val barrel = event.buttons.isSecondaryPressed || event.buttons.isTertiaryPressed
                                        hoverTileEraser = stylus.type == PointerType.Eraser ||
                                            (barrel && prefs.stylusButtonAction == StylusButtonAction.ERASE)
                                        when (event.type) {
                                            PointerEventType.Enter, PointerEventType.Move -> {
                                                if (prefs.stylusHoverCursor) {
                                                    val cellPx = size.width.toFloat() / state.gridSize
                                                    val gx = floor(stylus.position.x / cellPx).toInt()
                                                    val gy = floor(stylus.position.y / cellPx).toInt()
                                                    hoverTileCell = if (gx in 0 until state.gridSize && gy in 0 until state.gridSize) {
                                                        gx to gy
                                                    } else null
                                                } else {
                                                    hoverTileCell = null
                                                }
                                            }
                                            PointerEventType.Exit -> {
                                                hoverTileCell = null
                                                hoverTileEraser = false
                                            }
                                            else -> Unit
                                        }
                                    } else if (event.type == PointerEventType.Exit) {
                                        hoverTileCell = null
                                    }
                                }
                            }
                        }
                        .pointerInput(
                            state.gridSize,
                            state.toolMode,
                            state.selectedTileId,
                            state.brushRotationSteps,
                            state.activeLayer,
                            state.autoTileEnabled,
                            prefs.stylusOnlyDraw,
                            prefs.stylusButtonAction
                        ) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downIsStylus = down.type == PointerType.Stylus || down.type == PointerType.Eraser
                                if (prefs.stylusOnlyDraw && !downIsStylus) {
                                    do {
                                        val ev = awaitPointerEvent()
                                        ev.changes.forEach { it.consume() }
                                    } while (ev.changes.any { it.pressed })
                                    return@awaitEachGesture
                                }

                                val cellPx = size.width.toFloat() / state.gridSize
                                val downForceErase = down.type == PointerType.Eraser ||
                                    (downIsStylus && prefs.stylusButtonAction == StylusButtonAction.ERASE &&
                                        (currentEvent.buttons.isSecondaryPressed || currentEvent.buttons.isTertiaryPressed))
                                vm.interactWithCell(
                                    floor(down.position.x / cellPx).toInt(),
                                    floor(down.position.y / cellPx).toInt(),
                                    isDrag = false,
                                    forceErase = downForceErase
                                )

                                do {
                                    val event = awaitPointerEvent()
                                    val ch = event.changes.firstOrNull { it.pressed } ?: continue
                                    val chIsStylus = ch.type == PointerType.Stylus || ch.type == PointerType.Eraser
                                    val forceErase = ch.type == PointerType.Eraser ||
                                        (chIsStylus && prefs.stylusButtonAction == StylusButtonAction.ERASE &&
                                            (event.buttons.isSecondaryPressed || event.buttons.isTertiaryPressed))
                                    val gx = floor(ch.position.x / cellPx).toInt()
                                    val gy = floor(ch.position.y / cellPx).toInt()
                                    if (chIsStylus && prefs.stylusHoverCursor) {
                                        hoverTileCell = if (gx in 0 until state.gridSize && gy in 0 until state.gridSize) gx to gy else null
                                        hoverTileEraser = forceErase
                                    }
                                    vm.interactWithCell(gx, gy, isDrag = true, forceErase = forceErase)
                                    ch.consume()
                                } while (event.changes.any { it.pressed })
                            }
                        }
                ) {
                    val n = state.gridSize
                    val cellW = size.width / n
                    val cellH = size.height / n

                    val checkLight = Color(0xFF141E33)
                    val checkDark = Color(0xFF0E1628)
                    for (y in 0 until n) {
                        for (x in 0 until n) {
                            drawRect(
                                color = if (((x + y) and 1) == 0) checkLight else checkDark,
                                topLeft = Offset(x * cellW, y * cellH),
                                size = Size(ceil(cellW + 0.5f), ceil(cellH + 0.5f))
                            )
                        }
                    }

                    if (state.showGround) {
                        drawTileLayer(state.groundCells, n, cellW, cellH, imagePalette)
                    }
                    if (state.showProps) {
                        drawTileLayer(state.propCells, n, cellW, cellH, imagePalette)
                    }
                    if (state.showCollision) {
                        val solidFill = Color(0x66EF4444)
                        val solidStroke = Color(0xCCFCA5A5)
                        for (y in 0 until n) {
                            for (x in 0 until n) {
                                if (state.collisionCells.getOrNull(y * n + x) == true) {
                                    val left = x * cellW
                                    val top = y * cellH
                                    drawRect(
                                        color = solidFill,
                                        topLeft = Offset(left + 1f, top + 1f),
                                        size = Size((cellW - 2f).coerceAtLeast(1f), (cellH - 2f).coerceAtLeast(1f))
                                    )
                                    drawRect(
                                        color = solidStroke,
                                        topLeft = Offset(left + 1f, top + 1f),
                                        size = Size((cellW - 2f).coerceAtLeast(1f), (cellH - 2f).coerceAtLeast(1f)),
                                        style = Stroke(width = 1.5f)
                                    )
                                    drawLine(solidStroke, Offset(left + 3f, top + 3f), Offset(left + cellW - 3f, top + cellH - 3f), 1.5f)
                                    drawLine(solidStroke, Offset(left + cellW - 3f, top + 3f), Offset(left + 3f, top + cellH - 3f), 1.5f)
                                }
                            }
                        }
                    }

                    if (state.showGrid) {
                        val gridColor = Color(0x3894A3B8)
                        for (i in 1 until n) {
                            val px = i * cellW
                            val py = i * cellH
                            drawLine(gridColor, Offset(px, 0f), Offset(px, size.height), strokeWidth = 1f)
                            drawLine(gridColor, Offset(0f, py), Offset(size.width, py), strokeWidth = 1f)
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
                                style = Stroke(width = 2.4f)
                            )
                        }
                    }
                    }
                }
                }

                // Compact bottom dock for maximum full-screen map editing; extra options expand in drawer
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
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TileToolMode.entries.forEach { mode ->
                                val selected = state.toolMode == mode
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) Color(0xFF0EA5E9) else Color(0xFF1E293B))
                                        .clickable { vm.selectTool(mode) }
                                        .padding(vertical = 7.dp)
                                ) {
                                    Text(
                                        text = mode.label,
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color(0xFF020617) else Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (state.brushRotationSteps > 0) Color(0xFF0369A1) else Color(0xFF1E293B))
                                    .clickable(onClick = vm::rotateBrush90)
                                    .padding(horizontal = 6.dp, vertical = 7.dp)
                            ) {
                                Icon(Icons.Default.RotateRight, contentDescription = "Rotate Tile 90°", tint = Color.White, modifier = Modifier.size(13.dp))
                                Text("${state.brushRotationSteps * 90}°", fontSize = 10.sp, color = Color.White, maxLines = 1, softWrap = false)
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (mapToolsExpanded) Color(0xFF0369A1) else Color(0xFF1E293B))
                                    .border(1.dp, if (mapToolsExpanded) Color(0xFF38BDF8) else Color(0xFF334155), RoundedCornerShape(8.dp))
                                    .clickable { mapToolsExpanded = !mapToolsExpanded }
                                    .padding(horizontal = 7.dp, vertical = 7.dp)
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = "Map Tools", tint = Color(0xFF38BDF8), modifier = Modifier.size(13.dp))
                                Icon(
                                    imageVector = if (mapToolsExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                    contentDescription = "Toggle Map Tools",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = mapToolsExpanded,
                            enter = expandVertically(),
                            exit = shrinkVertically()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF090F1D))
                                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = state.autoTileEnabled,
                                        onClick = vm::toggleAutoTile,
                                        leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        label = { Text("Auto-Tile", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = state.showGrid,
                                        onClick = vm::toggleGrid,
                                        leadingIcon = { Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        label = { Text("Grid", fontSize = 10.sp) }
                                    )
                                    listOf(8, 12, 16).forEach { size ->
                                        FilterChip(
                                            selected = state.gridSize == size,
                                            onClick = { vm.setGridSize(size) },
                                            label = { Text("${size}×${size}", fontSize = 10.sp) }
                                        )
                                    }
                                    FilterChip(
                                        selected = false,
                                        onClick = { jsonExporter.launch("tilemap_${state.gridSize}x${state.gridSize}.json") },
                                        label = { Text("JSON", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = { tscnExporter.launch("tilemap_${state.gridSize}x${state.gridSize}.tscn") },
                                        label = { Text("Godot .TSCN", fontSize = 10.sp) }
                                    )
                                }

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = false,
                                        onClick = vm::synthesizeBiomeFromSelectedTile,
                                        leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFFFACC15)) },
                                        label = { Text("Biome from Tile", fontSize = 10.sp, color = Color(0xFFFACC15), maxLines = 1, softWrap = false) }
                                    )
                                    AutoBiomeTheme.entries.forEach { theme ->
                                        FilterChip(
                                            selected = false,
                                            onClick = { vm.applyBiomeTheme(theme) },
                                            label = { Text(theme.label, fontSize = 10.sp, maxLines = 1, softWrap = false) }
                                        )
                                    }
                                    FilterChip(
                                        selected = state.bossConfig.bossSpriteTileId != null &&
                                            state.bossConfig.bossSpriteTileId == state.selectedTileId,
                                        onClick = vm::toggleSelectedSpriteAsBoss,
                                        label = {
                                            Text(
                                                text = if (state.bossConfig.bossSpriteTileId != null && state.bossConfig.bossSpriteTileId == state.selectedTileId) "Boss Sprite ✓" else "Tile as Boss",
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        if (state.activeLayer == TileLayerKind.COLLISION) {
                            Text(
                                text = "Collision Active — Tap or drag cells to toggle solid walls",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFFCA5A5)
                            )
                        } else {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(state.palette, key = { it.id }) { entry ->
                                    val selected = state.selectedTileId == entry.id
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier
                                            .widthIn(min = 52.dp, max = 68.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (selected) Color(0xFF1E293B) else Color(0xFF090F1D))
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) Color(0xFF38BDF8) else Color(0xFF1E293B),
                                                shape = RoundedCornerShape(9.dp)
                                            )
                                            .clickable { vm.selectTile(entry.id) }
                                            .padding(horizontal = 5.dp, vertical = 4.dp)
                                    ) {
                                        Image(
                                            bitmap = entry.bitmap.asImageBitmap(),
                                            contentDescription = entry.name,
                                            contentScale = ContentScale.Fit,
                                            filterQuality = FilterQuality.None,
                                            modifier = Modifier.size(30.dp)
                                        )
                                        Text(
                                            text = entry.name,
                                            fontSize = 9.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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

    if (showClearMapConfirm) {
        AlertDialog(
            onDismissRequest = { showClearMapConfirm = false },
            containerColor = Color(0xFF0F172A),
            titleContentColor = Color(0xFFF8FAFC),
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Clear entire tilemap?", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Text(
                    "This clears all ground tiles, props, and collision walls on this ${state.gridSize}×${state.gridSize} map.",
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

internal fun DrawScope.drawTileLayer(
    cells: List<TilePlacement?>,
    gridSize: Int,
    cellW: Float,
    cellH: Float,
    imagePalette: Map<String, ImageBitmap>
) {
    for (y in 0 until gridSize) {
        for (x in 0 until gridSize) {
            val placement = cells.getOrNull(y * gridSize + x) ?: continue
            val imgBmp = imagePalette[placement.tileId] ?: continue
            val leftPx = (x * cellW).toInt()
            val topPx = (y * cellH).toInt()
            val rightPx = ((x + 1) * cellW).toInt()
            val bottomPx = ((y + 1) * cellH).toInt()
            val dstW = (rightPx - leftPx).coerceAtLeast(1)
            val dstH = (bottomPx - topPx).coerceAtLeast(1)
            val deg = (placement.rotationSteps and 3) * 90f

            if (deg == 0f) {
                drawImage(
                    image = imgBmp,
                    dstOffset = IntOffset(leftPx, topPx),
                    dstSize = IntSize(dstW, dstH),
                    filterQuality = FilterQuality.None
                )
            } else {
                withTransform({
                    rotate(
                        degrees = deg,
                        pivot = Offset(leftPx + dstW / 2f, topPx + dstH / 2f)
                    )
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
            if (mask >= 0) {
                val strokeW = (cellW / 14f).coerceIn(1.5f, 4f)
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
