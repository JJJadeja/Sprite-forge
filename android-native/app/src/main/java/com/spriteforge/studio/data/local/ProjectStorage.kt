package com.spriteforge.studio.data.local

import android.content.Context
import com.spriteforge.studio.domain.model.BuiltInPalettes
import com.spriteforge.studio.domain.model.PixelLayer
import com.spriteforge.studio.domain.model.SpriteFrame
import com.spriteforge.studio.domain.model.SpriteProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

data class SavedProjectSummary(
    val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val frameCount: Int,
    val tags: List<String> = emptyList(),
    val updatedAtMs: Long
)

object ProjectStorage {
    private const val ACTIVE_FILE = "active_project.spx2d"
    private const val LEGACY_ACTIVE_FILE = "active_project.sforge"
    private const val PROJECT_EXT = ".spx2d"
    private const val LEGACY_PROJECT_EXT = ".sforge"
    private const val PROJECTS_DIR = "projects"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun libraryDir(context: Context): File =
        File(context.filesDir, PROJECTS_DIR).apply { mkdirs() }

    private fun safeBaseName(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9._-]"), "_")

    private fun safeFileName(id: String, ext: String = PROJECT_EXT): String =
        safeBaseName(id) + ext

    suspend fun saveActiveProject(context: Context, project: SpriteProject) = withContext(Dispatchers.IO) {
        val timestamped = project.copy(updatedAtMs = System.currentTimeMillis())
        val payload = json.encodeToString(timestamped)

        val dir = context.filesDir
        val tmp = File(dir, "$ACTIVE_FILE.tmp")
        val target = File(dir, ACTIVE_FILE)
        tmp.writeText(payload, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(payload, Charsets.UTF_8)
            tmp.delete()
        }
        File(dir, LEGACY_ACTIVE_FILE).takeIf { it.exists() }?.delete()

        val libDir = libraryDir(context)
        val libFile = File(libDir, safeFileName(timestamped.id, PROJECT_EXT))
        val libTmp = File(libDir, "${safeFileName(timestamped.id, PROJECT_EXT)}.tmp")
        libTmp.writeText(payload, Charsets.UTF_8)
        if (!libTmp.renameTo(libFile)) {
            libFile.writeText(payload, Charsets.UTF_8)
            libTmp.delete()
        }
        File(libDir, safeFileName(timestamped.id, LEGACY_PROJECT_EXT)).takeIf { it.exists() }?.delete()
    }

    suspend fun loadOrCreateDefault(context: Context): SpriteProject = withContext(Dispatchers.IO) {
        val candidates = listOf(
            File(context.filesDir, ACTIVE_FILE),
            File(context.filesDir, LEGACY_ACTIVE_FILE)
        )
        for (target in candidates) {
            if (target.exists()) {
                runCatching {
                    json.decodeFromString<SpriteProject>(target.readText(Charsets.UTF_8))
                }.getOrNull()?.let { return@withContext it }
            }
        }
        return@withContext createBlankProject()
    }

    suspend fun listSavedProjects(context: Context): List<SavedProjectSummary> = withContext(Dispatchers.IO) {
        val dir = libraryDir(context)
        val files = dir.listFiles { file ->
            file.isFile && (file.name.endsWith(PROJECT_EXT) || file.name.endsWith(LEGACY_PROJECT_EXT))
        }?.sortedBy { if (it.name.endsWith(PROJECT_EXT)) 0 else 1 } ?: return@withContext emptyList()
        val byId = LinkedHashMap<String, SavedProjectSummary>()
        for (file in files) {
            runCatching {
                val proj = json.decodeFromString<SpriteProject>(file.readText(Charsets.UTF_8))
                if (proj.id !in byId) {
                    byId[proj.id] = SavedProjectSummary(
                        id = proj.id,
                        name = proj.name,
                        width = proj.width,
                        height = proj.height,
                        frameCount = proj.frames.size,
                        tags = proj.tags,
                        updatedAtMs = proj.updatedAtMs
                    )
                }
            }
        }
        byId.values.sortedByDescending { it.updatedAtMs }
    }

    suspend fun loadProjectById(context: Context, id: String): SpriteProject? = withContext(Dispatchers.IO) {
        val libDir = libraryDir(context)
        val candidates = listOf(
            File(libDir, safeFileName(id, PROJECT_EXT)),
            File(libDir, safeFileName(id, LEGACY_PROJECT_EXT))
        )
        for (file in candidates) {
            if (file.exists()) {
                runCatching {
                    json.decodeFromString<SpriteProject>(file.readText(Charsets.UTF_8))
                }.getOrNull()?.let { return@withContext it }
            }
        }
        null
    }

    suspend fun deleteProject(context: Context, id: String): Boolean = withContext(Dispatchers.IO) {
        val libDir = libraryDir(context)
        val deletedNew = File(libDir, safeFileName(id, PROJECT_EXT)).let { if (it.exists()) it.delete() else false }
        val deletedOld = File(libDir, safeFileName(id, LEGACY_PROJECT_EXT)).let { if (it.exists()) it.delete() else false }
        deletedNew || deletedOld
    }

    fun duplicateProject(source: SpriteProject, newName: String = "${source.name} Copy"): SpriteProject =
        source.copy(
            id = UUID.randomUUID().toString(),
            name = newName,
            frames = source.frames.map { it.clone() },
            updatedAtMs = System.currentTimeMillis()
        )

    fun createBlankProject(
        name: String = "Untitled",
        width: Int = 32,
        height: Int = 32
    ): SpriteProject {
        val safeW = width.coerceIn(8, 128)
        val safeH = height.coerceIn(8, 128)
        val layer = PixelLayer(
            id = UUID.randomUUID().toString(),
            name = "Layer 1",
            pixels = IntArray(safeW * safeH)
        )
        val frame = SpriteFrame(
            id = UUID.randomUUID().toString(),
            name = "Frame 1",
            layers = listOf(layer)
        )
        return SpriteProject(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank { "UntitledSprite" },
            width = safeW,
            height = safeH,
            frames = listOf(frame),
            palette = BuiltInPalettes.PICO8.colors
        )
    }
}
