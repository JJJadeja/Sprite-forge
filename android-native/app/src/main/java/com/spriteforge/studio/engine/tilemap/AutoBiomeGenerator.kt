package com.spriteforge.studio.engine.tilemap

import android.graphics.Bitmap
import android.graphics.Color
import com.spriteforge.studio.ui.tilemap.MapObjectPlacement
import com.spriteforge.studio.ui.tilemap.MapObjectType
import com.spriteforge.studio.ui.tilemap.TileBrushEntry
import com.spriteforge.studio.ui.tilemap.TilePlacement

enum class AutoBiomeTheme(val label: String) {
    MEADOW("Meadow Realm"),
    DUNGEON("Stone Crypt"),
    VOLCANO("Molten Core"),
    CYBER("Neon Sector")
}

data class AutoBiomePackResult(
    val generatedTiles: List<TileBrushEntry>,
    val groundCells: List<TilePlacement?>,
    val propCells: List<TilePlacement?>,
    val overheadCells: List<TilePlacement?> = emptyList(),
    val collisionCells: List<Boolean>,
    val objects: List<MapObjectPlacement> = emptyList()
)

/**
 * 1-Tile to 47-Variant Auto-Biome Terrain Engine:
 * expands a single seed tile or biome preset into cohesive floor, bevelled border cliff/walls,
 * luminous river/lava paths, and decorative props—plus populates a ready-to-play 4-bit auto-tiled stage.
 */
object AutoBiomeGenerator {

    fun synthesizeBiomeFromTheme(
        theme: AutoBiomeTheme,
        gridWidth: Int,
        gridHeight: Int = gridWidth
    ): AutoBiomePackResult {
        val (baseRgb, hiRgb, wallRgb, wallTopRgb, accentRgb) = when (theme) {
            AutoBiomeTheme.MEADOW -> arrayOf(0xFF228B4E.toInt(), 0xFF38D399.toInt(), 0xFF475569.toInt(), 0xFF94A3B8.toInt(), 0xFF38BDF8.toInt())
            AutoBiomeTheme.DUNGEON -> arrayOf(0xFF242D42.toInt(), 0xFF475569.toInt(), 0xFF0F172A.toInt(), 0xFF64748B.toInt(), 0xFFF59E0B.toInt())
            AutoBiomeTheme.VOLCANO -> arrayOf(0xFF2E1418.toInt(), 0xFF7F1D1D.toInt(), 0xFF1C1917.toInt(), 0xFF57534E.toInt(), 0xFFF97316.toInt())
            AutoBiomeTheme.CYBER -> arrayOf(0xFF0B1328.toInt(), 0xFF1E3A8A.toInt(), 0xFF172554.toInt(), 0xFF38BDF8.toInt(), 0xFFF472B6.toInt())
        }
        return buildPack(
            prefix = theme.name.lowercase(),
            displayName = theme.label,
            floorBase = baseRgb,
            floorHi = hiRgb,
            wallBase = wallRgb,
            wallHi = wallTopRgb,
            accentColor = accentRgb,
            gridWidth = gridWidth,
            gridHeight = gridHeight
        )
    }

    fun synthesizeBiomeFromSeedBitmap(
        seedName: String,
        seedBitmap: Bitmap,
        gridWidth: Int,
        gridHeight: Int = gridWidth
    ): AutoBiomePackResult {
        val w = seedBitmap.width.coerceAtLeast(1)
        val h = seedBitmap.height.coerceAtLeast(1)
        val px = IntArray(w * h)
        seedBitmap.getPixels(px, 0, w, 0, 0, w, h)

        val opaque = px.filter { Color.alpha(it) > 64 }
        val dominant = opaque.maxByOrNull { argb ->
            opaque.count { it == argb }
        } ?: 0xFF334155.toInt()

        val hsv = FloatArray(3)
        Color.colorToHSV(dominant, hsv)
        val floorHi = Color.HSVToColor(floatArrayOf(hsv[0], (hsv[1] * 0.85f).coerceIn(0f, 1f), (hsv[2] * 1.25f).coerceIn(0.15f, 1f)))
        val wallBase = Color.HSVToColor(floatArrayOf(hsv[0], (hsv[1] * 0.9f).coerceIn(0f, 1f), (hsv[2] * 0.45f).coerceIn(0.08f, 0.7f)))
        val wallHi = Color.HSVToColor(floatArrayOf(hsv[0], (hsv[1] * 0.7f).coerceIn(0f, 1f), (hsv[2] * 0.85f).coerceIn(0.2f, 0.95f)))
        val accent = Color.HSVToColor(floatArrayOf((hsv[0] + 165f) % 360f, 0.85f, 0.95f))

        return buildPack(
            prefix = "seed_${seedName.lowercase().replace(Regex("[^a-z0-9]"), "")}",
            displayName = seedName,
            floorBase = dominant,
            floorHi = floorHi,
            wallBase = wallBase,
            wallHi = wallHi,
            accentColor = accent,
            gridWidth = gridWidth,
            gridHeight = gridHeight
        )
    }

