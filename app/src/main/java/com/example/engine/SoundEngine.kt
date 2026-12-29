package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.model.WeaponId
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural sound synthesizer (zero external MP3 assets, low RAM for Redmi 9A).
 */
class SoundEngine {
    private val executor = Executors.newSingleThreadExecutor()
    private val sampleRate = 16000
    @Volatile
    var enabled: Boolean = true
    @Volatile
    var sfxVolume: Float = 0.85f
        set(value) { field = value.coerceIn(0f, 1f) }
    @Volatile
    var ambientVolume: Float = 0.60f
        set(value) { field = value.coerceIn(0f, 1f) }
    @Volatile
    var voiceAiVolume: Float = 0.90f
        set(value) { field = value.coerceIn(0f, 1f) }
    @Volatile
    var isIndoor: Boolean = false

    private fun effectiveSfxGain(base: Float): Float = if (!enabled) 0f else (base * sfxVolume).coerceIn(0f, 1f)
    private fun effectiveAmbientGain(base: Float): Float =
        if (!enabled) 0f else (base * ambientVolume * (if (isIndoor) 0.45f else 1.0f)).coerceIn(0f, 1f)

    fun playWeaponFire(weapon: WeaponId) {
        if (!enabled) return
        when (weapon) {
            WeaponId.RED9 -> playBurst(durationMs = 85, startFreq = 420f, endFreq = 120f, noiseMix = 0.55f, amp = 0.45f)
            WeaponId.MAGNUM -> playBurst(durationMs = 175, startFreq = 260f, endFreq = 65f, noiseMix = 0.72f, amp = 0.72f)
            WeaponId.SHOTGUN -> playBurst(durationMs = 210, startFreq = 190f, endFreq = 50f, noiseMix = 0.88f, amp = 0.78f)
            WeaponId.MACHINE_GUN -> playBurst(durationMs = 62, startFreq = 360f, endFreq = 110f, noiseMix = 0.65f, amp = 0.42f)
            WeaponId.SNIPER -> playBurst(durationMs = 260, startFreq = 520f, endFreq = 58f, noiseMix = 0.75f, amp = 0.80f)
            WeaponId.BAZOOKA -> playBurst(durationMs = 360, startFreq = 150f, endFreq = 38f, noiseMix = 0.90f, amp = 0.88f)
            WeaponId.SMG -> playBurst(durationMs = 46, startFreq = 540f, endFreq = 180f, noiseMix = 0.50f, amp = 0.36f)
            WeaponId.ASSAULT_RIFLE -> playBurst(durationMs = 78, startFreq = 440f, endFreq = 125f, noiseMix = 0.62f, amp = 0.48f)
            WeaponId.TACTICAL_SHOTGUN -> playBurst(durationMs = 170, startFreq = 230f, endFreq = 62f, noiseMix = 0.82f, amp = 0.72f)
            WeaponId.PLASMA_RIFLE -> playBurst(durationMs = 125, startFreq = 1180f, endFreq = 290f, noiseMix = 0.18f, amp = 0.54f)
            else -> when {
                weapon.explosiveRadius > 0f -> playBurst(durationMs = 310, startFreq = 165f, endFreq = 42f, noiseMix = 0.88f, amp = 0.84f)
                weapon.isEnergy -> playBurst(durationMs = 120, startFreq = 1100f, endFreq = 260f, noiseMix = 0.20f, amp = 0.52f)
                weapon.category == com.example.game.model.WeaponCategory.PISTOL -> playBurst(durationMs = 88, startFreq = 400f, endFreq = 110f, noiseMix = 0.58f, amp = 0.48f)
                weapon.category == com.example.game.model.WeaponCategory.SMG -> playBurst(durationMs = 48, startFreq = 530f, endFreq = 175f, noiseMix = 0.52f, amp = 0.36f)
                weapon.category == com.example.game.model.WeaponCategory.ASSAULT_RIFLE -> playBurst(durationMs = 80, startFreq = 430f, endFreq = 120f, noiseMix = 0.64f, amp = 0.48f)
                weapon.category == com.example.game.model.WeaponCategory.SHOTGUN -> playBurst(durationMs = 195, startFreq = 200f, endFreq = 55f, noiseMix = 0.86f, amp = 0.76f)
                weapon.category == com.example.game.model.WeaponCategory.SNIPER -> playBurst(durationMs = 240, startFreq = 500f, endFreq = 60f, noiseMix = 0.74f, amp = 0.78f)
                weapon.category == com.example.game.model.WeaponCategory.HEAVY -> playBurst(durationMs = 68, startFreq = 320f, endFreq = 95f, noiseMix = 0.72f, amp = 0.52f)
                else -> playBurst(durationMs = 95, startFreq = 620f, endFreq = 180f, noiseMix = 0.35f, amp = 0.42f)
            }
        }
    }

    fun playReload() {
        if (!enabled) return
        playBurst(durationMs = 90, startFreq = 720f, endFreq = 980f, noiseMix = 0.15f, amp = 0.30f)
    }

    fun playExplosion() {
        if (!enabled) return
        playBurst(durationMs = 420, startFreq = 110f, endFreq = 28f, noiseMix = 0.95f, amp = 0.92f)
    }

    fun playHit() {
        if (!enabled) return
        playBurst(durationMs = 50, startFreq = 900f, endFreq = 320f, noiseMix = 0.25f, amp = 0.28f)
    }

    fun playPickup() {
        if (!enabled) return
        playChime(587f, 880f, 120)
    }

