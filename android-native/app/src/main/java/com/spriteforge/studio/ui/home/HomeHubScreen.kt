package com.spriteforge.studio.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.spriteforge.studio.domain.model.VoxelTemplates
import com.spriteforge.studio.ui.components.AboutLegalDialog
import com.spriteforge.studio.ui.navigation.StudioHeaderAction
import com.spriteforge.studio.ui.navigation.StudioModeBar
import com.spriteforge.studio.ui.navigation.StudioRoutes
import com.spriteforge.studio.ui.navigation.StudioToastBanner
import com.spriteforge.studio.ui.navigation.StudioTopHeader
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeHubScreen(
    onSwitchMode: (String) -> Unit,
    vm: HomeHubViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    var showNewSpriteDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vm.refreshDashboard()
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearMessage()
    }

    val presetTags = remember { listOf("character", "prop", "tile", "fx", "ui") }
    val q = state.searchQuery.trim().lowercase()

    val filtered2D = remember(state.projects2D, q, state.selectedTag) {
        state.projects2D.filter { item ->
            val matchQ = q.isEmpty() || item.name.lowercase().contains(q) || item.tags.any { it.contains(q) }
            val matchTag = state.selectedTag == null || state.selectedTag in item.tags
            matchQ && matchTag
        }
    }

    val filtered3D = remember(state.models3D, q, state.selectedTag) {
        state.models3D.filter { item ->
            val matchQ = q.isEmpty() || item.name.lowercase().contains(q) || item.tags.any { it.contains(q) }
            val matchTag = state.selectedTag == null || state.selectedTag in item.tags
            matchQ && matchTag
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) { StudioToastBanner(it) } },
        topBar = {
            Column {
                StudioTopHeader(
                    title = "Workspace",
                    subtitle = "${state.projects2D.size} sprites · ${state.models3D.size} voxel models",
                    actions = {
                        StudioHeaderAction(
                            icon = Icons.Default.Info,
                            contentDescription = "About, Privacy & Licenses",
                            onClick = { showAboutDialog = true }
                        )
                        StudioHeaderAction(
                            icon = Icons.Default.Refresh,
                            contentDescription = "Refresh Library",
                            onClick = vm::refreshDashboard
                        )
                    }
                )
                StudioModeBar(
                    activeRoute = StudioRoutes.HOME,
                    onSelectMode = onSwitchMode
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HubActionCard(
                            icon = Icons.Default.Add,
                            title = "New 2D",
                            subtitle = "Blank Canvas",
                            accent = Color(0xFF38BDF8),
                            onClick = { showNewSpriteDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                        HubActionCard(
                            icon = Icons.Default.Brush,
                            title = "2D Paint",
                            subtitle = "Active Sprite",
                            accent = Color(0xFF34D399),
                            onClick = { onSwitchMode(StudioRoutes.EDITOR_2D) },
                            modifier = Modifier.weight(1f)
                        )
                        HubActionCard(
                            icon = Icons.Default.ViewInAr,
                            title = "3D Voxel",
                            subtitle = "Sculpt & Rig",
                            accent = Color(0xFFA78BFA),
                            onClick = { onSwitchMode(StudioRoutes.MODEL_3D) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HubActionCard(
                            icon = Icons.Default.CameraAlt,
                            title = "Baker",
                            subtitle = "GLB → Sheet",
                            accent = Color(0xFFF59E0B),
                            onClick = { onSwitchMode(StudioRoutes.BAKER_3D) },
                            modifier = Modifier.weight(1f)
                        )
                        HubActionCard(
                            icon = Icons.Default.GridOn,
                            title = "Tilemap",
                            subtitle = "Auto & TMX",
                            accent = Color(0xFFEC4899),
                            onClick = { onSwitchMode(StudioRoutes.TILEMAP) },
                            modifier = Modifier.weight(1f)
                        )
                        HubActionCard(
                            icon = Icons.Default.Title,
                            title = "Font & UI",
                            subtitle = "BMF & 9-Slice",
                            accent = Color(0xFF22D3EE),
                            onClick = { onSwitchMode(StudioRoutes.UI_KIT) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = vm::updateSearchQuery,
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Search sprites, 3D models & #tags") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HubFilterScope.entries.forEach { scope ->
                            FilterChip(
                                selected = state.filterScope == scope,
                                onClick = { vm.selectFilterScope(scope) },
                                label = { Text(scope.label, fontSize = 11.sp) }
                            )
                        }
                        presetTags.forEach { tag ->
                            FilterChip(
                                selected = state.selectedTag == tag,
                                onClick = { vm.toggleTagFilter(tag) },
                                label = { Text("#$tag", fontSize = 10.sp) }
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "3D Starter Voxel Templates",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFCBD5E1)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VoxelTemplates.ALL, key = { it.id }) { tpl ->
                            val tplThumb = state.templateThumbnails[tpl.id]
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF0F172A))
                                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                                    .clickable {
                                        vm.load3DTemplate(tpl)
                                        onSwitchMode(StudioRoutes.MODEL_3D)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF090F1D))
                                ) {
                                    if (tplThumb != null) {
                                        val img = remember(tplThumb) { tplThumb.asImageBitmap() }
                                        Image(
                                            bitmap = img,
                                            contentDescription = tpl.name,
                                            contentScale = ContentScale.Fit,
                                            filterQuality = FilterQuality.None,
                                            modifier = Modifier.fillMaxSize().padding(2.dp)
                                        )
                                    } else {
                                        Icon(Icons.Default.ViewInAr, contentDescription = null, tint = Color(0xFFA78BFA), modifier = Modifier.size(16.dp))
                                    }
                                }
                                Column {
                                    Text(tpl.name, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Color.White)
                                    Text(
                                        text = "${tpl.gridSize}³ · ${tpl.voxels.size} voxels",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color(0xFFA78BFA)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.filterScope != HubFilterScope.MODELS_3D) {
                item {
                    HorizontalDivider(color = Color(0xFF1E293B))
                    Text(
                        text = "2D Sprite Projects (${filtered2D.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF38BDF8),
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                if (filtered2D.isEmpty()) {
                    item {
                        Text(
                            text = "No matching 2D projects saved yet.",
                            fontSize = 12.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                } else {
                    items(filtered2D, key = { "2d_${it.id}" }) { proj ->
                        Surface(
                            color = Color(0xFF0F172A),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                                .clickable {
                                    vm.open2DProject(proj.id)
                                    onSwitchMode(StudioRoutes.EDITOR_2D)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    val thumb2D = state.thumbnails2D[proj.id]
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(Color(0xFF090F1D))
                                            .border(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                                    ) {
                                        if (thumb2D != null) {
                                            val img = remember(thumb2D) { thumb2D.asImageBitmap() }
                                            Image(
                                                bitmap = img,
                                                contentDescription = proj.name,
                                                contentScale = ContentScale.Fit,
                                                filterQuality = FilterQuality.None,
                                                modifier = Modifier.fillMaxSize().padding(3.dp)
                                            )
                                        } else {
                                            Icon(
                                                Icons.Default.Brush,
                                                contentDescription = null,
                                                tint = Color(0xFF38BDF8),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Column {
                                        Text(proj.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                                        val tagsSuffix = if (proj.tags.isNotEmpty()) {
                                            " · " + proj.tags.joinToString(" ") { "#$it" }
                                        } else ""
                                        Text(
                                            text = "${proj.width}×${proj.height} · ${proj.frameCount} frame(s)$tagsSuffix",
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = Color(0xFF94A3B8)
                                        )
                                    }
                                }
                                IconButton(onClick = { vm.delete2DProject(proj.id) }) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Delete 2D Sprite",
                                        tint = Color(0xFFF87171),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.filterScope != HubFilterScope.SPRITES_2D) {
                item {
                    HorizontalDivider(color = Color(0xFF1E293B))
                    Text(
                        text = "3D Voxel Models (${filtered3D.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFA78BFA),
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                if (filtered3D.isEmpty()) {
                    item {
                        Text(
                            text = "No matching 3D voxel models saved yet.",
                            fontSize = 12.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                } else {
                    items(filtered3D, key = { "3d_${it.id}" }) { model ->
                        Surface(
                            color = Color(0xFF0F172A),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                                .clickable {
                                    vm.open3DModel(model.id)
                                    onSwitchMode(StudioRoutes.MODEL_3D)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    val thumb3D = state.thumbnails3D[model.id]
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(Color(0xFF090F1D))
                                            .border(1.dp, Color(0xFFA78BFA).copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                                    ) {
                                        if (thumb3D != null) {
                                            val img = remember(thumb3D) { thumb3D.asImageBitmap() }
                                            Image(
                                                bitmap = img,
                                                contentDescription = model.name,
                                                contentScale = ContentScale.Fit,
                                                filterQuality = FilterQuality.None,
                                                modifier = Modifier.fillMaxSize().padding(3.dp)
                                            )
                                        } else {
                                            Icon(
                                                Icons.Default.ViewInAr,
                                                contentDescription = null,
                                                tint = Color(0xFFA78BFA),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Column {
                                        Text(model.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                                        val tagsSuffix = if (model.tags.isNotEmpty()) {
                                            " · " + model.tags.joinToString(" ") { "#$it" }
                                        } else ""
                                        Text(
                                            text = "${model.gridSize}³ · ${model.voxelCount}v · ${model.frameCount} pose(s)$tagsSuffix",
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = Color(0xFF94A3B8)
                                        )
                                    }
                                }
                                IconButton(onClick = { vm.delete3DModel(model.id) }) {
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

    if (showNewSpriteDialog) {
        var spriteName by remember { mutableStateOf("Sprite_${state.projects2D.size + 1}") }
        var dim by remember { mutableIntStateOf(32) }
        AlertDialog(
            onDismissRequest = { showNewSpriteDialog = false },
            title = { Text("New 2D Pixel Sprite", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = spriteName,
                        onValueChange = { spriteName = it },
                        singleLine = true,
                        label = { Text("Project Name") }
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(16, 32, 48, 64).forEach { size ->
                            FilterChip(
                                selected = dim == size,
                                onClick = { dim = size },
                                label = { Text("${size}×$size", fontSize = 11.sp) }
                            )
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewSpriteDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.createNew2DSprite(spriteName, dim, dim)
                        showNewSpriteDialog = false
                        onSwitchMode(StudioRoutes.EDITOR_2D)
                    }
                ) {
                    Text("Create & Open")
                }
            }
        )
    }

    if (showAboutDialog) {
        AboutLegalDialog(
            onDismiss = { showAboutDialog = false },
            onFeedback = { msg ->
                uiScope.launch { snackbarHostState.showSnackbar(msg) }
            }
        )
    }
}

@Composable
private fun HubActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0F172A))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp)
    ) {
        Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
        Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
        Text(subtitle, fontSize = 9.sp, color = Color(0xFF94A3B8), maxLines = 1)
    }
}
