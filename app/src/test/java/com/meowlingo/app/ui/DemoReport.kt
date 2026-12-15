package com.meowlingo.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.meowlingo.app.analysis.AudioAnalysis
import com.meowlingo.app.analysis.CatReport
import com.meowlingo.app.analysis.Interpreter
import com.meowlingo.app.analysis.MeowEvent
import com.meowlingo.app.analysis.Spectrogram
import com.meowlingo.app.analysis.VideoAnalysis
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/** 截图与人工预览用的假数据；所有数值都是为界面演示拼出来的，不是真实分析结果。 */
object DemoReport {

    private const val DURATION_MS = 6_000

    private val events = listOf(
        event(0, 500, 820, 680f, 660f, 700f, -18f),
        event(1, 980, 1_280, 700f, 690f, 720f, -17f),
        event(2, 1_460, 1_740, 720f, 700f, 745f, -16f),
    )

    private fun event(
        index: Int,
        startMs: Int,
        endMs: Int,
        pitch: Float,
        startPitch: Float,
        endPitch: Float,
        loudness: Float,
    ): MeowEvent {
        val length = endMs - startMs
        return MeowEvent(
            index = index,
            startMs = startMs,
            endMs = endMs,
            durationMs = length,
            meanPitchHz = pitch,
            startPitchHz = startPitch,
            endPitchHz = endPitch,
            pitchVariationHz = 28f,
            meanLoudnessDb = loudness,
            centroidHz = 1_700f,
            harmonicity = 0.67f,
            waveform = FloatArray(32) { i ->
                (0.25f + 0.75f * abs(sin(i * 0.42f))) * sin(Math.PI * i / 31.0).toFloat()
            },
        )
    }

    fun make(): CatReport {
        val waveform = FloatArray(360) { i ->
            val ms = i * DURATION_MS / 360f
            val meow = events.firstOrNull { ms in it.startMs.toFloat()..it.endMs.toFloat() }
            if (meow == null) {
                0.04f + 0.02f * abs(sin(i * 0.31f))
            } else {
                val local = (ms - meow.startMs) / meow.durationMs
                (0.35f + 0.55f * sin(Math.PI * local).toFloat()) * (0.7f + 0.3f * abs(sin(i * 0.9f)))
            }
        }
        val envelope = FloatArray(DURATION_MS * 30 / 1000) { i ->
            val ms = i * 1000f / 30f
            if (events.any { ms in it.startMs.toFloat()..it.endMs.toFloat() }) 0.62f + 0.22f * sin(i * 0.7f) else 0.06f
        }
        val audio = AudioAnalysis(
            durationMs = DURATION_MS,
            meows = events,
            voicedMs = events.sumOf { it.durationMs },
            noiseFloorDb = -58f,
            peakDb = -14.5f,
            snrDb = 26.5f,
            meanPitchHz = events.map { it.meanPitchHz }.average().toFloat(),
            meanLoudnessDb = events.map { it.meanLoudnessDb }.average().toFloat(),
            waveformPreview = waveform,
            envelope = envelope,
            spectrogram = fakeSpectrogram(),
        )

        val frames = DURATION_MS * 8 / 1000
        val mouthSeries = FloatArray(frames) { i ->
            val ms = i * 125f
            val nearMeow = events.any { ms in it.startMs.toFloat() - 100f..it.endMs.toFloat() + 100f }
            if (nearMeow) 0.42f + 0.32f * abs(sin(i * 0.5f)) else 0.10f + 0.06f * abs(sin(i * 0.3f))
        }
        val audioSeries = FloatArray(frames) { i ->
            val ms = i * 125f
            val meow = events.firstOrNull { ms in it.startMs.toFloat()..it.endMs.toFloat() }
            if (meow == null) 0.05f else 0.65f + 0.25f * abs(sin(i * 0.6f))
        }
        val frame = fakeCatFrame()
        val video = VideoAnalysis(
            durationMs = DURATION_MS,
            framesSampled = frames,
            faceFrames = (frames * 0.7f).toInt(),
            faceRate = 0.7f,
            faceActivity = 0.46f,
            mouthActivity = 0.58f,
            eyeActivity = 0.37f,
            headSteadiness = 0.81f,
            mouthSoundSync = 0.47f,
            syncLagMs = 0,
            mouthSeries = mouthSeries,
            audioSeries = audioSeries,
            thumbnail = frame,
            thumbnailFace = RectF(0.16f, 0.32f, 0.84f, 0.80f),
        )
        val interpretation = Interpreter.interpret(audio, video)
        return CatReport(
            durationMs = DURATION_MS,
            audio = audio,
            video = video,
            interpretation = interpretation,
            sourceLabel = "本机拍摄",
        )
    }

