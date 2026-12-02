package com.spriteforge.studio.domain.model

import com.spriteforge.studio.engine.audio.ChiptuneSfxPreset
import kotlinx.serialization.Serializable

enum class CanvasTool {
    PENCIL,
    DITHER,
    SHADE,
    ERASER,
    LINE,
    RECT,
    CIRCLE,
    BUCKET,
    EYEDROPPER,
    MOVE,
    SELECT,
    STAMP
}

enum class ShadeDirection(val label: String) {
    DARKEN("Darken"),
    LIGHTEN("Lighten")
}

enum class CanvasAnchor(val label: String) {
    TOP_LEFT("Top-Left"),
    CENTER("Center")
}

enum class SymmetryAxis {
    NONE,
    X,
    Y,
    XY
}

@Serializable
enum class LayerBlendMode(val label: String) {
    NORMAL("Normal"),
    MULTIPLY("Multiply"),
    SCREEN("Screen"),
    ADD("Add")
}

@Serializable
enum class PlaybackLoopMode(val label: String) {
    FORWARD("Loop"),
    PING_PONG("Ping-Pong")
}

@Serializable
enum class BayerPattern(val label: String, val matrixDimension: Int) {
    NONE("Off", 0),
    BAYER_2X2("2x2", 2),
    BAYER_4X4("4x4", 4),
    BAYER_8X8("8x8", 8)
}

@Serializable
data class PixelLayer(
    val id: String,
    val name: String,
    val visible: Boolean = true,
    val opacity: Float = 1f,
    val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
    val alphaLocked: Boolean = false,
    val pixels: IntArray,
    val bayerPattern: BayerPattern = BayerPattern.NONE,
    val bayerSpread: Float = 48f
) {
    fun clone(): PixelLayer = copy(pixels = pixels.copyOf())

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PixelLayer) return false
        return id == other.id &&
            name == other.name &&
            visible == other.visible &&
            opacity == other.opacity &&
            blendMode == other.blendMode &&
            alphaLocked == other.alphaLocked &&
            bayerPattern == other.bayerPattern &&
            bayerSpread == other.bayerSpread &&
            pixels.contentEquals(other.pixels)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + visible.hashCode()
        result = 31 * result + opacity.hashCode()
        result = 31 * result + blendMode.hashCode()
        result = 31 * result + alphaLocked.hashCode()
        result = 31 * result + bayerPattern.hashCode()
        result = 31 * result + bayerSpread.hashCode()
        result = 31 * result + pixels.contentHashCode()
        return result
    }
}

@Serializable
enum class FrameBoxKind(val label: String, val colorHex: Long) {
    HITBOX("Hitbox", 0xFFEF4444L),
    HURTBOX("Hurtbox", 0xFF34D399L),
    COLLISION("Collider", 0xFFF59E0BL)
}

@Serializable
data class FrameBox(
    val id: String,
    val name: String,
    val kind: FrameBoxKind = FrameBoxKind.HITBOX,
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int
)

@Serializable
data class SpritePoint(
    val id: String,
    val name: String,
    val x: Int,
    val y: Int
)

@Serializable
data class PaletteSwapMap(
    val id: String,
    val name: String,
    val colorMap: Map<Int, Int> = emptyMap()
)

@Serializable
data class FrameJuiceEvent(
    val sfxPreset: ChiptuneSfxPreset = ChiptuneSfxPreset.NONE,
    val hitStopMs: Int = 0,
    val shakePx: Int = 0,
    val sparkColorHex: Long = 0xFFFACC15L,
    val sparkCount: Int = 0
)

@Serializable
data class SpriteFrame(
    val id: String,
    val name: String,
    val durationMs: Int = 120,
    val customDurationMs: Int? = null,
    val layers: List<PixelLayer>,
    val pivotX: Int? = null,
    val pivotY: Int? = null,
    val boxes: List<FrameBox> = emptyList(),
    val sockets: List<SpritePoint> = emptyList(),
    val juice: FrameJuiceEvent? = null
) {
    fun clone(): SpriteFrame = copy(
        layers = layers.map { it.clone() },
        boxes = boxes.toList(),
        sockets = sockets.toList(),
        juice = juice?.copy()
    )
}

@Serializable
data class FrameTag(
    val id: String,
    val name: String,
    val fromFrame: Int,
    val toFrame: Int,
    val colorHex: Long = 0xFF38BDF8L
)

@Serializable
data class SpriteProject(
    val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val fps: Int = 8,
    val loopMode: PlaybackLoopMode = PlaybackLoopMode.FORWARD,
    val frames: List<SpriteFrame>,
    val palette: List<Int>,
    val tags: List<String> = emptyList(),
    val frameTags: List<FrameTag> = emptyList(),
    val swapVariants: List<PaletteSwapMap> = emptyList(),
    val updatedAtMs: Long = System.currentTimeMillis()
)
