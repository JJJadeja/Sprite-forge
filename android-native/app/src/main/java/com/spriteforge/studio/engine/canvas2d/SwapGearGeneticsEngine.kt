package com.spriteforge.studio.engine.canvas2d

import android.graphics.Color
import com.spriteforge.studio.domain.model.PixelLayer
import com.spriteforge.studio.domain.model.SpriteFrame
import java.util.UUID
import kotlin.math.roundToInt

enum class FactionColorGene(
    val label: String,
    val hueShiftDeg: Float,
    val gearPrimaryArgb: Int,
    val gearAccentArgb: Int
) {
    ROYAL_GOLD("Royal Gold", 0f, 0xFFFACC15.toInt(), 0xFFEF4444.toInt()),
    INFERNO_RED("Inferno", -28f, 0xFFDC2626.toInt(), 0xFFF97316.toInt()),
    FROST_AZURE("Frostbite", 165f, 0xFF38BDF8.toInt(), 0xFFE0F2FE.toInt()),
    VENOM_EMERALD("Venom", 88f, 0xFF22C55E.toInt(), 0xFFA3E635.toInt()),
    SHADOW_VIOLET("Shadow", 240f, 0xFF7C3AED.toInt(), 0xFFF43F5E.toInt())
}

enum class GearHeadPreset(val label: String) {
    NONE("No Helm"),
    CROWN("Crown"),
    KNIGHT_CREST("Visor"),
    WIZARD_HAT("Mage Hat"),
    DEMON_HORNS("Horns")
}

enum class GearWeaponPreset(val label: String) {
    NONE("No Weapon"),
    SWORD("Sword"),
    FLAME_STAFF("Staff"),
    BATTLE_AXE("Axe")
}

/**
 * Engine #3: Swap-Gear Genetics Forge
 * Takes 1 base hero frame (reading `sockets` or auto-anchors) and spawns equipped faction variants
 * with pixel-aligned headgear, weapons, and HSV palette mutation.
 */
object SwapGearGeneticsEngine {

