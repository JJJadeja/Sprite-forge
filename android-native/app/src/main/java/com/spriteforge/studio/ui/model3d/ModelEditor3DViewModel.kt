package com.spriteforge.studio.ui.model3d

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spriteforge.studio.data.local.SavedVoxelSummary
import com.spriteforge.studio.data.local.StudioBridge
import com.spriteforge.studio.data.local.StudioPreferencesStore
import com.spriteforge.studio.data.local.VoxelProject
import com.spriteforge.studio.data.local.VoxelStorage
import com.spriteforge.studio.domain.model.BuiltInPalettes
import com.spriteforge.studio.domain.model.CameraPreset
import com.spriteforge.studio.domain.model.VoxelBlock
import com.spriteforge.studio.domain.model.VoxelKeyframe
import com.spriteforge.studio.domain.model.VoxelMaterialPreset
import com.spriteforge.studio.domain.model.VoxelMaterialProperties
import com.spriteforge.studio.domain.model.VoxelStampPreset
import com.spriteforge.studio.domain.model.VoxelTemplate
import com.spriteforge.studio.domain.model.VoxelTemplates
import com.spriteforge.studio.domain.model.materialFor
import com.spriteforge.studio.domain.model.normalizedVoxelColor
import com.spriteforge.studio.domain.model.toHexRgbString
import com.spriteforge.studio.engine.baker3d.GlbVoxelExporter
import com.spriteforge.studio.engine.baker3d.ObjVoxelExporter
import com.spriteforge.studio.engine.baker3d.VoxFileCodec
import com.spriteforge.studio.engine.model3d.OfflinePromptForgeEngine
import com.spriteforge.studio.engine.model3d.VoxelAutoRigEngine
import com.spriteforge.studio.engine.model3d.VoxelLimbZone
import com.spriteforge.studio.engine.model3d.VoxelMotionPreset
import com.spriteforge.studio.engine.vision.Photo3DSculptConfig
import com.spriteforge.studio.engine.vision.VisionSpritePipeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.abs

enum class VoxelToolMode(val label: String) {
    ORBIT("Orbit"),
    ADD("Add"),
    BOX("Box"),
    FILL("Fill"),
    PAINT("Paint"),
    ERASE("Erase"),
    PICK("Pick"),
    STAMP("Stamp")
}

enum class ModelEditorTab(val label: String) {
    MATERIALS("Materials"),
    TOOLS("Tools"),
    CAMERA("Camera")
}

data class VoxelColorEntry(
    val colorArgb: Int,
    val count: Int,
    val properties: VoxelMaterialProperties,
    val isCustomized: Boolean
)

data class ModelEditor3DUiState(
    val projectId: String = "default-voxel-bot",
    val projectName: String = "Hero Bot",
    val projectTags: List<String> = emptyList(),
    val savedProjects: List<SavedVoxelSummary> = emptyList(),
    val gridSize: Int = VoxelTemplates.HERO_BOT.gridSize,
    val voxels: List<VoxelBlock> = VoxelTemplates.HERO_BOT.voxels,
    val keyframes: List<VoxelKeyframe> = listOf(
        VoxelKeyframe("kf-1", "Pose 1", 180, VoxelTemplates.HERO_BOT.voxels)
    ),
    val activeKeyframeIndex: Int = 0,
    val isPlayingAnimation: Boolean = false,
    val animationFps: Int = 6,
    val showPoseGhost: Boolean = false,
    val palette: List<Int> = BuiltInPalettes.ENDESGA32.colors,
    val activeColor: Int = 0xFF0099DB.toInt(),
    val selectedMaterialColor: Int = 0xFFC0CBDC.toInt(),
    val voxelMaterials: Map<Int, VoxelMaterialProperties> = VoxelTemplates.HERO_BOT.materials,
    val activeTool: VoxelToolMode = VoxelToolMode.ORBIT,
    val activeStampPreset: VoxelStampPreset = VoxelStampPreset.SPHERE,
    val stampRotationSteps: Int = 0,
    val stampCarveMode: Boolean = false,
    val activeTab: ModelEditorTab = ModelEditorTab.MATERIALS,
    val symmetryX: Boolean = false,
    val symmetryY: Boolean = false,
    val symmetryZ: Boolean = false,
    val pendingBoxAnchor: Triple<Int, Int, Int>? = null,
    val showFloorGrid: Boolean = true,
    val canUndo: Boolean = false,
    val depthPreview: Boolean = false,
    val autoRotate: Boolean = false,
    val isExportingGlb: Boolean = false,
    val cameraPreset: CameraPreset = CameraPreset.ISOMETRIC,
    val cameraYawDeg: Float = CameraPreset.ISOMETRIC.yawOffsetDeg,
    val cameraPitchDeg: Float = CameraPreset.ISOMETRIC.pitchDeg,
    val cameraZoom: Float = 1.0f,
    val cameraPanX: Float = 0f,
    val cameraPanY: Float = 0f,
    val isolatedSliceY: Int? = null,
    val sliceClipboardCount: Int = 0,
    val showLimbZoneOverlay: Boolean = false,
    val motionIntensity: Float = 1.0f,
    val activeMotionPreset: VoxelMotionPreset? = null,
    val statusMessage: String? = null
) {
    val viewportVoxels: List<VoxelBlock>
        get() = if (showLimbZoneOverlay) VoxelAutoRigEngine.generateZonePreviewVoxels(voxels) else voxels

    val isCameraAngleCustom: Boolean
        get() {
            val dy = abs(((cameraYawDeg - cameraPreset.yawOffsetDeg + 540f) % 360f) - 180f)
            val dp = abs(cameraPitchDeg - cameraPreset.pitchDeg)
            return dy > 2.5f || dp > 2.5f
        }

    val isCameraTransformed: Boolean
        get() = isCameraAngleCustom ||
            cameraZoom > 1.05f ||
            cameraZoom < 0.95f ||
            abs(cameraPanX) > 4f ||
            abs(cameraPanY) > 4f

    val detectedLimbSummary: Map<VoxelLimbZone, Int>
        get() = VoxelAutoRigEngine.classifyLimbs(voxels).zones

    val previousPoseVoxels: List<VoxelBlock>
        get() {
            if (!showPoseGhost || keyframes.size <= 1) return emptyList()
            val prevIdx = if (activeKeyframeIndex > 0) activeKeyframeIndex - 1 else keyframes.lastIndex
            return keyframes.getOrNull(prevIdx)?.voxels ?: emptyList()
        }
    val colorEntries: List<VoxelColorEntry>
        get() {
            val counts = LinkedHashMap<Int, Int>()
            voxels.forEach { block ->
                val normalized = block.colorArgb.normalizedVoxelColor()
                counts[normalized] = (counts[normalized] ?: 0) + 1
            }
            val activeNorm = activeColor.normalizedVoxelColor()
            if (!counts.containsKey(activeNorm)) {
                counts[activeNorm] = 0
            }
            val selectedNorm = selectedMaterialColor.normalizedVoxelColor()
            if (!counts.containsKey(selectedNorm)) {
                counts[selectedNorm] = 0
            }
            return counts.entries.map { (colorArgb, count) ->
                val customized = voxelMaterials.containsKey(colorArgb)
                VoxelColorEntry(
                    colorArgb = colorArgb,
                    count = count,
                    properties = voxelMaterials.materialFor(colorArgb),
                    isCustomized = customized
                )
            }
        }

    val selectedMaterialProperties: VoxelMaterialProperties
        get() = voxelMaterials.materialFor(selectedMaterialColor)
}

class ModelEditor3DViewModel(app: Application) : AndroidViewModel(app) {

    private val _uiState = MutableStateFlow(ModelEditor3DUiState())
    val uiState: StateFlow<ModelEditor3DUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<List<VoxelBlock>>()
    private var lastExtrudeRevision = 0L
    private var lastOpen3DRevision = 0L
    private var sliceClipboard: List<VoxelBlock> = emptyList()
    private var autoSaveJob: Job? = null
    private var playbackJob: Job? = null

