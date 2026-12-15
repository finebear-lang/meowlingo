package com.meowlingo.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meowlingo.app.analysis.AnalysisPipeline
import com.meowlingo.app.analysis.AnalysisProgress
import com.meowlingo.app.analysis.CatReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
fun AnalyzingScreen(
    uri: Uri,
    sourceLabel: String,
    onDone: (CatReport) -> Unit,
    onError: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val colors = LocalMeowColors.current
    val context = LocalContext.current
    val progressFlow = remember(uri) {
        MutableStateFlow(AnalysisProgress(0, 0, "读取视频"))
    }
    val progress by progressFlow.collectAsState()
    val currentOnDone by rememberUpdatedState(onDone)
    val currentOnError by rememberUpdatedState(onError)

    LaunchedEffect(uri) {
        try {
            val report = AnalysisPipeline.analyze(
                context = context,
                uri = uri,
                sourceLabel = sourceLabel,
                onProgress = { progressFlow.value = it },
            )
            currentOnDone(report)
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            currentOnError("分析失败：${t.message ?: t.javaClass.simpleName}")
        }
    }

    BackHandler(onBack = onCancel)

    AnalyzingContent(progress = progress, onCancel = onCancel)
}

@Composable
fun AnalyzingContent(progress: AnalysisProgress, onCancel: () -> Unit) {
    val colors = LocalMeowColors.current
    val pulse by rememberInfiniteTransition(label = "decode-pulse").animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "decode-pulse-alpha",
    )

    val stageLabels = listOf(
        "解码音轨",
        "提取声纹与叫声",
        "抽帧定位猫脸",
        "分析表情与嘴型",
        "匹配叫法规则",
    )

    HudBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 18.dp)
        ) {
            MeowTopBar(
                title = "本地分析",
                subtitle = "ON-DEVICE · NO UPLOAD",
                onBack = onCancel,
            )
            Spacer(Modifier.weight(0.35f))
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val animated by animateFloatAsState(
                    targetValue = progress.percent / 100f,
                    animationSpec = tween(durationMillis = 420),
                    label = "decode-progress",
                )
                DecodeRing(
                    fraction = animated,
                    percent = progress.percent,
                    pulse = pulse,
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "猫语解码中",
                    style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
                    color = colors.Text,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = progress.label,
                    style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                    color = colors.Cyan,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "只在本机处理 · 不上传",
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    color = colors.TextFaint,
                )
            }
            Spacer(Modifier.weight(0.35f))
            HudCard(Modifier.fillMaxWidth(), padding = 16.dp) {
                stageLabels.forEachIndexed { index, label ->
                    val done = progress.stage > index || progress.percent >= 100
                    val active = progress.stage == index && !done
                    val activeColor = if (done) colors.Cyan else if (active) colors.Text else colors.TextFaint
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(
                                    when {
                                        done -> colors.Cyan.copy(alpha = 0.14f)
                                        active -> colors.Cyan.copy(alpha = 0.16f)
                                        else -> colors.Line.copy(alpha = 0.5f)
                                    },
                                    CircleShape,
                                )
                                .border(
                                    1.dp,
                                    when {
                                        done -> colors.Cyan.copy(alpha = 0.5f)
                                        active -> colors.Cyan.copy(alpha = 0.55f)
                                        else -> colors.Line
                                    },
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (done) "✓" else (index + 1).toString(),
                                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                color = if (done || active) colors.Cyan else colors.TextFaint,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = label,
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                            color = activeColor,
                        )
                        Spacer(Modifier.weight(1f))
                        if (active) {
                            Box(
                                Modifier
                                    .size(6.dp)
                                    .background(colors.Cyan.copy(alpha = pulse), CircleShape)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "先听叫声，再看猫脸和嘴型，最后才选文案。\n最多读取前 15 秒。",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = colors.TextFaint,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DecodeRing(
    fraction: Float,
    percent: Int,
    pulse: Float,
) {
    val colors = LocalMeowColors.current
    Box(
        modifier = Modifier.size(212.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 9.dp.toPx()
            val inset = stroke / 2f
            val radius = ((size.minDimension - stroke) / 2f - 22.dp.toPx()).coerceAtLeast(1f)
            // 外圈刻度
            for (i in 0 until 72) {
                val angle = Math.toRadians(i * 5.0 - 90.0)
                val long = i % 6 == 0
                val r0 = radius + 10.dp.toPx()
                val r1 = radius + if (long) 18.dp.toPx() else 14.dp.toPx()
                drawLine(
                    color = if (long) colors.LineBright else colors.Line.copy(alpha = 0.65f),
                    start = Offset(
                        center.x + kotlin.math.cos(angle).toFloat() * r0,
                        center.y + kotlin.math.sin(angle).toFloat() * r0,
                    ),
                    end = Offset(
                        center.x + kotlin.math.cos(angle).toFloat() * r1,
                        center.y + kotlin.math.sin(angle).toFloat() * r1,
                    ),
                    strokeWidth = 1.2.dp.toPx(),
                )
            }
            drawCircle(
                color = colors.Line.copy(alpha = 0.8f),
                radius = radius,
                style = Stroke(width = stroke),
            )
            drawArc(
                color = colors.Cyan,
                startAngle = -90f,
                sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            // 内圈脉冲
            drawCircle(
                color = colors.Cyan.copy(alpha = 0.06f + 0.08f * pulse),
                radius = radius * 0.74f,
            )
            drawCircle(
                color = colors.Cyan.copy(alpha = 0.18f + 0.12f * pulse),
                radius = radius * 0.74f,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$percent%",
                style = androidx.compose.material3.MaterialTheme.typography.displayLarge.copy(
                    fontSize = 54.sp,
                    lineHeight = 58.sp,
                ),
                color = colors.Text,
            )
            Text(
                text = "DECODED",
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = colors.Cyan,
            )
        }
    }
}
