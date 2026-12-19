package com.spriteforge.studio.domain.model

data class VoxelTemplate(
    val id: String,
    val name: String,
    val gridSize: Int,
    val voxels: List<VoxelBlock>,
    val materials: Map<Int, VoxelMaterialProperties>
)

object VoxelTemplates {

    val HERO_BOT: VoxelTemplate by lazy {
        val armor = 0xFF94A3B8.toInt()
        val armorLight = 0xFFD0DCE8.toInt()
        val gold = 0xFFFEAE34.toInt()
        val visor = 0xFF00D8FF.toInt()
        val frame = 0xFF334155.toInt()
        val blocks = LinkedHashMap<Triple<Int, Int, Int>, Int>()

        fun put(x: Int, y: Int, z: Int, c: Int) {
            if (x in 0..11 && y in 0..11 && z in 0..11) {
                blocks[Triple(x, y, z)] = c
            }
        }
        fun box(x0: Int, y0: Int, z0: Int, x1: Int, y1: Int, z1: Int, c: Int) {
            for (y in y0..y1) {
                for (x in x0..x1) {
                    for (z in z0..z1) put(x, y, z, c)
                }
            }
        }

        // Boots & separated legs
        box(3, 0, 4, 4, 0, 7, frame)
        box(7, 0, 4, 8, 0, 7, frame)
        put(3, 0, 8, frame); put(4, 0, 8, frame)
        put(7, 0, 8, frame); put(8, 0, 8, frame)
        box(3, 1, 5, 4, 2, 7, armor)
        box(7, 1, 5, 8, 2, 7, armor)

        // Pelvis / belt
        box(3, 3, 5, 8, 3, 7, frame)
        put(5, 3, 7, gold); put(6, 3, 7, gold)

        // Broad chest armor + glowing core
        box(3, 4, 4, 8, 6, 7, armor)
        box(4, 5, 7, 7, 6, 7, armorLight)
        put(5, 5, 7, visor); put(6, 5, 7, visor)

        // Shoulder pauldrons & arms
        box(1, 5, 5, 2, 6, 7, armorLight)
        box(9, 5, 5, 10, 6, 7, armorLight)
        put(1, 6, 6, gold); put(10, 6, 6, gold)
        box(1, 3, 5, 2, 4, 6, armor)
        box(9, 3, 5, 10, 4, 6, armor)
        put(1, 2, 6, frame); put(10, 2, 6, frame)

        // Compact jetpack on back
        box(4, 4, 3, 7, 6, 3, frame)
        put(4, 3, 3, visor); put(7, 3, 3, visor)

        // Head + glowing visor + crest
        box(4, 7, 4, 7, 9, 7, armorLight)
        box(4, 8, 7, 7, 8, 7, visor)
        put(4, 9, 7, armor); put(7, 9, 7, armor)
        // Top fin / antenna ears
        box(5, 10, 5, 6, 10, 6, gold)
        put(3, 9, 5, gold); put(8, 9, 5, gold)

        val voxelList = blocks.entries.map { (pos, col) ->
            VoxelBlock(pos.first, pos.second, pos.third, col)
        }

        VoxelTemplate(
            id = "hero_bot",
            name = "Hero Bot",
            gridSize = 12,
            voxels = voxelList,
            materials = mapOf(
                armor to VoxelMaterialProperties(metallic = 0.84f, roughness = 0.24f),
                armorLight to VoxelMaterialProperties(metallic = 0.90f, roughness = 0.16f),
                gold to VoxelMaterialProperties(metallic = 0.95f, roughness = 0.18f),
                visor to VoxelMaterialProperties(metallic = 0.10f, roughness = 0.14f, emissive = 0.88f),
                frame to VoxelMaterialProperties(metallic = 0.35f, roughness = 0.65f)
            )
        )
    }

