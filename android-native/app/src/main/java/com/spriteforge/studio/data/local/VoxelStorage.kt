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
    private const val ACTIVE_VOXEL_FILE = "active_voxel.spx3d"
    private const val LEGACY_ACTIVE_VOXEL_FILE = "active_voxel.sforge3d"
    private const val VOXEL_EXT = ".spx3d"
    private const val LEGACY_VOXEL_EXT = ".sforge3d"
    private const val VOXEL_LIB_DIR = "voxels"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun libraryDir(context: Context): File =
        File(context.filesDir, VOXEL_LIB_DIR).apply { mkdirs() }

    private fun safeFileName(id: String, ext: String = VOXEL_EXT): String =
        id.replace(Regex("[^a-zA-Z0-9._-]"), "_") + ext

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
            File(context.filesDir, LEGACY_ACTIVE_VOXEL_FILE).takeIf { it.exists() }?.delete()

            val libDir = libraryDir(context)
            val libTarget = File(libDir, safeFileName(timestamped.id, VOXEL_EXT))
            val libTmp = File(libDir, "${safeFileName(timestamped.id, VOXEL_EXT)}.tmp")
            libTmp.writeText(payload, Charsets.UTF_8)
            if (!libTmp.renameTo(libTarget)) {
                libTarget.writeText(payload, Charsets.UTF_8)
                libTmp.delete()
            }
            File(libDir, safeFileName(timestamped.id, LEGACY_VOXEL_EXT)).takeIf { it.exists() }?.delete()
        }

    suspend fun loadOrCreateDefault(context: Context): VoxelProject =
        withContext(Dispatchers.IO) {
            val candidates = listOf(
                File(context.filesDir, ACTIVE_VOXEL_FILE),
                File(context.filesDir, LEGACY_ACTIVE_VOXEL_FILE)
            )
            for (active in candidates) {
                if (active.exists()) {
                    runCatching {
                        json.decodeFromString<VoxelProject>(active.readText(Charsets.UTF_8))
                    }.getOrNull()?.let { return@withContext it }
                }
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
            val files = libraryDir(context).listFiles { f ->
                f.isFile && (f.name.endsWith(VOXEL_EXT) || f.name.endsWith(LEGACY_VOXEL_EXT))
            }?.sortedBy { if (it.name.endsWith(VOXEL_EXT)) 0 else 1 } ?: return@withContext emptyList()
            val byId = LinkedHashMap<String, SavedVoxelSummary>()
            for (file in files) {
                runCatching {
                    val p = json.decodeFromString<VoxelProject>(file.readText(Charsets.UTF_8))
                    if (p.id !in byId) {
                        byId[p.id] = SavedVoxelSummary(
                            id = p.id,
                            name = p.name,
                            gridSize = p.gridSize,
                            voxelCount = p.voxels.size,
                            frameCount = p.keyframes.size.coerceAtLeast(1),
                            tags = p.tags,
                            updatedAtMs = p.updatedAtMs
                        )
                    }
                }
            }
            byId.values.sortedByDescending { it.updatedAtMs }
        }

    suspend fun loadById(context: Context, id: String): VoxelProject? =
        withContext(Dispatchers.IO) {
            val libDir = libraryDir(context)
            val candidates = listOf(
                File(libDir, safeFileName(id, VOXEL_EXT)),
                File(libDir, safeFileName(id, LEGACY_VOXEL_EXT))
            )
            for (file in candidates) {
                if (file.exists()) {
                    runCatching {
                        json.decodeFromString<VoxelProject>(file.readText(Charsets.UTF_8))
                    }.getOrNull()?.let { return@withContext it }
                }
            }
            null
        }

    suspend fun deleteById(context: Context, id: String): Boolean =
        withContext(Dispatchers.IO) {
            val libDir = libraryDir(context)
            val deletedNew = File(libDir, safeFileName(id, VOXEL_EXT)).let { if (it.exists()) it.delete() else false }
            val deletedOld = File(libDir, safeFileName(id, LEGACY_VOXEL_EXT)).let { if (it.exists()) it.delete() else false }
            deletedNew || deletedOld
        }
}
