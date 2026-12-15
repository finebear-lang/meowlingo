package com.meowlingo.app.analysis

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 把声音/画面线索按一套公开的规则折成“娱乐向翻译”。
 *
 * 它不是语言模型，也没有猫语语料训练；同一组特征永远得到同一句话，方便解释，
 * 也方便用户质疑。真正决定文案的是 [AudioAnalysis] 与 [VideoAnalysis] 里的数值。
 */
object Interpreter {

    fun interpret(audio: AudioAnalysis, video: VideoAnalysis): Interpretation {
        if (audio.meows.isEmpty()) return quiet(audio, video)

        val meows = audio.meows
        val n = meows.size
        val durations = meows.map { it.durationMs.toFloat() }
        val meanDuration = durations.average().toFloat()
        val gaps = meows.zipWithNext { a, b -> (b.startMs - a.endMs).toFloat().coerceAtLeast(0f) }
        val meanGap = if (gaps.isEmpty()) 0f else gaps.average().toFloat()
        val gapCv = if (gaps.size >= 2 && meanGap > 0f) {
            val s = Dsp.std(gaps.toFloatArray())
            s / meanGap
        } else {
            0.45f
        }
        val durationSlope = normalizedSlope(durations)
        val contours = meows.map { m ->
            val base = (m.startPitchHz + m.endPitchHz) / 2f
            if (base > 1f) (m.endPitchHz - m.startPitchHz) / base else 0f
        }
        val contour = contours.average().toFloat()
        val meanPitch = audio.meanPitchHz
        val pitchVariation = if (n > 0) {
            meows.map { it.pitchVariationHz / it.meanPitchHz.coerceAtLeast(1f) }.average().toFloat()
        } else {
            0f
        }

        // 先把连续特征折成 0..1 的“像不像”，再按固定权重相加。
        val shortTerm = Dsp.clamp01((650f - meanDuration) / 500f)
        val longTerm = Dsp.clamp01((meanDuration - 350f) / 600f)
        val fastGap = if (gaps.isEmpty()) 0.25f else Dsp.clamp01((800f - meanGap) / 600f)
        val countFast = Dsp.clamp01((n - 1) / 5f)
        val pitchHigh = Dsp.clamp01((meanPitch - 300f) / 500f)
        val pitchVarScore = Dsp.clamp01(pitchVariation / 0.25f)
        val loudHigh = Dsp.clamp01((audio.meanLoudnessDb + 34f) / 22f)
        val loudLow = 1f - loudHigh
        val rising = Dsp.clamp01(0.5f + contour * 2f)
        val falling = 1f - rising
        val shrink = Dsp.clamp01(-durationSlope * 2f)
        val rhythm = Dsp.clamp01(1f - gapCv / 0.6f)
        val irregular = 1f - rhythm
        val sparse = when (n) {
            1 -> 1f
            2 -> 0.65f
            3 -> 0.35f
            else -> 0.12f
        }
        val midDuration = Dsp.clamp01(1f - abs(meanDuration - 450f) / 450f)

        var urgent = 0.22f * shortTerm + 0.18f * fastGap + 0.16f * countFast +
            0.14f * pitchHigh + 0.10f * loudHigh + 0.10f * shrink + 0.10f * rhythm
        var demand = 0.20f * countFast + 0.20f * rhythm + 0.15f * shortTerm +
            0.12f * pitchHigh + 0.10f * loudHigh + 0.13f * fastGap + 0.10f * (1f - pitchVarScore)
        var complaint = 0.28f * falling + 0.18f * longTerm + 0.14f * loudLow +
            0.14f * (1f - pitchHigh) + 0.16f * (1f - fastGap) + 0.10f * irregular
        var alert = 0.30f * pitchHigh + 0.24f * shortTerm + 0.16f * loudHigh +
            0.14f * pitchVarScore + 0.16f * fastGap
        var curious = 0.36f * rising + 0.18f * pitchVarScore + 0.16f * sparse +
            0.14f * loudLow + 0.16f * irregular
        var attention = 0.32f * sparse + 0.22f * pitchVarScore + 0.18f * midDuration +
            0.16f * (1f - fastGap) + 0.12f * (1f - countFast)
        var affection = 0.26f * longTerm + 0.22f * loudLow + 0.20f * (1f - pitchHigh) +
            0.16f * pitchVarScore + 0.16f * (1f - fastGap)

        val hasFace = video.faceFrames > 0
        if (hasFace) {
            val mouth = video.mouthActivity.coerceIn(0f, 1f)
            val face = video.faceActivity.coerceIn(0f, 1f)
            val eye = video.eyeActivity.coerceIn(0f, 1f)
            val steady = video.headSteadiness.coerceIn(0f, 1f)
            val sync = (video.mouthSoundSync ?: 0f).coerceIn(0f, 1f)
            urgent += 0.14f * mouth + 0.08f * face
            demand += 0.12f * mouth + 0.10f * steady + 0.06f * sync
            complaint += 0.08f * (1f - mouth) + 0.08f * (1f - eye) + 0.06f * (1f - steady)
            alert += 0.14f * face + 0.10f * (1f - steady) + 0.06f * eye
            curious += 0.10f * face + 0.08f * eye + 0.06f * steady
            attention += 0.10f * sync + 0.10f * face + 0.06f * steady
            affection += 0.10f * (1f - mouth) + 0.08f * steady + 0.06f * (1f - eye)
        }

        val scores = linkedMapOf(
            EmotionTendency.URGENT to urgent,
            EmotionTendency.DEMAND to demand,
            EmotionTendency.COMPLAINT to complaint,
            EmotionTendency.ALERT to alert,
            EmotionTendency.CURIOUS to curious,
            EmotionTendency.ATTENTION to attention,
            EmotionTendency.AFFECTION to affection,
        )
        // 三声以上、又短又急又高，优先按“催促”处理；否则按加权最高。
        val obviousUrgent = n >= 3 && shortTerm > 0.55f && fastGap > 0.55f && pitchHigh > 0.45f
        val emotion = if (obviousUrgent) {
            EmotionTendency.URGENT
        } else {
            scores.maxByOrNull { it.value }?.key ?: EmotionTendency.UNKNOWN
        }

        val words = meows.map { m ->
            val rise = m.risingFraction
            when {
                m.durationMs < 180 -> "喂!"
                rise > 0.12f -> "嗯?"
                rise < -0.12f -> "唉…"
                m.durationMs > 800 -> if (m.meanPitchHz < 400f) "过来嘛" else "快点呀"
                m.durationMs > 500 -> "在吗"
                m.meanPitchHz >= 650f -> "看看我"
                else -> "喵"
            }
        }

        val reasons = ArrayList<String>()
        reasons.add(
            if (n == 1) {
                "只切出 1 声，时长 ${seconds(meanDuration)} 秒"
            } else {
                "共 ${n} 声，平均 ${seconds(meanDuration)} 秒，平均间隔 ${seconds(meanGap)} 秒"
            }
        )
        reasons.add(
            if (meanPitch > 0f) {
                val trend = when {
                    contour > 0.08f -> "整体上挑"
                    contour < -0.08f -> "整体下滑"
                    else -> "大致平稳"
                }
                "平均主频 ${meanPitch.roundToInt()} Hz，$trend，音高波动约 ${(pitchVariation * 100).roundToInt()}%"
            } else {
                "没能稳定提取出音高，判断更依赖节奏和响度"
            }
        )
        if (hasFace) {
            val syncText = video.mouthSoundSync?.let { "，口型同步 ${number(it)}" } ?: "，口型同步样本不足"
            reasons.add(
                "猫脸检测命中 ${(video.faceRate * 100).roundToInt()}% 帧；嘴部动作 ${(video.mouthActivity * 100).roundToInt()}%，" +
                    "表情活动 ${(video.faceActivity * 100).roundToInt()}%$syncText"
            )
        } else {
            reasons.add("没检测到稳定猫脸，这次主要依据声音，表情与嘴型没有参与打分")
        }
        val strong = ArrayList<String>()
        if (shortTerm > 0.55f) strong.add("短声")
        if (fastGap > 0.55f) strong.add("间隔短")
        if (countFast > 0.55f) strong.add("连叫")
        if (pitchHigh > 0.55f) strong.add("主频偏高")
        if (loudHigh > 0.55f) strong.add("声音响")
        if (rising > 0.6f) strong.add("音高上挑")
        if (falling > 0.6f) strong.add("音高下滑")
        if (longTerm > 0.55f) strong.add("拖得较长")
        if (loudLow > 0.55f) strong.add("声音偏轻")
        if (hasFace && video.mouthActivity > 0.4f) strong.add("嘴部动作明显")
        if (hasFace && video.faceActivity > 0.4f) strong.add("表情活跃")
        val basis = if (strong.isEmpty()) "综合了节奏、音高和响度" else strong.take(4).joinToString("、")
        reasons.add("归类为「${emotion.label}」的主要依据：$basis")
        video.note?.let { reasons.add(it) }

        val evidence = evidenceScore(audio, video)
        return Interpretation(
            emotion = emotion,
            headline = headlineFor(emotion),
            subheadline = subheadlineFor(emotion),
            perMeowWords = words,
            reasonLines = reasons,
            evidenceScore = evidence,
            evidenceNote = "线索完整度由叫声段数/信噪比、猫脸命中率、口型同步合算（最高 100）。" +
                "它是“线索够不够多”，不是准确率，更不代表它真的在说这句。",
        )
    }

