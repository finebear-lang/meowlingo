package com.meowlingo.app.analysis

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 对视频抽 8 fps 的画面，用猫脸级联找脸部，再用归一化后的脸部区域做帧间差分：
 *
 * - faceActivity：整张猫脸的活动程度；
 * - mouthActivity：脸部下方中央（嘴部）的活动程度；
 * - eyeActivity：脸部上方（眼周）的活动程度；
 * - headSteadiness：猫脸中心在两帧之间移动得少不少；
 * - mouthSoundSync：嘴部动作与声音包络的相关系数（允许 ±0.5 秒的延迟），样本不足时为 null。
 *
 * 这些都是相对线索，不是情绪识别模型；没有猫脸时不会拿背景运动硬凑。
 */
object VideoAnalyzer {

    private const val PROCESS_DIM = 640
    private const val FACE_SIZE = 96
    private const val MOUTH_X0 = 28
    private const val MOUTH_X1 = 68
    private const val MOUTH_Y0 = 58
    private const val MOUTH_Y1 = 92
    private const val EYE_X0 = 14
    private const val EYE_X1 = 82
    private const val EYE_Y0 = 18
    private const val EYE_Y1 = 38
    private const val TRACK_HOLD_MS = 500
    private const val SYNC_MAX_LAG = 4
    private const val SYNC_MIN_SAMPLES = 8

    fun analyze(
        context: Context,
        uri: Uri,
        audio: AudioAnalysis,
        maxDurationMs: Int = MAX_ANALYSIS_MS,
        onProgress: (Float) -> Unit = {},
    ): VideoAnalysis {
        val retriever = MediaMetadataRetriever()
        var keptThumbnail: Bitmap? = null
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toIntOrNull() ?: 0
            val limitMs = min(durationMs.takeIf { it > 0 } ?: maxDurationMs, maxDurationMs)
            val sampleCount = ((limitMs.toLong() * VIDEO_SAMPLE_FPS + 999) / 1000L)
                .toInt().coerceIn(1, VIDEO_SAMPLE_FPS * MAX_ANALYSIS_MS / 1000)
            val detectorResult = CatFaceDetector.load(context)
            var detector = detectorResult.getOrNull()
            var detectorProblem = detectorResult.exceptionOrNull()?.message

            val mouthSeries = FloatArray(sampleCount)
            val audioSeries = FloatArray(sampleCount)
            val mouthValid = BooleanArray(sampleCount)
            val faceMotions = ArrayList<Float>()
            val mouthMotions = ArrayList<Float>()
            val eyeMotions = ArrayList<Float>()
            val headMotions = ArrayList<Float>()

            var framesSampled = 0
            var detectedCount = 0
            var lastFace: Rect? = null
            var lastDetectedAt = -1_000_000
            var previousCrop: FloatArray? = null
            var lastFaceCenter: Point? = null
            var lastFaceSize = 1f
            var thumb: Bitmap? = null
            var thumbFace: RectF? = null
            var bestQuality = -1f

            for (i in 0 until sampleCount) {
                val timeMs = (i * 1000 / VIDEO_SAMPLE_FPS)
                val bitmap = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        retriever.getScaledFrameAtTime(
                            timeMs * 1000L,
                            MediaMetadataRetriever.OPTION_CLOSEST,
                            PROCESS_DIM,
                            PROCESS_DIM,
                        )
                    } else {
                        val full = retriever.getFrameAtTime(
                            timeMs * 1000L,
                            MediaMetadataRetriever.OPTION_CLOSEST,
                        )
                        if (full == null) {
                            null
                        } else {
                            val scale = min(
                                PROCESS_DIM.toFloat() / full.width,
                                PROCESS_DIM.toFloat() / full.height,
                            )
                            val scaled = Bitmap.createScaledBitmap(
                                full,
                                (full.width * scale).roundToInt().coerceAtLeast(1),
                                (full.height * scale).roundToInt().coerceAtLeast(1),
                                true,
                            )
                            full.recycle()
                            scaled
                        }
                    }
                }.getOrNull()

                if (bitmap == null) {
                    onProgress((i + 1f) / sampleCount)
                    continue
                }
                framesSampled++

                var detectedFace: Rect? = null
                var usedFace: Rect? = null
                var faceMotion = 0f
                var mouthMotion = 0f
                var eyeMotion = 0f

                val rgba = Mat()
                val gray = Mat()
                try {
                    Utils.bitmapToMat(bitmap, rgba)
                    Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)