    init {
        viewModelScope.launch {
            val pendingCmd = StudioBridge.open3DCommand.value
            val pendingExtrude = StudioBridge.extrudedSeed.value
            val summaries = VoxelStorage.listSavedProjects(getApplication())

            when {
                pendingCmd != null && pendingCmd.revision > lastOpen3DRevision -> {
                    lastOpen3DRevision = pendingCmd.revision
                    _uiState.update { it.copy(savedProjects = summaries) }
                    when {
                        pendingCmd.voxelProjectId != null -> openSavedVoxelProject(pendingCmd.voxelProjectId)
                        pendingCmd.template != null -> loadTemplate(pendingCmd.template)
                    }
                }
                pendingExtrude != null && pendingExtrude.revision > lastExtrudeRevision -> {
                    lastExtrudeRevision = pendingExtrude.revision
                    _uiState.update { it.copy(savedProjects = summaries) }
                    applyExtrudedSeed(pendingExtrude)
                }
                else -> {
                    val loaded = VoxelStorage.loadOrCreateDefault(getApplication())
                    val refreshedSummaries = VoxelStorage.listSavedProjects(getApplication())
                    val initialFrames = if (loaded.keyframes.isNotEmpty()) {
                        loaded.keyframes
                    } else {
                        listOf(VoxelKeyframe(UUID.randomUUID().toString(), "Pose 1", 180, loaded.voxels))
                    }
                    val initialVoxels = initialFrames.first().voxels
                    val firstColor = initialVoxels.firstOrNull()?.colorArgb?.normalizedVoxelColor()
                        ?: _uiState.value.selectedMaterialColor
                    StudioBridge.updateSharedMaterials(loaded.materials)
                    _uiState.update {
                        it.copy(
                            projectId = loaded.id,
                            projectName = loaded.name,
                            projectTags = loaded.tags,
                            savedProjects = refreshedSummaries,
                            gridSize = loaded.gridSize,
                            voxels = initialVoxels,
                            keyframes = initialFrames,
                            activeKeyframeIndex = 0,
                            voxelMaterials = loaded.materials,
                            palette = if (loaded.palette.isNotEmpty()) loaded.palette else it.palette,
                            activeColor = firstColor,
                            selectedMaterialColor = firstColor
                        )
                    }
                }
            }

            launch {
                StudioBridge.extrudedSeed.collect { seed ->
                    if (seed != null && seed.revision > lastExtrudeRevision) {
                        lastExtrudeRevision = seed.revision
                        applyExtrudedSeed(seed)
                    }
                }
            }

            launch {
                StudioBridge.open3DCommand.collect { cmd ->
                    if (cmd != null && cmd.revision > lastOpen3DRevision) {
                        lastOpen3DRevision = cmd.revision
                        when {
                            cmd.voxelProjectId != null -> openSavedVoxelProject(cmd.voxelProjectId)
                            cmd.template != null -> loadTemplate(cmd.template)
                        }
                    }
                }
            }
        }
    }

    private fun applyExtrudedSeed(seed: com.spriteforge.studio.data.local.ExtrudedVoxelSeed) {
        playbackJob?.cancel()
        undoStack.clear()
        val firstPose = VoxelKeyframe(UUID.randomUUID().toString(), "Pose 1", 180, seed.voxels)
        _uiState.update { st ->
            val firstColor = seed.palette.firstOrNull()?.normalizedVoxelColor() ?: st.activeColor
            st.copy(
                projectId = UUID.randomUUID().toString(),
                projectName = seed.sourceName,
                gridSize = seed.gridSize,
                voxels = seed.voxels,
                keyframes = listOf(firstPose),
                activeKeyframeIndex = 0,
                isPlayingAnimation = false,
                palette = seed.palette,
                activeColor = firstColor,
                selectedMaterialColor = firstColor,
                isolatedSliceY = null,
                pendingBoxAnchor = null,
                canUndo = false,
                cameraPreset = CameraPreset.ISOMETRIC,
                cameraYawDeg = CameraPreset.ISOMETRIC.yawOffsetDeg,
                cameraPitchDeg = CameraPreset.ISOMETRIC.pitchDeg,
                cameraZoom = 1.0f,
                cameraPanX = 0f,
                cameraPanY = 0f,
                statusMessage = "Depth-Sculpted ${seed.sourceName} (${seed.profileLabel}, ${seed.voxels.size} voxels)"
            )
        }
        saveProjectImmediately()
    }