    fun playHeal() {
        if (!enabled) return
        playChime(440f, 784f, 210)
    }

    fun playBossRoar() {
        if (!enabled) return
        playBurst(durationMs = 480, startFreq = 135f, endFreq = 45f, noiseMix = 0.60f, amp = 0.85f)
    }

    fun playZombieGroan(pitchScale: Float = 1.0f) {
        if (!enabled) return
        val start = (145f * pitchScale).coerceIn(55f, 320f)
        val end = (82f * pitchScale).coerceIn(38f, 190f)
        playBurst(durationMs = 260, startFreq = start, endFreq = end, noiseMix = 0.52f, amp = 0.34f)
    }

    fun playHeadshot() {
        if (!enabled) return
        playChime(1480f, 2093f, 95)
    }

    fun playEmptyClick() {
        if (!enabled) return
        playBurst(durationMs = 32, startFreq = 1350f, endFreq = 620f, noiseMix = 0.25f, amp = 0.24f)
    }

    fun playWeaponSwap() {
        if (!enabled) return
        playBurst(durationMs = 68, startFreq = 520f, endFreq = 860f, noiseMix = 0.30f, amp = 0.26f)
    }

    fun playVictory() {
        if (!enabled) return
        playChime(523f, 1046f, 280)
    }

    fun playHazardPulse() {
        if (!enabled) return
        playBurst(durationMs = 240, startFreq = 220f, endFreq = 95f, noiseMix = 0.76f, amp = 0.44f)
    }

    fun playFootstep(surface: String = "ASPHALT", isSprinting: Boolean = false) {
        val gain = effectiveSfxGain(if (isSprinting) 0.16f else 0.10f)
        if (gain <= 0.005f) return
        val baseFreq = when (surface.uppercase()) {
            "WOOD" -> 150f
            "METAL" -> 260f
            "GRASS", "FOREST" -> 76f
            "WATER" -> 210f
            else -> 98f
        }
        playBurstRaw(durationMs = 55, startFreq = baseFreq + Random.nextFloat() * 14f, endFreq = baseFreq * 0.55f, noiseMix = 0.70f, amp = gain)
    }

    fun playDoorToggle() {
        val gain = effectiveSfxGain(0.24f)
        if (gain <= 0.005f) return
        playBurstRaw(durationMs = 135, startFreq = 185f, endFreq = 110f, noiseMix = 0.45f, amp = gain)
    }

    fun playEnginePulse(speedRatio: Float = 0.5f) {
        val gain = effectiveSfxGain(0.18f + speedRatio.coerceIn(0f, 1f) * 0.10f)
        if (gain <= 0.005f) return
        val f = 58f + speedRatio.coerceIn(0f, 1f) * 95f
        playBurstRaw(durationMs = 95, startFreq = f, endFreq = f * 0.92f, noiseMix = 0.38f, amp = gain)
    }

    fun playRainPulse() {
        val gain = effectiveAmbientGain(0.14f)
        if (gain <= 0.005f) return
        playBurstRaw(durationMs = 160, startFreq = 1400f, endFreq = 900f, noiseMix = 0.96f, amp = gain)
    }

    fun playThunder() {
        val gain = effectiveAmbientGain(0.46f)
        if (gain <= 0.005f) return
        playBurstRaw(durationMs = 520, startFreq = 72f, endFreq = 26f, noiseMix = 0.88f, amp = gain)
    }

    private fun playChime(f1: Float, f2: Float, durationMs: Int) {
        val gain = effectiveSfxGain(0.35f)
        if (gain <= 0.005f) return
        executor.execute {
            try {
                val count = (sampleRate * durationMs) / 1000
                val samples = ShortArray(count)
                for (i in 0 until count) {
                    val t = i.toFloat() / count
                    val freq = if (t < 0.5f) f1 else f2
                    val env = (1f - t) * gain
                    val s = sin(2.0 * PI * freq * i / sampleRate).toFloat() * env
                    samples[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
                }
                writePcm(samples)
            } catch (_: Exception) {
            }
        }
    }

    private fun playBurst(durationMs: Int, startFreq: Float, endFreq: Float, noiseMix: Float, amp: Float) {
        val scaled = effectiveSfxGain(amp)
        if (scaled <= 0.005f) return
        playBurstRaw(durationMs, startFreq, endFreq, noiseMix, scaled)
    }

    private fun playBurstRaw(durationMs: Int, startFreq: Float, endFreq: Float, noiseMix: Float, amp: Float) {
        executor.execute {
            try {
                val count = (sampleRate * durationMs) / 1000
                val samples = ShortArray(count)
                var phase = 0.0
                for (i in 0 until count) {
                    val progress = i.toFloat() / count
                    val freq = startFreq + (endFreq - startFreq) * progress
                    phase += 2.0 * PI * freq / sampleRate
                    val env = exp(-progress * 5.2f) * amp
                    val tone = sin(phase).toFloat()
                    val noise = Random.nextFloat() * 2f - 1f
                    val mixed = (tone * (1f - noiseMix) + noise * noiseMix) * env
                    samples[i] = (mixed * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
                }
                writePcm(samples)
            } catch (_: Exception) {
            }
        }
    }

    private fun writePcm(samples: ShortArray) {
        val byteSize = samples.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(byteSize)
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
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(samples, 0, samples.size)
        track.play()
        Thread.sleep((samples.size * 1000L / sampleRate) + 30L)
        track.stop()
        track.release()
    }

    fun release() {
        executor.shutdownNow()
    }
}
