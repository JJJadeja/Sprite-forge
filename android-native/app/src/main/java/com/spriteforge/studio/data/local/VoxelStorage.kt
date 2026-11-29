package com.spriteforge.studio.data.local

import android.content.Context
import com.spriteforge.studio.domain.model.BuiltInPalettes
import com.spriteforge.studio.domain.model.VoxelBlock
import com.spriteforge.studio.domain.model.VoxelKeyframe
import com.spriteforge.studio.domain.model.VoxelMaterialProperties
import com.spriteforge.studio.domain.model.VoxelTemplates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
data class VoxelProject(
    val id: String,
    val name: String,
    val gridSize: Int,
    val voxels: List<VoxelBlock>,
    val keyframes: List<VoxelKeyframe> = emptyList(),
    val materials: Map<Int, VoxelMaterialProperties> = emptyMap(),
    val palette: List<Int> = BuiltInPalettes.ENDESGA32.colors,
    val tags: List<String> = emptyList(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class SavedVoxelSummary(
    val id: String,
    val name: String,
    val gridSize: Int,
    val voxelCount: Int,
    val frameCount: Int = 1,
    val tags: List<String> = emptyList(),
    val updatedAtMs: Long
)

object VoxelStorage {
    private const val ACTIVE_VOXEL_FILE = "active_voxel.sforge3d"
    private const val VOXEL_LIB_DIR = "voxels"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun libraryDir(context: Context): File =
        File(context.filesDir, VOXEL_LIB_DIR).apply { mkdirs() }

    private fun safeFileName(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9._-]"), "_") + ".sforge3d"

    suspend fun saveActiveVoxelProject(context: Context, project: VoxelProject) =
        withContext(Dispatchers.IO) {
            val timestamped = project.copy(updatedAtMs = System.currentTimeMillis())
            val payload = json.encodeToString(timestamped)

            val activeFile = File(context.filesDir, ACTIVE_VOXEL_FILE)
            val tmpFile = File(context.filesDir, "$ACTIVE_VOXEL_FILE.tmp")
            tmpFile.writeText(payload, Charsets.UTF_8)
            if (!tmpFile.renameTo(activeFile)) {
                activeFile.writeText(payload, Charsets.UTF_8)
                tmpFile.delete()
            }

            val libTarget = File(libraryDir(context), safeFileName(timestamped.id))
            val libTmp = File(libraryDir(context), "${safeFileName(timestamped.id)}.tmp")
            libTmp.writeText(payload, Charsets.UTF_8)
            if (!libTmp.renameTo(libTarget)) {
                libTarget.writeText(payload, Charsets.UTF_8)
                libTmp.delete()
            }
        }

    suspend fun loadOrCreateDefault(context: Context): VoxelProject =
        withContext(Dispatchers.IO) {
            val active = File(context.filesDir, ACTIVE_VOXEL_FILE)
            if (active.exists()) {
                runCatching {
                    json.decodeFromString<VoxelProject>(active.readText(Charsets.UTF_8))
                }.getOrNull()?.let { return@withContext it }
            }
            val hero = VoxelTemplates.HERO_BOT
            val blank = VoxelProject(
                id = UUID.randomUUID().toString(),
                name = hero.name,
                gridSize = hero.gridSize,
                voxels = hero.voxels,
                materials = hero.materials
            )
            saveActiveVoxelProject(context, blank)
            blank
        }

    suspend fun listSavedProjects(context: Context): List<SavedVoxelSummary> =
        withContext(Dispatchers.IO) {
            val files = libraryDir(context).listFiles { f -> f.isFile && f.name.endsWith(".sforge3d") }
                ?: return@withContext emptyList()
            files.mapNotNull { file ->
                runCatching {
                    val p = json.decodeFromString<VoxelProject>(file.readText(Charsets.UTF_8))
                    SavedVoxelSummary(
                        id = p.id,
                        name = p.name,
                        gridSize = p.gridSize,
                        voxelCount = p.voxels.size,
                        frameCount = p.keyframes.size.coerceAtLeast(1),
                        tags = p.tags,
                        updatedAtMs = p.updatedAtMs
                    )
                }.getOrNull()
            }.sortedByDescending { it.updatedAtMs }
        }

    suspend fun loadById(context: Context, id: String): VoxelProject? =
        withContext(Dispatchers.IO) {
            val file = File(libraryDir(context), safeFileName(id))
            if (!file.exists()) return@withContext null
            runCatching {
                json.decodeFromString<VoxelProject>(file.readText(Charsets.UTF_8))
            }.getOrNull()
        }

    suspend fun deleteById(context: Context, id: String): Boolean =
        withContext(Dispatchers.IO) {
            val file = File(libraryDir(context), safeFileName(id))
            if (file.exists()) file.delete() else false
        }
}