    fun selectTab(tab: ModelEditorTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectTool(tool: VoxelToolMode) {
        _uiState.update { it.copy(activeTool = tool, pendingBoxAnchor = null) }
    }

    fun selectStampPreset(preset: VoxelStampPreset) {
        _uiState.update {
            val verb = if (it.stampCarveMode) "Carve CSG" else "3D Stamp"
            it.copy(
                activeStampPreset = preset,
                activeTool = VoxelToolMode.STAMP,
                pendingBoxAnchor = null,
                statusMessage = "$verb: ${preset.label} · ${it.stampRotationSteps * 90}°"
            )
        }
    }

    fun cycleStampRotation() {
        _uiState.update {
            val nextRot = (it.stampRotationSteps + 1) % 4
            it.copy(
                stampRotationSteps = nextRot,
                statusMessage = "Stamp rotation: ${nextRot * 90}°"
            )
        }
    }

    fun toggleStampCarveMode() {
        _uiState.update {
            val next = !it.stampCarveMode
            it.copy(
                stampCarveMode = next,
                activeTool = VoxelToolMode.STAMP,
                statusMessage = if (next) "CSG Subtractive Carve mode active" else "CSG Additive Stamp mode active"
            )
        }
    }

    fun cycleToolMode() {
        val all = VoxelToolMode.entries
        val next = all[(_uiState.value.activeTool.ordinal + 1) % all.size]
        _uiState.update { it.copy(activeTool = next, pendingBoxAnchor = null) }
    }

    fun cancelPendingBox() {
        _uiState.update { it.copy(pendingBoxAnchor = null) }
    }

    fun toggleSymmetryX() {
        _uiState.update { it.copy(symmetryX = !it.symmetryX) }
    }

    fun toggleSymmetryZ() {
        _uiState.update { it.copy(symmetryZ = !it.symmetryZ) }
    }

    fun toggleFloorGrid() {
        _uiState.update { it.copy(showFloorGrid = !it.showFloorGrid) }
    }

    fun toggleIsolateSlice() {
        val st = _uiState.value
        if (st.isolatedSliceY != null) {
            _uiState.update {
                it.copy(
                    isolatedSliceY = null,
                    pendingBoxAnchor = null,
                    statusMessage = "Showing all Y layers"
                )
            }
        } else {
            val startY = st.voxels.minOfOrNull { it.y }?.coerceIn(0, st.gridSize - 1) ?: 0
            _uiState.update {
                it.copy(
                    isolatedSliceY = startY,
                    pendingBoxAnchor = null,
                    statusMessage = "Isolated slice Y = $startY"
                )
            }
        }
    }

    fun stepSliceY(delta: Int) {
        val st = _uiState.value
        val cur = st.isolatedSliceY ?: (st.voxels.minOfOrNull { it.y } ?: 0)
        val next = (cur + delta).coerceIn(0, st.gridSize - 1)
        _uiState.update {
            it.copy(
                isolatedSliceY = next,
                pendingBoxAnchor = null,
                statusMessage = "Slice Y = $next"
            )
        }
    }

    fun clearSliceIsolation() {
        _uiState.update {
            it.copy(
                isolatedSliceY = null,
                pendingBoxAnchor = null,
                statusMessage = "Showing all Y layers"
            )
        }
    }

    fun copyActiveSlice() {
        val st = _uiState.value
        val targetY = st.isolatedSliceY ?: (st.voxels.minOfOrNull { it.y } ?: 0)
        val slice = st.voxels.filter { it.y == targetY }
        if (slice.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Layer Y=$targetY is empty") }
            return
        }
        sliceClipboard = slice
        _uiState.update {
            it.copy(
                sliceClipboardCount = slice.size,
                statusMessage = "Copied ${slice.size} voxels from Y=$targetY"
            )
        }
    }

    fun pasteClipboardToSlice() {
        val st = _uiState.value
        if (sliceClipboard.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Copy a Y slice first") }
            return
        }
        val g = st.gridSize
        val targetY = (st.isolatedSliceY ?: (sliceClipboard.first().y + 1)).coerceIn(0, g - 1)
        val voxelMap = LinkedHashMap<Triple<Int, Int, Int>, VoxelBlock>(st.voxels.size + sliceClipboard.size)
        st.voxels.forEach { voxelMap[Triple(it.x, it.y, it.z)] = it }
        var changed = false
        for (src in sliceClipboard) {
            val px = src.x.coerceIn(0, g - 1)
            val pz = src.z.coerceIn(0, g - 1)
            val pasted = src.copy(x = px, y = targetY, z = pz)
            val key = Triple(px, targetY, pz)
            if (voxelMap[key] != pasted) {
                voxelMap[key] = pasted
                changed = true
            }
        }
        if (!changed) {
            _uiState.update { it.copy(statusMessage = "Y=$targetY already matches clipboard slice") }
            return
        }
        pushUndoSnapshot()
        val updated = voxelMap.values.toList()
        _uiState.update { cur ->
            cur.copy(
                voxels = updated,
                keyframes = syncPose(updated, cur.keyframes, cur.activeKeyframeIndex),
                canUndo = undoStack.isNotEmpty(),
                statusMessage = "Pasted ${sliceClipboard.size} voxels onto Y=$targetY"
            )
        }
        scheduleAutoSave()
    }

    fun undoVoxelEdit() {
        val prev = undoStack.removeLastOrNull() ?: return
        _uiState.update { st ->
            st.copy(
                voxels = prev,
                keyframes = syncPose(prev, st.keyframes, st.activeKeyframeIndex),
                pendingBoxAnchor = null,
                canUndo = undoStack.isNotEmpty()
            )
        }
        scheduleAutoSave()
    }

    fun selectKeyframe(index: Int) {
        val st = _uiState.value
        if (index !in st.keyframes.indices || index == st.activeKeyframeIndex) return
        val synced = syncPose(st.voxels, st.keyframes, st.activeKeyframeIndex)
        undoStack.clear()
        _uiState.update {
            it.copy(
                keyframes = synced,
                activeKeyframeIndex = index,
                voxels = synced[index].voxels,
                pendingBoxAnchor = null,
                canUndo = false
            )
        }
    }

    fun duplicateKeyframe() {
        val st = _uiState.value
        val synced = syncPose(st.voxels, st.keyframes, st.activeKeyframeIndex)
        val newPose = VoxelKeyframe(
            id = UUID.randomUUID().toString(),
            name = "Pose ${synced.size + 1}",
            voxels = st.voxels.toList()
        )
        val mutable = synced.toMutableList()
        val insertIdx = (st.activeKeyframeIndex + 1).coerceAtMost(mutable.size)
        mutable.add(insertIdx, newPose)
        undoStack.clear()
        _uiState.update {
            it.copy(
                keyframes = mutable,
                activeKeyframeIndex = insertIdx,
                voxels = newPose.voxels,
                canUndo = false,
                statusMessage = "Duplicated pose (${mutable.size} poses)"
            )
        }
        scheduleAutoSave()
    }

    fun addBlankKeyframe() {
        val st = _uiState.value
        val synced = syncPose(st.voxels, st.keyframes, st.activeKeyframeIndex)
        val newPose = VoxelKeyframe(
            id = UUID.randomUUID().toString(),
            name = "Pose ${synced.size + 1}",
            voxels = emptyList()
        )
        val mutable = synced.toMutableList()
        val insertIdx = (st.activeKeyframeIndex + 1).coerceAtMost(mutable.size)
        mutable.add(insertIdx, newPose)
        undoStack.clear()
        _uiState.update {
            it.copy(
                keyframes = mutable,
                activeKeyframeIndex = insertIdx,
                voxels = emptyList(),
                showPoseGhost = true,
                canUndo = false,
                statusMessage = "Added blank pose (onion ghost enabled)"
            )
        }
        scheduleAutoSave()
    }

    fun deleteKeyframe(index: Int = _uiState.value.activeKeyframeIndex) {
        val st = _uiState.value
        if (st.keyframes.size <= 1 || index !in st.keyframes.indices) return
        val mutable = st.keyframes.toMutableList()
        mutable.removeAt(index)
        val nextIdx = index.coerceAtMost(mutable.lastIndex)
        undoStack.clear()
        _uiState.update {
            it.copy(
                keyframes = mutable,
                activeKeyframeIndex = nextIdx,
                voxels = mutable[nextIdx].voxels,
                canUndo = false,
                statusMessage = "Deleted keyframe pose"
            )
        }
        scheduleAutoSave()
    }

    fun toggleAnimationPlayback() {
        val next = !_uiState.value.isPlayingAnimation
        playbackJob?.cancel()
        _uiState.update { it.copy(isPlayingAnimation = next) }
        if (next) {
            val st0 = _uiState.value
            val synced = syncPose(st0.voxels, st0.keyframes, st0.activeKeyframeIndex)
            _uiState.update { it.copy(keyframes = synced) }
            playbackJob = viewModelScope.launch {
                while (_uiState.value.isPlayingAnimation) {
                    val cur = _uiState.value
                    val count = cur.keyframes.size.coerceAtLeast(1)
                    val curKf = cur.keyframes.getOrNull(cur.activeKeyframeIndex)
                    val baseMs = (curKf?.durationMs ?: 180).coerceIn(60, 600)
                    val speedMultiplier = 6f / cur.animationFps.coerceIn(1, 24).toFloat()
                    val stepDelayMs = (baseMs * speedMultiplier).toLong().coerceIn(50L, 1200L)
                    delay(stepDelayMs)
                    val nextIdx = (cur.activeKeyframeIndex + 1) % count
                    _uiState.update { state ->
                        state.copy(
                            activeKeyframeIndex = nextIdx,
                            voxels = state.keyframes.getOrNull(nextIdx)?.voxels ?: state.voxels
                        )
                    }
                }
            }
        }
    }

    fun cycleAnimationFps() {
        val speeds = listOf(4, 6, 8, 12)
        val cur = _uiState.value.animationFps
        val next = speeds[(speeds.indexOf(cur) + 1) % speeds.size]
        _uiState.update { it.copy(animationFps = next) }
    }

    fun togglePoseGhost() {
        _uiState.update { it.copy(showPoseGhost = !it.showPoseGhost) }
    }

    fun renameActiveKeyframe(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val st = _uiState.value
        val updated = st.keyframes.mapIndexed { idx, kf ->
            if (idx == st.activeKeyframeIndex) kf.copy(name = trimmed) else kf
        }
        _uiState.update { it.copy(keyframes = updated) }
        scheduleAutoSave()
    }

    fun setActiveKeyframeDuration(durationMs: Int) {
        val clamped = durationMs.coerceIn(60, 600)
        val st = _uiState.value
        val updated = st.keyframes.mapIndexed { idx, kf ->
            if (idx == st.activeKeyframeIndex) kf.copy(durationMs = clamped) else kf
        }
        _uiState.update { it.copy(keyframes = updated) }
        scheduleAutoSave()
    }

    fun toggleLimbZoneOverlay() {
        _uiState.update { st ->
            val next = !st.showLimbZoneOverlay
            val zoneCount = VoxelAutoRigEngine.classifyLimbs(st.voxels).zones.size
            st.copy(
                showLimbZoneOverlay = next,
                statusMessage = if (next) "Auto-Rig detected $zoneCount limb/cape zones" else "Restored voxel colors"
            )
        }
    }

    fun setMotionIntensity(intensity: Float) {
        _uiState.update { it.copy(motionIntensity = intensity.coerceIn(0.5f, 1.8f)) }
    }

    fun generateAutoMotionRig(preset: VoxelMotionPreset) {
        val st = _uiState.value
        if (st.voxels.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Add voxels first to generate ${preset.label} rig") }
            return
        }
        playbackJob?.cancel()
        val poses = VoxelAutoRigEngine.generateMotionRig(
            voxels = st.voxels,
            gridSize = st.gridSize,
            preset = preset,
            intensity = st.motionIntensity
        )
        if (poses.isEmpty()) return
        undoStack.clear()
        _uiState.update {
            it.copy(
                keyframes = poses,
                activeKeyframeIndex = 0,
                voxels = poses.first().voxels,
                activeMotionPreset = preset,
                isPlayingAnimation = false,
                canUndo = false,
                statusMessage = "Auto-Rig: ${poses.size}-pose ${preset.label}"
            )
        }
        scheduleAutoSave()
    }

    fun generateWalkCycleRig() {
        generateAutoMotionRig(VoxelMotionPreset.WALK_CYCLE)
    }

    fun generateIdleBreathRig() {
        generateAutoMotionRig(VoxelMotionPreset.IDLE_BREATHE)
    }

    fun generateTurntableRig() {
        val st = _uiState.value
        if (st.voxels.isEmpty()) return
        playbackJob?.cancel()
        val g = st.gridSize
        fun rotate90(blocks: List<VoxelBlock>): List<VoxelBlock> =
            blocks.map { b -> b.copy(x = g - 1 - b.z, z = b.x) }

        val p0 = st.voxels.toList()
        val p1 = rotate90(p0)
        val p2 = rotate90(p1)
        val p3 = rotate90(p2)
        val poses = listOf(
            VoxelKeyframe(UUID.randomUUID().toString(), "Spin_0", 180, p0),
            VoxelKeyframe(UUID.randomUUID().toString(), "Spin_90", 180, p1),
            VoxelKeyframe(UUID.randomUUID().toString(), "Spin_180", 180, p2),
            VoxelKeyframe(UUID.randomUUID().toString(), "Spin_270", 180, p3)
        )
        undoStack.clear()
        _uiState.update {
            it.copy(
                keyframes = poses,
                activeKeyframeIndex = 0,
                voxels = p0,
                isPlayingAnimation = false,
                canUndo = false,
                statusMessage = "Generated 4-pose 360° Turntable rig"
            )
        }
        scheduleAutoSave()
    }

    fun onTapVoxelFace(block: VoxelBlock, nx: Int, ny: Int, nz: Int) {
        val st = _uiState.value
        when (st.activeTool) {
            VoxelToolMode.ORBIT -> {
                val norm = block.colorArgb.normalizedVoxelColor()
                _uiState.update { it.copy(selectedMaterialColor = norm) }
            }
            VoxelToolMode.PICK -> {
                val norm = block.colorArgb.normalizedVoxelColor()
                _uiState.update {
                    it.copy(
                        activeColor = norm,
                        selectedMaterialColor = norm,
                        activeTool = VoxelToolMode.ADD,
                        statusMessage = "Picked ${norm.toHexRgbString()}"
                    )
                }
            }
            VoxelToolMode.PAINT -> {
                val targets = symmetryCoords(block.x, block.y, block.z, st.gridSize, st.symmetryX, st.symmetryY, st.symmetryZ)
                val targetSet = targets.toHashSet()
                val newColor = st.activeColor.normalizedVoxelColor()
                var changed = false
                val updated = st.voxels.map { v ->
                    if (Triple(v.x, v.y, v.z) in targetSet && v.colorArgb != newColor) {
                        changed = true
                        v.copy(colorArgb = newColor)
                    } else {
                        v
                    }
                }
                if (changed) {
                    pushUndoSnapshot()
                    _uiState.update { cur ->
                        cur.copy(
                            voxels = updated,
                            keyframes = syncPose(updated, cur.keyframes, cur.activeKeyframeIndex),
                            selectedMaterialColor = newColor,
                            canUndo = undoStack.isNotEmpty()
                        )
                    }
                    scheduleAutoSave()
                }
            }
            VoxelToolMode.ERASE -> {
                val targets = symmetryCoords(block.x, block.y, block.z, st.gridSize, st.symmetryX, st.symmetryY, st.symmetryZ).toHashSet()
                val filtered = st.voxels.filterNot { Triple(it.x, it.y, it.z) in targets }
                if (filtered.size != st.voxels.size) {
                    pushUndoSnapshot()
                    _uiState.update { cur ->
                        cur.copy(
                            voxels = filtered,
                            keyframes = syncPose(filtered, cur.keyframes, cur.activeKeyframeIndex),
                            canUndo = undoStack.isNotEmpty()
                        )
                    }
                    scheduleAutoSave()
                }
            }
            VoxelToolMode.ADD -> {
                val tx = block.x + nx
                val ty = block.y + ny
                val tz = block.z + nz
                addVoxelsSymmetrically(tx, ty, tz)
            }
            VoxelToolMode.BOX -> {
                val tx = (block.x + nx).coerceIn(0, st.gridSize - 1)
                val ty = (block.y + ny).coerceIn(0, st.gridSize - 1)
                val tz = (block.z + nz).coerceIn(0, st.gridSize - 1)
                handleBoxTap(tx, ty, tz)
            }
            VoxelToolMode.FILL -> {
                floodFillVoxels(block)
            }
            VoxelToolMode.STAMP -> {
                val tx = (block.x + nx).coerceIn(0, st.gridSize - 1)
                val ty = (block.y + ny).coerceIn(0, st.gridSize - 1)
                val tz = (block.z + nz).coerceIn(0, st.gridSize - 1)
                stampPresetAt(tx, ty, tz)
            }
        }
    }

    fun onStylusQuickErase(block: VoxelBlock) {
        val st = _uiState.value
        val targets = symmetryCoords(block.x, block.y, block.z, st.gridSize, st.symmetryX, st.symmetryY, st.symmetryZ).toHashSet()
        val filtered = st.voxels.filterNot { Triple(it.x, it.y, it.z) in targets }
        if (filtered.size != st.voxels.size) {
            pushUndoSnapshot()
            _uiState.update { cur ->
                cur.copy(
                    voxels = filtered,
                    keyframes = syncPose(filtered, cur.keyframes, cur.activeKeyframeIndex),
                    canUndo = undoStack.isNotEmpty()
                )
            }
            scheduleAutoSave()
        }
    }

    fun onStylusQuickPick(block: VoxelBlock) {
        val norm = block.colorArgb.normalizedVoxelColor()
        _uiState.update {
            it.copy(
                activeColor = norm,
                selectedMaterialColor = norm,
                statusMessage = "S Pen picked ${norm.toHexRgbString()}"
            )
        }
    }

    fun onTapFloorCell(x: Int, z: Int) {
        val st = _uiState.value
        val targetY = (st.isolatedSliceY ?: 0).coerceIn(0, st.gridSize - 1)
        when (st.activeTool) {
            VoxelToolMode.ADD -> addVoxelsSymmetrically(x, targetY, z)
            VoxelToolMode.BOX -> handleBoxTap(x, targetY, z)
            VoxelToolMode.STAMP -> stampPresetAt(x, targetY, z)
            else -> Unit
        }
    }

    private fun stampPresetAt(x: Int, y: Int, z: Int) {
        val st = _uiState.value
        val g = st.gridSize
        if (x !in 0 until g || y !in 0 until g || z !in 0 until g) return
        val newColor = st.activeColor.normalizedVoxelColor()
        val symOrigins = symmetryCoords(x, y, z, g, st.symmetryX, st.symmetryY, st.symmetryZ)
        val stampedBlocks = ArrayList<VoxelBlock>()
        for ((ox, oy, oz) in symOrigins) {
            stampedBlocks.addAll(
                st.activeStampPreset.buildBlocks(
                    anchorX = ox,
                    anchorY = oy,
                    anchorZ = oz,
                    colorArgb = newColor,
                    gridSize = g,
                    rotationSteps = st.stampRotationSteps
                )
            )
        }
        if (stampedBlocks.isEmpty()) return

        val voxelMap = LinkedHashMap<Triple<Int, Int, Int>, VoxelBlock>(st.voxels.size + stampedBlocks.size)
        st.voxels.forEach { voxelMap[Triple(it.x, it.y, it.z)] = it }
        if (st.stampCarveMode) {
            var removed = 0
            for (blk in stampedBlocks) {
                val coord = Triple(blk.x, blk.y, blk.z)
                if (voxelMap.remove(coord) != null) {
                    removed++
                }
            }
            if (removed == 0) {
                _uiState.update { it.copy(statusMessage = "Nothing to carve at ($x,$y,$z)") }
                return
            }
            pushUndoSnapshot()
            val nextVoxels = voxelMap.values.toList()
            _uiState.update { cur ->
                cur.copy(
                    voxels = nextVoxels,
                    keyframes = syncPose(nextVoxels, cur.keyframes, cur.activeKeyframeIndex),
                    canUndo = undoStack.isNotEmpty(),
                    statusMessage = "Carved ${st.activeStampPreset.label} (-$removed voxels)"
                )
            }
            scheduleAutoSave()
        } else {
            var addedOrChanged = 0
            for (blk in stampedBlocks) {
                val coord = Triple(blk.x, blk.y, blk.z)
                if (voxelMap[coord] != blk) {
                    voxelMap[coord] = blk
                    addedOrChanged++
                }
            }
            if (addedOrChanged == 0) return
            pushUndoSnapshot()
            val nextVoxels = voxelMap.values.toList()
            _uiState.update { cur ->
                cur.copy(
                    voxels = nextVoxels,
                    keyframes = syncPose(nextVoxels, cur.keyframes, cur.activeKeyframeIndex),
                    selectedMaterialColor = newColor,
                    canUndo = undoStack.isNotEmpty(),
                    statusMessage = "Stamped ${st.activeStampPreset.label} (+$addedOrChanged voxels)"
                )
            }
            scheduleAutoSave()
        }
    }

    private fun handleBoxTap(x: Int, y: Int, z: Int) {
        val st = _uiState.value
        val g = st.gridSize
        if (x !in 0 until g || y !in 0 until g || z !in 0 until g) return
        val anchor = st.pendingBoxAnchor
        if (anchor == null) {
            _uiState.update {
                it.copy(
                    pendingBoxAnchor = Triple(x, y, z),
                    statusMessage = "Box start ($x,$y,$z) — tap opposite corner"
                )
            }
            return
        }
        val minX = minOf(anchor.first, x)
        val maxX = maxOf(anchor.first, x)
        val minY = minOf(anchor.second, y)
        val maxY = maxOf(anchor.second, y)
        val minZ = minOf(anchor.third, z)
        val maxZ = maxOf(anchor.third, z)

        val targets = LinkedHashSet<Triple<Int, Int, Int>>()
        for (by in minY..maxY) {
            for (bz in minZ..maxZ) {
                for (bx in minX..maxX) {
                    targets.addAll(symmetryCoords(bx, by, bz, g, st.symmetryX, st.symmetryY, st.symmetryZ))
                }
            }
        }

        val newColor = st.activeColor.normalizedVoxelColor()
        val voxelMap = LinkedHashMap<Triple<Int, Int, Int>, VoxelBlock>(st.voxels.size + targets.size)
        st.voxels.forEach { voxelMap[Triple(it.x, it.y, it.z)] = it }
        var changed = false
        for (coord in targets) {
            val prev = voxelMap[coord]
            if (prev == null || prev.colorArgb != newColor) {
                voxelMap[coord] = VoxelBlock(coord.first, coord.second, coord.third, newColor)
                changed = true
            }
        }
        if (!changed) {
            _uiState.update { it.copy(pendingBoxAnchor = null) }
            return
        }
        pushUndoSnapshot()
        val updated = voxelMap.values.toList()
        val sx = maxX - minX + 1
        val sy = maxY - minY + 1
        val sz = maxZ - minZ + 1
        _uiState.update { cur ->
            cur.copy(
                voxels = updated,
                keyframes = syncPose(updated, cur.keyframes, cur.activeKeyframeIndex),
                selectedMaterialColor = newColor,
                pendingBoxAnchor = null,
                canUndo = undoStack.isNotEmpty(),
                statusMessage = "Built ${sx}×${sy}×$sz voxel box"
            )
        }
        scheduleAutoSave()
    }

    private fun floodFillVoxels(seedBlock: VoxelBlock) {
        val st = _uiState.value
        val fillColor = st.activeColor.normalizedVoxelColor()
        val targetColor = seedBlock.colorArgb.normalizedVoxelColor()
        if (fillColor == targetColor) return

        val byCoord = LinkedHashMap<Triple<Int, Int, Int>, VoxelBlock>(st.voxels.size)
        st.voxels.forEach { byCoord[Triple(it.x, it.y, it.z)] = it }

        val queue = ArrayDeque<Triple<Int, Int, Int>>()
        val visited = HashSet<Triple<Int, Int, Int>>()
        for (sc in symmetryCoords(seedBlock.x, seedBlock.y, seedBlock.z, st.gridSize, st.symmetryX, st.symmetryY, st.symmetryZ)) {
            val blk = byCoord[sc]
            if (blk != null && blk.colorArgb.normalizedVoxelColor() == targetColor && visited.add(sc)) {
                queue.addLast(sc)
            }
        }
        if (queue.isEmpty()) return

        val dirs = arrayOf(
            intArrayOf(1, 0, 0),
            intArrayOf(-1, 0, 0),
            intArrayOf(0, 1, 0),
            intArrayOf(0, -1, 0),
            intArrayOf(0, 0, 1),
            intArrayOf(0, 0, -1)
        )
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            for (d in dirs) {
                val next = Triple(cur.first + d[0], cur.second + d[1], cur.third + d[2])
                if (next in visited) continue
                val blk = byCoord[next] ?: continue
                if (blk.colorArgb.normalizedVoxelColor() == targetColor) {
                    visited.add(next)
                    queue.addLast(next)
                }
            }
        }

        pushUndoSnapshot()
        val updated = st.voxels.map { v ->
            if (Triple(v.x, v.y, v.z) in visited) v.copy(colorArgb = fillColor) else v
        }
        _uiState.update { cur ->
            cur.copy(
                voxels = updated,
                keyframes = syncPose(updated, cur.keyframes, cur.activeKeyframeIndex),
                selectedMaterialColor = fillColor,
                canUndo = undoStack.isNotEmpty(),
                statusMessage = "Filled ${visited.size} connected voxels"
            )
        }
        scheduleAutoSave()
    }