    val PIXEL_SWORD: VoxelTemplate by lazy {
        val steel = 0xFFD0DCE8.toInt()
        val edge = 0xFF8B9BB4.toInt()
        val gold = 0xFFFEAE34.toInt()
        val grip = 0xFF733E39.toInt()
        val gem = 0xFF38B764.toInt()
        val blocks = ArrayList<VoxelBlock>()

        // Pommel & hilt
        blocks.add(VoxelBlock(2, 1, 5, gem))
        blocks.add(VoxelBlock(2, 1, 6, gem))
        blocks.add(VoxelBlock(3, 2, 5, grip))
        blocks.add(VoxelBlock(3, 2, 6, grip))
        blocks.add(VoxelBlock(4, 3, 5, grip))
        blocks.add(VoxelBlock(4, 3, 6, grip))

        // Crossguard
        for (o in -2..2) {
            blocks.add(VoxelBlock(5 - o, 4 + o, 5, gold))
            blocks.add(VoxelBlock(5 - o, 4 + o, 6, gold))
        }

        // Diagonal blade
        for (i in 1..5) {
            val bx = 5 + i
            val by = 4 + i
            blocks.add(VoxelBlock(bx, by, 5, steel))
            blocks.add(VoxelBlock(bx, by, 6, steel))
            if (i < 5) {
                blocks.add(VoxelBlock(bx - 1, by, 5, edge))
                blocks.add(VoxelBlock(bx, by - 1, 6, edge))
            }
        }

        VoxelTemplate(
            id = "pixel_sword",
            name = "Pixel Sword",
            gridSize = 12,
            voxels = blocks,
            materials = mapOf(
                steel to VoxelMaterialProperties(metallic = 0.96f, roughness = 0.12f),
                edge to VoxelMaterialProperties(metallic = 0.86f, roughness = 0.24f),
                gold to VoxelMaterialProperties(metallic = 0.94f, roughness = 0.20f),
                grip to VoxelMaterialProperties(metallic = 0.00f, roughness = 0.85f),
                gem to VoxelMaterialProperties(metallic = 0.15f, roughness = 0.08f)
            )
        )
    }

    val TREASURE_CHEST: VoxelTemplate by lazy {
        val wood = 0xFF8B4513.toInt()
        val darkWood = 0xFF5A2D0C.toInt()
        val iron = 0xFF94A3B8.toInt()
        val gold = 0xFFFEAE34.toInt()
        val blocks = ArrayList<VoxelBlock>()

        for (x in 3..8) {
            for (z in 4..7) {
                for (y in 0..3) {
                    val isEdge = x == 3 || x == 8
                    val color = when {
                        y == 2 && z == 7 && (x == 5 || x == 6) -> gold
                        isEdge -> iron
                        y == 0 -> darkWood
                        else -> wood
                    }
                    blocks.add(VoxelBlock(x, y, z, color))
                }
            }
        }
        // Rounded top lid
        for (x in 3..8) {
            for (z in 4..7) {
                val color = if (x == 3 || x == 8) iron else wood
                blocks.add(VoxelBlock(x, 4, z, color))
            }
        }
        for (x in 3..8) {
            for (z in 5..6) {
                val color = if (x == 3 || x == 8) iron else wood
                blocks.add(VoxelBlock(x, 5, z, color))
            }
        }

        VoxelTemplate(
            id = "treasure_chest",
            name = "Chest",
            gridSize = 12,
            voxels = blocks,
            materials = mapOf(
                wood to VoxelMaterialProperties(metallic = 0.0f, roughness = 0.78f),
                darkWood to VoxelMaterialProperties(metallic = 0.0f, roughness = 0.86f),
                iron to VoxelMaterialProperties(metallic = 0.88f, roughness = 0.30f),
                gold to VoxelMaterialProperties(metallic = 0.96f, roughness = 0.14f)
            )
        )
    }

    val PINE_TREE: VoxelTemplate by lazy {
        val bark = 0xFF5C3A21.toInt()
        val leafDark = 0xFF257153.toInt()
        val leafBright = 0xFF38B764.toInt()
        val tip = 0xFFA7F070.toInt()
        val blocks = ArrayList<VoxelBlock>()

        for (y in 0..2) {
            for (x in 5..6) {
                for (z in 5..6) {
                    blocks.add(VoxelBlock(x, y, z, bark))
                }
            }
        }
        for (x in 3..8) {
            for (z in 3..8) {
                blocks.add(VoxelBlock(x, 3, z, if ((x + z) % 2 == 0) leafDark else leafBright))
                blocks.add(VoxelBlock(x, 4, z, leafDark))
            }
        }
        for (x in 4..7) {
            for (z in 4..7) {
                blocks.add(VoxelBlock(x, 5, z, leafBright))
                blocks.add(VoxelBlock(x, 6, z, leafBright))
            }
        }
        for (x in 5..6) {
            for (z in 5..6) {
                blocks.add(VoxelBlock(x, 7, z, tip))
                blocks.add(VoxelBlock(x, 8, z, tip))
            }
        }

        VoxelTemplate(
            id = "pine_tree",
            name = "Pine Tree",
            gridSize = 12,
            voxels = blocks,
            materials = mapOf(
                bark to VoxelMaterialProperties(metallic = 0.0f, roughness = 0.92f),
                leafDark to VoxelMaterialProperties(metallic = 0.0f, roughness = 0.72f),
                leafBright to VoxelMaterialProperties(metallic = 0.02f, roughness = 0.62f),
                tip to VoxelMaterialProperties(metallic = 0.05f, roughness = 0.50f)
            )
        )
    }