    private fun fakeSpectrogram(): Spectrogram {
        val w = 300
        val h = 96
        val values = FloatArray(w * h)
        for (row in 0 until h) {
            val f = (h - 1 - row) / (h - 1f)
            for (col in 0 until w) {
                val t = col / (w - 1f)
                val active = exp(-((t - 0.2f) * 8f).pow(2f)) +
                    exp(-((t - 0.42f) * 10f).pow(2f)) +
                    exp(-((t - 0.64f) * 9f).pow(2f))
                val band = exp(-((f - 0.28f) * 9f).pow(2f)) +
                    0.6f * exp(-((f - 0.48f) * 12f).pow(2f)) +
                    0.3f * exp(-((f - 0.72f) * 15f).pow(2f))
                val noise = 0.05f + 0.04f * abs(sin(col * 0.37f + row * 0.21f))
                values[row * w + col] = (noise + active * band * 0.65f).coerceIn(0f, 1f)
            }
        }
        return Spectrogram(w, h, values)
    }

    private fun fakeCatFrame(): Bitmap {
        val bitmap = Bitmap.createBitmap(360, 640, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(16, 21, 29))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 耳朵
        paint.color = Color.rgb(210, 164, 110)
        val ears = Path().apply {
            moveTo(72f, 360f)
            lineTo(52f, 208f)
            lineTo(154f, 276f)
            close()
            moveTo(288f, 360f)
            lineTo(308f, 208f)
            lineTo(206f, 276f)
            close()
        }
        canvas.drawPath(ears, paint)
        // 脸
        paint.color = Color.rgb(222, 176, 122)
        canvas.drawCircle(180f, 372f, 124f, paint)
        // 腮
        paint.color = Color.rgb(236, 194, 142)
        canvas.drawCircle(180f, 404f, 74f, paint)
        // 眼睛
        paint.color = Color.rgb(24, 30, 39)
        canvas.drawCircle(132f, 344f, 21f, paint)
        canvas.drawCircle(228f, 344f, 21f, paint)
        paint.color = Color.rgb(91, 231, 235)
        canvas.drawCircle(127f, 337f, 6f, paint)
        canvas.drawCircle(223f, 337f, 6f, paint)
        // 鼻子和嘴
        paint.color = Color.rgb(255, 139, 146)
        val nose = Path().apply {
            moveTo(166f, 402f)
            lineTo(194f, 402f)
            lineTo(180f, 420f)
            close()
        }
        canvas.drawPath(nose, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 5f
        paint.color = Color.rgb(90, 60, 46)
        canvas.drawLine(180f, 420f, 180f, 440f, paint)
        canvas.drawArc(RectF(146f, 426f, 180f, 466f), 0f, 150f, false, paint)
        canvas.drawArc(RectF(180f, 426f, 214f, 466f), 30f, 150f, false, paint)
        // 胡须
        paint.strokeWidth = 3f
        paint.color = Color.rgb(225, 207, 178)
        canvas.drawLine(110f, 420f, 44f, 405f, paint)
        canvas.drawLine(110f, 438f, 44f, 452f, paint)
        canvas.drawLine(250f, 420f, 316f, 405f, paint)
        canvas.drawLine(250f, 438f, 316f, 452f, paint)
        return bitmap
    }

}