    fun generateSingleVariant(
        sourceFrame: SpriteFrame,
        width: Int,
        height: Int,
        gene: FactionColorGene,
        head: GearHeadPreset,
        weapon: GearWeaponPreset
    ): SpriteFrame {
        val base = IntArray(width * height)
        val bmp = PixelRasterizer.compositeLayers(sourceFrame.layers, width, height)
        bmp.getPixels(base, 0, width, 0, 0, width, height)
        bmp.recycle()

        val bounds = PixelRasterizer.findContentBounds(listOf(sourceFrame), width, height)
        val mutated = if (gene.hueShiftDeg != 0f) {
            shiftNonSkinHue(base, gene.hueShiftDeg)
        } else {
            base.copyOf()
        }

        // Locate Head & Weapon sockets or smart bounds fallback
        val headSocket = sourceFrame.sockets.firstOrNull {
            it.name.contains("head", ignoreCase = true) || it.name.contains("hat", ignoreCase = true)
        }
        val hx = headSocket?.x ?: (bounds?.let { it.x + it.width / 2 } ?: (width / 2))
        val hy = headSocket?.y ?: (bounds?.y ?: (height / 4))

        val weaponSocket = sourceFrame.sockets.firstOrNull {
            it.name.contains("weapon", ignoreCase = true) ||
                it.name.contains("hand", ignoreCase = true) ||
                it.name.contains("sword", ignoreCase = true)
        }
        val wx = weaponSocket?.x ?: (bounds?.let { (it.x + it.width).coerceAtMost(width - 2) } ?: (width * 3 / 4))
        val wy = weaponSocket?.y ?: (bounds?.let { it.y + (it.height * 0.55f).roundToInt() } ?: (height / 2))

        fun putPx(px: Int, py: Int, color: Int) {
            if (px in 0 until width && py in 0 until height) {
                mutated[py * width + px] = color
            }
        }

        val outline = 0xFF090D16.toInt()
        when (head) {
            GearHeadPreset.NONE -> Unit
            GearHeadPreset.CROWN -> {
                for (dx in -2..2) putPx(hx + dx, hy - 1, gene.gearPrimaryArgb)
                putPx(hx - 2, hy - 2, gene.gearPrimaryArgb)
                putPx(hx, hy - 2, gene.gearAccentArgb)
                putPx(hx + 2, hy - 2, gene.gearPrimaryArgb)
            }
            GearHeadPreset.KNIGHT_CREST -> {
                for (dx in -2..2) {
                    putPx(hx + dx, hy - 1, gene.gearPrimaryArgb)
                    putPx(hx + dx, hy, outline)
                }
                putPx(hx, hy - 2, gene.gearAccentArgb)
                putPx(hx, hy - 3, gene.gearAccentArgb)
            }
            GearHeadPreset.WIZARD_HAT -> {
                for (dx in -3..3) putPx(hx + dx, hy - 1, gene.gearPrimaryArgb)
                for (dx in -2..2) putPx(hx + dx, hy - 2, gene.gearPrimaryArgb)
                for (dx in -1..1) putPx(hx + dx, hy - 3, gene.gearAccentArgb)
                putPx(hx + 1, hy - 4, gene.gearPrimaryArgb)
            }
            GearHeadPreset.DEMON_HORNS -> {
                putPx(hx - 2, hy - 1, gene.gearAccentArgb)
                putPx(hx - 3, hy - 2, gene.gearPrimaryArgb)
                putPx(hx + 2, hy - 1, gene.gearAccentArgb)
                putPx(hx + 3, hy - 2, gene.gearPrimaryArgb)
            }
        }

        when (weapon) {
            GearWeaponPreset.NONE -> Unit
            GearWeaponPreset.SWORD -> {
                putPx(wx, wy, 0xFF94A3B8.toInt())
                putPx(wx - 1, wy - 1, gene.gearAccentArgb)
                putPx(wx + 1, wy + 1, gene.gearAccentArgb)
                for (k in 1..4) putPx(wx + k, wy - k, 0xFFE2E8F0.toInt())
                putPx(wx + 4, wy - 4, gene.gearPrimaryArgb)
            }
            GearWeaponPreset.FLAME_STAFF -> {
                for (k in -2..2) putPx(wx, wy + k, 0xFF92400E.toInt())
                putPx(wx, wy - 3, gene.gearPrimaryArgb)
                putPx(wx - 1, wy - 3, gene.gearAccentArgb)
                putPx(wx + 1, wy - 3, gene.gearAccentArgb)
                putPx(wx, wy - 4, Color.WHITE)
            }
            GearWeaponPreset.BATTLE_AXE -> {
                for (k in -2..2) putPx(wx, wy + k, 0xFF78350F.toInt())
                putPx(wx + 1, wy - 2, gene.gearPrimaryArgb)
                putPx(wx + 2, wy - 2, gene.gearAccentArgb)
                putPx(wx + 2, wy - 1, gene.gearAccentArgb)
                putPx(wx + 1, wy - 1, gene.gearPrimaryArgb)
            }
        }

        return SpriteFrame(
            id = UUID.randomUUID().toString(),
            name = "${gene.label}_${head.name.take(3)}",
            durationMs = sourceFrame.durationMs,
            customDurationMs = sourceFrame.customDurationMs,
            layers = listOf(
                PixelLayer(
                    id = UUID.randomUUID().toString(),
                    name = gene.label,
                    pixels = mutated
                )
            ),
            pivotX = sourceFrame.pivotX,
            pivotY = sourceFrame.pivotY,
            boxes = sourceFrame.boxes,
            sockets = sourceFrame.sockets
        )
    }

    fun generateSquadBatch(
        sourceFrame: SpriteFrame,
        width: Int,
        height: Int
    ): List<SpriteFrame> {
        val recipes = listOf(
            Triple(FactionColorGene.ROYAL_GOLD, GearHeadPreset.CROWN, GearWeaponPreset.SWORD),
            Triple(FactionColorGene.INFERNO_RED, GearHeadPreset.DEMON_HORNS, GearWeaponPreset.BATTLE_AXE),
            Triple(FactionColorGene.FROST_AZURE, GearHeadPreset.WIZARD_HAT, GearWeaponPreset.FLAME_STAFF),
            Triple(FactionColorGene.VENOM_EMERALD, GearHeadPreset.KNIGHT_CREST, GearWeaponPreset.SWORD),
            Triple(FactionColorGene.SHADOW_VIOLET, GearHeadPreset.DEMON_HORNS, GearWeaponPreset.FLAME_STAFF)
        )
        return recipes.map { (g, h, w) ->
            generateSingleVariant(sourceFrame, width, height, g, h, w)
        }
    }

    private fun shiftNonSkinHue(src: IntArray, deg: Float): IntArray {
        val out = IntArray(src.size)
        val hsv = FloatArray(3)
        for (i in src.indices) {
            val c = src[i]
            val a = Color.alpha(c)
            if (a < 16) continue
            Color.colorToHSV(c, hsv)
            // Keep very low-saturation outlines/whites & subtle warm skin tones recognizable
            if (hsv[1] > 0.24f && hsv[2] > 0.18f) {
                hsv[0] = ((hsv[0] + deg) % 360f + 360f) % 360f
            }
            out[i] = Color.HSVToColor(a, hsv)
        }
        return out
    }
}
