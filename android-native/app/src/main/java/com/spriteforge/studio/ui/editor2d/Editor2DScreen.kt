package com.spriteforge.studio.ui.editor2d

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.BorderOuter
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Redo
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.File
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.CameraAlt
import com.spriteforge.studio.data.local.CanvasBackgroundStyle
import com.spriteforge.studio.data.local.StylusButtonAction
import com.spriteforge.studio.domain.model.BayerPattern
import com.spriteforge.studio.domain.model.BuiltInPalettes
import com.spriteforge.studio.domain.model.BuiltInSkinSwap
import com.spriteforge.studio.domain.model.CanvasAnchor
import com.spriteforge.studio.domain.model.CanvasTool
import com.spriteforge.studio.domain.model.EngineExportFormat
import com.spriteforge.studio.domain.model.EngineExportProfile
import com.spriteforge.studio.domain.model.FrameBoxKind
import com.spriteforge.studio.domain.model.FrameJuiceEvent
import com.spriteforge.studio.domain.model.HueShiftRampGenerator
import com.spriteforge.studio.domain.model.LayerBlendMode
import com.spriteforge.studio.domain.model.PaletteTools
import com.spriteforge.studio.domain.model.ShadeDirection
import com.spriteforge.studio.domain.model.SpriteExportScale
import com.spriteforge.studio.domain.model.SymmetryAxis
import com.spriteforge.studio.engine.audio.ChiptuneSfxPreset
import com.spriteforge.studio.engine.canvas2d.AutoShadeEngine
import com.spriteforge.studio.engine.canvas2d.AutoShadeLightAngle
import com.spriteforge.studio.engine.canvas2d.FactionColorGene
import com.spriteforge.studio.engine.canvas2d.GearHeadPreset
import com.spriteforge.studio.engine.canvas2d.GearWeaponPreset
import com.spriteforge.studio.engine.canvas2d.PhotoPixelMode
import com.spriteforge.studio.engine.canvas2d.PhotoToPixelConfig
import com.spriteforge.studio.engine.canvas2d.PixelRasterizer
import com.spriteforge.studio.engine.canvas2d.ProceduralMotionPreset
import com.spriteforge.studio.engine.canvas2d.ProceduralVfxPreset
import com.spriteforge.studio.engine.canvas2d.ShatterStyle
import com.spriteforge.studio.engine.canvas2d.SmearDirection
import com.spriteforge.studio.engine.model3d.DepthSculptProfile
import com.spriteforge.studio.engine.model3d.OfflinePromptForgeEngine
import com.spriteforge.studio.ui.components.HueSlidingBar
import com.spriteforge.studio.ui.components.StudioColorSlidingPanel
import com.spriteforge.studio.ui.components.ToneSlidingBar
import com.spriteforge.studio.ui.components.VisionSwitchConfigPanel
import com.spriteforge.studio.ui.navigation.StudioHeaderAction
import com.spriteforge.studio.ui.navigation.StudioModeBar
import com.spriteforge.studio.ui.navigation.StudioRoutes
import com.spriteforge.studio.ui.navigation.StudioToastBanner
import com.spriteforge.studio.ui.navigation.StudioTopHeader
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun Editor2DScreen(
    onSwitchMode: (String) -> Unit,
    vm: Editor2DViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val uiScope = rememberCoroutineScope()

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showPaletteDrawer by remember { mutableStateOf(false) }
    var spectrumColorBarMode by remember { mutableStateOf(false) }
    var timelineExpanded by remember { mutableStateOf(false) }
    var toolsGridExpanded by remember { mutableStateOf(false) }
    var toolSettingsTarget by remember { mutableStateOf<CanvasTool?>(null) }
    var symSettingsOpen by remember { mutableStateOf(false) }
    var showLayersSheet by remember { mutableStateOf(false) }
    var showOnionSkinSheet by remember { mutableStateOf(false) }
    var showProjectsSheet by remember { mutableStateOf(false) }
    var showPreferencesSheet by remember { mutableStateOf(false) }
    var showReferenceSheet by remember { mutableStateOf(false) }
    var showResizeSheet by remember { mutableStateOf(false) }
    var showClearWorkConfirm by remember { mutableStateOf(false) }
    var showSheetInspector by remember { mutableStateOf(false) }
    var showPaletteToolsSheet by remember { mutableStateOf(false) }
    var showCleanupFxSheet by remember { mutableStateOf(false) }
    var showProceduralGenSheet by remember { mutableStateOf(false) }
    var showRigBoundsSheet by remember { mutableStateOf(false) }
    var showCustomRotDialog by remember { mutableStateOf(false) }
    var showTilePreviewDialog by remember { mutableStateOf(false) }
    var showGesturesDialog by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showFrameTagDialog by remember { mutableStateOf(false) }
    var renameLayerTarget by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var exportLayerTargetIndex by remember { mutableIntStateOf(0) }
    var exportIncludeNormalMap by remember { mutableStateOf(true) }
    var exportIncludeSkinVariants by remember { mutableStateOf(false) }
    var exportGifTagId by remember { mutableStateOf<String?>(null) }
    var showDepthSculptDialog by remember { mutableStateOf(false) }
    var sculptProfile by remember { mutableStateOf(DepthSculptProfile.HERO_ROUNDED) }
    var sculptDepth by remember { mutableIntStateOf(6) }
    var sculptSymmetricZ by remember { mutableStateOf(true) }
    var showFingerPuppetDialog by remember { mutableStateOf(false) }
    var puppetAppendMode by remember { mutableStateOf(true) }
    var showPhotoPixelDialog by remember { mutableStateOf(false) }
    var selectedPhotoConfig by remember { mutableStateOf(PhotoToPixelConfig()) }
    var photoReplaceLayer by remember { mutableStateOf(true) }
    var photoTargetSize by remember { mutableStateOf<Int?>(64) }
    var showPromptForge2DDialog by remember { mutableStateOf(false) }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            vm.exportProjectBundle(
                destUri = uri,
                includeNormalMap = exportIncludeNormalMap,
                includeSkinVariants = exportIncludeSkinVariants
            )
        }
    }

    val exportGifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/gif")
    ) { uri ->
        if (uri != null) vm.exportAnimatedGif(uri, tagId = exportGifTagId)
    }

    val exportStripLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) vm.exportSpriteStripPng(uri)
    }

    val exportLayerPngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) vm.exportLayerWithDither(exportLayerTargetIndex, uri)
    }

    val importProjectLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importProjectFromUri(uri)
    }

    val importPaletteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importPaletteFromUri(uri)
    }

    val importReferenceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.loadReferenceImage(uri)
    }

    val importSpriteSheetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.loadSpriteSheetForSlicing(uri)
    }

    val photoToPixelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            vm.convertPhotoUriToPixelLayer(
                uri = uri,
                config = selectedPhotoConfig,
                replaceLayer = photoReplaceLayer,
                targetSize = photoTargetSize
            )
        }
    }

    var pendingCameraUriStr by rememberSaveable { mutableStateOf<String?>(null) }
    val takeCameraSnapLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uriStr = pendingCameraUriStr
        pendingCameraUriStr = null
        val capturedUri = uriStr?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (success && capturedUri != null) {
            vm.convertPhotoUriToPixelLayer(
                uri = capturedUri,
                config = selectedPhotoConfig,
                replaceLayer = photoReplaceLayer,
                targetSize = photoTargetSize
            )
        } else if (!success) {
            uiScope.launch { snackbarHostState.showSnackbar("Camera capture cancelled") }
        } else {
            uiScope.launch { snackbarHostState.showSnackbar("Camera image unavailable — please try again") }
        }
    }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner ?: return@LaunchedEffect
        withTimeoutOrNull(3200L) {
            snackbarHostState.showSnackbar(msg)
        }
        snackbarHostState.currentSnackbarData?.dismiss()
        vm.clearStatusBanner()
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                StudioToastBanner(data)
            }
        },
        topBar = {
            Column {
                StudioTopHeader(
                    title = state.project.name,
                    subtitle = "${state.project.width}×${state.project.height} · ${state.symmetry.name} · ${state.brushSize}px",
                    onTitleClick = {
                        vm.refreshSavedProjects()
                        showProjectsSheet = true
                    },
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
                            icon = Icons.Default.AddAPhoto,
                            contentDescription = "Photo / Camera to Pixel",
                            tint = Color(0xFF34D399),
                            onClick = { showPhotoPixelDialog = true }
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.AutoAwesome,
                            contentDescription = "Motion & FX Lab (Puppet, Shatter, Gear)",
                            highlighted = true,
                            tint = Color(0xFF38BDF8),
                            onClick = { showProceduralGenSheet = true }
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.Layers,
                            contentDescription = "Layers",
                            onClick = { showLayersSheet = true }
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.MoreVert,
                            contentDescription = "Studio Menu",
                            onClick = { showOverflowMenu = true }
                        )
                    }
                )
                StudioModeBar(
                    activeRoute = StudioRoutes.EDITOR_2D,
                    onSelectMode = onSwitchMode
                )
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF090F1D))
                    .navigationBarsPadding()
            ) {
                Surface(color = Color(0xFF0B1220)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = Color(0xFF1E293B), thickness = 1.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(Color(0xFF1E293B))
                                        .clickable { showColorPicker = true }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Color(state.activeColor))
                                            .border(1.5.dp, Color.White, CircleShape)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ColorLens,
                                        contentDescription = "Open HSV Color Picker",
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }

                                if (spectrumColorBarMode) {
                                    HueSlidingBar(
                                        colorArgb = state.activeColor,
                                        onColorChange = vm::selectColor,
                                        barHeight = 16.dp,
                                        modifier = Modifier.weight(0.58f)
                                    )
                                    ToneSlidingBar(
                                        colorArgb = state.activeColor,
                                        onColorChange = vm::selectColor,
                                        barHeight = 16.dp,
                                        modifier = Modifier.weight(0.42f)
                                    )
                                } else {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        reverseLayout = state.preferences.leftHandedLayout,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        items(state.project.palette) { colorInt ->
                                            val isSelected = colorInt == state.activeColor
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(colorInt))
                                                    .border(
                                                        width = if (isSelected) 2.5.dp else 1.dp,
                                                        color = if (isSelected) Color.White else Color(0xFF334155),
                                                        shape = CircleShape
                                                    )
                                                    .clickable { vm.selectColor(colorInt) }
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
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(Color(0xFF1E293B))
                                        .border(1.dp, Color(0xFF334155), RoundedCornerShape(7.dp))
                                        .clickable { spectrumColorBarMode = !spectrumColorBarMode }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )

                                when {
                                    state.activeTool == CanvasTool.PENCIL || state.activeTool == CanvasTool.ERASER -> {
                                        Text(
                                            text = if (state.pixelPerfectEnabled) "Px-Perf" else "Free",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (state.pixelPerfectEnabled) Color(0xFF38BDF8) else Color(0xFF94A3B8),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(
                                                    if (state.pixelPerfectEnabled) Color(0xFF0EA5E9).copy(alpha = 0.22f)
                                                    else Color(0xFF1E293B)
                                                )
                                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(7.dp))
                                                .clickable(onClick = vm::togglePixelPerfect)
                                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                        )
                                    }
                                    state.activeTool == CanvasTool.SHADE -> {
                                        Text(
                                            text = if (state.shadeDirection == ShadeDirection.LIGHTEN) "Light+" else "Dark-",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (state.shadeDirection == ShadeDirection.LIGHTEN) Color(0xFFFCD34D) else Color(0xFFA5B4FC),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(Color(0xFF1E293B))
                                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(7.dp))
                                                .clickable(onClick = vm::toggleShadeDirection)
                                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                        )
                                    }
                                    state.activeTool == CanvasTool.RECT || state.activeTool == CanvasTool.CIRCLE -> {
                                        Text(
                                            text = if (state.shapeFilled) "Solid" else "Line",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (state.shapeFilled) Color(0xFF38BDF8) else Color(0xFFCBD5E1),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(
                                                    if (state.shapeFilled) Color(0xFF0EA5E9).copy(alpha = 0.22f)
                                                    else Color(0xFF1E293B)
                                                )
                                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(7.dp))
                                                .clickable(onClick = vm::toggleShapeFilled)
                                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "${state.brushSize}px",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF38BDF8),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(Color(0xFF1E293B))
                                        .border(1.dp, Color(0xFF334155), RoundedCornerShape(7.dp))
                                        .clickable(onClick = vm::cycleBrushSize)
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(Color(0x22EF4444))
                                        .border(1.dp, Color(0x66EF4444), RoundedCornerShape(7.dp))
                                        .clickable { showClearWorkConfirm = true }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteSweep,
                                        contentDescription = "Clear All Work",
                                        tint = Color(0xFFF87171),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(Color(0x22EF4444))
                                        .border(1.dp, Color(0x66EF4444), RoundedCornerShape(7.dp))
                                        .clickable { showClearWorkConfirm = true }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteSweep,
                                        contentDescription = "Clear All Work",
                                        tint = Color(0xFFF87171),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { showPaletteDrawer = !showPaletteDrawer },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showPaletteDrawer) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                        contentDescription = "Toggle Palette Presets",
                                        tint = Color(0xFFCBD5E1),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = showPaletteDrawer,
                                enter = expandVertically(),
                                exit = shrinkVertically()
                            ) {
                                val activeRamp = remember(state.activeColor) {
                                    HueShiftRampGenerator.generateHueShiftedRamp(state.activeColor)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Ramp:",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF94A3B8)
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            activeRamp.forEach { rampColor ->
                                                val isPicked = rampColor == state.activeColor
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(rampColor))
                                                        .border(
                                                            width = if (isPicked) 2.dp else 1.dp,
                                                            color = if (isPicked) Color.White else Color(0xFF334155),
                                                            shape = CircleShape
                                                        )
                                                        .clickable { vm.selectColor(rampColor) }
                                                )
                                            }
                                        }
                                        TextButton(
                                            onClick = { vm.addRampToPalette(activeRamp) }
                                        ) {
                                            Text("+ Ramp", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        FilterChip(
                                            selected = false,
                                            onClick = { showCleanupFxSheet = true },
                                            leadingIcon = {
                                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp))
                                            },
                                            label = { Text("Cleanup FX", fontSize = 11.sp) }
                                        )
                                        FilterChip(
                                            selected = false,
                                            onClick = { showPaletteToolsSheet = true },
                                            leadingIcon = {
                                                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(14.dp))
                                            },
                                            label = { Text("Replace / Sort", fontSize = 11.sp) }
                                        )
                                        FilterChip(
                                            selected = false,
                                            onClick = { showColorPicker = true },
                                            leadingIcon = {
                                                Icon(Icons.Default.ColorLens, contentDescription = null, modifier = Modifier.size(14.dp))
                                            },
                                            label = { Text("HSV / Hex", fontSize = 11.sp) }
                                        )
                                        BuiltInPalettes.ALL.forEach { preset ->
                                            FilterChip(
                                                selected = state.project.palette == preset.colors,
                                                onClick = { vm.applyBuiltInPalette(preset) },
                                                label = { Text(preset.name, fontSize = 11.sp) }
                                            )
                                        }
                                        FilterChip(
                                            selected = false,
                                            onClick = { importPaletteLauncher.launch(arrayOf("*/*")) },
                                            leadingIcon = {
                                                Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(14.dp))
                                            },
                                            label = { Text(".hex / .gpl", fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = state.activeTool == CanvasTool.STAMP,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Surface(color = Color(0xFF0F172A)) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Stamp:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF38BDF8),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            BuiltInPixelStamp.entries.forEach { preset ->
                                FilterChip(
                                    selected = state.activeStampLabel == preset.label,
                                    onClick = { vm.selectBuiltInStamp(preset) },
                                    label = { Text(preset.label, fontSize = 11.sp) }
                                )
                            }
                            if (state.hasCustomStamp) {
                                FilterChip(
                                    selected = state.activeStampLabel.startsWith("Custom"),
                                    onClick = vm::activateCustomStamp,
                                    label = { Text(state.activeStampLabel, fontSize = 11.sp) }
                                )
                            }
                            SelectionActionChip(Icons.Default.Category, "From Canvas", true, vm::saveSelectionAsStamp)
                            SelectionActionChip(Icons.Default.Flip, "Flip H", true, vm::flipStampHorizontal)
                        }
                    }
                }

                AnimatedVisibility(
                    visible = state.selectionRect != null || state.hasClipboard || state.activeTool == CanvasTool.SELECT,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Surface(color = Color(0xFF0F172A)) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            state.selectionRect?.let { sel ->
                                Text(
                                    text = "${sel.width}×${sel.height}",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF38BDF8),
                                    modifier = Modifier
                                        .align(Alignment.CenterVertically)
                                        .padding(horizontal = 4.dp)
                                )
                            }
                            if (state.isFloatingSelection) {
                                SelectionActionChip(Icons.Default.Check, "Commit", true, vm::commitFloatingSelection)
                            }
                            SelectionActionChip(Icons.Default.ContentCopy, "Copy", true, vm::copySelection)
                            SelectionActionChip(Icons.Default.ContentCut, "Cut", true, vm::cutSelection)
                            SelectionActionChip(Icons.Default.ContentPaste, "Paste", state.hasClipboard, vm::pasteClipboard)
                            SelectionActionChip(Icons.Default.Category, "Stamp", true, vm::saveSelectionAsStamp)
                            SelectionActionChip(Icons.Default.BorderOuter, "Outline", true) {
                                vm.applyPixelOutline(useActiveColor = false)
                            }
                            SelectionActionChip(Icons.Default.Palette, "Snap Pal", true, vm::remapLayerToPalette)
                            SelectionActionChip(Icons.Default.Flip, "Flip H", true, vm::flipSelectionHorizontal)
                            SelectionActionChip(Icons.Default.Flip, "Flip V", true, vm::flipSelectionVertical)
                            SelectionActionChip(Icons.Default.RotateRight, "90°", true, vm::rotateSelection90Cw)
                            SelectionActionChip(Icons.Default.RotateRight, "-45°", true) {
                                vm.rotateSelectionRotSprite(-45f)
                            }
                            SelectionActionChip(Icons.Default.RotateRight, "-15°", true) {
                                vm.rotateSelectionRotSprite(-15f)
                            }
                            SelectionActionChip(Icons.Default.RotateRight, "+15°", true) {
                                vm.rotateSelectionRotSprite(15f)
                            }
                            SelectionActionChip(Icons.Default.RotateRight, "+45°", true) {
                                vm.rotateSelectionRotSprite(45f)
                            }
                            SelectionActionChip(Icons.Default.RotateRight, "Angle…", true) {
                                showCustomRotDialog = true
                            }
                            if (state.selectionRect != null) {
                                SelectionActionChip(Icons.Default.Close, "Clear", true, vm::clearSelection)
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = toolsGridExpanded,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Surface(color = Color(0xFF0B1220)) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(color = Color(0xFF1E293B), thickness = 1.dp)
                            FlowRow(
                                maxItemsInEachRow = 4,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                val pickTool: (CanvasTool) -> Unit = { tool ->
                                    vm.selectTool(tool)
                                    toolsGridExpanded = false
                                }
                                val openToolSettings: (CanvasTool) -> Unit = { tool ->
                                    vm.selectTool(tool)
                                    toolsGridExpanded = false
                                    toolSettingsTarget = tool
                                }
                                ToolButton(Icons.Default.Brush, "Draw", state.activeTool == CanvasTool.PENCIL, Modifier.weight(1f), onLongClick = { openToolSettings(CanvasTool.PENCIL) }) {
                                    pickTool(CanvasTool.PENCIL)
                                }
                                ToolButton(Icons.Default.Gradient, "Dither", state.activeTool == CanvasTool.DITHER, Modifier.weight(1f), onLongClick = { openToolSettings(CanvasTool.DITHER) }) {
                                    pickTool(CanvasTool.DITHER)
                                }
                                ToolButton(Icons.Default.Exposure, "Shade", state.activeTool == CanvasTool.SHADE, Modifier.weight(1f), onLongClick = { openToolSettings(CanvasTool.SHADE) }) {
                                    pickTool(CanvasTool.SHADE)
                                }
                                ToolButton(Icons.Default.Category, "Stamp", state.activeTool == CanvasTool.STAMP, Modifier.weight(1f), onLongClick = { openToolSettings(CanvasTool.STAMP) }) {
                                    pickTool(CanvasTool.STAMP)
                                }
                                ToolButton(Icons.Default.AutoFixHigh, "Erase", state.activeTool == CanvasTool.ERASER, Modifier.weight(1f), onLongClick = { openToolSettings(CanvasTool.ERASER) }) {
                                    pickTool(CanvasTool.ERASER)
                                }
                                ToolButton(Icons.Default.ShowChart, "Line", state.activeTool == CanvasTool.LINE, Modifier.weight(1f), onLongClick = { openToolSettings(CanvasTool.LINE) }) {
                                    pickTool(CanvasTool.LINE)
                                }
                                ToolButton(Icons.Default.CropSquare, "Rect", state.activeTool == CanvasTool.RECT, Modifier.weight(1f), onLongClick = { openToolSettings(CanvasTool.RECT) }) {
                                    pickTool(CanvasTool.RECT)
                                }
                                ToolButton(Icons.Default.RadioButtonUnchecked, "Circle", state.activeTool == CanvasTool.CIRCLE, Modifier.weight(1f), onLongClick = { openToolSettings(CanvasTool.CIRCLE) }) {
                                    pickTool(CanvasTool.CIRCLE)
                                }
                                ToolButton(Icons.Default.FormatColorFill, "Fill", state.activeTool == CanvasTool.BUCKET, Modifier.weight(1f), onLongClick = { openToolSettings(CanvasTool.BUCKET) }) {
                                    pickTool(CanvasTool.BUCKET)
                                }
                                ToolButton(Icons.Default.Colorize, "Pick", state.activeTool == CanvasTool.EYEDROPPER, Modifier.weight(1f), onLongClick = { openToolSettings(CanvasTool.EYEDROPPER) }) {
                                    pickTool(CanvasTool.EYEDROPPER)
                                }
                                ToolButton(Icons.Default.SelectAll, "Select", state.activeTool == CanvasTool.SELECT, Modifier.weight(1f), onLongClick = { openToolSettings(CanvasTool.SELECT) }) {
                                    pickTool(CanvasTool.SELECT)
                                }
                                ToolButton(Icons.Default.OpenWith, "Move", state.activeTool == CanvasTool.MOVE, Modifier.weight(1f), onLongClick = { openToolSettings(CanvasTool.MOVE) }) {
                                    pickTool(CanvasTool.MOVE)
                                }
                                ToolButton(Icons.Default.Flip, "Sym", state.symmetry.name != "NONE", Modifier.weight(1f), onLongClick = {
                                    toolsGridExpanded = false
                                    symSettingsOpen = true
                                }) {
                                    vm.cycleSymmetry()
                                }
                                ToolButton(Icons.Default.GridView, "Tile", state.tileModeEnabled, Modifier.weight(1f), onLongClick = {
                                    toolsGridExpanded = false
                                    showTilePreviewDialog = true
                                }) {
                                    vm.toggleTileMode()
                                }
                                ToolButton(Icons.Default.Wallpaper, "Trace", state.referenceBitmap != null && state.referenceVisible, Modifier.weight(1f), onLongClick = {
                                    toolsGridExpanded = false
                                    showReferenceSheet = true
                                }) {
                                    toolsGridExpanded = false
                                    showReferenceSheet = true
                                }
                                ToolButton(Icons.Default.FilterBAndW, "Values", state.valueCheckGrayscale, Modifier.weight(1f), onLongClick = {
                                    toolsGridExpanded = false
                                    showCleanupFxSheet = true
                                }) {
                                    vm.toggleValueCheckGrayscale()
                                }
                            }
                            HorizontalDivider(color = Color(0xFF1E293B), thickness = 1.dp)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        toolsGridExpanded = false
                                        vm.clearActiveFrame()
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(32.dp)
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFFFBBF24))
                                    Text(" Clear Layer", fontSize = 10.sp, color = Color(0xFFFBBF24), maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = {
                                        toolsGridExpanded = false
                                        showClearWorkConfirm = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(32.dp)
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFFF87171))
                                    Text(" Clear All", fontSize = 10.sp, color = Color(0xFFF87171), maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = {
                                        toolsGridExpanded = false
                                        showDepthSculptDialog = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(32.dp)
                                ) {
                                    Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFF38BDF8))
                                    Text(" To 3D", fontSize = 10.sp, color = Color(0xFF38BDF8), maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }

                val secondaryMeta: Pair<ImageVector, String>? = when (state.activeTool) {
                    CanvasTool.DITHER -> Icons.Default.Gradient to "Dither"
                    CanvasTool.SHADE -> Icons.Default.Exposure to "Shade"
                    CanvasTool.STAMP -> Icons.Default.Category to "Stamp"
                    CanvasTool.LINE -> Icons.Default.ShowChart to "Line"
                    CanvasTool.RECT -> Icons.Default.CropSquare to "Rect"
                    CanvasTool.CIRCLE -> Icons.Default.RadioButtonUnchecked to "Circle"
                    else -> null
                }

                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = Color(0xFF1E293B), thickness = 1.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.preferences.leftHandedLayout) {
                                ToolButton(
                                    icon = if (toolsGridExpanded) Icons.Default.ExpandMore else (secondaryMeta?.first ?: Icons.Default.GridView),
                                    label = if (toolsGridExpanded) "Hide" else (secondaryMeta?.second ?: "Tools"),
                                    active = toolsGridExpanded || secondaryMeta != null,
                                    modifier = Modifier.weight(1f),
                                    onLongClick = if (secondaryMeta != null) {
                                        { toolSettingsTarget = state.activeTool }
                                    } else null
                                ) { toolsGridExpanded = !toolsGridExpanded }
                                ToolButton(Icons.Default.OpenWith, "Move", state.activeTool == CanvasTool.MOVE, Modifier.weight(1f), onLongClick = {
                                    vm.selectTool(CanvasTool.MOVE)
                                    toolSettingsTarget = CanvasTool.MOVE
                                }) {
                                    vm.selectTool(CanvasTool.MOVE)
                                }
                                ToolButton(Icons.Default.SelectAll, "Select", state.activeTool == CanvasTool.SELECT, Modifier.weight(1f), onLongClick = {
                                    vm.selectTool(CanvasTool.SELECT)
                                    toolSettingsTarget = CanvasTool.SELECT
                                }) {
                                    vm.selectTool(CanvasTool.SELECT)
                                }
                                ToolButton(Icons.Default.Colorize, "Pick", state.activeTool == CanvasTool.EYEDROPPER, Modifier.weight(1f), onLongClick = {
                                    vm.selectTool(CanvasTool.EYEDROPPER)
                                    toolSettingsTarget = CanvasTool.EYEDROPPER
                                }) {
                                    vm.selectTool(CanvasTool.EYEDROPPER)
                                }
                                ToolButton(Icons.Default.FormatColorFill, "Fill", state.activeTool == CanvasTool.BUCKET, Modifier.weight(1f), onLongClick = {
                                    vm.selectTool(CanvasTool.BUCKET)
                                    toolSettingsTarget = CanvasTool.BUCKET
                                }) {
                                    vm.selectTool(CanvasTool.BUCKET)
                                }
                                ToolButton(Icons.Default.AutoFixHigh, "Erase", state.activeTool == CanvasTool.ERASER, Modifier.weight(1f), onLongClick = {
                                    vm.selectTool(CanvasTool.ERASER)
                                    toolSettingsTarget = CanvasTool.ERASER
                                }) {
                                    vm.selectTool(CanvasTool.ERASER)
                                }
                                ToolButton(Icons.Default.Brush, "Draw", state.activeTool == CanvasTool.PENCIL, Modifier.weight(1f), onLongClick = {
                                    vm.selectTool(CanvasTool.PENCIL)
                                    toolSettingsTarget = CanvasTool.PENCIL
                                }) {
                                    vm.selectTool(CanvasTool.PENCIL)
                                }
                            } else {
                                ToolButton(Icons.Default.Brush, "Draw", state.activeTool == CanvasTool.PENCIL, Modifier.weight(1f), onLongClick = {
                                    vm.selectTool(CanvasTool.PENCIL)
                                    toolSettingsTarget = CanvasTool.PENCIL
                                }) {
                                    vm.selectTool(CanvasTool.PENCIL)
                                }
                                ToolButton(Icons.Default.AutoFixHigh, "Erase", state.activeTool == CanvasTool.ERASER, Modifier.weight(1f), onLongClick = {
                                    vm.selectTool(CanvasTool.ERASER)
                                    toolSettingsTarget = CanvasTool.ERASER
                                }) {
                                    vm.selectTool(CanvasTool.ERASER)
                                }
                                ToolButton(Icons.Default.FormatColorFill, "Fill", state.activeTool == CanvasTool.BUCKET, Modifier.weight(1f), onLongClick = {
                                    vm.selectTool(CanvasTool.BUCKET)
                                    toolSettingsTarget = CanvasTool.BUCKET
                                }) {
                                    vm.selectTool(CanvasTool.BUCKET)
                                }
                                ToolButton(Icons.Default.Colorize, "Pick", state.activeTool == CanvasTool.EYEDROPPER, Modifier.weight(1f), onLongClick = {
                                    vm.selectTool(CanvasTool.EYEDROPPER)
                                    toolSettingsTarget = CanvasTool.EYEDROPPER
                                }) {
                                    vm.selectTool(CanvasTool.EYEDROPPER)
                                }
                                ToolButton(Icons.Default.SelectAll, "Select", state.activeTool == CanvasTool.SELECT, Modifier.weight(1f), onLongClick = {
                                    vm.selectTool(CanvasTool.SELECT)
                                    toolSettingsTarget = CanvasTool.SELECT
                                }) {
                                    vm.selectTool(CanvasTool.SELECT)
                                }
                                ToolButton(Icons.Default.OpenWith, "Move", state.activeTool == CanvasTool.MOVE, Modifier.weight(1f), onLongClick = {
                                    vm.selectTool(CanvasTool.MOVE)
                                    toolSettingsTarget = CanvasTool.MOVE
                                }) {
                                    vm.selectTool(CanvasTool.MOVE)
                                }
                                ToolButton(
                                    icon = if (toolsGridExpanded) Icons.Default.ExpandMore else (secondaryMeta?.first ?: Icons.Default.GridView),
                                    label = if (toolsGridExpanded) "Hide" else (secondaryMeta?.second ?: "Tools"),
                                    active = toolsGridExpanded || secondaryMeta != null,
                                    modifier = Modifier.weight(1f),
                                    onLongClick = if (secondaryMeta != null) {
                                        { toolSettingsTarget = state.activeTool }
                                    } else null
                                ) { toolsGridExpanded = !toolsGridExpanded }
                            }
                        }
                    }
                }

                TimelineBar(
                    frames = state.project.frames,
                    frameThumbnails = state.frameThumbnails,
                    frameTags = state.project.frameTags,
                    activeLoopTagId = state.activeLoopTagId,
                    revisionTick = state.revisionTick,
                    currentFrameIndex = state.activeFrameIndex,
                    fps = state.project.fps,
                    loopMode = state.project.loopMode,
                    isPlaying = state.isPlaying,
                    onionSkinEnabled = state.onionSkinEnabled,
                    expanded = timelineExpanded,
                    onToggleExpanded = { timelineExpanded = !timelineExpanded },
                    onCycleLoopMode = vm::cycleLoopMode,
                    onSelectFrame = vm::selectFrame,
                    onAddFrame = vm::addFrame,
                    onDuplicateFrame = { vm.duplicateFrame() },
                    onDeleteFrame = { vm.deleteFrame() },
                    onSelectFrameTag = vm::selectFrameTag,
                    onDeleteFrameTag = vm::deleteFrameTag,
                    onOpenTagDialog = { showFrameTagDialog = true },
                    onOpenTimingInspector = { showSheetInspector = true },
                    onTogglePlay = vm::togglePlay,
                    onToggleOnionSkin = vm::toggleOnionSkin,
                    onOpenOnionSkinSettings = { showOnionSkinSheet = true },
                    onChangeFps = vm::changeFps
                )
            }
        }
    ) { innerPadding ->
        val activeFrame = state.project.frames.getOrNull(state.activeFrameIndex)
        val shakeX = if (state.playbackShakePx > 0) {
            if ((state.activeFrameIndex and 1) == 0) state.playbackShakePx else -state.playbackShakePx
        } else 0
        val shakeY = if (state.playbackShakePx > 0) {
            ((state.activeFrameIndex % 3) - 1) * (state.playbackShakePx / 2 + 1)
        } else 0
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .offset(x = shakeX.dp, y = shakeY.dp)
        ) {
            PixelEditorCanvas(
                compositeBitmap = state.compositeBitmap,
                onionPrevBitmap = state.onionPrevBitmap,
                onionNextBitmap = state.onionNextBitmap,
                onionBackwardGhosts = state.onionBackwardGhosts,
                onionForwardGhosts = state.onionForwardGhosts,
                previewIndices = state.previewIndices,
                previewColorArgb = state.activeColor,
                selectionRect = state.selectionRect,
                floatingSelectionBitmap = state.floatingSelectionBitmap,
                cursorHudLabel = state.cursorHudLabel,
                canvasWidth = state.project.width,
                canvasHeight = state.project.height,
                revisionTick = state.revisionTick,
                resetZoomToken = state.resetZoomToken,
                showGrid = state.showGrid,
                gridOpacity = state.preferences.gridOpacity,
                backgroundStyle = state.preferences.canvasBackground,
                hapticsEnabled = state.preferences.hapticsEnabled,
                twoFingerUndoEnabled = state.preferences.twoFingerUndoEnabled,
                showCoordsHud = state.preferences.showPixelCoordsHud,
                tileModeEnabled = state.tileModeEnabled,
                showCenterGuides = state.showCenterGuides,
                showBoundsOverlay = state.showBoundsOverlay,
                activeFramePivot = activeFrame?.let { f ->
                    if (f.pivotX != null && f.pivotY != null) f.pivotX to f.pivotY else null
                },
                activeFrameBoxes = activeFrame?.boxes ?: emptyList(),
                activeFrameSockets = activeFrame?.sockets ?: emptyList(),
                leftHandedLayout = state.preferences.leftHandedLayout,
                referenceBitmap = state.referenceBitmap,
                referenceOpacity = state.referenceOpacity,
                referenceVisible = state.referenceVisible,
                referenceScale = state.referenceScale,
                referenceOffsetX = state.referenceOffsetX,
                referenceOffsetY = state.referenceOffsetY,
                valueCheckGrayscale = state.valueCheckGrayscale,
                brushSize = state.brushSize,
                stylusHoverCursor = state.preferences.stylusHoverCursor,
                stylusPalmRejection = state.preferences.stylusPalmRejection,
                stylusOnlyDraw = state.preferences.stylusOnlyDraw,
                stylusButtonAction = state.preferences.stylusButtonAction,
                onToggleStylusOnlyDraw = {
                    vm.updatePreferences { it.copy(stylusOnlyDraw = !it.stylusOnlyDraw) }
                },
                onStrokeStart = vm::onStrokeStart,
                onStrokeMove = vm::onStrokeMove,
                onStrokeEnd = vm::onStrokeEnd,
                onTwoFingerUndo = vm::undo
            )
        }
    }

    if (showColorPicker) {
        ColorPickerDialog(
            initialColorArgb = state.activeColor,
            onDismiss = { showColorPicker = false },
            onSelectColor = vm::selectColor,
            onAddToPalette = vm::addColorToPalette,
            onAddRampToPalette = vm::addRampToPalette
        )
    }

    if (showLayersSheet) {
        val currentFrame = state.project.frames.getOrNull(state.activeFrameIndex)
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLayersSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Layers (${currentFrame?.layers?.size ?: 0})", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    TextButton(onClick = vm::addLayer) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Add Layer")
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val layers = currentFrame?.layers ?: emptyList()
                    itemsIndexed(layers) { index, layer ->
                        val selected = index == state.activeLayerIndex
                        Surface(
                            color = if (selected) Color(0xFF1E293B) else Color(0xFF0F172A),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { vm.selectLayer(index) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable {
                                            renameLayerTarget = index to layer.name
                                        }
                                    ) {
                                        Text(layer.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        if (layer.alphaLocked) {
                                            Icon(
                                                Icons.Default.Lock,
                                                contentDescription = "Alpha Locked",
                                                tint = Color(0xFFF59E0B),
                                                modifier = Modifier
                                                    .padding(start = 5.dp)
                                                    .size(13.dp)
                                            )
                                        }
                                        if (layer.blendMode != LayerBlendMode.NORMAL) {
                                            Text(
                                                text = layer.blendMode.label,
                                                fontSize = 9.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = Color(0xFF38BDF8),
                                                modifier = Modifier
                                                    .padding(start = 5.dp)
                                                    .background(Color(0xFF0B1220), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Rename Layer",
                                            tint = Color(0xFF64748B),
                                            modifier = Modifier
                                                .padding(start = 4.dp)
                                                .size(13.dp)
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = { vm.toggleLayerAlphaLock(index) }, modifier = Modifier.size(32.dp)) {
                                            Icon(
                                                imageVector = if (layer.alphaLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                                contentDescription = "Toggle Alpha Lock",
                                                tint = if (layer.alphaLocked) Color(0xFFF59E0B) else Color(0xFF64748B),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        if (index < layers.lastIndex) {
                                            IconButton(onClick = { vm.moveLayerUp(index) }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        if (index > 0) {
                                            IconButton(onClick = { vm.moveLayerDown(index) }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(16.dp))
                                            }
                                            IconButton(onClick = { vm.mergeLayerDown(index) }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Default.MergeType, contentDescription = "Merge Down", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        IconButton(onClick = { vm.toggleLayerVisibility(index) }, modifier = Modifier.size(32.dp)) {
                                            Icon(
                                                imageVector = if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                contentDescription = "Toggle Visibility",
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        if (layers.size > 1) {
                                            IconButton(onClick = { vm.deleteLayer(index) }, modifier = Modifier.size(32.dp)) {
                                                Icon(
                                                    Icons.Default.DeleteOutline,
                                                    contentDescription = "Delete Layer",
                                                    tint = Color(0xFFF87171),
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                Slider(
                                    value = layer.opacity,
                                    onValueChange = { vm.setLayerOpacity(index, it) },
                                    valueRange = 0f..1f
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = layer.alphaLocked,
                                        onClick = { vm.toggleLayerAlphaLock(index) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (layer.alphaLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                                contentDescription = null,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        },
                                        label = { Text("Alpha Lock", fontSize = 11.sp) }
                                    )
                                    LayerBlendMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = layer.blendMode == mode,
                                            onClick = { vm.setLayerBlendMode(index, mode) },
                                            label = { Text(mode.label, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Bayer Matrix (Export Dither)",
                                        fontSize = 11.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { vm.cycleLayerBayerPattern(index) }) {
                                            Text("Cycle", fontSize = 11.sp)
                                        }
                                        if (layer.bayerPattern != BayerPattern.NONE) {
                                            TextButton(onClick = { vm.bakeLayerDithering(index) }) {
                                                Text("Bake", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        TextButton(
                                            onClick = {
                                                exportLayerTargetIndex = index
                                                exportLayerPngLauncher.launch("${layer.name.replace(" ", "_")}.png")
                                            }
                                        ) {
                                            Text("Export PNG", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    BayerPattern.entries.forEach { pattern ->
                                        FilterChip(
                                            selected = layer.bayerPattern == pattern,
                                            onClick = { vm.setLayerBayerPattern(index, pattern) },
                                            label = { Text(pattern.label, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                val ditherIntensity = (layer.bayerSpread / 96f).coerceIn(0f, 1f)
                                Text(
                                    text = "Dithering Intensity: ${(ditherIntensity * 100f).roundToInt()}%",
                                    fontSize = 11.sp,
                                    color = Color(0xFF94A3B8),
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                Slider(
                                    value = ditherIntensity,
                                    onValueChange = { vm.setLayerBayerIntensity(index, it) },
                                    valueRange = 0f..1f
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    renameLayerTarget?.let { (idx, existingName) ->
        var editedName by remember(idx, existingName) { mutableStateOf(existingName) }
        AlertDialog(
            onDismissRequest = { renameLayerTarget = null },
            title = { Text("Rename Layer", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = editedName,
                    onValueChange = { editedName = it },
                    singleLine = true,
                    label = { Text("Layer Name") }
                )
            },
            dismissButton = {
                TextButton(onClick = { renameLayerTarget = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.renameLayer(idx, editedName)
                        renameLayerTarget = null
                    }
                ) {
                    Text("Save")
                }
            }
        )
    }

    if (showOnionSkinSheet) {
        val onion = state.onionSkinSettings
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showOnionSkinSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Onion Skin Settings", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    FilterChip(
                        selected = onion.enabled,
                        onClick = vm::toggleOnionSkin,
                        label = { Text(if (onion.enabled) "Active" else "Off") }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Multi-Color Ghost Tints", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text("Cyan backward · Emerald forward", fontSize = 10.sp, color = Color(0xFF94A3B8))
                    }
                    FilterChip(
                        selected = onion.tintColorsEnabled,
                        onClick = vm::toggleOnionTintColors,
                        label = { Text(if (onion.tintColorsEnabled) "Tinted" else "Natural") }
                    )
                }

                Text(
                    text = "Backward Opacity: ${(onion.backwardOpacity * 100f).roundToInt()}%",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )
                Slider(
                    value = onion.backwardOpacity,
                    onValueChange = vm::setBackwardOnionOpacity,
                    valueRange = 0f..1f
                )
                Text("Backward Frame Range", fontSize = 12.sp, color = Color(0xFF94A3B8))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    (0..5).forEach { count ->
                        FilterChip(
                            selected = onion.backwardFrameRange == count,
                            onClick = { vm.setBackwardOnionRange(count) },
                            label = { Text(if (count == 0) "Off" else "-$count") }
                        )
                    }
                }

                Text(
                    text = "Forward Opacity: ${(onion.forwardOpacity * 100f).roundToInt()}%",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )
                Slider(
                    value = onion.forwardOpacity,
                    onValueChange = vm::setForwardOnionOpacity,
                    valueRange = 0f..1f
                )
                Text("Forward Frame Range", fontSize = 12.sp, color = Color(0xFF94A3B8))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    (0..5).forEach { count ->
                        FilterChip(
                            selected = onion.forwardFrameRange == count,
                            onClick = { vm.setForwardOnionRange(count) },
                            label = { Text(if (count == 0) "Off" else "+$count") }
                        )
                    }
                }
            }
        }
    }

    if (showFrameTagDialog) {
        val lastFrameIdx = state.project.frames.lastIndex.coerceAtLeast(0)
        val clipPresets = remember { listOf("Idle", "Run", "Attack", "Jump", "Hit") }
        val clipColors = remember {
            listOf(0xFF38BDF8L, 0xFF34D399L, 0xFFF59E0BL, 0xFFF472B6L, 0xFFA78BFAL)
        }
        var tagName by remember { mutableStateOf("Idle") }
        var fromIdx by remember(lastFrameIdx, state.activeFrameIndex) {
            mutableIntStateOf(state.activeFrameIndex.coerceIn(0, lastFrameIdx))
        }
        var toIdx by remember(lastFrameIdx, state.activeFrameIndex) {
            mutableIntStateOf(lastFrameIdx)
        }
        var pickedColorHex by remember { mutableStateOf(0xFF38BDF8L) }

        AlertDialog(
            onDismissRequest = { showFrameTagDialog = false },
            title = { Text("Tag Animation Clip", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        clipPresets.forEach { preset ->
                            FilterChip(
                                selected = tagName.equals(preset, ignoreCase = true),
                                onClick = { tagName = preset },
                                label = { Text(preset, fontSize = 11.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = tagName,
                        onValueChange = { tagName = it },
                        singleLine = true,
                        label = { Text("Clip Name (Idle, Run, Attack...)") }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("From Frame", fontSize = 12.sp, color = Color(0xFFCBD5E1))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "−",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF1E293B))
                                    .clickable {
                                        fromIdx = (fromIdx - 1).coerceAtLeast(0)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                            Text(
                                text = "F${fromIdx + 1}",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF38BDF8)
                            )
                            Text(
                                text = "+",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF1E293B))
                                    .clickable {
                                        fromIdx = (fromIdx + 1).coerceAtMost(lastFrameIdx)
                                        if (toIdx < fromIdx) toIdx = fromIdx
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("To Frame", fontSize = 12.sp, color = Color(0xFFCBD5E1))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "−",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF1E293B))
                                    .clickable {
                                        toIdx = (toIdx - 1).coerceAtLeast(fromIdx)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                            Text(
                                text = "F${toIdx + 1}",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF38BDF8)
                            )
                            Text(
                                text = "+",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF1E293B))
                                    .clickable {
                                        toIdx = (toIdx + 1).coerceAtMost(lastFrameIdx)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        clipColors.forEach { hex ->
                            val selected = pickedColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex.toInt()))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else Color(0xFF334155),
                                        shape = CircleShape
                                    )
                                    .clickable { pickedColorHex = hex }
                            )
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showFrameTagDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.addFrameTag(
                            name = tagName,
                            fromFrame = fromIdx,
                            toFrame = toIdx,
                            colorHex = pickedColorHex
                        )
                        showFrameTagDialog = false
                    }
                ) {
                    Text("Save Clip")
                }
            }
        )
    }

    if (showProjectsSheet) {
        var newName by remember { mutableStateOf("Sprite_${state.savedProjects.size + 1}") }
        var selectedSize by remember { mutableIntStateOf(state.preferences.defaultCanvasSize) }
        var searchQuery by remember { mutableStateOf("") }
        var activeTagFilter by remember { mutableStateOf<String?>(null) }
        val presetTags = remember { listOf("character", "prop", "tile", "fx", "ui") }
        val filteredProjects = remember(state.savedProjects, searchQuery, activeTagFilter) {
            val q = searchQuery.trim().lowercase()
            state.savedProjects.filter { item ->
                val matchesName = q.isEmpty() ||
                    item.name.lowercase().contains(q) ||
                    item.tags.any { it.contains(q) }
                val matchesTag = activeTagFilter == null || activeTagFilter in item.tags
                matchesName && matchesTag
            }
        }

        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showProjectsSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Projects & New Canvas", fontWeight = FontWeight.Bold, fontSize = 16.sp)

                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(16, 32, 64).forEach { dim ->
                        FilterChip(
                            selected = selectedSize == dim,
                            onClick = { selectedSize = dim },
                            label = { Text("${dim}x$dim") }
                        )
                    }
                    Button(
                        onClick = {
                            vm.createNewProject(newName, selectedSize, selectedSize)
                            showProjectsSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Create", fontSize = 12.sp)
                    }
                }

                Text("Active Sprite Tags (${state.project.name})", fontSize = 11.sp, color = Color(0xFF94A3B8))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presetTags.forEach { tag ->
                        FilterChip(
                            selected = tag in state.project.tags,
                            onClick = { vm.toggleProjectTag(tag) },
                            label = { Text("#$tag", fontSize = 10.sp) }
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search sprites by name or #tag...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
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

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(filteredProjects, key = { it.id }) { proj ->
                        val isCurrent = proj.id == state.project.id
                        Surface(
                            color = if (isCurrent) Color(0xFF1E293B) else Color(0xFF0F172A),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.openSavedProject(proj.id)
                                    showProjectsSheet = false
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
                                        text = if (isCurrent) "${proj.name} (Active)" else proj.name,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = if (isCurrent) Color(0xFF38BDF8) else Color.White
                                    )
                                    val tagSuffix = if (proj.tags.isNotEmpty()) {
                                        " · " + proj.tags.joinToString(" ") { "#$it" }
                                    } else ""
                                    Text(
                                        text = "${proj.width}x${proj.height} · ${proj.frameCount} frames$tagSuffix",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color(0xFF94A3B8)
                                    )
                                }
                                Row {
                                    IconButton(onClick = { vm.duplicateSavedProject(proj.id) }) {
                                        Icon(
                                            Icons.Default.ContentCopy,
                                            contentDescription = "Duplicate Project",
                                            tint = Color(0xFFCBD5E1),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { vm.deleteSavedProject(proj.id) }) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Delete Project",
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
    }

    if (showPreferencesSheet) {
        val prefs = state.preferences
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPreferencesSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Studio Preferences", fontWeight = FontWeight.Bold, fontSize = 16.sp)

                Text("Canvas Backdrop", fontSize = 12.sp, color = Color(0xFF94A3B8))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CanvasBackgroundStyle.entries.forEach { style ->
                        FilterChip(
                            selected = prefs.canvasBackground == style,
                            onClick = { vm.updatePreferences { it.copy(canvasBackground = style) } },
                            label = { Text(style.label, fontSize = 11.sp) }
                        )
                    }
                }

                Text(
                    text = "Pixel Grid Opacity: ${(prefs.gridOpacity * 100f).roundToInt()}%",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )
                Slider(
                    value = prefs.gridOpacity,
                    onValueChange = { v -> vm.updatePreferences { it.copy(gridOpacity = v) } },
                    valueRange = 0.04f..0.50f
                )

                Text("Defaults (Canvas & Brush)", fontSize = 12.sp, color = Color(0xFF94A3B8))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(16, 32, 48, 64).forEach { dim ->
                        FilterChip(
                            selected = prefs.defaultCanvasSize == dim,
                            onClick = { vm.updatePreferences { it.copy(defaultCanvasSize = dim) } },
                            label = { Text("${dim}x$dim", fontSize = 11.sp) }
                        )
                    }
                    listOf(1, 2, 3).forEach { px ->
                        FilterChip(
                            selected = prefs.defaultBrushSize == px,
                            onClick = { vm.updatePreferences { it.copy(defaultBrushSize = px) } },
                            label = { Text("${px}px Brush", fontSize = 11.sp) }
                        )
                    }
                }

                Text("Workspace Layout & Gestures", fontSize = 12.sp, color = Color(0xFF94A3B8))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = prefs.leftHandedLayout,
                        onClick = { vm.updatePreferences { it.copy(leftHandedLayout = !it.leftHandedLayout) } },
                        label = { Text("Left-Handed Layout", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = prefs.hapticsEnabled,
                        onClick = { vm.updatePreferences { it.copy(hapticsEnabled = !it.hapticsEnabled) } },
                        label = { Text("Haptics", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = prefs.twoFingerUndoEnabled,
                        onClick = { vm.updatePreferences { it.copy(twoFingerUndoEnabled = !it.twoFingerUndoEnabled) } },
                        label = { Text("2-Finger Undo", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = prefs.showPixelCoordsHud,
                        onClick = { vm.updatePreferences { it.copy(showPixelCoordsHud = !it.showPixelCoordsHud) } },
                        label = { Text("Coords HUD", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = prefs.showGridByDefault,
                        onClick = { vm.updatePreferences { it.copy(showGridByDefault = !it.showGridByDefault) } },
                        label = { Text("Grid On", fontSize = 11.sp) }
                    )
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                Text("S Pen & Stylus Hardware", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF38BDF8))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = prefs.stylusHoverCursor,
                        onClick = { vm.updatePreferences { it.copy(stylusHoverCursor = !it.stylusHoverCursor) } },
                        label = { Text("Air Hover Cursor", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = prefs.stylusPalmRejection,
                        onClick = { vm.updatePreferences { it.copy(stylusPalmRejection = !it.stylusPalmRejection) } },
                        label = { Text("Palm Rejection", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = prefs.stylusOnlyDraw,
                        onClick = { vm.updatePreferences { it.copy(stylusOnlyDraw = !it.stylusOnlyDraw) } },
                        label = { Text("S Pen Only Draw", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = prefs.stylusPressureSize,
                        onClick = { vm.updatePreferences { it.copy(stylusPressureSize = !it.stylusPressureSize) } },
                        label = { Text("Pressure → Size", fontSize = 11.sp) }
                    )
                }
                Text("Stylus Side Button Action", fontSize = 11.sp, color = Color(0xFF94A3B8))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StylusButtonAction.entries.forEach { action ->
                        FilterChip(
                            selected = prefs.stylusButtonAction == action,
                            onClick = { vm.updatePreferences { it.copy(stylusButtonAction = action) } },
                            label = { Text(action.label, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }
    }

    if (showReferenceSheet) {
        val hasRef = state.referenceBitmap != null
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showReferenceSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Offline Reference Tracing", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    text = "Load a local photo or sketch underneath your pixel layer (downsampled safely to <= 512px).",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { importReferenceLauncher.launch(arrayOf("image/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (hasRef) "Replace Image" else "Load Local Image", fontSize = 12.sp)
                    }
                    if (hasRef) {
                        FilterChip(
                            selected = state.referenceVisible,
                            onClick = vm::toggleReferenceVisible,
                            label = { Text(if (state.referenceVisible) "Visible" else "Hidden", fontSize = 12.sp) }
                        )
                        TextButton(onClick = vm::clearReferenceImage) {
                            Text("Clear", color = Color(0xFFF87171), fontSize = 12.sp)
                        }
                    }
                }

                if (hasRef) {
                    Text(
                        text = "Trace Opacity: ${(state.referenceOpacity * 100f).roundToInt()}%",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8)
                    )
                    Slider(
                        value = state.referenceOpacity,
                        onValueChange = vm::setReferenceOpacity,
                        valueRange = 0.05f..0.95f
                    )
                    Text(
                        text = "Scale: ${((state.referenceScale * 100f).roundToInt())}%",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8)
                    )
                    Slider(
                        value = state.referenceScale,
                        onValueChange = vm::setReferenceScale,
                        valueRange = 0.25f..2.5f
                    )
                    val maxOffX = state.project.width.toFloat().coerceAtLeast(16f)
                    val maxOffY = state.project.height.toFloat().coerceAtLeast(16f)
                    Text(
                        text = "Offset X: ${state.referenceOffsetX.roundToInt()}px · Offset Y: ${state.referenceOffsetY.roundToInt()}px",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8)
                    )
                    Slider(
                        value = state.referenceOffsetX,
                        onValueChange = { vm.setReferenceOffset(it, state.referenceOffsetY) },
                        valueRange = -maxOffX..maxOffX
                    )
                    Slider(
                        value = state.referenceOffsetY,
                        onValueChange = { vm.setReferenceOffset(state.referenceOffsetX, it) },
                        valueRange = -maxOffY..maxOffY
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = vm::resetReferenceTransform,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Reset Transform", fontSize = 11.sp)
                        }
                        Button(
                            onClick = { vm.samplePaletteFromReference() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sample Palette", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    if (showResizeSheet) {
        var widthText by remember(state.project.width) { mutableStateOf(state.project.width.toString()) }
        var heightText by remember(state.project.height) { mutableStateOf(state.project.height.toString()) }
        var selectedAnchor by remember { mutableStateOf(CanvasAnchor.CENTER) }

        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showResizeSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Resize & Trim Canvas (${state.project.width}×${state.project.height})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )

                Text("Quick Square Presets", fontSize = 12.sp, color = Color(0xFF94A3B8))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(16, 24, 32, 48, 64, 96).forEach { dim ->
                        FilterChip(
                            selected = widthText == dim.toString() && heightText == dim.toString(),
                            onClick = {
                                widthText = dim.toString()
                                heightText = dim.toString()
                            },
                            label = { Text("${dim}×$dim", fontSize = 11.sp) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { raw -> widthText = raw.filter { it.isDigit() }.take(3) },
                        label = { Text("Width (4–128)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { raw -> heightText = raw.filter { it.isDigit() }.take(3) },
                        label = { Text("Height (4–128)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Anchor Placement", fontSize = 12.sp, color = Color(0xFF94A3B8))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CanvasAnchor.entries.forEach { anchor ->
                        FilterChip(
                            selected = selectedAnchor == anchor,
                            onClick = { selectedAnchor = anchor },
                            label = { Text(anchor.label, fontSize = 11.sp) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            vm.trimTransparentBounds()
                            showResizeSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Trim Empty Edges", fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            val w = widthText.toIntOrNull()?.coerceIn(4, 128) ?: state.project.width
                            val h = heightText.toIntOrNull()?.coerceIn(4, 128) ?: state.project.height
                            vm.resizeCanvas(w, h, selectedAnchor)
                            showResizeSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Apply Resize", fontSize = 12.sp)
                    }
                }
            }
        }
    }

    if (showSheetInspector) {
        var inspectedIndex by remember(state.project.frames.size) {
            mutableIntStateOf(state.activeFrameIndex.coerceIn(0, (state.project.frames.size - 1).coerceAtLeast(0)))
        }
        var previewMode by remember { mutableIntStateOf(0) } // 0 = Animated Clip, 1 = Diffuse Atlas, 2 = Normal _n.png
        var previewTagId by remember { mutableStateOf(state.activeLoopTagId) }
        var clipAnimIdx by remember { mutableIntStateOf(0) }
        val defaultDelay = (1000 / state.project.fps.coerceAtLeast(1)).coerceAtLeast(25)
        val selectedFrame = state.project.frames.getOrNull(inspectedIndex)
        val effectiveDelay = selectedFrame?.customDurationMs ?: defaultDelay
        val activePreviewTag = previewTagId?.let { tid ->
            state.project.frameTags.firstOrNull { it.id == tid }
        }
        val clipStart = activePreviewTag?.fromFrame?.coerceIn(0, (state.project.frames.size - 1).coerceAtLeast(0)) ?: 0
        val clipEnd = activePreviewTag?.toFrame?.coerceIn(clipStart, (state.project.frames.size - 1).coerceAtLeast(0))
            ?: (state.project.frames.size - 1).coerceAtLeast(0)

        val previewAssets = remember(state.revisionTick, state.project.frames.size, state.activeSkinSwapPreset) {
            vm.buildAtlasPreviewBitmaps()
        }

        LaunchedEffect(previewMode, clipStart, clipEnd, state.project.fps, state.revisionTick) {
            if (previewMode == 0 && state.frameThumbnails.isNotEmpty()) {
                clipAnimIdx = clipStart
                while (true) {
                    val safe = clipAnimIdx.coerceIn(clipStart, clipEnd)
                    val waitMs = (state.project.frames.getOrNull(safe)?.customDurationMs ?: defaultDelay).coerceIn(30, 800).toLong()
                    kotlinx.coroutines.delay(waitMs)
                    clipAnimIdx = if (safe >= clipEnd) clipStart else safe + 1
                }
            }
        }

        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSheetInspector = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Live Export Preview & Timing", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            text = "${previewAssets.third.columns}×${previewAssets.third.rows} sheet · ${state.project.width}×${state.project.height} · ${state.project.frameTags.size} clip(s)",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = previewMode == 0,
                        onClick = { previewMode = 0 },
                        label = { Text("Clip Player", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = previewMode == 1,
                        onClick = { previewMode = 1 },
                        label = { Text("Diffuse Atlas", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = previewMode == 2,
                        onClick = { previewMode = 2 },
                        label = { Text("Normals (_n.png)", fontSize = 11.sp) }
                    )
                }

                if (state.project.frameTags.isNotEmpty() && previewMode == 0) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = previewTagId == null,
                            onClick = { previewTagId = null },
                            label = { Text("All (${state.project.frames.size})", fontSize = 10.sp) }
                        )
                        state.project.frameTags.forEach { tag ->
                            FilterChip(
                                selected = previewTagId == tag.id,
                                onClick = { previewTagId = tag.id },
                                label = { Text("${tag.name} (${tag.fromFrame + 1}-${tag.toFrame + 1})", fontSize = 10.sp) }
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF090D16))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
                ) {
                    val bmpToShow = when (previewMode) {
                        1 -> previewAssets.first
                        2 -> previewAssets.second
                        else -> state.frameThumbnails.getOrNull(clipAnimIdx.coerceIn(clipStart, clipEnd))
                    }
                    if (bmpToShow != null) {
                        Image(
                            bitmap = bmpToShow.asImageBitmap(),
                            contentDescription = "Export Preview",
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.fillMaxSize().padding(10.dp)
                        )
                    }
                    val overlayLabel = when (previewMode) {
                        1 -> "Atlas ${previewAssets.first.width}×${previewAssets.first.height}"
                        2 -> "Tangent Normals"
                        else -> "${activePreviewTag?.name ?: "Full Loop"} · F${clipAnimIdx.coerceIn(clipStart, clipEnd) + 1}"
                    }
                    Text(
                        text = overlayLabel,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF38BDF8),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .background(Color(0xCC020617), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(state.project.frames) { idx, frame ->
                        val isPicked = idx == inspectedIndex
                        val thumb = state.frameThumbnails.getOrNull(idx)
                        val delayLabel = frame.customDurationMs?.let { "*${it}ms" } ?: "${defaultDelay}ms"
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isPicked) Color(0xFF1E293B) else Color(0xFF0F172A))
                                .border(
                                    width = if (isPicked) 2.dp else 1.dp,
                                    color = if (isPicked) Color(0xFF38BDF8) else Color(0xFF334155),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    inspectedIndex = idx
                                    vm.selectFrame(idx)
                                }
                                .padding(6.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF090D16))
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = frame.name,
                                        contentScale = ContentScale.Fit,
                                        filterQuality = FilterQuality.None,
                                        modifier = Modifier.fillMaxSize().padding(3.dp)
                                    )
                                }
                            }
                            Text(
                                text = "F${idx + 1} · $delayLabel",
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (frame.customDurationMs != null) Color(0xFFFCD34D) else Color(0xFFCBD5E1)
                            )
                        }
                    }
                }

                if (selectedFrame != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedFrame.name} Hold Delay: ${effectiveDelay}ms",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        if (selectedFrame.customDurationMs != null) {
                            TextButton(onClick = { vm.setFrameCustomDuration(inspectedIndex, null) }) {
                                Text("Reset", fontSize = 11.sp)
                            }
                        }
                    }
                    Slider(
                        value = effectiveDelay.toFloat(),
                        onValueChange = { v -> vm.setFrameCustomDuration(inspectedIndex, v.roundToInt()) },
                        valueRange = 40f..600f
                    )
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = exportIncludeNormalMap,
                        onClick = { exportIncludeNormalMap = !exportIncludeNormalMap },
                        label = { Text("+ _n.png Normals", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = state.includeHitFlashInZip,
                        onClick = vm::toggleIncludeHitFlashInZip,
                        label = { Text("+ _flash.png Hit-Flash", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = exportIncludeSkinVariants,
                        onClick = { exportIncludeSkinVariants = !exportIncludeSkinVariants },
                        label = { Text("+ Skin Variants", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = state.tightTrimPack,
                        onClick = vm::toggleTightTrimPack,
                        label = { Text("Tight Trim Pack", fontSize = 11.sp) }
                    )
                    SpriteExportScale.entries.forEach { scale ->
                        FilterChip(
                            selected = state.exportScale == scale,
                            onClick = { vm.selectExportScale(scale) },
                            label = { Text("Scale ${scale.label}", fontSize = 11.sp) }
                        )
                    }
                    EngineExportProfile.entries.forEach { profile ->
                        FilterChip(
                            selected = state.exportFormat == profile.format,
                            onClick = { vm.applyExportProfile(profile) },
                            label = { Text(profile.label, fontSize = 11.sp) }
                        )
                    }
                    EngineExportFormat.entries.forEach { format ->
                        FilterChip(
                            selected = state.exportFormat == format,
                            onClick = { vm.selectExportFormat(format) },
                            label = { Text(format.label, fontSize = 11.sp) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            exportGifTagId = activePreviewTag?.id
                            showSheetInspector = false
                            val clipSuffix = activePreviewTag?.name?.let { "_${it.lowercase()}" } ?: ""
                            exportGifLauncher.launch("${state.project.name}${clipSuffix}.gif")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Gif, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (activePreviewTag != null) " GIF" else " Clip GIF",
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (vm.sendSpriteToTestStage()) {
                                showSheetInspector = false
                                onSwitchMode(StudioRoutes.TILEMAP)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Test Level", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = {
                            showSheetInspector = false
                            exportZipLauncher.launch("${state.project.name}.zip")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" ${state.exportFormat.label}", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }

    if (showCleanupFxSheet) {
        var shadeAngle by remember { mutableStateOf(AutoShadeLightAngle.TOP_LEFT) }
        var shadeIntensity by remember { mutableStateOf(0.65f) }
        var shadeRim by remember { mutableStateOf(true) }
        var shadeDither by remember { mutableStateOf(true) }
        var shadeLockPalette by remember { mutableStateOf(true) }

        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCleanupFxSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("2D Shading & Pixel Cleanup FX", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    text = if (state.selectionRect != null) "Applies to active Selection (Undoable)."
                    else "Applies to active Layer (Undoable).",
                    fontSize = 11.sp,
                    color = Color(0xFF94A3B8)
                )

                Text("1-Tap 2.5D Auto-Shade & Rim Light", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF38BDF8))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AutoShadeLightAngle.entries.forEach { angle ->
                        FilterChip(
                            selected = shadeAngle == angle,
                            onClick = { shadeAngle = angle },
                            label = { Text(angle.label, fontSize = 10.sp) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Shading Strength", fontSize = 11.sp, color = Color(0xFFCBD5E1))
                    Text("${(shadeIntensity * 100).roundToInt()}%", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF38BDF8))
                }
                Slider(
                    value = shadeIntensity,
                    onValueChange = { shadeIntensity = it },
                    valueRange = 0.25f..1.0f
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = shadeRim,
                        onClick = { shadeRim = !shadeRim },
                        label = { Text("Rim Highlight", fontSize = 10.sp) }
                    )
                    FilterChip(
                        selected = shadeDither,
                        onClick = { shadeDither = !shadeDither },
                        label = { Text("2×2 Dither", fontSize = 10.sp) }
                    )
                    FilterChip(
                        selected = shadeLockPalette,
                        onClick = { shadeLockPalette = !shadeLockPalette },
                        label = { Text("Snap Palette", fontSize = 10.sp) }
                    )
                }
                Button(
                    onClick = {
                        vm.applyAutoShade(
                            lightAngle = shadeAngle,
                            intensity = shadeIntensity,
                            addRimHighlight = shadeRim,
                            ditherTransition = shadeDither,
                            lockToPalette = shadeLockPalette
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Auto-Shade Sprite (${shadeAngle.label})", fontSize = 12.sp)
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                Text("Auto-Outline Modes", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { vm.applyPixelOutline(useActiveColor = false) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("1px Black", fontSize = 11.sp)
                    }
                    Button(
                        onClick = vm::applyChromaticOutline,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Chromatic", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = { vm.applyPixelOutline(useActiveColor = true) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Active Color", fontSize = 11.sp)
                    }
                }

                Text("Pixel Hygiene & Cast Shadows", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = vm::cleanupJaggies,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clean Jaggies", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = { vm.applyDropShadow(dx = 1, dy = 1) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Drop Shadow", fontSize = 11.sp)
                    }
                }

                Text("Palette Snap & Hue Nudge", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { vm.hueShiftActiveLayer(-15f) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Hue -15°", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = { vm.hueShiftActiveLayer(15f) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Hue +15°", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = vm::remapLayerToPalette,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Snap Palette", fontSize = 11.sp)
                    }
                }
            }
        }
    }

    if (showPaletteToolsSheet) {
        val usedColors = remember(state.project.frames, state.revisionTick) {
            PaletteTools.extractUsedColors(state.project.frames)
        }
        val swatchChoices = remember(usedColors, state.project.palette) {
            (usedColors + state.project.palette).distinct()
        }
        var targetColor by remember(swatchChoices, state.activeColor) {
            mutableIntStateOf(usedColors.firstOrNull() ?: state.activeColor)
        }

        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPaletteToolsSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Color Replace, Palette & Skins", fontWeight = FontWeight.Bold, fontSize = 16.sp)

                Text(
                    text = "Tap a source swatch to replace with your Active Color:",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    swatchChoices.forEach { swatch ->
                        val selected = swatch == targetColor
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(swatch))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color(0xFF38BDF8) else Color(0xFF334155),
                                    shape = CircleShape
                                )
                                .clickable { targetColor = swatch }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0F172A))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(targetColor))
                            .border(1.5.dp, Color.White, CircleShape)
                    )
                    Text("→", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8))
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(state.activeColor))
                            .border(1.5.dp, Color.White, CircleShape)
                    )
                    Text(
                        text = if (state.selectionRect != null) "Scope: Selection" else "Scope: Full Canvas",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFCBD5E1),
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { vm.replaceColorInActiveLayer(targetColor, state.activeColor) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Replace Layer", fontSize = 12.sp)
                    }
                    Button(
                        onClick = { vm.replaceColorAcrossProject(targetColor, state.activeColor) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Replace All Frames", fontSize = 12.sp)
                    }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                Text("Non-Destructive Skin Variants (Palette Swap)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = state.activeSkinSwapPreset == null,
                        onClick = { vm.selectSkinPreviewPreset(null) },
                        label = { Text("Original", fontSize = 11.sp) }
                    )
                    BuiltInSkinSwap.entries.forEach { skinPreset ->
                        FilterChip(
                            selected = state.activeSkinSwapPreset == skinPreset,
                            onClick = { vm.selectSkinPreviewPreset(skinPreset) },
                            label = { Text(skinPreset.label, fontSize = 11.sp) }
                        )
                    }
                }
                val selectedSkin = state.activeSkinSwapPreset
                if (selectedSkin != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { vm.saveSkinVariantToProject(selectedSkin) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save '${selectedSkin.label}'", fontSize = 11.sp)
                        }
                        Button(
                            onClick = { vm.bakeSkinPresetPermanently(selectedSkin) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Bake Permanent", fontSize = 11.sp)
                        }
                    }
                }
                if (state.project.swapVariants.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        state.project.swapVariants.forEach { savedVariant ->
                            FilterChip(
                                selected = state.activeSkinSwapPreset?.label == savedVariant.name,
                                onClick = {
                                    val match = BuiltInSkinSwap.entries.firstOrNull { it.label == savedVariant.name }
                                    vm.selectSkinPreviewPreset(match)
                                },
                                trailingIcon = {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Delete Skin Variant",
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { vm.deleteSkinVariantFromProject(savedVariant.id) }
                                    )
                                },
                                label = { Text("${savedVariant.name} (${savedVariant.colorMap.size}c)", fontSize = 10.sp) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                Text("Palette Cleanup & Sorting", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = vm::extractUsedPalette,
                        label = { Text("Extract Used (${usedColors.size})", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = false,
                        onClick = vm::sortPaletteByHue,
                        label = { Text("Sort Hue", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = false,
                        onClick = vm::sortPaletteByLuminance,
                        label = { Text("Sort Luma", fontSize = 11.sp) }
                    )
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                Text("Hue-Shifted Ramp & Retro Color Cycling", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { vm.addHueRampFromColor(targetColor) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("+ 5-Step Hue Ramp", fontSize = 11.sp)
                    }
                    Button(
                        onClick = {
                            vm.generatePaletteCycleFrames(targetColor, cycleLength = 4)
                            showPaletteToolsSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Color Cycle (4f)", fontSize = 11.sp)
                    }
                }
            }
        }
    }

    if (showTilePreviewDialog) {
        val tiledBitmap = remember(state.revisionTick, state.activeFrameIndex, state.activeSkinSwapPreset) {
            vm.buildTiled3x3PreviewBitmap()
        }
        AlertDialog(
            onDismissRequest = { showTilePreviewDialog = false },
            title = { Text("Seamless 3×3 Tile Preview", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        bitmap = tiledBitmap.asImageBitmap(),
                        contentDescription = "3x3 Seamless Tiled Preview",
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF090D16))
                            .border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
                            .padding(6.dp)
                    )
                    Text(
                        text = if (state.tileModeEnabled) "Tile Wrap mode is Active — edges match seamlessly across repeats."
                        else "Enable Tile Wrap 3×3 in toolbar/menu to wrap brushes, fills & shapes across edges.",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = vm::toggleTileMode) {
                    Text(if (state.tileModeEnabled) "Disable Wrap" else "Enable Wrap")
                }
            },
            confirmButton = {
                Button(onClick = { showTilePreviewDialog = false }) { Text("Done") }
            }
        )
    }

    if (showRigBoundsSheet) {
        val curFrame = state.project.frames.getOrNull(state.activeFrameIndex)
        val canvasW = state.project.width.coerceAtLeast(1)
        val canvasH = state.project.height.coerceAtLeast(1)
        val curPx = curFrame?.pivotX ?: (canvasW / 2)
        val curPy = curFrame?.pivotY ?: canvasH
        var selectedBoxKind by remember { mutableStateOf(FrameBoxKind.HITBOX) }
        var socketName by remember { mutableStateOf("muzzle") }
        var socketX by remember(state.activeFrameIndex, canvasW) { mutableIntStateOf(canvasW / 2) }
        var socketY by remember(state.activeFrameIndex, canvasH) { mutableIntStateOf(canvasH / 2) }

        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showRigBoundsSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pivot, Sockets & Hitboxes (F${state.activeFrameIndex + 1})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = state.showBoundsOverlay,
                        onClick = vm::toggleBoundsOverlay,
                        label = { Text(if (state.showBoundsOverlay) "Overlay On" else "Hidden", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                    )
                }

                Text(
                    text = "Origin Pivot: ($curPx, $curPy) · " +
                        if (curFrame?.pivotX != null) "Custom" else "Default",
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF38BDF8)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { vm.setFramePivot(canvasW / 2, canvasH) },
                        label = { Text("Feet Center", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { vm.setFramePivot(canvasW / 2, canvasH / 2) },
                        label = { Text("Sprite Center", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = false,
                        onClick = vm::applyPivotToAllFrames,
                        label = { Text("Apply All", fontSize = 11.sp) }
                    )
                    if (curFrame?.pivotX != null) {
                        FilterChip(
                            selected = false,
                            onClick = vm::clearFramePivot,
                            label = { Text("Clear", fontSize = 11.sp) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = { vm.setFramePivot(curPx - 1, curPy) }) { Text("X−", fontSize = 11.sp) }
                    OutlinedButton(onClick = { vm.setFramePivot(curPx + 1, curPy) }) { Text("X+", fontSize = 11.sp) }
                    OutlinedButton(onClick = { vm.setFramePivot(curPx, curPy - 1) }) { Text("Y−", fontSize = 11.sp) }
                    OutlinedButton(onClick = { vm.setFramePivot(curPx, curPy + 1) }) { Text("Y+", fontSize = 11.sp) }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                Text(
                    text = if (state.selectionRect != null) "Add Box from Selection (${state.selectionRect!!.width}×${state.selectionRect!!.height})"
                    else "Add Box (Tip: use Select tool first for exact bounds)",
                    fontSize = 12.sp,
                    color = Color(0xFFCBD5E1)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FrameBoxKind.entries.forEach { kind ->
                        FilterChip(
                            selected = selectedBoxKind == kind,
                            onClick = { selectedBoxKind = kind },
                            label = { Text(kind.label, fontSize = 11.sp) }
                        )
                    }
                    Button(onClick = { vm.addFrameBox(selectedBoxKind) }) {
                        Text("+ Add ${selectedBoxKind.label}", fontSize = 11.sp)
                    }
                }
                if (!curFrame?.boxes.isNullOrEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        curFrame!!.boxes.forEach { box ->
                            FilterChip(
                                selected = false,
                                onClick = {},
                                trailingIcon = {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Delete Box",
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { vm.deleteFrameBox(box.id) }
                                    )
                                },
                                label = { Text("${box.name} (${box.x},${box.y} ${box.w}×${box.h})", fontSize = 10.sp) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                Text("Action Sockets / Anchor Pins ($socketX, $socketY)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("muzzle", "hand", "head", "feet").forEach { presetSocket ->
                        FilterChip(
                            selected = socketName == presetSocket,
                            onClick = { socketName = presetSocket },
                            label = { Text(presetSocket, fontSize = 11.sp) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = socketName,
                        onValueChange = { socketName = it },
                        singleLine = true,
                        label = { Text("Socket") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { socketX = (socketX - 1).coerceAtLeast(0) }) { Text("X−", fontSize = 10.sp) }
                    OutlinedButton(onClick = { socketX = (socketX + 1).coerceAtMost(canvasW - 1) }) { Text("X+", fontSize = 10.sp) }
                    OutlinedButton(onClick = { socketY = (socketY - 1).coerceAtLeast(0) }) { Text("Y−", fontSize = 10.sp) }
                    OutlinedButton(onClick = { socketY = (socketY + 1).coerceAtMost(canvasH - 1) }) { Text("Y+", fontSize = 10.sp) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { vm.addFrameSocket(socketName, socketX, socketY) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("+ Pin Socket ($socketX,$socketY)", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = vm::copyRigMetadataToNextFrame,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Copy → Next Frame", fontSize = 11.sp)
                    }
                }
                if (!curFrame?.sockets.isNullOrEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        curFrame!!.sockets.forEach { sock ->
                            FilterChip(
                                selected = false,
                                onClick = {},
                                trailingIcon = {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Remove Socket",
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { vm.deleteFrameSocket(sock.id) }
                                    )
                                },
                                label = { Text("${sock.name} (${sock.x},${sock.y})", fontSize = 10.sp) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                val curJuice = curFrame?.juice ?: FrameJuiceEvent()
                Text(
                    text = "Combat Juice & 8-Bit Chiptune SFX (F${state.activeFrameIndex + 1})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFFACC15)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ChiptuneSfxPreset.entries.forEach { sfx ->
                        FilterChip(
                            selected = curJuice.sfxPreset == sfx,
                            onClick = {
                                vm.updateActiveFrameJuice(curJuice.copy(sfxPreset = sfx))
                                vm.testChiptuneSfx(sfx)
                            },
                            label = { Text(sfx.label, fontSize = 11.sp) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { vm.testChiptuneSfx(curJuice.sfxPreset) },
                        enabled = curJuice.sfxPreset != ChiptuneSfxPreset.NONE,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(" Test SFX", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = { vm.updateActiveFrameJuice(null) },
                        enabled = curFrame?.juice != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear Juice", fontSize = 11.sp, color = Color(0xFFFCA5A5))
                    }
                }

                Text("Hit-Stop Pause (${curJuice.hitStopMs}ms) & Camera Shake (${curJuice.shakePx}px)", fontSize = 11.sp, color = Color(0xFF94A3B8))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(0, 40, 80, 120).forEach { ms ->
                        FilterChip(
                            selected = curJuice.hitStopMs == ms,
                            onClick = { vm.updateActiveFrameJuice(curJuice.copy(hitStopMs = ms)) },
                            label = { Text("${ms}ms", fontSize = 10.sp) }
                        )
                    }
                    listOf(0, 2, 4, 6).forEach { px ->
                        FilterChip(
                            selected = curJuice.shakePx == px,
                            onClick = { vm.updateActiveFrameJuice(curJuice.copy(shakePx = px)) },
                            label = { Text("Shake ${px}px", fontSize = 10.sp) }
                        )
                    }
                }

                Text("Impact Particle Sparks (${curJuice.sparkCount} bursts)", fontSize = 11.sp, color = Color(0xFF94A3B8))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(0, 6, 12, 20).forEach { cnt ->
                        FilterChip(
                            selected = curJuice.sparkCount == cnt,
                            onClick = { vm.updateActiveFrameJuice(curJuice.copy(sparkCount = cnt)) },
                            label = { Text(if (cnt == 0) "No Sparks" else "${cnt} Sparks", fontSize = 10.sp) }
                        )
                    }
                }
            }
        }
    }

    state.pendingSheetBitmap?.let { sheetBmp ->
        var tileWText by remember(sheetBmp) { mutableStateOf(state.project.width.toString()) }
        var tileHText by remember(sheetBmp) { mutableStateOf(state.project.height.toString()) }
        var skipEmptyCells by remember(sheetBmp) { mutableStateOf(true) }
        var extractPaletteFromSheet by remember(sheetBmp) { mutableStateOf(true) }
        val tw = (tileWText.toIntOrNull() ?: 32).coerceIn(4, 128)
        val th = (tileHText.toIntOrNull() ?: 32).coerceIn(4, 128)
        val cols = (sheetBmp.width / tw).coerceAtLeast(1)
        val rows = (sheetBmp.height / th).coerceAtLeast(1)

        AlertDialog(
            onDismissRequest = vm::clearPendingSpriteSheet,
            title = { Text("Slice & Import PNG Sheet", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(
                        bitmap = sheetBmp.asImageBitmap(),
                        contentDescription = "PNG Sheet Preview",
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF090D16))
                            .border(1.dp, Color(0xFF334155), RoundedCornerShape(10.dp))
                            .padding(4.dp)
                    )
                    Text(
                        text = "${sheetBmp.width}×${sheetBmp.height}px → ${cols}×$rows (${(cols * rows).coerceAtMost(64)} max cells)",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF38BDF8)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(16, 24, 32, 48, 64).forEach { dim ->
                            FilterChip(
                                selected = tw == dim && th == dim,
                                onClick = {
                                    tileWText = dim.toString()
                                    tileHText = dim.toString()
                                },
                                label = { Text("${dim}×$dim", fontSize = 10.sp) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = tileWText,
                            onValueChange = { raw -> tileWText = raw.filter { it.isDigit() }.take(3) },
                            label = { Text("Tile W") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = tileHText,
                            onValueChange = { raw -> tileHText = raw.filter { it.isDigit() }.take(3) },
                            label = { Text("Tile H") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = skipEmptyCells,
                            onClick = { skipEmptyCells = !skipEmptyCells },
                            label = { Text("Skip Empty", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = extractPaletteFromSheet,
                            onClick = { extractPaletteFromSheet = !extractPaletteFromSheet },
                            label = { Text("Extract Palette", fontSize = 11.sp) }
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = vm::clearPendingSpriteSheet) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.importSlicedSpriteSheet(
                            tileWidth = tw,
                            tileHeight = th,
                            skipEmpty = skipEmptyCells,
                            extractPalette = extractPaletteFromSheet
                        )
                    }
                ) {
                    Text("Slice & Import")
                }
            }
        )
    }

    if (showProceduralGenSheet) {
        var appendGenerated by remember { mutableStateOf(true) }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val activeFrameHasPixels = remember(state.activeFrameIndex, state.revisionTick) {
            val activeFrame = state.project.frames.getOrNull(state.activeFrameIndex)
            activeFrame != null && PixelRasterizer.findContentBounds(
                listOf(activeFrame),
                state.project.width,
                state.project.height
            ) != null
        }
        ModalBottomSheet(
            onDismissRequest = { showProceduralGenSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Procedural Motion & VFX Lab",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = appendGenerated,
                        onClick = { appendGenerated = !appendGenerated },
                        label = {
                            Text(
                                text = if (appendGenerated) "Append Clip" else "Replace All",
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }

                Text("Quick Create & Shade (Offline)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF38BDF8))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            showProceduralGenSheet = false
                            showPromptForge2DDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Sprite Builder", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = {
                            showProceduralGenSheet = false
                            showPhotoPixelDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Photo / Camera", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = activeFrameHasPixels,
                        onClick = {
                            vm.applyAutoShade()
                            showProceduralGenSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("1-Tap Auto-Shade", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = {
                            vm.forgeSpriteFromPrompt(
                                prompt = "royal knight crown shield sword",
                                variationSeed = 0,
                                replaceLayer = true,
                                autoShade = true,
                                addOutline = true
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Starter Hero", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }
                }

                if (!activeFrameHasPixels) {
                    Surface(
                        color = Color(0xFF0F172A),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFF334155), RoundedCornerShape(10.dp))
                    ) {
                        Text(
                            text = "Active frame is blank. Tap Prompt → Sprite, Photo / Camera, or Starter Hero above to unlock Character Motion, Puppet, Shatter & Gear — or pick any Looping VFX below.",
                            fontSize = 11.sp,
                            color = Color(0xFFFBBF24),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                Text("Looping Pixel VFX (Instant)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProceduralVfxPreset.entries.forEach { preset ->
                        OutlinedButton(
                            onClick = {
                                vm.generateProceduralVfx(preset, appendFrames = appendGenerated)
                                showProceduralGenSheet = false
                            }
                        ) {
                            Text("${preset.label} (${preset.frameCount}f)", fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                Text(
                    text = if (activeFrameHasPixels) "Character Motion from Active Frame" else "Character Motion (Needs Sprite)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFCBD5E1)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProceduralMotionPreset.entries.forEach { preset ->
                        Button(
                            enabled = activeFrameHasPixels,
                            onClick = {
                                vm.generateProceduralMotion(preset, appendFrames = appendGenerated)
                                showProceduralGenSheet = false
                            }
                        ) {
                            Text(preset.label, fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                Text("Action Tween & Directional Smear", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                OutlinedButton(
                    enabled = state.project.frames.size >= 2,
                    onClick = {
                        vm.generateTweenToNextFrame(steps = 2)
                        showProceduralGenSheet = false
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Insert +2 In-Between Frames → Next Key", fontSize = 11.sp)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SmearDirection.entries.forEach { dir ->
                        OutlinedButton(
                            enabled = activeFrameHasPixels,
                            onClick = {
                                vm.generateSmearFrame(dir)
                                showProceduralGenSheet = false
                            }
                        ) {
                            Text(dir.label, fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                Text("Finger-Path Puppet Choreographer", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF38BDF8))
                Button(
                    enabled = activeFrameHasPixels,
                    onClick = {
                        puppetAppendMode = appendGenerated
                        showProceduralGenSheet = false
                        showFingerPuppetDialog = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Draw Motion Path with Finger → Auto Keyframes", fontSize = 11.sp)
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                Text("Destructible Shatter & Break Physics Lab", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFFCA5A5))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShatterStyle.entries.forEach { style ->
                        OutlinedButton(
                            enabled = activeFrameHasPixels,
                            onClick = {
                                vm.generateShatterAnimation(style, appendFrames = appendGenerated)
                                showProceduralGenSheet = false
                            }
                        ) {
                            Text(style.label, fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                var selGene by remember { mutableStateOf(FactionColorGene.ROYAL_GOLD) }
                var selHead by remember { mutableStateOf(GearHeadPreset.CROWN) }
                var selWeapon by remember { mutableStateOf(GearWeaponPreset.SWORD) }
                Text("Swap-Gear Genetics Forge (Socket-Aligned)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFFACC15))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FactionColorGene.entries.forEach { gene ->
                        FilterChip(
                            selected = selGene == gene,
                            onClick = { selGene = gene },
                            label = { Text(gene.label, fontSize = 10.sp, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GearHeadPreset.entries.forEach { h ->
                        FilterChip(
                            selected = selHead == h,
                            onClick = { selHead = h },
                            label = { Text(h.label, fontSize = 10.sp, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GearWeaponPreset.entries.forEach { w ->
                        FilterChip(
                            selected = selWeapon == w,
                            onClick = { selWeapon = w },
                            label = { Text(w.label, fontSize = 10.sp, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = activeFrameHasPixels,
                        onClick = {
                            vm.applySwapGearVariant(selGene, selHead, selWeapon, appendFrames = appendGenerated)
                            showProceduralGenSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Spawn Variant", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }
                    Button(
                        enabled = activeFrameHasPixels,
                        onClick = {
                            vm.generateSwapGearSquad(appendFrames = appendGenerated)
                            showProceduralGenSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("1-Tap 5 Squad", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }

    if (showCustomRotDialog) {
        var customAngle by remember { mutableStateOf(30f) }
        AlertDialog(
            onDismissRequest = { showCustomRotDialog = false },
            title = { Text("RotSprite Edge-Preserving Rotate", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Angle step: ${customAngle.roundToInt()}° (Scale2× 4× supersampled)",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF38BDF8)
                    )
                    Slider(
                        value = customAngle,
                        onValueChange = { customAngle = it },
                        valueRange = -180f..180f
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(-45, -30, -15, 15, 30, 45).forEach { deg ->
                            FilterChip(
                                selected = customAngle.roundToInt() == deg,
                                onClick = { customAngle = deg.toFloat() },
                                label = { Text("${if (deg > 0) "+" else ""}${deg}°", fontSize = 11.sp) }
                            )
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomRotDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.rotateSelectionRotSprite(customAngle)
                        showCustomRotDialog = false
                    }
                ) {
                    Text("Rotate")
                }
            }
        )
    }

    if (showGesturesDialog) {
        AlertDialog(
            onDismissRequest = { showGesturesDialog = false },
            title = { Text("Touch, S Pen & Studio Guide", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• 1-Finger / S Pen Drag (2D): Draw, Line/Rect/Circle preview, Select marquee, Fill, or Move.", fontSize = 13.sp)
                    Text("• S Pen Air Hover (2D / 3D): Hover above screen to preview pixel brush or target voxel face.", fontSize = 13.sp)
                    Text("• S Pen Side Button & Tail Eraser: Hold barrel button to Temp Erase, Color Pick, or Pan (customizable in Studio Preferences). Flipped stylus tail erases automatically.", fontSize = 13.sp)
                    Text("• S Pen Pen Lock & Palm Rejection: Turn on 'S Pen Only Draw' so fingers pan & pinch without accidental marks.", fontSize = 13.sp)
                    Text("• Pinch / 2-Finger Drag (2D / 3D): Smooth zoom & pan canvas or 3D camera.", fontSize = 13.sp)
                    Text("• 2-Finger Quick Tap (2D): Instant haptic Undo.", fontSize = 13.sp)
                    Text("• Hold Any Tool (2D / 3D): Open Brush, Shape, Stamp, Symmetry & Camera settings.", fontSize = 13.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { showGesturesDialog = false }) {
                    Text("Got It")
                }
            }
        )
    }

    toolSettingsTarget?.let { tool ->
        AlertDialog(
            onDismissRequest = { toolSettingsTarget = null },
            title = {
                Text(
                    text = when (tool) {
                        CanvasTool.PENCIL -> "Brush / Draw Settings"
                        CanvasTool.ERASER -> "Eraser Settings"
                        CanvasTool.DITHER -> "Dither Brush Settings"
                        CanvasTool.SHADE -> "Shade Brush Settings"
                        CanvasTool.STAMP -> "Stamp Tool Settings"
                        CanvasTool.LINE -> "Line Tool Settings"
                        CanvasTool.RECT -> "Rectangle Tool Settings"
                        CanvasTool.CIRCLE -> "Circle Tool Settings"
                        CanvasTool.BUCKET -> "Paint Bucket Settings"
                        CanvasTool.EYEDROPPER -> "Color Sampler Settings"
                        CanvasTool.SELECT -> "Selection Tool Settings"
                        CanvasTool.MOVE -> "Move Layer Settings"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (tool in listOf(
                            CanvasTool.PENCIL,
                            CanvasTool.ERASER,
                            CanvasTool.DITHER,
                            CanvasTool.SHADE,
                            CanvasTool.LINE,
                            CanvasTool.RECT,
                            CanvasTool.CIRCLE
                        )
                    ) {
                        Text(
                            text = "Stroke Size: ${state.brushSize}px",
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF38BDF8),
                            fontWeight = FontWeight.SemiBold
                        )
                        Slider(
                            value = state.brushSize.toFloat(),
                            onValueChange = { vm.setBrushSize(it.roundToInt()) },
                            valueRange = 1f..6f,
                            steps = 4
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(1, 2, 3, 4, 5, 6).forEach { sz ->
                                FilterChip(
                                    selected = state.brushSize == sz,
                                    onClick = { vm.setBrushSize(sz) },
                                    label = { Text("${sz}px", fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    if (tool == CanvasTool.PENCIL || tool == CanvasTool.ERASER) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = state.pixelPerfectEnabled,
                                onClick = vm::togglePixelPerfect,
                                label = {
                                    Text(
                                        if (state.pixelPerfectEnabled) "Pixel-Perfect: ON" else "Pixel-Perfect: OFF",
                                        fontSize = 11.sp
                                    )
                                }
                            )
                            FilterChip(
                                selected = state.preferences.stylusPressureSize,
                                onClick = { vm.updatePreferences { it.copy(stylusPressureSize = !it.stylusPressureSize) } },
                                label = { Text("S Pen Pressure", fontSize = 11.sp) }
                            )
                            FilterChip(
                                selected = state.preferences.stylusOnlyDraw,
                                onClick = { vm.updatePreferences { it.copy(stylusOnlyDraw = !it.stylusOnlyDraw) } },
                                label = { Text("S Pen Only", fontSize = 11.sp) }
                            )
                        }
                    }

                    if (tool == CanvasTool.SHADE) {
                        Text("Shading Mode", fontSize = 12.sp, color = Color(0xFF94A3B8))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = state.shadeDirection == ShadeDirection.LIGHTEN,
                                onClick = { if (state.shadeDirection != ShadeDirection.LIGHTEN) vm.toggleShadeDirection() },
                                label = { Text("Highlight (+)", fontSize = 11.sp) }
                            )
                            FilterChip(
                                selected = state.shadeDirection == ShadeDirection.DARKEN,
                                onClick = { if (state.shadeDirection != ShadeDirection.DARKEN) vm.toggleShadeDirection() },
                                label = { Text("Shadow (−)", fontSize = 11.sp) }
                            )
                        }
                    }

                    if (tool == CanvasTool.RECT || tool == CanvasTool.CIRCLE) {
                        FilterChip(
                            selected = state.shapeFilled,
                            onClick = vm::toggleShapeFilled,
                            label = { Text(if (state.shapeFilled) "Fill Mode: Solid Shape" else "Fill Mode: Outline", fontSize = 11.sp) }
                        )
                    }

                    if (tool == CanvasTool.STAMP) {
                        Text("Stamp Preset", fontSize = 12.sp, color = Color(0xFF94A3B8))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            BuiltInPixelStamp.entries.forEach { preset ->
                                FilterChip(
                                    selected = state.activeStampLabel == preset.label,
                                    onClick = { vm.selectBuiltInStamp(preset) },
                                    label = { Text(preset.label, fontSize = 11.sp) }
                                )
                            }
                            if (state.hasCustomStamp) {
                                FilterChip(
                                    selected = state.activeStampLabel.startsWith("Custom"),
                                    onClick = vm::activateCustomStamp,
                                    label = { Text(state.activeStampLabel, fontSize = 11.sp) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = vm::saveSelectionAsStamp, modifier = Modifier.weight(1f)) {
                                Text("From Selection", fontSize = 11.sp)
                            }
                            OutlinedButton(onClick = vm::flipStampHorizontal, modifier = Modifier.weight(1f)) {
                                Text("Flip H", fontSize = 11.sp)
                            }
                        }
                    }

                    if (tool == CanvasTool.SELECT || tool == CanvasTool.MOVE) {
                        Text("Canvas Alignment & Selection", fontSize = 12.sp, color = Color(0xFF94A3B8))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(selected = false, onClick = vm::copySelection, label = { Text("Copy", fontSize = 11.sp) })
                            FilterChip(selected = false, onClick = vm::cutSelection, label = { Text("Cut", fontSize = 11.sp) })
                            FilterChip(selected = false, enabled = state.hasClipboard, onClick = vm::pasteClipboard, label = { Text("Paste", fontSize = 11.sp) })
                            FilterChip(selected = false, onClick = vm::flipSelectionHorizontal, label = { Text("Flip H", fontSize = 11.sp) })
                            FilterChip(selected = false, onClick = vm::flipSelectionVertical, label = { Text("Flip V", fontSize = 11.sp) })
                            FilterChip(selected = false, onClick = vm::rotateSelection90Cw, label = { Text("Rot 90°", fontSize = 11.sp) })
                            FilterChip(
                                selected = false,
                                onClick = {
                                    toolSettingsTarget = null
                                    showCustomRotDialog = true
                                },
                                label = { Text("RotSprite…", fontSize = 11.sp) }
                            )
                        }
                    }

                    if (tool != CanvasTool.ERASER && tool != CanvasTool.SELECT && tool != CanvasTool.MOVE) {
                        Text("Active Color Sliding Bar", fontSize = 12.sp, color = Color(0xFF94A3B8))
                        StudioColorSlidingPanel(
                            activeColorArgb = state.activeColor,
                            palette = state.project.palette,
                            onSelectColor = vm::selectColor,
                            reversePaletteLayout = state.preferences.leftHandedLayout
                        )
                    }

                    Text("Symmetry & Canvas Wrap", fontSize = 12.sp, color = Color(0xFF94A3B8))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SymmetryAxis.entries.forEach { axis ->
                            FilterChip(
                                selected = state.symmetry == axis,
                                onClick = { vm.setSymmetry(axis) },
                                label = { Text(axis.name, fontSize = 11.sp) }
                            )
                        }
                        FilterChip(
                            selected = state.tileModeEnabled,
                            onClick = vm::toggleTileMode,
                            label = { Text("Tile 3×3", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = state.showGrid,
                            onClick = vm::toggleGrid,
                            label = { Text("Grid", fontSize = 11.sp) }
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        toolSettingsTarget = null
                        showColorPicker = true
                    }
                ) {
                    Text("HSV / Hex")
                }
            },
            confirmButton = {
                Button(onClick = { toolSettingsTarget = null }) {
                    Text("Done")
                }
            }
        )
    }

    if (symSettingsOpen) {
        AlertDialog(
            onDismissRequest = { symSettingsOpen = false },
            title = { Text("Symmetry & Canvas Guides", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Mirror Axis", fontSize = 12.sp, color = Color(0xFF94A3B8))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SymmetryAxis.entries.forEach { axis ->
                            FilterChip(
                                selected = state.symmetry == axis,
                                onClick = { vm.setSymmetry(axis) },
                                label = { Text(axis.name, fontSize = 11.sp) }
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(selected = state.showGrid, onClick = vm::toggleGrid, label = { Text("Pixel Grid", fontSize = 11.sp) })
                        FilterChip(selected = state.showCenterGuides, onClick = vm::toggleCenterGuides, label = { Text("Center Crosshair", fontSize = 11.sp) })
                        FilterChip(selected = state.tileModeEnabled, onClick = vm::toggleTileMode, label = { Text("Tile Wrap 3×3", fontSize = 11.sp) })
                    }
                }
            },
            confirmButton = {
                Button(onClick = { symSettingsOpen = false }) { Text("Done") }
            }
        )
    }

    if (showDepthSculptDialog) {
        AlertDialog(
            onDismissRequest = { showDepthSculptDialog = false },
            title = { Text("Pixel-to-Voxel Depth Sculptor", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Inflates 2D pixel silhouettes into volumetric 3D voxels using Chamfer distance fields + highlight relief.",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )
                    Text("Sculpt Profile", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCBD5E1))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DepthSculptProfile.entries.forEach { prof ->
                            FilterChip(
                                selected = sculptProfile == prof,
                                onClick = { sculptProfile = prof },
                                label = { Text(prof.label, fontSize = 11.sp) }
                            )
                        }
                    }
                    Text(
                        text = sculptProfile.summary,
                        fontSize = 10.sp,
                        color = Color(0xFF38BDF8)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Peak Extrusion Depth", fontSize = 11.sp, color = Color(0xFFCBD5E1))
                        Text("${sculptDepth} vox", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF38BDF8))
                    }
                    Slider(
                        value = sculptDepth.toFloat(),
                        onValueChange = { sculptDepth = it.roundToInt().coerceIn(2, 10) },
                        valueRange = 2f..10f,
                        steps = 7
                    )
                    FilterChip(
                        selected = sculptSymmetricZ,
                        onClick = { sculptSymmetricZ = !sculptSymmetricZ },
                        label = { Text(if (sculptSymmetricZ) "Mirror Front & Back (Symmetric Z)" else "Flat Back Side", fontSize = 11.sp) }
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDepthSculptDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDepthSculptDialog = false
                        if (vm.extrudeActiveFrameTo3D(profile = sculptProfile, maxDepth = sculptDepth, symmetricZ = sculptSymmetricZ)) {
                            onSwitchMode(StudioRoutes.MODEL_3D)
                        }
                    }
                ) {
                    Text("Sculpt to 3D")
                }
            }
        )
    }

    if (showFingerPuppetDialog) {
        val pathPoints = remember { mutableStateListOf<Pair<Float, Float>>() }
        var puppetFrames by remember { mutableIntStateOf(6) }
        var puppetSquash by remember { mutableStateOf(true) }
        var puppetSmear by remember { mutableStateOf(true) }
        var puppetSfx by remember { mutableStateOf(true) }
        val previewBmp = remember(state.compositeBitmap, state.revisionTick) { state.compositeBitmap.asImageBitmap() }

        AlertDialog(
            onDismissRequest = { showFingerPuppetDialog = false },
            title = { Text("Finger-Path Puppet Studio", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Drag one smooth motion path (jump arc, dash curve, or hover wave) across the pad:",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF070C18))
                            .border(1.5.dp, Color(0xFF38BDF8).copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    ) {
                        Image(
                            bitmap = previewBmp,
                            contentDescription = "Sprite guide",
                            filterQuality = FilterQuality.None,
                            contentScale = ContentScale.Fit,
                            alpha = 0.45f,
                            modifier = Modifier.size(92.dp)
                        )
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { off ->
                                            pathPoints.clear()
                                            pathPoints += (off.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) to
                                                (off.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        }
                                    ) { change, _ ->
                                        change.consume()
                                        val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        val ny = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        val last = pathPoints.lastOrNull()
                                        if (last == null || kotlin.math.hypot(nx - last.first, ny - last.second) > 0.015f) {
                                            pathPoints += nx to ny
                                        }
                                    }
                                }
                        ) {
                            drawLine(Color(0x2894A3B8), Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1f)
                            drawLine(Color(0x2894A3B8), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1f)
                            if (pathPoints.size >= 2) {
                                val strokePath = Path().apply {
                                    moveTo(pathPoints.first().first * size.width, pathPoints.first().second * size.height)
                                    for (i in 1 until pathPoints.size) {
                                        lineTo(pathPoints[i].first * size.width, pathPoints[i].second * size.height)
                                    }
                                }
                                drawPath(
                                    path = strokePath,
                                    color = Color(0xFF38BDF8),
                                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawCircle(
                                    color = Color(0xFF34D399),
                                    radius = 5.dp.toPx(),
                                    center = Offset(pathPoints.first().first * size.width, pathPoints.first().second * size.height)
                                )
                                drawCircle(
                                    color = Color(0xFFFACC15),
                                    radius = 5.dp.toPx(),
                                    center = Offset(pathPoints.last().first * size.width, pathPoints.last().second * size.height)
                                )
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(4, 6, 8).forEach { cnt ->
                            FilterChip(
                                selected = puppetFrames == cnt,
                                onClick = { puppetFrames = cnt },
                                label = { Text("${cnt}f", fontSize = 10.sp) }
                            )
                        }
                        FilterChip(
                            selected = puppetSquash,
                            onClick = { puppetSquash = !puppetSquash },
                            label = { Text("Squash", fontSize = 10.sp) }
                        )
                        FilterChip(
                            selected = puppetSmear,
                            onClick = { puppetSmear = !puppetSmear },
                            label = { Text("Smear", fontSize = 10.sp) }
                        )
                        FilterChip(
                            selected = puppetSfx,
                            onClick = { puppetSfx = !puppetSfx },
                            label = { Text("Auto SFX", fontSize = 10.sp) }
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { pathPoints.clear() }) { Text("Clear Path") }
            },
            confirmButton = {
                Button(
                    enabled = pathPoints.size >= 2,
                    onClick = {
                        vm.choreographFingerPath(
                            rawPathNormalized = pathPoints.toList(),
                            frameCount = puppetFrames,
                            squashStretch = puppetSquash,
                            addSmearTrail = puppetSmear,
                            autoAttachSfx = puppetSfx,
                            appendFrames = puppetAppendMode
                        )
                        showFingerPuppetDialog = false
                    }
                ) {
                    Text("Choreograph")
                }
            }
        )
    }

    if (showPhotoPixelDialog) {
        AlertDialog(
            onDismissRequest = { showPhotoPixelDialog = false },
            properties = DialogProperties(dismissOnClickOutside = false),
            title = {
                Text(
                    "Photo & Sketch to Pixel",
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
                        prefs = state.preferences,
                        showDepthModelSlot = false,
                        onFeedback = { msg ->
                            uiScope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PhotoPixelMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedPhotoConfig.mode == mode,
                                onClick = { selectedPhotoConfig = selectedPhotoConfig.copy(mode = mode) },
                                label = { Text(mode.label, fontSize = 10.sp) }
                            )
                        }
                    }
                    Text(
                        text = selectedPhotoConfig.mode.hint,
                        fontSize = 11.sp,
                        color = Color(0xFF38BDF8)
                    )
                    if (selectedPhotoConfig.mode != PhotoPixelMode.SKETCH_LINEART && !selectedPhotoConfig.trueColorMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("2×2 Bayer Dither", fontSize = 11.sp, color = Color(0xFFCBD5E1))
                            Text(
                                "${(selectedPhotoConfig.ditherStrength * 100).roundToInt()}%",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF38BDF8)
                            )
                        }
                        Slider(
                            value = selectedPhotoConfig.ditherStrength,
                            onValueChange = { selectedPhotoConfig = selectedPhotoConfig.copy(ditherStrength = it) },
                            valueRange = 0f..0.60f
                        )
                    } else if (selectedPhotoConfig.mode != PhotoPixelMode.SKETCH_LINEART && selectedPhotoConfig.trueColorMode) {
                        Text(
                            text = "True Color active — full 24-bit RGB preserves natural skin, iris & eye highlights.",
                            fontSize = 10.sp,
                            color = Color(0xFF38BDF8)
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (selectedPhotoConfig.mode != PhotoPixelMode.SKETCH_LINEART) {
                            FilterChip(
                                selected = selectedPhotoConfig.preserveFineDetails,
                                onClick = {
                                    selectedPhotoConfig = selectedPhotoConfig.copy(
                                        preserveFineDetails = !selectedPhotoConfig.preserveFineDetails
                                    )
                                },
                                label = { Text("Fine Detail (Eyes)", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = selectedPhotoConfig.trueColorMode && !selectedPhotoConfig.lockToActivePalette,
                                onClick = {
                                    val nextTrueColor = !(selectedPhotoConfig.trueColorMode && !selectedPhotoConfig.lockToActivePalette)
                                    selectedPhotoConfig = selectedPhotoConfig.copy(
                                        trueColorMode = nextTrueColor,
                                        lockToActivePalette = if (nextTrueColor) false else selectedPhotoConfig.lockToActivePalette
                                    )
                                },
                                label = { Text("True Color", fontSize = 10.sp) }
                            )
                        }
                        FilterChip(
                            selected = selectedPhotoConfig.lockToActivePalette,
                            onClick = {
                                val nextLock = !selectedPhotoConfig.lockToActivePalette
                                selectedPhotoConfig = selectedPhotoConfig.copy(
                                    lockToActivePalette = nextLock,
                                    trueColorMode = if (nextLock) false else selectedPhotoConfig.trueColorMode
                                )
                            },
                            label = { Text("Lock Active Palette", fontSize = 10.sp) }
                        )
                        if (selectedPhotoConfig.mode == PhotoPixelMode.PHOTO_SPRITE) {
                            FilterChip(
                                selected = selectedPhotoConfig.addChromaticOutline,
                                onClick = {
                                    selectedPhotoConfig = selectedPhotoConfig.copy(
                                        addChromaticOutline = !selectedPhotoConfig.addChromaticOutline
                                    )
                                },
                                label = { Text("Chromatic Outline", fontSize = 10.sp) }
                            )
                        }
                        FilterChip(
                            selected = photoReplaceLayer,
                            onClick = { photoReplaceLayer = !photoReplaceLayer },
                            label = { Text(if (photoReplaceLayer) "Replace Layer" else "Overlay", fontSize = 10.sp) }
                        )
                    }
                    Text("Sprite Detail / Resolution", fontSize = 11.sp, color = Color(0xFFCBD5E1))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val sizeOptions: List<Pair<Int?, String>> = listOf(
                            null to "Canvas (${state.project.width}×${state.project.height})",
                            48 to "48×48",
                            64 to "64×64 (Detail)",
                            96 to "96×96 (HD)",
                            128 to "128×128 (Ultra)"
                        )
                        sizeOptions.forEach { (sizeVal, sizeLabel) ->
                            FilterChip(
                                selected = photoTargetSize == sizeVal,
                                onClick = { photoTargetSize = sizeVal },
                                label = { Text(sizeLabel, fontSize = 10.sp) }
                            )
                        }
                    }
                    val resolvedOutW = photoTargetSize ?: state.project.width
                    val resolvedOutH = photoTargetSize ?: state.project.height
                    Text(
                        text = if (photoTargetSize != null && (resolvedOutW != state.project.width || resolvedOutH != state.project.height)) {
                            "Resizes canvas to ${resolvedOutW}×${resolvedOutH}px. Tip: 96×96 or 128×128 + Fine Detail + True Color keeps eyes sharpest."
                        } else {
                            "Outputs crisp ${resolvedOutW}×${resolvedOutH}px onto active layer. Tip: 96×96 or 128×128 + Fine Detail keeps eyes sharpest."
                        },
                        fontSize = 10.sp,
                        color = Color(0xFF94A3B8)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                showPhotoPixelDialog = false
                                photoToPixelLauncher.launch("image/*")
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Gallery", fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = {
                                showPhotoPixelDialog = false
                                runCatching {
                                    val snapDir = File(context.cacheDir, "camera_snap").apply { mkdirs() }
                                    snapDir.listFiles()?.forEach { oldFile ->
                                        if (System.currentTimeMillis() - oldFile.lastModified() > 600_000L) {
                                            oldFile.delete()
                                        }
                                    }
                                    val snapFile = File(snapDir, "snap_${System.currentTimeMillis()}.jpg")
                                    val contentUri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        snapFile
                                    )
                                    pendingCameraUriStr = contentUri.toString()
                                    takeCameraSnapLauncher.launch(contentUri)
                                }.onFailure { err ->
                                    pendingCameraUriStr = null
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
                TextButton(onClick = { showPhotoPixelDialog = false }) { Text("Close") }
            }
        )
    }

    if (showOverflowMenu) {
        val menuSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var selectedMenuCategory by rememberSaveable { mutableIntStateOf(0) }
        val menuCategories = listOf("Create", "Canvas", "FX", "Export", "Prefs")
        ModalBottomSheet(
            onDismissRequest = { showOverflowMenu = false },
            sheetState = menuSheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("2D Studio Menu", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                    TextButton(
                        onClick = { showOverflowMenu = false },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) { Text("Close") }
                }

                // 4 Quick Access Actions (short labels so nothing ever clips)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioQuickTile(
                        icon = Icons.Default.CreateNewFolder,
                        label = "Projects",
                        tint = Color(0xFF38BDF8),
                        onClick = {
                            showOverflowMenu = false
                            vm.refreshSavedProjects()
                            showProjectsSheet = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                    StudioQuickTile(
                        icon = Icons.Default.AutoAwesome,
                        label = "Builder",
                        tint = Color(0xFFA78BFA),
                        onClick = {
                            showOverflowMenu = false
                            showPromptForge2DDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                    StudioQuickTile(
                        icon = Icons.Default.AddAPhoto,
                        label = "Photo",
                        tint = Color(0xFF34D399),
                        onClick = {
                            showOverflowMenu = false
                            showPhotoPixelDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                    StudioQuickTile(
                        icon = Icons.Default.PlayArrow,
                        label = "Playtest",
                        tint = Color(0xFFFBBF24),
                        onClick = {
                            showOverflowMenu = false
                            if (vm.sendSpriteToTestStage()) {
                                onSwitchMode(StudioRoutes.TILEMAP)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Category Tab Selector (keeps menu compact instead of one big wall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF090D16))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    menuCategories.forEachIndexed { idx, catLabel ->
                        val active = selectedMenuCategory == idx
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) Color(0xFF0284C7) else Color.Transparent)
                                .clickable { selectedMenuCategory = idx }
                                .padding(vertical = 8.dp, horizontal = 2.dp)
                        ) {
                            Text(
                                text = catLabel,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.White else Color(0xFF94A3B8),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0F172A))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                ) {
                    when (selectedMenuCategory) {
                        0 -> { // Create
                            StudioMenuRow(
                                icon = Icons.Default.AutoAwesome,
                                title = "Sprite Builder (Shapes & Parts)",
                                badge = "OFFLINE",
                                onClick = {
                                    showOverflowMenu = false
                                    showPromptForge2DDialog = true
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.AddAPhoto,
                                title = "Photo & Sketch to Pixel",
                                onClick = {
                                    showOverflowMenu = false
                                    showPhotoPixelDialog = true
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.ViewModule,
                                title = "Import & Slice PNG Sheet",
                                onClick = {
                                    showOverflowMenu = false
                                    importSpriteSheetLauncher.launch(arrayOf("image/*"))
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.ViewInAr,
                                title = "Send Frame to 3D (Depth Sculptor)",
                                onClick = {
                                    showOverflowMenu = false
                                    showDepthSculptDialog = true
                                }
                            )
                        }

                        1 -> { // Canvas
                            StudioMenuRow(
                                icon = Icons.Default.GridOn,
                                title = "Pixel Grid",
                                badge = if (state.showGrid) "ON" else "OFF",
                                onClick = {
                                    showOverflowMenu = false
                                    vm.toggleGrid()
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.GridView,
                                title = "Tile Wrap 3×3",
                                badge = if (state.tileModeEnabled) "ON" else "OFF",
                                onClick = {
                                    showOverflowMenu = false
                                    vm.toggleTileMode()
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.GridView,
                                title = "Live 3×3 Tile Preview",
                                onClick = {
                                    showOverflowMenu = false
                                    showTilePreviewDialog = true
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.CenterFocusStrong,
                                title = "Center Crosshair",
                                badge = if (state.showCenterGuides) "ON" else "OFF",
                                onClick = {
                                    showOverflowMenu = false
                                    vm.toggleCenterGuides()
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.Wallpaper,
                                title = "Reference Trace Overlay",
                                badge = if (state.referenceBitmap != null) "ACTIVE" else null,
                                onClick = {
                                    showOverflowMenu = false
                                    showReferenceSheet = true
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.Crop,
                                title = "Resize & Trim Canvas",
                                onClick = {
                                    showOverflowMenu = false
                                    showResizeSheet = true
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.CropSquare,
                                title = "Pivot, Sockets & Hitboxes",
                                onClick = {
                                    showOverflowMenu = false
                                    showRigBoundsSheet = true
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.CenterFocusStrong,
                                title = "Reset Canvas Zoom",
                                onClick = {
                                    showOverflowMenu = false
                                    vm.requestResetZoom()
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.ViewInAr,
                                title = "Send Frame to 3D",
                                onClick = {
                                    showOverflowMenu = false
                                    showDepthSculptDialog = true
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.DeleteOutline,
                                title = "Clear Active Layer",
                                onClick = {
                                    showOverflowMenu = false
                                    vm.clearActiveFrame()
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.DeleteOutline,
                                title = "Clear All Work",
                                badge = "RESET",
                                onClick = {
                                    showOverflowMenu = false
                                    showClearWorkConfirm = true
                                }
                            )
                        }

                        2 -> { // FX
                            StudioMenuRow(
                                icon = Icons.Default.AutoFixHigh,
                                title = "Shading & Cleanup FX",
                                onClick = {
                                    showOverflowMenu = false
                                    showCleanupFxSheet = true
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.AutoAwesome,
                                title = "Motion & VFX Generator",
                                onClick = {
                                    showOverflowMenu = false
                                    showProceduralGenSheet = true
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.SwapHoriz,
                                title = "Color Replace & Palette Sort",
                                onClick = {
                                    showOverflowMenu = false
                                    showPaletteToolsSheet = true
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.BorderOuter,
                                title = "1px Pixel Outline",
                                onClick = {
                                    showOverflowMenu = false
                                    vm.applyPixelOutline(useActiveColor = false)
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.Palette,
                                title = "Snap Layer to Palette",
                                onClick = {
                                    showOverflowMenu = false
                                    vm.remapLayerToPalette()
                                }
                            )
                        }

                        3 -> { // Export
                            StudioMenuRow(
                                icon = Icons.Default.ViewModule,
                                title = "Export Preview & Timing",
                                onClick = {
                                    showOverflowMenu = false
                                    showSheetInspector = true
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.FolderOpen,
                                title = "Import .spx2d / ZIP",
                                onClick = {
                                    showOverflowMenu = false
                                    importProjectLauncher.launch(arrayOf("*/*"))
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.Archive,
                                title = "Export ZIP (${state.exportFormat.label})",
                                onClick = {
                                    showOverflowMenu = false
                                    exportZipLauncher.launch("${state.project.name}.zip")
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.Gif,
                                title = "Export Animated GIF",
                                onClick = {
                                    showOverflowMenu = false
                                    exportGifLauncher.launch("${state.project.name}.gif")
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.Image,
                                title = "Export Sprite Strip PNG",
                                onClick = {
                                    showOverflowMenu = false
                                    exportStripLauncher.launch("${state.project.name}_strip.png")
                                }
                            )
                        }

                        else -> { // Prefs
                            StudioMenuRow(
                                icon = Icons.Default.Tune,
                                title = "Studio Preferences (S Pen & Canvas)",
                                onClick = {
                                    showOverflowMenu = false
                                    showPreferencesSheet = true
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.HelpOutline,
                                title = "Touch & S Pen Gestures Guide",
                                onClick = {
                                    showOverflowMenu = false
                                    showGesturesDialog = true
                                }
                            )
                            HorizontalDivider(color = Color(0xFF1E293B))
                            StudioMenuRow(
                                icon = Icons.Default.PlayArrow,
                                title = "Send Sprite to Tilemap Playtest",
                                onClick = {
                                    showOverflowMenu = false
                                    if (vm.sendSpriteToTestStage()) {
                                        onSwitchMode(StudioRoutes.TILEMAP)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearWorkConfirm) {
        AlertDialog(
            onDismissRequest = { showClearWorkConfirm = false },
            containerColor = Color(0xFF0F172A),
            titleContentColor = Color(0xFFF8FAFC),
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Clear all work?", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Text(
                    "This clears all ${state.project.frames.size} frame(s) and layers in ${state.project.name} back to a blank ${state.project.width}×${state.project.height} canvas.",
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearWorkConfirm = false
                        vm.clearAllWork()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEF4444),
                        contentColor = Color.White
                    )
                ) {
                    Text("Clear All", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearWorkConfirm = false }) {
                    Text("Cancel", fontSize = 12.sp)
                }
            }
        )
    }

    if (showPromptForge2DDialog) {
        var forgePrompt by remember { mutableStateOf(OfflinePromptForgeEngine.SAMPLE_PROMPTS.first()) }
        var forgeSeed by remember { mutableIntStateOf(0) }
        var replaceActiveLayer by remember { mutableStateOf(true) }
        var autoShadePreview by remember { mutableStateOf(true) }
        var addOutlinePreview by remember { mutableStateOf(true) }
        val previewW = state.project.width.coerceIn(16, 64)
        val previewH = state.project.height.coerceIn(16, 64)
        val previewData = remember(forgePrompt, forgeSeed, autoShadePreview, addOutlinePreview, previewW, previewH) {
            val forged = OfflinePromptForgeEngine.forgeFromPrompt(forgePrompt, forgeSeed)
            val px = OfflinePromptForgeEngine.projectVoxelsTo2DSprite(forged, previewW, previewH)
            if (autoShadePreview) {
                val sd = AutoShadeEngine.generateAutoShadeDeltas(
                    pixels = px,
                    width = previewW,
                    height = previewH,
                    lightAngle = AutoShadeLightAngle.TOP_LEFT,
                    intensity = 0.6f,
                    addRimHighlight = true,
                    ditherTransition = true,
                    palette = forged.palette,
                    lockToPalette = false
                )
                for (d in sd) px[d.index] = d.newColor
            }
            if (addOutlinePreview) {
                val od = PixelRasterizer.generateChromaticOutline(px, previewW, previewH)
                for (d in od) px[d.index] = d.newColor
            }
            val bmp = Bitmap.createBitmap(px, previewW, previewH, Bitmap.Config.ARGB_8888)
            forged to bmp
        }
        val activeTokens = remember(forgePrompt) {
            forgePrompt.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }.toSet()
        }
        AlertDialog(
            onDismissRequest = { showPromptForge2DDialog = false },
            properties = DialogProperties(dismissOnClickOutside = false),
            title = {
                Text(
                    "Sprite Builder (Offline)",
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
                        Image(
                            bitmap = previewData.second.asImageBitmap(),
                            contentDescription = "Live Sprite Preview",
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF090D16))
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = previewData.first.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = "${previewData.first.theme.label} · ${previewData.first.archetype.label}",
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
                        text = "Built-in offline shapes (not AI). Combine a shape, color, and gear. For anything else, use Photo & Custom Server.",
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
                        placeholder = { Text("e.g. princess pink wings", fontSize = 11.sp) },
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
                    if (!previewData.first.matchedBuiltInShape && forgePrompt.isNotBlank()) {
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
                                label = { Text("+${tag}", fontSize = 10.sp, maxLines = 1) }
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
                            selected = autoShadePreview,
                            onClick = { autoShadePreview = !autoShadePreview },
                            label = { Text("Auto-Shade", fontSize = 10.sp) }
                        )
                        FilterChip(
                            selected = addOutlinePreview,
                            onClick = { addOutlinePreview = !addOutlinePreview },
                            label = { Text("Outline", fontSize = 10.sp) }
                        )
                        FilterChip(
                            selected = replaceActiveLayer,
                            onClick = { replaceActiveLayer = !replaceActiveLayer },
                            label = { Text(if (replaceActiveLayer) "Replace Layer" else "Overlay", fontSize = 10.sp) }
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPromptForge2DDialog = false },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) { Text("Cancel", maxLines = 1, softWrap = false) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.forgeSpriteFromPrompt(
                            prompt = forgePrompt,
                            variationSeed = forgeSeed,
                            replaceLayer = replaceActiveLayer,
                            autoShade = autoShadePreview,
                            addOutline = addOutlinePreview
                        )
                        showPromptForge2DDialog = false
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("Apply Sprite", maxLines = 1, softWrap = false)
                }
            }
        )
    }
}

@Composable
private fun SelectionActionChip(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) Color(0xFF1E293B) else Color(0xFF0F172A))
            .border(1.dp, if (enabled) Color(0xFF334155) else Color(0xFF1E293B), RoundedCornerShape(8.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) Color(0xFF38BDF8) else Color(0xFF475569),
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) Color.White else Color(0xFF475569)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) Color(0xFF0EA5E9).copy(alpha = 0.22f) else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onLongClick != null) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            )
            .padding(horizontal = 4.dp, vertical = 5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) Color(0xFF38BDF8) else Color(0xFF94A3B8),
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            maxLines = 1,
            color = if (active) Color(0xFF38BDF8) else Color(0xFF94A3B8)
        )
    }
}

@Composable
private fun MenuSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = Color(0xFF38BDF8),
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
private fun StudioQuickTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0F172A))
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StudioMenuRow(
    icon: ImageVector,
    title: String,
    badge: String? = null,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFF38BDF8),
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            fontSize = 13.sp,
            color = Color(0xFFE2E8F0),
            modifier = Modifier.weight(1f)
        )
        if (badge != null) {
            val badgeColor = when (badge) {
                "OFF" -> Color(0xFF64748B)
                "ON" -> Color(0xFF34D399)
                "ACTIVE" -> Color(0xFFFBBF24)
                "RESET" -> Color(0xFFF87171)
                else -> Color(0xFF38BDF8)
            }
            Text(
                text = badge,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = badgeColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