    private fun addVoxelsSymmetrically(x: Int, y: Int, z: Int) {
        val st = _uiState.value
        val g = st.gridSize
        if (x !in 0 until g || y !in 0 until g || z !in 0 until g) return
        val coords = symmetryCoords(x, y, z, g, st.symmetryX, st.symmetryY, st.symmetryZ)
        val existing = st.voxels.mapTo(HashSet()) { Triple(it.x, it.y, it.z) }
        val newColor = st.activeColor.normalizedVoxelColor()
        val toAdd = coords.filter { it !in existing }
            .map { (cx, cy, cz) -> VoxelBlock(cx, cy, cz, newColor) }
        if (toAdd.isEmpty()) return
        pushUndoSnapshot()
        val nextVoxels = st.voxels + toAdd
        _uiState.update { cur ->
            cur.copy(
                voxels = nextVoxels,
                keyframes = syncPose(nextVoxels, cur.keyframes, cur.activeKeyframeIndex),
                selectedMaterialColor = newColor,
                canUndo = undoStack.isNotEmpty()
            )
        }
        scheduleAutoSave()
    }

    fun refreshSavedVoxelProjects() {
        viewModelScope.launch {
            val list = VoxelStorage.listSavedProjects(getApplication())
            _uiState.update { it.copy(savedProjects = list) }
        }
    }

