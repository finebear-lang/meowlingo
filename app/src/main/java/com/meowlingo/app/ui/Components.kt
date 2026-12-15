package com.meowlingo.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import com.meowlingo.app.analysis.Spectrogram
import kotlin.math.max
import kotlin.math.roundToInt

object Copy {
    const val DISCLAIMER =
        "本应用是娱乐向实验。所谓“猫语翻译”只是根据声音和画面特征按规则猜测，" +
            "不是真正的猫语翻译，不代表能翻译准确，也不是科学结论。" +
            "请不要用它判断猫的健康、情绪或安全。所有分析都在本机完成，视频不会上传。"
    const val METHOD =
        "声音：RMS 包络切出叫声段，再算基频、音高变化、响度和频谱质心。" +
            "画面：8 帧/秒抽帧，用 OpenCV Haar 猫脸级联定位猫脸，" +
            "再看脸部/眼周/嘴部的帧间像素变化，并与声音包络做相关性。" +
            "最后按固定规则选一句“翻译”。不是大模型，没有云端推理。"
}

@Composable
fun HudCard(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    background: Color = LocalMeowColors.current.Panel.copy(alpha = 0.92f),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalMeowColors.current
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(colors.PanelHigh.copy(alpha = 0.94f), background)))
            .border(1.dp, colors.Line, shape)
            .padding(padding),
        content = content,
    )
}

@Composable
fun SectionHeader(
    index: String,
    title: String,
    english: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMeowColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = index,
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = colors.Cyan,
        )
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .width(18.dp)
                .height(1.dp)
                .background(colors.CyanDim)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
            color = colors.Text,
        )
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .height(1.dp)
                .weight(1f)
                .background(colors.Line)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = english,
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = colors.TextFaint,
        )
    }
}

@Composable
fun Pill(
    text: String,
    tint: Color = LocalMeowColors.current.Cyan,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMeowColors.current
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .clip(shape)
            .background(tint.copy(alpha = 0.10f))
            .border(1.dp, tint.copy(alpha = 0.38f), shape)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = tint,
        )
    }
}

@Composable
fun MetricBar(
    label: String,
    fraction: Float,
    valueText: String,
    color: Color = LocalMeowColors.current.Cyan,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMeowColors.current
    val value = fraction.coerceIn(0f, 1f)
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = colors.TextDim,
            )
            Spacer(Modifier.weight(1f))
            Text(
                valueText,
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = colors.Text,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(colors.Line)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(value)
                    .fillMaxHeight()
                    .background(color)
            )
        }
    }
}

@Composable
fun ScoreRing(
    score: Int,
    label: String,
    modifier: Modifier = Modifier,
    color: Color = LocalMeowColors.current.Cyan,
) {
    val colors = LocalMeowColors.current
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 7.dp.toPx()
            val inset = stroke / 2f
            drawArc(
                color = colors.Line,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * score.coerceIn(0, 100) / 100f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = score.toString(),
                style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
                color = colors.Text,
            )
            Text(
                text = label,
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = colors.TextDim,
            )
        }
    }
}

@Composable
fun Waveform(
    waveform: FloatArray,
    segments: List<Pair<Float, Float>>,
    modifier: Modifier = Modifier,
    color: Color = LocalMeowColors.current.Cyan,
) {
    val colors = LocalMeowColors.current
    Canvas(modifier) {
        val paintH = size.height
        if (paintH <= 0f) return@Canvas
        // 叫声段用淡琥珀色底标出来
        for ((start, end) in segments) {
            val x0 = (start.coerceIn(0f, 1f) * size.width)
            val x1 = (end.coerceIn(0f, 1f) * size.width)
            if (x1 > x0) {
                drawRect(
                    color = colors.Amber.copy(alpha = 0.08f),
                    topLeft = Offset(x0, 0f),
                    size = Size(x1 - x0, paintH),
                )
            }
        }
        drawLine(
            color = colors.Line.copy(alpha = 0.7f),
            start = Offset(0f, paintH / 2f),
            end = Offset(size.width, paintH / 2f),
            strokeWidth = 1f,
        )
        if (waveform.isEmpty()) return@Canvas
        val barWidth = size.width / waveform.size
        waveform.forEachIndexed { index, raw ->
            val amp = raw.coerceIn(0f, 1f)
            val x = (index + 0.5f) * barWidth
            val half = amp * paintH * 0.46f
            drawLine(
                color = color.copy(alpha = 0.30f + 0.70f * amp),
                start = Offset(x, paintH / 2f - half),
                end = Offset(x, paintH / 2f + half),
                strokeWidth = max(1f, barWidth * 0.62f),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun SpectrogramImage(
    spectrogram: Spectrogram?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMeowColors.current
    val image: ImageBitmap? = remember(spectrogram) { spectrogram?.toImageBitmap() }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.BgDeep),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = "叫声频谱图",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
            )
        } else {
            Text(
                text = "这段没有可用的频谱",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = colors.TextFaint,
            )
        }
    }
}

