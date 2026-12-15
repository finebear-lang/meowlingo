package com.meowlingo.app.analysis

import android.content.Context
import org.opencv.android.OpenCVLoader
import org.opencv.core.Mat
import org.opencv.core.MatOfRect
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.CascadeClassifier
import java.io.File

/**
 * OpenCV Haar 级联猫脸检测。模型随 APK 打包，运行时不联网。
 *
 * 这里只做“有没有猫脸、猫脸在哪”，不判断品种或情绪；表情/嘴型是后续用脸部区域
 * 的帧间像素变化算出的相对强度，不是深层的表情识别模型。
 */
class CatFaceDetector private constructor(
    private val cascade: CascadeClassifier,
) {
    /** 返回画面中最大的猫脸矩形；没有则 null。输入是灰度 Mat。 */
    fun detect(gray: Mat): Rect? {
        if (cascade.empty()) return null
        val equalized = Mat()
        val faces = MatOfRect()
        return try {
            Imgproc.equalizeHist(gray, equalized)
            val min = (minOf(gray.cols(), gray.rows()) / 10).coerceAtLeast(24)
            cascade.detectMultiScale(
                equalized,
                faces,
                1.1,
                3,
                0,
                Size(min.toDouble(), min.toDouble()),
                Size(gray.cols().toDouble(), gray.rows().toDouble()),
            )
            faces.toArray().maxByOrNull { it.width.toLong() * it.height.toLong() }
        } finally {
            faces.release()
            equalized.release()
        }
    }

    companion object {
        private const val MODEL_ASSET = "catface_extended.xml"
        private const val MODEL_NAME = "catface_extended.xml"

        @Volatile
        private var instance: CatFaceDetector? = null

        @Volatile
        private var failure: String? = null

        @Synchronized
        fun load(context: Context): Result<CatFaceDetector> {
            instance?.let { return Result.success(it) }
            failure?.let { return Result.failure(IllegalStateException(it)) }
            return try {
                val loaded = runCatching { OpenCVLoader.initLocal() }.getOrDefault(false) ||
                    runCatching { System.loadLibrary("opencv_java4") }.isSuccess
                if (!loaded) throw IllegalStateException("OpenCV 初始化失败")

                val dir = File(context.filesDir, "models").apply { mkdirs() }
                val modelFile = File(dir, MODEL_NAME)
                if (!modelFile.exists() || modelFile.length() < 100_000L) {
                    context.assets.open(MODEL_ASSET).use { input ->
                        modelFile.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                val cascade = CascadeClassifier(modelFile.absolutePath)
                if (cascade.empty()) {
                    throw IllegalStateException("猫脸模型文件加载失败")
                }
                val detector = CatFaceDetector(cascade)
                instance = detector
                Result.success(detector)
            } catch (t: Throwable) {
                failure = "猫脸检测不可用（${t.message ?: t.javaClass.simpleName}）"
                Result.failure(IllegalStateException(failure))
            }
        }
    }
}
