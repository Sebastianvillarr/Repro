package com.example.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Real-time 5-band biquad DSP Equalizer implemented directly as a Media3 AudioProcessor.
 * Works reliably across all devices and emulators without relying on AudioEffect HAL support.
 */
@UnstableApi
class EqualizerAudioProcessor : BaseAudioProcessor() {

    companion object {
        val BAND_FREQUENCIES_HZ = floatArrayOf(60f, 230f, 910f, 3600f, 14000f)
        val BAND_LABELS = listOf("60Hz", "230Hz", "910Hz", "3.6k", "14k")
        const val MIN_DB = -12f
        const val MAX_DB = 12f
        private const val MAX_CHANNELS = 8
    }

    data class EqParams(
        val enabled: Boolean = true,
        val preampDb: Float = 0f,
        val bandGainsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f)
    )

    private data class BiquadCoeffs(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a1: Double,
        val a2: Double
    )

    private data class CompiledFilterSet(
        val enabled: Boolean,
        val preampGain: Double,
        val bands: Array<BiquadCoeffs>
    )

    private val paramsRef = AtomicReference(EqParams())
    private val filterSetRef = AtomicReference<CompiledFilterSet?>(null)
    private var currentSampleRate: Int = 44100

    // Delay lines: [bandIndex][channel]
    private val x1 = Array(5) { DoubleArray(MAX_CHANNELS) }
    private val x2 = Array(5) { DoubleArray(MAX_CHANNELS) }
    private val y1 = Array(5) { DoubleArray(MAX_CHANNELS) }
    private val y2 = Array(5) { DoubleArray(MAX_CHANNELS) }

    fun updateParams(params: EqParams) {
        paramsRef.set(params)
        recompileFilters(params, currentSampleRate)
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            return AudioFormat.NOT_SET
        }
        currentSampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        recompileFilters(paramsRef.get(), currentSampleRate)
        return inputAudioFormat
    }

    override fun onFlush() {
        for (b in 0 until 5) {
            x1[b].fill(0.0)
            x2[b].fill(0.0)
            y1[b].fill(0.0)
            y2[b].fill(0.0)
        }
    }

    override fun onReset() {
        onFlush()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val filterSet = filterSetRef.get()
        if (filterSet == null || !filterSet.enabled) {
            val output = replaceOutputBuffer(remaining)
            output.put(inputBuffer)
            output.flip()
            return
        }

        val channels = inputAudioFormat.channelCount.coerceIn(1, MAX_CHANNELS)
        val encoding = inputAudioFormat.encoding
        val output = replaceOutputBuffer(remaining)

        if (encoding == C.ENCODING_PCM_16BIT) {
            val frames = remaining / (2 * channels)
            for (f in 0 until frames) {
                for (ch in 0 until channels) {
                    val sampleNorm = inputBuffer.getShort().toDouble() / 32768.0
                    val processed = processSample(sampleNorm, ch, filterSet)
                    val outShort = (processed * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
                    output.putShort(outShort)
                }
            }
            // Copy any trailing bytes if buffer wasn't frame-aligned
            while (inputBuffer.hasRemaining()) {
                output.put(inputBuffer.get())
            }
        } else {
            // C.ENCODING_PCM_FLOAT
            val frames = remaining / (4 * channels)
            for (f in 0 until frames) {
                for (ch in 0 until channels) {
                    val sampleNorm = inputBuffer.getFloat().toDouble()
                    val processed = processSample(sampleNorm, ch, filterSet)
                    output.putFloat(processed.toFloat().coerceIn(-1f, 1f))
                }
            }
            while (inputBuffer.hasRemaining()) {
                output.put(inputBuffer.get())
            }
        }

        output.flip()
    }

    private fun processSample(
        input: Double,
        ch: Int,
        filterSet: CompiledFilterSet
    ): Double {
        var sample = input * filterSet.preampGain
        val bands = filterSet.bands
        for (b in 0 until 5) {
            val c = bands[b]
            val out = c.b0 * sample + c.b1 * x1[b][ch] + c.b2 * x2[b][ch] -
                c.a1 * y1[b][ch] - c.a2 * y2[b][ch]
            x2[b][ch] = x1[b][ch]
            x1[b][ch] = sample
            y2[b][ch] = y1[b][ch]
            y1[b][ch] = out
            sample = out
        }
        // Soft limiter to keep boosted bass musical without harsh clipping
        return if (sample > 0.92 || sample < -0.92) tanh(sample) else sample
    }

    private fun recompileFilters(params: EqParams, sampleRate: Int) {
        val preampGain = 10.0.pow(params.preampDb.toDouble() / 20.0)
        val bands = Array(5) { index ->
            val gainDb = params.bandGainsDb.getOrElse(index) { 0f }.toDouble()
            val freq = BAND_FREQUENCIES_HZ[index].toDouble().coerceAtMost(sampleRate * 0.45)
            when (index) {
                0 -> createLowShelf(freq, sampleRate.toDouble(), gainDb)
                4 -> createHighShelf(freq, sampleRate.toDouble(), gainDb)
                else -> createPeaking(freq, sampleRate.toDouble(), q = 1.1, gainDb = gainDb)
            }
        }
        filterSetRef.set(
            CompiledFilterSet(
                enabled = params.enabled,
                preampGain = preampGain,
                bands = bands
            )
        )
    }

    private fun createPeaking(freq: Double, fs: Double, q: Double, gainDb: Double): BiquadCoeffs {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / fs
        val alpha = sin(w0) / (2.0 * q)
        val cosW0 = cos(w0)

        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosW0
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha / a

        return BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    private fun createLowShelf(freq: Double, fs: Double, gainDb: Double): BiquadCoeffs {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / fs
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / 0.9 - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
        val b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
        val a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
        val a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha

        return BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    private fun createHighShelf(freq: Double, fs: Double, gainDb: Double): BiquadCoeffs {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / fs
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / 0.9 - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
        val b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
        val a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
        val a2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha

        return BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }
}