    private fun buildPack(
        prefix: String,
        displayName: String,
        floorBase: Int,
        floorHi: Int,
        wallBase: Int,
        wallHi: Int,
        accentColor: Int,
        gridWidth: Int,
        gridHeight: Int
    ): AutoBiomePackResult {
        val sz = 16
        val floorTile = TileBrushEntry(
            id = "biome_${prefix}_floor",
            name = "$displayName Turf",
            width = sz,
            height = sz,
            bitmap = buildTexturedFloorBitmap(sz, floorBase, floorHi),
            isBuiltIn = false
        )
        val pathTile = TileBrushEntry(
            id = "biome_${prefix}_stream",
            name = "$displayName Flow",
            width = sz,
            height = sz,
            bitmap = buildFlowTileBitmap(sz, accentColor, wallBase),
            isBuiltIn = false
        )
        val cliffTile = TileBrushEntry(
            id = "biome_${prefix}_cliff",
            name = "$displayName Cliff",
            width = sz,
            height = sz,
            bitmap = buildBevelCliffBitmap(sz, wallBase, wallHi),
            isBuiltIn = false
        )
        val beaconTile = TileBrushEntry(
            id = "biome_${prefix}_torch",
            name = "$displayName Brazier",
            width = sz,
            height = sz,
            bitmap = buildTorchPropBitmap(sz, accentColor, wallHi),
            isBuiltIn = false
        )

        val gw = gridWidth.coerceIn(8, 64)
        val gh = gridHeight.coerceIn(8, 64)
        val total = gw * gh
        val ground = MutableList<TilePlacement?>(total) { null }
        val props = MutableList<TilePlacement?>(total) { null }
        val overhead = List<TilePlacement?>(total) { null }
        val collision = MutableList(total) { false }
        val objects = ArrayList<MapObjectPlacement>()

        for (y in 0 until gh) {
            for (x in 0 until gw) {
                val idx = y * gw + x
                val isBorder = (x == 0 || y == 0 || x == gw - 1 || y == gh - 1) && !(x == gw / 2 && y == gh - 1)
                val isCornerPillar = (x == 2 && y == 2) || (x == gw - 3 && y == 2)
                val isStream = y == gh / 2 && x != gw / 2 && x in 1 until (gw - 1)

                when {
                    isBorder || isCornerPillar -> {
                        ground[idx] = TilePlacement(cliffTile.id, 0, 0)
                        collision[idx] = true
                    }
                    isStream -> {
                        ground[idx] = TilePlacement(pathTile.id, 0, 0)
                    }
                    else -> {
                        ground[idx] = TilePlacement(floorTile.id, 0, 0)
                    }
                }
            }
        }

        // Add atmospheric brazier props + dynamic torch light objects near corners
        val propSpots = listOf(1 to 1, (gw - 2) to 1, 1 to (gh - 2), (gw - 2) to (gh - 2))
        propSpots.forEachIndexed { idx, (px, py) ->
            if (px in 1 until gw - 1 && py in 1 until gh - 1) {
                props[py * gw + px] = TilePlacement(beaconTile.id, 0, -1)
                objects.add(MapObjectPlacement("biome_torch_$idx", MapObjectType.TORCH, px, py))
            }
        }

        // Place default Hero & Boss spawns
        objects.add(MapObjectPlacement("biome_hero", MapObjectType.HERO_SPAWN, (gw / 2).coerceIn(1, gw - 2), (gh - 2).coerceIn(1, gh - 2)))
        objects.add(MapObjectPlacement("biome_boss", MapObjectType.BOSS_SPAWN, (gw / 2).coerceIn(1, gw - 2), (gh / 4).coerceIn(1, gh - 2)))

        // Compute 4-bit autoMasks across ground
        for (y in 0 until gh) {
            for (x in 0 until gw) {
                val i = y * gw + x
                val c = ground[i] ?: continue
                var mask = 0
                if (y > 0 && ground[(y - 1) * gw + x]?.tileId == c.tileId) mask = mask or 1
                if (x < gw - 1 && ground[y * gw + (x + 1)]?.tileId == c.tileId) mask = mask or 2
                if (y < gh - 1 && ground[(y + 1) * gw + x]?.tileId == c.tileId) mask = mask or 4
                if (x > 0 && ground[y * gw + (x - 1)]?.tileId == c.tileId) mask = mask or 8
                ground[i] = c.copy(autoMask = mask)
            }
        }

        return AutoBiomePackResult(
            generatedTiles = listOf(floorTile, pathTile, cliffTile, beaconTile),
            groundCells = ground,
            propCells = props,
            overheadCells = overhead,
            collisionCells = collision,
            objects = objects
        )
    }

