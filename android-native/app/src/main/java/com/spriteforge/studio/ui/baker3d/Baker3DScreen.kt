package com.spriteforge.studio.ui.baker3d

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.spriteforge.studio.domain.model.BayerPattern
import com.spriteforge.studio.domain.model.BuiltInPalettes
import com.spriteforge.studio.domain.model.BuiltInSkinSwap
import com.spriteforge.studio.domain.model.CameraPreset
import com.spriteforge.studio.domain.model.EngineExportFormat
import com.spriteforge.studio.domain.model.EngineExportProfile
import com.spriteforge.studio.domain.model.OutlineShaderMode
import com.spriteforge.studio.domain.model.SpriteExportScale
import com.spriteforge.studio.domain.model.materialFor
import com.spriteforge.studio.domain.model.normalizedVoxelColor
import com.spriteforge.studio.ui.components.DirectionalDpadPreviewPanel
import com.spriteforge.studio.ui.model3d.MaterialSettingsPanel
import com.spriteforge.studio.ui.model3d.VoxelColorEntry
import com.spriteforge.studio.ui.navigation.StudioHeaderAction
import com.spriteforge.studio.ui.navigation.StudioModeBar
import com.spriteforge.studio.ui.navigation.StudioRoutes
import com.spriteforge.studio.ui.navigation.StudioToastBanner
import com.spriteforge.studio.ui.navigation.StudioTopHeader
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

private enum class BakerPreviewMode(val label: String) {
    TURNAROUND("Spin"),
    DPAD_TESTER("8-Way"),
    FULL_ATLAS("Atlas"),
    CELL_GRID("Cells"),
    NORMALS("Norm"),
    EMISSIVE("Glow")
}

private enum class BakerControlTab(val label: String) {
    SETUP("Setup"),
    FX_LIGHT("FX & Light"),
    PALETTE("Palette"),
    EXPORT("Export")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun Baker3DScreen(
    onSwitchMode: (String) -> Unit,
    vm: Baker3DViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var previewMode by remember { mutableStateOf(BakerPreviewMode.TURNAROUND) }
    var activeControlTab by remember { mutableStateOf(BakerControlTab.SETUP) }
    var turnaroundPlaying by remember { mutableStateOf(true) }
    var turnaroundIndex by remember { mutableIntStateOf(0) }
    var dpadSelectedDir by remember { mutableIntStateOf(0) }
    var dpadFrameOffset by remember { mutableIntStateOf(0) }

    val modelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.setModelUri(uri)
    }

