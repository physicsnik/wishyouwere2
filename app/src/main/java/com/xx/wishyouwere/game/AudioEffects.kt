package com.xx.wishyouwere.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural vintage sound synthesizer using 16-bit mono PCM AudioTrack buffers.
 * Produces tactile rubber-stamp thuds, paper card flips, and warm brass/bell celebration chimes
 * with zero external audio asset overhead.
 */
object AudioEffects {
    private const val SAMPLE_RATE = 22_050
    var isSoundEnabled: Boolean = true

    private val audioExecutor = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        ArrayBlockingQueue(1),
        { runnable -> Thread(runnable, "wyw-audio-synth").apply { isDaemon = true } },
        ThreadPoolExecutor.DiscardOldestPolicy(),
    )

    private val pinDropPcm: ShortArray by lazy { synthesizePinDropPcm() }
    private val cardFlipPcm: ShortArray by lazy { synthesizeCardFlipPcm() }
    private val postmarkStampPcm: ShortArray by lazy { synthesizePostmarkStampPcm() }
    private val hintRevealPcm: ShortArray by lazy { synthesizeHintRevealPcm() }
    private val fuelWarningPcm: ShortArray by lazy { synthesizeFuelWarningPcm() }
    private val achievementPcm: ShortArray by lazy { synthesizeAchievementPcm() }
    private val hotStreakPcm: ShortArray by lazy { synthesizeHotStreakPcm() }
    private val checkpointRefuelPcm: ShortArray by lazy { synthesizeCheckpointRefuelPcm() }
    private val perfectPinFanfarePcm: ShortArray by lazy { synthesizePerfectPinFanfarePcm() }
    private val survivalVictoryFanfarePcm: ShortArray by lazy { synthesizeSurvivalVictoryFanfarePcm() }

    fun playPinDropSfx() = playAsync(pinDropPcm)

    fun playCardFlipSfx() = playAsync(cardFlipPcm)

    fun playPostmarkStampSfx() = playAsync(postmarkStampPcm)

    fun playAchievementSfx() = playAsync(achievementPcm)

    fun playHintRevealSfx() = playAsync(hintRevealPcm)

    fun playFuelWarningSfx() = playAsync(fuelWarningPcm)

    fun playHotStreakSfx() = playAsync(hotStreakPcm)

    fun playCheckpointRefuelSfx() = playAsync(checkpointRefuelPcm)

    fun playPerfectPinFanfareSfx() = playAsync(perfectPinFanfarePcm)

    fun playSurvivalVictoryFanfareSfx() = playAsync(survivalVictoryFanfarePcm)

    private fun playAsync(samples: ShortArray) {
        if (!isSoundEnabled || samples.isEmpty()) return
        runCatching {
            audioExecutor.execute {
                playPcmBlocking(samples)
            }
        }
    }

    private fun playPcmBlocking(samples: ShortArray) {
        runCatching {
            val minBufBytes = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(1024)
            val rawBytes = samples.size * 2
            val paddedSamples = if (rawBytes < minBufBytes) {
                samples.copyOf((minBufBytes + 1) / 2)
            } else {
                samples
            }
            val bufferBytes = max(paddedSamples.size * 2, minBufBytes)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(bufferBytes)
                .build()
            try {
                if (track.state != AudioTrack.STATE_INITIALIZED) return@runCatching
                val written = track.write(paddedSamples, 0, paddedSamples.size)
                if (written <= 0) return@runCatching
                track.play()
                val durationMs = ((samples.size * 1000L) / SAMPLE_RATE) + 35L
                Thread.sleep(durationMs)
            } finally {
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    runCatching { track.stop() }
                }
                runCatching { track.release() }
            }
        }
    }

    // --- Pure Procedural Vintage Waveform Synthesizers ---

    internal fun synthesizePinDropPcm(): ShortArray {
        val count = (SAMPLE_RATE * 0.048).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = 640.0 - (340.0 * (i.toDouble() / count))
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = exp(-t * 72.0) * (1.0 - exp(-t * 900.0))
            val sample = (sin(phase) + 0.35 * sin(phase * 2.0)) * env * 0.45
            out[i] = floatToPcm16(sample)
        }
        return out
    }

    internal fun synthesizeCardFlipPcm(): ShortArray {
        val count = (SAMPLE_RATE * 0.075).toInt()
        val out = ShortArray(count)
        val rng = Random(4207)
        var lp = 0.0
        for (i in 0 until count) {
            val frac = i.toDouble() / count
            val noise = rng.nextDouble(-1.0, 1.0)
            // Soft one-pole lowpass filter for warm paper flutter
            lp += 0.28 * (noise - lp)
            val env = sin(PI * frac) * exp(-frac * 1.4)
            out[i] = floatToPcm16(lp * env * 0.42)
        }
        return out
    }

    internal fun synthesizePostmarkStampPcm(): ShortArray {
        val count = (SAMPLE_RATE * 0.105).toInt()
        val out = ShortArray(count)
        val rng = Random(1904)
        var phase = 0.0
        var lpNoise = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = 185.0 * exp(-t * 14.0) + 58.0
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val thudEnv = exp(-t * 36.0) * (1.0 - exp(-t * 1200.0))
            val thud = sin(phase) * thudEnv * 0.72

            val clickEnv = exp(-t * 190.0)
            lpNoise += 0.45 * (rng.nextDouble(-1.0, 1.0) - lpNoise)
            val inkClick = lpNoise * clickEnv * 0.32

            out[i] = floatToPcm16(thud + inkClick)
        }
        return out
    }

    internal fun synthesizeHintRevealPcm(): ShortArray =
        synthesizeNotes(
            notes = listOf(
                SynthNote(freqHz = 659.25, startSec = 0.0, durationSec = 0.085, gain = 0.34), // E5
                SynthNote(freqHz = 987.77, startSec = 0.055, durationSec = 0.11, gain = 0.32), // B5
            ),
            totalSec = 0.17,
        )

    internal fun synthesizeFuelWarningPcm(): ShortArray =
        synthesizeNotes(
            notes = listOf(
                SynthNote(freqHz = 246.94, startSec = 0.0, durationSec = 0.075, gain = 0.36), // B3
                SynthNote(freqHz = 220.00, startSec = 0.095, durationSec = 0.09, gain = 0.36), // A3
            ),
            totalSec = 0.19,
        )

    internal fun synthesizeAchievementPcm(): ShortArray =
        synthesizeNotes(
            notes = listOf(
                SynthNote(freqHz = 523.25, startSec = 0.0, durationSec = 0.12, gain = 0.34), // C5
                SynthNote(freqHz = 659.25, startSec = 0.065, durationSec = 0.14, gain = 0.34), // E5
                SynthNote(freqHz = 783.99, startSec = 0.13, durationSec = 0.18, gain = 0.36), // G5
            ),
            totalSec = 0.32,
        )

    internal fun synthesizeHotStreakPcm(): ShortArray =
        synthesizeNotes(
            notes = listOf(
                SynthNote(freqHz = 587.33, startSec = 0.0, durationSec = 0.10, gain = 0.34), // D5
                SynthNote(freqHz = 739.99, startSec = 0.06, durationSec = 0.12, gain = 0.34), // F#5
                SynthNote(freqHz = 880.00, startSec = 0.12, durationSec = 0.18, gain = 0.38), // A5
            ),
            totalSec = 0.31,
        )

    internal fun synthesizeCheckpointRefuelPcm(): ShortArray =
        synthesizeNotes(
            notes = listOf(
                SynthNote(freqHz = 392.00, startSec = 0.0, durationSec = 0.10, gain = 0.32), // G4
                SynthNote(freqHz = 493.88, startSec = 0.065, durationSec = 0.11, gain = 0.34), // B4
                SynthNote(freqHz = 587.33, startSec = 0.13, durationSec = 0.12, gain = 0.35), // D5
                SynthNote(freqHz = 783.99, startSec = 0.195, durationSec = 0.20, gain = 0.40), // G5
            ),
            totalSec = 0.40,
        )

    internal fun synthesizePerfectPinFanfarePcm(): ShortArray =
        synthesizeNotes(
            notes = listOf(
                SynthNote(freqHz = 523.25, startSec = 0.0, durationSec = 0.16, gain = 0.34), // C5
                SynthNote(freqHz = 659.25, startSec = 0.07, durationSec = 0.18, gain = 0.35), // E5
                SynthNote(freqHz = 783.99, startSec = 0.14, durationSec = 0.22, gain = 0.36), // G5
                SynthNote(freqHz = 1046.50, startSec = 0.21, durationSec = 0.26, gain = 0.42), // C6
            ),
            totalSec = 0.48,
        )

    internal fun synthesizeSurvivalVictoryFanfarePcm(): ShortArray =
        synthesizeNotes(
            notes = listOf(
                SynthNote(freqHz = 523.25, startSec = 0.0, durationSec = 0.22, gain = 0.30), // C5
                SynthNote(freqHz = 659.25, startSec = 0.08, durationSec = 0.24, gain = 0.30), // E5
                SynthNote(freqHz = 783.99, startSec = 0.16, durationSec = 0.28, gain = 0.32), // G5
                SynthNote(freqHz = 987.77, startSec = 0.26, durationSec = 0.24, gain = 0.30), // B5
                SynthNote(freqHz = 1046.50, startSec = 0.36, durationSec = 0.38, gain = 0.40), // C6
                SynthNote(freqHz = 523.25, startSec = 0.36, durationSec = 0.38, gain = 0.24), // C5 chord base
                SynthNote(freqHz = 783.99, startSec = 0.36, durationSec = 0.38, gain = 0.22), // G5 chord harmony
            ),
            totalSec = 0.76,
        )

    private data class SynthNote(
        val freqHz: Double,
        val startSec: Double,
        val durationSec: Double,
        val gain: Double,
    )

    private fun synthesizeNotes(notes: List<SynthNote>, totalSec: Double): ShortArray {
        val count = (SAMPLE_RATE * totalSec).toInt().coerceAtLeast(1)
        val mix = DoubleArray(count)
        for (note in notes) {
            val startIdx = (note.startSec * SAMPLE_RATE).toInt().coerceIn(0, count)
            val endIdx = ((note.startSec + note.durationSec) * SAMPLE_RATE).toInt().coerceIn(startIdx, count)
            for (i in startIdx until endIdx) {
                val localT = (i - startIdx).toDouble() / SAMPLE_RATE
                val attack = (1.0 - exp(-localT * 180.0))
                val decay = exp(-localT * (5.5 / note.durationSec.coerceAtLeast(0.08)))
                val env = attack * decay
                val w = 2.0 * PI * note.freqHz * localT
                // Warm brass/bell timbre (fundamental + soft 2nd & 3rd harmonics)
                val tone = sin(w) + 0.28 * sin(2.0 * w) + 0.10 * sin(3.0 * w)
                mix[i] += tone * env * note.gain * 0.75
            }
        }
        return ShortArray(count) { idx -> floatToPcm16(mix[idx]) }
    }

    private fun floatToPcm16(value: Double): Short {
        val clamped = value.coerceIn(-0.98, 0.98)
        return (clamped * Short.MAX_VALUE).toInt().toShort()
    }
}
