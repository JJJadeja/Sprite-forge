package com.spriteforge.studio.ui.home

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spriteforge.studio.data.local.ProjectStorage
import com.spriteforge.studio.data.local.SavedProjectSummary
import com.spriteforge.studio.data.local.SavedVoxelSummary
import com.spriteforge.studio.data.local.StudioBridge
import com.spriteforge.studio.data.local.VoxelStorage
import com.spriteforge.studio.domain.model.SpriteProject
import com.spriteforge.studio.domain.model.VoxelBlock
import com.spriteforge.studio.domain.model.VoxelTemplate
import com.spriteforge.studio.domain.model.VoxelTemplates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

enum class HubFilterScope(val label: String) {
    ALL("All"),
    SPRITES_2D("2D Sprites"),
    MODELS_3D("3D Voxels")
}

data class HomeHubUiState(
    val projects2D: List<SavedProjectSummary> = emptyList(),
    val models3D: List<SavedVoxelSummary> = emptyList(),
    val thumbnails2D: Map<String, Bitmap> = emptyMap(),
    val thumbnails3D: Map<String, Bitmap> = emptyMap(),
    val templateThumbnails: Map<String, Bitmap> = emptyMap(),
    val searchQuery: String = "",
    val filterScope: HubFilterScope = HubFilterScope.ALL,
    val selectedTag: String? = null,
    val statusMessage: String? = null
)

class HomeHubViewModel(app: Application) : AndroidViewModel(app) {
    private val _uiState = MutableStateFlow(HomeHubUiState())
    val uiState: StateFlow<HomeHubUiState> = _uiState.asStateFlow()

    init {
        refreshDashboard()
    }

    fun refreshDashboard() {
        viewModelScope.launch {
            val appCtx = getApplication<Application>()
            val sprites = ProjectStorage.listSavedProjects(appCtx)
            val voxels = VoxelStorage.listSavedProjects(appCtx)
            val (thumbs2D, thumbs3D, tplThumbs) = withContext(Dispatchers.Default) {
                val map2D = LinkedHashMap<String, Bitmap>(sprites.size)
                sprites.take(24).forEach { summary ->
                    val proj = ProjectStorage.loadProjectById(appCtx, summary.id) ?: return@forEach
                    renderSpriteThumbnail(proj)?.let { map2D[summary.id] = it }
                }
                val map3D = LinkedHashMap<String, Bitmap>(voxels.size)
                voxels.take(24).forEach { summary ->
                    val vProj = VoxelStorage.loadById(appCtx, summary.id) ?: return@forEach
                    val blocks = vProj.keyframes.firstOrNull()?.voxels?.ifEmpty { vProj.voxels } ?: vProj.voxels
                    if (blocks.isNotEmpty()) {
                        map3D[summary.id] = renderVoxelIsoThumbnail(blocks, vProj.gridSize)
                    }
                }
                val tplMap = LinkedHashMap<String, Bitmap>(VoxelTemplates.ALL.size)
                VoxelTemplates.ALL.forEach { tpl ->
                    if (tpl.voxels.isNotEmpty()) {
                        tplMap[tpl.id] = renderVoxelIsoThumbnail(tpl.voxels, tpl.gridSize)
                    }
                }
                Triple(map2D, map3D, tplMap)
            }
            _uiState.update {
                it.copy(
                    projects2D = sprites,
                    models3D = voxels,
                    thumbnails2D = thumbs2D,
                    thumbnails3D = thumbs3D,
                    templateThumbnails = tplThumbs
                )
            }
        }
    }

