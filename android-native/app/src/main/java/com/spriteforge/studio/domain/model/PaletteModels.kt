package com.spriteforge.studio.domain.model

data class RetroPalette(
    val id: String,
    val name: String,
    val colors: List<Int>
)

object BuiltInPalettes {
    private fun hex(vararg codes: String): List<Int> = codes.map { code ->
        val clean = code.removePrefix("#")
        (0xFF000000L or clean.toLong(16)).toInt()
    }

    val PICO8 = RetroPalette(
        id = "pico8",
        name = "Fantasy 16",
        colors = hex(
            "#000000", "#1D2B53", "#7E2553", "#008751",
            "#AB5236", "#5F574F", "#C2C3C7", "#FFF1E8",
            "#FF004D", "#FFA300", "#FFEC27", "#00E436",
            "#29ADFF", "#83769C", "#FF77A8", "#FFCCAA"
        )
    )

    val GAMEBOY = RetroPalette(
        id = "gameboy",
        name = "Pocket Green 4",
        colors = hex("#0F380F", "#306230", "#8BAC0F", "#9BBC0F")
    )

    val NES = RetroPalette(
        id = "nes",
        name = "8-Bit Retro 24",
        colors = hex(
            "#000000", "#FCFCFC", "#F8F8F8", "#BCBCBC",
            "#7C7C7C", "#A4E4FC", "#3CBCFC", "#0078F8",
            "#0000FC", "#B8B8F8", "#6888FC", "#0058F8",
            "#D800CC", "#E40058", "#F83800", "#E45C10",
            "#AC7C00", "#F8B800", "#F8D878", "#00B800",
            "#00A800", "#00A844", "#008888", "#58F898"
        )
    )

    val ENDESGA32 = RetroPalette(
        id = "endesga32",
        name = "Indie 32",
        colors = hex(
            "#BE4A2F", "#D77643", "#EAD4AA", "#E4A672", "#B86F56", "#733E39", "#3E2731", "#A22633",
            "#E43B44", "#F77622", "#FEAE34", "#FEE761", "#63C74D", "#3E8948", "#265C42", "#193C3E",
            "#124E89", "#0099DB", "#2CE8F5", "#FFFFFF", "#C0CBDC", "#8B9BB4", "#5A6988", "#3A4466",
            "#262B44", "#181425", "#FF0044", "#68386C", "#B55088", "#F6757A", "#E8B796", "#C28569"
        )
    )

    val ALL: List<RetroPalette> = listOf(PICO8, GAMEBOY, NES, ENDESGA32)
}

object HueShiftRampGenerator {
    /**
     * Generates a 7-color hue-shifted pixel-art shading ramp around [baseArgb]:
     * 3 cool/saturated shadows -> [baseArgb] -> 3 warm/bright highlights.
     */
    fun generateHueShiftedRamp(baseArgb: Int, stepsEachSide: Int = 3): List<Int> {
        val count = stepsEachSide.coerceIn(1, 5)
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(baseArgb or 0xFF000000.toInt(), hsv)
        val baseH = hsv[0]
        val baseS = hsv[1]
        val baseV = hsv[2]

        val out = ArrayList<Int>(count * 2 + 1)
        // Shadows: shift hue toward cool violet-blue (245 deg), boost saturation slightly, drop value
        for (i in count downTo 1) {
            val t = i.toFloat() / count.toFloat()
            val h = shiftHueToward(baseH, targetDeg = 245f, amountDeg = 28f * t)
            val s = (baseS + 0.14f * t).coerceIn(0f, 1f)
            val v = (baseV * (1f - 0.58f * t)).coerceIn(0.06f, 1f)
            out.add(android.graphics.Color.HSVToColor(255, floatArrayOf(h, s, v)))
        }

        out.add(baseArgb or 0xFF000000.toInt())

        // Highlights: shift hue toward warm sunlight yellow (58 deg), soften saturation, raise value
        for (i in 1..count) {
            val t = i.toFloat() / count.toFloat()
            val h = shiftHueToward(baseH, targetDeg = 58f, amountDeg = 24f * t)
            val s = (baseS * (1f - 0.36f * t)).coerceIn(0f, 1f)
            val v = (baseV + (1f - baseV) * (0.72f * t)).coerceIn(0f, 1f)
            out.add(android.graphics.Color.HSVToColor(255, floatArrayOf(h, s, v)))
        }
        return out
    }

