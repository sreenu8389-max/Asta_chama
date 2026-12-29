package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.ui.components.CaptureWeaponType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEffectsEngine {

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var winnerJob: Job? = null

    @Volatile
    var isSoundEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                stopWinnerMusic()
            }
        }

    fun playRollShake() {
        if (!isSoundEnabled) return
        scope.launch {
            val pcm = synthesizeRattle(durationMs = 150)
            playPcm(pcm)
        }
    }

    fun playNormalRoll(score: Int) {
        if (!isSoundEnabled) return
        scope.launch {
            val baseFreq = when (score) {
                1 -> 392.0
                2 -> 440.0
                else -> 493.88
            }
            val pcm = mixNotes(
                listOf(
                    ToneNote(baseFreq, 0, 140, 0.35),
                    ToneNote(baseFreq * 1.25, 45, 160, 0.25)
                ),
                totalMs = 230
            )
            playPcm(pcm)
        }
    }

    fun playSpecialScore(score: Int) {
        if (!isSoundEnabled) return
        scope.launch {
            val notes = if (score == 8) {
                listOf(
                    ToneNote(523.25, 0, 180, 0.40),   // C5
                    ToneNote(659.25, 70, 200, 0.42),  // E5
                    ToneNote(783.99, 140, 240, 0.45), // G5
                    ToneNote(1046.50, 210, 420, 0.50),// C6
                    ToneNote(523.25 * 0.5, 0, 480, 0.25)
                )
            } else {
                listOf(
                    ToneNote(440.0, 0, 160, 0.38),   // A4
                    ToneNote(554.37, 70, 190, 0.40), // C#5
                    ToneNote(659.25, 140, 320, 0.44),// E5
                    ToneNote(880.0, 200, 340, 0.35)  // A5
                )
            }
            playPcm(mixNotes(notes, totalMs = 660))
        }
    }

    fun playMoveStep() {
        if (!isSoundEnabled) return
        scope.launch {
            val pcm = synthesizeWoodTap()
            playPcm(pcm)
        }
    }

    fun playTurnSwitch() {
        if (!isSoundEnabled) return
        scope.launch {
            val pcm = mixNotes(
                listOf(
                    ToneNote(329.63, 0, 110, 0.28),  // E4
                    ToneNote(440.00, 75, 150, 0.30)  // A4
                ),
                totalMs = 240
            )
            playPcm(pcm)
        }
    }

    fun playCapture() {
        if (!isSoundEnabled) return
        scope.launch {
            val pcm = synthesizeCaptureImpact()
            playPcm(pcm)
        }
    }

    /**
     * Movie-grade layered weapon capture SFX synchronized to the zoom-in -> strike -> zoom-out timeline.
     */
    fun playWeaponCapture(weapon: CaptureWeaponType) {
        if (!isSoundEnabled) return
        scope.launch {
            val pcm = synthesizeWeaponStrike(weapon)
            playPcm(pcm)
        }
    }

    fun playGoalReached() {
        if (!isSoundEnabled) return
        scope.launch {
            val pcm = mixNotes(
                listOf(
                    ToneNote(523.25, 0, 220, 0.36),   // C5
                    ToneNote(659.25, 80, 240, 0.38),  // E5
                    ToneNote(783.99, 160, 280, 0.40), // G5
                    ToneNote(987.77, 240, 340, 0.36), // B5
                    ToneNote(1046.50, 320, 520, 0.46) // C6
                ),
                totalMs = 880
            )
            playPcm(pcm)
        }
    }

    fun playEmojiPop() {
        if (!isSoundEnabled) return
        scope.launch {
            val pcm = mixNotes(
                listOf(
                    ToneNote(680.0, 0, 55, 0.22),
                    ToneNote(960.0, 35, 85, 0.26)
                ),
                totalMs = 130
            )
            playPcm(pcm)
        }
    }

    fun playWinnerMusic() {
        if (!isSoundEnabled) return
        winnerJob?.cancel()
        winnerJob = scope.launch {
            val melody = listOf(
                // Bar 1: Celebratory Brass/Chime Fanfare
                ToneNote(523.25, 0, 180, 0.40),     // C5
                ToneNote(523.25, 190, 130, 0.36),   // C5
                ToneNote(659.25, 330, 210, 0.42),   // E5
                ToneNote(783.99, 550, 320, 0.46),   // G5
                ToneNote(261.63, 0, 820, 0.24),     // C4 bass

                // Bar 2: Rising Triumph
                ToneNote(659.25, 900, 170, 0.38),   // E5
                ToneNote(783.99, 1080, 170, 0.40),  // G5
                ToneNote(880.00, 1260, 230, 0.44),  // A5
                ToneNote(1046.50, 1500, 420, 0.48), // C6
                ToneNote(349.23, 900, 950, 0.22),   // F4 bass

                // Bar 3: Final Royal Resolve
                ToneNote(987.77, 1960, 160, 0.38),  // B5
                ToneNote(880.00, 2130, 160, 0.38),  // A5
                ToneNote(783.99, 2300, 210, 0.42),  // G5
                ToneNote(1046.50, 2530, 850, 0.50), // C6 Finale
                ToneNote(659.25, 2530, 850, 0.30),  // E5 Harmony
                ToneNote(523.25, 2530, 850, 0.32),  // C5 Harmony
                ToneNote(261.63, 2530, 880, 0.28)   // C4 Bass
            )
            val pcm = mixNotes(melody, totalMs = 3450)
            if (isActive && isSoundEnabled) {
                playPcm(pcm)
            }
        }
    }

    fun stopWinnerMusic() {
        winnerJob?.cancel()
        winnerJob = null
    }

    fun release() {
        stopWinnerMusic()
        scope.cancel()
    }

    private data class ToneNote(
        val freqHz: Double,
        val startMs: Int,
        val durationMs: Int,
        val gain: Double
    )

    private fun mixNotes(notes: List<ToneNote>, totalMs: Int): ShortArray {
        val sampleCount = (SAMPLE_RATE * totalMs) / 1000
        val mix = DoubleArray(sampleCount)
        for (note in notes) {
            val startIdx = (SAMPLE_RATE * note.startMs) / 1000
            val durSamples = (SAMPLE_RATE * note.durationMs) / 1000
            val attackSamples = (SAMPLE_RATE * 10) / 1000
            for (i in 0 until durSamples) {
                val outIdx = startIdx + i
                if (outIdx >= sampleCount) break
                val t = i.toDouble() / SAMPLE_RATE
                val env = if (i < attackSamples) {
                    i.toDouble() / attackSamples.coerceAtLeast(1)
                } else {
                    exp(-5.2 * (i - attackSamples).toDouble() / durSamples.coerceAtLeast(1))
                }
                val fundamental = sin(2.0 * PI * note.freqHz * t)
                val harmonic2 = 0.28 * sin(2.0 * PI * note.freqHz * 2.0 * t)
                val harmonic3 = 0.10 * sin(2.0 * PI * note.freqHz * 3.0 * t)
                mix[outIdx] += note.gain * env * (fundamental + harmonic2 + harmonic3)
            }
        }
        return normalizeToShorts(mix)
    }

    private fun synthesizeWoodTap(): ShortArray {
        val sampleCount = (SAMPLE_RATE * 95) / 1000
        val buf = DoubleArray(sampleCount)
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-42.0 * t)
            val thump = sin(2.0 * PI * 210.0 * t) * 0.55
            val click = sin(2.0 * PI * 680.0 * t) * 0.35 * exp(-75.0 * t)
            buf[i] = env * (thump + click)
        }
        return normalizeToShorts(buf)
    }

    private fun synthesizeRattle(durationMs: Int): ShortArray {
        val sampleCount = (SAMPLE_RATE * durationMs) / 1000
        val buf = DoubleArray(sampleCount)
        val clicks = listOf(5, 34, 68, 104, 130)
        for (cMs in clicks) {
            val start = (SAMPLE_RATE * cMs) / 1000
            val len = (SAMPLE_RATE * 22) / 1000
            val f = 520.0 + (cMs % 4) * 110.0
            for (i in 0 until len) {
                val idx = start + i
                if (idx >= sampleCount) break
                val t = i.toDouble() / SAMPLE_RATE
                buf[idx] += 0.32 * exp(-140.0 * t) * sin(2.0 * PI * f * t)
            }
        }
        return normalizeToShorts(buf)
    }

    private fun synthesizeCaptureImpact(): ShortArray {
        val sampleCount = (SAMPLE_RATE * 440) / 1000
        val buf = DoubleArray(sampleCount)
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / SAMPLE_RATE
            val sweepFreq = 320.0 * exp(-4.8 * t) + 75.0
            val bassDrop = 0.65 * exp(-7.0 * t) * sin(2.0 * PI * sweepFreq * t)
            val gongClash = 0.35 * exp(-10.0 * t) * (
                sin(2.0 * PI * 415.0 * t) + 0.6 * sin(2.0 * PI * 622.0 * t)
            )
            buf[i] = bassDrop + gongClash
        }
        return normalizeToShorts(buf)
    }

    private fun synthesizeWeaponStrike(weapon: CaptureWeaponType): ShortArray {
        val totalMs = 1320
        val impactSec = 0.54
        val sampleCount = (SAMPLE_RATE * totalMs) / 1000
        val buf = DoubleArray(sampleCount)
        val rng = java.util.Random(weapon.ordinal.toLong() * 31L + 7L)

        for (i in 0 until sampleCount) {
            val t = i.toDouble() / SAMPLE_RATE
            val noise = rng.nextDouble() * 2.0 - 1.0
            var s = 0.0

            // 1. Zoom-in whoosh rising toward impact
            if (t < impactSec) {
                val p = t / impactSec
                val env = sin(p * PI) * 0.28
                val sweep = 180.0 + p * 680.0
                s += env * (0.65 * noise + 0.35 * sin(2.0 * PI * sweep * t))
            }

            // 2. Weapon-specific flight/charge & signature impact
            val post = t - impactSec
            when (weapon) {
                CaptureWeaponType.STORM_HAMMER -> {
                    if (t < impactSec) s += 0.16 * sin(2.0 * PI * (120.0 + 180.0 * t) * t)
                    if (post >= 0.0) {
                        val drop = 190.0 * exp(-5.2 * post) + 46.0
                        s += 0.80 * exp(-4.8 * post) * sin(2.0 * PI * drop * post)
                        s += 0.32 * exp(-6.5 * post) * noise // thunder crack
                        s += 0.26 * exp(-9.0 * post) * sin(2.0 * PI * 760.0 * post) // anvil ring
                    }
                }
                CaptureWeaponType.THUNDER_AXE -> {
                    if (t < impactSec) s += 0.18 * (0.5 + 0.5 * sin(2.0 * PI * 7.5 * t)) * noise
                    if (post >= 0.0) {
                        val drop = 240.0 * exp(-6.0 * post) + 52.0
                        s += 0.72 * exp(-5.8 * post) * sin(2.0 * PI * drop * post)
                        s += 0.38 * exp(-11.0 * post) * noise
                    }
                }
                CaptureWeaponType.GOLDEN_TRIDENT -> {
                    if (t < impactSec) s += 0.15 * sin(2.0 * PI * (392.0 + 380.0 * t) * t)
                    if (post >= 0.0) {
                        s += 0.58 * exp(-4.2 * post) * sin(2.0 * PI * (210.0 * exp(-4.0 * post) + 60.0) * post)
                        s += 0.34 * exp(-5.0 * post) * (sin(2.0 * PI * 1046.5 * post) + 0.5 * sin(2.0 * PI * 1568.0 * post))
                    }
                }
                CaptureWeaponType.SHADOW_DAGGER -> {
                    if (t < impactSec) {
                        val zip = sin(2.0 * PI * (1200.0 + 2200.0 * (t / impactSec)) * t)
                        s += 0.16 * zip * (0.4 + 0.6 * (t / impactSec))
                    }
                    if (post >= 0.0) {
                        s += 0.42 * exp(-13.0 * post) * sin(2.0 * PI * 1640.0 * post)
                        s += 0.62 * exp(-6.5 * post) * sin(2.0 * PI * (170.0 * exp(-5.0 * post) + 48.0) * post)
                    }
                }
                CaptureWeaponType.PLASMA_ARROW -> {
                    if (t in 0.12..impactSec) {
                        val pt = t - 0.12
                        s += 0.24 * exp(-3.5 * pt) * sin(2.0 * PI * (1350.0 * exp(-2.2 * pt)) * pt)
                    }
                    if (post >= 0.0) {
                        s += 0.65 * exp(-5.6 * post) * sin(2.0 * PI * (260.0 * exp(-6.0 * post) + 54.0) * post)
                        s += 0.28 * exp(-8.5 * post) * sin(2.0 * PI * 880.0 * post)
                    }
                }
                CaptureWeaponType.COSMIC_BEAM -> {
                    if (t < impactSec) {
                        val charge = 180.0 + (t / impactSec) * 1120.0
                        s += 0.24 * (t / impactSec) * (sin(2.0 * PI * charge * t) + 0.4 * sin(2.0 * PI * charge * 1.5 * t))
                    }
                    if (post >= 0.0) {
                        s += 0.82 * exp(-4.0 * post) * sin(2.0 * PI * (150.0 * exp(-4.0 * post) + 38.0) * post)
                        s += 0.36 * exp(-5.2 * post) * noise
                    }
                }
            }

            // 3. Sub-bass movie boom + subtle zoom-out settle tail
            if (post >= 0.0) {
                s += 0.42 * exp(-3.8 * post) * sin(2.0 * PI * (82.0 * exp(-3.0 * post) + 30.0) * post)
            }
            if (t > 0.85) {
                val z = (t - 0.85) / (totalMs / 1000.0 - 0.85)
                s += 0.12 * sin(z.coerceIn(0.0, 1.0) * PI) * noise
            }

            buf[i] = s
        }
        return normalizeToShorts(buf)
    }

    private fun normalizeToShorts(samples: DoubleArray): ShortArray {
        var peak = 1.0
        for (v in samples) {
            val absV = kotlin.math.abs(v)
            if (absV > peak) peak = absV
        }
        val scale = (30000.0 / peak).coerceAtMost(30000.0)
        return ShortArray(samples.size) { i ->
            (samples[i] * scale).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun playPcm(pcm: ShortArray) {
        if (pcm.isEmpty()) return
        try {
            val byteSize = pcm.size * 2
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
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            val sleepMs = (pcm.size * 1000L) / SAMPLE_RATE + 80L
            Thread.sleep(sleepMs)
            track.stop()
            track.release()
        } catch (_: Throwable) {
            // Safe no-op on headless JVM test environments or unavailable audio hardware
        }
    }

    companion object {
        private const val SAMPLE_RATE = 22050
    }
}
