package com.spriteforge.studio.engine.model3d

import android.graphics.Color
import com.spriteforge.studio.domain.model.VoxelBlock
import com.spriteforge.studio.domain.model.VoxelMaterialProperties
import com.spriteforge.studio.domain.model.normalizedVoxelColor
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

enum class ForgeArchetype(val label: String) {
    HUMANOID_HERO("Hero / Knight"),
    MECH_GOLEM("Mech / Golem"),
    DRAGON_BEAST("Dragon / Beast"),
    SLIME_CREATURE("Slime / Creature"),
    WEAPON_SWORD("Blade / Weapon"),
    CRYSTAL_ITEM("Crystal / Potion"),
    CHEST_PROP("Chest / Prop"),
    TREE_NATURE("Tree / Nature"),
    BUILDING_PROP("Tower / Building"),
    VEHICLE_SHIP("Ship / Vehicle"),
    BOW_RANGED("Bow / Staff"),
    TORCH_PROP("Torch / Lantern")
}

enum class ForgePaletteTheme(
    val label: String,
    val primary: Int,
    val secondary: Int,
    val accentGlow: Int,
    val darkTrim: Int,
    val primaryMat: VoxelMaterialProperties,
    val secondaryMat: VoxelMaterialProperties,
    val accentMat: VoxelMaterialProperties
) {
    CYBER_NEON(
        label = "Cyber Neon",
        primary = 0xFF334155.toInt(),
        secondary = 0xFF64748B.toInt(),
        accentGlow = 0xFF00E5FF.toInt(),
        darkTrim = 0xFF0F172A.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.85f, roughness = 0.24f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.65f, roughness = 0.35f),
        accentMat = VoxelMaterialProperties(metallic = 0.10f, roughness = 0.16f, emissive = 0.90f)
    ),
    FROST_ICE(
        label = "Frost Ice",
        primary = 0xFF7DD3FC.toInt(),
        secondary = 0xFFE0F2FE.toInt(),
        accentGlow = 0xFF38BDF8.toInt(),
        darkTrim = 0xFF1E3A8A.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.30f, roughness = 0.14f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.12f, roughness = 0.22f),
        accentMat = VoxelMaterialProperties(metallic = 0.15f, roughness = 0.10f, emissive = 0.80f)
    ),
    INFERNO_LAVA(
        label = "Inferno Lava",
        primary = 0xFF7C2D12.toInt(),
        secondary = 0xFFEA580C.toInt(),
        accentGlow = 0xFFFACC15.toInt(),
        darkTrim = 0xFF27130C.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.20f, roughness = 0.72f, noise = 0.25f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.15f, roughness = 0.45f, emissive = 0.45f),
        accentMat = VoxelMaterialProperties(metallic = 0.05f, roughness = 0.20f, emissive = 0.95f)
    ),
    SHADOW_VOID(
        label = "Shadow Void",
        primary = 0xFF3B0764.toInt(),
        secondary = 0xFF6B21A8.toInt(),
        accentGlow = 0xFFE879F9.toInt(),
        darkTrim = 0xFF140724.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.42f, roughness = 0.38f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.20f, roughness = 0.55f),
        accentMat = VoxelMaterialProperties(metallic = 0.10f, roughness = 0.18f, emissive = 0.88f)
    ),
    ROYAL_GOLD(
        label = "Royal Gold",
        primary = 0xFFF59E0B.toInt(),
        secondary = 0xFFCBD5E1.toInt(),
        accentGlow = 0xFFEF4444.toInt(),
        darkTrim = 0xFF78350F.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.94f, roughness = 0.18f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.88f, roughness = 0.22f),
        accentMat = VoxelMaterialProperties(metallic = 0.15f, roughness = 0.14f, emissive = 0.75f)
    ),
    TOXIC_FOREST(
        label = "Toxic Forest",
        primary = 0xFF15803D.toInt(),
        secondary = 0xFF4ADE80.toInt(),
        accentGlow = 0xFFA3E635.toInt(),
        darkTrim = 0xFF14532D.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.05f, roughness = 0.78f, noise = 0.22f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.12f, roughness = 0.48f),
        accentMat = VoxelMaterialProperties(metallic = 0.08f, roughness = 0.20f, emissive = 0.82f)
    ),
    STEEL_KNIGHT(
        label = "Steel Knight",
        primary = 0xFF94A3B8.toInt(),
        secondary = 0xFFE2E8F0.toInt(),
        accentGlow = 0xFF38BDF8.toInt(),
        darkTrim = 0xFF334155.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.90f, roughness = 0.20f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.96f, roughness = 0.12f),
        accentMat = VoxelMaterialProperties(metallic = 0.10f, roughness = 0.18f, emissive = 0.72f)
    )
}

