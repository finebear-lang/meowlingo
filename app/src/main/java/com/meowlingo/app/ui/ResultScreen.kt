package com.meowlingo.app.ui

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.meowlingo.app.analysis.CatReport
import com.meowlingo.app.analysis.MeowEvent
import com.meowlingo.app.analysis.VideoAnalysis
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 结果页。所有“翻译”都只是 [com.meowlingo.app.analysis.Interpreter] 的规则输出；
 * 页面最底部永远有免责声明。
 */
@Composable
fun ResultScreen(
    report: CatReport,
    onRetake: () -> Unit,
    initialScroll: Int = 0,
) {
    val colors = LocalMeowColors.current
    val audio = report.audio
    val video = report.video
    val interp = report.interpretation
    val meows = audio.meows
    val scroll = rememberScrollState(initial = initialScroll)

    HudBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
        ) {
            MeowTopBar(
                title = "解码报告",
                subtitle = "MEOWLINGO REPORT · LOCAL",
                onBack = onRetake,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scroll)
                    .padding(horizontal = 18.dp)
            ) {
                Spacer(Modifier.height(4.dp))
                ResultHero(
                    report = report,
                    meows = meows,
                    words = interp.perMeowWords,
                )
                Spacer(Modifier.height(14.dp))

                if (meows.isNotEmpty()) {
                    MeowCompareCard(meows, interp.perMeowWords)
                    Spacer(Modifier.height(14.dp))
                }

                HudCard(Modifier.fillMaxWidth()) {
                    SectionHeader("01", "声纹线索", "VOICEPRINT")
                    Spacer(Modifier.height(14.dp))
                    AudioEvidence(audio, meows)
                }
                Spacer(Modifier.height(14.dp))

                HudCard(Modifier.fillMaxWidth()) {
                    SectionHeader("02", "表情与嘴型", "FACE & MOUTH")
                    Spacer(Modifier.height(14.dp))
                    FaceEvidence(video)
                }
                Spacer(Modifier.height(14.dp))

                HudCard(Modifier.fillMaxWidth()) {
                    SectionHeader("03", "这是怎么判的", "WHY")
                    Spacer(Modifier.height(12.dp))
                    interp.reasonLines.forEach { line ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                Modifier
                                    .padding(top = 6.dp)
                                    .size(5.dp)
                                    .background(colors.Cyan, RoundedCornerShape(50))
                            )
                            Spacer(Modifier.width(9.dp))
                            Text(
                                text = line,
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                color = colors.TextDim,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = interp.evidenceNote,
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = colors.TextFaint,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.Cyan.copy(alpha = 0.05f))
                            .border(1.dp, colors.Cyan.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))

                HudCard(Modifier.fillMaxWidth()) {
                    SectionHeader("04", "方法与边界", "METHOD")
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = Copy.METHOD,
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = colors.TextDim,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "“线索完整度”只表示这次有多少可用的声音/画面证据，不是准确率。" +
                            "同一段视频会得到同样的文案；换一只猫、换一个场景，结论可能完全不同。",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = colors.TextFaint,
                    )
                }
                Spacer(Modifier.height(16.dp))

                PrimaryAction(
                    text = "再拍一段",
                    onClick = onRetake,
                )
                Spacer(Modifier.height(14.dp))

                DisclaimerCard(Modifier.fillMaxWidth())
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun ResultHero(
    report: CatReport,
    meows: List<MeowEvent>,
    words: List<String>,
) {
    val colors = LocalMeowColors.current
    val interp = report.interpretation
    HudCard(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Pill("翻译结果")
                    Pill("仅供娱乐", tint = colors.Amber)
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = interp.headline,
                    style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
                    color = colors.Text,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = interp.subheadline,
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    color = colors.TextDim,
                )
            }
            Spacer(Modifier.width(8.dp))
            ScoreRing(
                score = interp.evidenceScore,
                label = "线索",
                modifier = Modifier.size(100.dp),
                color = if (interp.evidenceScore >= 60) colors.Cyan else colors.Amber,
            )
        }
        if (words.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = "猫语转写",
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = colors.TextFaint,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val text = words.joinToString(prefix = "「", postfix = "」", separator = " · ")
                Text(
                    text = text,
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                    color = colors.Amber,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = report.sourceLabel,
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = colors.Cyan,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "·",
                color = colors.TextFaint,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "分析 ${seconds(report.durationMs)} 秒",
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = colors.TextDim,
            )
            if (report.video.durationMs > 15_000) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "· 只取前 15 秒",
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    color = colors.Amber,
                )
            }
            Spacer(Modifier.weight(1f))
            if (meows.isNotEmpty()) {
                Text(
                    text = "切出 ${meows.size} 声",
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    color = colors.TextFaint,
                )
            }
        }
    }
}