    fun toggleVoxelTag(tag: String) {
        val clean = tag.trim().lowercase()
        if (clean.isEmpty()) return
        _uiState.update { st ->
            val nextTags = if (clean in st.projectTags) st.projectTags - clean else st.projectTags + clean
            st.copy(projectTags = nextTags)
        }
        scheduleAutoSave()
    }

    fun saveAsNewVoxelProject(name: String) {
        val cleanName = name.trim().ifBlank { "Sculpt_${_uiState.value.savedProjects.size + 1}" }
        val st = _uiState.value
        val synced = syncPose(st.voxels, st.keyframes, st.activeKeyframeIndex)
        val newId = UUID.randomUUID().toString()
        val proj = VoxelProject(
            id = newId,
            name = cleanName,
            gridSize = st.gridSize,
            voxels = st.voxels,
            keyframes = synced,
            materials = st.voxelMaterials,
            palette = st.palette,
            tags = st.projectTags
        )
        viewModelScope.launch {
            VoxelStorage.saveActiveVoxelProject(getApplication(), proj)
            val list = VoxelStorage.listSavedProjects(getApplication())
            _uiState.update {
                it.copy(
                    projectId = newId,
                    projectName = cleanName,
                    keyframes = synced,
                    savedProjects = list,
                    statusMessage = "Saved model: $cleanName"
                )
            }
        }
    }

    fun openSavedVoxelProject(id: String) {
        viewModelScope.launch {
            val loaded = VoxelStorage.loadById(getApplication(), id) ?: return@launch
            playbackJob?.cancel()
            VoxelStorage.saveActiveVoxelProject(getApplication(), loaded)
            undoStack.clear()
            StudioBridge.updateSharedMaterials(loaded.materials)
            val frames = if (loaded.keyframes.isNotEmpty()) {
                loaded.keyframes
            } else {
                listOf(VoxelKeyframe(UUID.randomUUID().toString(), "Pose 1", 180, loaded.voxels))
            }
            val firstVoxels = frames.first().voxels
            val firstColor = firstVoxels.firstOrNull()?.colorArgb?.normalizedVoxelColor()
                ?: _uiState.value.selectedMaterialColor
            _uiState.update {
                it.copy(
                    projectId = loaded.id,
                    projectName = loaded.name,
                    projectTags = loaded.tags,
                    gridSize = loaded.gridSize,
                    voxels = firstVoxels,
                    keyframes = frames,
                    activeKeyframeIndex = 0,
                    isPlayingAnimation = false,
                    voxelMaterials = loaded.materials,
                    palette = if (loaded.palette.isNotEmpty()) loaded.palette else it.palette,
                    selectedMaterialColor = firstColor,
                    isolatedSliceY = null,
                    cameraPanX = 0f,
                    cameraPanY = 0f,
                    canUndo = false,
                    statusMessage = "Loaded ${loaded.name}"
                )
            }
        }
    }

    fun deleteSavedVoxelProject(id: String) {
        viewModelScope.launch {
            VoxelStorage.deleteById(getApplication(), id)
            val list = VoxelStorage.listSavedProjects(getApplication())
            _uiState.update {
                it.copy(
                    savedProjects = list,
                    statusMessage = "Removed saved 3D model"
                )
            }
        }
    }

    fun loadTemplate(template: VoxelTemplate) {
        playbackJob?.cancel()
        autoSaveJob?.cancel()
        pushUndoSnapshot()
        StudioBridge.updateSharedMaterials(template.materials)
        val firstPose = VoxelKeyframe(UUID.randomUUID().toString(), "Pose 1", 180, template.voxels)
        val firstColor = template.voxels.firstOrNull()?.colorArgb?.normalizedVoxelColor()
            ?: _uiState.value.selectedMaterialColor
        _uiState.update {
            it.copy(
                projectId = UUID.randomUUID().toString(),
                projectName = template.name,
                projectTags = emptyList(),
                gridSize = template.gridSize,
                voxels = template.voxels,
                keyframes = listOf(firstPose),
                activeKeyframeIndex = 0,
                isPlayingAnimation = false,
                voxelMaterials = template.materials,
                activeColor = firstColor,
                selectedMaterialColor = firstColor,
                isolatedSliceY = null,
                pendingBoxAnchor = null,
                cameraPreset = CameraPreset.ISOMETRIC,
                cameraYawDeg = CameraPreset.ISOMETRIC.yawOffsetDeg,
                cameraPitchDeg = CameraPreset.ISOMETRIC.pitchDeg,
                cameraZoom = 1.0f,
                cameraPanX = 0f,
                cameraPanY = 0f,
                canUndo = undoStack.isNotEmpty(),
                statusMessage = "Loaded template: ${template.name}"
            )
        }
        saveProjectImmediately()
    }

    fun loadSampleBot() = loadTemplate(VoxelTemplates.HERO_BOT)

