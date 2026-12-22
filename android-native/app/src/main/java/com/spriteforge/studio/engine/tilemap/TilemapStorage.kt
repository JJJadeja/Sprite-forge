package com.spriteforge.studio.engine.tilemap

import android.content.Context
import com.spriteforge.studio.ui.tilemap.MapObjectPlacement
import com.spriteforge.studio.ui.tilemap.MapObjectType
import com.spriteforge.studio.ui.tilemap.TilePlacement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class SavedMapSummary(
    val id: String,
    val name: String,
    val gridWidth: Int,
    val gridHeight: Int,
    val updatedAtMs: Long
)

data class SavedMapData(
    val id: String,
    val name: String,
    val gridWidth: Int,
    val gridHeight: Int,
    val groundCells: List<TilePlacement?>,
    val propCells: List<TilePlacement?>,
    val overheadCells: List<TilePlacement?>,
    val collisionCells: List<Boolean>,
    val objects: List<MapObjectPlacement>,
    val worldMood: WorldMoodPreset,
    val weatherMode: LivingWeatherMode,
    val autoTileEnabled: Boolean,
    val hd2dTorchEnabled: Boolean,
    val livingTurfEnabled: Boolean,
    val updatedAtMs: Long
)

/**
 * Local atomic JSON persistence for saved Tilemaps inside filesDir/tilemaps/.
 */
object TilemapStorage {
    private const val DIR_NAME = "tilemaps"

    private fun dir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { if (!exists()) mkdirs() }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { UUID.randomUUID().toString() }

    suspend fun listMaps(context: Context): List<SavedMapSummary> = withContext(Dispatchers.IO) {
        val folder = dir(context)
        val files = folder.listFiles { f -> f.isFile && f.extension.equals("json", ignoreCase = true) }
            ?: return@withContext emptyList()
        files.mapNotNull { file ->
            runCatching {
                val obj = JSONObject(file.readText(Charsets.UTF_8))
                SavedMapSummary(
                    id = obj.optString("id", file.nameWithoutExtension),
                    name = obj.optString("name", "Untitled Map"),
                    gridWidth = obj.optInt("gridWidth", 16).coerceIn(8, 64),
                    gridHeight = obj.optInt("gridHeight", 16).coerceIn(8, 64),
                    updatedAtMs = obj.optLong("updatedAtMs", file.lastModified())
                )
            }.getOrNull()
        }.sortedByDescending { it.updatedAtMs }
    }

    suspend fun saveMap(context: Context, data: SavedMapData): SavedMapSummary = withContext(Dispatchers.IO) {
        val safeId = sanitizeId(data.id)
        val now = System.currentTimeMillis()
        val payload = JSONObject().apply {
            put("id", safeId)
            put("name", data.name.trim().ifBlank { "Untitled Map" })
            put("gridWidth", data.gridWidth)
            put("gridHeight", data.gridHeight)
            put("updatedAtMs", now)
            put("worldMood", data.worldMood.name)
            put("weatherMode", data.weatherMode.name)
            put("autoTileEnabled", data.autoTileEnabled)
            put("hd2dTorchEnabled", data.hd2dTorchEnabled)
            put("livingTurfEnabled", data.livingTurfEnabled)
            put("ground", encodeTiles(data.groundCells))
            put("props", encodeTiles(data.propCells))
            put("overhead", encodeTiles(data.overheadCells))
            put("collision", JSONArray().also { arr -> data.collisionCells.forEach { arr.put(it) } })
            put("objects", encodeObjects(data.objects))
        }

        val folder = dir(context)
        val target = File(folder, "$safeId.json")
        val tmp = File(folder, "$safeId.json.tmp")
        tmp.writeText(payload.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(payload.toString(), Charsets.UTF_8)
            tmp.delete()
        }

        SavedMapSummary(
            id = safeId,
            name = payload.getString("name"),
            gridWidth = data.gridWidth,
            gridHeight = data.gridHeight,
            updatedAtMs = now
        )
    }

