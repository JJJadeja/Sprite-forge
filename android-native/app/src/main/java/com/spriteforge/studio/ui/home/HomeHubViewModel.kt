package com.spriteforge.studio.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spriteforge.studio.data.local.ProjectStorage
import com.spriteforge.studio.data.local.SavedProjectSummary
import com.spriteforge.studio.data.local.SavedVoxelSummary
import com.spriteforge.studio.data.local.StudioBridge
import com.spriteforge.studio.data.local.VoxelStorage
import com.spriteforge.studio.domain.model.VoxelTemplate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class HubFilterScope(val label: String) {
    ALL("All"),
    SPRITES_2D("2D Sprites"),
    MODELS_3D("3D Voxels")
}

data class HomeHubUiState(
    val projects2D: List<SavedProjectSummary> = emptyList(),
    val models3D: List<SavedVoxelSummary> = emptyList(),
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
            val sprites = ProjectStorage.listSavedProjects(getApplication())
            val voxels = VoxelStorage.listSavedProjects(getApplication())
            _uiState.update {
                it.copy(
                    projects2D = sprites,
                    models3D = voxels
                )
            }
        }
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