    fun forgeFromPrompt(
        prompt: String,
        variationSeed: Int = 0,
        highDetail24: Boolean = false,
        autoWalkRig: Boolean = false
    ) {
        val forged = OfflinePromptForgeEngine.forgeFromPrompt(
            rawPrompt = prompt,
            variationSeed = variationSeed,
            highDetail24 = highDetail24
        )
        playbackJob?.cancel()
        autoSaveJob?.cancel()
        pushUndoSnapshot()
        StudioBridge.updateSharedMaterials(forged.materials)
        val poses = if (autoWalkRig && forged.voxels.isNotEmpty()) {
            VoxelAutoRigEngine.generateMotionRig(
                voxels = forged.voxels,
                gridSize = forged.gridSize,
                preset = VoxelMotionPreset.WALK_CYCLE,
                intensity = _uiState.value.motionIntensity
            ).ifEmpty {
                listOf(VoxelKeyframe(UUID.randomUUID().toString(), "Pose 1", 180, forged.voxels))
            }
        } else {
            listOf(VoxelKeyframe(UUID.randomUUID().toString(), "Pose 1", 180, forged.voxels))
        }
        val firstVoxels = poses.first().voxels
        val firstColor = forged.palette.firstOrNull()?.normalizedVoxelColor()
            ?: _uiState.value.selectedMaterialColor
        val rigTag = if (autoWalkRig) " · ${poses.size}-Pose Walk Rig" else ""
        _uiState.update { st ->
            st.copy(
                projectId = UUID.randomUUID().toString(),
                projectName = forged.title,
                projectTags = listOf("forge", forged.archetype.name.lowercase()),
                gridSize = forged.gridSize,
                voxels = firstVoxels,
                keyframes = poses,
                activeKeyframeIndex = 0,
                activeMotionPreset = if (autoWalkRig) VoxelMotionPreset.WALK_CYCLE else null,
                isPlayingAnimation = false,
                voxelMaterials = forged.materials,
                palette = (forged.palette + BuiltInPalettes.ENDESGA32.colors).distinct().take(48),
                activeColor = firstColor,
                selectedMaterialColor = firstColor,
                isolatedSliceY = null,
                pendingBoxAnchor = null,
                cameraPreset = CameraPreset.ISOMETRIC,
                cameraYawDeg = CameraPreset.ISOMETRIC.yawOffsetDeg,
                cameraPitchDeg = CameraPreset.ISOMETRIC.pitchDeg,
                cameraZoom = 1.0f,
                cameraPanX = 0f,
                cameraPanY = 0f,
                canUndo = undoStack.isNotEmpty(),
                statusMessage = "Forged ${forged.summary}$rigTag"
            )
        }
        saveProjectImmediately()
        if (autoWalkRig && poses.size > 1) {
            toggleAnimationPlayback()
        }
    }

    fun sculptPhotoUriTo3D(
        uri: Uri,
        sculptConfig: Photo3DSculptConfig,
        autoWalkRig: Boolean = false
    ) {
        viewModelScope.launch {
            val prefs = StudioPreferencesStore.load(getApplication())
            _uiState.update { it.copy(statusMessage = "Sculpting 3D from photo (${prefs.visionMode.label})...") }
            runCatching {
                VisionSpritePipeline.processUriTo3DVoxel(
                    context = getApplication(),
                    uri = uri,
                    activePalette = _uiState.value.palette,
                    sculptConfig = sculptConfig,
                    prefs = prefs
                )
            }.onSuccess { outcome ->
                if (outcome.voxels.isEmpty()) {
                    _uiState.update { it.copy(statusMessage = "No solid subject detected in photo") }
                    return@onSuccess
                }
                playbackJob?.cancel()
                autoSaveJob?.cancel()
                pushUndoSnapshot()
                val poses = if (autoWalkRig) {
                    VoxelAutoRigEngine.generateMotionRig(
                        voxels = outcome.voxels,
                        gridSize = outcome.gridSize,
                        preset = VoxelMotionPreset.WALK_CYCLE,
                        intensity = _uiState.value.motionIntensity
                    ).ifEmpty {
                        listOf(VoxelKeyframe(UUID.randomUUID().toString(), "Pose 1", 180, outcome.voxels))
                    }
                } else {
                    listOf(VoxelKeyframe(UUID.randomUUID().toString(), "Pose 1", 180, outcome.voxels))
                }
                val firstVoxels = poses.first().voxels
                val usedPalette = (outcome.palette + BuiltInPalettes.ENDESGA32.colors).distinct().take(48)
                val firstColor = outcome.palette.firstOrNull()?.normalizedVoxelColor()
                    ?: _uiState.value.activeColor
                val rigTag = if (autoWalkRig) " · ${poses.size}-Pose Rig" else ""

                _uiState.update { st ->
                    st.copy(
                        projectId = UUID.randomUUID().toString(),
                        projectName = "PhotoSculpt_${outcome.gridSize}",
                        projectTags = listOf("photo", "sculpt"),
                        gridSize = outcome.gridSize,
                        voxels = firstVoxels,
                        keyframes = poses,
                        activeKeyframeIndex = 0,
                        activeMotionPreset = if (autoWalkRig) VoxelMotionPreset.WALK_CYCLE else null,
                        isPlayingAnimation = false,
                        palette = usedPalette,
                        activeColor = firstColor,
                        selectedMaterialColor = firstColor,
                        isolatedSliceY = null,
                        pendingBoxAnchor = null,
                        cameraPreset = CameraPreset.ISOMETRIC,
                        cameraYawDeg = CameraPreset.ISOMETRIC.yawOffsetDeg,
                        cameraPitchDeg = CameraPreset.ISOMETRIC.pitchDeg,
                        cameraZoom = 1.0f,
                        cameraPanX = 0f,
                        cameraPanY = 0f,
                        canUndo = undoStack.isNotEmpty(),
                        statusMessage = "${outcome.engineLabel}: ${firstVoxels.size} voxels (${outcome.gridSize}³)$rigTag"
                    )
                }
                saveProjectImmediately()
                if (autoWalkRig && poses.size > 1) {
                    toggleAnimationPlayback()
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(statusMessage = err.message ?: "Photo-to-3D sculpt failed")
                }
            }
        }
    }

    fun rotateModelY90() {
        val st = _uiState.value
        if (st.voxels.isEmpty()) return
        val g = st.gridSize
        pushUndoSnapshot()
        val rotated = st.voxels.map { b ->
            b.copy(x = g - 1 - b.z, z = b.x)
        }
        _uiState.update { cur ->
            cur.copy(
                voxels = rotated,
                keyframes = syncPose(rotated, cur.keyframes, cur.activeKeyframeIndex),
                canUndo = undoStack.isNotEmpty(),
                statusMessage = "Rotated pose 90° around Y"
            )
        }
        scheduleAutoSave()
    }

    fun flipModelX() {
        val st = _uiState.value
        if (st.voxels.isEmpty()) return
        val g = st.gridSize
        pushUndoSnapshot()
        val flipped = st.voxels.map { b -> b.copy(x = g - 1 - b.x) }
        _uiState.update { cur ->
            cur.copy(
                voxels = flipped,
                keyframes = syncPose(flipped, cur.keyframes, cur.activeKeyframeIndex),
                canUndo = undoStack.isNotEmpty(),
                statusMessage = "Flipped pose along X axis"
            )
        }
        scheduleAutoSave()
    }

    fun flipModelZ() {
        val st = _uiState.value
        if (st.voxels.isEmpty()) return
        val g = st.gridSize
        pushUndoSnapshot()
        val flipped = st.voxels.map { b -> b.copy(z = g - 1 - b.z) }
        _uiState.update { cur ->
            cur.copy(
                voxels = flipped,
                keyframes = syncPose(flipped, cur.keyframes, cur.activeKeyframeIndex),
                canUndo = undoStack.isNotEmpty(),
                statusMessage = "Flipped pose along Z axis"
            )
        }
        scheduleAutoSave()
    }

    fun nudgeModelY(dy: Int) {
        val st = _uiState.value
        if (st.voxels.isEmpty() || dy == 0) return
        val g = st.gridSize
        val canShift = st.voxels.all { (it.y + dy) in 0 until g }
        if (!canShift) {
            _uiState.update { it.copy(statusMessage = "Model touches grid ${if (dy > 0) "ceiling" else "floor"}") }
            return
        }
        pushUndoSnapshot()
        val shifted = st.voxels.map { b -> b.copy(y = b.y + dy) }
        _uiState.update { cur ->
            cur.copy(
                voxels = shifted,
                keyframes = syncPose(shifted, cur.keyframes, cur.activeKeyframeIndex),
                canUndo = undoStack.isNotEmpty(),
                statusMessage = "Moved pose ${if (dy > 0) "up" else "down"} 1 voxel"
            )
        }
        scheduleAutoSave()
    }

    fun hollowInteriorVoxels() {
        val st = _uiState.value
        if (st.voxels.size < 7) return
        val occupied = st.voxels.mapTo(HashSet()) { Triple(it.x, it.y, it.z) }
        val surface = st.voxels.filter { v ->
            val enclosed =
                Triple(v.x - 1, v.y, v.z) in occupied &&
                Triple(v.x + 1, v.y, v.z) in occupied &&
                Triple(v.x, v.y - 1, v.z) in occupied &&
                Triple(v.x, v.y + 1, v.z) in occupied &&
                Triple(v.x, v.y, v.z - 1) in occupied &&
                Triple(v.x, v.y, v.z + 1) in occupied
            !enclosed
        }
        val removed = st.voxels.size - surface.size
        if (removed <= 0) {
            _uiState.update { it.copy(statusMessage = "No enclosed interior voxels to hollow") }
            return
        }
        pushUndoSnapshot()
        _uiState.update { cur ->
            cur.copy(
                voxels = surface,
                keyframes = syncPose(surface, cur.keyframes, cur.activeKeyframeIndex),
                canUndo = undoStack.isNotEmpty(),
                statusMessage = "Hollowed $removed hidden interior voxels"
            )
        }
        scheduleAutoSave()
    }

