package com.meowlingo.app.analysis

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min

/**
 * 只看声音，不依赖 Android。流程：
 * RMS 包络 → 自适应阈值切出叫声段 → 每段算基频/音高变化/响度/频谱质心 → 拼出整体声纹。
 *
 * 这里的“声纹”是声学特征的通俗叫法（主频、节奏、音色），不是说话人识别意义上的声纹。
 */
object AudioAnalyzer {

    private const val FRAME_MS = 25
    private const val HOP_MS = 10
    private const val PITCH_FRAME_MS = 40
    private const val MIN_MEOW_MS = 80
    private const val GAP_MERGE_MS = 120
    private const val WAVEFORM_BINS = 360
    private const val SPEC_WIDTH = 300
    private const val SPEC_HEIGHT = 96
    private const val SPEC_FFT = 512
    private const val ENVELOPE_FPS = 30

    private data class Segment(
        val start: Int,
        val end: Int,
        val durationMs: Int,
        val peak: Float,
    )

    fun analyze(
        samples: FloatArray,
        sampleRate: Int = TARGET_SAMPLE_RATE,
        maxDurationMs: Int = MAX_ANALYSIS_MS,
    ): AudioAnalysis {
        if (samples.isEmpty() || sampleRate <= 0) {
            return AudioAnalysis(note = "没有可用的声音")
        }
        val usable = min(
            samples.size,
            (sampleRate.toLong() * maxDurationMs / 1000L).toInt().coerceAtLeast(1),
        )
        val data = samples.copyOf(usable)
        val durationMs = usable * 1000 / sampleRate
        if (durationMs < 200) {
            return AudioAnalysis(durationMs = durationMs, note = "声音太短，听不清")
        }

        val dc = Dsp.mean(data)
        for (i in data.indices) data[i] -= dc

        val frameLen = max(1, sampleRate * FRAME_MS / 1000)
        val hop = max(1, sampleRate * HOP_MS / 1000)
        val frameCount = if (data.size < frameLen) 0 else (data.size - frameLen) / hop + 1
        if (frameCount <= 0) {
            return AudioAnalysis(durationMs = durationMs, note = "声音太短，听不清")
        }

        val rms = FloatArray(frameCount)
        for (f in 0 until frameCount) {
            val start = f * hop
            var sum = 0.0
            for (i in 0 until frameLen) {
                val v = data[start + i]
                sum += v.toDouble() * v
            }
            rms[f] = kotlin.math.sqrt(sum / frameLen).toFloat()
        }

        val peakFrame = rms.maxOrNull() ?: 0f
        val noise = Dsp.percentile(rms, 0.15f)
        val peakDb = Dsp.linToDb(peakFrame)
        val noiseDb = Dsp.linToDb(noise)
        val envelope = buildEnvelope(rms, hop, sampleRate, durationMs, max(peakFrame, 1e-6f))
        val waveform = buildWaveform(data)
        val spectrogram = buildSpectrogram(data, sampleRate)

        if (peakFrame < 0.006f) {
            return AudioAnalysis(
                durationMs = durationMs,
                noiseFloorDb = noiseDb,
                peakDb = peakDb,
                waveformPreview = waveform,
                envelope = envelope,
                spectrogram = spectrogram,
                note = "声音很轻，没听到明显猫叫",
            )
        }

        // 相对阈值：既高于底噪，也高于这段音频自身峰值的 8%。
        val threshold = max(noise * 3.5f, peakFrame * 0.08f)
        val mask = BooleanArray(frameCount) { rms[it] > threshold }

        val rawIntervals = ArrayList<IntRange>()
        var i = 0
        while (i < frameCount) {
            if (!mask[i]) {
                i++
                continue
            }
            var j = i
            while (j + 1 < frameCount && mask[j + 1]) j++
            rawIntervals.add(i..j)
            i = j + 1
        }

        // 合并短于 120ms 的间隙，避免一个叫声被切成两段。
        val mergeFrames = max(1, GAP_MERGE_MS / HOP_MS)
        val merged = ArrayList<IntRange>()
        for (r in rawIntervals) {
            if (merged.isNotEmpty() && r.first - merged.last().last <= mergeFrames) {
                merged[merged.lastIndex] = merged.last().first..r.last
            } else {
                merged.add(r)
            }
        }

        val segments = merged.mapNotNull { r ->
            val start = r.first * hop
            val end = min(data.size, r.last * hop + frameLen)
            val segDuration = (end - start) * 1000 / sampleRate
            var peak = 0f
            for (f in r) if (rms[f] > peak) peak = rms[f]
            if (segDuration < MIN_MEOW_MS || peak < max(0.004f, noise * 4f)) {
                null
            } else {
                Segment(start, end, segDuration, peak)
            }
        }

        if (segments.isEmpty()) {
            return AudioAnalysis(
                durationMs = durationMs,
                noiseFloorDb = noiseDb,
                peakDb = peakDb,
                snrDb = (peakDb - noiseDb).coerceAtLeast(0f),
                waveformPreview = waveform,
                envelope = envelope,
                spectrogram = spectrogram,
                note = "只听到背景声，没切出明显猫叫",
            )
        }

        val events = segments.mapIndexed { index, segment ->
            analyzeSegment(data, sampleRate, segment, index)
        }
        val pitched = events.filter { it.meanPitchHz > 0f }
        val meanPitch = if (pitched.isEmpty()) {
            0f
        } else {
            var weighted = 0f
            var total = 0f
            for (e in pitched) {
                weighted += e.meanPitchHz * e.durationMs
                total += e.durationMs
            }
            if (total > 0f) weighted / total else 0f
        }
        val meanLoud = durationWeighted(events) { it.meanLoudnessDb }
        val voicedMs = events.sumOf { it.durationMs }

        return AudioAnalysis(
            durationMs = durationMs,
            sampleRate = sampleRate,
            meows = events,
            voicedMs = voicedMs,
            noiseFloorDb = noiseDb,
            peakDb = peakDb,
            snrDb = (peakDb - noiseDb).coerceAtLeast(0f),
            meanPitchHz = meanPitch,
            meanLoudnessDb = meanLoud,
            waveformPreview = waveform,
            envelope = envelope,
            envelopeFps = ENVELOPE_FPS,
            spectrogram = spectrogram,
        )
    }