data class PromptForgeResult(
    val title: String,
    val summary: String,
    val archetype: ForgeArchetype,
    val theme: ForgePaletteTheme,
    val gridSize: Int,
    val voxels: List<VoxelBlock>,
    val materials: Map<Int, VoxelMaterialProperties>,
    val palette: List<Int>
)

/**
 * Pure Kotlin zero-dependency Offline Prompt-to-Voxel & Sprite Forge (minSdk 24 safe, <30 ms).
 * Parses natural-language descriptors (archetype, element, headgear, wings, weapons, scale)
 * and parametrically constructs a shaded 3D voxel model + PBR materials + retro palette.
 */
object OfflinePromptForgeEngine {

    val SAMPLE_PROMPTS: List<String> = listOf(
        "cyber samurai neon visor katana",
        "frost dragon boss wings glowing",
        "royal golden knight crown shield",
        "shadow wizard cloak staff",
        "lava mech golem cannon",
        "toxic emerald slime creature",
        "cyber starship neon thruster",
        "ancient oak tree forest",
        "arcane stone wizard tower",
        "inferno lantern torch glowing"
    )

    val SUBJECT_TAGS: List<String> = listOf(
        "hero", "dragon", "mech", "slime", "ship", "tree",
        "tower", "sword", "bow", "torch", "crystal", "chest"
    )

    val STYLE_TAGS: List<String> = listOf(
        "cyber", "frost", "lava", "shadow", "royal", "toxic"
    )

    val GEAR_TAGS: List<String> = listOf(
        "wings", "crown", "horns", "shield", "staff", "glowing"
    )

    /**
     * Toggles a keyword inside the prompt. When `exclusiveGroup` is supplied (e.g. SUBJECT_TAGS),
     * selecting a different tag in that group cleanly swaps out previous words from the same group
     * so mobile users can assemble prompts in 2–3 taps without manual backspacing.
     */
    fun toggleGroupTag(
        currentPrompt: String,
        tag: String,
        exclusiveGroup: List<String>? = null
    ): String {
        val cleanTag = tag.trim().lowercase()
        val words = currentPrompt.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .toMutableList()
        val alreadyHas = words.any { it.equals(cleanTag, ignoreCase = true) }
        if (exclusiveGroup != null) {
            val groupSet = exclusiveGroup.mapTo(HashSet()) { it.lowercase() }
            words.removeAll { it.lowercase() in groupSet }
            if (!alreadyHas) {
                words.add(0, cleanTag)
            }
        } else {
            if (alreadyHas) {
                words.removeAll { it.equals(cleanTag, ignoreCase = true) }
            } else {
                words.add(cleanTag)
            }
        }
        return words.joinToString(" ")
    }

    fun forgeFromPrompt(
        rawPrompt: String,
        variationSeed: Int = 0,
        highDetail24: Boolean = false
    ): PromptForgeResult {
        val clean = rawPrompt.trim().ifBlank { "cyber knight visor sword" }
        val lower = clean.lowercase()
        val tokens = lower.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }.toSet()
        val rng = Random(clean.hashCode() xor (variationSeed * 7919))

        val archetype = detectArchetype(tokens, lower)
        val theme = detectTheme(tokens, lower, rng)

