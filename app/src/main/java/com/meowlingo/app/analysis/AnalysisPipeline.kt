package com.meowlingo.app.analysis

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/** 一次分析的总入口：解码音轨 → 声音分析 → 画面分析 → 规则解读。 */
object AnalysisPipeline {

    suspend fun analyze(
        context: Context,
        uri: Uri,
        sourceLabel: String,
        onProgress: (AnalysisProgress) -> Unit,
    ): CatReport = withContext(Dispatchers.IO) {
        onProgress(AnalysisProgress(2, 0, "解码音轨"))

        val audio = when (val decoded = AudioDecoder.decode(context, uri, MAX_ANALYSIS_MS) { p ->
            onProgress(AnalysisProgress((2 + p * 22f).toInt().coerceIn(2, 24), 0, "解码音轨"))
        }) {
            is AudioDecoder.Result.Success -> {
                onProgress(AnalysisProgress(26, 1, "提取声纹与叫声"))
                val analysed = runCatching {
                    AudioAnalyzer.analyze(decoded.audio.samples, decoded.audio.sampleRate)
                }.getOrNull()
                analysed ?: AudioAnalysis(note = "声音分析失败", durationMs = decoded.audio.durationMs)
            }

            is AudioDecoder.Result.Failure -> AudioAnalysis(note = decoded.message)
        }

        onProgress(AnalysisProgress(48, 2, "抽帧定位猫脸"))
        val video = VideoAnalyzer.analyze(
            context = context,
            uri = uri,
            audio = audio,
            maxDurationMs = MAX_ANALYSIS_MS,
        ) { p ->
            val percent = (48 + p * 37f).toInt().coerceIn(48, 85)
            val stage = if (p < 0.55f) 2 else 3
            val label = if (p < 0.55f) "抽帧定位猫脸" else "分析表情与嘴型"
            onProgress(AnalysisProgress(percent, stage, label))
        }

        onProgress(AnalysisProgress(88, 4, "匹配叫法规则"))
        val interpretation = Interpreter.interpret(audio, video)
        onProgress(AnalysisProgress(100, 4, "生成报告"))

        val analyzedDuration = max(
            audio.durationMs,
            min(video.durationMs.takeIf { it > 0 } ?: 0, MAX_ANALYSIS_MS),
        )
        CatReport(
            durationMs = analyzedDuration,
            audio = audio,
            video = video,
            interpretation = interpretation,
            sourceLabel = sourceLabel,
        )
    }
}
