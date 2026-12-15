package com.meowlingo.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.meowlingo.app.analysis.AnalysisProgress
import org.junit.Rule
import org.junit.Test

class ScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false),
        theme = "android:Theme.Material.NoActionBar",
    )

    @Test
    fun capturePermission() {
        paparazzi.snapshot {
            MeowTheme(ThemeMode.DARK) {
                CaptureScreen(
                    hasPermissions = false,
                    onRequestPermissions = {},
                    onOpenSettings = {},
                    onPickVideo = {},
                    onAnalyze = { _, _ -> },
                    onOpenAbout = {},
                    notice = null,
                )
            }
        }
    }

    @Test
    fun capturePermissionLight() {
        paparazzi.snapshot {
            MeowTheme(ThemeMode.LIGHT) {
                CaptureScreen(
                    hasPermissions = false,
                    onRequestPermissions = {},
                    onOpenSettings = {},
                    onPickVideo = {},
                    onAnalyze = { _, _ -> },
                    onOpenAbout = {},
                    notice = null,
                )
            }
        }
    }

    @Test
    fun analyzing() {
        paparazzi.snapshot {
            MeowTheme(ThemeMode.DARK) {
                AnalyzingContent(
                    progress = AnalysisProgress(percent = 62, stage = 2, label = "抽帧定位猫脸"),
                    onCancel = {},
                )
            }
        }
    }

    @Test
    fun aboutDark() {
        paparazzi.snapshot {
            MeowTheme(ThemeMode.DARK) {
                AboutScreen(
                    themeMode = ThemeMode.DARK,
                    onThemeModeChange = {},
                    onBack = {},
                )
            }
        }
    }

    @Test
    fun aboutLight() {
        paparazzi.snapshot {
            MeowTheme(ThemeMode.LIGHT) {
                AboutScreen(
                    themeMode = ThemeMode.LIGHT,
                    onThemeModeChange = {},
                    onBack = {},
                )
            }
        }
    }

    @Test
    fun catRolling() {
        paparazzi.snapshot {
            MeowTheme(ThemeMode.DARK) {
                Box(Modifier.fillMaxSize().padding(24.dp)) {
                    CatCareScene(
                        seconds = 1.9f,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1.34f),
                    )
                }
            }
        }
    }

    @Test
    fun catGrooming() {
        paparazzi.snapshot {
            MeowTheme(ThemeMode.LIGHT) {
                Box(Modifier.fillMaxSize().padding(24.dp)) {
                    CatCareScene(
                        seconds = 4.6f,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1.34f),
                    )
                }
            }
        }
    }

    @Test
    fun resultTop() {
        val report = DemoReport.make()
        paparazzi.snapshot {
            MeowTheme(ThemeMode.DARK) {
                ResultScreen(report = report, onRetake = {})
            }
        }
    }

    @Test
    fun resultTopLight() {
        val report = DemoReport.make()
        paparazzi.snapshot {
            MeowTheme(ThemeMode.LIGHT) {
                ResultScreen(report = report, onRetake = {})
            }
        }
    }

    @Test
    fun resultFace() {
        val report = DemoReport.make()
        paparazzi.snapshot {
            MeowTheme(ThemeMode.DARK) {
                ResultScreen(report = report, onRetake = {}, initialScroll = 2_500)
            }
        }
    }

    @Test
    fun resultEnd() {
        val report = DemoReport.make()
        paparazzi.snapshot {
            MeowTheme(ThemeMode.DARK) {
                ResultScreen(report = report, onRetake = {}, initialScroll = 6_000)
            }
        }
    }
}

class TallScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false, screenHeight = 7000),
        theme = "android:Theme.Material.NoActionBar",
    )

    @Test
    fun resultFull() {
        val report = DemoReport.make()
        paparazzi.snapshot {
            MeowTheme(ThemeMode.DARK) {
                ResultScreen(report = report, onRetake = {})
            }
        }
    }
}
