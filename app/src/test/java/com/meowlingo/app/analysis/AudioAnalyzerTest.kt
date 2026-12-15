package com.meowlingo.app.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.sin

class AudioAnalyzerTest {

    private val sr = 16_000

    private fun addBurst(
        samples: FloatArray,
        startMs: Int,
        durationMs: Int,
        frequency: Float,
        amplitude: Float,
    ) {
        val start = startMs * sr / 1000
        val length = durationMs * sr / 1000
        for (i in 0 until length) {
            val t = i.toFloat() / sr
            val envelope = sin(PI * i / length).toFloat()
            val wave = sin(2.0 * PI * frequency * t) +
                0.45 * sin(2.0 * PI * frequency * 2 * t) +
                0.20 * sin(2.0 * PI * frequency * 3 * t)
            samples[start + i] += amplitude * envelope * (wave / 1.65).toFloat()
        }
    }

    @Test
    fun detectsThreeSyntheticMeows() {
        val durationMs = 4_000
        val samples = FloatArray(durationMs * sr / 1000)
        val random = Random(7)
        for (i in samples.indices) {
            samples[i] = (random.nextFloat() - 0.5f) * 0.006f
        }
        addBurst(samples, 300, 400, 520f, 0.36f)
        addBurst(samples, 1_300, 300, 620f, 0.32f)
        addBurst(samples, 2_100, 500, 480f, 0.40f)

        val analysis = AudioAnalyzer.analyze(samples, sr)
        assertEquals("应该切出 3 声", 3, analysis.meows.size)
        assertEquals(360, analysis.waveformPreview.size)
        assertNotNull(analysis.spectrogram)
        assertTrue(analysis.envelope.isNotEmpty())
        assertTrue(analysis.snrDb > 10f)

        val first = analysis.meows[0]
        assertEquals(520f, first.meanPitchHz, 110f)
        assertEquals(300f, first.startMs.toFloat(), 90f)
        assertEquals(700f, first.endMs.toFloat(), 90f)
        val pitches = analysis.meows.map { it.meanPitchHz }
        assertTrue(pitches.all { it in 250f..900f })
        assertEquals(3, analysis.meows.map { it.durationMs }.size)
        assertTrue(analysis.meanPitchHz in 250f..900f)
    }

    @Test
    fun silenceHasNoMeows() {
        val samples = FloatArray(sr * 2) { 0.0005f }
        val analysis = AudioAnalyzer.analyze(samples, sr)
        assertTrue(analysis.meows.isEmpty())
        assertNotNull(analysis.note)
        assertEquals(0, analysis.evidenceCountForTest())
    }

    @Test
    fun veryShortAudioIsRejected() {
        val analysis = AudioAnalyzer.analyze(FloatArray(100), sr)
        assertTrue(analysis.meows.isEmpty())
        assertNotNull(analysis.note)
    }
}

private fun AudioAnalysis.evidenceCountForTest(): Int = meows.size