    suspend fun loadMap(context: Context, id: String): SavedMapData? = withContext(Dispatchers.IO) {
        val safeId = sanitizeId(id)
        val file = File(dir(context), "$safeId.json")
        if (!file.exists()) return@withContext null
        runCatching {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val w = obj.optInt("gridWidth", 16).coerceIn(8, 64)
            val h = obj.optInt("gridHeight", 16).coerceIn(8, 64)
            val total = w * h
            val colArr = obj.optJSONArray("collision")
            val collision = List(total) { idx -> colArr?.optBoolean(idx, false) ?: false }
            val mood = runCatching { WorldMoodPreset.valueOf(obj.optString("worldMood")) }
                .getOrDefault(WorldMoodPreset.TORCH_NIGHT)
            val weather = runCatching { LivingWeatherMode.valueOf(obj.optString("weatherMode")) }
                .getOrDefault(LivingWeatherMode.FIREFLIES)

            SavedMapData(
                id = obj.optString("id", safeId),
                name = obj.optString("name", "Untitled Map"),
                gridWidth = w,
                gridHeight = h,
                groundCells = decodeTiles(obj.optJSONArray("ground"), total),
                propCells = decodeTiles(obj.optJSONArray("props"), total),
                overheadCells = decodeTiles(obj.optJSONArray("overhead"), total),
                collisionCells = collision,
                objects = decodeObjects(obj.optJSONArray("objects"), w, h),
                worldMood = mood,
                weatherMode = weather,
                autoTileEnabled = obj.optBoolean("autoTileEnabled", true),
                hd2dTorchEnabled = obj.optBoolean("hd2dTorchEnabled", true),
                livingTurfEnabled = obj.optBoolean("livingTurfEnabled", true),
                updatedAtMs = obj.optLong("updatedAtMs", file.lastModified())
            )
        }.getOrNull()
    }

    suspend fun deleteMap(context: Context, id: String): Boolean = withContext(Dispatchers.IO) {
        val safeId = sanitizeId(id)
        val file = File(dir(context), "$safeId.json")
        file.exists() && file.delete()
    }

    private fun encodeTiles(cells: List<TilePlacement?>): JSONArray {
        val arr = JSONArray()
        for (i in cells.indices) {
            val c = cells[i]
            if (c == null) {
                arr.put(JSONObject.NULL)
            } else {
                arr.put(
                    JSONObject().apply {
                        put("id", c.tileId)
                        put("r", c.rotationSteps and 3)
                        put("m", c.autoMask)
                        if (c.flipX) put("fx", true)
                        if (c.flipY) put("fy", true)
                    }
                )
            }
        }
        return arr
    }

    private fun decodeTiles(arr: JSONArray?, total: Int): List<TilePlacement?> {
        if (arr == null) return List(total) { null }
        return List(total) { i ->
            if (i >= arr.length() || arr.isNull(i)) null
            else arr.optJSONObject(i)?.let { o ->
                val id = o.optString("id", "")
                if (id.isBlank()) null
                else TilePlacement(
                    tileId = id,
                    rotationSteps = o.optInt("r", 0) and 3,
                    autoMask = o.optInt("m", -1),
                    flipX = o.optBoolean("fx", false),
                    flipY = o.optBoolean("fy", false)
                )
            }
        }
    }

    private fun encodeObjects(objects: List<MapObjectPlacement>): JSONArray {
        val arr = JSONArray()
        objects.forEach { obj ->
            arr.put(
                JSONObject().apply {
                    put("id", obj.id)
                    put("type", obj.type.name)
                    put("x", obj.x)
                    put("y", obj.y)
                    if (obj.label.isNotBlank()) put("label", obj.label)
                }
            )
        }
        return arr
    }

    private fun decodeObjects(arr: JSONArray?, w: Int, h: Int): List<MapObjectPlacement> {
        if (arr == null) return emptyList()
        val out = ArrayList<MapObjectPlacement>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val type = runCatching { MapObjectType.valueOf(o.optString("type")) }.getOrNull() ?: continue
            val x = o.optInt("x", -1)
            val y = o.optInt("y", -1)
            if (x !in 0 until w || y !in 0 until h) continue
            out.add(
                MapObjectPlacement(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    type = type,
                    x = x,
                    y = y,
                    label = o.optString("label", "")
                )
            )
        }
        return out
    }
}