                    if (detector != null) {
                        detectedFace = runCatching { detector!!.detect(gray) }.getOrElse {
                            detector = null
                            detectorProblem = "猫脸检测中途失败（${it.message ?: it.javaClass.simpleName}）"
                            null
                        }
                        if (detectedFace != null) {
                            detectedCount++
                            lastFace = detectedFace
                            lastDetectedAt = timeMs
                        }
                        usedFace = detectedFace ?: lastFace?.takeIf { timeMs - lastDetectedAt <= TRACK_HOLD_MS }

                        if (usedFace != null) {
                            val center = Point(
                                usedFace.x + usedFace.width / 2.0,
                                usedFace.y + usedFace.height / 2.0,
                            )
                            val faceSize = max(usedFace.width, usedFace.height).toFloat().coerceAtLeast(1f)
                            lastFaceCenter?.let { prev ->
                                val delta = hypot(center.x - prev.x, center.y - prev.y) / lastFaceSize
                                headMotions.add(delta.toFloat().coerceIn(0f, 1.5f))
                            }
                            lastFaceCenter = center
                            lastFaceSize = faceSize

                            val safe = clampRect(usedFace, gray.cols(), gray.rows())
                            if (safe != null) {
                                val roi = Mat(gray, safe)
                                val crop = Mat()
                                try {
                                    Imgproc.resize(
                                        roi, crop, Size(FACE_SIZE.toDouble(), FACE_SIZE.toDouble()),
                                        0.0, 0.0, Imgproc.INTER_AREA,
                                    )
                                    Imgproc.GaussianBlur(crop, crop, Size(3.0, 3.0), 0.0)
                                    val bytes = ByteArray(FACE_SIZE * FACE_SIZE)
                                    crop.get(0, 0, bytes)
                                    val current = FloatArray(FACE_SIZE * FACE_SIZE) {
                                        (bytes[it].toInt() and 0xFF).toFloat()
                                    }
                                    val prev = previousCrop
                                    if (prev != null) {
                                        var faceSum = 0f
                                        var mouthSum = 0f
                                        var eyeSum = 0f
                                        for (y in 0 until FACE_SIZE) {
                                            val row = y * FACE_SIZE
                                            for (x in 0 until FACE_SIZE) {
                                                val d = abs(current[row + x] - prev[row + x])
                                                faceSum += d
                                                if (x in MOUTH_X0 until MOUTH_X1 && y in MOUTH_Y0 until MOUTH_Y1) mouthSum += d
                                                if (x in EYE_X0 until EYE_X1 && y in EYE_Y0 until EYE_Y1) eyeSum += d
                                            }
                                        }
                                        val faceRaw = faceSum / (FACE_SIZE * FACE_SIZE).toFloat()
                                        val mouthRaw = mouthSum /
                                            ((MOUTH_X1 - MOUTH_X0) * (MOUTH_Y1 - MOUTH_Y0)).toFloat()
                                        val eyeRaw = eyeSum /
                                            ((EYE_X1 - EYE_X0) * (EYE_Y1 - EYE_Y0)).toFloat()
                                        faceMotion = Dsp.expSaturate(faceRaw, 15f)
                                        mouthMotion = Dsp.expSaturate(mouthRaw, 10f)
                                        eyeMotion = Dsp.expSaturate(eyeRaw, 12f)
                                        faceMotions.add(faceMotion)
                                        mouthMotions.add(mouthMotion)
                                        eyeMotions.add(eyeMotion)
                                        mouthValid[i] = true
                                        mouthSeries[i] = mouthMotion
                                    }
                                    previousCrop = current
                                } finally {
                                    crop.release()
                                    roi.release()
                                }
                            } else {
                                previousCrop = null
                            }
                        } else {
                            previousCrop = null
                        }
                    }
                } catch (t: Throwable) {
                    previousCrop = null
                    if (detectorProblem == null) {
                        detectorProblem = "画面分析失败（${t.message ?: t.javaClass.simpleName}）"
                    }
                } finally {
                    rgba.release()
                    gray.release()
                }

                val quality = (if (detectedFace != null) 1f else if (usedFace != null) 0.5f else 0f) + mouthMotion
                if (thumb == null || quality > bestQuality) {
                    if (thumb != null) thumb.recycle()
                    thumb = bitmap
                    bestQuality = quality
                    thumbFace = usedFace?.let { normalized(it, bitmap.width, bitmap.height) }
                } else {
                    bitmap.recycle()
                }
                onProgress((i + 1f) / sampleCount)
            }

            if (thumb == null) {
                return VideoAnalysis(
                    durationMs = durationMs,
                    framesSampled = 0,
                    note = "没有读取出可用的视频画面",
                )
            }
            keptThumbnail = thumb

            if (audio.envelope.isNotEmpty()) {
                val env = audio.envelope
                for (i in 0 until sampleCount) {
                    val tMs = i * 1000.0 / VIDEO_SAMPLE_FPS
                    val from = (tMs / 1000.0 * audio.envelopeFps).toInt().coerceIn(0, env.size - 1)
                    val to = (((tMs + 1000.0 / VIDEO_SAMPLE_FPS) / 1000.0) * audio.envelopeFps)
                        .toInt().coerceIn(from + 1, env.size)
                    var sum = 0f
                    for (j in from until to) sum += env[j]
                    audioSeries[i] = (sum / (to - from)).coerceIn(0f, 1f)
                }
            }

            val faceRate = if (framesSampled > 0) detectedCount.toFloat() / framesSampled else 0f
            val sync = computeSync(mouthSeries, audioSeries, mouthValid)
            val meanFace = if (faceMotions.isEmpty()) 0f else faceMotions.average().toFloat()
            val meanMouth = if (mouthMotions.isEmpty()) 0f else mouthMotions.average().toFloat()
            val meanEye = if (eyeMotions.isEmpty()) 0f else eyeMotions.average().toFloat()
            val steadiness = if (headMotions.isEmpty()) {
                0f
            } else {
                (1f - (headMotions.average().toFloat() / 0.08f)).coerceIn(0f, 1f)
            }

            val note = when {
                detector == null -> detectorProblem ?: "猫脸检测不可用，本次只依据声音"
                framesSampled == 0 -> "没有读取出可用的视频画面"
                detectedCount == 0 -> "没检测到清晰猫脸，本次表情与嘴型线索不可用"
                faceRate < 0.25f -> "猫脸只在部分帧出现，表情与嘴型线索较弱"
                else -> null
            }

            onProgress(1f)
            return VideoAnalysis(
                durationMs = durationMs,
                framesSampled = framesSampled,
                faceFrames = detectedCount,
                faceRate = faceRate,
                faceActivity = meanFace,
                mouthActivity = meanMouth,
                eyeActivity = meanEye,
                headSteadiness = steadiness,
                mouthSoundSync = sync?.first,
                syncLagMs = sync?.second ?: 0,
                seriesFps = VIDEO_SAMPLE_FPS.toFloat(),
                mouthSeries = mouthSeries,
                audioSeries = audioSeries,
                thumbnail = keptThumbnail,
                thumbnailFace = thumbFace,
                note = note,
            )
        } catch (t: Throwable) {
            return VideoAnalysis(
                durationMs = 0,
                note = "画面分析失败（${t.message ?: t.javaClass.simpleName}）",
                thumbnail = keptThumbnail,
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun clampRect(rect: Rect, width: Int, height: Int): Rect? {
        val x = rect.x.coerceIn(0, width - 1)
        val y = rect.y.coerceIn(0, height - 1)
        val right = (rect.x + rect.width).coerceIn(x + 1, width)
        val bottom = (rect.y + rect.height).coerceIn(y + 1, height)
        if (right <= x || bottom <= y) return null
        return Rect(x, y, right - x, bottom - y)
    }

    private fun normalized(rect: Rect, width: Int, height: Int): RectF {
        val x = rect.x.toFloat() / width
        val y = rect.y.toFloat() / height
        val right = (rect.x + rect.width).toFloat() / width
        val bottom = (rect.y + rect.height).toFloat() / height
        return RectF(
            x.coerceIn(0f, 1f),
            y.coerceIn(0f, 1f),
            right.coerceIn(0f, 1f),
            bottom.coerceIn(0f, 1f),
        )
    }

    private fun computeSync(
        mouth: FloatArray,
        audio: FloatArray,
        valid: BooleanArray,
    ): Pair<Float, Int>? {
        if (audio.isEmpty() || mouth.isEmpty()) return null
        var bestR = -2f
        var bestLag = 0
        for (lag in -SYNC_MAX_LAG..SYNC_MAX_LAG) {
            var n = 0
            var sx = 0.0
            var sy = 0.0
            var sxx = 0.0
            var syy = 0.0
            var sxy = 0.0
            for (i in mouth.indices) {
                val j = i + lag
                if (j !in audio.indices || !valid[i]) continue
                val x = mouth[i].toDouble()
                val y = audio[j].toDouble()
                n++
                sx += x
                sy += y
                sxx += x * x
                syy += y * y
                sxy += x * y
            }
            if (n < SYNC_MIN_SAMPLES) continue
            val mx = sx / n
            val my = sy / n
            val vx = sxx / n - mx * mx
            val vy = syy / n - my * my
            if (vx <= 1e-7 || vy <= 1e-7) continue
            val r = ((sxy / n - mx * my) / kotlin.math.sqrt(vx * vy)).toFloat()
            if (r > bestR) {
                bestR = r
                bestLag = lag
            }
        }
        if (bestR <= -1f) return null
        return bestR.coerceAtLeast(0f) to (bestLag * 1000 / VIDEO_SAMPLE_FPS)
    }
}