@Composable
private fun MeowCompareCard(meows: List<MeowEvent>, words: List<String>) {
    val colors = LocalMeowColors.current
    HudCard(Modifier.fillMaxWidth()) {
        SectionHeader("A", "逐声对比", "CALL BY CALL")
        Spacer(Modifier.height(12.dp))
        Text(
            text = "每一行是单独切出来的一声；词也是按时长和音高走势填的，不是识别结果。",
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = colors.TextFaint,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            meows.forEach { meow ->
                MeowChip(meow, words.getOrNull(meow.index) ?: "喵")
            }
        }
    }
}

@Composable
private fun MeowChip(meow: MeowEvent, word: String) {
    val colors = LocalMeowColors.current
    val duration = String.format(Locale.US, "%.2f s", meow.durationMs / 1000f)
    val pitch = if (meow.meanPitchHz > 0f) "${meow.meanPitchHz.roundToInt()} Hz" else "音高 —"
    Column(
        modifier = Modifier
            .width(102.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.BgDeep.copy(alpha = 0.75f))
            .border(1.dp, colors.Line, RoundedCornerShape(16.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = String.format(Locale.US, "%02d", meow.index + 1),
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = colors.Cyan,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = duration,
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = colors.TextFaint,
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = word.ifEmpty { "喵" },
            style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
            color = colors.Amber,
        )
        Spacer(Modifier.height(6.dp))
        Waveform(
            waveform = meow.waveform,
            segments = emptyList(),
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
            color = colors.Amber.copy(alpha = 0.85f),
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = pitch,
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = colors.TextFaint,
        )
    }
}

@Composable
private fun AudioEvidence(
    audio: com.meowlingo.app.analysis.AudioAnalysis,
    meows: List<MeowEvent>,
) {
    val colors = LocalMeowColors.current
    val meanDuration = if (meows.isEmpty()) 0f else meows.map { it.durationMs }.average().toFloat()
    val gaps = meows.zipWithNext { a, b -> (b.startMs - a.endMs).coerceAtLeast(0) }
    val meanGap = if (gaps.isEmpty()) 0f else gaps.average().toFloat()

    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        LabelValue(
            label = "切出叫声",
            value = "${meows.size} 段",
            modifier = Modifier.weight(1f),
        )
        LabelValue(
            label = "平均主频",
            value = if (audio.meanPitchHz > 0f) "${audio.meanPitchHz.roundToInt()} Hz" else "—",
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        LabelValue(
            label = "平均单声",
            value = if (meows.isEmpty()) "—" else "${seconds(meanDuration)} 秒",
            modifier = Modifier.weight(1f),
        )
        LabelValue(
            label = "平均间隔",
            value = if (meows.size < 2) "—" else "${seconds(meanGap)} 秒",
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(14.dp))
    val segments = meows.map { meow ->
        val total = audio.durationMs.coerceAtLeast(1).toFloat()
        (meow.startMs / total) to (meow.endMs / total)
    }
    Waveform(
        waveform = audio.waveformPreview,
        segments = segments,
        modifier = Modifier
            .fillMaxWidth()
            .height(78.dp),
    )
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "波形",
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = colors.TextFaint,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "琥珀色底 = 切出的叫声段",
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = colors.Amber.copy(alpha = 0.85f),
        )
    }
    Spacer(Modifier.height(14.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "频谱 60 Hz – 8 kHz",
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = colors.TextFaint,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "时间 →",
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = colors.TextFaint,
        )
    }
    Spacer(Modifier.height(6.dp))
    SpectrogramImage(
        spectrogram = audio.spectrogram,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(3.1f),
    )
    if (audio.note != null) {
        Spacer(Modifier.height(10.dp))
        Text(
            text = audio.note,
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = colors.Amber,
        )
    }
    Spacer(Modifier.height(10.dp))
    Text(
        text = "峰值 ${String.format(Locale.US, "%.1f", audio.peakDb)} dBFS · " +
            "底噪 ${String.format(Locale.US, "%.1f", audio.noiseFloorDb)} dBFS · " +
            "信噪比 ${String.format(Locale.US, "%.1f", audio.snrDb)} dB",
        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
        color = colors.TextFaint,
    )
}