@Composable
fun SyncChart(
    mouth: FloatArray,
    audio: FloatArray,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMeowColors.current
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val gridColor = colors.Line.copy(alpha = 0.55f)
        for (row in 1..3) {
            val y = h * row / 4f
            drawLine(gridColor, Offset(0f, y), Offset(w, y), 1f)
        }
        fun plot(series: FloatArray, color: Color) {
            if (series.size < 2) return
            val path = Path()
            val n = series.size
            series.forEachIndexed { i, raw ->
                val x = w * i / (n - 1).toFloat()
                val y = h - (raw.coerceIn(0f, 1f) * 0.86f + 0.07f) * h
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        plot(audio, colors.Cyan.copy(alpha = 0.82f))
        plot(mouth, colors.Amber.copy(alpha = 0.95f))
    }
}

@Composable
fun DisclaimerCard(modifier: Modifier = Modifier, compact: Boolean = false) {
    val colors = LocalMeowColors.current
    HudCard(
        modifier = modifier,
        padding = if (compact) 14.dp else 18.dp,
        background = colors.DisclaimerBg,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.Amber.copy(alpha = 0.14f))
                    .border(1.dp, colors.Amber.copy(alpha = 0.5f), RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "!",
                    style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                    color = colors.Amber,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "免责声明",
                    style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                    color = colors.Amber,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = Copy.DISCLAIMER,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = colors.TextDim,
                )
            }
        }
    }
}

@Composable
fun MeowTopBar(
    title: String,
    subtitle: String?,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LocalMeowColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = colors.Text,
                )
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                color = colors.Text,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    color = colors.TextFaint,
                )
            }
        }
        if (trailing != null) trailing()
        Spacer(Modifier.width(10.dp))
    }
}

@Composable
fun PrimaryAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalMeowColors.current
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp),
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.Cyan,
            contentColor = colors.BgDeep,
            disabledContainerColor = colors.CyanDim,
            disabledContentColor = colors.TextFaint,
        ),
    ) {
        Text(text = text, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SecondaryAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val colors = LocalMeowColors.current
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.LineBright),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.Text),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = colors.Cyan, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text)
    }
}

@Composable
fun LabelValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = LocalMeowColors.current.Text,
) {
    val colors = LocalMeowColors.current
    Column(modifier) {
        Text(
            text = label,
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = colors.TextFaint,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
            color = valueColor,
        )
    }
}

@Composable
fun WordsRow(
    words: List<String>,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMeowColors.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        words.forEachIndexed { index, word ->
            if (index > 0) {
                Text(
                    text = "·",
                    color = colors.TextFaint,
                    style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                )
            }
            Text(
                text = word,
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                color = colors.Amber,
            )
        }
    }
}

fun percentText(value: Float): String = "${(value * 100f).roundToInt()}%"

private fun Spectrogram.toImageBitmap(): ImageBitmap? {
    if (width <= 0 || height <= 0 || values.size < width * height) return null
    val palette = buildPalette()
    val pixels = IntArray(width * height)
    for (i in pixels.indices) {
        pixels[i] = palette[(values[i].coerceIn(0f, 1f) * 511f).roundToInt()]
    }
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    return bitmap.asImageBitmap()
}

private fun buildPalette(): IntArray {
    val stops = arrayOf(
        0.00f to intArrayOf(3, 7, 13),
        0.30f to intArrayOf(5, 29, 44),
        0.54f to intArrayOf(17, 78, 98),
        0.74f to intArrayOf(40, 148, 164),
        0.86f to intArrayOf(91, 231, 235),
        0.95f to intArrayOf(255, 198, 90),
        1.00f to intArrayOf(255, 244, 210),
    )
    val palette = IntArray(512)
    for (i in 0 until 512) {
        val t = i / 511f
        var left = stops.first()
        var right = stops.last()
        for (j in 0 until stops.size - 1) {
            if (t >= stops[j].first && t <= stops[j + 1].first) {
                left = stops[j]
                right = stops[j + 1]
                break
            }
        }
        val span = (right.first - left.first).coerceAtLeast(1e-5f)
        val k = ((t - left.first) / span).coerceIn(0f, 1f)
        val r = (left.second[0] + (right.second[0] - left.second[0]) * k).roundToInt()
        val g = (left.second[1] + (right.second[1] - left.second[1]) * k).roundToInt()
        val b = (left.second[2] + (right.second[2] - left.second[2]) * k).roundToInt()
        palette[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
    return palette
}