        val hasWings = tokens.any { it in setOf("wing", "wings", "angel", "dragon", "demon", "bat", "fly") }
        val hasJetpack = tokens.any { it in setOf("jetpack", "thruster", "rocket", "mech", "cyber", "bot") }
        val hasHorns = tokens.any { it in setOf("horn", "horns", "demon", "dragon", "beast", "oni", "bull") }
        val hasCrown = tokens.any { it in setOf("crown", "king", "queen", "royal", "boss", "lord", "emperor") }
        val hasHood = tokens.any { it in setOf("hood", "cloak", "wizard", "mage", "rogue", "ninja", "assassin") }
        val hasSword = tokens.any { it in setOf("sword", "katana", "blade", "knight", "samurai", "paladin", "saber") }
        val hasStaff = tokens.any { it in setOf("staff", "wand", "mage", "wizard", "necromancer", "scepter") }
        val hasCannon = tokens.any { it in setOf("cannon", "gun", "blaster", "rifle", "mech", "turret") }
        val hasShield = tokens.any { it in setOf("shield", "tank", "guardian", "knight", "paladin") }
        val isGlowing = tokens.any { it in setOf("glow", "glowing", "neon", "visor", "laser", "arcane", "lava", "fire", "plasma") }

        val gridSize = 16
        val grid = HashMap<Triple<Int, Int, Int>, Int>(768)

        fun put(x: Int, y: Int, z: Int, color: Int) {
            if (x in 0 until gridSize && y in 0 until gridSize && z in 0 until gridSize) {
                grid[Triple(x, y, z)] = color.normalizedVoxelColor()
            }
        }

        fun box(x0: Int, y0: Int, z0: Int, x1: Int, y1: Int, z1: Int, color: Int) {
            for (y in y0..y1) {
                for (x in x0..x1) {
                    for (z in z0..z1) {
                        put(x, y, z, color)
                    }
                }
            }
        }

        val pColor = theme.primary.normalizedVoxelColor()
        val sColor = theme.secondary.normalizedVoxelColor()
        val gColor = theme.accentGlow.normalizedVoxelColor()
        val dColor = theme.darkTrim.normalizedVoxelColor()
        val highlightColor = blendColor(pColor, 0xFFFFFFFF.toInt(), 0.24f).normalizedVoxelColor()

