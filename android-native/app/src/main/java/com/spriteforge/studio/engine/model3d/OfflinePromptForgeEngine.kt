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
    PRINCESS_FAIRY("Princess / Fairy"),
    BUTTERFLY_BIRD("Butterfly / Bird"),
    ANIMAL_PET("Cat / Fox / Pet"),
    GHOST_SPIRIT("Ghost / Spirit"),
    FLOWER_PLANT("Flower / Plant"),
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
    PASTEL_FAIRY(
        label = "Pastel Fairy",
        primary = 0xFFF472B6.toInt(),
        secondary = 0xFFC084FC.toInt(),
        accentGlow = 0xFF67E8F9.toInt(),
        darkTrim = 0xFF581C87.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.14f, roughness = 0.34f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.22f, roughness = 0.26f, emissive = 0.20f),
        accentMat = VoxelMaterialProperties(metallic = 0.10f, roughness = 0.16f, emissive = 0.85f)
    ),
    SAKURA_ROSE(
        label = "Sakura Rose",
        primary = 0xFFEC4899.toInt(),
        secondary = 0xFFFBCFE8.toInt(),
        accentGlow = 0xFFFDE047.toInt(),
        darkTrim = 0xFF831843.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.10f, roughness = 0.42f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.08f, roughness = 0.32f),
        accentMat = VoxelMaterialProperties(metallic = 0.15f, roughness = 0.18f, emissive = 0.78f)
    ),
    IRIDESCENT_WING(
        label = "Iridescent Wing",
        primary = 0xFF8B5CF6.toInt(),
        secondary = 0xFF38BDF8.toInt(),
        accentGlow = 0xFFFBBF24.toInt(),
        darkTrim = 0xFF1E1B4B.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.35f, roughness = 0.22f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.42f, roughness = 0.18f, emissive = 0.28f),
        accentMat = VoxelMaterialProperties(metallic = 0.20f, roughness = 0.14f, emissive = 0.90f)
    ),
    OCEAN_AQUA(
        label = "Ocean Aqua",
        primary = 0xFF0D9488.toInt(),
        secondary = 0xFF99F6E4.toInt(),
        accentGlow = 0xFF22D3EE.toInt(),
        darkTrim = 0xFF134E4A.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.22f, roughness = 0.26f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.16f, roughness = 0.20f),
        accentMat = VoxelMaterialProperties(metallic = 0.10f, roughness = 0.14f, emissive = 0.84f)
    ),
    STARLIGHT_GALAXY(
        label = "Starlight Galaxy",
        primary = 0xFF4F46E5.toInt(),
        secondary = 0xFFA5B4FC.toInt(),
        accentGlow = 0xFFFDE68A.toInt(),
        darkTrim = 0xFF0F172A.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.28f, roughness = 0.30f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.22f, roughness = 0.24f),
        accentMat = VoxelMaterialProperties(metallic = 0.12f, roughness = 0.12f, emissive = 0.92f)
    ),
    SUNSET_AMBER(
        label = "Sunset Amber",
        primary = 0xFFF97316.toInt(),
        secondary = 0xFFFDBA74.toInt(),
        accentGlow = 0xFFFEF08A.toInt(),
        darkTrim = 0xFF7C2D12.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.16f, roughness = 0.44f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.12f, roughness = 0.36f),
        accentMat = VoxelMaterialProperties(metallic = 0.10f, roughness = 0.18f, emissive = 0.78f)
    ),
    PEARL_WHITE(
        label = "Pearl Angel",
        primary = 0xFFE2E8F0.toInt(),
        secondary = 0xFFF8FAFC.toInt(),
        accentGlow = 0xFFFDE047.toInt(),
        darkTrim = 0xFF475569.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.30f, roughness = 0.24f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.18f, roughness = 0.18f),
        accentMat = VoxelMaterialProperties(metallic = 0.24f, roughness = 0.14f, emissive = 0.80f)
    ),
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
        primary = 0xFF9A3412.toInt(),
        secondary = 0xFFEA580C.toInt(),
        accentGlow = 0xFFFACC15.toInt(),
        darkTrim = 0xFF27130C.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.20f, roughness = 0.72f, noise = 0.25f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.15f, roughness = 0.45f, emissive = 0.45f),
        accentMat = VoxelMaterialProperties(metallic = 0.05f, roughness = 0.20f, emissive = 0.95f)
    ),
    SHADOW_VOID(
        label = "Shadow Void",
        primary = 0xFF581C87.toInt(),
        secondary = 0xFF9333EA.toInt(),
        accentGlow = 0xFFE879F9.toInt(),
        darkTrim = 0xFF140724.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.42f, roughness = 0.38f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.20f, roughness = 0.55f),
        accentMat = VoxelMaterialProperties(metallic = 0.10f, roughness = 0.18f, emissive = 0.88f)
    ),
    ROYAL_GOLD(
        label = "Royal Gold",
        primary = 0xFFF59E0B.toInt(),
        secondary = 0xFFFDE68A.toInt(),
        accentGlow = 0xFFEF4444.toInt(),
        darkTrim = 0xFF78350F.toInt(),
        primaryMat = VoxelMaterialProperties(metallic = 0.94f, roughness = 0.18f),
        secondaryMat = VoxelMaterialProperties(metallic = 0.88f, roughness = 0.22f),
        accentMat = VoxelMaterialProperties(metallic = 0.15f, roughness = 0.14f, emissive = 0.75f)
    ),
    TOXIC_FOREST(
        label = "Emerald Forest",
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
    val palette: List<Int>,
    val matchedBuiltInShape: Boolean = true
)

/**
 * Pure Kotlin zero-dependency Offline Prompt-to-Voxel & Sprite Forge (minSdk 24 safe, <30 ms).
 * Parses natural-language descriptors (archetype, palette/color, headgear, wings, weapons, scale)
 * and parametrically constructs a shaded 3D voxel model + PBR materials + retro palette.
 */
object OfflinePromptForgeEngine {

    val SAMPLE_PROMPTS: List<String> = listOf(
        "butterfly princess",
        "frost dragon",
        "pink cat wizard",
        "pastel fairy wand",
        "cyber samurai",
        "sakura rose",
        "starlight ghost",
        "golden knight",
        "ocean starship",
        "emerald slime",
        "pearl angel wings",
        "lava mech golem",
        "oak tree forest",
        "wizard tower",
        "inferno lantern"
    )