    private fun quiet(audio: AudioAnalysis, video: VideoAnalysis): Interpretation {
        val reasons = ArrayList<String>()
        audio.note?.let { reasons.add(it) }
        if (audio.peakDb > -80f) {
            reasons.add(
                "声音峰值 ${number(audio.peakDb)} dBFS，环境底噪 ${number(audio.noiseFloorDb)} dBFS，没有切出超过判定线的叫声"
            )
        }
        if (video.faceFrames > 0) {
            reasons.add("猫脸命中 ${(video.faceRate * 100).roundToInt()}% 帧，但这只说明看见了脸，没有声音线索可以翻译")
        } else {
            video.note?.let { reasons.add(it) }
        }
        val headline = when {
            audio.note?.contains("没有可用") == true || audio.note?.contains("没有可用的声音") == true ->
                "这段没有声音，再拍一次？"
            audio.note?.contains("太短") == true -> "太短了，再说一遍？"
            else -> "刚才没录上，再说一遍？"
        }
        return Interpretation(
            emotion = EmotionTendency.QUIET,
            headline = headline,
            subheadline = audio.note ?: "没有听到明显的猫叫",
            perMeowWords = emptyList(),
            reasonLines = reasons.ifEmpty { listOf("没有切出可用的叫声段") },
            evidenceScore = 0,
            evidenceNote = "没有可用的叫声线索，所以没有生成“翻译”。",
        )
    }

