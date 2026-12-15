package com.meowlingo.app.analysis

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteOrder

/**
 * 用系统 MediaExtractor/MediaCodec 把视频里的音轨解成单声道 16 kHz float PCM。
 * 只解码前 [maxDurationMs] 毫秒，避免长视频把内存吃满。
 */
object AudioDecoder {

    data class DecodedAudio(
        val samples: FloatArray,
        val sampleRate: Int,
        val durationMs: Int,
    )

    sealed interface Result {
        data class Success(val audio: DecodedAudio) : Result
        data class Failure(val message: String) : Result
    }

    private class FloatList(initialCapacity: Int) {
        var data = FloatArray(initialCapacity.coerceAtLeast(1024))
        var size = 0

        fun add(value: Float) {
            if (size == data.size) data = data.copyOf(data.size * 2)
            data[size++] = value
        }

        fun addAll(values: FloatArray) {
            ensureCapacity(size + values.size)
            System.arraycopy(values, 0, data, size, values.size)
            size += values.size
        }

        fun addAll(values: ShortArray, gain: Float) {
            ensureCapacity(size + values.size)
            for (v in values) {
                data[size++] = v * gain
            }
        }

        fun ensureCapacity(needed: Int) {
            while (data.size < needed) data = data.copyOf(data.size * 2)
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }

    fun decode(
        context: Context,
        uri: Uri,
        maxDurationMs: Int,
        onProgress: (Float) -> Unit = {},
    ): Result {
        var extractor: MediaExtractor? = null
        var decoder: MediaCodec? = null
        try {
            extractor = MediaExtractor()
            extractor.setDataSource(context, uri, null)
            val trackIndex = (0 until extractor.trackCount).firstOrNull { index ->
                extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return Result.Failure("这段视频里没有音轨")

            extractor.selectTrack(trackIndex)
            val inputFormat = extractor.getTrackFormat(trackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return Result.Failure("音轨格式不支持")
            var sampleRate = runCatching { inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE) }.getOrDefault(44_100)
            var channels = runCatching { inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }.getOrDefault(1)
            var pcmFloat = false

            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()

            val maxUs = maxDurationMs * 1_000L
            val mono = FloatList(sampleRate * maxDurationMs / 1000)
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var iterations = 0
            var sawOutput = false

            while (!outputDone && iterations < 400_000) {
                iterations++
                if (!inputDone) {
                    val inIndex = decoder.dequeueInputBuffer(5_000)
                    if (inIndex >= 0) {
                        val input = decoder.getInputBuffer(inIndex)
                        if (input == null) {
                            decoder.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val sampleSize = extractor.readSampleData(input, 0)
                            val sampleTime = extractor.sampleTime
                            if (sampleSize < 0 || sampleTime > maxUs) {
                                decoder.queueInputBuffer(
                                    inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inIndex, 0, sampleSize, sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIndex = decoder.dequeueOutputBuffer(info, 5_000)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = decoder.outputFormat
                        sampleRate = runCatching { outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE) }
                            .getOrDefault(sampleRate)
                        channels = runCatching { outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }
                            .getOrDefault(channels)
                        pcmFloat = runCatching {
                            outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                        }.getOrDefault(false)
                    }

                    outIndex >= 0 -> {
                        val buffer = decoder.getOutputBuffer(outIndex)
                        if (buffer != null && info.size > 0) {
                            sawOutput = true
                            buffer.position(info.offset)
                            buffer.limit(info.offset + info.size)
                            val ch = channels.coerceAtLeast(1)
                            if (pcmFloat) {
                                val fb = buffer.order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                                val count = fb.remaining() / ch * ch
                                val values = FloatArray(count)
                                fb.get(values)
                                appendMixed(mono, values, ch)
                            } else {
                                val sb = buffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                                val count = sb.remaining() / ch * ch
                                val values = ShortArray(count)
                                sb.get(values)
                                appendMixed(mono, values, ch)
                            }
                            onProgress((info.presentationTimeUs / 1000f / maxDurationMs).coerceIn(0f, 1f))
                        }
                        decoder.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            if (!sawOutput || mono.size == 0) {
                return Result.Failure("声音解码失败，可能是不支持的音频格式")
            }

            val source = mono.toArray()
            val target = resample(source, sampleRate, TARGET_SAMPLE_RATE)
            if (target.isEmpty()) return Result.Failure("声音解码失败")
            onProgress(1f)
            return Result.Success(
                DecodedAudio(
                    samples = target,
                    sampleRate = TARGET_SAMPLE_RATE,
                    durationMs = target.size * 1000 / TARGET_SAMPLE_RATE,
                )
            )
        } catch (t: Throwable) {
            return Result.Failure("声音解码失败：${t.message ?: t.javaClass.simpleName}")
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor?.release() }
        }
    }

    private fun appendMixed(list: FloatList, values: ShortArray, channels: Int) {
        val frames = values.size / channels
        val mixed = FloatArray(frames)
        for (f in 0 until frames) {
            var sum = 0f
            for (c in 0 until channels) sum += values[f * channels + c] / 32768f
            mixed[f] = sum / channels
        }
        list.addAll(mixed)
    }

    private fun appendMixed(list: FloatList, values: FloatArray, channels: Int) {
        val frames = values.size / channels
        val mixed = FloatArray(frames)
        for (f in 0 until frames) {
            var sum = 0f
            for (c in 0 until channels) sum += values[f * channels + c]
            mixed[f] = sum / channels
        }
        list.addAll(mixed)
    }

    /** 用区间平均做一次简单的降采样，40% 是 44.1k→16k 的常见情况。 */
    private fun resample(source: FloatArray, sourceRate: Int, targetRate: Int): FloatArray {
        if (source.isEmpty()) return FloatArray(0)
        if (sourceRate == targetRate) return source
        val ratio = sourceRate.toDouble() / targetRate
        val outSize = (source.size / ratio).toInt().coerceAtLeast(0)
        val out = FloatArray(outSize)
        for (i in 0 until outSize) {
            val from = (i * ratio).toInt().coerceIn(0, source.size - 1)
            val to = ((i + 1) * ratio).toInt().coerceIn(from + 1, source.size)
            var sum = 0f
            for (j in from until to) sum += source[j]
            out[i] = sum / (to - from)
        }
        return out
    }
}
