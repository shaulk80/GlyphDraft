package spike

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Whisper's input: 80 log-mel bins by 3000 frames for a window of 30 s, as `[bins * FRAMES]`, bin after bin.
 * Frames of 400 samples every 160, Hann window, centred with reflection, Slaney mel scale and area normalisation.
 */
object Mel {
    const val BINS = 80
    const val FRAMES = 3000
    const val WINDOW_SAMPLES = 480_000
    private const val FFT = 400
    private const val HOP = 160
    private const val FREQUENCIES = FFT / 2 + 1

    // The Slaney scale: linear below 1000 Hz, logarithmic above. Declared before the filters, which need it.
    private const val LINEAR_STEP = 200.0 / 3
    private const val BREAK_HERTZ = 1000.0
    private const val BREAK_MEL = BREAK_HERTZ / LINEAR_STEP
    private val logStep = ln(6.4) / 27

    private val hann = DoubleArray(FFT) { 0.5 - 0.5 * cos(2 * PI * it / FFT) }
    private val cosines = DoubleArray(FFT) { cos(2 * PI * it / FFT) }
    private val sines = DoubleArray(FFT) { sin(2 * PI * it / FFT) }
    private val filters = melFilters()

    /** [samples] from [offset] on, at most 30 s of them; a shorter rest is padded with silence. */
    fun of(samples: FloatArray, offset: Int = 0): FloatArray {
        val window = FloatArray(WINDOW_SAMPLES)
        samples.copyInto(window, 0, offset, min(samples.size, offset + WINDOW_SAMPLES))

        val out = FloatArray(BINS * FRAMES)
        val frame = DoubleArray(FFT)
        val power = DoubleArray(FREQUENCIES)
        var highest = -Float.MAX_VALUE
        for (t in 0 until FRAMES) {
            for (i in 0 until FFT) {
                frame[i] = window[reflect(t * HOP - FFT / 2 + i)] * hann[i]
            }

            val spectrum = transform(frame, 1)
            for (k in 0 until FREQUENCIES) {
                power[k] = spectrum.first[k] * spectrum.first[k] + spectrum.second[k] * spectrum.second[k]
            }

            for (m in 0 until BINS) {
                var sum = 0.0
                val filter = filters[m]
                for (k in 0 until FREQUENCIES) {
                    sum += filter[k] * power[k]
                }

                val value = log10(max(sum, 1e-10)).toFloat()
                out[m * FRAMES + t] = value
                highest = max(highest, value)
            }
        }

        for (i in out.indices) {
            out[i] = (max(out[i], highest - 8f) + 4f) / 4f
        }

        return out
    }

    private fun reflect(index: Int): Int =
        when {
            index < 0 -> -index
            index >= WINDOW_SAMPLES -> 2 * WINDOW_SAMPLES - 2 - index
            else -> index
        }

    /** FFT of a real signal of length 400 = 16 * 25: halves while even, then a plain DFT. [stride] is 400 / size. */
    private fun transform(x: DoubleArray, stride: Int): Pair<DoubleArray, DoubleArray> {
        val n = x.size
        val real = DoubleArray(n)
        val imaginary = DoubleArray(n)
        if (n % 2 != 0) {
            for (k in 0 until n) {
                for (j in 0 until n) {
                    val angle = (k * j) % n * stride
                    real[k] += x[j] * cosines[angle]
                    imaginary[k] -= x[j] * sines[angle]
                }
            }

            return real to imaginary
        }

        val half = n / 2
        val even = transform(DoubleArray(half) { x[2 * it] }, stride * 2)
        val odd = transform(DoubleArray(half) { x[2 * it + 1] }, stride * 2)
        for (k in 0 until half) {
            val c = cosines[k * stride]
            val s = sines[k * stride]
            val re = c * odd.first[k] + s * odd.second[k]
            val im = c * odd.second[k] - s * odd.first[k]
            real[k] = even.first[k] + re
            imaginary[k] = even.second[k] + im
            real[k + half] = even.first[k] - re
            imaginary[k + half] = even.second[k] - im
        }

        return real to imaginary
    }

    private fun melFilters(): Array<DoubleArray> {
        val top = hertzToMel(SAMPLE_RATE / 2.0)
        val points = DoubleArray(BINS + 2) { melToHertz(top * it / (BINS + 1)) }
        return Array(BINS) { m ->
            val (low, centre, high) = Triple(points[m], points[m + 1], points[m + 2])
            DoubleArray(FREQUENCIES) { k ->
                val f = k * SAMPLE_RATE.toDouble() / FFT
                val up = (f - low) / (centre - low)
                val down = (high - f) / (high - centre)
                max(0.0, min(up, down)) * 2.0 / (high - low)
            }
        }
    }

    private fun hertzToMel(f: Double): Double = if (f < BREAK_HERTZ) f / LINEAR_STEP else BREAK_MEL + ln(f / BREAK_HERTZ) / logStep

    private fun melToHertz(m: Double): Double = if (m < BREAK_MEL) m * LINEAR_STEP else BREAK_HERTZ * exp(logStep * (m - BREAK_MEL))
}
