package com.spriteforge.studio.domain.model

import android.graphics.Color
import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
data class VoxelMaterialProperties(
    val metallic: Float = DEFAULT_METALLIC,
    val roughness: Float = DEFAULT_ROUGHNESS,
    val emissive: Float = DEFAULT_EMISSIVE,
    val noise: Float = DEFAULT_NOISE
) {
    fun clamped(): VoxelMaterialProperties = VoxelMaterialProperties(
        metallic = metallic.coerceIn(0f, 1f),
        roughness = roughness.coerceIn(0.04f, 1f),
        emissive = emissive.coerceIn(0f, 1f),
        noise = noise.coerceIn(0f, 1f)
    )

    companion object {
        const val DEFAULT_METALLIC = 0.08f
        const val DEFAULT_ROUGHNESS = 0.38f
        const val DEFAULT_EMISSIVE = 0f
        const val DEFAULT_NOISE = 0f
    }
}

@Serializable
data class VoxelColorMaterial(
    val colorArgb: Int,
    val label: String? = null,
    val metallic: Float = VoxelMaterialProperties.DEFAULT_METALLIC,
    val roughness: Float = VoxelMaterialProperties.DEFAULT_ROUGHNESS,
    val emissive: Float = VoxelMaterialProperties.DEFAULT_EMISSIVE,
    val noise: Float = VoxelMaterialProperties.DEFAULT_NOISE
) {
    fun toProperties(): VoxelMaterialProperties =
        VoxelMaterialProperties(
            metallic = metallic,
            roughness = roughness,
            emissive = emissive,
            noise = noise
        ).clamped()
}

@Serializable
data class VoxelBlock(
    val x: Int,
    val y: Int,
    val z: Int,
    val colorArgb: Int
)

@Serializable
data class VoxelKeyframe(
    val id: String,
    val name: String,
    val durationMs: Int = 180,
    val voxels: List<VoxelBlock>
)

data class VoxelMaterialPreset(
    val id: String,
    val label: String,
    val properties: VoxelMaterialProperties
)

object VoxelMaterialPresets {
    val MATTE = VoxelMaterialPreset(
        id = "matte",
        label = "Matte",
        properties = VoxelMaterialProperties(metallic = 0.00f, roughness = 0.88f, emissive = 0f, noise = 0f)
    )
    val SATIN = VoxelMaterialPreset(
        id = "satin",
        label = "Satin",
        properties = VoxelMaterialProperties(metallic = 0.08f, roughness = 0.38f, emissive = 0f, noise = 0f)
    )
    val BRUSHED_METAL = VoxelMaterialPreset(
        id = "brushed_metal",
        label = "Metal",
        properties = VoxelMaterialProperties(metallic = 0.85f, roughness = 0.24f, emissive = 0f, noise = 0.14f)
    )
    val CHROME = VoxelMaterialPreset(
        id = "chrome",
        label = "Chrome",
        properties = VoxelMaterialProperties(metallic = 1.00f, roughness = 0.08f, emissive = 0f, noise = 0f)
    )
    val GOLD = VoxelMaterialPreset(
        id = "gold",
        label = "Polished",
        properties = VoxelMaterialProperties(metallic = 0.95f, roughness = 0.16f, emissive = 0f, noise = 0f)
    )
    val EMISSIVE_GLOW = VoxelMaterialPreset(
        id = "emissive",
        label = "Neon Glow",
        properties = VoxelMaterialProperties(metallic = 0.10f, roughness = 0.24f, emissive = 0.85f, noise = 0f)
    )
    val WEATHERED = VoxelMaterialPreset(
        id = "weathered",
        label = "Weathered",
        properties = VoxelMaterialProperties(metallic = 0.04f, roughness = 0.92f, emissive = 0f, noise = 0.48f)
    )

    val ALL: List<VoxelMaterialPreset> = listOf(
        MATTE,
        SATIN,
        BRUSHED_METAL,
        CHROME,
        GOLD,
        EMISSIVE_GLOW,
        WEATHERED
    )
}

fun Int.normalizedVoxelColor(): Int = this or 0xFF000000.toInt()

fun Int.toHexRgbString(): String =
    String.format(Locale.US, "#%06X", this and 0x00FFFFFF)

fun Map<Int, VoxelMaterialProperties>.materialFor(
    colorArgb: Int,
    fallback: VoxelMaterialProperties = VoxelMaterialProperties()
): VoxelMaterialProperties =
    this[colorArgb.normalizedVoxelColor()]?.clamped() ?: fallback.clamped()

fun colorDistanceSq(argbA: Int, argbB: Int): Int {
    val dr = Color.red(argbA) - Color.red(argbB)
    val dg = Color.green(argbA) - Color.green(argbB)
    val db = Color.blue(argbA) - Color.blue(argbB)
    return dr * dr + dg * dg + db * db
}
