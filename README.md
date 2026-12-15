# 喵译 MeowLingo

[English](README.en.md) | 中文

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-brightgreen)
![No INTERNET permission](https://img.shields.io/badge/INTERNET-not%20requested-lightgrey)

拍一段 **3–10 秒**的猫视频，应用会在本机分析叫声、面部活动、嘴部动作，再按固定规则拼出一句“翻译”。

> **这不是真正的猫语翻译器。** 页面最底部永远有一条免责声明：所谓“翻译”只是声音和画面特征的规则猜测，不代表能翻译准确，也不是科学结论；请不要用它判断猫的健康、情绪或安全。  
> 全部处理在本机完成，应用的 Android 清单里**没有 `INTERNET` 权限**，视频不会上传。

**下载**：[最新版本](https://github.com/finebear-lang/meowlingo/releases/latest) · `meowlingo-1.0.1.apk` · 44,838,179 字节 · SHA-256 `c6d0ee9d56bdf48272d82061153d5f83d48876483d8457b8d9173b77e459753b`

1.0.1 更新：换用新猫图标；新增浅色/深色主题（默认跟随系统，可在「关于」页手动切换并记住）；新增「关于」页（版本、本地隐私、许可说明和会打滚舔毛的猫动画）。

## 截图

截图由 `Paparazzi` 截图回归生成，用的是测试里的合成演示数据（包括示意用的卡通猫脸），不是一场真实录制。实际相机画面要在安装后查看。

| 拍摄授权（深色） | 分析中 | 结果（深色） |
|---|---|---|
| ![拍摄授权页](https://github.com/user-attachments/assets/55896f00-08b9-4377-ab8b-088210d05c01) | ![正在分析](https://github.com/user-attachments/assets/edcd340d-2cf7-4917-8b88-c3d766ffc1d0) | ![结果页顶部](https://github.com/user-attachments/assets/a5228702-58c0-4e65-ab89-b2c48b9f9d0a) |

| 表情与嘴型 | 判断依据与底部免责声明 | 关于页（深色） |
|---|---|---|
| ![表情与嘴型](https://github.com/user-attachments/assets/d246e5b3-cd3a-4564-9f2a-ddfb1f75907b) | ![判断依据与底部免责声明](https://github.com/user-attachments/assets/77029544-f084-46a0-b4e7-bc747c577f8e) | ![关于页深色](https://github.com/user-attachments/assets/f7c20aff-f0ba-4ea2-8f7e-be31a2b1059f) |

| 拍摄授权（浅色） | 结果（浅色） | 关于页（浅色） |
|---|---|---|
| ![拍摄授权页浅色](https://github.com/user-attachments/assets/651e74c0-fca2-4f48-b578-654bd9a9d656) | ![结果页浅色](https://github.com/user-attachments/assets/00c78286-d5dc-49ad-84e4-0897fdb2a0ff) | ![关于页浅色](https://github.com/user-attachments/assets/da2c8f24-2037-4bb8-af87-2a33bcd3c6a1) |

如果上面的图片仍加载不出来，多半是当前网络拦截了 GitHub 的图片域名。可以打开 [GitHub Pages 截图页](https://finebear-lang.github.io/meowlingo/) 查看。

## 开始用

1. 安装 APK（Android 8.0 及以上）。
2. 首页点「允许访问」，授予相机和麦克风权限；不授权也可以从相册选一段视频。
3. 靠近猫，让猫脸和嘴都在画面里，轻点圆钮开始录；再点一次结束，最长 10 秒。
4. 等本地分析完成，查看：
   - 翻译结果、情绪倾向、**线索完整度**；
   - 每声的“转写词”和逐声对比；
   - 声纹线索：波形、频谱、平均主频、单声时长、间隔；
   - 表情与嘴型：猫脸画面帧、眼周/面部/嘴部活动、头部稳定度、口型-声音同步曲线；
   - 判断依据和方法边界；
   - 页面最底部的完整免责声明。
5. 点「再拍一段」重来。
6. 首页右下角「关于」可以查看版本、本地隐私与许可说明，并切换主题（跟随系统 / 浅色 / 深色）。

相册导入的视频只分析前 15 秒；相机录制的临时文件在分析完成、取消或出错后会删除。导入的相册视频不会被复制或保存。

## 它实际做了什么

| 线索 | 方法 |
|---|---|
| 声音 | 把音轨解码成 16 kHz 单声道 PCM；RMS 包络 + 自适应阈值切出叫声段；对每段估算基频、音高走势、音高波动、响度、频谱质心，并生成波形和频谱图 |
| 猫脸 | OpenCV 4.14.0 Haar 级联（`catface_extended.xml`，随 APK 打包），按 8 帧/秒抽帧检测 |
| 表情 | 把猫脸框归一化到 96×96，比较相邻帧的灰度差；整脸、眼周、嘴部分别统计 |
| 嘴型 | 脸部下方中央区域的帧间变化；和声音包络做皮尔逊相关，允许 ±0.5 秒的延迟，样本不足就显示“样本不足” |
| 翻译 | 由 [Interpreter.kt](app/src/main/java/com/meowlingo/app/analysis/Interpreter.kt) 用固定权重规则选一个文案；三声以上、又短又急又高的叫声会优先归为“着急催促” |
| 线索完整度 | 叫声段数/信噪比 + 猫脸命中率 + 口型同步合算（最高 100）。它表示“有多少证据”，**不是准确率** |

更细的特征和规则见 [docs/method.md](docs/method.md)。

没有大模型、没有云端推理，也没有用猫语语料训练过。同一段视频总会得到同一句话；换一只猫、换一个场景，结论可能完全不同。

## 隐私

- **没有 `INTERNET` 权限**。这是系统层面的边界，不依赖代码自觉。
- 相机和麦克风权限只用于在应用内录制；媒体文件写入应用缓存目录。
- 相机录制的视频在分析完成（或取消、出错）后删除；只在内存里保留结果页需要的缩略图和猫脸画面。
- 相册导入的视频仅在本次分析中读取，不复制、不上传、不修改。
- 应用不申请存储、通讯录、位置、电话等权限。
- 实际 APK 权限（`aapt2 dump permissions`）：`CAMERA`、`RECORD_AUDIO` 和 AndroidX 自动生成的签名级 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`。

## 边界和已知限制

- 这不是语义翻译。它不知道猫在说什么，只是把声学/画面特征映射成一句娱乐文案。
- 猫脸检测可能失败：侧脸、遮挡、运动模糊、猫离镜头太远时，结果会退回“只看声音”，线索完整度随之降低。
- “表情活动”“嘴部动作”是同一段视频内的**相对像素变化强度**，不是情绪识别模型；“头部稳定”只是猫脸中心移动得少不少。
- 画面分析只取前 15 秒、每秒 8 帧；声音只取前 15 秒。
- 没有物种分类器。人说话、音乐或其他宠物叫声也可能被当成“叫声”切进来。
- 规则类别会有重叠，判断有任意性。它不适合做医疗、行为诊断或任何安全决策。
- 截至 1.0.1，真机相机、OpenCV 原生库加载、MediaCodec 解码和完整录制链路仍未在真机上验证；JVM 单测、Paparazzi 截图回归、release 构建与签名检查已通过。验证记录会补到 [docs/method.md](docs/method.md) 或后续 release 说明里。

## 构建

需要 JDK 17、Android SDK Platform 35、Build Tools 35。

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:recordPaparazziDebug   # 生成/更新截图
./gradlew :app:verifyPaparazziDebug   # 校验截图与快照一致
./gradlew :app:assembleRelease
```

release 签名从本机 Gradle 属性读取，仓库里没有密钥。可选的属性：

```properties
MEOWLINGO_STORE_FILE=/path/to/release.jks
MEOWLINGO_STORE_PASSWORD=...
MEOWLINGO_KEY_ALIAS=meowlingo
MEOWLINGO_KEY_PASSWORD=...
```

没有配置时 release 会退回 debug 签名，不能作为可长期升级的正式包。CI 里可以用环境变量 `ORG_GRADLE_PROJECT_MEOWLINGO_STORE_PASSWORD` 等注入，避免把口令落盘。

## 目录

```text
app/src/main/java/com/meowlingo/app/
├── MainActivity.kt
├── analysis/        # 解码、声音分析、猫脸检测、画面分析、规则解读
│   ├── AudioDecoder.kt
│   ├── AudioAnalyzer.kt
│   ├── CatFaceDetector.kt
│   ├── VideoAnalyzer.kt
│   ├── Interpreter.kt
│   └── AnalysisPipeline.kt
└── ui/              # 拍摄、分析进度、结果页、关于页、主题与猫动画
app/src/main/assets/catface_extended.xml
app/src/test/        # 单测、合成演示数据、Paparazzi 截图
docs/method.md       # 特征、权重、验证状态
```

## 第三方与许可

本应用以 Apache License 2.0 发布。包含/使用的第三方组件：

- **OpenCV 4.14.0**（通过 `org.opencv:opencv:4.14.0`，Apache-2.0；arm64 原生库按 16 KB 页对齐）及其 `haarcascade_frontalcatface_extended.xml`；
- AndroidX / Jetpack Compose / CameraX / Lifecycle / Activity / Core，Kotlin 标准库与 kotlinx.coroutines；
- 测试期使用 Paparazzi（Square, Inc.）和 JUnit，不进入 APK。

完整说明见 [NOTICE](NOTICE)。

## 许可

[Apache License 2.0](LICENSE)
