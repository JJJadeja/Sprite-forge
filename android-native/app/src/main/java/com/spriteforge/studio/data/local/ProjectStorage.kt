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
    private const val ACTIVE_FILE = "active_project.sforge"
    private const val PROJECTS_DIR = "projects"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun libraryDir(context: Context): File =
        File(context.filesDir, PROJECTS_DIR).apply { mkdirs() }

    private fun safeFileName(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9._-]"), "_") + ".sforge"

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

        val libFile = File(libraryDir(context), safeFileName(timestamped.id))
        val libTmp = File(libraryDir(context), "${safeFileName(timestamped.id)}.tmp")
        libTmp.writeText(payload, Charsets.UTF_8)
        if (!libTmp.renameTo(libFile)) {
            libFile.writeText(payload, Charsets.UTF_8)
            libTmp.delete()
        }
    }

    suspend fun loadOrCreateDefault(context: Context): SpriteProject = withContext(Dispatchers.IO) {
        val target = File(context.filesDir, ACTIVE_FILE)
        if (target.exists()) {
            runCatching {
                json.decodeFromString<SpriteProject>(target.readText(Charsets.UTF_8))
            }.getOrNull()?.let { return@withContext it }
        }
        val blank = createBlankProject()
        saveActiveProject(context, blank)
        blank
    }

    suspend fun listSavedProjects(context: Context): List<SavedProjectSummary> = withContext(Dispatchers.IO) {
        val dir = libraryDir(context)
        val files = dir.listFiles { file -> file.isFile && file.name.endsWith(".sforge") } ?: return@withContext emptyList()
        files.mapNotNull { file ->
            runCatching {
                val proj = json.decodeFromString<SpriteProject>(file.readText(Charsets.UTF_8))
                SavedProjectSummary(
                    id = proj.id,
                    name = proj.name,
                    width = proj.width,
                    height = proj.height,
                    frameCount = proj.frames.size,
                    tags = proj.tags,
                    updatedAtMs = proj.updatedAtMs
                )
            }.getOrNull()
        }.sortedByDescending { it.updatedAtMs }
    }

    suspend fun loadProjectById(context: Context, id: String): SpriteProject? = withContext(Dispatchers.IO) {
        val file = File(libraryDir(context), safeFileName(id))
        if (!file.exists()) return@withContext null
        runCatching {
            json.decodeFromString<SpriteProject>(file.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    suspend fun deleteProject(context: Context, id: String): Boolean = withContext(Dispatchers.IO) {
        val file = File(libraryDir(context), safeFileName(id))
        if (file.exists()) file.delete() else false
    }

    fun duplicateProject(source: SpriteProject, newName: String = "${source.name} Copy"): SpriteProject =
        source.copy(
            id = UUID.randomUUID().toString(),
            name = newName,
            frames = source.frames.map { it.clone() },
            updatedAtMs = System.currentTimeMillis()
        )

    fun createBlankProject(
        name: String = "HeroSprite",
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
