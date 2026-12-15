package com.meowlingo.app.analysis

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** 小而独立的声音信号工具，全部是纯 Kotlin，方便在 JVM 单测里验证。 */
object Dsp {

    fun clamp01(value: Float): Float = value.coerceIn(0f, 1f)

    fun linToDb(value: Float): Float = 20f * log10(max(value, 1e-7f).toDouble()).toFloat()

    fun mean(values: FloatArray): Float {
        if (values.isEmpty()) return 0f
        var sum = 0f
        for (v in values) sum += v
        return sum / values.size
    }

    fun median(values: FloatArray): Float {
        if (values.isEmpty()) return 0f
        val copy = values.copyOf()
        copy.sort()
        val mid = copy.size / 2
        return if (copy.size % 2 == 0) (copy[mid - 1] + copy[mid]) / 2f else copy[mid]
    }

    fun percentile(values: FloatArray, fraction: Float): Float {
        if (values.isEmpty()) return 0f
        val copy = values.copyOf()
        copy.sort()
        val index = ((copy.size - 1) * fraction.coerceIn(0f, 1f)).toInt()
        return copy[index]
    }

    fun std(values: FloatArray): Float {
        if (values.isEmpty()) return 0f
        val avg = mean(values)
        var sum = 0f
        for (v in values) {
            val d = v - avg
            sum += d * d
        }
        return sqrt(sum / values.size)
    }

    fun hann(size: Int): FloatArray {
        if (size <= 1) return FloatArray(size) { 1f }
        return FloatArray(size) { i ->
            (0.5 - 0.5 * cos(2.0 * PI * i / (size - 1))).toFloat()
        }
    }

    /** 原地 radix-2 FFT，数组长度必须是 2 的幂。 */
    fun fft(re: FloatArray, im: FloatArray) {
        val n = re.size
        require(n == im.size && n > 0 && n and (n - 1) == 0) { "FFT 长度必须是 2 的幂" }
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val angle = -2.0 * PI / len
            val wRe = cos(angle).toFloat()
            val wIm = sin(angle).toFloat()
            var start = 0
            while (start < n) {
                var curRe = 1f
                var curIm = 0f
                val half = len / 2
                for (k in 0 until half) {
                    val a = start + k
                    val b = a + half
                    val uRe = re[a]
                    val uIm = im[a]
                    val vRe = re[b] * curRe - im[b] * curIm
                    val vIm = re[b] * curIm + im[b] * curRe
                    re[a] = uRe + vRe
                    im[a] = uIm + vIm
                    re[b] = uRe - vRe
                    im[b] = uIm - vIm
                    val nextRe = curRe * wRe - curIm * wIm
                    curIm = curRe * wIm + curIm * wRe
                    curRe = nextRe
                }
                start += len
            }
            len = len shl 1
        }
    }

    fun ifft(re: FloatArray, im: FloatArray) {
        val n = re.size
        for (i in 0 until n) im[i] = -im[i]
        fft(re, im)
        for (i in 0 until n) {
            re[i] /= n
            im[i] = -im[i] / n
        }
    }

    fun nextPowerOfTwo(value: Int): Int {
        var n = 1
        while (n < value) n = n shl 1
        return n
    }

    /**
     * 用 FFT 求归一化自相关，再找第一个足够强的局部峰，返回 (基频 Hz, 谐波度)。
     * 返回 null 表示这一帧几乎找不到周期性。
     */
    fun pitch(frame: FloatArray, sampleRate: Int, minHz: Float = 70f, maxHz: Float = 1_200f): Pair<Float, Float>? {
        if (frame.size < 64) return null
        val avg = mean(frame)
        val n = frame.size
        val fftSize = nextPowerOfTwo(n * 2)
        val re = FloatArray(fftSize)
        val im = FloatArray(fftSize)
        for (i in 0 until n) re[i] = frame[i] - avg
        fft(re, im)
        for (i in 0 until fftSize) {
            val p = re[i] * re[i] + im[i] * im[i]
            re[i] = p
            im[i] = 0f
        }
        ifft(re, im)
        val zero = re[0]
        if (zero <= 1e-9f) return null
        val minLag = (sampleRate / maxHz).toInt().coerceAtLeast(1)
        val maxLag = min(sampleRate / minHz, (fftSize / 2 - 1).toFloat()).toInt().coerceAtLeast(minLag + 1)
        var globalMax = 0f
        for (lag in minLag..maxLag) {
            val v = re[lag] / zero
            if (v > globalMax) globalMax = v
        }
        if (globalMax < 0.28f) return null
        var bestLag = -1
        var bestValue = 0f
        for (lag in minLag..maxLag) {
            val v = re[lag] / zero
            val prev = re[lag - 1] / zero
            val next = re[lag + 1] / zero
            if (lag + 1 <= maxLag && v >= prev && v >= next && v >= 0.86f * globalMax) {
                bestLag = lag
                bestValue = v
                break
            }
        }
        if (bestLag < 0) {
            for (lag in minLag..maxLag) {
                val v = re[lag] / zero
                if (v > bestValue) {
                    bestValue = v
                    bestLag = lag
                }
            }
        }
        if (bestLag < 0) return null
        var refined = bestLag.toFloat()
        if (bestLag in 1 until fftSize - 1) {
            val y0 = re[bestLag - 1]
            val y1 = re[bestLag]
            val y2 = re[bestLag + 1]
            val denom = y0 - 2f * y1 + y2
            if (abs(denom) > 1e-9f) {
                refined = bestLag + 0.5f * (y0 - y2) / denom
            }
        }
        val hz = sampleRate / refined.coerceAtLeast(1f)
        if (hz < minHz || hz > maxHz) return null
        return hz to bestValue.coerceIn(0f, 1f)
    }

    /** 求一帧的频谱质心（Hz）与主要频率。 */
    fun centroid(frame: FloatArray, sampleRate: Int): Float {
        if (frame.isEmpty()) return 0f
        val fftSize = nextPowerOfTwo(frame.size)
        val window = hann(frame.size)
        val re = FloatArray(fftSize)
        val im = FloatArray(fftSize)
        for (i in frame.indices) re[i] = frame[i] * window[i]
        fft(re, im)
        var weighted = 0f
        var energy = 0f
        val half = fftSize / 2
        for (i in 1 until half) {
            val mag2 = re[i] * re[i] + im[i] * im[i]
            weighted += mag2 * (i.toFloat() * sampleRate / fftSize)
            energy += mag2
        }
        if (energy <= 1e-12f) return 0f
        return weighted / energy
    }

    /** 一帧的 RMS 与 dBFS。 */
    fun rms(frame: FloatArray): Float {
        if (frame.isEmpty()) return 0f
        var sum = 0.0
        for (v in frame) sum += v.toDouble() * v
        return sqrt(sum / frame.size).toFloat()
    }

    fun expSaturate(raw: Float, scale: Float): Float = 1f - exp(-max(0f, raw) / scale)

    fun logInterpolate(low: Float, high: Float, t: Float): Float {
        val a = ln(max(low, 1e-3f).toDouble())
        val b = ln(max(high, 1e-3f).toDouble())
        return exp(a + (b - a) * t.coerceIn(0f, 1f)).toFloat()
    }

    fun phase(im: Float, re: Float): Float = atan2(im, re)

    fun power(value: Float, exponent: Float): Float = value.pow(exponent)
}