    val zipExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) vm.exportBakedZip(uri)
    }

    val gifExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/gif")
    ) { uri ->
        if (uri != null) vm.exportTurnaroundGif(uri, activeDirection = dpadSelectedDir)
    }

    val shownSheet = state.effectiveBakedSheet
    val slicedTiles = remember(shownSheet, state.atlasMetadata) {
        val sheet = shownSheet
        val meta = state.atlasMetadata
        if (sheet == null || meta == null) {
            emptyList()
        } else {
            meta.frames.mapNotNull { frameMeta ->
                runCatching {
                    val r = frameMeta.rect
                    Bitmap.createBitmap(
                        sheet,
                        r.x.coerceIn(0, sheet.width - 1),
                        r.y.coerceIn(0, sheet.height - 1),
                        r.w.coerceAtMost(sheet.width - r.x).coerceAtLeast(1),
                        r.h.coerceAtMost(sheet.height - r.y).coerceAtLeast(1)
                    ).asImageBitmap() to frameMeta
                }.getOrNull()
            }
        }
    }

    LaunchedEffect(slicedTiles.size, previewMode, turnaroundPlaying, state.isBaking, state.frameDelaysMs, dpadSelectedDir) {
        if (slicedTiles.isNotEmpty() && !state.isBaking && turnaroundPlaying) {
            if (previewMode == BakerPreviewMode.TURNAROUND) {
                while (true) {
                    val safeCur = turnaroundIndex.coerceIn(0, slicedTiles.lastIndex)
                    val stepDelay = (state.frameDelaysMs[safeCur] ?: 160).coerceIn(40, 800).toLong()
                    delay(stepDelay)
                    turnaroundIndex = (safeCur + 1) % slicedTiles.size
                }
            } else if (previewMode == BakerPreviewMode.DPAD_TESTER) {
                val dirIndices = slicedTiles.indices.filter { idx ->
                    slicedTiles[idx].second.direction == dpadSelectedDir
                }.ifEmpty { slicedTiles.indices.toList() }
                while (true) {
                    val tileIdx = dirIndices[dpadFrameOffset.coerceIn(0, dirIndices.lastIndex)]
                    val stepDelay = (state.frameDelaysMs[tileIdx] ?: 160).coerceIn(40, 800).toLong()
                    delay(stepDelay)
                    dpadFrameOffset = (dpadFrameOffset + 1) % dirIndices.size
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        vm.syncFromActive3DProject(force = !state.isCustomExternalGlb, silent = true)
    }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        withTimeoutOrNull(1800L) {
            snackbarHostState.showSnackbar(msg)
        }
        snackbarHostState.currentSnackbarData?.dismiss()
        vm.clearMessage()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) { StudioToastBanner(it) } },
        topBar = {
            Column {
                val poseSuffix = if (state.poseUris.size > 1) " · ${state.poseUris.size}p" else ""
                StudioTopHeader(
                    title = state.modelDisplayName ?: "Sprite Baker",
                    subtitle = "${state.config.directions}-Dir · ${state.config.pixelSize}px · ${state.config.exportFormat.label}$poseSuffix",
                    actions = {
                        StudioHeaderAction(
                            icon = Icons.Default.PlayArrow,
                            contentDescription = "Test Baked Hero in Level",
                            enabled = state.bakedSheet != null && !state.isBaking,
                            tint = Color(0xFF34D399),
                            onClick = { onSwitchMode(StudioRoutes.TILEMAP) }
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.ViewInAr,
                            contentDescription = "Sync Active 3D Model",
                            enabled = !state.isBaking,
                            onClick = { vm.syncFromActive3DProject(force = true) }
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.Gif,
                            contentDescription = "Export Animated GIF",
                            enabled = state.bakedSheet != null,
                            onClick = { gifExporter.launch("baked_turnaround.gif") }
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.DeleteSweep,
                            contentDescription = "Clear Baker Work",
                            enabled = !state.isBaking && (state.modelUri != null || state.bakedSheet != null),
                            tint = Color(0xFFF87171),
                            onClick = vm::clearBakerWork
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.Archive,
                            contentDescription = "Export Atlas ZIP",
                            enabled = state.bakedSheet != null,
                            tint = Color(0xFF38BDF8),
                            onClick = { zipExporter.launch("baked_spritesheet.zip") }
                        )
                    }
                )
                StudioModeBar(
                    activeRoute = StudioRoutes.BAKER_3D,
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
            // Pinned Preview Section (~38% height) so settings below NEVER scroll the preview off-screen
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.39f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (slicedTiles.isNotEmpty() && !state.isBaking) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BakerPreviewMode.entries.forEach { mode ->
                            val selected = previewMode == mode
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (selected) Color(0xFF0EA5E9) else Color(0xFF0F172A))
                                    .border(
                                        1.dp,
                                        if (selected) Color(0xFF38BDF8) else Color(0xFF1E293B),
                                        RoundedCornerShape(7.dp)
                                    )
                                    .clickable { previewMode = mode }
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = mode.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color(0xFF020617) else Color(0xFFCBD5E1),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF090E1A))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp))
                ) {
                    when {
                        state.isBaking -> {
                            val total = state.bakeTotal.coerceAtLeast(1)
                            val frac = (state.bakeCompleted.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp)
                            ) {
                                Text(
                                    text = "Baking ${state.bakeCompleted} / $total (${(frac * 100f).roundToInt()}%)",
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF38BDF8)
                                )
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                                Text(
                                    text = "Rendering orthographic passes & quantizing...",
                                    fontSize = 10.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                        }

                        previewMode == BakerPreviewMode.CELL_GRID && slicedTiles.isNotEmpty() -> {
                            val meta = state.atlasMetadata
                            val selectedIdx = (state.selectedInspectorCell ?: 0).coerceIn(0, slicedTiles.lastIndex)
                            val selectedMeta = slicedTiles[selectedIdx].second
                            val selectedDelay = state.frameDelaysMs[selectedIdx] ?: 160

                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Cells (${slicedTiles.size})",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = Color.White
                                    )
                                    if (meta != null) {
                                        Text(
                                            text = "${meta.columns}×${meta.rows} · ${meta.tileWidth}×${meta.tileHeight}px",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = Color(0xFF94A3B8)
                                        )
                                    }
                                }

                                val indexedTiles = slicedTiles.mapIndexed { idx, pair -> idx to pair }
                                indexedTiles.chunked(4).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        rowItems.forEach { (idx, tilePair) ->
                                            val isPicked = idx == selectedIdx
                                            val delayMs = state.frameDelaysMs[idx] ?: 160
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (isPicked) Color(0xFF1E293B) else Color(0xFF0F172A))
                                                    .border(
                                                        if (isPicked) 1.5.dp else 1.dp,
                                                        if (isPicked) Color(0xFF38BDF8) else Color(0xFF334155),
                                                        RoundedCornerShape(8.dp)
                                                    )
                                                    .clickable {
                                                        vm.selectInspectorCell(idx)
                                                        turnaroundIndex = idx
                                                    }
                                                    .padding(4.dp)
                                            ) {
                                                Image(
                                                    bitmap = tilePair.first,
                                                    contentDescription = tilePair.second.name,
                                                    contentScale = ContentScale.Fit,
                                                    filterQuality = FilterQuality.None,
                                                    modifier = Modifier.size(34.dp)
                                                )
                                                Text(
                                                    text = "D${tilePair.second.direction}·F${tilePair.second.frame + 1} (${delayMs}ms)",
                                                    fontSize = 8.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = Color(0xFFCBD5E1),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        repeat(4 - rowItems.size) {
                                            Box(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }

                                Text(
                                    text = "Cell #${selectedIdx + 1} (${selectedMeta.rect.x},${selectedMeta.rect.y}) · ${selectedDelay}ms",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFF38BDF8)
                                )
                                Slider(
                                    value = selectedDelay.toFloat(),
                                    onValueChange = { v -> vm.setCellDelayMs(selectedIdx, v.roundToInt()) },
                                    valueRange = 40f..600f
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { vm.applyDelayToAllCells(selectedDelay) }) {
                                        Text("Apply All", fontSize = 10.sp)
                                    }
                                    OutlinedButton(onClick = vm::resetCellDelays) {
                                        Text("Reset", fontSize = 10.sp)
                                    }
                                }
                            }
                        }

                        previewMode == BakerPreviewMode.TURNAROUND && slicedTiles.isNotEmpty() -> {
                            val safeIdx = turnaroundIndex.coerceIn(0, slicedTiles.lastIndex)
                            val meta = slicedTiles[safeIdx].second
                            Box(modifier = Modifier.fillMaxSize()) {
                                Image(
                                    bitmap = slicedTiles[safeIdx].first,
                                    contentDescription = "Turnaround Sprite Frame",
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(14.dp)
                                )
                                Text(
                                    text = "Dir ${meta.direction} · F${meta.frame + 1}",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF38BDF8),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xBB020617))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                IconButton(
                                    onClick = { turnaroundPlaying = !turnaroundPlaying },
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xCC020617))
                                ) {
                                    Icon(
                                        imageVector = if (turnaroundPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Play/Pause Turnaround",
                                        tint = Color(0xFF38BDF8)
                                    )
                                }
                            }
                        }

                        previewMode == BakerPreviewMode.DPAD_TESTER && slicedTiles.isNotEmpty() -> {
                            val dirTiles = slicedTiles.filter { it.second.direction == dpadSelectedDir }
                                .ifEmpty { slicedTiles }
                            val safeTile = dirTiles[dpadFrameOffset.coerceIn(0, dirTiles.lastIndex)]
                            DirectionalDpadPreviewPanel(
                                activeFrameBitmap = safeTile.first,
                                directionsCount = state.config.directions,
                                selectedDirectionIndex = dpadSelectedDir,
                                frameBadgeText = "D${safeTile.second.direction + 1} · F${safeTile.second.frame + 1}",
                                isPlaying = turnaroundPlaying,
                                onTogglePlay = { turnaroundPlaying = !turnaroundPlaying },
                                onSelectDirection = { nextDir ->
                                    dpadSelectedDir = nextDir
                                    dpadFrameOffset = 0
                                }
                            )
                        }

                        previewMode == BakerPreviewMode.NORMALS && state.bakedNormalSheet != null -> {
                            Image(
                                bitmap = state.bakedNormalSheet!!.asImageBitmap(),
                                contentDescription = "Tangent Normal Map (_n.png)",
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp)
                            )
                        }

                        previewMode == BakerPreviewMode.EMISSIVE && state.bakedEmissiveSheet != null -> {
                            Image(
                                bitmap = state.bakedEmissiveSheet!!.asImageBitmap(),
                                contentDescription = "Emissive Glow Mask (_e.png)",
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp)
                            )
                        }

                        shownSheet != null -> {
                            Image(
                                bitmap = shownSheet.asImageBitmap(),
                                contentDescription = "Baked Sprite Sheet",
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp)
                            )
                        }

                        else -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                if (state.modelUri == null) {
                                    Text(
                                        text = "No 3D model loaded yet",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 12.sp
                                    )
                                    OutlinedButton(onClick = { modelPicker.launch(arrayOf("*/*")) }) {
                                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text(" Import .GLB / .glTF", fontSize = 11.sp)
                                    }
                                } else {
                                    Text(
                                        text = "Model ready · ${state.config.directions}-Dir · ${state.config.pixelSize}px",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 11.sp
                                    )
                                    Button(
                                        onClick = vm::bakeSpriteSheet,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF0EA5E9),
                                            contentColor = Color(0xFF020617)
                                        )
                                    ) {
                                        Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" Bake Sprite Sheet", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text(
                                        text = "Bake to unlock Edit 2D & Stage play-test",
                                        color = Color(0xFF64748B),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }

                if (previewMode == BakerPreviewMode.TURNAROUND && slicedTiles.size > 1 && !state.isBaking) {
                    Slider(
                        value = turnaroundIndex.coerceIn(0, slicedTiles.lastIndex).toFloat(),
                        onValueChange = {
                            turnaroundPlaying = false
                            turnaroundIndex = it.roundToInt().coerceIn(0, slicedTiles.lastIndex)
                        },
                        valueRange = 0f..slicedTiles.lastIndex.toFloat(),
                        steps = (slicedTiles.size - 2).coerceAtLeast(0),
                        modifier = Modifier.height(22.dp)
                    )
                }

                // Pinned primary action row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val btnPad = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    OutlinedButton(
                        onClick = { modelPicker.launch(arrayOf("*/*")) },
                        contentPadding = btnPad,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(" GLB", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }

                    Button(
                        onClick = vm::bakeSpriteSheet,
                        enabled = state.modelUri != null && !state.isBaking,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.hasPendingRebake) Color(0xFFF59E0B) else Color(0xFF0EA5E9),
                            contentColor = Color(0xFF020617)
                        ),
                        contentPadding = btnPad,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (state.hasPendingRebake) " Re-bake" else " Bake",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            if (vm.sendBakedSheetTo2DEditor()) {
                                onSwitchMode(StudioRoutes.EDITOR_2D)
                            }
                        },
                        enabled = state.bakedSheet != null && !state.isBaking,
                        contentPadding = btnPad,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Brush, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(" Edit 2D", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }

                    OutlinedButton(
                        onClick = { onSwitchMode(StudioRoutes.TILEMAP) },
                        enabled = state.bakedSheet != null && !state.isBaking,
                        contentPadding = btnPad,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFF34D399))
                        Text(" Stage", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }
                }
            }

            // Tabbed Control Deck below the pinned viewport
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color(0xFF0F172A))
                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(11.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                BakerControlTab.entries.forEach { tab ->
                    val selected = activeControlTab == tab
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) Color(0xFF1E293B) else Color.Transparent)
                            .clickable { activeControlTab = tab }
                            .padding(vertical = 6.dp)
                    ) {
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color(0xFF38BDF8) else Color(0xFF94A3B8),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.61f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (activeControlTab) {
                    BakerControlTab.SETUP -> {
                        Surface(
                            color = Color(0xFF0F172A),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("1-Tap Engine Profiles", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    EngineExportProfile.entries.forEach { profile ->
                                        val matchesProfile = state.config.exportFormat == profile.format &&
                                            state.config.directions == profile.directions &&
                                            state.config.pixelSize == profile.pixelSize
                                        FilterChip(
                                            selected = matchesProfile,
                                            onClick = { vm.applyExportProfile(profile) },
                                            label = { Text(profile.label, fontSize = 11.sp) }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Camera Preset", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                                    OutlinedButton(onClick = vm::cycleCameraPreset) {
                                        Text("Cycle: ${state.config.cameraPreset.label}", fontSize = 11.sp)
                                    }
                                }
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    CameraPreset.entries.forEach { preset ->
                                        FilterChip(
                                            selected = state.config.cameraPreset == preset,
                                            onClick = { vm.selectPreset(preset) },
                                            label = { Text(preset.label, fontSize = 11.sp) }
                                        )
                                    }
                                }

                                Text("Directions & Sprite Size", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(1, 4, 8, 12, 16).forEach { dirs ->
                                        FilterChip(
                                            selected = state.config.directions == dirs,
                                            onClick = { vm.setDirections(dirs) },
                                            label = { Text("${dirs}-Dir", fontSize = 11.sp) }
                                        )
                                    }
                                    listOf(32, 48, 64, 96, 128).forEach { px ->
                                        FilterChip(
                                            selected = state.config.pixelSize == px,
                                            onClick = { vm.setPixelSize(px) },
                                            label = { Text("${px}px", fontSize = 11.sp) }
                                        )
                                    }
                                    FilterChip(
                                        selected = !state.config.paletteLocked,
                                        onClick = vm::togglePaletteLocked,
                                        label = {
                                            Text(
                                                if (!state.config.paletteLocked) "True Color" else "Palette Lock",
                                                fontSize = 11.sp
                                            )
                                        }
                                    )
                                    FilterChip(
                                        selected = state.config.addOutline,
                                        onClick = vm::toggleOutline,
                                        label = { Text("1px Outline", fontSize = 11.sp) }
                                    )
                                }

                                Text("Engine Metadata Format", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    EngineExportFormat.entries.forEach { format ->
                                        FilterChip(
                                            selected = state.config.exportFormat == format,
                                            onClick = { vm.selectExportFormat(format) },
                                            label = { Text(format.label, fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    BakerControlTab.FX_LIGHT -> {
                        if (state.hasPendingRebake) {
                            PendingRebakeBanner(onRebake = vm::bakeSpriteSheet)
                        }
                        Surface(
                            color = Color(0xFF0F172A),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Dithering & Edge Shader", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    BayerPattern.entries.forEach { pattern ->
                                        FilterChip(
                                            selected = state.config.ditherPattern == pattern,
                                            onClick = { vm.selectDitherPattern(pattern) },
                                            label = { Text("Bayer ${pattern.label}", fontSize = 11.sp) }
                                        )
                                    }
                                }

                                if (state.config.ditherPattern != BayerPattern.NONE) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Dither Strength", fontSize = 11.sp, color = Color(0xFF94A3B8))
                                        Text(
                                            "${(state.config.ditherStrength * 100f).roundToInt()}%",
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = Color(0xFF38BDF8)
                                        )
                                    }
                                    Slider(
                                        value = state.config.ditherStrength,
                                        onValueChange = vm::setDitherStrength,
                                        valueRange = 0f..1f
                                    )
                                }

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    OutlineShaderMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = (if (!state.config.addOutline) OutlineShaderMode.OFF else state.config.outlineMode) == mode,
                                            onClick = { vm.selectOutlineMode(mode) },
                                            label = { Text("Edge: ${mode.label}", fontSize = 11.sp) }
                                        )
                                    }
                                    FilterChip(
                                        selected = state.config.paletteLocked,
                                        onClick = vm::togglePaletteLocked,
                                        label = { Text("Palette Lock", fontSize = 11.sp) }
                                    )
                                }

                                Text("Lighting & Depth Passes", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = state.config.enableRimLight,
                                        onClick = vm::toggleRimLight,
                                        label = { Text("Rim Light", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = state.config.secondaryRimEnabled,
                                        onClick = vm::toggleSecondaryRim,
                                        label = { Text("Warm Counter-Rim", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = state.config.enableAmbientOcclusion,
                                        onClick = vm::toggleAmbientOcclusion,
                                        label = { Text("Fake AO", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = state.config.enableFloorShadow,
                                        onClick = vm::toggleFloorShadow,
                                        label = { Text("Floor Shadow", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = state.config.enableEmissiveBloom,
                                        onClick = vm::toggleEmissiveBloom,
                                        label = { Text("Emissive Bloom", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = state.config.anchorBottomCenter,
                                        onClick = vm::toggleAnchorBottomCenter,
                                        label = { Text("Anchor Lock", fontSize = 11.sp) }
                                    )
                                }

                                if (state.config.enableEmissiveBloom) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Bloom Glow Intensity", fontSize = 11.sp, color = Color(0xFF94A3B8))
                                        Text(
                                            "${(state.config.bloomIntensity * 100f).roundToInt()}%",
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = Color(0xFF38BDF8)
                                        )
                                    }
                                    Slider(
                                        value = state.config.bloomIntensity,
                                        onValueChange = vm::setBloomIntensity,
                                        valueRange = 0.1f..1.0f
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Key Light Azimuth", fontSize = 11.sp, color = Color(0xFF94A3B8))
                                    Text(
                                        "${state.config.keyLightAngleDeg.roundToInt()}°",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color(0xFF38BDF8)
                                    )
                                }
                                Slider(
                                    value = state.config.keyLightAngleDeg,
                                    onValueChange = vm::setKeyLightAngleDeg,
                                    valueRange = -180f..180f
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Key Light Elevation", fontSize = 11.sp, color = Color(0xFF94A3B8))
                                    Text(
                                        "${state.config.keyLightElevationDeg.roundToInt()}°",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color(0xFF38BDF8)
                                    )
                                }
                                Slider(
                                    value = state.config.keyLightElevationDeg,
                                    onValueChange = vm::setKeyLightElevationDeg,
                                    valueRange = 20f..85f
                                )

                                val rimSwatches = remember {
                                    listOf(
                                        0xFF73CCFFL to "Cyan",
                                        0xFFF59E0BL to "Amber",
                                        0xFFF472B6L to "Rose",
                                        0xFF34D399L to "Mint",
                                        0xFFE2E8F0L to "White"
                                    )
                                }
                                if (state.config.enableRimLight) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Rim Tint", fontSize = 11.sp, color = Color(0xFF94A3B8))
                                        rimSwatches.forEach { (hex, _) ->
                                            val picked = state.config.rimLightColorHex == hex
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(hex.toInt()))
                                                    .border(
                                                        width = if (picked) 2.5.dp else 1.dp,
                                                        color = if (picked) Color.White else Color(0xFF334155),
                                                        shape = CircleShape
                                                    )
                                                    .clickable { vm.selectRimLightColor(hex) }
                                            )
                                        }
                                    }
                                }
                                if (state.config.secondaryRimEnabled) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Counter-Rim", fontSize = 11.sp, color = Color(0xFF94A3B8))
                                        rimSwatches.forEach { (hex, _) ->
                                            val picked = state.config.secondaryRimColorHex == hex
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(hex.toInt()))
                                                    .border(
                                                        width = if (picked) 2.5.dp else 1.dp,
                                                        color = if (picked) Color.White else Color(0xFF334155),
                                                        shape = CircleShape
                                                    )
                                                    .clickable { vm.selectSecondaryRimColor(hex) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BakerControlTab.PALETTE -> {
                        Surface(
                            color = Color(0xFF0F172A),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (state.bakedSheet != null) {
                                    Text("Skin Variant Preview", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FilterChip(
                                            selected = state.activeSkinPreset == null,
                                            onClick = { vm.selectSkinPreset(null) },
                                            label = { Text("Base", fontSize = 11.sp) }
                                        )
                                        BuiltInSkinSwap.entries.forEach { preset ->
                                            FilterChip(
                                                selected = state.activeSkinPreset == preset,
                                                onClick = { vm.selectSkinPreset(preset) },
                                                label = { Text(preset.label, fontSize = 11.sp) }
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Palette Snap", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                                    OutlinedButton(
                                        onClick = vm::extractPaletteFromSheet,
                                        enabled = state.bakedSheet != null
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text(" Median-Cut 16", fontSize = 11.sp)
                                    }
                                }

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    BuiltInPalettes.ALL.forEach { preset ->
                                        FilterChip(
                                            selected = state.palette == preset.colors,
                                            onClick = { vm.selectPalette(preset) },
                                            label = { Text(preset.name, fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }
                        }

                        if (state.hasPendingRebake) {
                            PendingRebakeBanner(onRebake = vm::bakeSpriteSheet)
                        }

                        MaterialSettingsPanel(
                            selectedColorArgb = state.selectedMaterialColor,
                            properties = state.config.voxelMaterials.materialFor(state.selectedMaterialColor),
                            colorEntries = state.palette.distinct().map { rawColor ->
                                val norm = rawColor.normalizedVoxelColor()
                                VoxelColorEntry(
                                    colorArgb = norm,
                                    count = 0,
                                    properties = state.config.voxelMaterials.materialFor(norm),
                                    isCustomized = state.config.voxelMaterials.containsKey(norm)
                                )
                            },
                            onSelectColor = vm::selectMaterialColor,
                            onMetallicChange = vm::setMaterialMetallic,
                            onRoughnessChange = vm::setMaterialRoughness,
                            onEmissiveChange = vm::setMaterialEmissive,
                            onNoiseChange = vm::setMaterialNoise,
                            onApplyPreset = vm::applyMaterialPreset,
                            onResetColor = vm::resetSelectedMaterial,
                            onResetAll = vm::resetAllMaterials
                        )
                    }

                    BakerControlTab.EXPORT -> {
                        Surface(
                            color = Color(0xFF0F172A),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("ZIP & GIF Output Options", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = state.includeNormalMapInZip,
                                        onClick = vm::toggleIncludeNormalMapInZip,
                                        label = { Text("+ _n.png Normals", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = state.includeEmissiveInZip,
                                        onClick = vm::toggleIncludeEmissiveInZip,
                                        label = { Text("+ _e.png Emissive", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = state.includeFlashInZip,
                                        onClick = vm::toggleIncludeFlashInZip,
                                        label = { Text("+ _flash.png Hit-Flash", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = state.includeSkinVariantsInZip,
                                        onClick = vm::toggleIncludeSkinVariantsInZip,
                                        label = { Text("+ Skin Variants ZIP", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = state.tightTrimPack,
                                        onClick = vm::toggleTightTrimPack,
                                        label = { Text("Tight Trim Pack", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = state.gifActiveDirectionOnly,
                                        onClick = vm::toggleGifScope,
                                        label = {
                                            Text(
                                                if (state.gifActiveDirectionOnly) "GIF: Dir #$dpadSelectedDir" else "GIF: 360° Loop",
                                                fontSize = 11.sp
                                            )
                                        }
                                    )
                                }

                                Text("Export Pixel Scale", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    SpriteExportScale.entries.forEach { scale ->
                                        FilterChip(
                                            selected = state.exportScale == scale,
                                            onClick = { vm.selectExportScale(scale) },
                                            label = { Text(scale.label, fontSize = 11.sp) }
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

@Composable
private fun PendingRebakeBanner(onRebake: () -> Unit) {
    Surface(
        color = Color(0xFF1E1B0E),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f), RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Changes apply to sheet on next Bake",
                fontSize = 11.sp,
                color = Color(0xFFFCD34D),
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onRebake,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                modifier = Modifier.height(28.dp)
            ) {
                Text("Re-bake", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF59E0B))
            }
        }
    }
}

