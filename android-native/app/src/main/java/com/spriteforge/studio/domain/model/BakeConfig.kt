package com.spriteforge.studio.domain.model

enum class CameraPreset(val label: String, val pitchDeg: Float, val yawOffsetDeg: Float) {
    ISOMETRIC("Isometric", 35.264f, 45f),
    TOP_DOWN("Top-Down", 89f, 0f),
    SIDE("Side-View", 0f, 0f);

    fun next(): CameraPreset = entries[(ordinal + 1) % entries.size]
}

enum class EngineExportFormat(val label: String, val fileSuffix: String) {
    SPRITEFORGE_JSON("SpriteForge JSON", "_atlas.json"),
    GODOT_TRES("Godot .tres", "_frames.tres"),
    UNITY_JSON("Unity JSON", "_unity.json"),
    PHASER_JSON("Phaser 3 JSON", "_phaser.json"),
    GAMEMAKER_STRIP("GameMaker Strip", "_gm.json")
}

enum class EngineExportProfile(
    val label: String,
    val format: EngineExportFormat,
    val directions: Int,
    val pixelSize: Int
) {
    GODOT_4("Godot 4.x", EngineExportFormat.GODOT_TRES, 8, 48),
    UNITY_2D("Unity 2D", EngineExportFormat.UNITY_JSON, 8, 48),
    PHASER_3("Phaser 3", EngineExportFormat.PHASER_JSON, 8, 48),
    GAMEMAKER("GameMaker", EngineExportFormat.GAMEMAKER_STRIP, 4, 64)
}

enum class OutlineShaderMode(val label: String) {
    OFF("Off"),
    FLAT_BLACK("Black"),
    CHROMATIC_DARK("Chromatic"),
    TINT("Tint Color")
}

enum class SpriteExportScale(val label: String, val factor: Int) {
    SCALE_1X("1×", 1),
    SCALE_2X("2×", 2),
    SCALE_4X("4×", 4),
    SCALE2X_EPX("Scale2×", 2)
}

data class BakeConfig(
    val pixelSize: Int = 48,
    val renderSize: Int = 256,
    val directions: Int = 8,
    val framesPerDirection: Int = 4,
    val cameraPreset: CameraPreset = CameraPreset.ISOMETRIC,
    val ditherPattern: BayerPattern = BayerPattern.BAYER_4X4,
    val ditherStrength: Float = 0.25f,
    val addOutline: Boolean = true,
    val outlineMode: OutlineShaderMode = OutlineShaderMode.CHROMATIC_DARK,
    val outlineColor: Int = 0xFF000000.toInt(),
    val outlineTintColor: Int = 0xFF1E293B.toInt(),
    val paletteLocked: Boolean = true,
    val enableRimLight: Boolean = true,
    val keyLightAngleDeg: Float = -135f,
    val keyLightElevationDeg: Float = 55f,
    val rimLightColorHex: Long = 0xFF73CCFFL,
    val secondaryRimEnabled: Boolean = false,
    val secondaryRimColorHex: Long = 0xFFF59E0BL,
    val enableAmbientOcclusion: Boolean = true,
    val enableFloorShadow: Boolean = false,
    val enableEmissiveBloom: Boolean = false,
    val bloomIntensity: Float = 0.55f,
    val anchorBottomCenter: Boolean = false,
    val voxelMaterials: Map<Int, VoxelMaterialProperties> = emptyMap(),
    val defaultMaterial: VoxelMaterialProperties = VoxelMaterialProperties(),
    val exportFormat: EngineExportFormat = EngineExportFormat.SPRITEFORGE_JSON
)