        when (archetype) {
            ForgeArchetype.HUMANOID_HERO -> {
                // Boots / legs
                box(5, 0, 6, 6, 3, 9, dColor)
                box(9, 0, 6, 10, 3, 9, dColor)
                put(5, 0, 10, dColor); put(6, 0, 10, dColor)
                put(9, 0, 10, dColor); put(10, 0, 10, dColor)

                // Belt & Torso
                box(5, 4, 6, 10, 4, 9, sColor)
                box(5, 5, 6, 10, 8, 9, pColor)
                // Chest highlight / core
                put(7, 6, 9, gColor); put(8, 6, 9, gColor)
                put(7, 7, 9, highlightColor); put(8, 7, 9, highlightColor)

                // Shoulders & Arms
                box(3, 7, 6, 4, 8, 9, sColor)
                box(11, 7, 6, 12, 8, 9, sColor)
                box(3, 4, 7, 4, 6, 8, pColor)
                box(11, 4, 7, 12, 6, 8, pColor)

                // Head
                box(5, 9, 6, 10, 12, 9, if (hasHood) dColor else pColor)
                // Eyes / Visor
                box(6, 10, 9, 9, 10, 9, gColor)
                if (isGlowing || hasHood) {
                    put(6, 11, 9, sColor); put(9, 11, 9, sColor)
                }

                // Headgear
                if (hasCrown) {
                    put(5, 13, 6, 0xFFFACC15.toInt()); put(7, 13, 6, 0xFFFACC15.toInt())
                    put(8, 13, 6, 0xFFFACC15.toInt()); put(10, 13, 6, 0xFFFACC15.toInt())
                    put(5, 13, 9, 0xFFFACC15.toInt()); put(10, 13, 9, 0xFFFACC15.toInt())
                    put(7, 14, 7, gColor); put(8, 14, 7, gColor)
                } else if (hasHorns) {
                    put(4, 12, 7, sColor); put(3, 13, 7, sColor); put(3, 14, 8, gColor)
                    put(11, 12, 7, sColor); put(12, 13, 7, sColor); put(12, 14, 8, gColor)
                } else if (hasHood) {
                    box(5, 13, 5, 10, 13, 8, dColor)
                    box(6, 14, 5, 9, 14, 7, pColor)
                } else {
                    box(6, 13, 7, 9, 13, 8, highlightColor)
                }

                // Back attachments
                if (hasWings) {
                    for (step in 1..4) {
                        put(4 - step, 8 + step, 5, sColor)
                        put(11 + step, 8 + step, 5, sColor)
                        if (step >= 2) {
                            put(4 - step, 7 + step, 4, gColor)
                            put(11 + step, 7 + step, 4, gColor)
                        }
                    }
                } else if (hasJetpack) {
                    box(6, 6, 4, 9, 8, 5, sColor)
                    put(6, 5, 4, gColor); put(9, 5, 4, gColor)
                } else if (hasHood) {
                    box(5, 2, 5, 10, 8, 5, dColor)
                }

                // Right-hand Weapon
                when {
                    hasSword -> {
                        put(12, 5, 9, sColor)
                        for (i in 0..5) {
                            put(13, 6 + i, 10, if (i >= 3) gColor else highlightColor)
                        }
                    }
                    hasStaff -> {
                        for (y in 2..13) put(12, y, 9, dColor)
                        box(11, 13, 8, 13, 14, 10, gColor)
                    }
                    hasCannon -> {
                        box(11, 5, 8, 13, 6, 12, dColor)
                        put(12, 5, 13, gColor)
                    }
                }
                if (hasShield) {
                    box(2, 4, 9, 4, 8, 10, sColor)
                    put(3, 6, 10, gColor)
                }
            }

            ForgeArchetype.MECH_GOLEM -> {
                // Heavy wide legs
                box(4, 0, 5, 6, 4, 9, dColor)
                box(9, 0, 5, 11, 4, 9, dColor)
                // Broad armored torso
                box(3, 5, 5, 12, 10, 10, pColor)
                box(6, 7, 10, 9, 9, 10, gColor)
                // Massive pauldrons & arms
                box(1, 7, 6, 3, 11, 9, sColor)
                box(12, 7, 6, 14, 11, 9, sColor)
                box(1, 3, 7, 2, 6, 9, dColor)
                box(13, 3, 7, 14, 6, 9, dColor)
                // Head unit recessed into chest
                box(6, 11, 6, 9, 13, 9, sColor)
                box(6, 12, 9, 9, 12, 9, gColor)
                if (hasCannon) {
                    box(13, 10, 9, 14, 11, 14, dColor)
                    put(13, 11, 14, gColor)
                }
                if (hasHorns) {
                    put(5, 14, 7, sColor); put(10, 14, 7, sColor)
                }
            }

            ForgeArchetype.DRAGON_BEAST -> {
                // Hind legs + tail
                box(5, 0, 5, 6, 3, 7, dColor)
                box(9, 0, 5, 10, 3, 7, dColor)
                for (t in 1..4) {
                    put(7, max(1, 3 - t / 2), 5 - t, pColor)
                    put(8, max(1, 3 - t / 2), 5 - t, pColor)
                }
                // Torso & glowing belly
                box(5, 3, 5, 10, 7, 10, pColor)
                box(6, 4, 10, 9, 6, 10, sColor)
                // Snout & horned dragon head
                box(6, 8, 7, 9, 11, 11, pColor)
                box(6, 9, 12, 9, 10, 13, sColor)
                put(6, 10, 11, gColor); put(9, 10, 11, gColor)
                put(5, 12, 7, sColor); put(4, 13, 6, gColor)
                put(10, 12, 7, sColor); put(11, 13, 6, gColor)
                // Dragon wings spread out
                for (w in 1..5) {
                    val wy = 7 + w
                    val wz = 6 - (w / 2)
                    put(5 - w, wy, wz, pColor)
                    put(10 + w, wy, wz, pColor)
                    if (w <= 4) {
                        put(5 - w, wy - 1, wz, gColor)
                        put(10 + w, wy - 1, wz, gColor)
                    }
                }
            }

            ForgeArchetype.SLIME_CREATURE -> {
                // Rounded gelatinous dome with glowing inner core
                for (y in 0..8) {
                    val r = when {
                        y <= 1 -> 5.2f
                        y <= 4 -> 5.6f
                        y <= 6 -> 4.4f
                        else -> 2.8f
                    }
                    for (x in 2..13) {
                        for (z in 2..13) {
                            val dx = x - 7.5f
                            val dz = z - 7.5f
                            val dist = sqrt(dx * dx + dz * dz)
                            if (dist <= r) {
                                val isCore = dist <= 1.8f && y in 2..4
                                val c = when {
                                    isCore -> gColor
                                    y >= 6 -> highlightColor
                                    dist >= r - 1f -> dColor
                                    else -> pColor
                                }
                                put(x, y, z, c)
                            }
                        }
                    }
                }
                // Cute glowing eyes + bubbles
                put(6, 4, 13, 0xFFFFFFFF.toInt()); put(9, 4, 13, 0xFFFFFFFF.toInt())
                put(6, 3, 13, dColor); put(9, 3, 13, dColor)
                if (hasCrown) {
                    put(6, 9, 7, 0xFFFACC15.toInt()); put(9, 9, 7, 0xFFFACC15.toInt())
                    box(6, 8, 6, 9, 8, 9, 0xFFFACC15.toInt())
                }
            }

            ForgeArchetype.WEAPON_SWORD -> {
                // Pommel & leather grip
                box(7, 1, 7, 8, 1, 8, gColor)
                box(7, 2, 7, 8, 4, 8, dColor)
                // Sculpted crossguard
                box(4, 5, 6, 11, 5, 9, sColor)
                put(3, 6, 7, gColor); put(12, 6, 7, gColor)
                // Tapered fullered blade
                for (y in 6..13) {
                    put(7, y, 7, highlightColor)
                    put(8, y, 7, highlightColor)
                    put(7, y, 8, pColor)
                    put(8, y, 8, pColor)
                    if (y in 7..11) {
                        put(6, y, 7, sColor)
                        put(9, y, 7, sColor)
                    }
                    if (y in 8..10) {
                        put(7, y, 9, gColor)
                    }
                }
                put(7, 14, 7, highlightColor); put(8, 14, 7, highlightColor)
            }

            ForgeArchetype.CRYSTAL_ITEM -> {
                // Floating crystal shard / alchemy flask
                box(5, 1, 5, 10, 2, 10, dColor)
                for (y in 3..13) {
                    val half = if (y <= 7) (y - 1) * 0.55f else (14 - y) * 0.65f
                    for (x in 3..12) {
                        for (z in 3..12) {
                            val d = max(abs(x - 7.5f), abs(z - 7.5f))
                            if (d <= half) {
                                val c = if (d <= half * 0.45f) gColor else if (y > 8) highlightColor else pColor
                                put(x, y, z, c)
                            }
                        }
                    }
                }
            }

            ForgeArchetype.CHEST_PROP -> {
                box(3, 0, 4, 12, 5, 11, pColor)
                box(3, 6, 4, 12, 9, 11, dColor)
                for (x in 3..12) {
                    put(x, 5, 11, sColor); put(x, 6, 11, sColor)
                    put(x, 5, 4, sColor); put(x, 6, 4, sColor)
                }
                box(7, 4, 11, 8, 7, 12, gColor)
            }

            ForgeArchetype.TREE_NATURE -> {
                // Roots & gnarled trunk
                val wood = 0xFF78350F.toInt()
                val bark = 0xFF451A03.toInt()
                box(6, 0, 6, 9, 1, 9, bark)
                put(5, 0, 7, bark); put(10, 0, 8, bark); put(7, 0, 5, bark); put(8, 0, 10, bark)
                box(7, 1, 7, 8, 7, 8, wood)
                // Layered voxel canopy
                for (y in 6..13) {
                    val radius = when {
                        y == 6 -> 4.2f
                        y in 7..9 -> 5.2f
                        y in 10..11 -> 4.0f
                        else -> 2.3f
                    }
                    for (x in 2..13) {
                        for (z in 2..13) {
                            val d = sqrt((x - 7.5f) * (x - 7.5f) + (z - 7.5f) * (z - 7.5f))
                            if (d <= radius) {
                                val c = when {
                                    isGlowing && ((x + y + z) % 7 == 0) -> gColor
                                    y >= 11 -> highlightColor
                                    d >= radius - 0.9f -> dColor
                                    else -> pColor
                                }
                                put(x, y, z, c)
                            }
                        }
                    }
                }
            }

            ForgeArchetype.BUILDING_PROP -> {
                // Stone/metal tower or shrine base
                box(3, 0, 3, 12, 1, 12, dColor)
                box(4, 2, 4, 11, 10, 11, pColor)
                // Archway door + glowing window
                box(7, 1, 11, 8, 4, 11, 0xFF020617.toInt())
                box(7, 7, 11, 8, 8, 11, gColor)
                // Crenellated battlements & spire roof
                box(3, 11, 3, 12, 11, 12, sColor)
                for (c in listOf(3, 5, 8, 10, 12)) {
                    put(c, 12, 3, sColor); put(c, 12, 12, sColor)
                    put(3, 12, c, sColor); put(12, 12, c, sColor)
                }
                box(5, 12, 5, 10, 13, 10, dColor)
                box(6, 14, 6, 9, 14, 9, highlightColor)
                put(7, 15, 7, gColor); put(8, 15, 8, gColor)
            }

            ForgeArchetype.VEHICLE_SHIP -> {
                // Sleek starship / hovercraft hull
                box(6, 3, 2, 9, 5, 13, pColor)
                box(7, 4, 14, 8, 4, 15, highlightColor) // nose cone
                // Glowing cockpit canopy
                box(7, 6, 7, 8, 7, 10, gColor)
                // Swept wings + wingtip blasters
                box(2, 3, 4, 5, 4, 8, sColor)
                box(10, 3, 4, 13, 4, 8, sColor)
                box(1, 3, 5, 1, 4, 10, dColor)
                box(14, 3, 5, 14, 4, 10, dColor)
                put(1, 4, 11, gColor); put(14, 4, 11, gColor)
                // Twin rear thrusters
                box(5, 3, 1, 6, 5, 2, dColor)
                box(9, 3, 1, 10, 5, 2, dColor)
                put(5, 4, 0, gColor); put(10, 4, 0, gColor)
            }

            ForgeArchetype.BOW_RANGED -> {
                if (hasStaff) {
                    for (y in 1..12) put(7, y, 7, dColor)
                    box(6, 11, 6, 8, 12, 8, sColor)
                    box(6, 13, 6, 8, 14, 8, gColor)
                    put(7, 15, 7, highlightColor)
                } else {
                    // Curved voxel bow + glowing energy string + nocked arrow
                    for (y in 2..13) {
                        val arcOffset = (abs(y - 7.5f) * 0.65f).roundToInt()
                        put(9 - arcOffset, y, 7, pColor)
                        put(9 - arcOffset, y, 8, sColor)
                    }
                    box(9, 6, 7, 10, 9, 8, dColor) // grip
                    for (y in 3..12) put(5, y, 7, gColor) // energy string
                    for (x in 5..13) put(x, 7, 7, highlightColor) // arrow shaft
                    put(14, 7, 7, gColor) // glowing arrowhead
                }
            }

            ForgeArchetype.TORCH_PROP -> {
                // Iron/stone pedestal or handheld lantern torch
                box(6, 0, 6, 9, 1, 9, dColor)
                box(7, 2, 7, 8, 8, 8, sColor)
                box(5, 8, 5, 10, 9, 10, dColor)
                // Glass/flame lantern cage or burning brazier
                box(6, 10, 6, 9, 12, 9, 0xFFEA580C.toInt())
                box(7, 11, 7, 8, 13, 8, gColor)
                put(7, 14, 7, 0xFFFACC15.toInt())
                if (tokens.any { it in setOf("lantern", "lamp") }) {
                    for (y in 10..12) {
                        put(5, y, 5, dColor); put(10, y, 5, dColor)
                        put(5, y, 10, dColor); put(10, y, 10, dColor)
                    }
                    box(5, 13, 5, 10, 13, 10, sColor)
                }
            }
        }