    val SUBJECT_TAGS: List<String> = listOf(
        "princess", "butterfly", "fairy", "cat", "dragon", "hero",
        "ghost", "flower", "slime", "mech", "ship", "tree",
        "tower", "sword", "bow", "torch", "crystal", "chest"
    )

    val STYLE_TAGS: List<String> = listOf(
        "pastel", "pink", "cyber", "frost", "royal",
        "shadow", "ocean", "galaxy", "emerald", "lava"
    )

    val GEAR_TAGS: List<String> = listOf(
        "wings", "crown", "wand", "horns", "shield", "staff", "glowing"
    )

    private val BUTTERFLY_WORDS = setOf(
        "butterfly", "butterflies", "moth", "monarch", "morpho", "dragonfly", "fairy", "pixie", "fey", "sprite"
    )
    private val ANGEL_WORDS = setOf("angel", "angelic", "seraph", "valkyrie", "pegasus", "bird", "swan", "dove", "owl", "phoenix")
    private val HERO_WORDS = setOf(
        "hero", "knight", "samurai", "paladin", "warrior", "soldier", "guard",
        "guardian", "wizard", "mage", "ninja", "rogue", "assassin", "king", "prince", "lord", "emperor", "necromancer"
    )
    private val SKIN_TONE_DEFAULT = 0xFFFAD3C0.toInt()
    private val BLUSH_COLOR = 0xFFF472B6.toInt()
    private val CROWN_GOLD = 0xFFFACC15.toInt()
    private val EYE_DARK = 0xFF1E1B4B.toInt()
    private val STEM_GREEN = 0xFF16A34A.toInt()
    private val STEM_DARK = 0xFF166534.toInt()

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
        val clean = rawPrompt.trim().ifBlank { "butterfly princess" }
        val lower = clean.lowercase()
        val tokens = lower.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }.toSet()
        val rng = Random(clean.hashCode() xor (variationSeed * 7919))

        val archetype = detectArchetype(tokens)
        val baseTheme = detectTheme(tokens, archetype)
        val theme = if (variationSeed > 0 && hasExplicitThemeKeyword(tokens).not()) {
            val curatedPool = curatedThemesForArchetype(archetype)
            curatedPool[abs(variationSeed + clean.hashCode()) % curatedPool.size]
        } else if (variationSeed > 0) {
            // Keep explicit theme family but gently vary seed choices
            baseTheme
        } else {
            baseTheme
        }

        val hasButterflyWings = tokens.any { it in BUTTERFLY_WORDS }
        val hasAngelWings = tokens.any { it in ANGEL_WORDS }
        val hasWings = hasButterflyWings || hasAngelWings ||
            tokens.any { it in setOf("wing", "wings", "winged", "dragon", "demon", "bat") }
        val hasJetpack = tokens.any { it in setOf("jetpack", "thruster", "rocket", "mech", "cyber", "bot") }
        val hasHorns = tokens.any { it in setOf("horn", "horns", "demon", "dragon", "beast", "oni", "bull") }
        val hasCrown = tokens.any {
            it in setOf("crown", "tiara", "king", "queen", "princess", "prince", "royal", "boss", "lord", "emperor", "empress")
        }
        val hasHood = tokens.any { it in setOf("hood", "cloak", "witch", "wizard", "mage", "rogue", "ninja", "assassin") }
        val hasSword = tokens.any { it in setOf("sword", "katana", "blade", "knight", "samurai", "paladin", "saber") }
        val hasWand = tokens.any { it in setOf("wand", "fairy", "pixie", "princess", "magic", "magical") } &&
            tokens.none { it in setOf("sword", "katana", "blade") }
        val hasStaff = tokens.any { it in setOf("staff", "wizard", "mage", "witch", "necromancer", "scepter") }
        val hasCannon = tokens.any { it in setOf("cannon", "gun", "blaster", "rifle", "mech", "turret") }
        val hasShield = tokens.any { it in setOf("shield", "tank", "guardian", "knight", "paladin") }
        val isGlowing = tokens.any {
            it in setOf("glow", "glowing", "neon", "visor", "laser", "arcane", "lava", "fire", "plasma", "magic", "magical", "star", "sparkle")
        }
        val isMushroom = tokens.any { it in setOf("mushroom", "shroom", "toadstool", "fungi") }
        val isCat = tokens.any { it in setOf("cat", "kitty", "kitten", "neko", "fox", "wolf", "dog", "puppy", "lynx") }
        val isBunny = tokens.any { it in setOf("bunny", "rabbit", "hare") }
        val isBird = tokens.any { it in setOf("bird", "phoenix", "eagle", "owl", "swan", "dove", "parrot", "crow") }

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
        val highlightColor = blendColor(pColor, 0xFFFFFFFF.toInt(), 0.28f).normalizedVoxelColor()
        val hairColor = when {
            tokens.any { it in setOf("blonde", "golden", "gold") } -> 0xFFFACC15.toInt()
            tokens.any { it in setOf("white", "silver", "ice", "frost", "snow", "angel", "pearl") } -> 0xFFF1F5F9.toInt()
            tokens.any { it in setOf("black", "shadow", "dark", "goth", "night") } -> 0xFF1E293B.toInt()
            tokens.any { it in setOf("blue", "aqua", "ocean", "cyan") } -> 0xFF0284C7.toInt()
            tokens.any { it in setOf("purple", "violet", "galaxy") } -> 0xFF7E22CE.toInt()
            tokens.any { it in setOf("red", "fire", "lava", "crimson") } -> 0xFFB91C1C.toInt()
            variationSeed % 3 == 1 -> 0xFFFDE047.toInt()
            variationSeed % 3 == 2 -> 0xFF7C3AED.toInt()
            else -> 0xFF92400E.toInt()
        }.normalizedVoxelColor()

        fun drawButterflyWings(baseY: Int, wingZ: Int, outerCol: Int, innerCol: Int, spotCol: Int, trimCol: Int) {
            // Left upper lobe (mirrored for right)
            val upperRows = listOf(
                13 to (1..4),
                12 to (0..5),
                11 to (0..6),
                10 to (1..6),
                9 to (2..6),
                8 to (3..6)
            )
            for ((yOffset, xRange) in upperRows) {
                val y = baseY + (yOffset - 8)
                for (lx in xRange) {
                    val rx = 15 - lx
                    val isEdge = lx == xRange.first || yOffset == 13 || yOffset == 12 && lx <= 1
                    val isSpot = (yOffset == 11 && lx == 2) || (yOffset == 10 && lx == 3)
                    val col = when {
                        isEdge -> trimCol
                        isSpot -> spotCol
                        lx <= 3 -> outerCol
                        else -> innerCol
                    }
                    put(lx, y, wingZ, col)
                    put(rx, y, wingZ, col)
                    if (!isEdge) {
                        put(lx, y, wingZ - 1, trimCol)
                        put(rx, y, wingZ - 1, trimCol)
                    }
                }
            }
            // Lower teardrop lobes
            val lowerRows = listOf(
                7 to (2..6),
                6 to (2..5),
                5 to (3..5),
                4 to (4..5)
            )
            for ((yOffset, xRange) in lowerRows) {
                val y = baseY + (yOffset - 8)
                for (lx in xRange) {
                    val rx = 15 - lx
                    val isEdge = lx == xRange.first || yOffset == 4
                    val isSpot = yOffset == 6 && lx == 3
                    val col = when {
                        isEdge -> trimCol
                        isSpot -> spotCol
                        else -> innerCol
                    }
                    put(lx, y, wingZ, col)
                    put(rx, y, wingZ, col)
                }
            }
        }

        fun drawAngelWings(baseY: Int, wingZ: Int, featherCol: Int, trimCol: Int, glowCol: Int) {
            val rows = listOf(
                6 to (0..3),
                5 to (0..4),
                4 to (1..5),
                3 to (1..5),
                2 to (2..5),
                1 to (3..5),
                0 to (4..5)
            )
            for ((dy, xRange) in rows) {
                val y = baseY + dy
                for (lx in xRange) {
                    val rx = 15 - lx
                    val col = when {
                        dy >= 5 && lx <= 1 -> glowCol
                        lx == xRange.first -> trimCol
                        else -> featherCol
                    }
                    put(lx, y, wingZ, col)
                    put(rx, y, wingZ, col)
                }
            }
        }

        when (archetype) {
            ForgeArchetype.PRINCESS_FAIRY -> {
                // Draw wings BEHIND dress/body so they frame the silhouette unmistakably
                if (hasButterflyWings) {
                    drawButterflyWings(
                        baseY = 6,
                        wingZ = 5,
                        outerCol = sColor,
                        innerCol = pColor,
                        spotCol = gColor,
                        trimCol = dColor
                    )
                } else if (hasWings) {
                    drawAngelWings(
                        baseY = 5,
                        wingZ = 5,
                        featherCol = if (hasAngelWings) 0xFFF8FAFC.toInt() else sColor,
                        trimCol = dColor,
                        glowCol = gColor
                    )
                }

                // Tiny shoes under gown
                put(6, 0, 7, dColor); put(6, 0, 8, dColor)
                put(9, 0, 7, dColor); put(9, 0, 8, dColor)

                // Flared royal gown / fairy skirt (wider at bottom, cinched waist)
                box(4, 1, 6, 11, 2, 9, pColor)
                box(5, 3, 6, 10, 4, 9, pColor)
                box(6, 5, 6, 9, 5, 9, sColor) // waist sash
                // Skirt hem trim + shimmering center panel
                for (x in 4..11) {
                    put(x, 1, 9, highlightColor)
                    put(x, 1, 6, dColor)
                }
                box(7, 2, 9, 8, 4, 9, sColor)
                put(7, 5, 9, gColor); put(8, 5, 9, gColor) // gem buckle

                // Fitted bodice + puff sleeves
                box(6, 6, 6, 9, 7, 9, pColor)
                put(7, 7, 9, highlightColor); put(8, 7, 9, highlightColor)
                put(7, 6, 9, gColor); put(8, 6, 9, gColor)
                // Puff sleeves & delicate arms
                put(5, 7, 7, sColor); put(5, 7, 8, sColor)
                put(10, 7, 7, sColor); put(10, 7, 8, sColor)
                put(5, 6, 8, SKIN_TONE_DEFAULT); put(10, 6, 8, SKIN_TONE_DEFAULT)
                put(5, 5, 8, SKIN_TONE_DEFAULT); put(10, 5, 8, SKIN_TONE_DEFAULT)

                // Head & face with warm skin, dark expressive eyes & rosy cheeks
                box(6, 8, 6, 9, 11, 9, SKIN_TONE_DEFAULT)
                put(6, 9, 9, EYE_DARK); put(9, 9, 9, EYE_DARK)
                put(6, 8, 9, BLUSH_COLOR); put(9, 8, 9, BLUSH_COLOR)

                // Flowing hair framing the face + back locks
                box(5, 9, 5, 10, 12, 6, hairColor)
                box(5, 6, 5, 6, 8, 5, hairColor)
                box(9, 6, 5, 10, 8, 5, hairColor)
                box(5, 10, 7, 5, 11, 8, hairColor)
                box(10, 10, 7, 10, 11, 8, hairColor)
                box(6, 12, 7, 9, 12, 9, hairColor)
                put(6, 11, 9, hairColor); put(9, 11, 9, hairColor) // soft bangs

                // Sparkling tiara / crown (or pointed witch hat if wizard/witch)
                if (hasHood && !tokens.any { it in setOf("princess", "queen", "fairy") }) {
                    box(4, 12, 5, 11, 12, 10, dColor)
                    box(6, 13, 6, 9, 14, 9, pColor)
                    box(7, 15, 7, 8, 15, 8, gColor)
                } else if (hasCrown) {
                    put(6, 13, 9, CROWN_GOLD); put(7, 13, 9, CROWN_GOLD)
                    put(8, 13, 9, CROWN_GOLD); put(9, 13, 9, CROWN_GOLD)
                    put(6, 14, 9, CROWN_GOLD); put(9, 14, 9, CROWN_GOLD)
                    put(7, 14, 9, gColor); put(8, 14, 9, gColor)
                    put(7, 15, 9, CROWN_GOLD)
                } else if (hasHorns) {
                    put(5, 13, 8, sColor); put(4, 14, 8, gColor)
                    put(10, 13, 8, sColor); put(11, 14, 8, gColor)
                }

                // Wand / Staff / Sword in right hand
                when {
                    hasSword -> {
                        put(11, 6, 9, CROWN_GOLD)
                        for (i in 0..4) {
                            put(12, 7 + i, 9, if (i >= 3) gColor else 0xFFE2E8F0.toInt())
                        }
                    }
                    hasStaff -> {
                        for (y in 2..12) put(11, y, 8, dColor)
                        box(10, 12, 7, 12, 13, 9, gColor)
                        put(11, 14, 8, highlightColor)
                    }
                    hasWand -> {
                        for (y in 5..10) put(12, y, 9, CROWN_GOLD)
                        put(12, 11, 9, gColor)
                        put(11, 11, 9, gColor); put(13, 11, 9, gColor)
                        put(12, 12, 9, 0xFFFFFFFF.toInt())
                    }
                }
                if (hasShield) {
                    box(2, 4, 9, 4, 7, 9, sColor)
                    put(3, 5, 9, gColor)
                }
            }

            ForgeArchetype.BUTTERFLY_BIRD -> {
                if (isBird) {
                    // Plump pixel bird / phoenix with spread wings
                    box(6, 3, 6, 9, 7, 9, pColor)
                    box(6, 4, 10, 9, 6, 10, sColor) // bright chest
                    // Head + beak + crest
                    box(6, 8, 7, 9, 11, 10, pColor)
                    put(7, 9, 11, 0xFFFACC15.toInt()); put(8, 9, 11, 0xFFFACC15.toInt()) // beak
                    put(6, 10, 10, 0xFF0F172A.toInt()); put(9, 10, 10, 0xFF0F172A.toInt()) // eyes
                    put(7, 12, 8, gColor); put(8, 12, 7, gColor) // crest
                    // Tail feathers
                    box(6, 2, 4, 9, 3, 5, sColor)
                    put(7, 1, 3, gColor); put(8, 1, 3, gColor)
                    // Little feet
                    put(6, 1, 8, 0xFFF59E0B.toInt()); put(9, 1, 8, 0xFFF59E0B.toInt())
                    drawAngelWings(baseY = 5, wingZ = 6, featherCol = sColor, trimCol = dColor, glowCol = gColor)
                } else {
                    // Full iconic Butterfly / Moth with big patterned wings
                    drawButterflyWings(
                        baseY = 6,
                        wingZ = 7,
                        outerCol = pColor,
                        innerCol = sColor,
                        spotCol = gColor,
                        trimCol = dColor
                    )
                    // Slender segmented thorax & abdomen
                    box(7, 3, 7, 8, 9, 9, dColor)
                    put(7, 5, 9, gColor); put(8, 7, 9, gColor)
                    // Cute head + glossy eyes
                    box(7, 10, 7, 8, 11, 9, dColor)
                    put(7, 11, 9, gColor); put(8, 11, 9, gColor)
                    // Delicate curved antennae
                    put(6, 12, 8, dColor); put(5, 13, 8, gColor)
                    put(9, 12, 8, dColor); put(10, 13, 8, gColor)
                    if (hasCrown) {
                        put(7, 12, 8, CROWN_GOLD); put(8, 12, 8, CROWN_GOLD)
                        put(7, 13, 8, gColor)
                    }
                }
            }

            ForgeArchetype.ANIMAL_PET -> {
                // Cute standing chibi Cat / Fox / Bunny / Pet
                // Paws & legs
                box(5, 0, 7, 6, 2, 9, dColor)
                box(9, 0, 7, 10, 2, 9, dColor)
                put(5, 0, 9, sColor); put(6, 0, 9, sColor)
                put(9, 0, 9, sColor); put(10, 0, 9, sColor)

                // Round tummy & torso
                box(5, 3, 6, 10, 6, 9, pColor)
                box(6, 3, 9, 9, 5, 9, sColor) // belly patch
                put(7, 6, 9, gColor); put(8, 6, 9, gColor) // collar gem

                // Big cute head
                box(4, 7, 6, 11, 11, 10, pColor)
                box(6, 7, 10, 9, 8, 10, sColor) // muzzle
                put(7, 8, 10, BLUSH_COLOR); put(8, 8, 10, BLUSH_COLOR) // tiny nose
                // Big glossy eyes
                box(5, 9, 10, 6, 10, 10, EYE_DARK)
                box(9, 9, 10, 10, 10, 10, EYE_DARK)
                put(5, 10, 10, 0xFFFFFFFF.toInt()); put(9, 10, 10, 0xFFFFFFFF.toInt())

                // Ears (bunny tall, cat/fox pointed, or rounded bear)
                if (isBunny) {
                    box(5, 12, 7, 6, 15, 8, pColor)
                    box(9, 12, 7, 10, 15, 8, pColor)
                    put(5, 13, 8, BLUSH_COLOR); put(5, 14, 8, BLUSH_COLOR)
                    put(10, 13, 8, BLUSH_COLOR); put(10, 14, 8, BLUSH_COLOR)
                } else {
                    put(4, 12, 7, pColor); put(5, 12, 7, pColor); put(4, 13, 7, pColor); put(5, 12, 8, BLUSH_COLOR)
                    put(10, 12, 7, pColor); put(11, 12, 7, pColor); put(11, 13, 7, pColor); put(10, 12, 8, BLUSH_COLOR)
                }

                // Fluffy curled tail
                box(11, 3, 5, 12, 6, 6, pColor)
                put(12, 6, 5, sColor); put(13, 7, 5, sColor)

                // Wizard hat / Crown / Wings if prompted
                if (hasHood) {
                    box(4, 12, 6, 11, 12, 10, dColor)
                    box(6, 13, 7, 9, 14, 9, dColor)
                    put(7, 15, 8, gColor)
                } else if (hasCrown) {
                    put(7, 12, 9, CROWN_GOLD); put(8, 12, 9, CROWN_GOLD)
                    put(7, 13, 9, gColor); put(8, 13, 9, CROWN_GOLD)
                }
                if (hasButterflyWings) {
                    drawButterflyWings(baseY = 5, wingZ = 5, outerCol = sColor, innerCol = pColor, spotCol = gColor, trimCol = dColor)
                } else if (hasWings) {
                    drawAngelWings(baseY = 4, wingZ = 5, featherCol = sColor, trimCol = dColor, glowCol = gColor)
                }
                if (hasStaff || hasWand) {
                    for (y in 2..11) put(12, y, 9, dColor)
                    put(12, 12, 9, gColor); put(11, 12, 9, gColor); put(13, 12, 9, gColor)
                }
            }

            ForgeArchetype.GHOST_SPIRIT -> {
                // Floating translucent spirit sheet with wavy bottom hem
                box(5, 3, 6, 10, 11, 9, sColor)
                box(4, 4, 6, 11, 9, 9, pColor)
                box(6, 12, 6, 9, 12, 9, highlightColor)
                // Wavy ghost tail points
                put(4, 2, 7, pColor); put(5, 3, 7, pColor)
                put(7, 2, 7, sColor); put(8, 2, 7, sColor)
                put(10, 3, 7, pColor); put(11, 2, 7, pColor)
                // Cute stubby floating arms
                put(3, 6, 8, sColor); put(3, 7, 8, sColor)
                put(12, 6, 8, sColor); put(12, 7, 8, sColor)
                // Glowing eyes + O mouth
                box(6, 8, 9, 6, 9, 9, gColor)
                box(9, 8, 9, 9, 9, 9, gColor)
                put(7, 6, 9, dColor); put(8, 6, 9, dColor)
                if (hasCrown) {
                    put(6, 13, 8, CROWN_GOLD); put(7, 13, 8, CROWN_GOLD)
                    put(8, 13, 8, CROWN_GOLD); put(9, 13, 8, CROWN_GOLD)
                    put(7, 14, 8, gColor)
                } else {
                    // Little floating halo
                    put(6, 14, 7, gColor); put(7, 14, 6, gColor); put(8, 14, 6, gColor); put(9, 14, 7, gColor)
                    put(7, 14, 8, gColor); put(8, 14, 8, gColor)
                }
            }

            ForgeArchetype.FLOWER_PLANT -> {
                if (isMushroom) {
                    // Cozy spotted pixel mushroom
                    box(6, 0, 6, 9, 6, 9, 0xFFFDE68A.toInt())
                    box(6, 1, 9, 9, 5, 9, 0xFFFEF3C7.toInt())
                    put(6, 4, 9, EYE_DARK); put(9, 4, 9, EYE_DARK) // cute sleepy eyes
                    for (y in 6..12) {
                        val r = when (y) {
                            6 -> 5.2f
                            7, 8 -> 5.8f
                            9, 10 -> 4.8f
                            11 -> 3.4f
                            else -> 2.0f
                        }
                        for (x in 2..13) {
                            for (z in 2..13) {
                                val d = sqrt((x - 7.5f) * (x - 7.5f) + (z - 7.5f) * (z - 7.5f))
                                if (d <= r) {
                                    val spot = (y in 8..10) && (((x == 4 || x == 11) && z in 7..8) || (x in 7..8 && (z == 4 || z == 11)))
                                    put(x, y, z, if (spot) 0xFFF8FAFC.toInt() else if (y >= 11) highlightColor else pColor)
                                }
                            }
                        }
                    }
                } else {
                    // Blooming pixel flower / rose with stem, leaves & bright petals
                    box(7, 0, 7, 8, 7, 8, STEM_GREEN)
                    // Leaves
                    box(4, 3, 7, 6, 4, 8, STEM_GREEN)
                    put(3, 4, 7, STEM_DARK)
                    box(9, 4, 7, 11, 5, 8, STEM_GREEN)
                    put(12, 5, 7, STEM_DARK)
                    // Layered petals around golden center
                    for (y in 7..13) {
                        for (x in 3..12) {
                            val dx = x - 7.5f
                            val dy = y - 10.0f
                            val dist = sqrt(dx * dx + dy * dy)
                            when {
                                dist <= 1.6f -> {
                                    put(x, y, 8, gColor)
                                    put(x, y, 9, CROWN_GOLD)
                                }
                                dist in 1.7f..3.9f -> {
                                    val isDiagonal = abs(abs(dx) - abs(dy)) < 1.2f
                                    val col = if (isDiagonal) sColor else pColor
                                    put(x, y, 7, dColor)
                                    put(x, y, 8, col)
                                }
                                dist in 3.9f..5.0f && (abs(dx) < 1.6f || abs(dy) < 1.6f) -> {
                                    put(x, y, 8, highlightColor)
                                }
                            }
                        }
                    }
                }
            }

            ForgeArchetype.HUMANOID_HERO -> {
                if (hasButterflyWings) {
                    drawButterflyWings(baseY = 6, wingZ = 5, outerCol = sColor, innerCol = pColor, spotCol = gColor, trimCol = dColor)
                } else if (hasAngelWings) {
                    drawAngelWings(baseY = 5, wingZ = 5, featherCol = 0xFFF8FAFC.toInt(), trimCol = dColor, glowCol = gColor)
                }

                // Boots / legs
                box(5, 0, 6, 6, 3, 9, dColor)
                box(9, 0, 6, 10, 3, 9, dColor)
                put(5, 0, 10, dColor); put(6, 0, 10, dColor)
                put(9, 0, 10, dColor); put(10, 0, 10, dColor)

                // Belt & Torso
                box(5, 4, 6, 10, 4, 9, sColor)
                box(5, 5, 6, 10, 8, 9, pColor)
                put(7, 6, 9, gColor); put(8, 6, 9, gColor)
                put(7, 7, 9, highlightColor); put(8, 7, 9, highlightColor)

                // Shoulders & Arms
                box(3, 7, 6, 4, 8, 9, sColor)
                box(11, 7, 6, 12, 8, 9, sColor)
                box(3, 4, 7, 4, 6, 8, pColor)
                box(11, 4, 7, 12, 6, 8, pColor)

                // Head
                box(5, 9, 6, 10, 12, 9, if (hasHood) dColor else pColor)
                box(6, 10, 9, 9, 10, 9, gColor)
                if (isGlowing || hasHood) {
                    put(6, 11, 9, sColor); put(9, 11, 9, sColor)
                }

                // Headgear
                if (hasCrown) {
                    put(5, 13, 6, CROWN_GOLD); put(7, 13, 6, CROWN_GOLD)
                    put(8, 13, 6, CROWN_GOLD); put(10, 13, 6, CROWN_GOLD)
                    put(5, 13, 9, CROWN_GOLD); put(10, 13, 9, CROWN_GOLD)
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
                if (!hasButterflyWings && !hasAngelWings) {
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
                    hasWand -> {
                        for (y in 5..11) put(12, y, 9, CROWN_GOLD)
                        put(12, 12, 9, gColor)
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
                box(4, 0, 5, 6, 4, 9, dColor)
                box(9, 0, 5, 11, 4, 9, dColor)
                box(3, 5, 5, 12, 10, 10, pColor)
                box(6, 7, 10, 9, 9, 10, gColor)
                box(1, 7, 6, 3, 11, 9, sColor)
                box(12, 7, 6, 14, 11, 9, sColor)
                box(1, 3, 7, 2, 6, 9, dColor)
                box(13, 3, 7, 14, 6, 9, dColor)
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
                box(5, 0, 5, 6, 3, 7, dColor)
                box(9, 0, 5, 10, 3, 7, dColor)
                for (t in 1..4) {
                    put(7, max(1, 3 - t / 2), 5 - t, pColor)
                    put(8, max(1, 3 - t / 2), 5 - t, pColor)
                }
                box(5, 3, 5, 10, 7, 10, pColor)
                box(6, 4, 10, 9, 6, 10, sColor)
                box(6, 8, 7, 9, 11, 11, pColor)
                box(6, 9, 12, 9, 10, 13, sColor)
                put(6, 10, 11, gColor); put(9, 10, 11, gColor)
                put(5, 12, 7, sColor); put(4, 13, 6, gColor)
                put(10, 12, 7, sColor); put(11, 13, 6, gColor)
                // Full winged membrane
                for (w in 1..5) {
                    val wy = 7 + w
                    val wz = 6 - (w / 2)
                    put(5 - w, wy, wz, pColor)
                    put(10 + w, wy, wz, pColor)
                    for (my in (wy - 2)..(wy - 1)) {
                        put(5 - w, my, wz, if (w >= 4) gColor else sColor)
                        put(10 + w, my, wz, if (w >= 4) gColor else sColor)
                    }
                }
            }

            ForgeArchetype.SLIME_CREATURE -> {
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
                put(6, 4, 13, 0xFFFFFFFF.toInt()); put(9, 4, 13, 0xFFFFFFFF.toInt())
                put(6, 3, 13, dColor); put(9, 3, 13, dColor)
                if (hasCrown) {
                    put(6, 9, 7, CROWN_GOLD); put(9, 9, 7, CROWN_GOLD)
                    box(6, 8, 6, 9, 8, 9, CROWN_GOLD)
                }
            }

            ForgeArchetype.WEAPON_SWORD -> {
                box(7, 1, 7, 8, 1, 8, gColor)
                box(7, 2, 7, 8, 4, 8, dColor)
                box(4, 5, 6, 11, 5, 9, sColor)
                put(3, 6, 7, gColor); put(12, 6, 7, gColor)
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
                val wood = 0xFF78350F.toInt()
                val bark = 0xFF451A03.toInt()
                box(6, 0, 6, 9, 1, 9, bark)
                put(5, 0, 7, bark); put(10, 0, 8, bark); put(7, 0, 5, bark); put(8, 0, 10, bark)
                box(7, 1, 7, 8, 7, 8, wood)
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
                box(3, 0, 3, 12, 1, 12, dColor)
                box(4, 2, 4, 11, 10, 11, pColor)
                box(7, 1, 11, 8, 4, 11, 0xFF020617.toInt())
                box(7, 7, 11, 8, 8, 11, gColor)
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
                box(6, 3, 2, 9, 5, 13, pColor)
                box(7, 4, 14, 8, 4, 15, highlightColor)
                box(7, 6, 7, 8, 7, 10, gColor)
                box(2, 3, 4, 5, 4, 8, sColor)
                box(10, 3, 4, 13, 4, 8, sColor)
                box(1, 3, 5, 1, 4, 10, dColor)
                box(14, 3, 5, 14, 4, 10, dColor)
                put(1, 4, 11, gColor); put(14, 4, 11, gColor)
                box(5, 3, 1, 6, 5, 2, dColor)
                box(9, 3, 1, 10, 5, 2, dColor)
                put(5, 4, 0, gColor); put(10, 4, 0, gColor)
            }

            ForgeArchetype.BOW_RANGED -> {
                if (hasStaff || hasWand) {
                    for (y in 1..12) put(7, y, 7, dColor)
                    box(6, 11, 6, 8, 12, 8, sColor)
                    box(6, 13, 6, 8, 14, 8, gColor)
                    put(7, 15, 7, highlightColor)
                } else {
                    for (y in 2..13) {
                        val arcOffset = (abs(y - 7.5f) * 0.65f).roundToInt()
                        put(9 - arcOffset, y, 7, pColor)
                        put(9 - arcOffset, y, 8, sColor)
                    }
                    box(9, 6, 7, 10, 9, 8, dColor)
                    for (y in 3..12) put(5, y, 7, gColor)
                    for (x in 5..13) put(x, 7, 7, highlightColor)
                    put(14, 7, 7, gColor)
                }
            }

            ForgeArchetype.TORCH_PROP -> {
                box(6, 0, 6, 9, 1, 9, dColor)
                box(7, 2, 7, 8, 8, 8, sColor)
                box(5, 8, 5, 10, 9, 10, dColor)
                box(6, 10, 6, 9, 12, 9, 0xFFEA580C.toInt())
                box(7, 11, 7, 8, 13, 8, gColor)
                put(7, 14, 7, CROWN_GOLD)
                if (tokens.any { it in setOf("lantern", "lamp") }) {
                    for (y in 10..12) {
                        put(5, y, 5, dColor); put(10, y, 5, dColor)
                        put(5, y, 10, dColor); put(10, y, 10, dColor)
                    }
                    box(5, 13, 5, 10, 13, 10, sColor)
                }
            }
        }

        // Subtle seeded pixel shimmer variation on primary blocks so re-rolls feel alive
        if (variationSeed > 0) {
            val keys = grid.keys.toList()
            for (k in keys) {
                if (grid[k] == pColor && rng.nextFloat() < 0.12f) {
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
        val palette = (listOf(dColor, pColor, highlightColor, sColor, gColor) +
            voxels.asSequence().map { it.colorArgb }.distinct().take(10)).distinct()

        val title = clean.split(Regex("\\s+"))
            .take(3)
            .joinToString(" ") { part ->
                part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
            .ifBlank { "${theme.label} ${archetype.label}" }

        val matchedShape = archetype != ForgeArchetype.HUMANOID_HERO ||
            tokens.any { it in HERO_WORDS } ||
            rawPrompt.isBlank()
        val summary = "${theme.label} · ${archetype.label} (${outGridSize}³, ${voxels.size}v)"
        return PromptForgeResult(
            title = title,
            summary = summary,
            archetype = archetype,
            theme = theme,
            gridSize = outGridSize,
            voxels = voxels,
            materials = materials,
            palette = palette,
            matchedBuiltInShape = matchedShape
        )
    }

    /**
     * Projects any forged 3D voxel result into a crisp centered 2D front-view pixel sprite (IntArray),
     * auto-framing tight non-empty bounds so wings, crowns, ears, and staffs never clip off-canvas.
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

        var minX = g
        var maxX = -1
        var minY = g
        var maxY = -1

        for (v in result.voxels) {
            val gx = v.x.coerceIn(0, g - 1)
            val gy = (g - 1 - v.y).coerceIn(0, g - 1)
            val idx = gy * g + gx
            if (v.z > zBuffer[idx]) {
                zBuffer[idx] = v.z
                val depthFactor = ((v.z.toFloat() / g.toFloat()) - 0.5f) * 0.20f
                colorGrid[idx] = if (depthFactor >= 0f) {
                    blendColor(v.colorArgb, 0xFFFFFFFF.toInt(), depthFactor)
                } else {
                    blendColor(v.colorArgb, 0xFF000000.toInt(), -depthFactor)
                }
                if (gx < minX) minX = gx
                if (gx > maxX) maxX = gx
                if (gy < minY) minY = gy
                if (gy > maxY) maxY = gy
            }
        }

        val out = IntArray(w * h)
        if (maxX < minX || maxY < minY) return out

        val contentW = (maxX - minX + 1).coerceAtLeast(1)
        val contentH = (maxY - minY + 1).coerceAtLeast(1)
        val margin = max(1, (min(w, h) * 0.08f).roundToInt())
        val availW = (w - margin * 2).coerceAtLeast(1)
        val availH = (h - margin * 2).coerceAtLeast(1)
        val scale = min(availW.toFloat() / contentW.toFloat(), availH.toFloat() / contentH.toFloat())
        val drawW = (contentW * scale).roundToInt().coerceIn(1, availW)
        val drawH = (contentH * scale).roundToInt().coerceIn(1, availH)
        val offX = (w - drawW) / 2
        val offY = (h - drawH) / 2

        for (py in 0 until drawH) {
            val gy = (minY + (py * contentH) / drawH).coerceIn(0, g - 1)
            val dstY = offY + py
            if (dstY !in 0 until h) continue
            for (px in 0 until drawW) {
                val gx = (minX + (px * contentW) / drawW).coerceIn(0, g - 1)
                val dstX = offX + px
                if (dstX !in 0 until w) continue
                val c = colorGrid[gy * g + gx]
                if (c != 0) out[dstY * w + dstX] = c
            }
        }
        return out
    }

    private fun detectArchetype(tokens: Set<String>): ForgeArchetype = when {
        tokens.any {
            it in setOf(
                "princess", "fairy", "pixie", "queen", "mermaid", "witch",
                "angel", "bride", "dancer", "elf", "goddess", "girl", "lady", "valkyrie", "empress"
            )
        } -> ForgeArchetype.PRINCESS_FAIRY
        tokens.any {
            it in setOf(
                "butterfly", "butterflies", "moth", "dragonfly", "monarch", "morpho",
                "bird", "phoenix", "eagle", "owl", "swan", "dove", "parrot", "crow"
            )
        } -> ForgeArchetype.BUTTERFLY_BIRD
        tokens.any {
            it in setOf(
                "cat", "kitty", "kitten", "neko", "fox", "wolf", "dog", "puppy",
                "bunny", "rabbit", "hare", "bear", "panda", "lion", "tiger", "unicorn", "deer", "pet"
            )
        } -> ForgeArchetype.ANIMAL_PET
        tokens.any {
            it in setOf("ghost", "spirit", "wisp", "phantom", "specter", "reaper", "skeleton", "skull", "undead")
        } -> ForgeArchetype.GHOST_SPIRIT
        tokens.any {
            it in setOf("flower", "rose", "lotus", "tulip", "daisy", "sunflower", "blossom", "sakura", "mushroom", "shroom", "toadstool")
        } -> ForgeArchetype.FLOWER_PLANT
        tokens.any { it in setOf("ship", "starship", "spaceship", "vehicle", "car", "rover", "boat", "craft", "fighter") } -> ForgeArchetype.VEHICLE_SHIP
        tokens.any { it in setOf("tree", "oak", "pine", "bush", "plant", "foliage") } -> ForgeArchetype.TREE_NATURE
        tokens.any { it in setOf("tower", "castle", "house", "building", "shrine", "altar", "pillar") } -> ForgeArchetype.BUILDING_PROP
        tokens.any { it in setOf("torch", "lantern", "lamp", "brazier", "campfire") } -> ForgeArchetype.TORCH_PROP
        tokens.any { it in setOf("bow", "crossbow", "arrow") } -> ForgeArchetype.BOW_RANGED
        tokens.any { it in setOf("dragon", "wyrm", "beast", "monster", "drake", "demon") } -> ForgeArchetype.DRAGON_BEAST
        tokens.any { it in setOf("mech", "golem", "titan", "tank", "robot", "bot") } -> ForgeArchetype.MECH_GOLEM
        tokens.any { it in setOf("slime", "blob", "ooze", "creature") } -> ForgeArchetype.SLIME_CREATURE
        tokens.any { it in setOf("sword", "katana", "dagger", "axe", "blade", "spear") } &&
            tokens.none { it in setOf("knight", "samurai", "hero", "warrior", "paladin", "mage", "wizard") } -> ForgeArchetype.WEAPON_SWORD
        tokens.any { it in setOf("crystal", "gem", "potion", "orb", "flask") } &&
            tokens.none { it in setOf("knight", "hero", "wizard", "dragon", "golem") } -> ForgeArchetype.CRYSTAL_ITEM
        tokens.any { it in setOf("chest", "crate", "box", "treasure") } -> ForgeArchetype.CHEST_PROP
        tokens.contains("boss") -> ForgeArchetype.DRAGON_BEAST
        else -> ForgeArchetype.HUMANOID_HERO
    }

    private fun hasExplicitThemeKeyword(tokens: Set<String>): Boolean = tokens.any {
        it in setOf(
            "pink", "rose", "sakura", "blossom", "magenta", "pastel", "fairy", "pixie", "cute",
            "butterfly", "iridescent", "rainbow", "monarch", "morpho", "cyber", "neon", "cyan",
            "plasma", "laser", "tron", "frost", "ice", "snow", "glacier", "winter", "cryo",
            "lava", "fire", "flame", "magma", "inferno", "ember", "crimson", "red", "shadow",
            "void", "dark", "purple", "violet", "arcane", "necromancer", "demon", "gold", "golden",
            "royal", "king", "crown", "paladin", "holy", "toxic", "forest", "emerald", "green",
            "poison", "nature", "ocean", "sea", "aqua", "teal", "water", "mermaid", "coral",
            "galaxy", "star", "starlight", "moon", "cosmic", "night", "celestial", "sunset",
            "orange", "amber", "peach", "autumn", "angel", "white", "pearl", "silver", "ivory"
        )
    }

    private fun curatedThemesForArchetype(archetype: ForgeArchetype): List<ForgePaletteTheme> = when (archetype) {
        ForgeArchetype.PRINCESS_FAIRY -> listOf(
            ForgePaletteTheme.PASTEL_FAIRY,
            ForgePaletteTheme.IRIDESCENT_WING,
            ForgePaletteTheme.SAKURA_ROSE,
            ForgePaletteTheme.STARLIGHT_GALAXY
        )
        ForgeArchetype.BUTTERFLY_BIRD -> listOf(
            ForgePaletteTheme.IRIDESCENT_WING,
            ForgePaletteTheme.SUNSET_AMBER,
            ForgePaletteTheme.PASTEL_FAIRY,
            ForgePaletteTheme.OCEAN_AQUA
        )
        ForgeArchetype.ANIMAL_PET -> listOf(
            ForgePaletteTheme.SUNSET_AMBER,
            ForgePaletteTheme.PASTEL_FAIRY,
            ForgePaletteTheme.PEARL_WHITE,
            ForgePaletteTheme.STARLIGHT_GALAXY
        )
        ForgeArchetype.GHOST_SPIRIT -> listOf(
            ForgePaletteTheme.STARLIGHT_GALAXY,
            ForgePaletteTheme.FROST_ICE,
            ForgePaletteTheme.SHADOW_VOID,
            ForgePaletteTheme.OCEAN_AQUA
        )
        ForgeArchetype.FLOWER_PLANT -> listOf(
            ForgePaletteTheme.SAKURA_ROSE,
            ForgePaletteTheme.SUNSET_AMBER,
            ForgePaletteTheme.PASTEL_FAIRY,
            ForgePaletteTheme.STARLIGHT_GALAXY
        )
        ForgeArchetype.DRAGON_BEAST -> listOf(
            ForgePaletteTheme.FROST_ICE,
            ForgePaletteTheme.INFERNO_LAVA,
            ForgePaletteTheme.SHADOW_VOID,
            ForgePaletteTheme.TOXIC_FOREST
        )
        ForgeArchetype.TORCH_PROP -> listOf(ForgePaletteTheme.INFERNO_LAVA, ForgePaletteTheme.SUNSET_AMBER, ForgePaletteTheme.ROYAL_GOLD)
        ForgeArchetype.TREE_NATURE -> listOf(ForgePaletteTheme.TOXIC_FOREST, ForgePaletteTheme.SAKURA_ROSE, ForgePaletteTheme.SUNSET_AMBER)
        ForgeArchetype.VEHICLE_SHIP -> listOf(ForgePaletteTheme.CYBER_NEON, ForgePaletteTheme.STARLIGHT_GALAXY, ForgePaletteTheme.PEARL_WHITE)
        else -> listOf(
            ForgePaletteTheme.STEEL_KNIGHT,
            ForgePaletteTheme.ROYAL_GOLD,
            ForgePaletteTheme.CYBER_NEON,
            ForgePaletteTheme.FROST_ICE
        )
    }

    private fun detectTheme(tokens: Set<String>, archetype: ForgeArchetype): ForgePaletteTheme = when {
        tokens.any { it in setOf("cyber", "neon", "cyan", "sci", "plasma", "laser", "tron") } -> ForgePaletteTheme.CYBER_NEON
        tokens.any { it in setOf("frost", "ice", "snow", "glacier", "winter", "cryo") } -> ForgePaletteTheme.FROST_ICE
        tokens.any { it in setOf("lava", "fire", "flame", "magma", "inferno", "ember", "crimson", "red") } -> ForgePaletteTheme.INFERNO_LAVA
        tokens.any { it in setOf("pink", "rose", "sakura", "blossom", "magenta") } -> ForgePaletteTheme.SAKURA_ROSE
        tokens.any { it in setOf("butterfly", "butterflies", "iridescent", "rainbow", "monarch", "morpho") } -> ForgePaletteTheme.IRIDESCENT_WING
        tokens.any { it in setOf("pastel", "fairy", "pixie", "princess", "unicorn", "cute", "dream") } -> ForgePaletteTheme.PASTEL_FAIRY
        tokens.any { it in setOf("ocean", "sea", "aqua", "teal", "water", "mermaid", "coral") } -> ForgePaletteTheme.OCEAN_AQUA
        tokens.any { it in setOf("galaxy", "star", "starlight", "moon", "cosmic", "night", "celestial") } -> ForgePaletteTheme.STARLIGHT_GALAXY
        tokens.any { it in setOf("sunset", "sun", "orange", "amber", "peach", "autumn") } -> ForgePaletteTheme.SUNSET_AMBER
        tokens.any { it in setOf("angel", "white", "pearl", "ivory", "silver", "swan", "holy") } -> ForgePaletteTheme.PEARL_WHITE
        tokens.any { it in setOf("shadow", "void", "dark", "purple", "violet", "arcane", "necromancer", "demon", "witch") } -> ForgePaletteTheme.SHADOW_VOID
        tokens.any { it in setOf("gold", "golden", "royal", "king", "crown", "paladin") } -> ForgePaletteTheme.ROYAL_GOLD
        tokens.any { it in setOf("toxic", "forest", "emerald", "green", "poison", "slime", "nature") } -> ForgePaletteTheme.TOXIC_FOREST
        tokens.any { it in setOf("samurai", "knight", "steel") } -> ForgePaletteTheme.STEEL_KNIGHT
        else -> curatedThemesForArchetype(archetype).first()
    }

    private fun blendColor(a: Int, b: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        val r = (Color.red(a) * (1f - f) + Color.red(b) * f).roundToInt().coerceIn(0, 255)
        val g = (Color.green(a) * (1f - f) + Color.green(b) * f).roundToInt().coerceIn(0, 255)
        val bl = (Color.blue(a) * (1f - f) + Color.blue(b) * f).roundToInt().coerceIn(0, 255)
        return Color.argb(255, r, g, bl)
    }
}
