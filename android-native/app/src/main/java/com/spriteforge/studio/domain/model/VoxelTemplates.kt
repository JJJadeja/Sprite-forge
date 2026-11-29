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
        val metal = 0xFFC0CBDC.toInt()
        val gold = 0xFFFEAE34.toInt()
        val visor = 0xFF0099DB.toInt()
        val matte = 0xFF733E39.toInt()
        val blocks = ArrayList<VoxelBlock>()

        for (x in 4..7) {
            for (z in 4..7) {
                blocks.add(VoxelBlock(x, 0, z, matte))
            }
        }
        for (y in 1..3) {
            for (x in 4..7) {
                for (z in 4..7) {
                    val c = if (y == 2 && z == 7 && (x == 5 || x == 6)) gold else metal
                    blocks.add(VoxelBlock(x, y, z, c))
                }
            }
        }
        for (y in 4..6) {
            for (x in 4..7) {
                for (z in 4..7) {
                    val c = if (y == 5 && z == 7 && (x == 5 || x == 6)) visor else metal
                    blocks.add(VoxelBlock(x, y, z, c))
                }
            }
        }
        blocks.add(VoxelBlock(5, 7, 5, gold))
        blocks.add(VoxelBlock(6, 7, 5, gold))

        VoxelTemplate(
            id = "hero_bot",
            name = "Hero Bot",
            gridSize = 12,
            voxels = blocks,
            materials = mapOf(
                metal to VoxelMaterialProperties(metallic = 0.88f, roughness = 0.18f),
                gold to VoxelMaterialProperties(metallic = 0.94f, roughness = 0.22f),
                visor to VoxelMaterialProperties(metallic = 0.12f, roughness = 0.16f),
                matte to VoxelMaterialProperties(metallic = 0.00f, roughness = 0.88f)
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
