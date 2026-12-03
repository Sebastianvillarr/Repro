package com.example.audio

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

data class BuiltInTrackSpec(
    val id: String,
    val title: String,
    val artist: String,
    val bpm: Int,
    val durationMs: Long,
    val uriString: String
)

/**
 * Generates rich, musical stereo 44.1kHz PCM WAV tracks on first launch so the Conway
 * visualizer, equalizer, loop modes, and speed/pitch controls work out-of-the-box.
 */
object SynthTrackGenerator {
    private const val SAMPLE_RATE = 44100
    private const val CHANNELS = 2

    private enum class SynthPreset {
        CONWAY_PULSE,
        GLIDER_NOCTURNE,
        CELLULAR_ACID,
        HARMONIC_ORBIT
    }

    suspend fun ensureBuiltInTracks(context: Context): List<BuiltInTrackSpec> =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "synth_tracks").apply { mkdirs() }
            val defs = listOf(
                Triple(SynthPreset.CONWAY_PULSE, "conway_pulse.wav", "Pulso de Conway (124 BPM)" to 124),
                Triple(SynthPreset.GLIDER_NOCTURNE, "glider_nocturne.wav", "Planeador Nocturno (98 BPM)" to 98),
                Triple(SynthPreset.CELLULAR_ACID, "cellular_acid.wav", "Ácido Celular (134 BPM)" to 134),
                Triple(SynthPreset.HARMONIC_ORBIT, "harmonic_orbit.wav", "Órbita Armónica (112 BPM)" to 112)
            )

            defs.mapIndexed { idx, (preset, fileName, titleAndBpm) ->
                val (title, bpm) = titleAndBpm
                val bars = 8
                val durationSec = (bars * 4 * 60.0) / bpm
                val durationMs = (durationSec * 1000.0).toLong()
                val file = File(dir, fileName)
                if (!file.exists() || file.length() < 44_100L) {
                    renderPresetToWav(preset, bpm, bars, file)
                }
                BuiltInTrackSpec(
                    id = "builtin_$idx",
                    title = title,
                    artist = "Sintetizador LifeBeat",
                    bpm = bpm,
                    durationMs = durationMs,
                    uriString = Uri.fromFile(file).toString()
                )
            }
        }

    private fun renderPresetToWav(
        preset: SynthPreset,
        bpm: Int,
        bars: Int,
        outFile: File
    ) {
        val totalBeats = bars * 4
        val secPerBeat = 60.0 / bpm
        val totalSeconds = totalBeats * secPerBeat
        val totalFrames = (totalSeconds * SAMPLE_RATE).toInt()
        val stepsPerBeat = 4 // 16th notes
        val totalSteps = totalBeats * stepsPerBeat
        val secPerStep = secPerBeat / stepsPerBeat

        val left = DoubleArray(totalFrames)
        val right = DoubleArray(totalFrames)

        // Note helpers (MIDI to Hz)
        fun midiHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

        val bassPattern: IntArray
        val arpPattern: IntArray
        val padChords: Array<IntArray>

        when (preset) {
            SynthPreset.CONWAY_PULSE -> {
                // A minor driving synthwave
                bassPattern = intArrayOf(33, 45, 33, 45, 36, 48, 36, 48, 41, 53, 41, 53, 40, 52, 43, 55)
                arpPattern = intArrayOf(57, 60, 64, 69, 64, 60, 67, 72, 69, 64, 60, 57, 64, 67, 71, 76)
                padChords = arrayOf(
                    intArrayOf(57, 60, 64),
                    intArrayOf(53, 57, 60),
                    intArrayOf(55, 59, 62),
                    intArrayOf(52, 55, 59)
                )
            }
            SynthPreset.GLIDER_NOCTURNE -> {
                // F minor chillwave
                bassPattern = intArrayOf(29, -1, 29, 41, 37, -1, 37, 49, 32, -1, 32, 44, 39, -1, 39, 51)
                arpPattern = intArrayOf(65, 68, 72, 77, -1, 75, 72, 68, 61, 65, 68, 73, -1, 72, 68, 65)
                padChords = arrayOf(
                    intArrayOf(53, 56, 60, 65),
                    intArrayOf(49, 53, 56, 61),
                    intArrayOf(56, 60, 63, 68),
                    intArrayOf(51, 55, 58, 63)
                )
            }
            SynthPreset.CELLULAR_ACID -> {
                // E Phrygian acid techno
                bassPattern = intArrayOf(28, 28, 40, 28, 29, 28, 40, 31, 28, 28, 40, 28, 34, 31, 29, 28)
                arpPattern = intArrayOf(64, -1, 67, 64, 71, -1, 69, 65, 64, -1, 67, 72, 71, 69, 65, -1)
                padChords = arrayOf(
                    intArrayOf(52, 59, 64),
                    intArrayOf(53, 60, 65),
                    intArrayOf(52, 59, 64),
                    intArrayOf(55, 62, 67)
                )
            }
            SynthPreset.HARMONIC_ORBIT -> {
                // D Dorian bright polyrhythm
                bassPattern = intArrayOf(38, -1, 50, 38, 43, -1, 55, 43, 41, -1, 53, 41, 45, 43, 40, 38)
                arpPattern = intArrayOf(62, 65, 69, 74, 72, 69, 65, 69, 67, 71, 74, 79, 76, 74, 71, 69)
                padChords = arrayOf(
                    intArrayOf(50, 53, 57, 62),
                    intArrayOf(55, 59, 62, 67),
                    intArrayOf(53, 57, 60, 65),
                    intArrayOf(57, 60, 64, 69)
                )
            }
        }

        // Synthesize step-by-step events
        var noiseSeed = 133742
        fun nextNoise(): Double {
            noiseSeed = (noiseSeed * 1664525 + 1013904223)
            return ((noiseSeed ushr 16) and 0x7FFF) / 16383.5 - 1.0
        }

        // 1. Pad chords per bar
        for (bar in 0 until bars) {
            val chord = padChords[bar % padChords.size]
            val startFrame = ((bar * 4 * secPerBeat) * SAMPLE_RATE).toInt()
            val barFrames = ((4 * secPerBeat) * SAMPLE_RATE).toInt()
            val endFrame = (startFrame + barFrames).coerceAtMost(totalFrames)
            for (i in startFrame until endFrame) {
                val tLocal = (i - startFrame).toDouble() / SAMPLE_RATE
                val barProgress = (i - startFrame).toDouble() / barFrames
                val env = sin(PI * barProgress).pow(0.45)
                var padSumL = 0.0
                var padSumR = 0.0
                for ((cIdx, midi) in chord.withIndex()) {
                    val f = midiHz(midi)
                    val s1 = sin(2.0 * PI * f * tLocal)
                    val s2 = sin(2.0 * PI * (f * 1.004) * tLocal + cIdx * 0.7)
                    val s3 = sin(2.0 * PI * (f * 0.996) * tLocal + cIdx * 1.3)
                    val pan = if (cIdx % 2 == 0) 0.38 else 0.62
                    val v = (s1 + 0.6 * s2 + 0.6 * s3) / 2.2
                    padSumL += v * (1.0 - pan)
                    padSumR += v * pan
                }
                val gain = if (preset == SynthPreset.GLIDER_NOCTURNE) 0.16 else 0.10
                left[i] += padSumL * env * gain
                right[i] += padSumR * env * gain
            }
        }

        // 2. Drums + Bass + Arp per 16th-note step
        for (step in 0 until totalSteps) {
            val stepInBar = step % 16
            val stepStart = (step * secPerStep * SAMPLE_RATE).toInt()
            val stepFrames = (secPerStep * SAMPLE_RATE).toInt()

            // Kick drum
            val hasKick = when (preset) {
                SynthPreset.CONWAY_PULSE, SynthPreset.CELLULAR_ACID -> stepInBar % 4 == 0
                SynthPreset.GLIDER_NOCTURNE -> stepInBar == 0 || stepInBar == 6 || stepInBar == 10
                SynthPreset.HARMONIC_ORBIT -> stepInBar == 0 || stepInBar == 4 || stepInBar == 8 || stepInBar == 14
            }
            if (hasKick) {
                val kickLen = (0.24 * SAMPLE_RATE).toInt()
                val end = (stepStart + kickLen).coerceAtMost(totalFrames)
                var phase = 0.0
                for (i in stepStart until end) {
                    val t = (i - stepStart).toDouble() / SAMPLE_RATE
                    val freq = 44.0 + 145.0 * exp(-t * 36.0)
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    val env = exp(-t * 14.0)
                    val click = exp(-t * 180.0) * 0.35
                    val k = (sin(phase) * env * 0.88 + click) * 0.72
                    left[i] += k
                    right[i] += k
                }
            }

            // Snare / Clap on 4 & 12
            if (stepInBar == 4 || stepInBar == 12) {
                val snareLen = (0.16 * SAMPLE_RATE).toInt()
                val end = (stepStart + snareLen).coerceAtMost(totalFrames)
                for (i in stepStart until end) {
                    val t = (i - stepStart).toDouble() / SAMPLE_RATE
                    val body = sin(2.0 * PI * 195.0 * exp(-t * 12.0) * t) * exp(-t * 24.0) * 0.35
                    val snap = nextNoise() * exp(-t * 28.0) * 0.40
                    val s = (body + snap) * 0.55
                    left[i] += s * 0.96
                    right[i] += s * 1.04
                }
            }

            // Hi-hat
            val hasHat = when (preset) {
                SynthPreset.CELLULAR_ACID -> true
                SynthPreset.CONWAY_PULSE -> stepInBar % 2 == 0 || stepInBar == 15
                else -> stepInBar % 2 == 1
            }
            if (hasHat) {
                val openHat = (stepInBar == 10 && preset == SynthPreset.CONWAY_PULSE)
                val hatLen = ((if (openHat) 0.13 else 0.045) * SAMPLE_RATE).toInt()
                val decay = if (openHat) 24.0 else 85.0
                val end = (stepStart + hatLen).coerceAtMost(totalFrames)
                var prevN = 0.0
                for (i in stepStart until end) {
                    val t = (i - stepStart).toDouble() / SAMPLE_RATE
                    val n = nextNoise()
                    val hp = n - prevN * 0.85 // simple high-pass crunch
                    prevN = n
                    val h = hp * exp(-t * decay) * 0.17
                    left[i] += h * 0.85
                    right[i] += h * 1.15
                }
            }

            // Bassline
            val bassMidi = bassPattern[step % bassPattern.size]
            if (bassMidi > 0) {
                val bassLen = (stepFrames * 1.15).toInt()
                val end = (stepStart + bassLen).coerceAtMost(totalFrames)
                val baseFreq = midiHz(bassMidi)
                for (i in stepStart until end) {
                    val t = (i - stepStart).toDouble() / SAMPLE_RATE
                    val env = (1.0 - exp(-t * 220.0)) * exp(-t * 7.5)
                    val sawPhase = (t * baseFreq) % 1.0
                    val saw = 2.0 * sawPhase - 1.0
                    val sub = sin(2.0 * PI * baseFreq * t)
                    val acidMod = if (preset == SynthPreset.CELLULAR_ACID) {
                        val cutoff = 0.25 + 0.75 * exp(-t * 14.0)
                        sin(2.0 * PI * baseFreq * (2.0 + 3.0 * cutoff) * t) * cutoff * 0.45
                    } else {
                        0.0
                    }
                    val b = (0.55 * sub + 0.35 * saw + acidMod) * env * 0.42
                    left[i] += b
                    right[i] += b
                }
            }

            // Melodic Arp
            val arpMidi = arpPattern[step % arpPattern.size]
            if (arpMidi > 0) {
                val arpLen = (stepFrames * 1.4).toInt()
                val end = (stepStart + arpLen).coerceAtMost(totalFrames)
                val f = midiHz(arpMidi)
                val pan = 0.5 + 0.34 * sin(step * 0.65)
                for (i in stepStart until end) {
                    val t = (i - stepStart).toDouble() / SAMPLE_RATE
                    val env = (1.0 - exp(-t * 280.0)) * exp(-t * 9.0)
                    val carrier = sin(2.0 * PI * f * t + sin(2.0 * PI * f * 2.0 * t) * exp(-t * 15.0) * 0.8)
                    val tri = 2.0 * kotlin.math.abs(2.0 * ((t * f) % 1.0) - 1.0) - 1.0
                    val v = (0.65 * carrier + 0.35 * tri) * env * 0.26
                    left[i] += v * (1.0 - pan) * 1.3
                    right[i] += v * pan * 1.3
                }
            }
        }

        // Fade edges smoothly (15ms) so looping is click-free, and soft-limit master bus
        val fadeFrames = (0.015 * SAMPLE_RATE).toInt()
        for (i in 0 until fadeFrames) {
            val g = i.toDouble() / fadeFrames
            left[i] *= g
            right[i] *= g
            val tailIdx = totalFrames - 1 - i
            left[tailIdx] *= g
            right[tailIdx] *= g
        }

        writeStereoWav(outFile, left, right)
    }

    private fun writeStereoWav(outFile: File, left: DoubleArray, right: DoubleArray) {
        val numFrames = left.size
        val dataSize = numFrames * CHANNELS * 2
        val byteRate = SAMPLE_RATE * CHANNELS * 2

        BufferedOutputStream(FileOutputStream(outFile), 65536).use { out ->
            fun writeString(s: String) {
                out.write(s.toByteArray(Charsets.US_ASCII))
            }
            fun writeIntLE(v: Int) {
                out.write(v and 0xFF)
                out.write((v shr 8) and 0xFF)
                out.write((v shr 16) and 0xFF)
                out.write((v shr 24) and 0xFF)
            }
            fun writeShortLE(v: Int) {
                out.write(v and 0xFF)
                out.write((v shr 8) and 0xFF)
            }

            writeString("RIFF")
            writeIntLE(36 + dataSize)
            writeString("WAVE")
            writeString("fmt ")
            writeIntLE(16) // PCM chunk size
            writeShortLE(1)  // PCM format
            writeShortLE(CHANNELS)
            writeIntLE(SAMPLE_RATE)
            writeIntLE(byteRate)
            writeShortLE(CHANNELS * 2)
            writeShortLE(16)
            writeString("data")
            writeIntLE(dataSize)

            for (i in 0 until numFrames) {
                val lSample = (tanh(left[i] * 0.92) * 32767.0).toInt().coerceIn(-32768, 32767)
                val rSample = (tanh(right[i] * 0.92) * 32767.0).toInt().coerceIn(-32768, 32767)
                writeShortLE(lSample)
                writeShortLE(rSample)
            }
        }
    }
}