    val ALL: List<VoxelTemplate> by lazy {
        listOf(HERO_BOT, PIXEL_SWORD, TREASURE_CHEST, PINE_TREE)
    }
}

enum class VoxelStampPreset(val label: String) {
    SPHERE("Sphere"),
    PILLAR("Pillar"),
    ARCH("Arch"),
    TREE("Tree"),
    CYLINDER("Cylinder"),
    RAMP("Ramp"),
    PYRAMID("Pyramid"),
    WALL("Wall");

    fun buildBlocks(
        anchorX: Int,
        anchorY: Int,
        anchorZ: Int,
        colorArgb: Int,
        gridSize: Int,
        rotationSteps: Int = 0
    ): List<VoxelBlock> {
        val offsets = when (this) {
            SPHERE -> buildList {
                for (dy in 0..2) {
                    for (dz in -1..1) {
                        for (dx in -1..1) {
                            val distSq = dx * dx + (dy - 1) * (dy - 1) + dz * dz
                            if (distSq <= 2) add(Triple(dx, dy, dz))
                        }
                    }
                }
            }
            PILLAR -> listOf(
                Triple(-1, 0, -1), Triple(0, 0, -1), Triple(1, 0, -1),
                Triple(-1, 0, 0), Triple(0, 0, 0), Triple(1, 0, 0),
                Triple(-1, 0, 1), Triple(0, 0, 1), Triple(1, 0, 1),
                Triple(0, 1, 0), Triple(0, 2, 0), Triple(0, 3, 0),
                Triple(-1, 4, 0), Triple(0, 4, 0), Triple(1, 4, 0),
                Triple(0, 4, -1), Triple(0, 4, 1)
            )
            ARCH -> listOf(
                Triple(-2, 0, 0), Triple(-2, 1, 0), Triple(-2, 2, 0), Triple(-2, 3, 0),
                Triple(2, 0, 0), Triple(2, 1, 0), Triple(2, 2, 0), Triple(2, 3, 0),
                Triple(-1, 3, 0), Triple(0, 4, 0), Triple(1, 3, 0),
                Triple(-1, 4, 0), Triple(1, 4, 0)
            )
            TREE -> buildList {
                add(Triple(0, 0, 0))
                add(Triple(0, 1, 0))
                for (dx in -1..1) {
                    for (dz in -1..1) {
                        add(Triple(dx, 2, dz))
                        if (kotlin.math.abs(dx) + kotlin.math.abs(dz) <= 1) {
                            add(Triple(dx, 3, dz))
                        }
                    }
                }
                add(Triple(0, 4, 0))
            }
            CYLINDER -> buildList {
                for (dy in 0..3) {
                    for (dz in -1..1) {
                        for (dx in -1..1) {
                            if (dx * dx + dz * dz <= 2) {
                                add(Triple(dx, dy, dz))
                            }
                        }
                    }
                }
            }
            RAMP -> buildList {
                for (dz in -1..2) {
                    val maxHeight = (dz + 1).coerceIn(0, 3)
                    for (dy in 0..maxHeight) {
                        for (dx in -1..1) {
                            add(Triple(dx, dy, dz))
                        }
                    }
                }
            }
            PYRAMID -> buildList {
                for (dx in -2..2) {
                    for (dz in -2..2) {
                        add(Triple(dx, 0, dz))
                    }
                }
                for (dx in -1..1) {
                    for (dz in -1..1) {
                        add(Triple(dx, 1, dz))
                    }
                }
                add(Triple(0, 2, 0))
            }
            WALL -> buildList {
                for (dy in 0..2) {
                    for (dx in -2..2) {
                        add(Triple(dx, dy, 0))
                    }
                }
            }
        }
        val rot = ((rotationSteps % 4) + 4) % 4
        return offsets.mapNotNull { (dx, dy, dz) ->
            val (rx, rz) = when (rot) {
                1 -> -dz to dx
                2 -> -dx to -dz
                3 -> dz to -dx
                else -> dx to dz
            }
            val bx = anchorX + rx
            val by = anchorY + dy
            val bz = anchorZ + rz
            if (bx in 0 until gridSize && by in 0 until gridSize && bz in 0 until gridSize) {
                val tint = if (this == TREE && dy <= 1) 0xFF6D4C2F.toInt() else colorArgb
                VoxelBlock(bx, by, bz, tint)
            } else null
        }
    }
}
