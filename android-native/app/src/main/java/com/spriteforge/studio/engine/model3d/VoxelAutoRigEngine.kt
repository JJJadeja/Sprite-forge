package com.spriteforge.studio.engine.model3d

import com.spriteforge.studio.domain.model.VoxelBlock
import com.spriteforge.studio.domain.model.VoxelKeyframe
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class VoxelLimbZone(val label: String, val previewColorArgb: Int) {
    HEAD("Head", 0xFFF472B6.toInt()),
    TORSO("Torso", 0xFF38BDF8.toInt()),
    ARM_LEFT("L-Arm", 0xFF34D399.toInt()),
    ARM_RIGHT("R-Arm", 0xFF10B981.toInt()),
    LEG_LEFT("L-Leg", 0xFFF59E0B.toInt()),
    LEG_RIGHT("R-Leg", 0xFFFB923C.toInt()),
    CAPE_BACK("Cape", 0xFFA78BFA.toInt())
}

enum class VoxelMotionPreset(val label: String, val summary: String) {
    WALK_CYCLE("Walk Cycle", "Alternating legs, counter arms, bounce & trailing cape"),
    RUN_DASH("Run Dash", "Forward lean, rapid stride & wind-swept cape"),
    SWORD_SLASH("Slash Attack", "Windup, right-arm cleave lunge & follow-through"),
    IDLE_BREATHE("Idle Breathe", "Subtle chest inhale, weapon bob & spring cape sway"),
    HIT_RECOIL("Hit Recoil", "Knockback tilt, raised arms & recovery"),
    SPIN_JUMP("Spin Jump", "Crouch squash, 180°/360° air tuck & landing")
}

data class LimbZoneSummary(
    val zones: Map<VoxelLimbZone, Int>,
    val classifiedVoxels: List<Pair<VoxelBlock, VoxelLimbZone>>
)

/**
 * Zero-Rig Voxel Auto-Limb & Physics Animator:
 * segments any unrigged voxel character into Head, Torso, Arms, Legs, and Cape/Accessory zones
 * via spatial morphology, then synthesizes multi-pose procedural animations with secondary spring lag.
 */
object VoxelAutoRigEngine {

    fun classifyLimbs(voxels: List<VoxelBlock>): LimbZoneSummary {
        if (voxels.isEmpty()) return LimbZoneSummary(emptyMap(), emptyList())

        val minX = voxels.minOf { it.x }
        val maxX = voxels.maxOf { it.x }
        val minY = voxels.minOf { it.y }
        val maxY = voxels.maxOf { it.y }
        val minZ = voxels.minOf { it.z }
        val maxZ = voxels.maxOf { it.z }

        val spanX = (maxX - minX + 1).coerceAtLeast(3)
        val spanY = (maxY - minY + 1).coerceAtLeast(4)
        val spanZ = (maxZ - minZ + 1).coerceAtLeast(1)

        val midX = (minX + maxX) * 0.5f
        val headCutY = minY + (spanY * 0.68f)
        val legCutY = minY + (spanY * 0.36f)
        val armThresholdX = max(1.5f, spanX * 0.24f)
        val backCapeZ = minZ + (spanZ * 0.25f)

        val counts = LinkedHashMap<VoxelLimbZone, Int>()
        val tagged = ArrayList<Pair<VoxelBlock, VoxelLimbZone>>(voxels.size)

        for (v in voxels) {
            val dx = v.x - midX
            val zone = when {
                v.y >= headCutY -> VoxelLimbZone.HEAD
                v.y < legCutY -> if (dx < 0f) VoxelLimbZone.LEG_LEFT else VoxelLimbZone.LEG_RIGHT
                spanZ >= 4 && v.z <= backCapeZ && abs(dx) <= armThresholdX * 1.15f && v.y < headCutY - 1 ->
                    VoxelLimbZone.CAPE_BACK
                dx <= -armThresholdX -> VoxelLimbZone.ARM_LEFT
                dx >= armThresholdX -> VoxelLimbZone.ARM_RIGHT
                else -> VoxelLimbZone.TORSO
            }
            counts[zone] = (counts[zone] ?: 0) + 1
            tagged += v to zone
        }

        return LimbZoneSummary(counts, tagged)
    }

    fun generateZonePreviewVoxels(voxels: List<VoxelBlock>): List<VoxelBlock> {
        val summary = classifyLimbs(voxels)
        return summary.classifiedVoxels.map { (block, zone) ->
            block.copy(colorArgb = zone.previewColorArgb)
        }
    }

