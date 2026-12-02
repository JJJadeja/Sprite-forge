package com.spriteforge.studio.engine.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

@Serializable
enum class ChiptuneSfxPreset(val label: String) {
    NONE("Silent"),
    SWORD_SLASH("Slash"),
    HIT_IMPACT("Hit!"),
    JUMP("Jump"),
    FOOTSTEP("Step"),
    COIN_PICKUP("Coin"),
    LASER_ZAP("Laser"),
    EXPLOSION("Boom"),
    POWER_UP("PowerUp")
}

/**
 * Pure offline 8-bit chiptune PCM synthesizer powered by Android AudioTrack.
 * Generates zero-asset retro waveforms (square, triangle, saw, LFSR noise) with frequency sweeps.
 */
object ChiptuneSfxEngine {
    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile
    private var lastTriggerMs = 0L

    fun play(preset: ChiptuneSfxPreset) {
        if (preset == ChiptuneSfxPreset.NONE) return
        val now = System.currentTimeMillis()
        if (now - lastTriggerMs < 35L) return
        lastTriggerMs = now

        scope.launch {
            runCatching {
                val pcm = synthesizePcm(preset)
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(pcm.size * 2)

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, pcm.size * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                val playMs = ((pcm.size * 1000L) / SAMPLE_RATE) + 40L
                Thread.sleep(playMs)
                track.stop()
                track.release()
            }
        }
    }

    private fun synthesizePcm(preset: ChiptuneSfxPreset): ShortArray {
        val durationSec = when (preset) {
            ChiptuneSfxPreset.NONE -> 0.01f
            ChiptuneSfxPreset.FOOTSTEP -> 0.06f
            ChiptuneSfxPreset.HIT_IMPACT -> 0.12f
            ChiptuneSfxPreset.SWORD_SLASH -> 0.14f
            ChiptuneSfxPreset.JUMP -> 0.18f
            ChiptuneSfxPreset.COIN_PICKUP -> 0.22f
            ChiptuneSfxPreset.LASER_ZAP -> 0.19f
            ChiptuneSfxPreset.EXPLOSION -> 0.34f
            ChiptuneSfxPreset.POWER_UP -> 0.36f
        }
        val count = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(128)
        val out = ShortArray(count)
        var phase = 0.0
        var lfsr = 0x7ACE1

        for (i in 0 until count) {
            val t = i.toFloat() / count
            val dt = 1.0 / SAMPLE_RATE

            val (freq, env, wave) = when (preset) {
                ChiptuneSfxPreset.NONE -> Triple(0.0, 0.0, 0)
                ChiptuneSfxPreset.SWORD_SLASH -> {
                    val f = 780.0 - 590.0 * t
                    val e = exp(-6.0 * t)
                    Triple(f, e, if ((i and 3) == 0) 3 else 0)
                }
                ChiptuneSfxPreset.HIT_IMPACT -> {
                    val f = 210.0 * exp(-5.0 * t) + 55.0
                    val e = exp(-8.5 * t)
                    Triple(f, e, 3)
                }
                ChiptuneSfxPreset.JUMP -> {
                    val f = 240.0 + 480.0 * t
                    val e = (1.0 - t) * 0.85
                    Triple(f, e, 0)
                }
                ChiptuneSfxPreset.FOOTSTEP -> {
                    val f = 140.0 - 65.0 * t
                    val e = exp(-14.0 * t) * 0.7
                    Triple(f, e, 1)
                }
                ChiptuneSfxPreset.COIN_PICKUP -> {
                    val f = if (t < 0.32f) 987.77 else 1318.51
                    val e = exp(-3.5 * t)
                    Triple(f, e, 0)
                }
                ChiptuneSfxPreset.LASER_ZAP -> {
                    val f = 1220.0 * exp(-3.8 * t) + 140.0
                    val e = (1.0 - t) * 0.85
                    Triple(f, e, 2)
                }
                ChiptuneSfxPreset.EXPLOSION -> {
                    val f = 110.0 * exp(-3.0 * t) + 28.0
                    val e = exp(-3.6 * t)
                    Triple(f, e, 3)
                }
                ChiptuneSfxPreset.POWER_UP -> {
                    val f = when {
                        t < 0.25f -> 440.0
                        t < 0.50f -> 554.37
                        t < 0.75f -> 659.25
                        else -> 880.0
                    }
                    val e = 0.85 * (1.0 - t * 0.4)
                    Triple(f, e, 0)
                }
            }

            phase = (phase + freq * dt) % 1.0
            val raw = when (wave) {
                0 -> if (phase < 0.5) 1.0 else -1.0 // Square
                1 -> 1.0 - 4.0 * kotlin.math.abs(phase - 0.5) // Triangle
                2 -> 2.0 * phase - 1.0 // Saw
                else -> {
                    if ((i % 4) == 0) {
                        val bit = ((lfsr shr 0) xor (lfsr shr 2) xor (lfsr shr 3) xor (lfsr shr 5)) and 1
                        lfsr = (lfsr ushr 1) or (bit shl 15)
                    }
                    val noise = if ((lfsr and 1) == 0) 1.0 else -1.0
                    0.75 * noise + 0.25 * sin(2.0 * PI * phase)
                }
            }

            val sample = (raw * env * 13000.0).toInt().coerceIn(-32000, 32000)
            out[i] = sample.toShort()
        }
        return out
    }
}
