package com.meowlingo.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

private val CareCoral = Color(0xFFFC6E5A)
private val CareCoralLight = Color(0xFFFF826D)
private val CareCream = Color(0xFFFFF4D9)
private val CareCreamDeep = Color(0xFFF3E0B3)
private val CarePink = Color(0xFFF38A8F)
private val CareBlush = Color(0xFFF6A0A1)
private val CareOutline = Color(0xFF3D3938)
private val CareOrange = Color(0xFFF59D3B)
private val CareWhite = Color(0xFFFFFCF6)
private val CareMouth = Color(0xFF422C3E)
private val CareTongue = Color(0xFFE75E6A)
private val CareShadow = Color(0xFFA73732)
private val CareGold = Color(0xFFFFE9C2)

private const val CYCLE_SECONDS = 9f

@Composable
fun CatCareAnimation(modifier: Modifier = Modifier) {
    val phase by rememberInfiniteTransition(label = "cat-care").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (CYCLE_SECONDS * 1000).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "cat-care-phase",
    )
    CatCareScene(seconds = phase * CYCLE_SECONDS, modifier = modifier)
}

/** 固定时间点，给截图回归用；动画走 [CatCareAnimation]。 */
@Composable
fun CatCareScene(seconds: Float, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier.semantics {
            contentDescription = "一只奶油色小猫在打滚，然后坐下来舔自己的爪子"
        }
    ) {
        drawCareScene(seconds)
    }
}

private fun DrawScope.drawCareScene(seconds: Float) {
    val w = size.width
    val h = size.height
    val t = seconds

    drawRect(Brush.linearGradient(listOf(CareCoralLight, CareCoral), end = Offset(0f, h)))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
            center = Offset(w * 0.18f, h * 0.12f),
            radius = w * 0.55f,
        ),
        radius = w * 0.55f,
        center = Offset(w * 0.18f, h * 0.12f),
    )

    val u = min(w, h) * 0.70f
    val catCenterX = w * 0.43f
    val bob = sin(t * 2.1f) * 0.004f * h

    // 打滚：1.1s 开始，1.8s 内翻一整圈。
    val spin = smoothStep01((t - 1.1f) / 1.8f)
    val hop = sin(spin * PI).toFloat()
    val rotation = spin * 360f
    val lift = hop * h * 0.075f
    val scale = 1f - hop * 0.08f

    // 舔毛：3.2s 抬爪，6.6s 放下；舌头来回舔。
    val pawUp = window(t, 3.2f, 3.55f, 6.6f, 6.95f)
    val tongue = if (pawUp > 0.55f) {
        0.35f + 0.65f * abs(sin((t - 3.2f) * 8.0f)).toFloat()
    } else {
        0.0f
    }

    // 地面影子
    val shadowWidth = u * (0.62f + hop * 0.16f)
    drawOval(
        color = CareShadow.copy(alpha = 0.22f - hop * 0.05f),
        topLeft = Offset(catCenterX - shadowWidth / 2f, h * 0.85f),
        size = Size(shadowWidth, u * 0.11f),
    )

    // 装饰星点
    drawSparkle(Offset(w * 0.14f, h * 0.30f), u * 0.035f, 0.45f + 0.35f * sin(t * 2.6f), 0.55f)
    drawSparkle(Offset(w * 0.22f, h * 0.73f), u * 0.025f, 0.55f + 0.30f * sin(t * 3.1f + 1.2f), 0.65f)
    drawSparkle(Offset(w * 0.70f, h * 0.68f), u * 0.030f, 0.50f + 0.35f * sin(t * 2.2f + 2.1f), 0.50f)

    // 小猫（整只猫做 360° 翻滚和抬爪舔毛）
    val catCenter = Offset(catCenterX, h * 0.59f - bob - lift)
    withTransform({
        rotate(degrees = rotation, pivot = catCenter)
        scale(scaleX = scale, scaleY = scale, pivot = catCenter)
    }) {
        drawSittingCat(
            center = catCenter,
            unit = u,
            pawUp = pawUp,
            tongue = tongue,
            time = t,
        )
    }

    // 图标里的白色气泡和橙色声波，一直飘在右上角
    drawSpeechBubble(
        center = Offset(w * 0.80f, h * 0.25f - sin(t * 1.7f) * h * 0.010f),
        width = w * 0.27f,
        time = t,
        alpha = 1f - hop * 0.25f,
    )

    // 舔毛时冒出一颗小爱心
    if (pawUp > 0.6f) {
        drawHeart(
            center = Offset(w * 0.64f, h * 0.39f - (pawUp - 0.6f) * h * 0.08f),
            size = u * 0.085f,
            alpha = ((pawUp - 0.6f) / 0.4f).coerceIn(0f, 1f),
        )
    }
}

