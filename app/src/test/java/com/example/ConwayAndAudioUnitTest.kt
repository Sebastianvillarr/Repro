package com.example

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.audio.AudioSpectrumFrame
import com.example.audio.EqualizerAudioProcessor
import com.example.audio.LifeBeatAudioEngine
import com.example.conway.ConwayEngine
import com.example.conway.ConwayMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ConwayAndAudioUnitTest {

    @Test
    fun conwayBlinkerOscillatesCorrectly() {
        val engine = ConwayEngine()
        engine.clear()
        // Horizontal blinker at (10, 10), (11, 10), (12, 10)
        engine.paintCell(10, 10, brushRadius = 0)
        engine.paintCell(11, 10, brushRadius = 0)
        engine.paintCell(12, 10, brushRadius = 0)
        assertEquals(3, engine.snapshot().liveCount)

        engine.stepGeneration()
        val gen1 = engine.snapshot()
        assertEquals(3, gen1.liveCount)
        assertTrue(gen1.ages[9 * ConwayEngine.COLS + 11] > 0)
        assertTrue(gen1.ages[10 * ConwayEngine.COLS + 11] > 0)
        assertTrue(gen1.ages[11 * ConwayEngine.COLS + 11] > 0)
    }

    @Test
    fun conwayReactsToAudioBeatWhenCleared() {
        val engine = ConwayEngine()
        engine.clear()
        assertEquals(0, engine.snapshot().liveCount)

        val beatFrame = AudioSpectrumFrame(
            bass = 0.85f,
            mid = 0.45f,
            treble = 0.50f,
            rms = 0.65f,
            beatIntensity = 1.0f,
            isBeat = true
        )
        engine.reactToAudio(ConwayMode.BEAT_PULSE, beatFrame, isPlaying = true)
        assertTrue(engine.snapshot().liveCount > 0)
    }

    @Test
    fun pitchSemitonesConvertToExactMultipliers() {
        assertEquals(1.0f, LifeBeatAudioEngine.semitonesToMultiplier(0f), 0.0001f)
        assertEquals(2.0f, LifeBeatAudioEngine.semitonesToMultiplier(12f), 0.0001f)
        assertEquals(0.5f, LifeBeatAudioEngine.semitonesToMultiplier(-12f), 0.0001f)
    }

    @OptIn(UnstableApi::class)
    @Test
    fun equalizerProcessorProcessesPcm16BufferWithoutSizeLoss() {
        val eq = EqualizerAudioProcessor()
        eq.updateParams(
            EqualizerAudioProcessor.EqParams(
                enabled = true,
                preampDb = 1.5f,
                bandGainsDb = listOf(4f, 2f, 0f, -2f, 3f)
            )
        )
        val format = AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)
        val configured = eq.configure(format)
        assertEquals(format, configured)
        eq.flush(AudioProcessor.StreamMetadata.DEFAULT)

        val input = ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder())
        for (i in 0 until 32) {
            input.putShort((i * 250).toShort())
        }
        input.flip()

        eq.queueInput(input)
        val out = eq.output
        assertEquals(64, out.remaining())
    }
}
