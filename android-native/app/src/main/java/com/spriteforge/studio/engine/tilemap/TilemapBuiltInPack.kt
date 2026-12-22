package com.spriteforge.studio.engine.tilemap

import android.graphics.Bitmap
import com.spriteforge.studio.ui.tilemap.TileBrushEntry

/**
 * Built-in 16×16 pixel-art starter tile pack (24 cohesive original tiles).
 * Gives creators terrain, water/lava, walls, roofs, bridges, stairs, doors, nature, and props out of the box.
 */
object TilemapBuiltInPack {

    val solidSuggestionIds: Set<String> = setOf(
        "builtin_water",
        "builtin_deep_water",
        "builtin_lava",
        "builtin_brick",
        "builtin_cliff",
        "builtin_roof_red",
        "builtin_roof_slate",
        "builtin_fence",
        "builtin_rock",
        "builtin_chest"
    )

    fun createBuiltInTiles(): List<TileBrushEntry> = listOf(
        // Terrain (10)
        makeTile("builtin_grass", "Grass", ::paintGrass),
        makeTile("builtin_dirt", "Dirt", ::paintDirt),
        makeTile("builtin_sand", "Sand", ::paintSand),
        makeTile("builtin_snow", "Snow", ::paintSnow),
        makeTile("builtin_stone", "Stone", ::paintStone),
        makeTile("builtin_path", "Path", ::paintCobblePath),
        makeTile("builtin_wood", "Wood", ::paintWoodFloor),
        makeTile("builtin_water", "Water", ::paintWater),
        makeTile("builtin_deep_water", "Deep", ::paintDeepWater),
        makeTile("builtin_lava", "Lava", ::paintLava),
        // Structures (8)
        makeTile("builtin_brick", "Brick", ::paintBrick),
        makeTile("builtin_cliff", "Cliff", ::paintCliff),
        makeTile("builtin_roof_red", "Roof Red", ::paintRoofRed),
        makeTile("builtin_roof_slate", "Roof Blue", ::paintRoofSlate),
        makeTile("builtin_bridge", "Bridge", ::paintBridge),
        makeTile("builtin_stairs", "Stairs", ::paintStairs),
        makeTile("builtin_door", "Door", ::paintDoor),
        makeTile("builtin_fence", "Fence", ::paintFence),
        // Nature & Props (6)
        makeTile("builtin_tree", "Tree Top", ::paintTreeCanopy),
        makeTile("builtin_bush", "Bush", ::paintBush),
        makeTile("builtin_rock", "Rock", ::paintRock),
        makeTile("builtin_flower", "Flower", ::paintFlower),
        makeTile("builtin_chest", "Chest", ::paintChest),
        makeTile("builtin_torch", "Torch", ::paintTorch)
    )

    private fun makeTile(id: String, name: String, painter: (Int, Int) -> Int): TileBrushEntry {
        val sz = 16
        val px = IntArray(sz * sz) { idx -> painter(idx % sz, idx / sz) }
        val bmp = Bitmap.createBitmap(px, sz, sz, Bitmap.Config.ARGB_8888)
        return TileBrushEntry(
            id = id,
            name = name,
            width = sz,
            height = sz,
            bitmap = bmp,
            isBuiltIn = true
        )
    }

    private fun hash(x: Int, y: Int): Int = (((x * 73856093) xor (y * 19349663)) ushr 4) and 0xFF

    private fun paintGrass(x: Int, y: Int): Int {
        val h = hash(x, y)
        return when {
            (x + y * 3) % 11 == 0 -> 0xFF68D391.toInt()
            h < 42 -> 0xFF22543D.toInt()
            h < 120 -> 0xFF38A169.toInt()
            else -> 0xFF2F855A.toInt()
        }
    }

    private fun paintDirt(x: Int, y: Int): Int {
        val h = hash(x + 3, y + 7)
        return when {
            h < 30 -> 0xFF5C3A21.toInt()
            h < 90 -> 0xFF784E2D.toInt()
            h > 235 -> 0xFFA4754B.toInt()
            else -> 0xFF8C5A34.toInt()
        }
    }

    private fun paintSand(x: Int, y: Int): Int {
        val h = hash(x + 11, y + 5)
        val ripple = (y % 5 == 2 && (x + y) % 6 < 3)
        return when {
            ripple -> 0xFFD9B26F.toInt()
            h < 28 -> 0xFFCFA55E.toInt()
            h > 228 -> 0xFFFDE68A.toInt()
            else -> 0xFFE8C882.toInt()
        }
    }

    private fun paintSnow(x: Int, y: Int): Int {
        val h = hash(x + 19, y + 2)
        return when {
            h < 24 -> 0xFFBFDBFE.toInt()
            h < 70 -> 0xFFDBEAFE.toInt()
            h > 210 -> 0xFFFFFFFF.toInt()
            else -> 0xFFEFF6FF.toInt()
        }
    }

