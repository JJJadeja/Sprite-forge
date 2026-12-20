package com.spriteforge.studio.ui.model3d

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled._3dRotation
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.spriteforge.studio.data.local.StudioPreferencesStore
import com.spriteforge.studio.data.local.StylusButtonAction
import com.spriteforge.studio.domain.model.CameraPreset
import com.spriteforge.studio.domain.model.HueShiftRampGenerator
import com.spriteforge.studio.domain.model.VoxelBlock
import com.spriteforge.studio.domain.model.VoxelMaterialPresets
import com.spriteforge.studio.domain.model.VoxelMaterialProperties
import com.spriteforge.studio.domain.model.VoxelStampPreset
import com.spriteforge.studio.domain.model.VoxelTemplates
import com.spriteforge.studio.domain.model.materialFor
import com.spriteforge.studio.domain.model.toHexRgbString
import com.spriteforge.studio.engine.model3d.DepthSculptProfile
import com.spriteforge.studio.engine.model3d.OfflinePromptForgeEngine
import com.spriteforge.studio.engine.model3d.VoxelLimbZone
import com.spriteforge.studio.engine.model3d.VoxelMotionPreset
import com.spriteforge.studio.engine.vision.Photo3DSculptConfig
import com.spriteforge.studio.ui.components.HueSlidingBar
import com.spriteforge.studio.ui.components.StudioColorSlidingPanel
import com.spriteforge.studio.ui.components.ToneSlidingBar
import com.spriteforge.studio.ui.components.VisionSwitchConfigPanel
import com.spriteforge.studio.ui.navigation.StudioHeaderAction
import com.spriteforge.studio.ui.navigation.StudioModeBar
import com.spriteforge.studio.ui.navigation.StudioRoutes
import com.spriteforge.studio.ui.navigation.StudioToastBanner
import com.spriteforge.studio.ui.navigation.StudioTopHeader
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ModelEditor3DScreen(
    onSwitchMode: (String) -> Unit,
    vm: ModelEditor3DViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    val prefs by StudioPreferencesStore.preferences.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val hitCache = remember { ViewportHitCache() }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val uiScope = rememberCoroutineScope()
    var showLibrarySheet by remember { mutableStateOf(false) }
    var showPromptForgeDialog by remember { mutableStateOf(false) }
    var showPhoto3DDialog by remember { mutableStateOf(false) }
    var photo3DConfig by remember { mutableStateOf(Photo3DSculptConfig()) }
    var photo3DAutoWalkRig by remember { mutableStateOf(false) }
    var showRenamePoseDialog by remember { mutableStateOf(false) }
    var rigsExpanded by remember { mutableStateOf(false) }
    var bottomToolsExpanded by remember { mutableStateOf(false) }
    var spectrumColorBarMode by remember { mutableStateOf(true) }
    var toolSettingsTarget by remember { mutableStateOf<VoxelToolMode?>(null) }
    var hoveredVoxelPos by remember { mutableStateOf<Triple<Int, Int, Int>?>(null) }
    var hoveredFloorCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var hoverIsEraser by remember { mutableStateOf(false) }
    var hasDetectedStylus by remember { mutableStateOf(false) }
    var lastStylusActivityMs by remember { mutableLongStateOf(0L) }
    var showClearSceneConfirm by remember { mutableStateOf(false) }
    var showClearSceneConfirm by remember { mutableStateOf(false) }

    val glbExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("model/gltf-binary")
    ) { uri ->
        if (uri != null) vm.exportGlbToUri(uri)
    }

    val objZipExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) vm.exportObjZipToUri(uri)
    }

    val voxImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importVoxFromUri(uri)
    }

    val voxExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) vm.exportVoxToUri(uri)
    }

    val photoTo3DGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            vm.sculptPhotoUriTo3D(uri, photo3DConfig, autoWalkRig = photo3DAutoWalkRig)
        }
    }

    var pending3DCameraUriStr by rememberSaveable { mutableStateOf<String?>(null) }
    val takeCamera3DSnapLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uriStr = pending3DCameraUriStr
        pending3DCameraUriStr = null
        val capturedUri = uriStr?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (success && capturedUri != null) {
            vm.sculptPhotoUriTo3D(capturedUri, photo3DConfig, autoWalkRig = photo3DAutoWalkRig)
        } else if (!success) {
            uiScope.launch { snackbarHostState.showSnackbar("Camera capture cancelled") }
        } else {
            uiScope.launch { snackbarHostState.showSnackbar("Camera image unavailable — please try again") }
        }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        withTimeoutOrNull(3200L) {
            snackbarHostState.showSnackbar(msg)
        }
        snackbarHostState.currentSnackbarData?.dismiss()
        vm.clearMessage()
    }

    LaunchedEffect(state.autoRotate) {
        if (!state.autoRotate) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (state.autoRotate) {
            val nowNanos = withFrameNanos { it }
            val dtSec = ((nowNanos - lastNanos).coerceIn(1_000_000L, 50_000_000L)) / 1_000_000_000f
            lastNanos = nowNanos
            vm.orbitBy(deltaYawDeg = dtSec * 50f, deltaPitchDeg = 0f)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) { StudioToastBanner(it) } },
        topBar = {
            Column {
                StudioTopHeader(
                    title = state.projectName,
                    subtitle = "${state.voxels.size} voxels · ${state.gridSize}³ · ${state.activeTool.label}",
                    onTitleClick = {
                        vm.refreshSavedVoxelProjects()
                        showLibrarySheet = true
                    },
                    actions = {
                        StudioHeaderAction(
                            icon = Icons.Default.Undo,
                            contentDescription = "Undo Voxel Edit",
                            enabled = state.canUndo,
                            onClick = vm::undoVoxelEdit
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.AutoAwesome,
                            contentDescription = "Offline Voxel Builder",
                            tint = Color(0xFF38BDF8),
                            onClick = { showPromptForgeDialog = true }
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.AddAPhoto,
                            contentDescription = "Photo / Camera to 3D",
                            tint = Color(0xFF34D399),
                            onClick = { showPhoto3DDialog = true }
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.FolderOpen,
                            contentDescription = "Models & Templates",
                            onClick = {
                                vm.refreshSavedVoxelProjects()
                                showLibrarySheet = true
                            }
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.Archive,
                            contentDescription = "Export GLB",
                            enabled = !state.isExportingGlb && state.voxels.isNotEmpty(),
                            tint = Color(0xFF38BDF8),
                            onClick = {
                                val slug = state.projectName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "voxel_sculpt" }
                                glbExporter.launch("${slug}.glb")
                            }
                        )
                    }
                )
                StudioModeBar(
                    activeRoute = StudioRoutes.MODEL_3D,
                    onSelectMode = onSwitchMode
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Expandable 3D Viewport (~80%+ height when bottom panel is collapsed via arrow)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (state.depthPreview) Color(0xFF04060B) else Color(0xFF090D16))
                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp))
                    .pointerInput(
                        state.voxels,
                        state.gridSize,
                        prefs.stylusHoverCursor,
                        prefs.stylusButtonAction
                    ) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val stylusChange = event.changes.firstOrNull {
                                    it.type == PointerType.Stylus || it.type == PointerType.Eraser
                                }
                                if (stylusChange != null) {
                                    hasDetectedStylus = true
                                    lastStylusActivityMs = System.currentTimeMillis()
                                    val barrelPressed = event.buttons.isSecondaryPressed || event.buttons.isTertiaryPressed
                                    hoverIsEraser = stylusChange.type == PointerType.Eraser ||
                                        (barrelPressed && prefs.stylusButtonAction == StylusButtonAction.ERASE)
                                    when (event.type) {
                                        PointerEventType.Enter, PointerEventType.Move -> {
                                            if (prefs.stylusHoverCursor) {
                                                val hitVoxel = hitCache.findTopFaceAt(stylusChange.position)
                                                if (hitVoxel != null) {
                                                    hoveredVoxelPos = Triple(hitVoxel.block.x, hitVoxel.block.y, hitVoxel.block.z)
                                                    hoveredFloorCell = null
                                                } else {
                                                    hoveredVoxelPos = null
                                                    hoveredFloorCell = hitCache.findFloorCellAt(stylusChange.position)
                                                }
                                            } else {
                                                hoveredVoxelPos = null
                                                hoveredFloorCell = null
                                            }
                                        }
                                        PointerEventType.Exit -> {
                                            hoveredVoxelPos = null
                                            hoveredFloorCell = null
                                            hoverIsEraser = false
                                        }
                                        else -> Unit
                                    }
                                } else if (event.type == PointerEventType.Exit) {
                                    hoveredVoxelPos = null
                                    hoveredFloorCell = null
                                }
                            }
                        }
                    }
                    .pointerInput(
                        state.voxels,
                        state.gridSize,
                        state.activeTool,
                        state.isolatedSliceY,
                        prefs.stylusPalmRejection,
                        prefs.stylusOnlyDraw,
                        prefs.stylusButtonAction
                    ) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downIsStylus = down.type == PointerType.Stylus || down.type == PointerType.Eraser
                            val downIsEraser = down.type == PointerType.Eraser
                            val downBarrel = currentEvent.buttons.isSecondaryPressed || currentEvent.buttons.isTertiaryPressed
                            if (downIsStylus) {
                                hasDetectedStylus = true
                                lastStylusActivityMs = System.currentTimeMillis()
                            }
                            val nowMs = System.currentTimeMillis()
                            val palmRejected = !downIsStylus && prefs.stylusPalmRejection &&
                                ((hoveredVoxelPos != null || hoveredFloorCell != null) || (nowMs - lastStylusActivityMs) in 0L..450L)

                            var movedDist = 0f
                            var multiTouch = false
                            var lastPos = down.position

                            do {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.count { it.pressed }
                                if (event.changes.any { it.type == PointerType.Stylus || it.type == PointerType.Eraser }) {
                                    hasDetectedStylus = true
                                    lastStylusActivityMs = System.currentTimeMillis()
                                }
                                if (pressed >= 2) {
                                    multiTouch = true
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    if (zoom != 1f) vm.zoomBy(zoom)
                                    if (pan != Offset.Zero) vm.panBy(pan.x, pan.y)
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                } else if (pressed == 1) {
                                    val ch = event.changes.first()
                                    val chIsStylus = ch.type == PointerType.Stylus || ch.type == PointerType.Eraser
                                    val delta = ch.position - lastPos
                                    lastPos = ch.position
                                    movedDist += delta.getDistance()
                                    if (!multiTouch && movedDist > 10f && (!palmRejected || chIsStylus)) {
                                        val panWithBarrel = chIsStylus &&
                                            prefs.stylusButtonAction == StylusButtonAction.PAN &&
                                            (event.buttons.isSecondaryPressed || event.buttons.isTertiaryPressed)
                                        if (panWithBarrel) {
                                            vm.panBy(delta.x, delta.y)
                                        } else {
                                            vm.orbitBy(delta.x * 0.42f, -delta.y * 0.42f)
                                        }
                                        ch.consume()
                                    }
                                }
                            } while (event.changes.any { it.pressed })

                            val tapBlocked = palmRejected || (prefs.stylusOnlyDraw && !downIsStylus)
                            if (!multiTouch && movedDist <= 12f && !tapBlocked) {
                                val hitVoxel = hitCache.findTopFaceAt(down.position)
                                if (hitVoxel != null) {
                                    when {
                                        downIsEraser || (downIsStylus && downBarrel && prefs.stylusButtonAction == StylusButtonAction.ERASE) -> {
                                            vm.onStylusQuickErase(hitVoxel.block)
                                        }
                                        downIsStylus && downBarrel && prefs.stylusButtonAction == StylusButtonAction.EYEDROPPER -> {
                                            vm.onStylusQuickPick(hitVoxel.block)
                                        }
                                        else -> {
                                            vm.onTapVoxelFace(
                                                block = hitVoxel.block,
                                                nx = hitVoxel.nx,
                                                ny = hitVoxel.ny,
                                                nz = hitVoxel.nz
                                            )
                                        }
                                    }
                                } else if (!downIsEraser) {
                                    val floorHit = hitCache.findFloorCellAt(down.position)
                                    if (floorHit != null) {
                                        vm.onTapFloorCell(floorHit.first, floorHit.second)
                                    }
                                }
                            }
                        }
                    }
            ) {
                VoxelPbrViewportCanvas(
                    voxels = state.viewportVoxels,
                    ghostVoxels = state.previousPoseVoxels,
                    gridSize = state.gridSize,
                    voxelMaterials = state.voxelMaterials,
                    yawDeg = state.cameraYawDeg,
                    pitchDeg = state.cameraPitchDeg,
                    zoom = state.cameraZoom,
                    panX = state.cameraPanX,
                    panY = state.cameraPanY,
                    depthPreview = state.depthPreview,
                    showFloorGrid = state.showFloorGrid,
                    symmetryX = state.symmetryX,
                    symmetryZ = state.symmetryZ,
                    isolatedSliceY = state.isolatedSliceY,
                    pendingBoxAnchor = state.pendingBoxAnchor,
                    hoveredVoxel = if (prefs.stylusHoverCursor) hoveredVoxelPos else null,
                    hoveredFloorCell = if (prefs.stylusHoverCursor) hoveredFloorCell else null,
                    hoverEraser = hoverIsEraser,
                    hitCache = hitCache,
                    modifier = Modifier.fillMaxSize()
                )

                Row(
                    modifier = Modifier
                        .align(if (prefs.leftHandedLayout) Alignment.TopEnd else Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xCC0F172A))
                            .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
                            .combinedClickable(
                                onClick = vm::cycleToolMode,
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toolSettingsTarget = state.activeTool
                                }
                            )
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        val toolIcon = voxelToolIcon(state.activeTool)
                        Icon(toolIcon, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(14.dp))
                        Text(" ${state.activeTool.label}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xCC0F172A))
                            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .clickable { toolSettingsTarget = state.activeTool }
                            .padding(horizontal = 7.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Tool Settings",
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    val mirrorLabel = when {
                        state.symmetryX && state.symmetryZ -> "Mir: XZ"
                        state.symmetryX -> "Mir: X"
                        state.symmetryZ -> "Mir: Z"
                        else -> "Mir: Off"
                    }
                    val mirrorActive = state.symmetryX || state.symmetryZ
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (mirrorActive) Color(0xCC0369A1) else Color(0xCC0F172A))
                            .border(1.dp, if (mirrorActive) Color(0xFF38BDF8) else Color(0xFF334155), RoundedCornerShape(8.dp))
                            .clickable {
                                when {
                                    !state.symmetryX && !state.symmetryZ -> vm.toggleSymmetryX()
                                    state.symmetryX && !state.symmetryZ -> vm.toggleSymmetryZ()
                                    state.symmetryX && state.symmetryZ -> vm.toggleSymmetryX()
                                    else -> vm.toggleSymmetryZ()
                                }
                            }
                            .padding(horizontal = 7.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            Icons.Default.Flip,
                            contentDescription = "Cycle Mirror Symmetry",
                            tint = if (mirrorActive) Color.White else Color(0xFF64748B),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(" $mirrorLabel", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }

                    state.pendingBoxAnchor?.let { anchor ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xCCF59E0B))
                                .clickable(onClick = vm::cancelPendingBox)
                                .padding(horizontal = 7.dp, vertical = 5.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel Box", tint = Color(0xFF020617), modifier = Modifier.size(12.dp))
                            Text(
                                text = " (${anchor.first},${anchor.second},${anchor.third})",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF020617)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .align(if (prefs.leftHandedLayout) Alignment.TopStart else Alignment.TopEnd)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    state.isolatedSliceY?.let { sliceY ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xCCF59E0B))
                                .clickable(onClick = vm::clearSliceIsolation)
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "Y=$sliceY ×",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF020617)
                            )
                        }
                    }
                    if (state.isCameraTransformed) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xCC0F172A))
                                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .clickable(onClick = vm::resetCameraView)
                                .padding(horizontal = 7.dp, vertical = 5.dp)
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = "Reset 3D View", tint = Color(0xFF38BDF8), modifier = Modifier.size(12.dp))
                            val zoomLabel = if (state.cameraZoom > 1.05f || state.cameraZoom < 0.95f) {
                                " ${String.format(java.util.Locale.US, "%.1f×", state.cameraZoom)}"
                            } else {
                                " Reset"
                            }
                            Text(
                                text = zoomLabel,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    if (state.voxels.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xCC2A0F14))
                                .border(1.dp, Color(0x99EF4444), RoundedCornerShape(8.dp))
                                .clickable { showClearSceneConfirm = true }
                                .padding(horizontal = 7.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                Icons.Default.DeleteSweep,
                                contentDescription = "Clear All Voxels",
                                tint = Color(0xFFF87171),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = " Clear",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFFCA5A5),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    if (state.voxels.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xCC2A0F14))
                                .border(1.dp, Color(0x99EF4444), RoundedCornerShape(8.dp))
                                .clickable { showClearSceneConfirm = true }
                                .padding(horizontal = 7.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                Icons.Default.DeleteSweep,
                                contentDescription = "Clear All Voxels",
                                tint = Color(0xFFF87171),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = " Clear",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFFCA5A5),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xCC0F172A))
                            .border(
                                1.dp,
                                if (state.isCameraAngleCustom) Color(0xFF38BDF8).copy(alpha = 0.55f) else Color(0xFF334155),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable(onClick = vm::cycleCameraPreset)
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(13.dp))
                        Text(
                            text = " ${if (state.isCameraAngleCustom) "Free" else state.cameraPreset.label}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                val slicePrefix = state.isolatedSliceY?.let { "Slice Y=$it · " } ?: ""
                val hoverHint = hoveredVoxelPos?.let { (hx, hy, hz) ->
                    "${if (hoverIsEraser) "Pen Erase" else "Pen"} ($hx,$hy,$hz)"
                } ?: hoveredFloorCell?.let { (fx, fz) -> "Floor ($fx,$fz)" }
                Text(
                    text = hoverHint ?: (slicePrefix + when {
                        state.depthPreview -> "Depth Heatmap · Near→Far"
                        state.activeTool == VoxelToolMode.ORBIT -> "Drag orbit · 2-finger pinch/pan · Tap slider for options"
                        state.activeTool == VoxelToolMode.STAMP -> "Tap stamp ${state.activeStampPreset.label} · Tap slider for shapes"
                        else -> "Tap (${state.activeTool.label}) · Drag orbit · 2-finger zoom/pan"
                    }),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = if (hoverHint != null) Color(0xFF38BDF8) else Color(0xFF94A3B8),
                    modifier = Modifier
                        .align(if (prefs.leftHandedLayout) Alignment.BottomEnd else Alignment.BottomStart)
                        .padding(10.dp)
                )

                if (prefs.stylusOnlyDraw || hasDetectedStylus) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .align(if (prefs.leftHandedLayout) Alignment.BottomStart else Alignment.BottomEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (prefs.stylusOnlyDraw) Color(0xCC0369A1) else Color(0xCC0F172A))
                            .border(
                                1.dp,
                                if (prefs.stylusOnlyDraw) Color(0xFF38BDF8) else Color(0xFF334155),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                uiScope.launch {
                                    StudioPreferencesStore.update(context) { cur ->
                                        cur.copy(stylusOnlyDraw = !cur.stylusOnlyDraw)
                                    }
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (prefs.stylusOnlyDraw) Icons.Default.Lock else Icons.Default.Edit,
                            contentDescription = "S Pen Only Mode",
                            tint = if (prefs.stylusOnlyDraw) Color.White else Color(0xFF38BDF8),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (prefs.stylusOnlyDraw) "Pen Lock" else "S Pen",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }

            // Always-Visible Compact Quick Sculpt Dock:
            // [Arrow Open/Hide] + [Quick Tools (Tap=Select, Hold=Settings)] + [Color Sliding Bar]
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
                    val orderedQuickTools = remember(prefs.leftHandedLayout) {
                        if (prefs.leftHandedLayout) VoxelToolMode.entries.reversed() else VoxelToolMode.entries
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Prominent Arrow Button to Hide / Open bottom panel
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (bottomToolsExpanded) Color(0xFF0369A1) else Color(0xFF1E293B)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (bottomToolsExpanded) Color(0xFF38BDF8) else Color(0xFF334155),
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .clickable { bottomToolsExpanded = !bottomToolsExpanded }
                                .padding(horizontal = 7.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = if (bottomToolsExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                contentDescription = if (bottomToolsExpanded) "Hide Bottom Tools" else "Open Bottom Tools",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (bottomToolsExpanded) "Hide" else "Tools",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(width = 1.dp, height = 22.dp)
                                .background(Color(0xFF334155))
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(orderedQuickTools) { tool ->
                                val selected = state.activeTool == tool
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            if (selected) Color(0xFF0EA5E9).copy(alpha = 0.24f) else Color(0xFF162033)
                                        )
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) Color(0xFF38BDF8) else Color(0xFF283548),
                                            shape = RoundedCornerShape(9.dp)
                                        )
                                        .combinedClickable(
                                            onClick = { vm.selectTool(tool) },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                vm.selectTool(tool)
                                                toolSettingsTarget = tool
                                            }
                                        )
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = voxelToolIcon(tool),
                                        contentDescription = tool.label,
                                        tint = if (selected) Color(0xFF38BDF8) else Color(0xFF94A3B8),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = tool.label,
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else Color(0xFFCBD5E1)
                                    )
                                }
                            }
                        }
                    }

                    // Sleek Color Selection Sliding Bar (Hue/Tone continuous slider <-> Palette swatch slider)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(state.activeColor))
                                .border(2.dp, Color.White, CircleShape)
                                .clickable { spectrumColorBarMode = !spectrumColorBarMode }
                        )

                        if (spectrumColorBarMode) {
                            HueSlidingBar(
                                colorArgb = state.activeColor,
                                onColorChange = vm::selectActiveColor,
                                barHeight = 16.dp,
                                modifier = Modifier.weight(0.58f)
                            )
                            ToneSlidingBar(
                                colorArgb = state.activeColor,
                                onColorChange = vm::selectActiveColor,
                                barHeight = 16.dp,
                                modifier = Modifier.weight(0.42f)
                            )
                        } else {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                reverseLayout = prefs.leftHandedLayout,
                                modifier = Modifier.weight(1f)
                            ) {
                                items(state.palette) { c ->
                                    val picked = (c and 0x00FFFFFF) == (state.activeColor and 0x00FFFFFF)
                                    Box(
                                        modifier = Modifier
                                            .size(21.dp)
                                            .clip(CircleShape)
                                            .background(Color(c))
                                            .border(
                                                width = if (picked) 2.dp else 1.dp,
                                                color = if (picked) Color.White else Color(0xFF334155),
                                                shape = CircleShape
                                            )
                                            .clickable { vm.selectActiveColor(c) }
                                    )
                                }
                            }
                        }

                        Text(
                            text = if (spectrumColorBarMode) "Pal" else "Hue",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF1E293B))
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(6.dp))
                                .clickable { spectrumColorBarMode = !spectrumColorBarMode }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Arrow-Collapsible Bottom Tool, Pose & Material Deck
            AnimatedVisibility(
                visible = bottomToolsExpanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {

            // Sleek Single-Row Pose Timeline + Expandable Rig Drawer
            Surface(
                color = Color(0xFF0F172A),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
            ) {
                val activeKf = state.keyframes.getOrNull(state.activeKeyframeIndex)
                val activeDurationMs = activeKf?.durationMs ?: 180
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(
                            onClick = vm::toggleAnimationPlayback,
                            enabled = state.keyframes.size > 1,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = if (state.isPlayingAnimation) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play 3D Pose Loop",
                                tint = if (state.keyframes.size > 1) Color(0xFF38BDF8) else Color(0xFF475569),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Text(
                            text = "${state.animationFps}f",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF94A3B8),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF1E293B))
                                .clickable(onClick = vm::cycleAnimationFps)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            itemsIndexed(state.keyframes) { idx, kf ->
                                val selected = idx == state.activeKeyframeIndex
                                Text(
                                    text = kf.name.ifBlank { "P${idx + 1}" },
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color(0xFF020617) else Color(0xFFCBD5E1),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (selected) Color(0xFF38BDF8) else Color(0xFF1E293B))
                                        .clickable {
                                            if (selected) showRenamePoseDialog = true else vm.selectKeyframe(idx)
                                        }
                                        .padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = vm::addBlankKeyframe,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "New Blank Pose",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (rigsExpanded) Color(0xFF0369A1) else Color(0xFF1E293B))
                                .clickable { rigsExpanded = !rigsExpanded }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = "Rigs & Timings", tint = Color(0xFF38BDF8), modifier = Modifier.size(12.dp))
                            Text(" Rigs", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        }
                        Text(
                            text = "Bake →",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF0369A1).copy(alpha = 0.28f))
                                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .clickable { vm.sendSculptToBaker { onSwitchMode(StudioRoutes.BAKER_3D) } }
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = rigsExpanded,
                        enter = expandVertically(),
                        exit = shrinkVertically()
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "${activeDurationMs}ms",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFF59E0B),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF1E293B))
                                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(6.dp))
                                    .clickable {
                                        val nextMs = when {
                                            activeDurationMs < 120 -> 140
                                            activeDurationMs < 170 -> 180
                                            activeDurationMs < 230 -> 240
                                            activeDurationMs < 310 -> 320
                                            else -> 100
                                        }
                                        vm.setActiveKeyframeDuration(nextMs)
                                    }
                                    .padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (state.showPoseGhost) Color(0xFF0369A1) else Color(0xFF1E293B))
                                    .clickable(onClick = vm::togglePoseGhost)
                                    .padding(horizontal = 7.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.FilterNone, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                Text(" Ghost", fontSize = 10.sp, color = Color.White)
                            }
                            Text(
                                text = if (state.showLimbZoneOverlay) "Limbs On" else "Limb Zones",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (state.showLimbZoneOverlay) Color(0xFF020617) else Color(0xFFA78BFA),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (state.showLimbZoneOverlay) Color(0xFFA78BFA) else Color(0xFF1E1B4B))
                                    .border(1.dp, Color(0xFFA78BFA).copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                    .clickable(onClick = vm::toggleLimbZoneOverlay)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                            VoxelMotionPreset.entries.forEach { preset ->
                                val isPresetActive = state.activeMotionPreset == preset
                                Text(
                                    text = preset.label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isPresetActive) Color(0xFF38BDF8) else Color(0xFFCBD5E1),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isPresetActive) Color(0xFF0C4A6E) else Color(0xFF111827))
                                        .border(
                                            1.dp,
                                            if (isPresetActive) Color(0xFF38BDF8) else Color(0xFF334155),
                                            RoundedCornerShape(6.dp)
                                        )
                                        .clickable { vm.generateAutoMotionRig(preset) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = "Spin 4×",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFCBD5E1),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF111827))
                                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(6.dp))
                                    .clickable(onClick = vm::generateTurntableRig)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                            Text(
                                text = "Duplicate",
                                fontSize = 10.sp,
                                color = Color(0xFFCBD5E1),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF1E293B))
                                    .clickable(onClick = vm::duplicateKeyframe)
                                    .padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                            Text(
                                text = "Rename",
                                fontSize = 10.sp,
                                color = Color(0xFFCBD5E1),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF1E293B))
                                    .clickable { showRenamePoseDialog = true }
                                    .padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                            if (state.keyframes.size > 1) {
                                Text(
                                    text = "Delete Pose",
                                    fontSize = 10.sp,
                                    color = Color(0xFFF87171),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF1E293B))
                                        .clickable { vm.deleteKeyframe() }
                                        .padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (state.showLimbZoneOverlay) {
                            val zones = state.detectedLimbSummary
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                VoxelLimbZone.entries.forEach { z ->
                                    val count = zones[z] ?: 0
                                    if (count > 0) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFF0F172A))
                                                .border(1.dp, Color(z.previewColorArgb).copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(z.previewColorArgb))
                                            )
                                            Text("${z.label}:$count", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = Color.White)
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Physics Stride", fontSize = 10.sp, color = Color(0xFF94A3B8))
                                Slider(
                                    value = state.motionIntensity,
                                    onValueChange = vm::setMotionIntensity,
                                    valueRange = 0.5f..1.8f,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${(state.motionIntensity * 100f).roundToInt()}%",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFF38BDF8)
                                )
                            }
                        }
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
                ModelEditorTab.entries.forEach { tab ->
                    val selected = state.activeTab == tab
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) Color(0xFF1E293B) else Color.Transparent)
                            .clickable { vm.selectTab(tab) }
                            .padding(vertical = 6.dp)
                    ) {
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color(0xFF38BDF8) else Color(0xFF94A3B8)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (state.activeTab) {
                    ModelEditorTab.MATERIALS -> {
                        MaterialSettingsPanel(
                            selectedColorArgb = state.selectedMaterialColor,
                            properties = state.selectedMaterialProperties,
                            colorEntries = state.colorEntries,
                            onSelectColor = vm::selectMaterialColor,
                            onPickBrushColor = vm::selectActiveColor,
                            onMetallicChange = { vm.setMetallic(metallic = it) },
                            onRoughnessChange = { vm.setRoughness(roughness = it) },
                            onEmissiveChange = { vm.setEmissive(emissive = it) },
                            onNoiseChange = { vm.setSurfaceNoise(noise = it) },
                            onApplyPreset = { preset -> vm.applyMaterialPreset(preset) },
                            onResetColor = { vm.resetMaterialForColor() },
                            onResetAll = vm::resetAllMaterials
                        )
                    }

                    ModelEditorTab.TOOLS -> {
                        Surface(
                            color = Color(0xFF0F172A),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Active Tool: ${state.activeTool.label}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Pick tools from the strip above · Hold for options",
                                            fontSize = 10.sp,
                                            color = Color(0xFF94A3B8),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { toolSettingsTarget = state.activeTool },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Text(" Options", fontSize = 11.sp, maxLines = 1, softWrap = false)
                                    }
                                }

                                Text("3D Stamp Presets", fontSize = 12.sp, color = Color(0xFF94A3B8))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    VoxelStampPreset.entries.forEach { preset ->
                                        FilterChip(
                                            selected = state.activeTool == VoxelToolMode.STAMP && state.activeStampPreset == preset,
                                            onClick = { vm.selectStampPreset(preset) },
                                            label = { Text(preset.label, fontSize = 11.sp) }
                                        )
                                    }
                                    FilterChip(
                                        selected = state.stampRotationSteps > 0,
                                        onClick = vm::cycleStampRotation,
                                        label = { Text("Rot: ${state.stampRotationSteps * 90}°", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = state.stampCarveMode,
                                        onClick = vm::toggleStampCarveMode,
                                        label = { Text("Carve CSG", fontSize = 11.sp) }
                                    )
                                }

                                Text("Active Brush Color & Hue Sliding Bar", fontSize = 12.sp, color = Color(0xFF94A3B8))
                                StudioColorSlidingPanel(
                                    activeColorArgb = state.activeColor,
                                    palette = state.palette,
                                    onSelectColor = vm::selectActiveColor,
                                    reversePaletteLayout = prefs.leftHandedLayout
                                )

                                val voxelRamp = remember(state.activeColor) {
                                    HueShiftRampGenerator.generateHueShiftedRamp(state.activeColor)
                                }
                                Text("Hue-Shifted Ramp", fontSize = 11.sp, color = Color(0xFF94A3B8))
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    items(voxelRamp) { rc ->
                                        val selected = rc == state.activeColor
                                        Box(
                                            modifier = Modifier
                                                .size(23.dp)
                                                .clip(CircleShape)
                                                .background(Color(rc))
                                                .border(
                                                    width = if (selected) 2.dp else 1.dp,
                                                    color = if (selected) Color.White else Color(0xFF334155),
                                                    shape = CircleShape
                                                )
                                                .clickable { vm.selectActiveColor(rc) }
                                        )
                                    }
                                }

                                Text("Mirror & Floor Grid", fontSize = 12.sp, color = Color(0xFF94A3B8))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = state.symmetryX,
                                        onClick = vm::toggleSymmetryX,
                                        label = { Text("Mirror X", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = state.symmetryY,
                                        onClick = vm::toggleSymmetryY,
                                        label = { Text("Mirror Y", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = state.symmetryZ,
                                        onClick = vm::toggleSymmetryZ,
                                        label = { Text("Mirror Z", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = state.showFloorGrid,
                                        onClick = vm::toggleFloorGrid,
                                        leadingIcon = { Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        label = { Text("Floor Grid", fontSize = 11.sp) }
                                    )
                                }

                                Text("Precision Y-Slice & Slice Clipboard", fontSize = 12.sp, color = Color(0xFF94A3B8))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = state.isolatedSliceY != null,
                                        onClick = vm::toggleIsolateSlice,
                                        label = {
                                            Text(
                                                text = if (state.isolatedSliceY != null) "Slice Y=${state.isolatedSliceY}" else "Isolate Y",
                                                fontSize = 11.sp
                                            )
                                        }
                                    )
                                    FilterChip(
                                        selected = false,
                                        enabled = (state.isolatedSliceY ?: 0) > 0,
                                        onClick = { vm.stepSliceY(-1) },
                                        label = { Text("Y -1", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = false,
                                        enabled = (state.isolatedSliceY ?: 0) < state.gridSize - 1,
                                        onClick = { vm.stepSliceY(1) },
                                        label = { Text("Y +1", fontSize = 11.sp) }
                                    )
                                    if (state.isolatedSliceY != null) {
                                        FilterChip(
                                            selected = false,
                                            onClick = vm::clearSliceIsolation,
                                            label = { Text("All Y", fontSize = 11.sp) }
                                        )
                                    }
                                    FilterChip(
                                        selected = false,
                                        onClick = vm::copyActiveSlice,
                                        leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(13.dp)) },
                                        label = { Text("Copy Slice", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = false,
                                        enabled = state.sliceClipboardCount > 0,
                                        onClick = vm::pasteClipboardToSlice,
                                        label = {
                                            Text(
                                                text = if (state.sliceClipboardCount > 0) "Paste (${state.sliceClipboardCount}v)" else "Paste Slice",
                                                fontSize = 11.sp
                                            )
                                        }
                                    )
                                }

                                Text("3D Bulk Transforms", fontSize = 12.sp, color = Color(0xFF94A3B8))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(selected = false, onClick = vm::rotateModelY90, label = { Text("Rot Y 90°", fontSize = 11.sp) })
                                    FilterChip(selected = false, onClick = vm::flipModelX, label = { Text("Flip X", fontSize = 11.sp) })
                                    FilterChip(selected = false, onClick = vm::flipModelZ, label = { Text("Flip Z", fontSize = 11.sp) })
                                    FilterChip(selected = false, onClick = { vm.nudgeModelY(1) }, label = { Text("Up +1", fontSize = 11.sp) })
                                    FilterChip(selected = false, onClick = { vm.nudgeModelY(-1) }, label = { Text("Down -1", fontSize = 11.sp) })
                                    FilterChip(selected = false, onClick = vm::dropModelToFloor, label = { Text("Floor Snap", fontSize = 11.sp) })
                                    FilterChip(selected = false, onClick = vm::centerModelXZ, label = { Text("Center XZ", fontSize = 11.sp) })
                                    FilterChip(selected = false, onClick = vm::hollowInteriorVoxels, label = { Text("Hollow", fontSize = 11.sp) })
                                    FilterChip(
                                        selected = false,
                                        enabled = state.gridSize <= 24 && state.voxels.isNotEmpty(),
                                        onClick = vm::subdivideVoxels2x,
                                        label = { Text("2× Tiny Detail", fontSize = 11.sp) }
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = vm::loadSampleBot,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text(" Sample Bot", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = vm::clearScene,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFFF87171))
                                        Text(" Clear Scene", fontSize = 12.sp, color = Color(0xFFF87171))
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val slug = state.projectName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "voxel_sculpt" }
                                            glbExporter.launch("${slug}.glb")
                                        },
                                        enabled = !state.isExportingGlb && state.voxels.isNotEmpty(),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text(" Export .GLB", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val slug = state.projectName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "voxel_sculpt" }
                                            objZipExporter.launch("${slug}_obj.zip")
                                        },
                                        enabled = !state.isExportingGlb && state.voxels.isNotEmpty(),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text(" Export .OBJ", fontSize = 12.sp)
                                    }
                                }

                                Button(
                                    onClick = { vm.sendSculptToBaker { onSwitchMode(StudioRoutes.BAKER_3D) } },
                                    enabled = !state.isExportingGlb && state.voxels.isNotEmpty(),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Text(" Bake 8-Dir Sprites", fontSize = 12.sp)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { voxImporter.launch(arrayOf("*/*")) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text(" Import .VOX", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val slug = state.projectName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "voxel_sculpt" }
                                            voxExporter.launch("${slug}.vox")
                                        },
                                        enabled = state.voxels.isNotEmpty(),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text(" Export .VOX", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    ModelEditorTab.CAMERA -> {
                        Surface(
                            color = Color(0xFF0F172A),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Camera & Diagnostics", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    CameraPreset.entries.forEach { preset ->
                                        FilterChip(
                                            selected = state.cameraPreset == preset,
                                            onClick = { vm.selectCameraPreset(preset) },
                                            label = { Text(preset.label, fontSize = 11.sp) }
                                        )
                                    }
                                    FilterChip(
                                        selected = state.depthPreview,
                                        onClick = vm::toggleDepthPreview,
                                        leadingIcon = { Icon(Icons.Default.Contrast, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        label = { Text("Depth Heatmap", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = state.autoRotate,
                                        onClick = vm::toggleAutoRotate,
                                        leadingIcon = { Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        label = { Text("Turntable", fontSize = 11.sp) }
                                    )
                                }
                                OutlinedButton(onClick = vm::resetCameraView) {
                                    Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Text(" Reset View & Zoom", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
                }
            } // end AnimatedVisibility (bottomToolsExpanded)
        }
    }

    toolSettingsTarget?.let { targetTool ->
        AlertDialog(
            onDismissRequest = { toolSettingsTarget = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(voxelToolIcon(targetTool), contentDescription = null, tint = Color(0xFF38BDF8))
                    Text("${targetTool.label} Settings", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (targetTool) {
                        VoxelToolMode.ORBIT -> {
                            Text("Camera Angles & Viewfinder", fontSize = 12.sp, color = Color(0xFF94A3B8))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                CameraPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = state.cameraPreset == preset,
                                        onClick = { vm.selectCameraPreset(preset) },
                                        label = { Text(preset.label, fontSize = 11.sp) }
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = state.autoRotate,
                                    onClick = vm::toggleAutoRotate,
                                    label = { Text("Auto Rotate", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = state.depthPreview,
                                    onClick = vm::toggleDepthPreview,
                                    label = { Text("Depth Heatmap", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = state.showFloorGrid,
                                    onClick = vm::toggleFloorGrid,
                                    label = { Text("Floor Grid", fontSize = 11.sp) }
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    vm.resetCameraView()
                                    toolSettingsTarget = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text(" Reset Camera & Zoom", fontSize = 12.sp)
                            }
                        }

                        VoxelToolMode.STAMP -> {
                            Text("3D Stamp Shape", fontSize = 12.sp, color = Color(0xFF94A3B8))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                VoxelStampPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = state.activeStampPreset == preset,
                                        onClick = { vm.selectStampPreset(preset) },
                                        label = { Text(preset.label, fontSize = 11.sp) }
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = state.stampRotationSteps > 0,
                                    onClick = vm::cycleStampRotation,
                                    label = { Text("Rotate: ${state.stampRotationSteps * 90}°", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = state.stampCarveMode,
                                    onClick = vm::toggleStampCarveMode,
                                    label = { Text(if (state.stampCarveMode) "Carve CSG (Subtract)" else "Add CSG", fontSize = 11.sp) }
                                )
                            }
                            Text("Mirror Symmetry", fontSize = 12.sp, color = Color(0xFF94A3B8))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(selected = state.symmetryX, onClick = vm::toggleSymmetryX, label = { Text("Mirror X", fontSize = 11.sp) })
                                FilterChip(selected = state.symmetryY, onClick = vm::toggleSymmetryY, label = { Text("Mirror Y", fontSize = 11.sp) })
                                FilterChip(selected = state.symmetryZ, onClick = vm::toggleSymmetryZ, label = { Text("Mirror Z", fontSize = 11.sp) })
                            }
                            Text("Stamp Color", fontSize = 12.sp, color = Color(0xFF94A3B8))
                            StudioColorSlidingPanel(
                                activeColorArgb = state.activeColor,
                                palette = state.palette,
                                onSelectColor = vm::selectActiveColor,
                                reversePaletteLayout = prefs.leftHandedLayout
                            )
                        }

                        VoxelToolMode.PICK -> {
                            val props = state.selectedMaterialProperties.clamped()
                            Text(
                                text = "Selected Color ${state.selectedMaterialColor.toHexRgbString()} · M ${(props.metallic * 100f).roundToInt()}% R ${(props.roughness * 100f).roundToInt()}%",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF38BDF8)
                            )
                            StudioColorSlidingPanel(
                                activeColorArgb = state.activeColor,
                                palette = state.palette,
                                onSelectColor = vm::selectActiveColor,
                                reversePaletteLayout = prefs.leftHandedLayout
                            )
                            Text("Quick Surface Material", fontSize = 12.sp, color = Color(0xFF94A3B8))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                VoxelMaterialPresets.ALL.forEach { preset ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { vm.applyMaterialPreset(preset) },
                                        label = { Text(preset.label, fontSize = 11.sp) }
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    vm.selectTab(ModelEditorTab.MATERIALS)
                                    bottomToolsExpanded = true
                                    toolSettingsTarget = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Open Full PBR Material Sliders", fontSize = 12.sp)
                            }
                        }

                        VoxelToolMode.ERASE -> {
                            Text("Erase Symmetry & Precision Y-Slice", fontSize = 12.sp, color = Color(0xFF94A3B8))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(selected = state.symmetryX, onClick = vm::toggleSymmetryX, label = { Text("Mirror X", fontSize = 11.sp) })
                                FilterChip(selected = state.symmetryY, onClick = vm::toggleSymmetryY, label = { Text("Mirror Y", fontSize = 11.sp) })
                                FilterChip(selected = state.symmetryZ, onClick = vm::toggleSymmetryZ, label = { Text("Mirror Z", fontSize = 11.sp) })
                                FilterChip(selected = state.showFloorGrid, onClick = vm::toggleFloorGrid, label = { Text("Floor Grid", fontSize = 11.sp) })
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = state.isolatedSliceY != null,
                                    onClick = vm::toggleIsolateSlice,
                                    label = { Text(state.isolatedSliceY?.let { "Slice Y=$it" } ?: "Isolate Y", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = false,
                                    enabled = (state.isolatedSliceY ?: 0) > 0,
                                    onClick = { vm.stepSliceY(-1) },
                                    label = { Text("Y -1", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = false,
                                    enabled = (state.isolatedSliceY ?: 0) < state.gridSize - 1,
                                    onClick = { vm.stepSliceY(1) },
                                    label = { Text("Y +1", fontSize = 11.sp) }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { vm.hollowInteriorVoxels() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Hollow Interior", fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        vm.clearScene()
                                        toolSettingsTarget = null
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Clear Pose", fontSize = 11.sp)
                                }
                            }
                        }

                        VoxelToolMode.ADD,
                        VoxelToolMode.BOX,
                        VoxelToolMode.FILL,
                        VoxelToolMode.PAINT -> {
                            Text("Brush Color & Spectrum Slider", fontSize = 12.sp, color = Color(0xFF94A3B8))
                            StudioColorSlidingPanel(
                                activeColorArgb = state.activeColor,
                                palette = state.palette,
                                onSelectColor = vm::selectActiveColor,
                                reversePaletteLayout = prefs.leftHandedLayout
                            )
                            Text("Mirror Symmetry & Floor Grid", fontSize = 12.sp, color = Color(0xFF94A3B8))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(selected = state.symmetryX, onClick = vm::toggleSymmetryX, label = { Text("Mirror X", fontSize = 11.sp) })
                                FilterChip(selected = state.symmetryY, onClick = vm::toggleSymmetryY, label = { Text("Mirror Y", fontSize = 11.sp) })
                                FilterChip(selected = state.symmetryZ, onClick = vm::toggleSymmetryZ, label = { Text("Mirror Z", fontSize = 11.sp) })
                                FilterChip(selected = state.showFloorGrid, onClick = vm::toggleFloorGrid, label = { Text("Floor Grid", fontSize = 11.sp) })
                            }
                            Text("Precision Y-Slice Lock", fontSize = 12.sp, color = Color(0xFF94A3B8))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = state.isolatedSliceY != null,
                                    onClick = vm::toggleIsolateSlice,
                                    label = { Text(state.isolatedSliceY?.let { "Slice Y=$it" } ?: "Isolate Y", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = false,
                                    enabled = (state.isolatedSliceY ?: 0) > 0,
                                    onClick = { vm.stepSliceY(-1) },
                                    label = { Text("Y -1", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = false,
                                    enabled = (state.isolatedSliceY ?: 0) < state.gridSize - 1,
                                    onClick = { vm.stepSliceY(1) },
                                    label = { Text("Y +1", fontSize = 11.sp) }
                                )
                                if (state.isolatedSliceY != null) {
                                    FilterChip(
                                        selected = false,
                                        onClick = vm::clearSliceIsolation,
                                        label = { Text("All Y", fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { toolSettingsTarget = null }) {
                    Text("Done")
                }
            }
        )
    }

    if (showRenamePoseDialog) {
        val currentPose = state.keyframes.getOrNull(state.activeKeyframeIndex)
        var poseName by remember(state.activeKeyframeIndex, currentPose?.name) {
            mutableStateOf(currentPose?.name ?: "Pose ${state.activeKeyframeIndex + 1}")
        }
        AlertDialog(
            onDismissRequest = { showRenamePoseDialog = false },
            title = { Text("Rename Keyframe Pose", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = poseName,
                    onValueChange = { poseName = it },
                    singleLine = true,
                    label = { Text("Pose Name") }
                )
            },
            dismissButton = {
                TextButton(onClick = { showRenamePoseDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.renameActiveKeyframe(poseName)
                        showRenamePoseDialog = false
                    }
                ) {
                    Text("Save")
                }
            }
        )
    }

    if (showLibrarySheet) {
        var saveName by remember { mutableStateOf("${state.projectName}_Copy") }
        var searchQuery by remember { mutableStateOf("") }
        var activeTagFilter by remember { mutableStateOf<String?>(null) }
        val presetTags = remember { listOf("character", "prop", "tile", "fx", "ui") }
        val filteredSaved = remember(state.savedProjects, searchQuery, activeTagFilter) {
            val q = searchQuery.trim().lowercase()
            state.savedProjects.filter { item ->
                val matchesName = q.isEmpty() ||
                    item.name.lowercase().contains(q) ||
                    item.tags.any { it.contains(q) }
                val matchesTag = activeTagFilter == null || activeTagFilter in item.tags
                matchesName && matchesTag
            }
        }

        val librarySheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLibrarySheet = false },
            sheetState = librarySheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("3D Templates & Saved Models", fontWeight = FontWeight.Bold, fontSize = 16.sp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            showLibrarySheet = false
                            showPromptForgeDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Voxel Builder", fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            showLibrarySheet = false
                            showPhoto3DDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Photo / Camera", fontSize = 12.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            showLibrarySheet = false
                            voxImporter.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(" Import .VOX", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val slug = state.projectName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                            showLibrarySheet = false
                            voxExporter.launch("${slug}.vox")
                        },
                        enabled = state.voxels.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(" Export .VOX", fontSize = 12.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val slug = state.projectName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "voxel_sculpt" }
                            showLibrarySheet = false
                            glbExporter.launch("${slug}.glb")
                        },
                        enabled = !state.isExportingGlb && state.voxels.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(" Export .GLB", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val slug = state.projectName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "voxel_sculpt" }
                            showLibrarySheet = false
                            objZipExporter.launch("${slug}_obj.zip")
                        },
                        enabled = !state.isExportingGlb && state.voxels.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(" Export .OBJ+.MTL", fontSize = 12.sp)
                    }
                }

                Text("Starter Voxel Templates", fontSize = 12.sp, color = Color(0xFF94A3B8))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    VoxelTemplates.ALL.forEach { tpl ->
                        FilterChip(
                            selected = state.projectName == tpl.name,
                            onClick = {
                                vm.loadTemplate(tpl)
                                showLibrarySheet = false
                            },
                            label = { Text("${tpl.name} (${tpl.voxels.size}v)", fontSize = 11.sp) }
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                Text("Active Model Tags (${state.projectName})", fontSize = 11.sp, color = Color(0xFF94A3B8))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presetTags.forEach { tag ->
                        FilterChip(
                            selected = tag in state.projectTags,
                            onClick = { vm.toggleVoxelTag(tag) },
                            label = { Text("#$tag", fontSize = 10.sp) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = saveName,
                        onValueChange = { saveName = it },
                        label = { Text("Save Current As") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            vm.saveAsNewVoxelProject(saveName)
                        }
                    ) {
                        Text("Save", fontSize = 12.sp)
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search saved 3D models or #tag...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = activeTagFilter == null,
                        onClick = { activeTagFilter = null },
                        label = { Text("All (${state.savedProjects.size})", fontSize = 10.sp) }
                    )
                    presetTags.forEach { tag ->
                        FilterChip(
                            selected = activeTagFilter == tag,
                            onClick = { activeTagFilter = if (activeTagFilter == tag) null else tag },
                            label = { Text("#$tag", fontSize = 10.sp) }
                        )
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filteredSaved, key = { it.id }) { item ->
                        val isCurrent = item.id == state.projectId
                        Surface(
                            color = if (isCurrent) Color(0xFF1E293B) else Color(0xFF0F172A),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.openSavedVoxelProject(item.id)
                                    showLibrarySheet = false
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = if (isCurrent) "${item.name} (Active)" else item.name,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = if (isCurrent) Color(0xFF38BDF8) else Color.White
                                    )
                                    val tagSuffix = if (item.tags.isNotEmpty()) {
                                        " · " + item.tags.joinToString(" ") { "#$it" }
                                    } else ""
                                    Text(
                                        text = "${item.voxelCount} voxels · ${item.frameCount} poses · ${item.gridSize}³$tagSuffix",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color(0xFF94A3B8)
                                    )
                                }
                                IconButton(onClick = { vm.deleteSavedVoxelProject(item.id) }) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Delete 3D Model",
                                        tint = Color(0xFFF87171),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPromptForgeDialog) {
        var forgePrompt by remember { mutableStateOf(OfflinePromptForgeEngine.SAMPLE_PROMPTS.first()) }
        var forgeSeed by remember { mutableIntStateOf(0) }
        var highDetail24 by remember { mutableStateOf(false) }
        var autoWalkRig by remember { mutableStateOf(false) }
        val previewHitCache = remember { ViewportHitCache() }
        val livePreview = remember(forgePrompt, forgeSeed, highDetail24) {
            OfflinePromptForgeEngine.forgeFromPrompt(
                rawPrompt = forgePrompt,
                variationSeed = forgeSeed,
                highDetail24 = highDetail24
            )
        }
        val activeTokens = remember(forgePrompt) {
            forgePrompt.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }.toSet()
        }
        AlertDialog(
            onDismissRequest = { showPromptForgeDialog = false },
            properties = DialogProperties(dismissOnClickOutside = false),
            title = {
                Text(
                    "Voxel Builder (Offline)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0B1220))
                            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VoxelPbrViewportCanvas(
                            voxels = livePreview.voxels,
                            gridSize = livePreview.gridSize,
                            voxelMaterials = livePreview.materials,
                            yawDeg = 35f,
                            pitchDeg = 26f,
                            zoom = 1.05f,
                            depthPreview = false,
                            showFloorGrid = true,
                            hitCache = previewHitCache,
                            modifier = Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF090D16))
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = livePreview.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = livePreview.summary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF38BDF8),
                                maxLines = 2
                            )
                            OutlinedButton(
                                onClick = { forgeSeed++ },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(13.dp))
                                Text(" Variation #${forgeSeed + 1}", fontSize = 10.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    Text(
                        text = "Built-in offline shapes (not AI). Combine a shape, color, and parts. For anything else, use Photo & Custom Server.",
                        fontSize = 10.sp,
                        color = Color(0xFF94A3B8)
                    )

                    OutlinedTextField(
                        value = forgePrompt,
                        onValueChange = {
                            forgePrompt = it
                            forgeSeed = 0
                        },
                        minLines = 1,
                        maxLines = 2,
                        label = { Text("Keywords (optional)") },
                        placeholder = { Text("e.g. dragon frost wings", fontSize = 11.sp) },
                        trailingIcon = {
                            if (forgePrompt.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        forgePrompt = ""
                                        forgeSeed = 0
                                    }
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear keywords", modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!livePreview.matchedBuiltInShape && forgePrompt.isNotBlank()) {
                        Text(
                            text = "No built-in shape matches \"${forgePrompt.trim()}\" — showing Hero / Knight. Pick one of the shapes below.",
                            fontSize = 10.sp,
                            color = Color(0xFFFBBF24)
                        )
                    }

                    Text("1. Pick Shape (${OfflinePromptForgeEngine.SUBJECT_TAGS.size} built-in)", fontSize = 10.sp, color = Color(0xFF94A3B8))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(OfflinePromptForgeEngine.SUBJECT_TAGS) { tag ->
                            FilterChip(
                                selected = tag in activeTokens,
                                onClick = {
                                    forgePrompt = OfflinePromptForgeEngine.toggleGroupTag(
                                        forgePrompt, tag, OfflinePromptForgeEngine.SUBJECT_TAGS
                                    )
                                    forgeSeed = 0
                                },
                                label = { Text(tag.replaceFirstChar { it.uppercase() }, fontSize = 10.sp, maxLines = 1) }
                            )
                        }
                    }

                    Text("2. Pick Color & Parts", fontSize = 10.sp, color = Color(0xFF94A3B8))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(OfflinePromptForgeEngine.STYLE_TAGS) { tag ->
                            FilterChip(
                                selected = tag in activeTokens,
                                onClick = {
                                    forgePrompt = OfflinePromptForgeEngine.toggleGroupTag(
                                        forgePrompt, tag, OfflinePromptForgeEngine.STYLE_TAGS
                                    )
                                    forgeSeed = 0
                                },
                                label = { Text(tag.replaceFirstChar { it.uppercase() }, fontSize = 10.sp, maxLines = 1) }
                            )
                        }
                        items(OfflinePromptForgeEngine.GEAR_TAGS) { tag ->
                            FilterChip(
                                selected = tag in activeTokens,
                                onClick = {
                                    forgePrompt = OfflinePromptForgeEngine.toggleGroupTag(forgePrompt, tag, null)
                                    forgeSeed = 0
                                },
                                label = { Text("+$tag", fontSize = 10.sp, maxLines = 1) }
                            )
                        }
                    }

                    Text("Combo Ideas", fontSize = 10.sp, color = Color(0xFF94A3B8))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(OfflinePromptForgeEngine.SAMPLE_PROMPTS) { sample ->
                            FilterChip(
                                selected = forgePrompt.equals(sample, ignoreCase = true),
                                onClick = {
                                    forgePrompt = sample
                                    forgeSeed = 0
                                },
                                label = { Text(sample, fontSize = 10.sp, maxLines = 1) }
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = !highDetail24,
                            onClick = { highDetail24 = false },
                            label = { Text("16³ Standard", fontSize = 10.sp) }
                        )
                        FilterChip(
                            selected = highDetail24,
                            onClick = { highDetail24 = true },
                            label = { Text("24³ Beveled", fontSize = 10.sp) }
                        )
                        FilterChip(
                            selected = autoWalkRig,
                            onClick = { autoWalkRig = !autoWalkRig },
                            label = { Text("Auto Walk Rig", fontSize = 10.sp) }
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPromptForgeDialog = false },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) { Text("Cancel", maxLines = 1, softWrap = false) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.forgeFromPrompt(
                            prompt = forgePrompt,
                            variationSeed = forgeSeed,
                            highDetail24 = highDetail24,
                            autoWalkRig = autoWalkRig
                        )
                        showPromptForgeDialog = false
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(if (autoWalkRig) "Apply + Rig" else "Apply 3D", maxLines = 1, softWrap = false)
                }
            }
        )
    }

    if (showClearSceneConfirm) {
        AlertDialog(
            onDismissRequest = { showClearSceneConfirm = false },
            containerColor = Color(0xFF0F172A),
            titleContentColor = Color(0xFFF8FAFC),
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Clear all voxels?", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Text(
                    "This clears all ${state.voxels.size} voxels from the ${state.gridSize}³ scene. You can undo right after.",
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearSceneConfirm = false
                        vm.clearScene()
                    }
                ) {
                    Text("Clear All", color = Color(0xFFF87171), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearSceneConfirm = false }) {
                    Text("Cancel", fontSize = 12.sp)
                }
            }
        )
    }

    if (showClearSceneConfirm) {
        AlertDialog(
            onDismissRequest = { showClearSceneConfirm = false },
            containerColor = Color(0xFF0F172A),
            titleContentColor = Color(0xFFF8FAFC),
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Clear all voxels?", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Text(
                    "This clears all ${state.voxels.size} voxels from the ${state.gridSize}³ scene. You can undo right after.",
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearSceneConfirm = false
                        vm.clearScene()
                    }
                ) {
                    Text("Clear All", color = Color(0xFFF87171), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearSceneConfirm = false }) {
                    Text("Cancel", fontSize = 12.sp)
                }
            }
        )
    }

    if (showPhoto3DDialog) {
        AlertDialog(
            onDismissRequest = { showPhoto3DDialog = false },
            properties = DialogProperties(dismissOnClickOutside = false),
            title = {
                Text(
                    "Photo to 3D Voxel",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VisionSwitchConfigPanel(
                        prefs = prefs,
                        showDepthModelSlot = true,
                        onFeedback = { msg ->
                            uiScope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    )

                    Text("3D Voxel Grid Resolution", fontSize = 11.sp, color = Color(0xFFCBD5E1))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(16, 24, 32).forEach { grid ->
                            FilterChip(
                                selected = photo3DConfig.gridSize == grid,
                                onClick = { photo3DConfig = photo3DConfig.copy(gridSize = grid) },
                                label = { Text("${grid}³", fontSize = 10.sp) }
                            )
                        }
                    }

                    Text("Sculpt Depth Profile", fontSize = 11.sp, color = Color(0xFFCBD5E1))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DepthSculptProfile.entries.forEach { prof ->
                            FilterChip(
                                selected = photo3DConfig.profile == prof,
                                onClick = { photo3DConfig = photo3DConfig.copy(profile = prof) },
                                label = { Text(prof.label, fontSize = 10.sp) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Extrusion Thickness", fontSize = 11.sp, color = Color(0xFFCBD5E1))
                        Text(
                            "${photo3DConfig.maxDepthVoxels} voxels",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF38BDF8)
                        )
                    }
                    Slider(
                        value = photo3DConfig.maxDepthVoxels.toFloat(),
                        onValueChange = {
                            photo3DConfig = photo3DConfig.copy(maxDepthVoxels = it.roundToInt().coerceIn(3, 12))
                        },
                        valueRange = 3f..12f,
                        steps = 8
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = photo3DConfig.symmetricZ,
                            onClick = { photo3DConfig = photo3DConfig.copy(symmetricZ = !photo3DConfig.symmetricZ) },
                            label = { Text("Double-Sided Z", fontSize = 10.sp) }
                        )
                        FilterChip(
                            selected = photo3DConfig.lockToActivePalette,
                            onClick = {
                                photo3DConfig = photo3DConfig.copy(
                                    lockToActivePalette = !photo3DConfig.lockToActivePalette
                                )
                            },
                            label = { Text("Lock Palette", fontSize = 10.sp) }
                        )
                        FilterChip(
                            selected = photo3DAutoWalkRig,
                            onClick = { photo3DAutoWalkRig = !photo3DAutoWalkRig },
                            label = { Text("Auto Walk Rig", fontSize = 10.sp) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                showPhoto3DDialog = false
                                photoTo3DGalleryLauncher.launch("image/*")
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Gallery", fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = {
                                showPhoto3DDialog = false
                                runCatching {
                                    val snapDir = File(context.cacheDir, "camera_snap").apply { mkdirs() }
                                    snapDir.listFiles()?.forEach { oldFile ->
                                        if (System.currentTimeMillis() - oldFile.lastModified() > 600_000L) {
                                            oldFile.delete()
                                        }
                                    }
                                    val snapFile = File(snapDir, "snap3d_${System.currentTimeMillis()}.jpg")
                                    val contentUri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        snapFile
                                    )
                                    pending3DCameraUriStr = contentUri.toString()
                                    takeCamera3DSnapLauncher.launch(contentUri)
                                }.onFailure { err ->
                                    pending3DCameraUriStr = null
                                    uiScope.launch {
                                        snackbarHostState.showSnackbar(err.message ?: "No camera app available")
                                    }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Camera", fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPhoto3DDialog = false }) { Text("Close") }
            }
        )
    }
}

private fun voxelToolIcon(tool: VoxelToolMode): ImageVector = when (tool) {
    VoxelToolMode.ORBIT -> Icons.Default._3dRotation
    VoxelToolMode.ADD -> Icons.Default.AddBox
    VoxelToolMode.BOX -> Icons.Default.ViewInAr
    VoxelToolMode.FILL -> Icons.Default.FormatColorFill
    VoxelToolMode.PAINT -> Icons.Default.Brush
    VoxelToolMode.ERASE -> Icons.Default.LayersClear
    VoxelToolMode.PICK -> Icons.Default.Colorize
    VoxelToolMode.STAMP -> Icons.Default.Category
}

private class ViewportHitCache {
    var faces: List<ProjectedVoxelFace> = emptyList()
    var floorCells: List<ProjectedFloorCell> = emptyList()

    fun findTopFaceAt(point: Offset): ProjectedVoxelFace? {
        for (i in faces.indices.reversed()) {
            val f = faces[i]
            if (isPointInQuad(point, f.p0, f.p1, f.p2, f.p3)) {
                return f
            }
        }
        return null
    }

    fun findFloorCellAt(point: Offset): Pair<Int, Int>? {
        for (c in floorCells) {
            if (isPointInQuad(point, c.p0, c.p1, c.p2, c.p3)) {
                return c.x to c.z
            }
        }
        return null
    }

    private fun isPointInQuad(
        p: Offset,
        a: Offset,
        b: Offset,
        c: Offset,
        d: Offset
    ): Boolean = pointInTri(p, a, b, c) || pointInTri(p, a, c, d)

    private fun pointInTri(p: Offset, a: Offset, b: Offset, c: Offset): Boolean {
        val d1 = sign2d(p, a, b)
        val d2 = sign2d(p, b, c)
        val d3 = sign2d(p, c, a)
        val hasNeg = (d1 < 0f) || (d2 < 0f) || (d3 < 0f)
        val hasPos = (d1 > 0f) || (d2 > 0f) || (d3 > 0f)
        return !(hasNeg && hasPos)
    }

    private fun sign2d(p1: Offset, p2: Offset, p3: Offset): Float =
        (p1.x - p3.x) * (p2.y - p3.y) - (p2.x - p3.x) * (p1.y - p3.y)
}

private data class ProjectedFloorCell(
    val x: Int,
    val z: Int,
    val p0: Offset,
    val p1: Offset,
    val p2: Offset,
    val p3: Offset
)

private data class ProjectedVoxelFace(
    val block: VoxelBlock,
    val nx: Int,
    val ny: Int,
    val nz: Int,
    val depth: Float,
    val p0: Offset,
    val p1: Offset,
    val p2: Offset,
    val p3: Offset,
    val fillColor: Color
)

@Composable
private fun VoxelPbrViewportCanvas(
    voxels: List<VoxelBlock>,
    ghostVoxels: List<VoxelBlock> = emptyList(),
    gridSize: Int,
    voxelMaterials: Map<Int, VoxelMaterialProperties>,
    yawDeg: Float,
    pitchDeg: Float,
    zoom: Float,
    panX: Float = 0f,
    panY: Float = 0f,
    depthPreview: Boolean,
    showFloorGrid: Boolean,
    symmetryX: Boolean = false,
    symmetryZ: Boolean = false,
    isolatedSliceY: Int? = null,
    pendingBoxAnchor: Triple<Int, Int, Int>? = null,
    hoveredVoxel: Triple<Int, Int, Int>? = null,
    hoveredFloorCell: Pair<Int, Int>? = null,
    hoverEraser: Boolean = false,
    hitCache: ViewportHitCache,
    modifier: Modifier = Modifier
) {
    val reusablePath = remember { Path() }
    val edgeStroke = remember { Stroke(width = 0.7f) }
    val cornerX = remember { FloatArray(8) }
    val cornerY = remember { FloatArray(8) }
    val cornerD = remember { FloatArray(8) }
    val viewDir = remember { floatArrayOf(0f, 0f, 1f) }
    val keyLightDir = remember { normalize3(0.45f, 0.78f, 0.42f) }
    val rimLightDir = remember { normalize3(-0.55f, 0.35f, -0.75f) }
    val faceNormals = remember {
        arrayOf(
            intArrayOf(0, 1, 0),   // +Y top
            intArrayOf(0, 0, 1),   // +Z front
            intArrayOf(1, 0, 0),   // +X right
            intArrayOf(0, 0, -1),  // -Z back
            intArrayOf(-1, 0, 0),  // -X left
            intArrayOf(0, -1, 0)   // -Y bottom
        )
    }
    val faceVerts = remember {
        arrayOf(
            intArrayOf(3, 2, 6, 7),
            intArrayOf(4, 5, 6, 7),
            intArrayOf(1, 5, 6, 2),
            intArrayOf(0, 1, 2, 3),
            intArrayOf(0, 4, 7, 3),
            intArrayOf(0, 1, 5, 4)
        )
    }

    Canvas(modifier = modifier) {
        val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
        val pitchRad = Math.toRadians(pitchDeg.toDouble()).toFloat()
        val cosY = cos(yawRad)
        val sinY = sin(yawRad)
        val cosP = cos(pitchRad)
        val sinP = sin(pitchRad)

        val scale = (size.minDimension / max(gridSize.toFloat(), 8f)) * 0.88f * zoom
        val centerX = size.width / 2f + panX
        val centerY = size.height * 0.56f + panY
        val half = gridSize / 2f
        val baseFloorY = -half * 0.45f
        val activeGridY = baseFloorY + (isolatedSliceY ?: 0).toFloat()

        fun projectPoint(wx: Float, wy: Float, wz: Float): Triple<Float, Float, Float> {
            val rx = wx * cosY - wz * sinY
            val rz = wx * sinY + wz * cosY
            val ry = wy * cosP - rz * sinP
            val depth = wy * sinP + rz * cosP
            return Triple(centerX + rx * scale, centerY - ry * scale, depth)
        }

        fun projectInto(wx: Float, wy: Float, wz: Float, idx: Int) {
            val rx = wx * cosY - wz * sinY
            val rz = wx * sinY + wz * cosY
            val ry = wy * cosP - rz * sinP
            cornerX[idx] = centerX + rx * scale
            cornerY[idx] = centerY - ry * scale
            cornerD[idx] = wy * sinP + rz * cosP
        }

        if (showFloorGrid) {
            val floorCells = ArrayList<ProjectedFloorCell>(gridSize * gridSize)
            val lineColor = if (isolatedSliceY != null) {
                Color(0xFFF59E0B).copy(alpha = 0.34f)
            } else {
                Color(0xFF38BDF8).copy(alpha = 0.22f)
            }
            for (i in 0..gridSize) {
                val pStart = projectPoint(i - half, activeGridY, -half)
                val pEnd = projectPoint(i - half, activeGridY, gridSize - half)
                drawLine(lineColor, Offset(pStart.first, pStart.second), Offset(pEnd.first, pEnd.second), 1f)

                val qStart = projectPoint(-half, activeGridY, i - half)
                val qEnd = projectPoint(gridSize - half, activeGridY, i - half)
                drawLine(lineColor, Offset(qStart.first, qStart.second), Offset(qEnd.first, qEnd.second), 1f)
            }
            for (gx in 0 until gridSize) {
                for (gz in 0 until gridSize) {
                    projectInto(gx - half, activeGridY, gz - half, 0)
                    projectInto(gx + 1f - half, activeGridY, gz - half, 1)
                    projectInto(gx + 1f - half, activeGridY, gz + 1f - half, 2)
                    projectInto(gx - half, activeGridY, gz + 1f - half, 3)
                    floorCells.add(
                        ProjectedFloorCell(
                            x = gx,
                            z = gz,
                            p0 = Offset(cornerX[0], cornerY[0]),
                            p1 = Offset(cornerX[1], cornerY[1]),
                            p2 = Offset(cornerX[2], cornerY[2]),
                            p3 = Offset(cornerX[3], cornerY[3])
                        )
                    )
                }
            }
            hitCache.floorCells = floorCells
        } else {
            hitCache.floorCells = emptyList()
        }

        if (symmetryX) {
            val s0 = projectPoint(0f, activeGridY, -half)
            val s1 = projectPoint(0f, activeGridY, gridSize - half)
            drawLine(Color(0xFF38BDF8).copy(alpha = 0.85f), Offset(s0.first, s0.second), Offset(s1.first, s1.second), 3f)
        }
        if (symmetryZ) {
            val z0 = projectPoint(-half, activeGridY, 0f)
            val z1 = projectPoint(gridSize - half, activeGridY, 0f)
            drawLine(Color(0xFFC084FC).copy(alpha = 0.85f), Offset(z0.first, z0.second), Offset(z1.first, z1.second), 3f)
        }

        val visibleGhosts = if (isolatedSliceY != null) {
            ghostVoxels.filter { it.y == isolatedSliceY }
        } else {
            ghostVoxels
        }
        if (visibleGhosts.isNotEmpty() && !depthPreview) {
            val ghostFill = Color(0xFF38BDF8).copy(alpha = 0.14f)
            for (gv in visibleGhosts) {
                val bx = gv.x - half
                val by = gv.y.toFloat() + baseFloorY
                val bz = gv.z - half
                projectInto(bx, by + 1f, bz, 0)
                projectInto(bx + 1f, by + 1f, bz, 1)
                projectInto(bx + 1f, by + 1f, bz + 1f, 2)
                projectInto(bx, by + 1f, bz + 1f, 3)
                reusablePath.reset()
                reusablePath.moveTo(cornerX[0], cornerY[0])
                reusablePath.lineTo(cornerX[1], cornerY[1])
                reusablePath.lineTo(cornerX[2], cornerY[2])
                reusablePath.lineTo(cornerX[3], cornerY[3])
                reusablePath.close()
                drawPath(path = reusablePath, color = ghostFill)
            }
        }

        // Subtle alignment footprint of layer directly below isolated slice
        if (isolatedSliceY != null && isolatedSliceY > 0 && !depthPreview) {
            val underLayer = voxels.filter { it.y == isolatedSliceY - 1 }
            if (underLayer.isNotEmpty()) {
                val underFill = Color(0xFF94A3B8).copy(alpha = 0.18f)
                for (uv in underLayer) {
                    val bx = uv.x - half
                    val by = uv.y.toFloat() + baseFloorY + 1f
                    val bz = uv.z - half
                    projectInto(bx, by, bz, 0)
                    projectInto(bx + 1f, by, bz, 1)
                    projectInto(bx + 1f, by, bz + 1f, 2)
                    projectInto(bx, by, bz + 1f, 3)
                    reusablePath.reset()
                    reusablePath.moveTo(cornerX[0], cornerY[0])
                    reusablePath.lineTo(cornerX[1], cornerY[1])
                    reusablePath.lineTo(cornerX[2], cornerY[2])
                    reusablePath.lineTo(cornerX[3], cornerY[3])
                    reusablePath.close()
                    drawPath(path = reusablePath, color = underFill)
                }
            }
        }

        val activeVoxels = if (isolatedSliceY != null) {
            voxels.filter { it.y == isolatedSliceY }
        } else {
            voxels
        }

        if (activeVoxels.isEmpty()) {
            hitCache.faces = emptyList()
            return@Canvas
        }

        val facesToDraw = ArrayList<ProjectedVoxelFace>(activeVoxels.size * 3)
        var minDepth = Float.MAX_VALUE
        var maxDepth = -Float.MAX_VALUE

        for (v in activeVoxels) {
            val bx = v.x - half
            val by = v.y.toFloat() + baseFloorY
            val bz = v.z - half

            projectInto(bx, by, bz, 0)
            projectInto(bx + 1f, by, bz, 1)
            projectInto(bx + 1f, by + 1f, bz, 2)
            projectInto(bx, by + 1f, bz, 3)
            projectInto(bx, by, bz + 1f, 4)
            projectInto(bx + 1f, by, bz + 1f, 5)
            projectInto(bx + 1f, by + 1f, bz + 1f, 6)
            projectInto(bx, by + 1f, bz + 1f, 7)

            val mat = voxelMaterials.materialFor(v.colorArgb)
            val rawBaseColor = Color(v.colorArgb)
            val noiseDelta = if (mat.noise > 0.02f) {
                val voxelHash = (v.x * 73856093) xor (v.y * 19349663) xor (v.z * 83492791)
                (((voxelHash and 3) - 1.5f) / 1.5f) * mat.noise * 0.14f
            } else {
                0f
            }
            val baseColor = Color(
                red = (rawBaseColor.red + noiseDelta).coerceIn(0f, 1f),
                green = (rawBaseColor.green + noiseDelta).coerceIn(0f, 1f),
                blue = (rawBaseColor.blue + noiseDelta).coerceIn(0f, 1f),
                alpha = rawBaseColor.alpha
            )
            val noisyRoughness = (mat.roughness - noiseDelta * 0.35f).coerceIn(0.04f, 1f)

            for (fIdx in 0 until 6) {
                val n = faceNormals[fIdx]
                val nxF = n[0].toFloat()
                val nyF = n[1].toFloat()
                val nzF = n[2].toFloat()

                val rnx = nxF * cosY - nzF * sinY
                val rnz = nxF * sinY + nzF * cosY
                val rny = nyF * cosP - rnz * sinP
                val viewNz = nyF * sinP + rnz * cosP
                if (viewNz <= 0f) continue

                val vIdx = faceVerts[fIdx]
                val i0 = vIdx[0]
                val i1 = vIdx[1]
                val i2 = vIdx[2]
                val i3 = vIdx[3]
                val avgDepth = (cornerD[i0] + cornerD[i1] + cornerD[i2] + cornerD[i3]) * 0.25f
                if (avgDepth < minDepth) minDepth = avgDepth
                if (avgDepth > maxDepth) maxDepth = avgDepth

                val shaded = if (depthPreview) {
                    Color.Gray
                } else {
                    shadePbrFace(
                        baseColor = baseColor,
                        metallic = mat.metallic,
                        roughness = noisyRoughness,
                        emissive = mat.emissive,
                        nx = rnx,
                        ny = rny,
                        nz = viewNz,
                        viewDir = viewDir,
                        keyLight = keyLightDir,
                        rimLight = rimLightDir
                    )
                }

                facesToDraw.add(
                    ProjectedVoxelFace(
                        block = v,
                        nx = n[0],
                        ny = n[1],
                        nz = n[2],
                        depth = avgDepth,
                        p0 = Offset(cornerX[i0], cornerY[i0]),
                        p1 = Offset(cornerX[i1], cornerY[i1]),
                        p2 = Offset(cornerX[i2], cornerY[i2]),
                        p3 = Offset(cornerX[i3], cornerY[i3]),
                        fillColor = shaded
                    )
                )
            }
        }

        facesToDraw.sortBy { it.depth }
        hitCache.faces = facesToDraw

        val span = max(0.01f, maxDepth - minDepth)

        val drawCubeEdges = !depthPreview && size.minDimension >= 140f && activeVoxels.size <= 1600
        for (face in facesToDraw) {
            val fill = if (depthPreview) {
                val t = ((maxDepth - face.depth) / span).coerceIn(0f, 1f)
                val shade = (0.08f + (1f - t).pow(1.15f) * 0.86f).coerceIn(0.08f, 0.96f)
                Color(shade, shade, shade, 1f)
            } else {
                face.fillColor
            }
            reusablePath.reset()
            reusablePath.moveTo(face.p0.x, face.p0.y)
            reusablePath.lineTo(face.p1.x, face.p1.y)
            reusablePath.lineTo(face.p2.x, face.p2.y)
            reusablePath.lineTo(face.p3.x, face.p3.y)
            reusablePath.close()
            drawPath(path = reusablePath, color = fill)
            if (drawCubeEdges) {
                val lum = fill.red * 0.299f + fill.green * 0.587f + fill.blue * 0.114f
                val edgeColor = if (lum < 0.22f) {
                    Color.White.copy(alpha = 0.11f)
                } else {
                    Color.Black.copy(alpha = 0.16f)
                }
                drawPath(path = reusablePath, color = edgeColor, style = edgeStroke)
            }
        }

        pendingBoxAnchor?.let { anchor ->
            val ax = anchor.first - half
            val ay = anchor.second.toFloat() + baseFloorY
            val az = anchor.third - half
            projectInto(ax, ay, az, 0)
            projectInto(ax + 1f, ay, az, 1)
            projectInto(ax + 1f, ay + 1f, az, 2)
            projectInto(ax, ay + 1f, az, 3)
            projectInto(ax, ay, az + 1f, 4)
            projectInto(ax + 1f, ay, az + 1f, 5)
            projectInto(ax + 1f, ay + 1f, az + 1f, 6)
            projectInto(ax, ay + 1f, az + 1f, 7)
            val edges = arrayOf(
                0 to 1, 1 to 2, 2 to 3, 3 to 0,
                4 to 5, 5 to 6, 6 to 7, 7 to 4,
                0 to 4, 1 to 5, 2 to 6, 3 to 7
            )
            for ((i0, i1) in edges) {
                drawLine(
                    color = Color(0xFFF59E0B),
                    start = Offset(cornerX[i0], cornerY[i0]),
                    end = Offset(cornerX[i1], cornerY[i1]),
                    strokeWidth = 3f
                )
            }
        }

        val hoverHighlightColor = if (hoverEraser) Color(0xFFF87171) else Color(0xFF38BDF8)
        hoveredVoxel?.let { target ->
            val hx = target.first - half
            val hy = target.second.toFloat() + baseFloorY
            val hz = target.third - half
            projectInto(hx, hy, hz, 0)
            projectInto(hx + 1f, hy, hz, 1)
            projectInto(hx + 1f, hy + 1f, hz, 2)
            projectInto(hx, hy + 1f, hz, 3)
            projectInto(hx, hy, hz + 1f, 4)
            projectInto(hx + 1f, hy, hz + 1f, 5)
            projectInto(hx + 1f, hy + 1f, hz + 1f, 6)
            projectInto(hx, hy + 1f, hz + 1f, 7)
            val edges = arrayOf(
                0 to 1, 1 to 2, 2 to 3, 3 to 0,
                4 to 5, 5 to 6, 6 to 7, 7 to 4,
                0 to 4, 1 to 5, 2 to 6, 3 to 7
            )
            for ((i0, i1) in edges) {
                drawLine(
                    color = hoverHighlightColor,
                    start = Offset(cornerX[i0], cornerY[i0]),
                    end = Offset(cornerX[i1], cornerY[i1]),
                    strokeWidth = 2.6f
                )
            }
        } ?: hoveredFloorCell?.let { (gx, gz) ->
            projectInto(gx - half, activeGridY, gz - half, 0)
            projectInto(gx + 1f - half, activeGridY, gz - half, 1)
            projectInto(gx + 1f - half, activeGridY, gz + 1f - half, 2)
            projectInto(gx - half, activeGridY, gz + 1f - half, 3)
            reusablePath.reset()
            reusablePath.moveTo(cornerX[0], cornerY[0])
            reusablePath.lineTo(cornerX[1], cornerY[1])
            reusablePath.lineTo(cornerX[2], cornerY[2])
            reusablePath.lineTo(cornerX[3], cornerY[3])
            reusablePath.close()
            drawPath(path = reusablePath, color = hoverHighlightColor.copy(alpha = 0.25f))
            drawPath(path = reusablePath, color = hoverHighlightColor, style = Stroke(width = 2.5f))
        }
    }
}

private fun normalize3(x: Float, y: Float, z: Float): FloatArray {
    val len = kotlin.math.sqrt(x * x + y * y + z * z).coerceAtLeast(1e-5f)
    return floatArrayOf(x / len, y / len, z / len)
}

private fun shadePbrFace(
    baseColor: Color,
    metallic: Float,
    roughness: Float,
    emissive: Float = 0f,
    nx: Float,
    ny: Float,
    nz: Float,
    viewDir: FloatArray,
    keyLight: FloatArray,
    rimLight: FloatArray
): Color {
    val ndotl = max(0f, nx * keyLight[0] + ny * keyLight[1] + nz * keyLight[2])
    val ndotRim = max(0f, nx * rimLight[0] + ny * rimLight[1] + nz * rimLight[2])

    val halfVec = normalize3(
        keyLight[0] + viewDir[0],
        keyLight[1] + viewDir[1],
        keyLight[2] + viewDir[2]
    )
    val ndoth = max(0f, nx * halfVec[0] + ny * halfVec[1] + nz * halfVec[2])
    val shininess = 4f + (1f - roughness) * 88f
    val specLobe = ndoth.pow(shininess) * (1.15f - roughness * 0.82f)

    val diffuseEnergy = (1f - metallic * 0.48f) * (0.40f + 0.68f * ndotl)
    val diffuseColor = Color(
        red = (baseColor.red * diffuseEnergy).coerceIn(0f, 1f),
        green = (baseColor.green * diffuseEnergy).coerceIn(0f, 1f),
        blue = (baseColor.blue * diffuseEnergy).coerceIn(0f, 1f)
    )
    val specTint = lerp(Color.White, baseColor, metallic)
    val rimColor = Color(0xFF38BDF8)
    val emissiveBoost = emissive.coerceIn(0f, 1f) * 0.85f

    val outR = (diffuseColor.red + specTint.red * specLobe * (0.35f + metallic * 0.70f) + rimColor.red * ndotRim * 0.22f + baseColor.red * emissiveBoost).coerceIn(0f, 1f)
    val outG = (diffuseColor.green + specTint.green * specLobe * (0.35f + metallic * 0.70f) + rimColor.green * ndotRim * 0.22f + baseColor.green * emissiveBoost).coerceIn(0f, 1f)
    val outB = (diffuseColor.blue + specTint.blue * specLobe * (0.35f + metallic * 0.70f) + rimColor.blue * ndotRim * 0.22f + baseColor.blue * emissiveBoost).coerceIn(0f, 1f)
    return Color(outR, outG, outB, 1f)
}
