package com.spriteforge.studio.engine.vision

import android.app.ActivityManager
import android.content.Context
import android.os.Build

data class DeviceVisionCapability(
    val totalRamMb: Long,
    val availRamMb: Long,
    val is64Bit: Boolean,
    val sdkInt: Int,
    val maxSafeLocalModelMb: Int,
    val tierBadge: String,
    val recommendationHint: String
) {
    fun canSafelyRunModelMb(sizeMb: Double): Boolean {
        return sizeMb <= maxSafeLocalModelMb.toDouble()
    }
}

/**
 * Inspects device RAM, ABI architecture (64-bit vs 32-bit), and OS level so
 * heavy user-supplied local models run cleanly on high-RAM 64-bit phones while
 * low-RAM Android 7 devices stay protected from out-of-memory crashes.
 */
object DeviceCapabilityGuard {

    fun inspect(context: Context): DeviceVisionCapability {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1024L)
        val availMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(256L)
        val is64Bit = Build.SUPPORTED_ABIS.any { it.contains("64") }
        val sdkInt = Build.VERSION.SDK_INT

        val maxSafeMb = when {
            !is64Bit || totalMb < 3500L -> 90
            totalMb < 6000L -> 220
            else -> 650
        }

        val tierBadge = when {
            is64Bit && totalMb >= 6500L -> "64-Bit High RAM (${totalMb / 1024} GB)"
            is64Bit -> "64-Bit Standard (${totalMb / 1024} GB)"
            else -> "32-Bit Compat (${totalMb / 1024} GB)"
        }

        val hint = when {
            !is64Bit || totalMb < 3500L ->
                "Compact local models (under ${maxSafeMb} MB) recommended on this device; large packs auto-fall back to Standard Offline."
            totalMb < 6000L ->
                "Supports custom cutout & depth models up to ${maxSafeMb} MB smoothly."
            else ->
                "Full local headroom: handles quantized .onnx and .tflite cutout & depth models smoothly."
        }

        return DeviceVisionCapability(
            totalRamMb = totalMb,
            availRamMb = availMb,
            is64Bit = is64Bit,
            sdkInt = sdkInt,
            maxSafeLocalModelMb = maxSafeMb,
            tierBadge = tierBadge,
            recommendationHint = hint
        )
    }
}
