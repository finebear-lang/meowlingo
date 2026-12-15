package com.meowlingo.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.meowlingo.app.analysis.CatReport
import java.io.File

sealed interface AppScreen {
    data class Capture(val notice: String? = null) : AppScreen
    data class Analyzing(val uri: Uri, val sourceLabel: String) : AppScreen
    data class Report(val report: CatReport) : AppScreen
    data object About : AppScreen
}

@Composable
fun MeowApp() {
    val context = LocalContext.current
    var themeMode by remember { mutableStateOf(ThemePrefs.load(context)) }

    MeowTheme(mode = themeMode) {
        var screen by remember { mutableStateOf<AppScreen>(AppScreen.Capture()) }

        BackHandler(enabled = screen is AppScreen.Report || screen is AppScreen.About) {
            screen = AppScreen.Capture()
        }

        when (val current = screen) {
            is AppScreen.Capture -> CaptureRoute(
                notice = current.notice,
                onAnalyze = { uri, label ->
                    screen = AppScreen.Analyzing(uri, label)
                },
                onOpenAbout = { screen = AppScreen.About },
            )

            is AppScreen.Analyzing -> AnalyzingScreen(
                uri = current.uri,
                sourceLabel = current.sourceLabel,
                onDone = { report ->
                    deleteCaptured(current.uri, current.sourceLabel)
                    screen = AppScreen.Report(report)
                },
                onError = { message ->
                    deleteCaptured(current.uri, current.sourceLabel)
                    screen = AppScreen.Capture(notice = message)
                },
                onCancel = {
                    deleteCaptured(current.uri, current.sourceLabel)
                    screen = AppScreen.Capture()
                },
            )

            is AppScreen.Report -> ResultScreen(
                report = current.report,
                onRetake = { screen = AppScreen.Capture() },
            )

            AppScreen.About -> AboutScreen(
                themeMode = themeMode,
                onThemeModeChange = { mode ->
                    themeMode = mode
                    ThemePrefs.save(context, mode)
                },
                onBack = { screen = AppScreen.Capture() },
            )
        }
    }
}

/** 相机录制在 cacheDir 里的临时视频，分析完/取消后删除；相册视频不碰。 */
private fun deleteCaptured(uri: Uri, sourceLabel: String) {
    if (sourceLabel != "本机拍摄" || uri.scheme != "file") return
    val path = uri.path ?: return
    runCatching { File(path).delete() }
}