        // Subtle seeded pixel texture variation on primary blocks so re-rolls look distinct
        if (variationSeed > 0) {
            val keys = grid.keys.toList()
            for (k in keys) {
                if (grid[k] == pColor && rng.nextFloat() < 0.14f) {
                    grid[k] = highlightColor
                }
            }
        }

        val outGridSize: Int
        val voxels: List<VoxelBlock>
        if (highDetail24) {
            outGridSize = 24
            val scaledGrid = HashMap<Triple<Int, Int, Int>, Int>(grid.size * 3)
            for ((pos, col) in grid) {
                val (ox, oy, oz) = pos
                val x0 = (ox * 3) / 2
                val y0 = (oy * 3) / 2
                val z0 = (oz * 3) / 2
                val x1 = ((ox + 1) * 3) / 2 - 1
                val y1 = ((oy + 1) * 3) / 2 - 1
                val z1 = ((oz + 1) * 3) / 2 - 1
                for (yy in y0..y1.coerceAtLeast(y0)) {
                    for (xx in x0..x1.coerceAtLeast(x0)) {
                        for (zz in z0..z1.coerceAtLeast(z0)) {
                            if (xx in 0 until 24 && yy in 0 until 24 && zz in 0 until 24) {
                                // Micro-shade outer bevels on high-detail 24³ sculpts
                                val bevelCol = if (col == pColor && ((xx + yy + zz) and 7) == 0) highlightColor else col
                                scaledGrid[Triple(xx, yy, zz)] = bevelCol
                            }
                        }
                    }
                }
            }
            voxels = scaledGrid.entries.map { (pos, col) ->
                VoxelBlock(pos.first, pos.second, pos.third, col)
            }
        } else {
            outGridSize = gridSize
            voxels = grid.entries.map { (pos, col) ->
                VoxelBlock(pos.first, pos.second, pos.third, col)
            }
        }

