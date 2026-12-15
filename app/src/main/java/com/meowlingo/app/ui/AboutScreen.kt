package com.meowlingo.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun AboutScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalMeowColors.current
    val versionName = com.meowlingo.app.BuildConfig.VERSION_NAME.removeSuffix("-debug")

    HudBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
        ) {
            MeowTopBar(
                title = "关于喵译",
                subtitle = "ABOUT MEOWLINGO",
                onBack = onBack,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.34f)
                        .clip(RoundedCornerShape(24.dp))
                        .border(1.dp, colors.Line, RoundedCornerShape(24.dp))
                ) {
                    CatCareAnimation(Modifier.fillMaxSize())
                }
                Spacer(Modifier.height(14.dp))

                HudCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "喵译 MeowLingo",
                                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                                color = colors.Text,
                            )
                            Text(
                                text = "本地猫语娱乐实验室",
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                color = colors.TextDim,
                            )
                        }
                        Pill("版本 $versionName")
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "拍一段猫的视频，在本机听叫声、看表情和嘴型，再按规则猜一句它可能在说什么。",
                        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                        color = colors.TextDim,
                    )
                }
                Spacer(Modifier.height(14.dp))

                HudCard(Modifier.fillMaxWidth()) {
                    SectionHeader("01", "外观", "APPEARANCE")
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeMode.values().forEach { mode ->
                            val selected = mode == themeMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) colors.Cyan.copy(alpha = 0.14f)
                                        else colors.BgDeep.copy(alpha = 0.45f)
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) colors.Cyan.copy(alpha = 0.7f) else colors.Line,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onThemeModeChange(mode) }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                    color = if (selected) colors.Cyan else colors.TextDim,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "默认跟随系统；切换立即生效，并保存在本机。",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = colors.TextFaint,
                    )
                }
                Spacer(Modifier.height(14.dp))

                HudCard(Modifier.fillMaxWidth()) {
                    SectionHeader("02", "本地与隐私", "PRIVACY")
                    Spacer(Modifier.height(10.dp))
                    AboutLine("没有 INTERNET 权限", colors)
                    AboutLine("声音和画面全在本机分析，不上传", colors)
                    AboutLine("相机录制的临时视频在工作后删除", colors)
                    AboutLine("相册视频只读取前 15 秒，不保存副本", colors)
                }
                Spacer(Modifier.height(14.dp))

                HudCard(Modifier.fillMaxWidth()) {
                    SectionHeader("03", "怎么玩", "HOW TO PLAY")
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "1. 首页点「允许访问」，授予相机和麦克风；也可以从相册选一段视频。\n" +
                            "2. 靠近猫，让猫脸和嘴都在画面里，轻点圆钮开始录；再点一次结束，最长 10 秒。\n" +
                            "3. 看报告：翻译、逐声对比、声纹、表情与嘴型、口型同步、判断依据。\n" +
                            "4. 看完点「再拍一段」重新开始。",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = colors.TextDim,
                    )
                }
                Spacer(Modifier.height(14.dp))

                HudCard(Modifier.fillMaxWidth()) {
                    SectionHeader("04", "怎么算的", "METHOD")
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = Copy.METHOD,
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = colors.TextDim,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "没有大模型，没有云端推理；“翻译”由固定规则生成，不是识别结果。",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = colors.TextFaint,
                    )
                }
                Spacer(Modifier.height(14.dp))

                HudCard(Modifier.fillMaxWidth()) {
                    SectionHeader("05", "许可与致谢", "LICENSE")
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "喵译以 Apache License 2.0 发布。\n" +
                            "内置 OpenCV 4.14.0（Apache-2.0）及猫脸 Haar 级联；界面使用 AndroidX / Jetpack Compose / CameraX。\n" +
                            "随 APK 分发的许可文本在 assets/licenses/，仓库里另有 NOTICE。",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = colors.TextDim,
                    )
                }
                Spacer(Modifier.height(14.dp))

                DisclaimerCard(Modifier.fillMaxWidth())
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun AboutLine(text: String, colors: MeowColors) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .padding(top = 6.dp)
                .width(5.dp)
                .height(5.dp)
                .background(colors.Cyan, RoundedCornerShape(50))
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = text,
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = colors.TextDim,
        )
    }
}