    private fun durationWeighted(events: List<MeowEvent>, value: (MeowEvent) -> Float): Float {
        var sum = 0f
        var weights = 0f
        for (e in events) {
            val w = e.durationMs.toFloat().coerceAtLeast(1f)
            sum += value(e) * w
            weights += w
        }
        return if (weights > 0f) sum / weights else 0f
    }

    private fun analyzeSegment(
        data: FloatArray,
        sampleRate: Int,
        segment: Segment,
        index: Int,
    ): MeowEvent {
        val frameLen = max(1, sampleRate * PITCH_FRAME_MS / 1000)
        val hop = max(1, sampleRate * HOP_MS / 1000)
        val activeRms = segment.peak * 0.22f
        val pitches = ArrayList<Float>()
        val harmonicities = ArrayList<Float>()
        val loudness = ArrayList<Float>()
        val centroids = ArrayList<Float>()
        var pos = segment.start
        while (pos + frameLen <= segment.end) {
            val frame = data.copyOfRange(pos, pos + frameLen)
            val frameRms = Dsp.rms(frame)
            if (frameRms >= activeRms) {
                Dsp.pitch(frame, sampleRate)?.let { (hz, h) ->
                    pitches.add(hz)
                    harmonicities.add(h)
                }
                centroids.add(Dsp.centroid(frame, sampleRate))
                loudness.add(Dsp.linToDb(frameRms))
            }
            pos += hop
        }
        // 极短叫声可能不足一个 40ms 窗口，退回到整个片段。
        if (loudness.isEmpty()) {
            val frame = data.copyOfRange(segment.start, segment.end)
            Dsp.pitch(frame, sampleRate)?.let { (hz, h) ->
                pitches.add(hz)
                harmonicities.add(h)
            }
            centroids.add(Dsp.centroid(frame, sampleRate))
            loudness.add(Dsp.linToDb(Dsp.rms(frame)))
        }

        val pitchArray = pitches.toFloatArray()
        val meanPitch = Dsp.median(pitchArray)
        val variation = if (pitchArray.size > 1) Dsp.std(pitchArray) else 0f
        val startHz = contourEdge(pitchArray, front = true)
        val endHz = contourEdge(pitchArray, front = false)
        val harmonic = if (harmonicities.isEmpty()) 0f else Dsp.mean(harmonicities.toFloatArray())
        val centroid = if (centroids.isEmpty()) 0f else Dsp.median(centroids.toFloatArray())
        val meanLoud = if (loudness.isEmpty()) Dsp.linToDb(segment.peak) else Dsp.mean(loudness.toFloatArray())

        val startMs = segment.start * 1000 / sampleRate
        val endMs = segment.end * 1000 / sampleRate
        return MeowEvent(
            index = index,
            startMs = startMs,
            endMs = endMs,
            durationMs = endMs - startMs,
            meanPitchHz = meanPitch,
            startPitchHz = startHz,
            endPitchHz = endHz,
            pitchVariationHz = variation,
            meanLoudnessDb = meanLoud,
            centroidHz = centroid,
            harmonicity = harmonic,
            waveform = buildWaveform(data.copyOfRange(segment.start, segment.end), bins = 32),
        )
    }