    fun shiftTone(argb: Int, lighten: Boolean): Int {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(argb or 0xFF000000.toInt(), hsv)
        val h = hsv[0]
        val s = hsv[1]
        val v = hsv[2]
        return if (lighten) {
            val nh = shiftHueToward(h, targetDeg = 58f, amountDeg = 10f)
            val ns = (s * 0.88f).coerceIn(0f, 1f)
            val nv = (v + 0.14f).coerceIn(0.08f, 1f)
            android.graphics.Color.HSVToColor(255, floatArrayOf(nh, ns, nv))
        } else {
            val nh = shiftHueToward(h, targetDeg = 245f, amountDeg = 12f)
            val ns = (s + 0.08f).coerceIn(0f, 1f)
            val nv = (v - 0.15f).coerceIn(0.05f, 1f)
            android.graphics.Color.HSVToColor(255, floatArrayOf(nh, ns, nv))
        }
    }

    private fun shiftHueToward(hueDeg: Float, targetDeg: Float, amountDeg: Float): Float {
        val diff = ((targetDeg - hueDeg + 540f) % 360f) - 180f
        val step = diff.coerceIn(-amountDeg, amountDeg)
        return ((hueDeg + step) + 360f) % 360f
    }
}

object PaletteTools {

    fun luminance(argb: Int): Float {
        val r = android.graphics.Color.red(argb) / 255f
        val g = android.graphics.Color.green(argb) / 255f
        val b = android.graphics.Color.blue(argb) / 255f
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }

    fun sortByHue(colors: List<Int>): List<Int> {
        val hsv = FloatArray(3)
        return colors
            .map { it or 0xFF000000.toInt() }
            .distinct()
            .sortedWith(
                compareBy<Int>(
                    { c ->
                        android.graphics.Color.colorToHSV(c, hsv)
                        hsv[1] >= 0.08f
                    },
                    { c ->
                        android.graphics.Color.colorToHSV(c, hsv)
                        if (hsv[1] < 0.08f) hsv[2] else hsv[0]
                    },
                    { c ->
                        android.graphics.Color.colorToHSV(c, hsv)
                        hsv[2]
                    }
                )
            )
    }

    fun sortByLuminance(colors: List<Int>): List<Int> = colors
        .map { it or 0xFF000000.toInt() }
        .distinct()
        .sortedBy { luminance(it) }

    fun extractUsedColors(frames: List<SpriteFrame>, maxColors: Int = 64): List<Int> {
        val unique = LinkedHashSet<Int>()
        for (frame in frames) {
            for (layer in frame.layers) {
                for (px in layer.pixels) {
                    if (((px ushr 24) and 0xFF) >= 16) {
                        unique.add(px or 0xFF000000.toInt())
                        if (unique.size >= maxColors) return unique.toList()
                    }
                }
            }
        }
        return unique.toList()
    }
}

enum class BuiltInSkinSwap(
    val id: String,
    val label: String,
    val slug: String,
    val targetHueDeg: Float,
    val satScale: Float,
    val valScale: Float
) {
    CRIMSON("crimson", "Crimson", "crimson", 6f, 1.15f, 1.02f),
    FROST("frost", "Frost", "frost", 198f, 1.08f, 1.06f),
    TOXIC("toxic", "Toxic", "toxic", 112f, 1.18f, 1.02f),
    GOLD_BOSS("gold_boss", "Gold Boss", "gold", 44f, 1.12f, 1.10f),
    SHADOW("shadow", "Shadow", "shadow", 272f, 1.05f, 0.78f)
}