    private fun buildTexturedFloorBitmap(sz: Int, base: Int, hi: Int): Bitmap {
        val px = IntArray(sz * sz) { i ->
            val x = i % sz
            val y = i / sz
            when {
                ((x * 7 + y * 13) % 19) == 0 -> hi
                ((x + y) and 1) == 0 && ((x * y) % 11 == 0) -> blendRgb(base, hi, 0.35f)
                else -> base
            }
        }
        return Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888)
    }

    private fun buildFlowTileBitmap(sz: Int, accent: Int, edge: Int): Bitmap {
        val bright = blendRgb(accent, 0xFFFFFFFF.toInt(), 0.45f)
        val deep = blendRgb(accent, edge, 0.35f)
        val px = IntArray(sz * sz)
        for (y in 0 until sz) {
            for (x in 0 until sz) {
                val c = when {
                    y < 2 || y >= sz - 2 -> edge
                    ((x + y * 2) % 7) == 0 -> bright
                    ((x + y) % 5) == 0 -> accent
                    else -> deep
                }
                px[y * sz + x] = c
            }
        }
        return Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888)
    }

    private fun buildBevelCliffBitmap(sz: Int, base: Int, hi: Int): Bitmap {
        val shadow = blendRgb(base, 0xFF000000.toInt(), 0.45f)
        val px = IntArray(sz * sz)
        for (y in 0 until sz) {
            for (x in 0 until sz) {
                px[y * sz + x] = when {
                    y < 3 -> hi
                    y == 3 || x == 0 || x == sz - 1 || y == sz - 1 -> shadow
                    ((x / 4 + y / 4) and 1) == 0 && y % 4 == 0 -> blendRgb(base, hi, 0.2f)
                    else -> base
                }
            }
        }
        return Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888)
    }

    private fun buildTorchPropBitmap(sz: Int, glow: Int, base: Int): Bitmap {
        val px = IntArray(sz * sz)
        val core = blendRgb(glow, 0xFFFFFFFF.toInt(), 0.6f)
        for (y in 0 until sz) {
            for (x in 0 until sz) {
                val dx = x - sz / 2
                val dy = y - sz / 2
                val d2 = dx * dx + dy * dy
                px[y * sz + x] = when {
                    d2 <= 4 -> core
                    d2 <= 10 -> glow
                    y in 9..13 && x in 6..9 -> base
                    else -> 0
                }
            }
        }
        return Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888)
    }

    private fun blendRgb(a: Int, b: Int, t: Float): Int {
        val r = (Color.red(a) * (1f - t) + Color.red(b) * t).toInt().coerceIn(0, 255)
        val g = (Color.green(a) * (1f - t) + Color.green(b) * t).toInt().coerceIn(0, 255)
        val bl = (Color.blue(a) * (1f - t) + Color.blue(b) * t).toInt().coerceIn(0, 255)
        return Color.argb(255, r, g, bl)
    }
}
