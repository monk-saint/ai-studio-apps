package com.nonogram.logicpuzzle.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Pure native Android PCM synthesizer (zero external audio files or dependencies).
 * Synthesizes subtle tactile clicks, ascending drag notes, line-complete chimes,
 * mistake thuds, hint pings, and a warm victory arpeggio.
 */
class NonogramSoundEngine {

    @Volatile
    var enabled: Boolean = true

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = 22050

    fun playFill(stepInStroke: Int = 0) {
        if (!enabled) return
        // Gentle pentatonic rise as the player drags across cells
        val pentatonic = doubleArrayOf(392.0, 440.0, 493.88, 587.33, 659.25, 783.99, 880.0)
        val freq = pentatonic[stepInStroke.coerceAtLeast(0) % pentatonic.size]
        playToneAsync(
            samples = synthesizePluck(freq = freq, durationMs = 55, volume = 0.22f, decay = 28.0),
        )
    }

    fun playCross() {
        if (!enabled) return
        playToneAsync(
            samples = synthesizePluck(freq = 640.0, durationMs = 32, volume = 0.13f, decay = 55.0),
        )
    }

    fun playErase() {
        if (!enabled) return
        playToneAsync(
            samples = synthesizePluck(freq = 280.0, durationMs = 35, volume = 0.12f, decay = 48.0),
        )
    }

    fun playLineComplete() {
        if (!enabled) return
        val notes = listOf(523.25 to 0, 783.99 to 65) // C5 -> G5 crisp fifth
        playToneAsync(samples = synthesizeSequence(notes, noteDurationMs = 130, volume = 0.24f))
    }

    fun playMistake() {
        if (!enabled) return
        val notes = listOf(196.0 to 0, 155.56 to 75) // Soft low muted minor drop
        playToneAsync(samples = synthesizeSequence(notes, noteDurationMs = 140, volume = 0.26f))
    }

    fun playHint() {
        if (!enabled) return
        val notes = listOf(659.25 to 0, 987.77 to 55) // E5 -> B5 crystalline sparkle
        playToneAsync(samples = synthesizeSequence(notes, noteDurationMs = 140, volume = 0.22f))
    }

    fun playWin() {
        if (!enabled) return
        // Warm C major 9th arpeggio
        val notes = listOf(
            523.25 to 0,
            659.25 to 85,
            783.99 to 170,
            987.77 to 255,
            1046.50 to 340,
        )
        playToneAsync(samples = synthesizeSequence(notes, noteDurationMs = 260, volume = 0.25f))
    }

    fun release() {
        scope.cancel()
    }

    private fun synthesizePluck(
        freq: Double,
        durationMs: Int,
        volume: Float,
        decay: Double,
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val buffer = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val attack = (i / 45.0).coerceAtMost(1.0)
            val env = attack * exp(-t * decay)
            // Fundamental + soft 2nd harmonic for warm woody marimba timbre
            val wave = 0.82 * sin(2.0 * PI * freq * t) + 0.18 * sin(4.0 * PI * freq * t)
            val sample = (wave * env * volume * Short.MAX_VALUE).toInt()
            buffer[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buffer
    }

    private fun synthesizeSequence(
        notesWithOffsetsMs: List<Pair<Double, Int>>,
        noteDurationMs: Int,
        volume: Float,
    ): ShortArray {
        val maxEndMs = (notesWithOffsetsMs.maxOfOrNull { it.second } ?: 0) + noteDurationMs
        val totalSamples = (sampleRate * maxEndMs) / 1000
        val mix = DoubleArray(totalSamples)

        for ((freq, offsetMs) in notesWithOffsetsMs) {
            val startSample = (sampleRate * offsetMs) / 1000
            val noteSamples = (sampleRate * noteDurationMs) / 1000
            for (i in 0 until noteSamples) {
                val idx = startSample + i
                if (idx >= totalSamples) break
                val t = i.toDouble() / sampleRate
                val attack = (i / 60.0).coerceAtMost(1.0)
                val env = attack * exp(-t * 11.5)
                val wave = 0.78 * sin(2.0 * PI * freq * t) +
                    0.16 * sin(4.0 * PI * freq * t) +
                    0.06 * sin(6.0 * PI * freq * t)
                mix[idx] += wave * env * volume
            }
        }

        val out = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val clamped = mix[i].coerceIn(-0.95, 0.95)
            out[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun playToneAsync(samples: ShortArray) {
        scope.launch {
            var track: AudioTrack? = null
            try {
                val byteSize = samples.size * 2
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(byteSize)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.play()
                val durationMs = (samples.size * 1000L) / sampleRate + 60L
                kotlinx.coroutines.delay(durationMs)
            } catch (_: Throwable) {
                // Gracefully ignore audio errors on headless/muted devices
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }
}
