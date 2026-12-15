package com.meowlingo.app.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class DspTest {

    @Test
    fun fftAndInverseRoundTrip() {
        val n = 64
        val re = FloatArray(n) { sin(2.0 * PI * 3 * it / n).toFloat() }
        val im = FloatArray(n)
        val expected = re.copyOf()
        Dsp.fft(re, im)
        Dsp.ifft(re, im)
        for (i in 0 until n) {
            assertEquals(expected[i], re[i], 1e-3f)
        }
    }

    @Test
    fun pitchFindsSineFrequency() {
        val sr = 16_000
        val hz = 523.25f
        val frame = FloatArray(640) { i ->
            (sin(2.0 * PI * hz * i / sr) + 0.35 * sin(2.0 * PI * 2 * hz * i / sr)).toFloat()
        }
        val result = Dsp.pitch(frame, sr)
        assertNotNull(result)
        assertEquals(hz, result!!.first, 20f)
        assertTrue(result.second > 0.5f)
    }

    @Test
    fun centroidOfPureSineIsNearFrequency() {
        val sr = 16_000
        val hz = 800f
        val frame = FloatArray(640) { i -> sin(2.0 * PI * hz * i / sr).toFloat() }
        val centroid = Dsp.centroid(frame, sr)
        assertEquals(hz, centroid, 80f)
    }
}
