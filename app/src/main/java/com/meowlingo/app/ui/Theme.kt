package com.meowlingo.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色"),
}

data class MeowColors(
    val Bg: Color,
    val BgDeep: Color,
    val BgTop: Color,
    val Panel: Color,
    val PanelHigh: Color,
    val Line: Color,
    val LineBright: Color,
    val Text: Color,
    val TextDim: Color,
    val TextFaint: Color,
    val Cyan: Color,
    val CyanMid: Color,
    val CyanDim: Color,
    val Amber: Color,
    val Red: Color,
    val Green: Color,
    val OnAccent: Color,
    val GridLine: Color,
    val GlowCyan: Color,
    val GlowAmber: Color,
    val DisclaimerBg: Color,
)

val DarkMeowColors = MeowColors(
    Bg = Color(0xFF060A11),
    BgDeep = Color(0xFF03060B),
    BgTop = Color(0xFF08111B),
    Panel = Color(0xFF0B121D),
    PanelHigh = Color(0xFF101B29),
    Line = Color(0xFF1C2B3B),
    LineBright = Color(0xFF264055),
    Text = Color(0xFFEAF6FF),
    TextDim = Color(0xFF8497AD),
    TextFaint = Color(0xFF56677C),
    Cyan = Color(0xFF5BE7EB),
    CyanMid = Color(0xFF2B9BA6),
    CyanDim = Color(0xFF1B5E68),
    Amber = Color(0xFFFFC65A),
    Red = Color(0xFFFF5A5F),
    Green = Color(0xFF76E39D),
    OnAccent = Color(0xFF03060B),
    GridLine = Color.White.copy(alpha = 0.026f),
    GlowCyan = Color(0xFF5BE7EB).copy(alpha = 0.08f),
    GlowAmber = Color(0xFFFFC65A).copy(alpha = 0.045f),
    DisclaimerBg = Color(0xFF100E09),
)

val LightMeowColors = MeowColors(
    Bg = Color(0xFFFFF7F1),
    BgDeep = Color(0xFFFFEDE3),
    BgTop = Color(0xFFFFFDF9),
    Panel = Color(0xFFFFFFFF),
    PanelHigh = Color(0xFFFFFDF9),
    Line = Color(0xFFEADFD4),
    LineBright = Color(0xFFD7C5B4),
    Text = Color(0xFF241F1B),
    TextDim = Color(0xFF6D6258),
    TextFaint = Color(0xFF9B8E81),
    Cyan = Color(0xFF0A7F89),
    CyanMid = Color(0xFF0B5F67),
    CyanDim = Color(0xFFB9DADD),
    Amber = Color(0xFFB86506),
    Red = Color(0xFFD6464A),
    Green = Color(0xFF2B8C56),
    OnAccent = Color(0xFFFFFFFF),
    GridLine = Color(0x0A000000),
    GlowCyan = Color(0xFF0A7F89).copy(alpha = 0.10f),
    GlowAmber = Color(0xFFB86506).copy(alpha = 0.06f),
    DisclaimerBg = Color(0xFFFFF5E6),
)

val LocalMeowColors = staticCompositionLocalOf { DarkMeowColors }

object ThemePrefs {
    private const val PREFS = "meowlingo_prefs"
    private const val KEY = "theme_mode"

    fun load(context: Context): ThemeMode {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, ThemeMode.SYSTEM.name)
        return ThemeMode.values().firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    fun save(context: Context, mode: ThemeMode) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, mode.name)
            .apply()
    }
}

private fun meowScheme(colors: MeowColors, dark: Boolean): ColorScheme {
    return if (dark) {
        darkColorScheme(
            primary = colors.Cyan,
            onPrimary = colors.OnAccent,
            primaryContainer = colors.CyanDim,
            onPrimaryContainer = colors.Text,
            secondary = colors.Amber,
            onSecondary = colors.OnAccent,
            background = colors.Bg,
            onBackground = colors.Text,
            surface = colors.Panel,
            onSurface = colors.Text,
            surfaceVariant = colors.PanelHigh,
            onSurfaceVariant = colors.TextDim,
            outline = colors.Line,
            error = colors.Red,
            onError = colors.OnAccent,
        )
    } else {
        lightColorScheme(
            primary = colors.Cyan,
            onPrimary = colors.OnAccent,
            primaryContainer = colors.CyanDim,
            onPrimaryContainer = colors.Text,
            secondary = colors.Amber,
            onSecondary = colors.OnAccent,
            background = colors.Bg,
            onBackground = colors.Text,
            surface = colors.Panel,
            onSurface = colors.Text,
            surfaceVariant = colors.PanelHigh,
            onSurfaceVariant = colors.TextDim,
            outline = colors.Line,
            error = colors.Red,
            onError = colors.OnAccent,
        )
    }
}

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
fun MeowTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (dark) DarkMeowColors else LightMeowColors
    val view = LocalView.current
    val context = LocalContext.current

    SideEffect {
        val activity = context.findActivity() ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
        activity.window.setBackgroundDrawable(ColorDrawable(colors.Bg.toArgb()))
    }

    CompositionLocalProvider(LocalMeowColors provides colors) {
        MaterialTheme(
            colorScheme = meowScheme(colors, dark),
            typography = MeowTypography,
            content = content,
        )
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/** 深/浅主题都共用的 HUD 底：渐变 + 细网格 + 两处很淡的光晕。 */
@Composable
fun HudBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val colors = LocalMeowColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(colors.BgTop, colors.Bg, colors.BgDeep)
                )
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawHudGrid(colors.GridLine)
            drawGlow(
                center = Offset(size.width * 0.9f, size.height * 0.08f),
                radius = size.width * 0.85f,
                color = colors.GlowCyan,
            )
            drawGlow(
                center = Offset(size.width * 0.05f, size.height * 0.82f),
                radius = size.width * 0.7f,
                color = colors.GlowAmber,
            )
        }
        content()
    }
}

private fun DrawScope.drawHudGrid(color: Color) {
    val step = 42.dp.toPx()
    var x = 0f
    while (x <= size.width) {
        drawLine(color, Offset(x, 0f), Offset(x, size.height), 1f)
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(color, Offset(0f, y), Offset(size.width, y), 1f)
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