@Composable
private fun FaceEvidence(video: VideoAnalysis) {
    val colors = LocalMeowColors.current
    val faceImage: ImageBitmap? = remember(video.thumbnail, video.thumbnailFace) {
        video.thumbnail?.let { bitmap ->
            val face = video.thumbnailFace
            if (face == null || video.faceFrames == 0) {
                null
            } else {
                cropBitmap(bitmap, face)?.asImageBitmap()
            }
        }
    }
    val frameImage: ImageBitmap? = remember(video.thumbnail) {
        video.thumbnail?.asImageBitmap()
    }

    if (video.faceFrames == 0 || video.thumbnailFace == null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.BgDeep),
            contentAlignment = Alignment.Center,
        ) {
            if (frameImage != null) {
                Image(
                    bitmap = frameImage,
                    contentDescription = "视频画面",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Text(
                    text = "没有可展示的画面",
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = colors.TextFaint,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = video.note ?: "没检测到清晰猫脸，这次表情与嘴型没有参与打分，结果主要来自声音。",
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = colors.Amber,
        )
        if (video.framesSampled > 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "画面抽了 ${video.framesSampled} 帧；没有可用的猫脸证据。",
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = colors.TextFaint,
            )
        }
        return
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(220.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.BgDeep),
        ) {
            if (faceImage != null) {
                Image(
                    bitmap = faceImage,
                    contentDescription = "猫脸画面",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                FaceRoiOverlay(Modifier.fillMaxSize())
            } else {
                Text(
                    text = "猫脸画面帧不可用",
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = colors.TextFaint,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(colors.Cyan, RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(5.dp))
        Text(
            text = "眼周",
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = colors.TextDim,
        )
        Spacer(Modifier.width(14.dp))
        Box(Modifier.size(8.dp).background(colors.Amber, RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(5.dp))
        Text(
            text = "嘴部",
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = colors.TextDim,
        )
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricBar(
            label = "嘴部动作",
            fraction = video.mouthActivity,
            valueText = percentText(video.mouthActivity),
            color = colors.Amber,
            modifier = Modifier.weight(1f),
        )
        MetricBar(
            label = "表情活动",
            fraction = video.faceActivity,
            valueText = percentText(video.faceActivity),
            color = colors.Cyan,
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricBar(
            label = "眼周活动",
            fraction = video.eyeActivity,
            valueText = percentText(video.eyeActivity),
            color = colors.Cyan.copy(alpha = 0.75f),
            modifier = Modifier.weight(1f),
        )
        MetricBar(
            label = "头部稳定",
            fraction = video.headSteadiness,
            valueText = percentText(video.headSteadiness),
            color = colors.Green.copy(alpha = 0.8f),
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(10.dp))
    MetricBar(
        label = "口型-声音同步",
        fraction = video.mouthSoundSync ?: 0f,
        valueText = video.mouthSoundSync?.let { String.format(Locale.US, "%.2f", it) } ?: "样本不足",
        color = colors.Cyan,
    )
    Spacer(Modifier.height(14.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "声音包络 / 嘴部动作",
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = colors.TextFaint,
        )
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(8.dp).background(colors.Cyan, RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(4.dp))
        Text("声音", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = colors.TextDim)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(8.dp).background(colors.Amber, RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(4.dp))
        Text("嘴部", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = colors.TextDim)
    }
    Spacer(Modifier.height(6.dp))
    SyncChart(
        mouth = video.mouthSeries,
        audio = video.audioSeries,
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.BgDeep.copy(alpha = 0.6f))
            .padding(8.dp),
    )
    Spacer(Modifier.height(10.dp))
    Text(
        text = "猫脸命中 ${percentText(video.faceRate)} 帧（${video.faceFrames}/${video.framesSampled}）；" +
            "动作强度是同一段视频里的相对值，不是表情识别结论。" +
            (video.note?.let { " $it" } ?: ""),
        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
        color = colors.TextFaint,
    )
}

@Composable
private fun FaceRoiOverlay(modifier: Modifier = Modifier) {
    val colors = LocalMeowColors.current
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(
            color = colors.Cyan.copy(alpha = 0.70f),
            topLeft = Offset(w * 14f / 96f, h * 18f / 96f),
            size = Size(w * 68f / 96f, h * 20f / 96f),
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
        )
        drawRect(
            color = colors.Amber.copy(alpha = 0.95f),
            topLeft = Offset(w * 28f / 96f, h * 58f / 96f),
            size = Size(w * 40f / 96f, h * 34f / 96f),
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

private fun cropBitmap(bitmap: Bitmap, face: RectF): Bitmap? {
    val left = (face.left * bitmap.width).roundToInt().coerceIn(0, bitmap.width - 1)
    val top = (face.top * bitmap.height).roundToInt().coerceIn(0, bitmap.height - 1)
    val right = (face.right * bitmap.width).roundToInt().coerceIn(left + 1, bitmap.width)
    val bottom = (face.bottom * bitmap.height).roundToInt().coerceIn(top + 1, bitmap.height)
    val width = right - left
    val height = bottom - top
    if (width <= 0 || height <= 0) return null
    return runCatching { Bitmap.createBitmap(bitmap, left, top, width, height) }.getOrNull()
}

private fun seconds(ms: Number): String = String.format(Locale.US, "%.1f", ms.toFloat() / 1000f)