private fun DrawScope.drawSittingCat(
    center: Offset,
    unit: Float,
    pawUp: Float,
    tongue: Float,
    time: Float,
) {
    val u = unit
    val stroke = u * 0.022f
    val outline = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

    // 尾巴
    val sway = sin(time * 2.0f).toFloat() * u * 0.035f
    val tail = Path().apply {
        moveTo(center.x + u * 0.14f, center.y + u * 0.14f)
        cubicTo(
            center.x + u * 0.37f, center.y + u * 0.24f,
            center.x + u * 0.38f + sway, center.y - u * 0.04f,
            center.x + u * 0.24f + sway, center.y - u * 0.15f,
        )
    }
    drawPath(tail, CareOutline, style = Stroke(width = u * 0.060f, cap = StrokeCap.Round))
    drawPath(tail, CareCream, style = Stroke(width = u * 0.034f, cap = StrokeCap.Round))

    // 身体
    val bodyTopLeft = Offset(center.x - u * 0.20f, center.y - u * 0.02f)
    val bodySize = Size(u * 0.40f, u * 0.48f)
    drawOval(CareCream, bodyTopLeft, bodySize)
    drawOval(CareOutline, bodyTopLeft, bodySize, style = outline)
    // 肚皮浅色阴影
    drawOval(
        CareCreamDeep.copy(alpha = 0.55f),
        topLeft = Offset(center.x - u * 0.13f, center.y + u * 0.12f),
        size = Size(u * 0.26f, u * 0.31f),
    )

    // 落地的前爪
    drawOval(
        CareCream,
        topLeft = Offset(center.x - u * 0.15f, center.y + u * 0.38f),
        size = Size(u * 0.13f, u * 0.09f),
    )
    drawOval(
        CareOutline,
        topLeft = Offset(center.x - u * 0.15f, center.y + u * 0.38f),
        size = Size(u * 0.13f, u * 0.09f),
        style = Stroke(width = stroke * 0.8f),
    )
    drawOval(
        CareCream,
        topLeft = Offset(center.x + u * 0.02f, center.y + u * 0.38f),
        size = Size(u * 0.13f, u * 0.09f),
    )
    drawOval(
        CareOutline,
        topLeft = Offset(center.x + u * 0.02f, center.y + u * 0.38f),
        size = Size(u * 0.13f, u * 0.09f),
        style = Stroke(width = stroke * 0.8f),
    )

    // 头
    val headCenter = Offset(center.x, center.y - u * 0.28f)
    val headRadius = u * 0.21f

    // 耳朵（画在头前面，头会盖住下半截）
    for (left in listOf(true, false)) {
        val sign = if (left) -1f else 1f
        val ear = Path().apply {
            moveTo(headCenter.x + sign * headRadius * 0.82f, headCenter.y - headRadius * 0.28f)
            lineTo(headCenter.x + sign * headRadius * 1.00f, headCenter.y - headRadius * 1.30f)
            lineTo(headCenter.x + sign * headRadius * 0.06f, headCenter.y - headRadius * 0.85f)
            close()
        }
        drawPath(ear, CareCream)
        drawPath(ear, CareOutline, style = outline)
        val inner = Path().apply {
            moveTo(headCenter.x + sign * headRadius * 0.66f, headCenter.y - headRadius * 0.48f)
            lineTo(headCenter.x + sign * headRadius * 0.88f, headCenter.y - headRadius * 1.08f)
            lineTo(headCenter.x + sign * headRadius * 0.27f, headCenter.y - headRadius * 0.80f)
            close()
        }
        drawPath(inner, CarePink)
    }

    // 猫头
    drawCircle(CareCream, radius = headRadius, center = headCenter)
    drawCircle(CareOutline, radius = headRadius, center = headCenter, style = outline)

    // 腮红
    drawOval(
        CareBlush.copy(alpha = 0.9f),
        topLeft = Offset(headCenter.x - headRadius * 0.95f, headCenter.y + headRadius * 0.20f),
        size = Size(headRadius * 0.48f, headRadius * 0.24f),
    )
    drawOval(
        CareBlush.copy(alpha = 0.9f),
        topLeft = Offset(headCenter.x + headRadius * 0.47f, headCenter.y + headRadius * 0.20f),
        size = Size(headRadius * 0.48f, headRadius * 0.24f),
    )

    // 闭眼笑
    for (sign in listOf(-1f, 1f)) {
        val eyeX = headCenter.x + sign * headRadius * 0.44f
        val eyeY = headCenter.y - headRadius * 0.05f
        val eye = Path().apply {
            moveTo(eyeX - headRadius * 0.21f, eyeY + headRadius * 0.05f)
            cubicTo(
                eyeX - headRadius * 0.12f, eyeY - headRadius * 0.22f,
                eyeX + headRadius * 0.12f, eyeY - headRadius * 0.22f,
                eyeX + headRadius * 0.21f, eyeY + headRadius * 0.05f,
            )
        }
        drawPath(eye, CareOutline, style = Stroke(width = stroke * 1.25f, cap = StrokeCap.Round))
        drawCircle(
            CareWhite.copy(alpha = 0.9f),
            radius = headRadius * 0.05f,
            center = Offset(eyeX + sign * headRadius * 0.13f, eyeY - headRadius * 0.12f),
        )
    }

    // 鼻子
    val nose = Path().apply {
        moveTo(headCenter.x - headRadius * 0.10f, headCenter.y + headRadius * 0.25f)
        lineTo(headCenter.x + headRadius * 0.10f, headCenter.y + headRadius * 0.25f)
        lineTo(headCenter.x, headCenter.y + headRadius * 0.37f)
        close()
    }
    drawPath(nose, CareOutline)

    // 张开的嘴
    val mouth = Path().apply {
        moveTo(headCenter.x, headCenter.y + headRadius * 0.38f)
        cubicTo(
            headCenter.x - headRadius * 0.30f, headCenter.y + headRadius * 0.36f,
            headCenter.x - headRadius * 0.26f, headCenter.y + headRadius * 0.75f,
            headCenter.x, headCenter.y + headRadius * 0.75f,
        )
        cubicTo(
            headCenter.x + headRadius * 0.26f, headCenter.y + headRadius * 0.75f,
            headCenter.x + headRadius * 0.30f, headCenter.y + headRadius * 0.36f,
            headCenter.x, headCenter.y + headRadius * 0.38f,
        )
        close()
    }
    drawPath(mouth, CareMouth)
    drawOval(
        CareTongue,
        topLeft = Offset(headCenter.x - headRadius * 0.14f, headCenter.y + headRadius * 0.57f),
        size = Size(headRadius * 0.28f, headRadius * 0.18f),
    )

    // 胡须
    for (sign in listOf(-1f, 1f)) {
        drawLine(
            CareOutline.copy(alpha = 0.55f),
            start = Offset(headCenter.x + sign * headRadius * 0.45f, headCenter.y + headRadius * 0.35f),
            end = Offset(headCenter.x + sign * headRadius * 0.94f, headCenter.y + headRadius * 0.28f),
            strokeWidth = stroke * 0.38f,
            cap = StrokeCap.Round,
        )
        drawLine(
            CareOutline.copy(alpha = 0.55f),
            start = Offset(headCenter.x + sign * headRadius * 0.45f, headCenter.y + headRadius * 0.46f),
            end = Offset(headCenter.x + sign * headRadius * 0.94f, headCenter.y + headRadius * 0.55f),
            strokeWidth = stroke * 0.38f,
            cap = StrokeCap.Round,
        )
    }

    // 抬起舔毛的前爪
    val mouthSpot = Offset(headCenter.x - headRadius * 0.22f, headCenter.y + headRadius * 0.55f)
    val restSpot = Offset(center.x - u * 0.13f, center.y + u * 0.40f)
    val paw = Offset(
        lerp(restSpot.x, mouthSpot.x, pawUp),
        lerp(restSpot.y, mouthSpot.y, pawUp),
    )
    val shoulder = Offset(center.x - u * 0.11f, center.y + u * 0.02f)
    val arm = Path().apply {
        moveTo(shoulder.x, shoulder.y)
        cubicTo(
            shoulder.x - u * 0.09f, shoulder.y - u * 0.02f,
            paw.x - u * 0.03f, paw.y + u * 0.10f,
            paw.x, paw.y,
        )
    }
    drawPath(arm, CareOutline, style = Stroke(width = u * 0.055f, cap = StrokeCap.Round))
    drawPath(arm, CareCream, style = Stroke(width = u * 0.030f, cap = StrokeCap.Round))
    drawOval(
        CareCream,
        topLeft = Offset(paw.x - u * 0.07f, paw.y - u * 0.055f),
        size = Size(u * 0.14f, u * 0.11f),
    )
    drawOval(
        CareOutline,
        topLeft = Offset(paw.x - u * 0.07f, paw.y - u * 0.055f),
        size = Size(u * 0.14f, u * 0.11f),
        style = Stroke(width = stroke * 0.8f),
    )

    // 舔的时候吐舌头
    if (tongue > 0f) {
        val tongueLength = headRadius * (0.12f + tongue * 0.28f)
        drawLine(
            CareTongue,
            start = Offset(headCenter.x - headRadius * 0.08f, headCenter.y + headRadius * 0.62f),
            end = Offset(headCenter.x - headRadius * 0.15f, headCenter.y + headRadius * 0.62f + tongueLength),
            strokeWidth = headRadius * 0.13f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSpeechBubble(
    center: Offset,
    width: Float,
    time: Float,
    alpha: Float,
) {
    if (alpha <= 0f) return
    val height = width * 0.68f
    val radius = height / 2f
    val topLeft = Offset(center.x - width / 2f, center.y - height / 2f)
    val white = CareWhite.copy(alpha = alpha)
    val tail = Path().apply {
        moveTo(center.x - width * 0.16f, center.y + height * 0.34f)
        lineTo(center.x - width * 0.26f, center.y + height * 0.72f)
        lineTo(center.x + width * 0.02f, center.y + height * 0.34f)
        close()
    }
    drawPath(tail, white)
    drawRoundRect(
        white,
        topLeft = topLeft,
        size = Size(width, height),
        cornerRadius = CornerRadius(radius, radius),
    )

    // 声波条
    val baseY = center.y
    val barCount = 5
    val barWidth = width * 0.065f
    val gap = width * 0.065f
    val total = barWidth * barCount + gap * (barCount - 1)
    var x = center.x - total / 2f + barWidth / 2f
    for (i in 0 until barCount) {
        val pulse = 0.35f + 0.45f * (0.5f + 0.5f * sin(time * 6.5f + i * 1.15f))
        val barHeight = height * 0.56f * pulse
        drawLine(
            color = CareOrange.copy(alpha = alpha),
            start = Offset(x, baseY - barHeight / 2f),
            end = Offset(x, baseY + barHeight / 2f),
            strokeWidth = barWidth,
            cap = StrokeCap.Round,
        )
        x += barWidth + gap
    }
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, phase: Float, alpha: Float) {
    val twinkle = ((sin(phase * 2.0f) + 1f) / 2f).coerceIn(0f, 1f) * alpha
    if (twinkle <= 0.05f) return
    val color = CareGold.copy(alpha = twinkle)
    drawLine(color, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), radius * 0.28f)
    drawLine(color, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), radius * 0.28f)
    drawLine(
        color,
        Offset(center.x - radius * 0.55f, center.y - radius * 0.55f),
        Offset(center.x + radius * 0.55f, center.y + radius * 0.55f),
        radius * 0.15f,
    )
    drawLine(
        color,
        Offset(center.x - radius * 0.55f, center.y + radius * 0.55f),
        Offset(center.x + radius * 0.55f, center.y - radius * 0.55f),
        radius * 0.15f,
    )
}

private fun DrawScope.drawHeart(center: Offset, size: Float, alpha: Float) {
    val path = Path().apply {
        moveTo(center.x, center.y + size * 0.55f)
        cubicTo(
            center.x - size * 1.1f, center.y - size * 0.10f,
            center.x - size * 0.45f, center.y - size * 0.95f,
            center.x, center.y - size * 0.32f,
        )
        cubicTo(
            center.x + size * 0.45f, center.y - size * 0.95f,
            center.x + size * 1.1f, center.y - size * 0.10f,
            center.x, center.y + size * 0.55f,
        )
        close()
    }
    drawPath(path, Color(0xFFFFE1D1).copy(alpha = alpha))
    drawPath(path, CareOutline.copy(alpha = alpha * 0.45f), style = Stroke(width = size * 0.12f))
}

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

private fun smoothStep01(value: Float): Float {
    val x = value.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/** 在 [from, fromRamp] 之间平滑升到 1，在 [toRamp, to] 之间平滑降回 0。 */
private fun window(t: Float, from: Float, fromRamp: Float, toRamp: Float, to: Float): Float {
    val rise = smoothStep01((t - from) / (fromRamp - from).coerceAtLeast(0.001f))
    val fall = 1f - smoothStep01((t - toRamp) / (to - toRamp).coerceAtLeast(0.001f))
    return (rise * fall).coerceIn(0f, 1f)
}
