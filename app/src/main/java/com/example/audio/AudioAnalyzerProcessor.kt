package com.example.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class AudioSpectrumFrame(
    val bands: List<Float> = List(24) { 0f },
    val waveform: List<Float> = List(48) { 0f },
    val bass: Float = 0f,
    val mid: Float = 0f,
    val treble: Float = 0f,
    val rms: Float = 0f,
    val beatIntensity: Float = 0f,
    val isBeat: Boolean = false
)

/**
 * Pass-through Media3 AudioProcessor that performs real-time Radix-2 FFT spectral analysis
 * and beat transient detection directly on decoded PCM audio frames without RECORD_AUDIO permission.
 */
@UnstableApi
class AudioAnalyzerProcessor : BaseAudioProcessor() {

    companion object {
        private const val FFT_SIZE = 512
        private const val NUM_BANDS = 24
        private const val WAVEFORM_POINTS = 48
    }

    private val _spectrumFlow = MutableStateFlow(AudioSpectrumFrame())
    val spectrumFlow: StateFlow<AudioSpectrumFrame> = _spectrumFlow.asStateFlow()

    private var sampleRate: Int = 44100
    private val sampleBuffer = FloatArray(FFT_SIZE)
    private var sampleCursor = 0

    // Precomputed Hann window and FFT working arrays
    private val hannWindow = FloatArray(FFT_SIZE) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
    }
    private val fftReal = FloatArray(FFT_SIZE)
    private val fftImag = FloatArray(FFT_SIZE)
    private val smoothedBands = FloatArray(NUM_BANDS)

    // Beat detector state
    private var bassMovingAvg = 0.05f
    private var lastBeatTimeMs = 0L
    private var beatDecay = 0f
    private var lastEmitTimeNs = 0L

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            return AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        return inputAudioFormat
    }

    override fun onFlush() {
        sampleCursor = 0
        smoothedBands.fill(0f)
        beatDecay = 0f
        _spectrumFlow.value = AudioSpectrumFrame()
    }

    override fun onReset() {
        onFlush()
    }

    fun resetVisuals() {
        smoothedBands.fill(0f)
        beatDecay = 0f
        _spectrumFlow.value = AudioSpectrumFrame()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val dup = inputBuffer.duplicate().order(inputBuffer.order())
        val output = replaceOutputBuffer(remaining)
        output.put(inputBuffer)
        output.flip()

        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val encoding = inputAudioFormat.encoding

        if (encoding == C.ENCODING_PCM_16BIT) {
            val frames = remaining / (2 * channels)
            for (f in 0 until frames) {
                var monoSum = 0f
                for (ch in 0 until channels) {
                    monoSum += dup.getShort().toFloat() / 32768f
                }
                pushSample(monoSum / channels)
            }
        } else if (encoding == C.ENCODING_PCM_FLOAT) {
            val frames = remaining / (4 * channels)
            for (f in 0 until frames) {
                var monoSum = 0f
                for (ch in 0 until channels) {
                    monoSum += dup.getFloat()
                }
                pushSample(monoSum / channels)
            }
        }
    }

    private fun pushSample(sample: Float) {
        sampleBuffer[sampleCursor++] = sample
        if (sampleCursor >= FFT_SIZE) {
            sampleCursor = 0
            val nowNs = System.nanoTime()
            if (nowNs - lastEmitTimeNs >= 16_000_000L) { // ~60 Hz cap
                lastEmitTimeNs = nowNs
                analyzeWindow()
            }
        }
    }

    private fun analyzeWindow() {
        var rmsAccum = 0f
        for (i in 0 until FFT_SIZE) {
            val s = sampleBuffer[i]
            rmsAccum += s * s
            fftReal[i] = s * hannWindow[i]
            fftImag[i] = 0f
        }
        val rms = sqrt(rmsAccum / FFT_SIZE).coerceIn(0f, 1f)

        // Bit-reversal permutation
        var j = 0
        for (i in 1 until FFT_SIZE) {
            var bit = FFT_SIZE shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = fftReal[i]; fftReal[i] = fftReal[j]; fftReal[j] = tr
                val ti = fftImag[i]; fftImag[i] = fftImag[j]; fftImag[j] = ti
            }
        }

        // Radix-2 FFT butterflies
        var len = 2
        while (len <= FFT_SIZE) {
            val halfLen = len shr 1
            val angleStep = (-2.0 * PI / len)
            for (start in 0 until FFT_SIZE step len) {
                for (k in 0 until halfLen) {
                    val angle = angleStep * k
                    val wr = cos(angle).toFloat()
                    val wi = sin(angle).toFloat()
                    val idx1 = start + k
                    val idx2 = idx1 + halfLen
                    val tr = wr * fftReal[idx2] - wi * fftImag[idx2]
                    val ti = wr * fftImag[idx2] + wi * fftReal[idx2]
                    fftReal[idx2] = fftReal[idx1] - tr
                    fftImag[idx2] = fftImag[idx1] - ti
                    fftReal[idx1] += tr
                    fftImag[idx1] += ti
                }
            }
            len = len shl 1
        }

        val halfBins = FFT_SIZE / 2
        val binHz = sampleRate.toFloat() / FFT_SIZE

        // Map bins logarithmically into 24 visual bands (40 Hz -> 14 kHz)
        val minFreq = 40.0
        val maxFreq = 14000.0.coerceAtMost(sampleRate * 0.45)
        val ratio = maxFreq / minFreq

        for (b in 0 until NUM_BANDS) {
            val fLow = minFreq * ratio.pow(b.toDouble() / NUM_BANDS)
            val fHigh = minFreq * ratio.pow((b + 1).toDouble() / NUM_BANDS)
            val binStart = (fLow / binHz).toInt().coerceIn(1, halfBins - 1)
            val binEnd = (fHigh / binHz).toInt().coerceIn(binStart, halfBins - 1)

            var magSum = 0f
            var count = 0
            for (bin in binStart..binEnd) {
                val re = fftReal[bin]
                val im = fftImag[bin]
                val mag = sqrt(re * re + im * im) / (FFT_SIZE * 0.35f)
                magSum += mag
                count++
            }
            val rawAvg = if (count > 0) magSum / count else 0f
            // Logarithmic perceptual compression
            val normalized = (ln(1f + rawAvg * 14f) / 3.2f).coerceIn(0f, 1f)
            val prev = smoothedBands[b]
            smoothedBands[b] = if (normalized > prev) {
                prev * 0.35f + normalized * 0.65f
            } else {
                prev * 0.80f + normalized * 0.20f
            }
        }

        val bass = (0..5).map { smoothedBands[it] }.average().toFloat().coerceIn(0f, 1f)
        val mid = (6..14).map { smoothedBands[it] }.average().toFloat().coerceIn(0f, 1f)
        val treble = (15 until NUM_BANDS).map { smoothedBands[it] }.average().toFloat().coerceIn(0f, 1f)

        // Adaptive beat detection on bass + low-mid transient
        val beatEnergy = bass * 0.78f + mid * 0.22f
        val nowMs = System.currentTimeMillis()
        val isBeat = beatEnergy > bassMovingAvg * 1.32f &&
            beatEnergy > 0.16f &&
            (nowMs - lastBeatTimeMs) > 170L

        if (isBeat) {
            lastBeatTimeMs = nowMs
            beatDecay = 1f
        } else {
            beatDecay = (beatDecay * 0.86f).coerceAtLeast(0f)
        }
        bassMovingAvg = bassMovingAvg * 0.92f + beatEnergy * 0.08f

        val waveformStep = FFT_SIZE / WAVEFORM_POINTS
        val waveform = List(WAVEFORM_POINTS) { idx ->
            sampleBuffer[(idx * waveformStep).coerceIn(0, FFT_SIZE - 1)].coerceIn(-1f, 1f)
        }

        _spectrumFlow.value = AudioSpectrumFrame(
            bands = smoothedBands.toList(),
            waveform = waveform,
            bass = bass,
            mid = mid,
            treble = treble,
            rms = (rms * 2.2f).coerceIn(0f, 1f),
            beatIntensity = beatDecay,
            isBeat = isBeat
        )
    }
}
