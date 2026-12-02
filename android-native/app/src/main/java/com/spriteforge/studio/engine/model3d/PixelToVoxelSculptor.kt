package com.spriteforge.studio.engine.model3d

import android.graphics.Color
import com.spriteforge.studio.domain.model.VoxelBlock
import com.spriteforge.studio.domain.model.normalizedVoxelColor
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class DepthSculptProfile(val label: String, val summary: String) {
    HERO_ROUNDED("Hero Sculpt", "Bulges torso & face outward via distance-field inflation"),
    ARMOR_RELIEF("Armor Relief", "Pushes bright highlights forward while keeping dark crevices recessed"),
    BEVEL_CREST("Bevel Crest", "Pyramidal stepped bevels ideal for swords, shields & crests"),
    FLAT_SLAB("Flat Slab", "Uniform straight extrusion matching exact 2D thickness")
}

data class PixelToVoxelResult(
    val gridSize: Int,
    val voxels: List<VoxelBlock>,
    val peakDepth: Int
)

/**
 * Reverse-Baker Engine: converts a flat 2D sprite bitmap into a volumetric 3D voxel sculpt
 * using silhouette distance-field inflation, shading-luminance relief, and optional Z-mirroring.
 */
object PixelToVoxelSculptor {

    fun sculptFrom2D(
        width: Int,
        height: Int,
        pixels: IntArray,
        profile: DepthSculptProfile = DepthSculptProfile.HERO_ROUNDED,
        maxDepth: Int = 6,
        symmetricZ: Boolean = true
    ): PixelToVoxelResult {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        val maxDim = max(safeW, safeH)
        val step = if (maxDim > 24) ceil(maxDim / 24.0).toInt().coerceAtLeast(1) else 1
        val sampledW = (safeW + step - 1) / step
        val sampledH = (safeH + step - 1) / step
        val clampedDepth = maxDepth.coerceIn(2, 10)
        val gridSize = max(12, max(sampledW, max(sampledH, clampedDepth + 4)))

        val sampledColors = IntArray(sampledW * sampledH)
        val solid = BooleanArray(sampledW * sampledH)
        val luma = FloatArray(sampledW * sampledH)

        for (sy in 0 until sampledH) {
            val srcY = (sy * step).coerceAtMost(safeH - 1)
            for (sx in 0 until sampledW) {
                val srcX = (sx * step).coerceAtMost(safeW - 1)
                val argb = pixels[srcY * safeW + srcX]
                val alpha = (argb ushr 24) and 0xFF
                if (alpha >= 16) {
                    val idx = sy * sampledW + sx
                    val norm = argb.normalizedVoxelColor()
                    sampledColors[idx] = norm
                    solid[idx] = true
                    val r = Color.red(norm)
                    val g = Color.green(norm)
                    val b = Color.blue(norm)
                    luma[idx] = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                }
            }
        }

        // Exact 2-pass Chamfer Distance Transform from silhouette exterior (in sampled pixel units)
        val inf = sampledW + sampledH + 4
        val dist = IntArray(sampledW * sampledH) { i -> if (solid[i]) inf else 0 }

        for (y in 0 until sampledH) {
            for (x in 0 until sampledW) {
                val i = y * sampledW + x
                if (!solid[i]) continue
                var d = dist[i]
                if (x > 0) d = min(d, dist[i - 1] + 1) else d = 1
                if (y > 0) d = min(d, dist[i - sampledW] + 1) else d = 1
                dist[i] = d
            }
        }
        for (y in sampledH - 1 downTo 0) {
            for (x in sampledW - 1 downTo 0) {
                val i = y * sampledW + x
                if (!solid[i]) continue
                var d = dist[i]
                if (x < sampledW - 1) d = min(d, dist[i + 1] + 1) else d = 1
                if (y < sampledH - 1) d = min(d, dist[i + sampledW] + 1) else d = 1
                dist[i] = d
            }
        }

        val maxDist = (dist.filterIndexed { idx, _ -> solid[idx] }.maxOrNull() ?: 1).coerceAtLeast(1)
        val offsetX = (gridSize - sampledW) / 2
        val offsetY = (gridSize - sampledH) / 2
        val centerZ = gridSize / 2

        val voxelMap = LinkedHashMap<Triple<Int, Int, Int>, VoxelBlock>(sampledW * sampledH * 3)
        var peakDepth = 1

        for (sy in 0 until sampledH) {
            for (sx in 0 until sampledW) {
                val i = sy * sampledW + sx
                if (!solid[i]) continue
                val color = sampledColors[i]
                val dNorm = (dist[i].toFloat() / maxDist.toFloat()).coerceIn(0f, 1f)
                val lum = luma[i]

                // Detect dark outline pixels near silhouette edges so outlines stay crisp (depth 1-2)
                val isOutlineLike = dist[i] <= 1 && lum < 0.28f

                val rawThickness = when (profile) {
                    DepthSculptProfile.FLAT_SLAB -> clampedDepth.toFloat()
                    DepthSculptProfile.HERO_ROUNDED -> {
                        if (isOutlineLike) 1f
                        else {
                            val dome = sqrt(dNorm)
                            val relief = (lum - 0.35f) * 1.6f
                            (1f + dome * (clampedDepth - 1f) + relief).coerceIn(1f, clampedDepth.toFloat())
                        }
                    }
                    DepthSculptProfile.ARMOR_RELIEF -> {
                        if (isOutlineLike) 1f
                        else {
                            val base = 1.5f + dNorm * (clampedDepth * 0.48f)
                            val highlightBoost = lum * (clampedDepth * 0.55f)
                            (base + highlightBoost).coerceIn(1f, clampedDepth.toFloat())
                        }
                    }
                    DepthSculptProfile.BEVEL_CREST -> {
                        if (isOutlineLike) 1f
                        else (1f + dNorm * (clampedDepth - 1f)).coerceIn(1f, clampedDepth.toFloat())
                    }
                }

                val thickness = rawThickness.roundToInt().coerceIn(1, clampedDepth)
                if (thickness > peakDepth) peakDepth = thickness

                val vx = (offsetX + sx).coerceIn(0, gridSize - 1)
                val vy = (offsetY + (sampledH - 1 - sy)).coerceIn(0, gridSize - 1)

                if (symmetricZ) {
                    val zStart = (centerZ - thickness / 2).coerceIn(0, gridSize - 1)
                    val zEnd = (zStart + thickness - 1).coerceIn(zStart, gridSize - 1)
                    for (vz in zStart..zEnd) {
                        voxelMap[Triple(vx, vy, vz)] = VoxelBlock(vx, vy, vz, color)
                    }
                } else {
                    val backZ = (centerZ - 1).coerceIn(0, gridSize - 1)
                    val zEnd = (backZ + thickness - 1).coerceIn(backZ, gridSize - 1)
                    for (vz in backZ..zEnd) {
                        voxelMap[Triple(vx, vy, vz)] = VoxelBlock(vx, vy, vz, color)
                    }
                }
            }
        }

        return PixelToVoxelResult(
            gridSize = gridSize,
            voxels = voxelMap.values.toList(),
            peakDepth = peakDepth
        )
    }
}
