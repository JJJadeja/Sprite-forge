package com.spriteforge.studio.ui.uikit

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.spriteforge.studio.data.local.StudioPreferencesStore
import com.spriteforge.studio.data.local.StylusButtonAction
import com.spriteforge.studio.ui.navigation.StudioHeaderAction
import com.spriteforge.studio.ui.navigation.StudioModeBar
import com.spriteforge.studio.ui.navigation.StudioRoutes
import com.spriteforge.studio.ui.navigation.StudioToastBanner
import com.spriteforge.studio.ui.navigation.StudioTopHeader
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FontUiScreen(
    onSwitchMode: (String) -> Unit,
    vm: FontUiViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    val prefs by StudioPreferencesStore.preferences.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var glyphPickerExpanded by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }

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
                StudioTopHeader(
                    title = "Font & UI Kit",
                    subtitle = if (state.subMode == FontUiSubMode.FONT) {
                        "Glyph '${state.selectedChar}' (8×8) · BMFont .fnt + .png"
                    } else {
                        "Panel ${state.panelSize}×${state.panelSize} · Inset ${state.insetMargin}px"
                    },
                    actions = {
                        StudioHeaderAction(
                            icon = Icons.Default.DeleteSweep,
                            contentDescription = "Clear All",
                            tint = Color(0xFFF87171),
                            onClick = { showClearAllConfirm = true }
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.Archive,
                            contentDescription = "Export ZIP",
                            tint = Color(0xFF38BDF8),
                            onClick = {
                                if (state.subMode == FontUiSubMode.FONT) {
                                    fontZipExporter.launch("pixel_font_bmf.zip")
                                } else {
                                    panelZipExporter.launch("uipanel_9slice.zip")
                                }
                            }
                        )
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
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Balanced full-width submode switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0F172A))
                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FontUiSubMode.entries.forEach { mode ->
                    val selected = state.subMode == mode
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) Color(0xFF1E293B) else Color.Transparent)
                            .clickable { vm.selectSubMode(mode) }
                            .padding(vertical = 6.dp)
                    ) {
                        Text(
                            text = mode.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color(0xFF38BDF8) else Color(0xFF94A3B8)
                        )
                    }
                }
            }

            if (state.subMode == FontUiSubMode.FONT) {
                val previewBmp = remember(
                    state.fontRevision,
                    state.previewText,
                    state.fontOutlineEnabled,
                    state.fontDropShadowEnabled,
                    state.fontColorArgb
                ) {
                    vm.renderPreviewTextBitmap().asImageBitmap()
                }
                val activeGlyphBmp = remember(
                    state.fontRevision,
                    state.selectedChar,
                    state.fontOutlineEnabled,
                    state.fontDropShadowEnabled,
                    state.fontColorArgb
                ) {
                    vm.renderSelectedGlyphBitmap().asImageBitmap()
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF090F1D))
                            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .padding(6.dp)
                    ) {
                        Image(
                            bitmap = activeGlyphBmp,
                            contentDescription = "Active Glyph '${state.selectedChar}' 1x",
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(0.46f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF090F1D))
                            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                            .padding(6.dp)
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
                        label = { Text("Preview", fontSize = 11.sp) },
                        modifier = Modifier.weight(0.54f)
                    )
                }

                val glyphPixels = state.glyphs[state.selectedChar] ?: IntArray(64)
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
                            .padding(10.dp)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(
                                    state.selectedChar,
                                    state.fontEraseMode,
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

                                        vm.snapshotSelectedGlyphForUndo()
                                        val cell = size.width / 8f
                                        val downForceErase = down.type == PointerType.Eraser ||
                                            (downIsStylus && prefs.stylusButtonAction == StylusButtonAction.ERASE &&
                                                (currentEvent.buttons.isSecondaryPressed || currentEvent.buttons.isTertiaryPressed))
                                        vm.setGlyphPixel(
                                            x = floor(down.position.x / cell).toInt(),
                                            y = floor(down.position.y / cell).toInt(),
                                            on = if (downForceErase) false else !state.fontEraseMode,
                                            pushUndo = false
                                        )
                                        do {
                                            val event = awaitPointerEvent()
                                            val ch = event.changes.firstOrNull { it.pressed } ?: continue
                                            val chIsStylus = ch.type == PointerType.Stylus || ch.type == PointerType.Eraser
                                            val forceErase = ch.type == PointerType.Eraser ||
                                                (chIsStylus && prefs.stylusButtonAction == StylusButtonAction.ERASE &&
                                                    (event.buttons.isSecondaryPressed || event.buttons.isTertiaryPressed))
                                            vm.setGlyphPixel(
                                                x = floor(ch.position.x / cell).toInt(),
                                                y = floor(ch.position.y / cell).toInt(),
                                                on = if (forceErase) false else !state.fontEraseMode,
                                                pushUndo = false
                                            )
                                            ch.consume()
                                        } while (event.changes.any { it.pressed })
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
                }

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
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = !state.fontEraseMode,
                                onClick = { vm.setFontEraseMode(false) },
                                label = { Text("Paint", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = state.fontEraseMode,
                                onClick = { vm.setFontEraseMode(true) },
                                label = { Text("Erase", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = state.fontOutlineEnabled,
                                onClick = vm::toggleFontOutline,
                                label = { Text("1px Out", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = state.fontDropShadowEnabled,
                                onClick = vm::toggleFontDropShadow,
                                label = { Text("Shadow", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = false,
                                enabled = state.canUndoGlyph,
                                onClick = vm::undoSelectedGlyph,
                                leadingIcon = { Icon(Icons.Default.Undo, contentDescription = "Undo", modifier = Modifier.size(13.dp)) },
                                label = { Text("Undo", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = vm::copySelectedGlyph,
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = "Copy Glyph", modifier = Modifier.size(12.dp)) },
                                label = { Text("Copy", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = false,
                                enabled = state.hasCopiedGlyph,
                                onClick = vm::pasteToSelectedGlyph,
                                leadingIcon = { Icon(Icons.Default.ContentPaste, contentDescription = "Paste Glyph", modifier = Modifier.size(12.dp)) },
                                label = { Text("Paste", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = vm::flipSelectedGlyphHorizontal,
                                leadingIcon = { Icon(Icons.Default.Flip, contentDescription = "Flip Horizontal", modifier = Modifier.size(12.dp)) },
                                label = { Text("Flip", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = vm::applyGlyphStyleBold,
                                label = { Text("Bold", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = vm::applyGlyphStyleItalic,
                                label = { Text("Italic", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { vm.shiftSelectedGlyph(-1, 0) },
                                leadingIcon = { Icon(Icons.Default.ArrowBack, contentDescription = "Shift Left", modifier = Modifier.size(12.dp)) },
                                label = { Text("Lt", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { vm.shiftSelectedGlyph(1, 0) },
                                leadingIcon = { Icon(Icons.Default.ArrowForward, contentDescription = "Shift Right", modifier = Modifier.size(12.dp)) },
                                label = { Text("Rt", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { vm.shiftSelectedGlyph(0, -1) },
                                leadingIcon = { Icon(Icons.Default.ArrowUpward, contentDescription = "Shift Up", modifier = Modifier.size(12.dp)) },
                                label = { Text("Up", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { vm.shiftSelectedGlyph(0, 1) },
                                leadingIcon = { Icon(Icons.Default.ArrowDownward, contentDescription = "Shift Down", modifier = Modifier.size(12.dp)) },
                                label = { Text("Dn", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = vm::resetSelectedGlyphToDefault,
                                leadingIcon = { Icon(Icons.Default.RestartAlt, contentDescription = "Reset Glyph", modifier = Modifier.size(13.dp)) },
                                label = { Text("Reset", fontSize = 10.sp, color = Color(0xFF7DD3FC)) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = vm::clearSelectedGlyph,
                                leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = "Clear Glyph", modifier = Modifier.size(13.dp)) },
                                label = { Text("Clear", fontSize = 10.sp, color = Color(0xFFFCA5A5)) }
                            )
                        }

                        // Compact window of nearby glyphs + expand toggle for full non-cropped grid
                        val curIdx = BUILTIN_FONT_CHARS.indexOf(state.selectedChar).coerceAtLeast(0)
                        val startIdx = (curIdx - 2).coerceIn(0, (BUILTIN_FONT_CHARS.size - 6).coerceAtLeast(0))
                        val quickGlyphs = BUILTIN_FONT_CHARS.subList(startIdx, (startIdx + 6).coerceAtMost(BUILTIN_FONT_CHARS.size))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            quickGlyphs.forEach { ch ->
                                val selected = state.selectedChar == ch
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) Color(0xFF0EA5E9) else Color(0xFF1E293B))
                                        .clickable { vm.selectChar(ch) }
                                ) {
                                    Text(
                                        text = ch.toString(),
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color(0xFF020617) else Color.White
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (glyphPickerExpanded) Color(0xFF0369A1) else Color(0xFF1E293B))
                                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
                                    .clickable { glyphPickerExpanded = !glyphPickerExpanded }
                                    .padding(horizontal = 8.dp)
                            ) {
                                Text("All", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                Icon(
                                    imageVector = if (glyphPickerExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                    contentDescription = "All Glyphs",
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = glyphPickerExpanded,
                            enter = expandVertically(),
                            exit = shrinkVertically()
                        ) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 150.dp)
                                    .verticalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                BUILTIN_FONT_CHARS.forEach { ch ->
                                    val selected = state.selectedChar == ch
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(if (selected) Color(0xFF0EA5E9) else Color(0xFF111827))
                                            .border(
                                                1.dp,
                                                if (selected) Color(0xFF38BDF8) else Color(0xFF334155),
                                                RoundedCornerShape(7.dp)
                                            )
                                            .clickable {
                                                vm.selectChar(ch)
                                                glyphPickerExpanded = false
                                            }
                                    ) {
                                        Text(
                                            text = ch.toString(),
                                            fontSize = 12.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color(0xFF020617) else Color.White
                                        )
                                    }
                                }
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            vm.uiPaletteColors.forEach { c ->
                                val picked = c == state.fontColorArgb
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color(c))
                                        .border(if (picked) 2.dp else 1.dp, if (picked) Color(0xFF38BDF8) else Color(0xFF334155), CircleShape)
                                        .clickable { vm.setFontColor(c) }
                                )
                            }
                        }
                    }
                }
            } else {
                // 9-Slice UI Panel Studio
                val stretchedPreview = remember(state.panelRevision, state.insetMargin, state.previewBoxW, state.previewBoxH) {
                    vm.renderNineSliceStretchedPreview().asImageBitmap()
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(0.45f)
                            .height(82.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF090F1D))
                            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                            .padding(8.dp)
                    ) {
                        Image(
                            bitmap = stretchedPreview,
                            contentDescription = "Stretched 9-Slice Preview",
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(
                        modifier = Modifier.weight(0.55f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Preview W: ${state.previewBoxW}px", fontSize = 10.sp, color = Color(0xFF94A3B8))
                        Slider(
                            value = state.previewBoxW.toFloat(),
                            onValueChange = { vm.setPreviewDimensions(it.roundToInt(), state.previewBoxH) },
                            valueRange = 40f..144f
                        )
                        Text("Inset Margin: ${state.insetMargin}px", fontSize = 10.sp, color = Color(0xFF38BDF8))
                        Slider(
                            value = state.insetMargin.toFloat(),
                            onValueChange = { vm.setInsetMargin(it.roundToInt()) },
                            valueRange = 2f..10f
                        )
                    }
                }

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
                            .padding(8.dp)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(
                                    state.panelSize,
                                    state.panelActiveColor,
                                    state.panelEraseMode,
                                    state.panelMirror4Way,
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

                                        val cell = size.width / state.panelSize.toFloat()
                                        val downForceErase = down.type == PointerType.Eraser ||
                                            (downIsStylus && prefs.stylusButtonAction == StylusButtonAction.ERASE &&
                                                (currentEvent.buttons.isSecondaryPressed || currentEvent.buttons.isTertiaryPressed))
                                        vm.paintPanelPixel(
                                            x = floor(down.position.x / cell).toInt(),
                                            y = floor(down.position.y / cell).toInt(),
                                            forceErase = downForceErase
                                        )
                                        do {
                                            val event = awaitPointerEvent()
                                            val ch = event.changes.firstOrNull { it.pressed } ?: continue
                                            val chIsStylus = ch.type == PointerType.Stylus || ch.type == PointerType.Eraser
                                            val forceErase = ch.type == PointerType.Eraser ||
                                                (chIsStylus && prefs.stylusButtonAction == StylusButtonAction.ERASE &&
                                                    (event.buttons.isSecondaryPressed || event.buttons.isTertiaryPressed))
                                            vm.paintPanelPixel(
                                                x = floor(ch.position.x / cell).toInt(),
                                                y = floor(ch.position.y / cell).toInt(),
                                                forceErase = forceErase
                                            )
                                            ch.consume()
                                        } while (event.changes.any { it.pressed })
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
                }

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
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            NineSlicePreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = false,
                                    onClick = { vm.applyNineSlicePreset(preset) },
                                    label = { Text(preset.label, fontSize = 11.sp) }
                                )
                            }
                            FilterChip(
                                selected = !state.panelEraseMode,
                                onClick = { vm.setPanelEraseMode(false) },
                                label = { Text("Paint", fontSize = 11.sp) }
                            )
                            FilterChip(
                                selected = state.panelEraseMode,
                                onClick = { vm.setPanelEraseMode(true) },
                                label = { Text("Erase", fontSize = 11.sp) }
                            )
                            FilterChip(
                                selected = state.panelMirror4Way,
                                onClick = vm::togglePanelMirror,
                                leadingIcon = { Icon(Icons.Default.Flip, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                label = { Text("4-Way Mirror", fontSize = 11.sp) }
                            )
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            vm.uiPaletteColors.forEach { c ->
                                val picked = !state.panelEraseMode && c == state.panelActiveColor
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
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
    }

    if (showClearAllConfirm) {
        val isFontMode = state.subMode == FontUiSubMode.FONT
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            containerColor = Color(0xFF0F172A),
            titleContentColor = Color(0xFFF8FAFC),
            textContentColor = Color(0xFFCBD5E1),
            title = {
                Text(
                    if (isFontMode) "Clear all font glyphs?" else "Clear 9-slice panel?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    if (isFontMode) {
                        "This clears all ${BUILTIN_FONT_CHARS.size} glyphs in the font editor. You can undo per glyph right after."
                    } else {
                        "This clears all pixels in the ${state.panelSize}×${state.panelSize} 9-slice UI panel."
                    },
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearAllConfirm = false
                        if (isFontMode) vm.clearAllGlyphs() else vm.clearPanelPixels()
                    }
                ) {
                    Text("Clear All", color = Color(0xFFF87171), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) {
                    Text("Cancel", fontSize = 12.sp)
                }
            }
        )
    }
}

