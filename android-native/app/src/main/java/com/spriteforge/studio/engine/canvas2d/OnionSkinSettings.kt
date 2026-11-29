package com.spriteforge.studio.engine.canvas2d

import kotlinx.serialization.Serializable

/**
 * Configuration model for independent forward/backward onion-skinning
 * opacity and adjacent frame range counts.
 */
@Serializable
data class OnionSkinSettings(
    val enabled: Boolean = false,
    val tintColorsEnabled: Boolean = true,
    val backwardOpacity: Float = 0.35f,
    val forwardOpacity: Float = 0.25f,
    val backwardFrameRange: Int = 1,
    val forwardFrameRange: Int = 1
) {
    fun clamped(): OnionSkinSettings = copy(
        backwardOpacity = backwardOpacity.coerceIn(0f, 1f),
        forwardOpacity = forwardOpacity.coerceIn(0f, 1f),
        backwardFrameRange = backwardFrameRange.coerceIn(0, MAX_FRAME_RANGE),
        forwardFrameRange = forwardFrameRange.coerceIn(0, MAX_FRAME_RANGE)
    )

    /**
     * Computes attenuated opacity for a ghost frame [distance] (`1..range`) away from active frame.
     */
    fun opacityForOffset(distance: Int, isForward: Boolean): Float {
        if (distance <= 0) return 0f
        val base = if (isForward) forwardOpacity else backwardOpacity
        val maxRange = if (isForward) forwardFrameRange else backwardFrameRange
        if (maxRange <= 0 || distance > maxRange || base <= 0f) return 0f
        val falloff = 1f - ((distance - 1).toFloat() / (maxRange + 1).toFloat())
        return (base * falloff).coerceIn(0.04f, 1f)
    }

    companion object {
        const val MAX_FRAME_RANGE = 5
    }
}
