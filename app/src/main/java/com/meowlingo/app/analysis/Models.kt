package com.meowlingo.app.analysis

import android.graphics.Bitmap
import android.graphics.RectF

const val TARGET_SAMPLE_RATE = 16_000
const val MAX_ANALYSIS_MS = 15_000
const val VIDEO_SAMPLE_FPS = 8
const val AUDIO_ENVELOPE_FPS = 30

/** 一段被切出来的叫声。 */
data class MeowEvent(
    val index: Int,
    val startMs: Int,
    val endMs: Int,
    val durationMs: Int,
    val meanPitchHz: Float,
    val startPitchHz: Float,
    val endPitchHz: Float,
    val pitchVariationHz: Float,
    val meanLoudnessDb: Float,
    val centroidHz: Float,
    val harmonicity: Float,
    val waveform: FloatArray = FloatArray(0),
    val word: String = "",
) {
    val risingFraction: Float
        get() {
            val base = (startPitchHz + endPitchHz).coerceAtLeast(1f) / 2f
            return (endPitchHz - startPitchHz) / base
        }
}

data class Spectrogram(
    val width: Int,
    val height: Int,
    /** 行优先，0..1；第 0 行是高频。 */
    val values: FloatArray,
)

data class AudioAnalysis(
    val durationMs: Int = 0,
    val sampleRate: Int = TARGET_SAMPLE_RATE,
    val meows: List<MeowEvent> = emptyList(),
    val voicedMs: Int = 0,
    val noiseFloorDb: Float = -90f,
    val peakDb: Float = -90f,
    val snrDb: Float = 0f,
    val meanPitchHz: Float = 0f,
    val meanLoudnessDb: Float = -90f,
    /** 用于画波形的归一化峰值，按时间均分。 */
    val waveformPreview: FloatArray = FloatArray(0),
    /** 0..1 的 RMS 包络，按 [envelopeFps] 采样。 */
    val envelope: FloatArray = FloatArray(0),
    val envelopeFps: Int = AUDIO_ENVELOPE_FPS,
    val spectrogram: Spectrogram? = null,
    val note: String? = null,
) {
    val hasMeows: Boolean get() = meows.isNotEmpty()
}

data class VideoAnalysis(
    val durationMs: Int = 0,
    val framesSampled: Int = 0,
    val faceFrames: Int = 0,
    val faceRate: Float = 0f,
    val faceActivity: Float = 0f,
    val mouthActivity: Float = 0f,
    val eyeActivity: Float = 0f,
    val headSteadiness: Float = 0f,
    /** 嘴部动作与声音包络的相关性；样本不足为 null。 */
    val mouthSoundSync: Float? = null,
    val syncLagMs: Int = 0,
    val seriesFps: Float = VIDEO_SAMPLE_FPS.toFloat(),
    val mouthSeries: FloatArray = FloatArray(0),
    val audioSeries: FloatArray = FloatArray(0),
    /** 用于结果页展示的画面帧（已缩小）。 */
    val thumbnail: Bitmap? = null,
    /** 猫脸矩形，相对 thumbnail 归一化；没检测到时为 null。 */
    val thumbnailFace: RectF? = null,
    val note: String? = null,
) {
    val hasFaceEvidence: Boolean get() = faceFrames > 0 && faceRate > 0f
}

enum class EmotionTendency(val label: String) {
    URGENT("着急催促"),
    DEMAND("讨要"),
    COMPLAINT("有点不满"),
    ALERT("警觉"),
    CURIOUS("疑惑"),
    ATTENTION("求关注"),
    AFFECTION("撒娇"),
    QUIET("没听到叫声"),
    UNKNOWN("拿不准"),
}

data class Interpretation(
    val emotion: EmotionTendency,
    val headline: String,
    val subheadline: String,
    val perMeowWords: List<String>,
    val reasonLines: List<String>,
    /** 0..100，由线索覆盖度合算，不是准确率。 */
    val evidenceScore: Int,
    val evidenceNote: String,
)

data class CatReport(
    val durationMs: Int,
    val audio: AudioAnalysis,
    val video: VideoAnalysis,
    val interpretation: Interpretation,
    val sourceLabel: String,
)

data class AnalysisProgress(
    val percent: Int,
    val stage: Int,
    val label: String,
)