    private fun paintStone(x: Int, y: Int): Int {
        val isSeam = x == 0 || y == 0 || (y == 8) || (x == 8 && y < 8) || (x == 4 && y >= 8)
        if (isSeam) return 0xFF334155.toInt()
        if (x == 1 || y == 1 || y == 9) return 0xFF94A3B8.toInt()
        if (x == 15 || y == 15 || y == 7) return 0xFF475569.toInt()
        val h = ((x * 37) xor (y * 91)) and 7
        return if (h == 0) 0xFF475569.toInt() else 0xFF64748B.toInt()
    }

    private fun paintCobblePath(x: Int, y: Int): Int {
        val mx = (x + (y / 4) * 3) % 5
        val my = y % 4
        if (mx == 0 || my == 0) return 0xFF5C4B3B.toInt()
        val h = hash(x / 5, y / 4)
        return when {
            my == 1 && mx == 1 -> 0xFFD6C7B2.toInt()
            h < 90 -> 0xFF9E8D78.toInt()
            h < 180 -> 0xFFB8A894.toInt()
            else -> 0xFF8C7A66.toInt()
        }
    }

    private fun paintWoodFloor(x: Int, y: Int): Int {
        if (y % 4 == 0) return 0xFF452714.toInt()
        val plankSeam = (y / 4) * 5 + 3
        if ((x + plankSeam) % 12 == 0) return 0xFF452714.toInt()
        if (y % 4 == 1) return 0xFFB47842.toInt()
        val grain = hash(x, y / 4)
        return if (grain < 70) 0xFF7C4A21.toInt() else 0xFF9A6030.toInt()
    }

    private fun paintWater(x: Int, y: Int): Int {
        val wave = ((x + (y / 4) * 3) % 8 == 0 && (y % 4 == 1)) || ((x + 4) % 8 == 0 && y % 4 == 3)
        if (wave) return 0xFF7DD3FC.toInt()
        if (((x * 13 + y * 29) % 17) == 0) return 0xFF38BDF8.toInt()
        return if ((y % 4) == 0) 0xFF0369A1.toInt() else 0xFF0284C7.toInt()
    }

    private fun paintDeepWater(x: Int, y: Int): Int {
        val wave = ((x + (y / 4) * 2) % 9 == 0 && (y % 4 == 2))
        if (wave) return 0xFF0284C7.toInt()
        val h = hash(x, y)
        return if (h < 60) 0xFF0C2A4D.toInt() else 0xFF075985.toInt()
    }

    private fun paintLava(x: Int, y: Int): Int {
        val swirl = ((x + y) % 7 == 0) || (((x * 3 - y * 2) and 15) == 1)
        val hot = ((x * 5 + y * 3) % 13 == 0)
        return when {
            hot -> 0xFFFDE047.toInt()
            swirl -> 0xFFFB923C.toInt()
            hash(x, y) < 80 -> 0xFF991B1B.toInt()
            else -> 0xFFDC2626.toInt()
        }
    }

    private fun paintBrick(x: Int, y: Int): Int {
        val row = y / 4
        val rowY = y % 4
        val brickX = (x + (row and 1) * 4) % 8
        if (rowY == 0 || brickX == 0) return 0xFF451A03.toInt()
        if (rowY == 1 || brickX == 1) return 0xFFEA580C.toInt()
        return if (((x + y) % 5) == 0) 0xFF9A3412.toInt() else 0xFFC2410C.toInt()
    }

    private fun paintCliff(x: Int, y: Int): Int {
        return when {
            y == 0 || y == 1 -> 0xFF94A3B8.toInt()
            y == 2 -> 0xFF64748B.toInt()
            y == 3 || y == 15 -> 0xFF1E293B.toInt()
            x == 0 || x == 15 -> 0xFF0F172A.toInt()
            (x + y * 2) % 7 == 0 -> 0xFF334155.toInt()
            y % 4 == 0 && (x / 4 + y / 4) % 2 == 0 -> 0xFF475569.toInt()
            else -> 0xFF283548.toInt()
        }
    }

    private fun paintRoofRed(x: Int, y: Int): Int {
        val tileRow = y / 4
        val ry = y % 4
        val rx = (x + (tileRow and 1) * 2) % 4
        if (ry == 3) return 0xFF7F1D1D.toInt()
        if (rx == 0) return 0xFF991B1B.toInt()
        if (ry == 0) return 0xFFF87171.toInt()
        return 0xFFDC2626.toInt()
    }

    private fun paintRoofSlate(x: Int, y: Int): Int {
        val tileRow = y / 4
        val ry = y % 4
        val rx = (x + (tileRow and 1) * 2) % 4
        if (ry == 3) return 0xFF172554.toInt()
        if (rx == 0) return 0xFF1E3A8A.toInt()
        if (ry == 0) return 0xFF60A5FA.toInt()
        return 0xFF2563EB.toInt()
    }

    private fun paintBridge(x: Int, y: Int): Int {
        if (y == 0 || y == 15) return 0xFF452714.toInt()
        if (y == 1 || y == 14) return 0xFFB47842.toInt()
        if (x % 4 == 0) return 0xFF452714.toInt()
        if (x % 4 == 1) return 0xFFC2884F.toInt()
        return 0xFF8C5A2B.toInt()
    }