    fun subdivideVoxels2x() {
        val st = _uiState.value
        if (st.voxels.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Add voxels first before subdividing for tiny details") }
            return
        }
        if (st.gridSize > 24) {
            _uiState.update {
                it.copy(statusMessage = "Grid ${st.gridSize}³ is already at max tiny-detail resolution (48³ limit)")
            }
            return
        }
        playbackJob?.cancel()
        val newGrid = (st.gridSize * 2).coerceIn(16, 48)
        fun subdividePose(src: List<VoxelBlock>): List<VoxelBlock> {
            val baseList = if (src.size > 900) {
                val occ = src.mapTo(HashSet()) { Triple(it.x, it.y, it.z) }
                src.filter { v ->
                    !(Triple(v.x - 1, v.y, v.z) in occ &&
                        Triple(v.x + 1, v.y, v.z) in occ &&
                        Triple(v.x, v.y - 1, v.z) in occ &&
                        Triple(v.x, v.y + 1, v.z) in occ &&
                        Triple(v.x, v.y, v.z - 1) in occ &&
                        Triple(v.x, v.y, v.z + 1) in occ)
                }
            } else {
                src
            }
            val out = ArrayList<VoxelBlock>(baseList.size * 8)
            for (v in baseList) {
                val bx = v.x * 2
                val by = v.y * 2
                val bz = v.z * 2
                for (dx in 0..1) {
                    for (dy in 0..1) {
                        for (dz in 0..1) {
                            val nx = bx + dx
                            val ny = by + dy
                            val nz = bz + dz
                            if (nx in 0 until newGrid && ny in 0 until newGrid && nz in 0 until newGrid) {
                                out.add(VoxelBlock(nx, ny, nz, v.colorArgb))
                            }
                        }
                    }
                }
            }
            return out
        }

        val updatedKeyframes = st.keyframes.map { kf ->
            kf.copy(voxels = subdividePose(kf.voxels))
        }
        val activeVoxels = updatedKeyframes.getOrNull(st.activeKeyframeIndex)?.voxels
            ?: subdividePose(st.voxels)
        undoStack.clear()
        _uiState.update { cur ->
            cur.copy(
                gridSize = newGrid,
                voxels = activeVoxels,
                keyframes = updatedKeyframes,
                isolatedSliceY = cur.isolatedSliceY?.let { (it * 2).coerceIn(0, newGrid - 1) },
                isPlayingAnimation = false,
                canUndo = false,
                statusMessage = "Subdivided to ${newGrid}³ (${activeVoxels.size} tiny voxels) — pinch zoom up to 5×"
            )
        }
        scheduleAutoSave()
    }

    fun toggleSymmetryY() {
        _uiState.update { st ->
            val next = !st.symmetryY
            st.copy(
                symmetryY = next,
                statusMessage = if (next) "Mirror Y (Vertical) enabled" else "Mirror Y disabled"
            )
        }
    }

    fun dropModelToFloor() {
        val st = _uiState.value
        if (st.voxels.isEmpty()) return
        val minY = st.voxels.minOf { it.y }
        if (minY == 0) {
            _uiState.update { it.copy(statusMessage = "Model already resting on floor (Y=0)") }
            return
        }
        pushUndoSnapshot()
        val shifted = st.voxels.map { b -> b.copy(y = (b.y - minY).coerceAtLeast(0)) }
        _uiState.update { cur ->
            cur.copy(
                voxels = shifted,
                keyframes = syncPose(shifted, cur.keyframes, cur.activeKeyframeIndex),
                canUndo = undoStack.isNotEmpty(),
                statusMessage = "Snapped pose down $minY voxel(s) to floor"
            )
        }
        scheduleAutoSave()
    }

    fun centerModelXZ() {
        val st = _uiState.value
        if (st.voxels.isEmpty()) return
        val minX = st.voxels.minOf { it.x }
        val maxX = st.voxels.maxOf { it.x }
        val minZ = st.voxels.minOf { it.z }
        val maxZ = st.voxels.maxOf { it.z }
        val targetMinX = (st.gridSize - (maxX - minX + 1)) / 2
        val targetMinZ = (st.gridSize - (maxZ - minZ + 1)) / 2
        val dx = targetMinX - minX
        val dz = targetMinZ - minZ
        if (dx == 0 && dz == 0) {
            _uiState.update { it.copy(statusMessage = "Model already centered on X/Z axis") }
            return
        }
        pushUndoSnapshot()
        val g = st.gridSize - 1
        val centered = st.voxels.map { b ->
            b.copy(x = (b.x + dx).coerceIn(0, g), z = (b.z + dz).coerceIn(0, g))
        }
        _uiState.update { cur ->
            cur.copy(
                voxels = centered,
                keyframes = syncPose(centered, cur.keyframes, cur.activeKeyframeIndex),
                canUndo = undoStack.isNotEmpty(),
                statusMessage = "Centered model X/Z for 360° turnaround"
            )
        }
        scheduleAutoSave()
    }

    fun clearScene() {
        if (_uiState.value.voxels.isEmpty()) return
        pushUndoSnapshot()
        _uiState.update { st ->
            st.copy(
                voxels = emptyList(),
                keyframes = syncPose(emptyList(), st.keyframes, st.activeKeyframeIndex),
                canUndo = undoStack.isNotEmpty(),
                statusMessage = "Cleared pose voxels (Switch to Add tool & tap floor grid)"
            )
        }
        scheduleAutoSave()
    }

    fun selectActiveColor(colorArgb: Int) {
        val norm = colorArgb.normalizedVoxelColor()
        _uiState.update { it.copy(activeColor = norm, selectedMaterialColor = norm) }
    }

    fun selectMaterialColor(colorArgb: Int) {
        val norm = colorArgb.normalizedVoxelColor()
        _uiState.update { it.copy(selectedMaterialColor = norm) }
    }

    fun setMetallic(colorArgb: Int = _uiState.value.selectedMaterialColor, metallic: Float) {
        val norm = colorArgb.normalizedVoxelColor()
        _uiState.update { st ->
            val current = st.voxelMaterials.materialFor(norm)
            val updated = current.copy(metallic = metallic).clamped()
            val updatedMap = st.voxelMaterials + (norm to updated)
            StudioBridge.updateSharedMaterials(updatedMap)
            st.copy(
                selectedMaterialColor = norm,
                voxelMaterials = updatedMap
            )
        }
        scheduleAutoSave()
    }

    fun setRoughness(colorArgb: Int = _uiState.value.selectedMaterialColor, roughness: Float) {
        val norm = colorArgb.normalizedVoxelColor()
        _uiState.update { st ->
            val current = st.voxelMaterials.materialFor(norm)
            val updated = current.copy(roughness = roughness).clamped()
            val updatedMap = st.voxelMaterials + (norm to updated)
            StudioBridge.updateSharedMaterials(updatedMap)
            st.copy(
                selectedMaterialColor = norm,
                voxelMaterials = updatedMap
            )
        }
        scheduleAutoSave()
    }

    fun setEmissive(colorArgb: Int = _uiState.value.selectedMaterialColor, emissive: Float) {
        val norm = colorArgb.normalizedVoxelColor()
        _uiState.update { st ->
            val current = st.voxelMaterials.materialFor(norm)
            val updated = current.copy(emissive = emissive).clamped()
            val updatedMap = st.voxelMaterials + (norm to updated)
            StudioBridge.updateSharedMaterials(updatedMap)
            st.copy(
                selectedMaterialColor = norm,
                voxelMaterials = updatedMap
            )
        }
        scheduleAutoSave()
    }

    fun setSurfaceNoise(colorArgb: Int = _uiState.value.selectedMaterialColor, noise: Float) {
        val norm = colorArgb.normalizedVoxelColor()
        _uiState.update { st ->
            val current = st.voxelMaterials.materialFor(norm)
            val updated = current.copy(noise = noise).clamped()
            val updatedMap = st.voxelMaterials + (norm to updated)
            StudioBridge.updateSharedMaterials(updatedMap)
            st.copy(
                selectedMaterialColor = norm,
                voxelMaterials = updatedMap
            )
        }
        scheduleAutoSave()
    }

    fun applyMaterialPreset(
        preset: VoxelMaterialPreset,
        colorArgb: Int = _uiState.value.selectedMaterialColor
    ) {
        val norm = colorArgb.normalizedVoxelColor()
        _uiState.update { st ->
            val updatedMap = st.voxelMaterials + (norm to preset.properties.clamped())
            StudioBridge.updateSharedMaterials(updatedMap)
            st.copy(
                selectedMaterialColor = norm,
                voxelMaterials = updatedMap,
                statusMessage = "${norm.toHexRgbString()} set to ${preset.label}"
            )
        }
        scheduleAutoSave()
    }

    fun resetMaterialForColor(colorArgb: Int = _uiState.value.selectedMaterialColor) {
        val norm = colorArgb.normalizedVoxelColor()
        _uiState.update { st ->
            val updatedMap = st.voxelMaterials - norm
            StudioBridge.updateSharedMaterials(updatedMap)
            st.copy(
                voxelMaterials = updatedMap,
                statusMessage = "Reset material for ${norm.toHexRgbString()}"
            )
        }
        scheduleAutoSave()
    }

    fun resetAllMaterials() {
        StudioBridge.updateSharedMaterials(emptyMap())
        _uiState.update { st ->
            st.copy(
                voxelMaterials = emptyMap(),
                statusMessage = "Reset all voxel color materials to default"
            )
        }
        scheduleAutoSave()
    }