    fun generateMotionRig(
        voxels: List<VoxelBlock>,
        gridSize: Int,
        preset: VoxelMotionPreset,
        intensity: Float = 1.0f
    ): List<VoxelKeyframe> {
        if (voxels.isEmpty()) return emptyList()
        val g = gridSize.coerceAtLeast(8)
        val scale = intensity.coerceIn(0.5f, 1.8f)
        val minY = voxels.minOf { it.y }
        val maxY = voxels.maxOf { it.y }
        val minX = voxels.minOf { it.x }
        val maxX = voxels.maxOf { it.x }
        val midX = (minX + maxX) * 0.5f
        val midZ = ((voxels.minOf { it.z } + voxels.maxOf { it.z }) * 0.5f)
        val summary = classifyLimbs(voxels)

        fun s(v: Int): Int = (v * scale).roundToInt()

        fun transformPose(
            bodyDx: Int = 0,
            bodyDy: Int = 0,
            bodyDz: Int = 0,
            headDy: Int = bodyDy,
            headDz: Int = bodyDz,
            armLDy: Int = bodyDy,
            armLDz: Int = bodyDz,
            armRDy: Int = bodyDy,
            armRDz: Int = bodyDz,
            armRDx: Int = 0,
            legLDy: Int = 0,
            legLDz: Int = 0,
            legRDy: Int = 0,
            legRDz: Int = 0,
            capeDz: Int = 0,
            capeDy: Int = 0,
            rotateQuarterTurns: Int = 0
        ): List<VoxelBlock> {
            val map = LinkedHashMap<Triple<Int, Int, Int>, VoxelBlock>(voxels.size)
            for ((b, zone) in summary.classifiedVoxels) {
                var nx = b.x
                var ny = b.y
                var nz = b.z
                when (zone) {
                    VoxelLimbZone.HEAD -> {
                        nx += bodyDx
                        ny += headDy
                        nz += headDz
                    }
                    VoxelLimbZone.TORSO -> {
                        nx += bodyDx
                        ny += bodyDy
                        nz += bodyDz
                    }
                    VoxelLimbZone.ARM_LEFT -> {
                        nx += bodyDx
                        ny += armLDy
                        nz += armLDz
                    }
                    VoxelLimbZone.ARM_RIGHT -> {
                        nx += bodyDx + armRDx
                        ny += armRDy
                        nz += armRDz
                    }
                    VoxelLimbZone.LEG_LEFT -> {
                        nx += bodyDx
                        ny += legLDy
                        nz += legLDz
                    }
                    VoxelLimbZone.LEG_RIGHT -> {
                        nx += bodyDx
                        ny += legRDy
                        nz += legRDz
                    }
                    VoxelLimbZone.CAPE_BACK -> {
                        val capeDistFactor = if (maxY > minY && b.y < (minY + maxY) / 2) 2 else 1
                        nx += bodyDx
                        ny += bodyDy + capeDy
                        nz += bodyDz + capeDz * capeDistFactor
                    }
                }

                if (rotateQuarterTurns != 0) {
                    val turns = ((rotateQuarterTurns % 4) + 4) % 4
                    repeat(turns) {
                        val relX = nx - midX
                        val relZ = nz - midZ
                        nx = (midX - relZ).roundToInt()
                        nz = (midZ + relX).roundToInt()
                    }
                }

                val cx = nx.coerceIn(0, g - 1)
                val cy = ny.coerceIn(0, g - 1)
                val cz = nz.coerceIn(0, g - 1)
                map[Triple(cx, cy, cz)] = b.copy(x = cx, y = cy, z = cz)
            }
            return map.values.toList()
        }

        return when (preset) {
            VoxelMotionPreset.WALK_CYCLE -> listOf(
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Walk_L",
                    135,
                    transformPose(
                        bodyDy = 0,
                        armLDz = -s(1),
                        armRDz = s(1),
                        legLDy = 1,
                        legLDz = s(2),
                        legRDz = -s(1),
                        capeDz = -1
                    )
                ),
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Walk_PassL",
                    115,
                    transformPose(
                        bodyDy = s(1),
                        headDy = s(1),
                        armLDy = s(1),
                        armRDy = s(1),
                        legLDz = s(1),
                        capeDy = 1,
                        capeDz = -1
                    )
                ),
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Walk_R",
                    135,
                    transformPose(
                        bodyDy = 0,
                        armLDz = s(1),
                        armRDz = -s(1),
                        legLDz = -s(1),
                        legRDy = 1,
                        legRDz = s(2),
                        capeDz = -1
                    )
                ),
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Walk_PassR",
                    115,
                    transformPose(
                        bodyDy = s(1),
                        headDy = s(1),
                        armLDy = s(1),
                        armRDy = s(1),
                        legRDz = s(1),
                        capeDy = 1,
                        capeDz = -1
                    )
                )
            )

            VoxelMotionPreset.RUN_DASH -> listOf(
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Run_1",
                    90,
                    transformPose(
                        headDz = 1,
                        bodyDz = 1,
                        armLDz = -s(2),
                        armRDz = s(2),
                        armRDy = 1,
                        legLDy = 1,
                        legLDz = s(2),
                        legRDz = -s(2),
                        capeDz = -2,
                        capeDy = 1
                    )
                ),
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Run_Air1",
                    85,
                    transformPose(
                        bodyDy = s(1),
                        headDy = s(1),
                        headDz = 1,
                        bodyDz = 1,
                        armLDz = -1,
                        armRDz = 1,
                        legLDy = 1,
                        legLDz = 1,
                        legRDy = 1,
                        legRDz = -1,
                        capeDz = -2,
                        capeDy = 2
                    )
                ),
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Run_2",
                    90,
                    transformPose(
                        headDz = 1,
                        bodyDz = 1,
                        armLDz = s(2),
                        armLDy = 1,
                        armRDz = -s(2),
                        legLDz = -s(2),
                        legRDy = 1,
                        legRDz = s(2),
                        capeDz = -2,
                        capeDy = 1
                    )
                ),
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Run_Air2",
                    85,
                    transformPose(
                        bodyDy = s(1),
                        headDy = s(1),
                        headDz = 1,
                        bodyDz = 1,
                        armLDz = 1,
                        armRDz = -1,
                        legLDy = 1,
                        legLDz = -1,
                        legRDy = 1,
                        legRDz = 1,
                        capeDz = -2,
                        capeDy = 2
                    )
                )
            )

            VoxelMotionPreset.SWORD_SLASH -> listOf(
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Slash_Windup",
                    130,
                    transformPose(
                        bodyDz = -1,
                        headDz = -1,
                        armLDz = 1,
                        armRDy = s(2),
                        armRDz = -s(2),
                        armRDx = s(1),
                        capeDz = 1
                    )
                ),
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Slash_Lunge",
                    85,
                    transformPose(
                        bodyDz = s(2),
                        headDz = s(2),
                        armLDz = -1,
                        armRDy = s(1),
                        armRDz = s(3),
                        armRDx = -1,
                        legLDz = -1,
                        legRDz = s(2),
                        capeDz = -2,
                        capeDy = 1
                    )
                ),
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Slash_Follow",
                    110,
                    transformPose(
                        bodyDz = s(1),
                        headDz = s(1),
                        armRDy = -1,
                        armRDz = s(2),
                        armRDx = -s(2),
                        legRDz = s(1),
                        capeDz = -1
                    )
                ),
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Slash_Recover",
                    130,
                    voxels.toList()
                )
            )

            VoxelMotionPreset.IDLE_BREATHE -> listOf(
                VoxelKeyframe(UUID.randomUUID().toString(), "Idle_1", 220, voxels.toList()),
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Idle_Inhale",
                    200,
                    transformPose(bodyDy = 1, headDy = 1, armLDy = 1, armRDy = 1, capeDz = -1)
                ),
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Idle_Hold",
                    200,
                    transformPose(bodyDy = 1, headDy = 1, armLDy = 1, armRDy = 1, armRDz = 1, capeDy = 1)
                ),
                VoxelKeyframe(UUID.randomUUID().toString(), "Idle_Exhale", 200, voxels.toList())
            )

            VoxelMotionPreset.HIT_RECOIL -> listOf(
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Hit_Flash",
                    90,
                    transformPose(
                        bodyDz = -s(2),
                        headDz = -s(2),
                        headDy = -1,
                        armLDy = s(2),
                        armLDz = -1,
                        armRDy = s(2),
                        armRDz = -1,
                        capeDz = s(1),
                        capeDy = 1
                    )
                ),
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Hit_Stagger",
                    120,
                    transformPose(
                        bodyDz = -1,
                        headDz = -1,
                        armLDy = 1,
                        armRDy = 1,
                        legLDz = -1,
                        capeDz = -1
                    )
                ),
                VoxelKeyframe(UUID.randomUUID().toString(), "Hit_Recover", 140, voxels.toList())
            )

            VoxelMotionPreset.SPIN_JUMP -> listOf(
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Jump_Crouch",
                    90,
                    transformPose(bodyDy = -1, headDy = -1, armLDy = -1, armRDy = -1, capeDy = -1)
                ),
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Jump_Spin1",
                    95,
                    transformPose(
                        bodyDy = s(2),
                        headDy = s(2),
                        armLDy = s(3),
                        armRDy = s(3),
                        legLDy = s(2),
                        legRDy = s(2),
                        rotateQuarterTurns = 1
                    )
                ),
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Jump_Spin2",
                    95,
                    transformPose(
                        bodyDy = s(2),
                        headDy = s(2),
                        armLDy = s(3),
                        armRDy = s(3),
                        legLDy = s(2),
                        legRDy = s(2),
                        rotateQuarterTurns = 2
                    )
                ),
                VoxelKeyframe(
                    UUID.randomUUID().toString(),
                    "Jump_Land",
                    110,
                    transformPose(bodyDy = -1, headDy = -1, capeDy = 1, capeDz = -1)
                )
            )
        }
    }
}