    private fun paintStairs(x: Int, y: Int): Int {
        val step = y % 4
        if (x == 0 || x == 15) return 0xFF334155.toInt()
        if (x == 1 || x == 14) return 0xFF64748B.toInt()
        return when (step) {
            0 -> 0xFFCBD5E1.toInt()
            1 -> 0xFF94A3B8.toInt()
            2 -> 0xFF64748B.toInt()
            else -> 0xFF334155.toInt()
        }
    }

    private fun paintDoor(x: Int, y: Int): Int {
        // Stone archway with arched wooden door
        if (x < 2 || x > 13 || y < 1) return 0xFF475569.toInt()
        if (x == 2 || x == 13 || y == 1) return 0xFF1E293B.toInt()
        val isHandle = x == 10 && y in 8..9
        if (isHandle) return 0xFFFACC15.toInt()
        if (x == 7 || x == 8) return 0xFF451A03.toInt()
        if (y == 2 || y == 15) return 0xFF451A03.toInt()
        return if ((x + y) % 5 == 0) 0xFF78350F.toInt() else 0xFF92400E.toInt()
    }

    private fun paintFence(x: Int, y: Int): Int {
        val isPost = x in 2..4 || x in 11..13
        val isRail = y in 5..6 || y in 10..11
        return when {
            isPost && y in 3..14 -> if (x == 2 || x == 11) 0xFFB47842.toInt() else 0xFF7C4A21.toInt()
            isRail -> if (y == 5 || y == 10) 0xFFC2884F.toInt() else 0xFF8C5A2B.toInt()
            else -> 0
        }
    }

    private fun paintTreeCanopy(x: Int, y: Int): Int {
        val dx = x - 7.5f
        val dy = y - 7.0f
        val d2 = dx * dx + dy * dy
        if (d2 > 49f) return 0
        if (d2 > 36f) return 0xFF14532D.toInt()
        val h = hash(x, y)
        return when {
            dy < -2f && h > 110 -> 0xFF4ADE80.toInt()
            dy > 2.5f -> 0xFF15803D.toInt()
            h < 70 -> 0xFF166534.toInt()
            else -> 0xFF22C55E.toInt()
        }
    }

    private fun paintBush(x: Int, y: Int): Int {
        val dx = x - 7.5f
        val dy = y - 9.5f
        val d2 = (dx * dx) / 36f + (dy * dy) / 20f
        if (d2 > 1.0f) return 0
        if (d2 > 0.78f) return 0xFF14532D.toInt()
        if ((x == 5 && y == 8) || (x == 10 && y == 9)) return 0xFFF43F5E.toInt() // berries
        return if (y < 9) 0xFF22C55E.toInt() else 0xFF15803D.toInt()
    }

    private fun paintRock(x: Int, y: Int): Int {
        val dx = x - 7.5f
        val dy = y - 9.5f
        val d2 = (dx * dx) / 34f + (dy * dy) / 24f
        if (d2 > 1.0f) return 0
        if (d2 > 0.80f) return 0xFF1E293B.toInt()
        return when {
            dy < -1.5f && dx < 1.5f -> 0xFFCBD5E1.toInt()
            dy > 1.5f -> 0xFF475569.toInt()
            else -> 0xFF64748B.toInt()
        }
    }

    private fun paintFlower(x: Int, y: Int): Int {
        val cx = x - 7
        val cy = y - 6
        return when {
            x == 7 && y in 9..14 -> 0xFF16A34A.toInt()
            (x == 6 && y == 11) || (x == 8 && y == 12) -> 0xFF22C55E.toInt()
            cx in -1..1 && cy in -1..1 && !(cx == 0 && cy == 0) -> 0xFFFB7185.toInt()
            cx == 0 && cy == 0 -> 0xFFFACC15.toInt()
            (x == 3 && y == 10) || (x == 12 && y == 9) -> 0xFFFDE047.toInt()
            else -> 0
        }
    }

    private fun paintChest(x: Int, y: Int): Int {
        if (x !in 2..13 || y !in 5..14) return 0
        if (x == 2 || x == 13 || y == 5 || y == 14) return 0xFF451A03.toInt()
        if (y == 9) return 0xFFFACC15.toInt()
        if (x in 7..8 && y in 8..10) return 0xFFFDE047.toInt()
        if (x == 4 || x == 11) return 0xFFD97706.toInt()
        return if (y < 9) 0xFFB45309.toInt() else 0xFF78350F.toInt()
    }

    private fun paintTorch(x: Int, y: Int): Int {
        val dx = x - 7.5f
        val dy = y - 5.0f
        val d2 = dx * dx + dy * dy
        return when {
            d2 <= 3.5f -> 0xFFFEF08A.toInt()
            d2 <= 8.5f -> 0xFFFB923C.toInt()
            d2 <= 12.5f && y <= 6 -> 0xFFEA580C.toInt()
            x in 7..8 && y in 8..14 -> 0xFF78350F.toInt()
            x in 6..9 && y == 8 -> 0xFF94A3B8.toInt()
            else -> 0
        }
    }
}
