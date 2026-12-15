package com.meowlingo.app.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InterpreterTest {

    private fun meow(
        index: Int = 0,
        startMs: Int = 1_000,
        durationMs: Int = 900,
        pitch: Float = 260f,
        startPitch: Float = 320f,
        endPitch: Float = 200f,
        loudness: Float = -30f,
        variation: Float = 20f,
    ) = MeowEvent(
        index = index,
        startMs = startMs,
        endMs = startMs + durationMs,
        durationMs = durationMs,
        meanPitchHz = pitch,
        startPitchHz = startPitch,
        endPitchHz = endPitch,
        pitchVariationHz = variation,
        meanLoudnessDb = loudness,
        centroidHz = 700f,
        harmonicity = 0.6f,
        waveform = FloatArray(32) { 0.5f },
    )

    private fun audio(vararg meows: MeowEvent) = AudioAnalysis(
        durationMs = 4_000,
        meows = meows.toList(),
        voicedMs = meows.sumOf { it.durationMs },
        noiseFloorDb = -60f,
        peakDb = -30f,
        snrDb = 24f,
        meanPitchHz = if (meows.isEmpty()) 0f else meows.map { it.meanPitchHz }.average().toFloat(),
        meanLoudnessDb = if (meows.isEmpty()) -90f else meows.map { it.meanLoudnessDb }.average().toFloat(),
        waveformPreview = FloatArray(360) { 0.2f },
        envelope = FloatArray(120) { 0.1f },
        spectrogram = Spectrogram(4, 4, FloatArray(16) { 0.5f }),
    )

    @Test
    fun noMeowsGivesFriendlyRetry() {
        val text = Interpreter.interpret(
            AudioAnalysis(
                durationMs = 3_000,
                noiseFloorDb = -60f,
                peakDb = -45f,
                note = "只听到背景声，没切出明显猫叫",
            ),
            VideoAnalysis(durationMs = 3_000, framesSampled = 24, faceFrames = 0),
        )
        assertEquals(EmotionTendency.QUIET, text.emotion)
        assertEquals("刚才没录上，再说一遍？", text.headline)
        assertEquals(0, text.evidenceScore)
        assertTrue(text.perMeowWords.isEmpty())
        assertTrue(text.reasonLines.isNotEmpty())
    }

    @Test
    fun longLowFallingSingleCallReadsAsComplaint() {
        val result = Interpreter.interpret(
            audio(meow()),
            VideoAnalysis(durationMs = 4_000, framesSampled = 32, faceFrames = 0, faceRate = 0f),
        )
        assertEquals(EmotionTendency.COMPLAINT, result.emotion)
        assertEquals("你又不理我，我有点不高兴。", result.headline)
        assertEquals(1, result.perMeowWords.size)
        assertTrue(result.reasonLines.any { it.contains("猫脸") })
        assertTrue(result.evidenceScore in 0..100)
        assertFalse(result.evidenceNote.contains("准确率是"))
    }

    @Test
    fun faceEvidenceRaisesScoreAndUsesMouth() {
        val base = audio(meow())
        val noFace = VideoAnalysis(durationMs = 4_000, framesSampled = 32, faceFrames = 0)
        val withFace = VideoAnalysis(
            durationMs = 4_000,
            framesSampled = 80,
            faceFrames = 32,
            faceRate = 0.4f,
            faceActivity = 0.6f,
            mouthActivity = 0.7f,
            eyeActivity = 0.5f,
            headSteadiness = 0.8f,
            mouthSoundSync = 0.6f,
            mouthSeries = FloatArray(80) { 0.5f },
            audioSeries = FloatArray(80) { 0.4f },
        )
        val a = Interpreter.interpret(base, noFace)
        val b = Interpreter.interpret(base, withFace)
        assertTrue(b.evidenceScore > a.evidenceScore)
        assertTrue(b.reasonLines.any { it.contains("嘴部") })
        assertTrue(a.reasonLines.any { it.contains("没检测到稳定猫脸") })
        assertEquals("喊你半天了，快过来！", Interpreter.interpret(
            audio(
                meow(index = 0, startMs = 0, durationMs = 180, pitch = 720f, startPitch = 700f, endPitch = 740f, loudness = -15f, variation = 40f),
                meow(index = 1, startMs = 330, durationMs = 180, pitch = 730f, startPitch = 710f, endPitch = 760f, loudness = -15f, variation = 40f),
                meow(index = 2, startMs = 660, durationMs = 180, pitch = 740f, startPitch = 720f, endPitch = 770f, loudness = -15f, variation = 40f),
            ),
            withFace,
        ).headline)
    }
}
