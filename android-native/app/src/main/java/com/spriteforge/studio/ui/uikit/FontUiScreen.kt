package com.spriteforge.studio.ui.uikit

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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.spriteforge.studio.ui.navigation.StudioModeBar
import com.spriteforge.studio.ui.navigation.StudioRoutes
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FontUiScreen(
    onSwitchMode: (String) -> Unit,
    vm: FontUiViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    val fontZipExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) vm.exportFontBundleZip(uri)
    }

    val panelZipExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) vm.exportNineSliceZip(uri)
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
                            Text("Font & 9-Slice UI Kit", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (state.subMode == FontUiSubMode.FONT) {
                                    "Glyph '${state.selectedChar}' (8×8) · BMFont .fnt + .png"
                                } else {
                                    "Panel ${state.panelSize}×${state.panelSize} · Inset ${state.insetMargin}px"
                                },
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF94A3B8),
                                maxLines = 1
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                if (state.subMode == FontUiSubMode.FONT) {
                                    fontZipExporter.launch("pixel_font_bmf.zip")
                                } else {
                                    panelZipExporter.launch("uipanel_9slice.zip")
                                }
                            }
                        ) {
                            Icon(Icons.Default.Archive, contentDescription = "Export ZIP")
                        }
                    }
                )
                StudioModeBar(
                    activeRoute = StudioRoutes.UI_KIT,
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FontUiSubMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.subMode == mode,
                        onClick = { vm.selectSubMode(mode) },
                        label = { Text(mode.label, fontSize = 12.sp) }
                    )
                }
            }

            if (state.subMode == FontUiSubMode.FONT) {
                val previewBmp = remember(state.fontRevision, state.previewText, state.fontOutlineEnabled, state.fontColorArgb) {
                    vm.renderPreviewTextBitmap().asImageBitmap()
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF090F1D))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
                        .padding(10.dp)
                ) {
                    Image(
                        bitmap = previewBmp,
                        contentDescription = "Live Pixel Font Preview",
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                OutlinedTextField(
                    value = state.previewText,
                    onValueChange = vm::updatePreviewText,
                    singleLine = true,
                    label = { Text("Live Preview Text") },
                    modifier = Modifier.fillMaxWidth()
                )

                val glyphPixels = state.glyphs[state.selectedChar] ?: IntArray(64)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.2f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0B1120))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .fillMaxSize()
                            .pointerInput(state.selectedChar, state.fontEraseMode) {
                                detectTapGestures { offset ->
                                    val cell = size.width / 8f
                                    vm.setGlyphPixel(floor(offset.x / cell).toInt(), floor(offset.y / cell).toInt())
                                }
                            }
                            .pointerInput(state.selectedChar, state.fontEraseMode) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val cell = size.width / 8f
                                    vm.setGlyphPixel(floor(change.position.x / cell).toInt(), floor(change.position.y / cell).toInt())
                                }
                            }
                    ) {
                        val cellW = size.width / 8f
                        val cellH = size.height / 8f
                        val activeCol = Color(state.fontColorArgb)
                        for (y in 0 until 8) {
                            for (x in 0 until 8) {
                                val lit = glyphPixels[y * 8 + x] != 0
                                drawRect(
                                    color = if (lit) activeCol else if (((x + y) and 1) == 0) Color(0xFF141E33) else Color(0xFF0F172A),
                                    topLeft = Offset(x * cellW, y * cellH),
                                    size = Size(ceil(cellW + 0.5f), ceil(cellH + 0.5f))
                                )
                            }
                        }
                        for (i in 1 until 8) {
                            drawLine(Color(0x4494A3B8), Offset(i * cellW, 0f), Offset(i * cellW, size.height), 1f)
                            drawLine(Color(0x4494A3B8), Offset(0f, i * cellH), Offset(size.width, i * cellH), 1f)
                        }
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        FilterChip(
                            selected = !state.fontEraseMode,
                            onClick = { vm.setFontEraseMode(false) },
                            label = { Text("Paint", fontSize = 11.sp) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.fontEraseMode,
                            onClick = { vm.setFontEraseMode(true) },
                            label = { Text("Erase", fontSize = 11.sp) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.fontOutlineEnabled,
                            onClick = vm::toggleFontOutline,
                            label = { Text("1px Outline", fontSize = 11.sp) }
                        )
                    }
                    item {
                        OutlinedButton(onClick = { vm.shiftSelectedGlyph(0, -1) }) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Shift Up", modifier = Modifier.size(14.dp))
                        }
                    }
                    item {
                        OutlinedButton(onClick = { vm.shiftSelectedGlyph(0, 1) }) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Shift Down", modifier = Modifier.size(14.dp))
                        }
                    }
                    item {
                        OutlinedButton(onClick = vm::clearSelectedGlyph) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Clear Glyph", modifier = Modifier.size(14.dp))
                        }
                    }
                }

                Text("Glyph Selector", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BUILTIN_FONT_CHARS) { ch ->
                        FilterChip(
                            selected = state.selectedChar == ch,
                            onClick = { vm.selectChar(ch) },
                            label = { Text(ch.toString(), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) }
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(vm.uiPaletteColors) { c ->
                        val picked = c == state.fontColorArgb
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(if (picked) 2.dp else 1.dp, if (picked) Color(0xFF38BDF8) else Color(0xFF334155), CircleShape)
                                .clickable { vm.setFontColor(c) }
                        )
                    }
                }
            } else {
                // 9-Slice UI Panel Studio
                val stretchedPreview = remember(state.panelRevision, state.insetMargin, state.previewBoxW, state.previewBoxH) {
                    vm.renderNineSliceStretchedPreview().asImageBitmap()
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF090F1D))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
                        .padding(10.dp)
                ) {
                    Image(
                        bitmap = stretchedPreview,
                        contentDescription = "Stretched 9-Slice Preview",
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Preview W: ${state.previewBoxW}px", fontSize = 11.sp, color = Color(0xFF94A3B8))
                        Slider(
                            value = state.previewBoxW.toFloat(),
                            onValueChange = { vm.setPreviewDimensions(it.roundToInt(), state.previewBoxH) },
                            valueRange = 40f..144f
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Inset Margin: ${state.insetMargin}px", fontSize = 11.sp, color = Color(0xFF38BDF8))
                        Slider(
                            value = state.insetMargin.toFloat(),
                            onValueChange = { vm.setInsetMargin(it.roundToInt()) },
                            valueRange = 2f..10f
                        )
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0B1120))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp))
                        .padding(8.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(state.panelSize, state.panelActiveColor, state.panelEraseMode, state.panelMirror4Way) {
                                detectTapGestures { offset ->
                                    val cell = size.width / state.panelSize.toFloat()
                                    vm.paintPanelPixel(floor(offset.x / cell).toInt(), floor(offset.y / cell).toInt())
                                }
                            }
                            .pointerInput(state.panelSize, state.panelActiveColor, state.panelEraseMode, state.panelMirror4Way) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val cell = size.width / state.panelSize.toFloat()
                                    vm.paintPanelPixel(floor(change.position.x / cell).toInt(), floor(change.position.y / cell).toInt())
                                }
                            }
                    ) {
                        val n = state.panelSize
                        val cellW = size.width / n
                        val cellH = size.height / n
                        for (y in 0 until n) {
                            for (x in 0 until n) {
                                val argb = state.panelPixels.getOrNull(y * n + x) ?: 0
                                val bg = if (((x + y) and 1) == 0) Color(0xFF141E33) else Color(0xFF0E1628)
                                drawRect(
                                    color = if (((argb ushr 24) and 0xFF) >= 16) Color(argb) else bg,
                                    topLeft = Offset(x * cellW, y * cellH),
                                    size = Size(ceil(cellW + 0.5f), ceil(cellH + 0.5f))
                                )
                            }
                        }
                        // Cyan 9-slice margin guides
                        val mL = state.insetMargin * cellW
                        val mR = (n - state.insetMargin) * cellW
                        val mT = state.insetMargin * cellH
                        val mB = (n - state.insetMargin) * cellH
                        val guideColor = Color(0xCC38BDF8)
                        drawLine(guideColor, Offset(mL, 0f), Offset(mL, size.height), strokeWidth = 2f)
                        drawLine(guideColor, Offset(mR, 0f), Offset(mR, size.height), strokeWidth = 2f)
                        drawLine(guideColor, Offset(0f, mT), Offset(size.width, mT), strokeWidth = 2f)
                        drawLine(guideColor, Offset(0f, mB), Offset(size.width, mB), strokeWidth = 2f)
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(NineSlicePreset.entries) { preset ->
                        FilterChip(
                            selected = false,
                            onClick = { vm.applyNineSlicePreset(preset) },
                            label = { Text(preset.label, fontSize = 11.sp) }
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = !state.panelEraseMode,
                            onClick = { vm.setPanelEraseMode(false) },
                            label = { Text("Paint", fontSize = 11.sp) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.panelEraseMode,
                            onClick = { vm.setPanelEraseMode(true) },
                            label = { Text("Erase", fontSize = 11.sp) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.panelMirror4Way,
                            onClick = vm::togglePanelMirror,
                            leadingIcon = { Icon(Icons.Default.Flip, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            label = { Text("4-Way Corner Mirror", fontSize = 11.sp) }
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(vm.uiPaletteColors) { c ->
                        val picked = !state.panelEraseMode && c == state.panelActiveColor
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(if (picked) 2.dp else 1.dp, if (picked) Color(0xFF38BDF8) else Color(0xFF334155), CircleShape)
                                .clickable { vm.selectPanelColor(c) }
                        )
                    }
                }
            }
        }
    }
}