    private fun contourEdge(pitches: FloatArray, front: Boolean): Float {
        if (pitches.isEmpty()) return 0f
        val take = max(1, pitches.size / 4)
        val from = if (front) 0 else pitches.size - take
        val to = from + take
        var sum = 0f
        for (i in from until to) sum += pitches[i]
        return sum / take
    }

    private fun buildEnvelope(
        rms: FloatArray,
        hop: Int,
        sampleRate: Int,
        durationMs: Int,
        peak: Float,
    ): FloatArray {
        if (rms.isEmpty()) return FloatArray(0)
        val count = max(1, durationMs * ENVELOPE_FPS / 1000)
        val hopMs = hop * 1000f / sampleRate
        val out = FloatArray(count)
        for (i in 0 until count) {
            val tMs = i * 1000f / ENVELOPE_FPS
            val f = tMs / hopMs
            val a = f.toInt().coerceIn(0, rms.size - 1)
            val b = (a + 1).coerceAtMost(rms.size - 1)
            val frac = (f - a).coerceIn(0f, 1f)
            val v = rms[a] * (1f - frac) + rms[b] * frac
            out[i] = (v / peak).coerceIn(0f, 1f)
        }
        return out
    }

    private fun buildWaveform(samples: FloatArray, bins: Int = WAVEFORM_BINS): FloatArray {
        if (samples.isEmpty()) return FloatArray(0)
        var maxAbs = 0f
        for (v in samples) if (abs(v) > maxAbs) maxAbs = abs(v)
        if (maxAbs <= 1e-7f) return FloatArray(bins)
        val out = FloatArray(bins)
        for (b in 0 until bins) {
            val from = (b.toLong() * samples.size / bins).toInt()
            val to = max(from + 1, ((b + 1).toLong() * samples.size / bins).toInt().coerceAtMost(samples.size))
            var peak = 0f
            for (i in from until to) {
                val a = abs(samples[i])
                if (a > peak) peak = a
            }
            out[b] = (peak / maxAbs).coerceIn(0f, 1f)
        }
        return out
    }

    private fun buildSpectrogram(samples: FloatArray, sampleRate: Int): Spectrogram {
        val values = FloatArray(SPEC_WIDTH * SPEC_HEIGHT)
        if (samples.size < SPEC_FFT) {
            return Spectrogram(SPEC_WIDTH, SPEC_HEIGHT, values)
        }
        val window = Dsp.hann(SPEC_FFT)
        val re = FloatArray(SPEC_FFT)
        val im = FloatArray(SPEC_FFT)
        val db = FloatArray(SPEC_WIDTH * SPEC_HEIGHT)
        val lowHz = 60f
        val highHz = min(8_000f, sampleRate / 2f)
        var maxDb = -200f
        val maxStart = samples.size - SPEC_FFT
        for (col in 0 until SPEC_WIDTH) {
            val start = if (SPEC_WIDTH == 1) 0 else (col.toLong() * maxStart / (SPEC_WIDTH - 1)).toInt()
            for (i in 0 until SPEC_FFT) {
                re[i] = samples[start + i] * window[i]
                im[i] = 0f
            }
            Dsp.fft(re, im)
            for (row in 0 until SPEC_HEIGHT) {
                val t = (SPEC_HEIGHT - 1 - row).toFloat() / (SPEC_HEIGHT - 1)
                val hz = Dsp.logInterpolate(lowHz, highHz, t)
                val bin = (hz * SPEC_FFT / sampleRate).coerceIn(1f, SPEC_FFT / 2f - 1f)
                val lo = bin.toInt()
                val frac = bin - lo
                val p = (re[lo] * re[lo] + im[lo] * im[lo]) * (1f - frac) +
                    (re[lo + 1] * re[lo + 1] + im[lo + 1] * im[lo + 1]) * frac
                val d = 10f * log10(max(p, 1e-12f))
                db[row * SPEC_WIDTH + col] = d
                if (d > maxDb) maxDb = d
            }
        }
        val floor = maxDb - 64f
        for (i in values.indices) {
            values[i] = ((db[i] - floor) / 64f).coerceIn(0f, 1f)
        }
        return Spectrogram(SPEC_WIDTH, SPEC_HEIGHT, values)
    }
}