        val glowMat = if (isGlowing) {
            theme.accentMat.copy(emissive = 0.92f).clamped()
        } else {
            theme.accentMat.clamped()
        }
        val materials = linkedMapOf(
            pColor to theme.primaryMat.clamped(),
            highlightColor to theme.primaryMat.copy(roughness = (theme.primaryMat.roughness - 0.08f).coerceAtLeast(0.08f)).clamped(),
            sColor to theme.secondaryMat.clamped(),
            gColor to glowMat,
            dColor to VoxelMaterialProperties(metallic = 0.08f, roughness = 0.86f)
        )
        val palette = listOf(dColor, pColor, highlightColor, sColor, gColor).distinct()

        val title = clean.split(Regex("\\s+"))
            .take(3)
            .joinToString(" ") { part ->
                part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
            .ifBlank { "${theme.label} ${archetype.label}" }

        val summary = "${theme.label} · ${archetype.label} (${outGridSize}³, ${voxels.size}v)"
        return PromptForgeResult(
            title = title,
            summary = summary,
            archetype = archetype,
            theme = theme,
            gridSize = outGridSize,
            voxels = voxels,
            materials = materials,
            palette = palette
        )
    }

    /**
     * Projects any forged 3D voxel result into a crisp 2D front-view pixel sprite (IntArray)
     * so users can run Prompt Forge directly from the 2D Pixel Editor as well.
     */
    fun projectVoxelsTo2DSprite(
        result: PromptForgeResult,
        targetWidth: Int,
        targetHeight: Int
    ): IntArray {
        val w = targetWidth.coerceIn(8, 128)
        val h = targetHeight.coerceIn(8, 128)
        val g = result.gridSize.coerceAtLeast(1)
        val zBuffer = IntArray(g * g) { -1 }
        val colorGrid = IntArray(g * g)

        for (v in result.voxels) {
            val gx = v.x.coerceIn(0, g - 1)
            val gy = (g - 1 - v.y).coerceIn(0, g - 1)
            val idx = gy * g + gx
            if (v.z > zBuffer[idx]) {
                zBuffer[idx] = v.z
                // Subtle front depth shading: slightly brighten closer voxels
                val depthFactor = ((v.z.toFloat() / g.toFloat()) - 0.5f) * 0.22f
                colorGrid[idx] = if (depthFactor >= 0f) {
                    blendColor(v.colorArgb, 0xFFFFFFFF.toInt(), depthFactor)
                } else {
                    blendColor(v.colorArgb, 0xFF000000.toInt(), -depthFactor)
                }
            }
        }

        val out = IntArray(w * h)
        val scale = min(w, h).toFloat() / g.toFloat()
        val drawW = (g * scale).roundToInt().coerceAtLeast(1)
        val drawH = (g * scale).roundToInt().coerceAtLeast(1)
        val offX = (w - drawW) / 2
        val offY = (h - drawH) / 2

        for (py in 0 until drawH) {
            val gy = ((py * g) / drawH).coerceIn(0, g - 1)
            val dstY = offY + py
            if (dstY !in 0 until h) continue
            for (px in 0 until drawW) {
                val gx = ((px * g) / drawW).coerceIn(0, g - 1)
                val dstX = offX + px
                if (dstX !in 0 until w) continue
                val c = colorGrid[gy * g + gx]
                if (c != 0) out[dstY * w + dstX] = c
            }
        }
        return out
    }

