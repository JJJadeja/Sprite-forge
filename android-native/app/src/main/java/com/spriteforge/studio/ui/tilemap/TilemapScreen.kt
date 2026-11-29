package com.spriteforge.studio.ui.tilemap

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.spriteforge.studio.ui.navigation.StudioModeBar
import com.spriteforge.studio.ui.navigation.StudioRoutes
import kotlin.math.ceil
import kotlin.math.floor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TilemapScreen(
    onSwitchMode: (String) -> Unit,
    vm: TilemapViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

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

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearMessage()
    }

    val imagePalette = remember(state.palette) {
        state.palette.associate { it.id to it.bitmap.asImageBitmap() }
    }
    val heroImages = remember(state.heroBitmaps) {
        state.heroBitmaps.map { it.asImageBitmap() }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Column {
                            Text("Tilemap & Collision", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${state.activeLayer.label} · ${state.gridSize}×${state.gridSize} · Rot ${(state.brushRotationSteps * 90)}°",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF94A3B8),
                                maxLines = 1
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = vm::refreshPalette) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reload Sprite Palette")
                        }
                        IconButton(onClick = { pngExporter.launch("tilemap_${state.gridSize}x${state.gridSize}.png") }) {
                            Icon(Icons.Default.Image, contentDescription = "Export Tilemap PNG")
                        }
                        IconButton(onClick = { jsonExporter.launch("tilemap_${state.gridSize}x${state.gridSize}.json") }) {
                            Icon(Icons.Default.Archive, contentDescription = "Export Tilemap JSON")
                        }
                        IconButton(onClick = { tmxExporter.launch("tilemap_${state.gridSize}x${state.gridSize}.tmx") }) {
                            Icon(Icons.Default.Layers, contentDescription = "Export Tiled .TMX")
                        }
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
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Active Layer + Visibility Switcher
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(TileLayerKind.entries) { layer ->
                    val isSelected = state.activeLayer == layer
                    val isVisible = when (layer) {
                        TileLayerKind.GROUND -> state.showGround
                        TileLayerKind.PROPS -> state.showProps
                        TileLayerKind.COLLISION -> state.showCollision
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = { vm.selectActiveLayer(layer) },
                        trailingIcon = {
                            Icon(
                                imageVector = if (isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Toggle ${layer.label}",
                                modifier = Modifier
                                    .size(15.dp)
                                    .clickable { vm.toggleLayerVisibility(layer) }
                            )
                        },
                        label = {
                            Text(
                                text = layer.label,
                                fontSize = 11.sp,
                                color = if (layer == TileLayerKind.COLLISION && isSelected) Color(0xFFFCA5A5) else Color.Unspecified
                            )
                        }
                    )
                }
                item {
                    FilterChip(
                        selected = state.autoTileEnabled,
                        onClick = vm::toggleAutoTile,
                        leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Auto-Tile", fontSize = 11.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.isPlayTestMode,
                        onClick = vm::togglePlayTestMode,
                        leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text(if (state.isPlayTestMode) "Stop Test" else "Play Test", fontSize = 11.sp) }
                    )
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
                    heroName = state.heroName,
                    heroFrames = heroImages,
                    heroDirections = state.heroDirections,
                    heroFrameDelayMs = state.heroFrameDelayMs,
                    onToggleCollisionOverlay = { vm.toggleLayerVisibility(TileLayerKind.COLLISION) },
                    onExitPlayTest = vm::togglePlayTestMode
                )
            } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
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
                            state.toolMode,
                            state.selectedTileId,
                            state.brushRotationSteps,
                            state.activeLayer,
                            state.autoTileEnabled
                        ) {
                            detectTapGestures { offset ->
                                val cellPx = size.width.toFloat() / state.gridSize
                                val gx = floor(offset.x / cellPx).toInt()
                                val gy = floor(offset.y / cellPx).toInt()
                                vm.interactWithCell(gx, gy, isDrag = false)
                            }
                        }
                        .pointerInput(
                            state.gridSize,
                            state.toolMode,
                            state.selectedTileId,
                            state.brushRotationSteps,
                            state.activeLayer,
                            state.autoTileEnabled
                        ) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val cellPx = size.width.toFloat() / state.gridSize
                                val gx = floor(change.position.x / cellPx).toInt()
                                val gy = floor(change.position.y / cellPx).toInt()
                                vm.interactWithCell(gx, gy, isDrag = true)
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
                }
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(TileToolMode.entries) { mode ->
                    FilterChip(
                        selected = state.toolMode == mode,
                        onClick = { vm.selectTool(mode) },
                        label = { Text(mode.label, fontSize = 11.sp) }
                    )
                }
                item {
                    OutlinedButton(onClick = vm::rotateBrush90) {
                        Icon(Icons.Default.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" ${state.brushRotationSteps * 90}°", fontSize = 11.sp)
                    }
                }
                item {
                    FilterChip(
                        selected = state.showGrid,
                        onClick = vm::toggleGrid,
                        leadingIcon = { Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Grid", fontSize = 11.sp) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(listOf(8, 12, 16)) { size ->
                        FilterChip(
                            selected = state.gridSize == size,
                            onClick = { vm.setGridSize(size) },
                            label = { Text("${size}×${size}", fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedButton(onClick = vm::clearMap) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Clear", fontSize = 11.sp)
                }
            }

            Text(
                text = if (state.activeLayer == TileLayerKind.COLLISION) {
                    "Collision Active — Tap or drag cells to paint Solid walls"
                } else {
                    "Tile Palette (${state.activeLayer.label} Layer)"
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (state.activeLayer == TileLayerKind.COLLISION) Color(0xFFFCA5A5) else Color(0xFFCBD5E1)
            )

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.palette, key = { it.id }) { entry ->
                    val selected = state.selectedTileId == entry.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .widthIn(min = 68.dp, max = 88.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) Color(0xFF1E293B) else Color(0xFF0F172A))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) Color(0xFF38BDF8) else Color(0xFF1E293B),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { vm.selectTile(entry.id) }
                            .padding(8.dp)
                    ) {
                        Image(
                            bitmap = entry.bitmap.asImageBitmap(),
                            contentDescription = entry.name,
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = entry.name,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (entry.isBuiltIn) "Starter" else "${entry.width}×${entry.height}",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
            }
            }
        }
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