    private fun renderSpriteThumbnail(project: SpriteProject): Bitmap? {
        val frame = project.frames.firstOrNull() ?: return null
        val w = project.width.coerceIn(8, 128)
        val h = project.height.coerceIn(8, 128)
        val out = IntArray(w * h)
        var hasContent = false
        for (layer in frame.layers) {
            if (!layer.visible || layer.opacity <= 0.01f) continue
            val src = layer.pixels
            val limit = minOf(src.size, out.size)
            for (i in 0 until limit) {
                val c = src[i]
                val sa = ((Color.alpha(c) * layer.opacity).roundToInt()).coerceIn(0, 255)
                if (sa == 0) continue
                hasContent = true
                if (sa == 255 || Color.alpha(out[i]) == 0) {
                    out[i] = Color.argb(sa, Color.red(c), Color.green(c), Color.blue(c))
                } else {
                    val dst = out[i]
                    val f = sa / 255f
                    val inv = 1f - f
                    val r = (Color.red(c) * f + Color.red(dst) * inv).roundToInt().coerceIn(0, 255)
                    val g = (Color.green(c) * f + Color.green(dst) * inv).roundToInt().coerceIn(0, 255)
                    val b = (Color.blue(c) * f + Color.blue(dst) * inv).roundToInt().coerceIn(0, 255)
                    val a = max(sa, Color.alpha(dst))
                    out[i] = Color.argb(a, r, g, b)
                }
            }
        }
        if (!hasContent) return null
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun renderVoxelIsoThumbnail(voxels: List<VoxelBlock>, gridSize: Int): Bitmap {
        val thumbSize = 40
        val out = IntArray(thumbSize * thumbSize)
        val depthBuf = FloatArray(thumbSize * thumbSize) { Float.NEGATIVE_INFINITY }
        val g = max(gridSize, 8).toFloat()
        val half = g * 0.5f
        val scale = thumbSize / (g * 1.55f)
        val cx = thumbSize * 0.5f
        val cy = thumbSize * 0.54f

        for (v in voxels) {
            val wx = v.x - half
            val wy = v.y - half * 0.65f
            val wz = v.z - half
            // Front-isometric 3/4 view
            val rx = wx * 0.86f - wz * 0.50f
            val rz = wx * 0.50f + wz * 0.86f
            val ry = wy * 0.88f - rz * 0.42f
            val depth = wy * 0.42f + rz * 0.88f

            val px = (cx + rx * scale).roundToInt()
            val py = (cy - ry * scale).roundToInt()
            val splat = max(1, (scale * 0.9f).roundToInt())
            val heightShade = (0.76f + (v.y / g) * 0.34f).coerceIn(0.68f, 1.12f)
            val base = v.colorArgb
            val r = (Color.red(base) * heightShade).roundToInt().coerceIn(0, 255)
            val gr = (Color.green(base) * heightShade).roundToInt().coerceIn(0, 255)
            val b = (Color.blue(base) * heightShade).roundToInt().coerceIn(0, 255)
            val shaded = Color.argb(255, r, gr, b)

            for (dy in 0..splat) {
                val yy = py + dy
                if (yy !in 0 until thumbSize) continue
                for (dx in 0..splat) {
                    val xx = px + dx
                    if (xx !in 0 until thumbSize) continue
                    val idx = yy * thumbSize + xx
                    if (depth > depthBuf[idx]) {
                        depthBuf[idx] = depth
                        out[idx] = shaded
                    }
                }
            }
        }
        return Bitmap.createBitmap(out, thumbSize, thumbSize, Bitmap.Config.ARGB_8888)
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectFilterScope(scope: HubFilterScope) {
        _uiState.update { it.copy(filterScope = scope) }
    }

    fun toggleTagFilter(tag: String) {
        _uiState.update { st ->
            st.copy(selectedTag = if (st.selectedTag == tag) null else tag)
        }
    }

    fun open2DProject(id: String) {
        StudioBridge.requestOpen2DProject(id)
    }

    fun createNew2DSprite(name: String, width: Int, height: Int) {
        StudioBridge.requestCreate2DProject(name = name, width = width, height = height)
    }

    fun open3DModel(id: String) {
        StudioBridge.requestOpen3DProject(id)
    }

    fun load3DTemplate(template: VoxelTemplate) {
        StudioBridge.requestLoad3DTemplate(template)
    }

    fun delete2DProject(id: String) {
        viewModelScope.launch {
            ProjectStorage.deleteProject(getApplication(), id)
            refreshDashboard()
            _uiState.update { it.copy(statusMessage = "Deleted 2D sprite project") }
        }
    }

    fun delete3DModel(id: String) {
        viewModelScope.launch {
            VoxelStorage.deleteById(getApplication(), id)
            refreshDashboard()
            _uiState.update { it.copy(statusMessage = "Deleted 3D voxel model") }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
