package com.meowlingo.app.ui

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
            MeowTheme {
                CaptureScreen(
                    hasPermissions = false,
                    onRequestPermissions = {},
                    onOpenSettings = {},
                    onPickVideo = {},
                    onAnalyze = { _, _ -> },
                    notice = null,
                )
            }
        }
    }

    @Test
    fun analyzing() {
        paparazzi.snapshot {
            MeowTheme {
                AnalyzingContent(
                    progress = AnalysisProgress(percent = 62, stage = 2, label = "抽帧定位猫脸"),
                    onCancel = {},
                )
            }
        }
    }

    @Test
    fun resultTop() {
        val report = DemoReport.make()
        paparazzi.snapshot {
            MeowTheme {
                ResultScreen(report = report, onRetake = {})
            }
        }
    }

    @Test
    fun resultFace() {
        val report = DemoReport.make()
        paparazzi.snapshot {
            MeowTheme {
                ResultScreen(report = report, onRetake = {}, initialScroll = 2_500)
            }
        }
    }

    @Test
    fun resultEnd() {
        val report = DemoReport.make()
        paparazzi.snapshot {
            MeowTheme {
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
            MeowTheme {
                ResultScreen(report = report, onRetake = {})
            }
        }
    }
}