    private fun detectArchetype(tokens: Set<String>, lower: String): ForgeArchetype = when {
        tokens.any { it in setOf("ship", "starship", "spaceship", "vehicle", "car", "rover", "boat", "craft", "fighter") } -> ForgeArchetype.VEHICLE_SHIP
        tokens.any { it in setOf("tree", "oak", "pine", "bush", "plant", "foliage") } -> ForgeArchetype.TREE_NATURE
        tokens.any { it in setOf("tower", "castle", "house", "building", "shrine", "altar", "pillar") } -> ForgeArchetype.BUILDING_PROP
        tokens.any { it in setOf("torch", "lantern", "lamp", "brazier", "campfire") } -> ForgeArchetype.TORCH_PROP
        tokens.any { it in setOf("bow", "crossbow", "arrow") } -> ForgeArchetype.BOW_RANGED
        tokens.any { it in setOf("dragon", "wyrm", "beast", "monster", "drake", "demon") } -> ForgeArchetype.DRAGON_BEAST
        tokens.any { it in setOf("mech", "golem", "titan", "tank", "robot", "bot") } -> ForgeArchetype.MECH_GOLEM
        tokens.any { it in setOf("slime", "blob", "ooze", "pet", "ghost", "creature") } -> ForgeArchetype.SLIME_CREATURE
        tokens.any { it in setOf("sword", "katana", "dagger", "axe", "blade", "spear") } &&
            tokens.none { it in setOf("knight", "samurai", "hero", "warrior", "paladin", "mage") } -> ForgeArchetype.WEAPON_SWORD
        tokens.any { it in setOf("crystal", "gem", "potion", "orb", "flask") } &&
            tokens.none { it in setOf("knight", "hero", "wizard", "dragon", "golem") } -> ForgeArchetype.CRYSTAL_ITEM
        tokens.any { it in setOf("chest", "crate", "box", "treasure") } -> ForgeArchetype.CHEST_PROP
        lower.contains("boss") -> ForgeArchetype.DRAGON_BEAST
        else -> ForgeArchetype.HUMANOID_HERO
    }

