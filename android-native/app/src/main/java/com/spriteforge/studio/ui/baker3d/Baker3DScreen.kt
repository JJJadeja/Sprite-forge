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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.spriteforge.studio.ui.navigation.StudioModeBar
import com.spriteforge.studio.ui.navigation.StudioRoutes
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class BakerPreviewMode(val label: String) {
    TURNAROUND("Turnaround"),
    DPAD_TESTER("8-Way Test"),
    FULL_ATLAS("Full Atlas"),
    CELL_GRID("Cell Grid"),
    NORMALS("Normals"),
    EMISSIVE("Emissive")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Baker3DScreen(
    onSwitchMode: (String) -> Unit,
    vm: Baker3DViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var previewMode by remember { mutableStateOf(BakerPreviewMode.TURNAROUND) }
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

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearMessage()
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
                            Text("3D-to-2D Sprite Baker", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            val poseSuffix = if (state.poseUris.size > 1) " · ${state.poseUris.size} poses" else ""
                            Text(
                                text = (state.modelDisplayName ?: "Select a local .glb or .gltf model") + poseSuffix,
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8),
                                maxLines = 1
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            enabled = state.bakedSheet != null,
                            onClick = { gifExporter.launch("baked_turnaround.gif") }
                        ) {
                            Icon(Icons.Default.Gif, contentDescription = "Export Animated GIF")
                        }
                        IconButton(
                            enabled = state.bakedSheet != null,
                            onClick = { zipExporter.launch("baked_spritesheet.zip") }
                        ) {
                            Icon(Icons.Default.Archive, contentDescription = "Export Atlas ZIP")
                        }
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
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (slicedTiles.isNotEmpty() && !state.isBaking) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(BakerPreviewMode.entries) { mode ->
                            FilterChip(
                                selected = previewMode == mode,
                                onClick = { previewMode = mode },
                                label = { Text(mode.label, fontSize = 11.sp) }
                            )
                        }
                    }
                    if (previewMode == BakerPreviewMode.TURNAROUND) {
                        val safeIdx = turnaroundIndex.coerceIn(0, slicedTiles.lastIndex)
                        val meta = slicedTiles[safeIdx].second
                        Text(
                            text = "Dir ${meta.direction} · F${meta.frame + 1}",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF38BDF8)
                        )
                    } else if (previewMode == BakerPreviewMode.NORMALS) {
                        Text(
                            text = "_n.png",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFA78BFA)
                        )
                    } else if (previewMode == BakerPreviewMode.EMISSIVE) {
                        Text(
                            text = "_e.png",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFFCD34D)
                        )
                    }
                }
            }

            if (previewMode == BakerPreviewMode.CELL_GRID && slicedTiles.isNotEmpty() && !state.isBaking) {
                val meta = state.atlasMetadata
                val selectedIdx = (state.selectedInspectorCell ?: 0).coerceIn(0, slicedTiles.lastIndex)
                val selectedMeta = slicedTiles[selectedIdx].second
                val selectedDelay = state.frameDelaysMs[selectedIdx] ?: 160

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0F172A))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp))
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Packed Cells (${slicedTiles.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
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
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowItems.forEach { (idx, tilePair) ->
                                val isPicked = idx == selectedIdx
                                val delayMs = state.frameDelaysMs[idx] ?: 160
                                val isCustom = state.frameDelaysMs.containsKey(idx)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isPicked) Color(0xFF1E293B) else Color(0xFF090D16))
                                        .border(
                                            width = if (isPicked) 2.dp else 1.dp,
                                            color = if (isPicked) Color(0xFF38BDF8) else Color(0xFF334155),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            vm.selectInspectorCell(idx)
                                            turnaroundIndex = idx
                                        }
                                        .padding(6.dp)
                                ) {
                                    Image(
                                        bitmap = tilePair.first,
                                        contentDescription = tilePair.second.name,
                                        contentScale = ContentScale.Fit,
                                        filterQuality = FilterQuality.None,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = "D${tilePair.second.direction}·F${tilePair.second.frame + 1}",
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color.White
                                    )
                                    Text(
                                        text = if (isCustom) "*${delayMs}ms" else "${delayMs}ms",
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (isCustom) Color(0xFFFCD34D) else Color(0xFF94A3B8)
                                    )
                                }
                            }
                            repeat(4 - rowItems.size) {
                                Box(modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    Text(
                        text = "Cell #${selectedIdx + 1} (${selectedMeta.rect.x},${selectedMeta.rect.y}) · Hold Delay: ${selectedDelay}ms",
                        fontSize = 11.sp,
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
                            Text("Apply ${selectedDelay}ms All", fontSize = 11.sp)
                        }
                        OutlinedButton(onClick = vm::resetCellDelays) {
                            Text("Reset Timings", fontSize = 11.sp)
                        }
                    }
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(224.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF0F172A))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(18.dp))
                ) {
                    when {
                        state.isBaking -> {
                            val total = state.bakeTotal.coerceAtLeast(1)
                            val frac = (state.bakeCompleted.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp)
                            ) {
                                Text(
                                    text = "Baking ${state.bakeCompleted} / $total frames (${(frac * 100f).roundToInt()}%)",
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF38BDF8)
                                )
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                                Text(
                                    text = "Rendering Filament orthographic passes & palette quantizing...",
                                    fontSize = 11.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                        }

                        previewMode == BakerPreviewMode.TURNAROUND && slicedTiles.isNotEmpty() -> {
                            val safeIdx = turnaroundIndex.coerceIn(0, slicedTiles.lastIndex)
                            Box(modifier = Modifier.fillMaxSize()) {
                                Image(
                                    bitmap = slicedTiles[safeIdx].first,
                                    contentDescription = "Turnaround Sprite Frame",
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp)
                                )
                                IconButton(
                                    onClick = { turnaroundPlaying = !turnaroundPlaying },
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp)
                                        .size(36.dp)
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
                                    .padding(12.dp)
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
                                    .padding(12.dp)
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
                                    .padding(12.dp)
                            )
                        }

                        else -> {
                            Text(
                                text = if (state.modelUri == null) "Import a local .glb / .gltf file"
                                else "Model ready · Tap Bake Sheet",
                                color = Color(0xFF94A3B8),
                                fontSize = 13.sp
                            )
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
                        steps = (slicedTiles.size - 2).coerceAtLeast(0)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { modelPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(17.dp))
                    Text(" GLB", fontSize = 11.sp)
                }

                Button(
                    onClick = vm::bakeSpriteSheet,
                    enabled = state.modelUri != null && !state.isBaking,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                    Text(" Bake", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = {
                        if (vm.sendBakedSheetTo2DEditor()) {
                            onSwitchMode(StudioRoutes.EDITOR_2D)
                        }
                    },
                    enabled = state.bakedSheet != null && !state.isBaking,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Brush, contentDescription = null, modifier = Modifier.size(17.dp))
                    Text(" Edit 2D", fontSize = 11.sp)
                }
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    FilterChip(
                        selected = state.includeNormalMapInZip,
                        onClick = vm::toggleIncludeNormalMapInZip,
                        label = { Text("+ _n.png Normals", fontSize = 11.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.includeEmissiveInZip,
                        onClick = vm::toggleIncludeEmissiveInZip,
                        label = { Text("+ _e.png Emissive", fontSize = 11.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.includeFlashInZip,
                        onClick = vm::toggleIncludeFlashInZip,
                        label = { Text("+ _flash.png Hit-Flash", fontSize = 11.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.includeSkinVariantsInZip,
                        onClick = vm::toggleIncludeSkinVariantsInZip,
                        label = { Text("+ Skin Variants ZIP", fontSize = 11.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.tightTrimPack,
                        onClick = vm::toggleTightTrimPack,
                        label = { Text("Tight Trim Pack", fontSize = 11.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.gifActiveDirectionOnly,
                        onClick = vm::toggleGifScope,
                        label = { Text(if (state.gifActiveDirectionOnly) "GIF: Dir #$dpadSelectedDir" else "GIF: 360° Loop", fontSize = 11.sp) }
                    )
                }
                items(SpriteExportScale.entries) { scale ->
                    FilterChip(
                        selected = state.exportScale == scale,
                        onClick = { vm.selectExportScale(scale) },
                        label = { Text("Scale: ${scale.label}", fontSize = 11.sp) }
                    )
                }
            }

            if (state.bakedSheet != null) {
                Text("Skin Variant Preview", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = state.activeSkinPreset == null,
                            onClick = { vm.selectSkinPreset(null) },
                            label = { Text("Base", fontSize = 11.sp) }
                        )
                    }
                    items(BuiltInSkinSwap.entries) { preset ->
                        FilterChip(
                            selected = state.activeSkinPreset == preset,
                            onClick = { vm.selectSkinPreset(preset) },
                            label = { Text(preset.label, fontSize = 11.sp) }
                        )
                    }
                }
            }

            Text("1-Tap Engine Profiles", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EngineExportProfile.entries) { profile ->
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

            Text("Engine Metadata Format", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EngineExportFormat.entries) { format ->
                    FilterChip(
                        selected = state.config.exportFormat == format,
                        onClick = { vm.selectExportFormat(format) },
                        label = { Text(format.label, fontSize = 11.sp) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Orthographic Camera Preset",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFCBD5E1)
                )
                OutlinedButton(onClick = vm::cycleCameraPreset) {
                    Text("Cycle: ${state.config.cameraPreset.label}", fontSize = 11.sp)
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CameraPreset.entries) { preset ->
                    FilterChip(
                        selected = state.config.cameraPreset == preset,
                        onClick = { vm.selectPreset(preset) },
                        label = { Text(preset.label) }
                    )
                }
            }

            Text("Directions & Sprite Size", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(1, 4, 8, 12, 16)) { dirs ->
                    FilterChip(
                        selected = state.config.directions == dirs,
                        onClick = { vm.setDirections(dirs) },
                        label = { Text("${dirs}-Dir") }
                    )
                }
                items(listOf(32, 48, 64)) { px ->
                    FilterChip(
                        selected = state.config.pixelSize == px,
                        onClick = { vm.setPixelSize(px) },
                        label = { Text("${px}px") }
                    )
                }
                item {
                    FilterChip(
                        selected = state.config.addOutline,
                        onClick = vm::toggleOutline,
                        label = { Text("1px Outline") }
                    )
                }
            }

            Text("Dithering & Outline Shader", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BayerPattern.entries) { pattern ->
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

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(OutlineShaderMode.entries) { mode ->
                    FilterChip(
                        selected = (if (!state.config.addOutline) OutlineShaderMode.OFF else state.config.outlineMode) == mode,
                        onClick = { vm.selectOutlineMode(mode) },
                        label = { Text("Edge: ${mode.label}", fontSize = 11.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.config.paletteLocked,
                        onClick = vm::togglePaletteLocked,
                        label = { Text("Palette Lock", fontSize = 11.sp) }
                    )
                }
            }

            Text("Lighting & Depth Passes", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.config.enableRimLight,
                        onClick = vm::toggleRimLight,
                        label = { Text("Rim Light", fontSize = 11.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.config.secondaryRimEnabled,
                        onClick = vm::toggleSecondaryRim,
                        label = { Text("Warm Counter-Rim", fontSize = 11.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.config.enableAmbientOcclusion,
                        onClick = vm::toggleAmbientOcclusion,
                        label = { Text("Fake AO", fontSize = 11.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.config.enableFloorShadow,
                        onClick = vm::toggleFloorShadow,
                        label = { Text("Floor Shadow", fontSize = 11.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.config.enableEmissiveBloom,
                        onClick = vm::toggleEmissiveBloom,
                        label = { Text("Emissive Bloom", fontSize = 11.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.config.anchorBottomCenter,
                        onClick = vm::toggleAnchorBottomCenter,
                        label = { Text("Anchor Lock", fontSize = 11.sp) }
                    )
                }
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

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BuiltInPalettes.ALL) { preset ->
                    FilterChip(
                        selected = state.palette == preset.colors,
                        onClick = { vm.selectPalette(preset) },
                        label = { Text(preset.name, fontSize = 11.sp) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.palette) { c ->
                    val isSelected = c.normalizedVoxelColor() == state.selectedMaterialColor
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color(0xFF38BDF8) else Color(0xFF334155),
                                shape = CircleShape
                            )
                            .clickable { vm.selectMaterialColor(c) }
                    )
                }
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
    }
}
