package com.meowlingo.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Ink {
    val Bg = Color(0xFF060A11)
    val BgDeep = Color(0xFF03060B)
    val BgTeal = Color(0xFF07141C)
    val Panel = Color(0xFF0B121D)
    val PanelHigh = Color(0xFF101B29)
    val Line = Color(0xFF1C2B3B)
    val LineBright = Color(0xFF264055)
    val Text = Color(0xFFEAF6FF)
    val TextDim = Color(0xFF8497AD)
    val TextFaint = Color(0xFF56677C)
    val Cyan = Color(0xFF5BE7EB)
    val CyanMid = Color(0xFF2B9BA6)
    val CyanDim = Color(0xFF1B5E68)
    val Amber = Color(0xFFFFC65A)
    val Red = Color(0xFFFF5A5F)
    val Green = Color(0xFF76E39D)
}

private val MeowScheme = darkColorScheme(
    primary = Ink.Cyan,
    onPrimary = Ink.BgDeep,
    secondary = Ink.Amber,
    onSecondary = Ink.BgDeep,
    background = Ink.Bg,
    onBackground = Ink.Text,
    surface = Ink.Panel,
    onSurface = Ink.Text,
    surfaceVariant = Ink.PanelHigh,
    onSurfaceVariant = Ink.TextDim,
    outline = Ink.Line,
    error = Ink.Red,
    onError = Color(0xFF200305),
)

private val MeowTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.2).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 24.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.6.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.4.sp,
    ),
)

@Composable
fun MeowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MeowScheme,
        typography = MeowTypography,
        content = content,
    )
}

/** 深色 HUD 底：竖向渐变 + 细网格 + 两处很淡的光晕。所有页面共用。 */
@Composable
fun HudBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF08111B), Ink.Bg, Ink.BgDeep)
                )
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawHudGrid()
            drawGlow(
                center = Offset(size.width * 0.9f, size.height * 0.08f),
                radius = size.width * 0.85f,
                color = Ink.Cyan.copy(alpha = 0.08f),
            )
            drawGlow(
                center = Offset(size.width * 0.05f, size.height * 0.82f),
                radius = size.width * 0.7f,
                color = Ink.Amber.copy(alpha = 0.045f),
            )
        }
        content()
    }
}

private fun DrawScope.drawHudGrid() {
    val step = 42.dp.toPx()
    val alpha = 0.026f
    var x = 0f
    while (x <= size.width) {
        drawLine(Color.White.copy(alpha = alpha), Offset(x, 0f), Offset(x, size.height), 1f)
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(Color.White.copy(alpha = alpha), Offset(0f, y), Offset(size.width, y), 1f)
        y += step
    }
}

private fun DrawScope.drawGlow(center: Offset, radius: Float, color: Color) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color, Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}