object PaletteSwapGenerator {

    fun remapPixelColor(argb: Int, preset: BuiltInSkinSwap): Int {
        val alpha = (argb ushr 24) and 0xFF
        if (alpha < 16) return argb
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(argb or 0xFF000000.toInt(), hsv)
        val hue = hsv[0]
        val sat = hsv[1]
        val value = hsv[2]

        if (sat < 0.08f) {
            // Subtle atmospheric tint on grayscale armor/metallic/highlights
            val tintedSat = if (value in 0.12f..0.92f) {
                when (preset) {
                    BuiltInSkinSwap.SHADOW -> 0.18f
                    BuiltInSkinSwap.FROST -> 0.14f
                    BuiltInSkinSwap.GOLD_BOSS -> 0.22f
                    BuiltInSkinSwap.CRIMSON -> 0.14f
                    BuiltInSkinSwap.TOXIC -> 0.14f
                }
            } else sat
            val tintedVal = (value * preset.valScale).coerceIn(0.04f, 1f)
            return android.graphics.Color.HSVToColor(
                alpha,
                floatArrayOf(preset.targetHueDeg, tintedSat, tintedVal)
            )
        }

        // Preserve relative hue offsets around primary color clusters while steering toward target skin hue
        val diff = ((preset.targetHueDeg - hue + 540f) % 360f) - 180f
        val shiftedHue = ((hue + diff * 0.78f) % 360f + 360f) % 360f
        val shiftedSat = (sat * preset.satScale).coerceIn(0.12f, 1f)
        val shiftedVal = (value * preset.valScale).coerceIn(0.06f, 1f)
        return android.graphics.Color.HSVToColor(alpha, floatArrayOf(shiftedHue, shiftedSat, shiftedVal))
    }

    fun generatePresetColorMap(colors: List<Int>, preset: BuiltInSkinSwap): Map<Int, Int> {
        val out = LinkedHashMap<Int, Int>(colors.size)
        for (raw in colors) {
            val norm = raw or 0xFF000000.toInt()
            out[norm] = remapPixelColor(norm, preset)
        }
        return out
    }

    fun buildPresetSwapMap(
        frames: List<SpriteFrame>,
        palette: List<Int>,
        preset: BuiltInSkinSwap
    ): PaletteSwapMap {
        val used = PaletteTools.extractUsedColors(frames, maxColors = 96)
        val combined = (used + palette).map { it or 0xFF000000.toInt() }.distinct()
        return PaletteSwapMap(
            id = "builtin_${preset.id}",
            name = preset.label,
            colorMap = generatePresetColorMap(combined, preset)
        )
    }

    fun applyColorMapToPixels(
        pixels: IntArray,
        colorMap: Map<Int, Int>,
        fallbackPreset: BuiltInSkinSwap? = null
    ): IntArray {
        val out = pixels.copyOf()
        for (i in out.indices) {
            val cur = out[i]
            val alpha = (cur ushr 24) and 0xFF
            if (alpha < 16) continue
            val norm = cur or 0xFF000000.toInt()
            val mapped = colorMap[norm] ?: fallbackPreset?.let { remapPixelColor(norm, it) }
            if (mapped != null) {
                out[i] = (alpha shl 24) or (mapped and 0x00FFFFFF)
            }
        }
        return out
    }

    fun recolorBitmap(
        source: android.graphics.Bitmap,
        colorMap: Map<Int, Int>,
        fallbackPreset: BuiltInSkinSwap? = null
    ): android.graphics.Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val remapped = applyColorMapToPixels(pixels, colorMap, fallbackPreset)
        return android.graphics.Bitmap.createBitmap(remapped, w, h, android.graphics.Bitmap.Config.ARGB_8888)
    }
}