    private fun detectTheme(tokens: Set<String>, lower: String, rng: Random): ForgePaletteTheme = when {
        tokens.any { it in setOf("cyber", "neon", "cyan", "sci", "plasma", "laser", "tron") } -> ForgePaletteTheme.CYBER_NEON
        tokens.any { it in setOf("frost", "ice", "snow", "glacier", "winter", "cryo") } -> ForgePaletteTheme.FROST_ICE
        tokens.any { it in setOf("lava", "fire", "flame", "magma", "inferno", "ember", "crimson") } -> ForgePaletteTheme.INFERNO_LAVA
        tokens.any { it in setOf("shadow", "void", "dark", "purple", "arcane", "necromancer", "demon", "ghost") } -> ForgePaletteTheme.SHADOW_VOID
        tokens.any { it in setOf("gold", "golden", "royal", "king", "crown", "paladin", "holy") } -> ForgePaletteTheme.ROYAL_GOLD
        tokens.any { it in setOf("toxic", "forest", "emerald", "green", "poison", "slime", "nature") } -> ForgePaletteTheme.TOXIC_FOREST
        lower.contains("samurai") || lower.contains("knight") -> ForgePaletteTheme.STEEL_KNIGHT
        else -> ForgePaletteTheme.entries[rng.nextInt(ForgePaletteTheme.entries.size)]
    }

    private fun blendColor(a: Int, b: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        val r = (Color.red(a) * (1f - f) + Color.red(b) * f).roundToInt().coerceIn(0, 255)
        val g = (Color.green(a) * (1f - f) + Color.green(b) * f).roundToInt().coerceIn(0, 255)
        val bl = (Color.blue(a) * (1f - f) + Color.blue(b) * f).roundToInt().coerceIn(0, 255)
        return Color.argb(255, r, g, bl)
    }
}