    private fun evidenceScore(audio: AudioAnalysis, video: VideoAnalysis): Int {
        val count = audio.meows.size
        if (count == 0) return 0
        val callScore = 10 + 6 * minOf(count, 4)
        val snr = Dsp.clamp01((audio.snrDb - 6f) / 24f) * 20f
        var score = callScore + snr.roundToInt()
        score += (video.faceRate.coerceIn(0f, 1f) * 26f).roundToInt()
        score += ((video.mouthSoundSync ?: 0f).coerceIn(0f, 1f) * 20f).roundToInt()
        return score.coerceIn(0, 100)
    }

    private fun headlineFor(emotion: EmotionTendency): String = when (emotion) {
        EmotionTendency.URGENT -> "喊你半天了，快过来！"
        EmotionTendency.DEMAND -> "到点了，快给我开饭。"
        EmotionTendency.COMPLAINT -> "你又不理我，我有点不高兴。"
        EmotionTendency.ALERT -> "那边有情况，我先盯着。"
        EmotionTendency.CURIOUS -> "嗯？这是什么声音？"
        EmotionTendency.ATTENTION -> "看我一眼行不行嘛。"
        EmotionTendency.AFFECTION -> "再陪我一会儿嘛。"
        EmotionTendency.QUIET -> "刚才没录上，再说一遍？"
        EmotionTendency.UNKNOWN -> "它好像有话想说，但我没听清。"
    }

    private fun subheadlineFor(emotion: EmotionTendency): String = when (emotion) {
        EmotionTendency.URGENT -> "连续短促的叫声，像是急着叫你过去。"
        EmotionTendency.DEMAND -> "节奏规整地重复了几声，像在按时讨要什么。"
        EmotionTendency.COMPLAINT -> "音高往下走、叫声拖长，像有点小情绪。"
        EmotionTendency.ALERT -> "音调偏高、短促，像在警惕周围的动静。"
        EmotionTendency.CURIOUS -> "音高上挑、节奏偏慢，像听到了新鲜事。"
        EmotionTendency.ATTENTION -> "叫声不多，像在求你看它一眼。"
        EmotionTendency.AFFECTION -> "声音偏低、拖得较长，像在撒娇。"
        EmotionTendency.QUIET -> "没有听到明显的猫叫。"
        EmotionTendency.UNKNOWN -> "线索互相打架，只能先给个不靠谱的猜测。"
    }

    /** 单个特征序列对序号的斜率，再除以均值，得到“每声变化百分之多少”。 */
    private fun normalizedSlope(values: List<Float>): Float {
        if (values.size < 2) return 0f
        val n = values.size
        val xMean = (n - 1) / 2f
        val yMean = values.average().toFloat()
        var numerator = 0f
        var denominator = 0f
        for (i in values.indices) {
            val dx = i - xMean
            numerator += dx * (values[i] - yMean)
            denominator += dx * dx
        }
        if (denominator <= 0f || yMean <= 1f) return 0f
        return (numerator / denominator) / yMean
    }

    private fun seconds(ms: Float): String = String.format(Locale.US, "%.2f", ms / 1000f)

    private fun number(value: Float): String = String.format(Locale.US, "%.1f", value)
}