    fun toggleDepthPreview() {
        _uiState.update { it.copy(depthPreview = !it.depthPreview) }
    }

    fun toggleAutoRotate() {
        _uiState.update { it.copy(autoRotate = !it.autoRotate) }
    }

    fun orbitBy(deltaYawDeg: Float, deltaPitchDeg: Float) {
        _uiState.update { st ->
            st.copy(
                cameraYawDeg = (st.cameraYawDeg + deltaYawDeg) % 360f,
                cameraPitchDeg = (st.cameraPitchDeg + deltaPitchDeg).coerceIn(-85f, 89f)
            )
        }
    }

    fun zoomBy(factor: Float) {
        _uiState.update { st ->
            st.copy(cameraZoom = (st.cameraZoom * factor).coerceIn(0.6f, 5.0f))
        }
    }

    fun panBy(deltaX: Float, deltaY: Float) {
        _uiState.update { st ->
            val maxPan = 900f * st.cameraZoom.coerceAtLeast(1f)
            st.copy(
                cameraPanX = (st.cameraPanX + deltaX).coerceIn(-maxPan, maxPan),
                cameraPanY = (st.cameraPanY + deltaY).coerceIn(-maxPan, maxPan)
            )
        }
    }

    fun resetCameraView() {
        _uiState.update { st ->
            st.copy(
                cameraYawDeg = st.cameraPreset.yawOffsetDeg,
                cameraPitchDeg = st.cameraPreset.pitchDeg,
                cameraZoom = 1.0f,
                cameraPanX = 0f,
                cameraPanY = 0f
            )
        }
    }

    fun selectCameraPreset(preset: CameraPreset) {
        _uiState.update { st ->
            st.copy(
                cameraPreset = preset,
                cameraYawDeg = preset.yawOffsetDeg,
                cameraPitchDeg = preset.pitchDeg,
                cameraZoom = 1.0f,
                cameraPanX = 0f,
                cameraPanY = 0f,
                statusMessage = "Camera: ${preset.label}"
            )
        }
    }

    fun cycleCameraPreset() {
        selectCameraPreset(_uiState.value.cameraPreset.next())
    }

    fun exportGlbToUri(destUri: Uri) {
        val st = _uiState.value
        if (st.voxels.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Add voxels before exporting a .glb model") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingGlb = true) }
            runCatching {
                GlbVoxelExporter.exportGlbToUri(
                    context = getApplication(),
                    destUri = destUri,
                    voxels = st.voxels,
                    voxelMaterials = st.voxelMaterials
                )
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isExportingGlb = false,
                        statusMessage = "Exported ${st.voxels.size}-voxel binary .GLB"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExportingGlb = false,
                        statusMessage = err.message ?: "GLB export failed"
                    )
                }
            }
        }
    }

    fun exportObjZipToUri(destUri: Uri) {
        val st = _uiState.value
        if (st.voxels.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Add voxels before exporting an .OBJ model") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingGlb = true) }
            runCatching {
                ObjVoxelExporter.exportObjZipToUri(
                    context = getApplication(),
                    destUri = destUri,
                    modelName = st.projectName,
                    voxels = st.voxels,
                    voxelMaterials = st.voxelMaterials
                )
            }.onSuccess { faceCount ->
                _uiState.update {
                    it.copy(
                        isExportingGlb = false,
                        statusMessage = "Exported .OBJ + .MTL ZIP ($faceCount culled quads)"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExportingGlb = false,
                        statusMessage = err.message ?: "OBJ export failed"
                    )
                }
            }
        }
    }

    fun importVoxFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val decoded = withContext(Dispatchers.IO) {
                    val bytes = getApplication<Application>().contentResolver
                        .openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Could not open .vox file")
                    VoxFileCodec.decodeVox(bytes) ?: error("Invalid or empty .vox binary")
                }
                decoded
            }.onSuccess { decoded ->
                playbackJob?.cancel()
                undoStack.clear()
                val rawName = uri.lastPathSegment
                    ?.substringAfterLast('/')
                    ?.substringAfterLast(':')
                    ?.substringBeforeLast('.')
                    ?.ifBlank { "ImportedVox" }
                    ?: "ImportedVox"
                val firstPose = VoxelKeyframe(UUID.randomUUID().toString(), "Pose 1", 180, decoded.voxels)
                val usedColors = decoded.voxels.map { it.colorArgb.normalizedVoxelColor() }.distinct()
                val mergedPalette = (usedColors + _uiState.value.palette).distinct().take(48)
                _uiState.update { st ->
                    st.copy(
                        projectId = UUID.randomUUID().toString(),
                        projectName = rawName,
                        gridSize = decoded.gridSize,
                        voxels = decoded.voxels,
                        keyframes = listOf(firstPose),
                        activeKeyframeIndex = 0,
                        isPlayingAnimation = false,
                        palette = mergedPalette,
                        activeColor = usedColors.firstOrNull() ?: st.activeColor,
                        selectedMaterialColor = usedColors.firstOrNull() ?: st.selectedMaterialColor,
                        isolatedSliceY = null,
                        pendingBoxAnchor = null,
                        canUndo = false,
                        statusMessage = "Imported .VOX '$rawName' (${decoded.voxels.size} voxels, ${decoded.gridSize}³)"
                    )
                }
                scheduleAutoSave()
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = err.message ?: "Could not import .vox file") }
            }
        }
    }

    fun exportVoxToUri(destUri: Uri) {
        val st = _uiState.value
        if (st.voxels.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Add voxels before exporting a .vox model") }
            return
        }
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = VoxFileCodec.encodeVox(st.voxels, st.gridSize)
                    getApplication<Application>().contentResolver.openOutputStream(destUri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: error("Could not open SAF output stream")
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(statusMessage = "Exported ${st.voxels.size}-voxel MagicaVoxel .VOX")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(statusMessage = err.message ?: ".VOX export failed")
                }
            }
        }
    }

    fun sendSculptToBaker(onReady: () -> Unit) {
        val st = _uiState.value
        val synced = syncPose(st.voxels, st.keyframes, st.activeKeyframeIndex)
        val nonEmptyKeyframes = synced.filter { it.voxels.isNotEmpty() }
        val nonEmptyPoses = nonEmptyKeyframes.map { it.voxels }
        val poseDurations = nonEmptyKeyframes.map { it.durationMs }
        if (nonEmptyPoses.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Add voxels before baking sprite sheet") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingGlb = true) }
            runCatching {
                GlbVoxelExporter.writeMultiPoseBakeGlbs(
                    context = getApplication(),
                    poseVoxelFrames = nonEmptyPoses,
                    voxelMaterials = st.voxelMaterials
                )
            }.onSuccess { uris ->
                StudioBridge.pushSculptToBaker(
                    modelUri = uris.first(),
                    poseUris = uris,
                    poseDurationsMs = poseDurations,
                    displayName = "${st.projectName} (${st.voxels.size}v).glb",
                    materials = st.voxelMaterials,
                    palette = st.palette
                )
                _uiState.update { it.copy(isExportingGlb = false) }
                onReady()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExportingGlb = false,
                        statusMessage = err.message ?: "Could not prepare GLB for baker"
                    )
                }
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun syncPose(
        voxels: List<VoxelBlock>,
        keyframes: List<VoxelKeyframe>,
        activeIndex: Int
    ): List<VoxelKeyframe> = keyframes.mapIndexed { idx, kf ->
        if (idx == activeIndex) kf.copy(voxels = voxels) else kf
    }

    private fun pushUndoSnapshot() {
        if (undoStack.size >= 40) undoStack.removeFirst()
        undoStack.addLast(_uiState.value.voxels)
    }

    private fun saveProjectImmediately() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            persistCurrentState()
        }
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(450L)
            persistCurrentState()
        }
    }

    private suspend fun persistCurrentState() {
        val st = _uiState.value
        val synced = syncPose(st.voxels, st.keyframes, st.activeKeyframeIndex)
        val proj = VoxelProject(
            id = st.projectId,
            name = st.projectName,
            gridSize = st.gridSize,
            voxels = st.voxels,
            keyframes = synced,
            materials = st.voxelMaterials,
            palette = st.palette,
            tags = st.projectTags
        )
        VoxelStorage.saveActiveVoxelProject(getApplication(), proj)
        val list = VoxelStorage.listSavedProjects(getApplication())
        _uiState.update { it.copy(savedProjects = list) }
    }

    private fun symmetryCoords(
        x: Int,
        y: Int,
        z: Int,
        gridSize: Int,
        symX: Boolean,
        symY: Boolean,
        symZ: Boolean
    ): List<Triple<Int, Int, Int>> {
        val out = LinkedHashSet<Triple<Int, Int, Int>>(8)
        val xs = if (symX) intArrayOf(x, gridSize - 1 - x) else intArrayOf(x)
        val ys = if (symY) intArrayOf(y, gridSize - 1 - y) else intArrayOf(y)
        val zs = if (symZ) intArrayOf(z, gridSize - 1 - z) else intArrayOf(z)
        for (px in xs) {
            for (py in ys) {
                for (pz in zs) {
                    out.add(Triple(px, py, pz))
                }
            }
        }
        return out.toList()
    }
}
