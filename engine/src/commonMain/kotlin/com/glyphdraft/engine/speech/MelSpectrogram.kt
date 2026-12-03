package com.glyphdraft.engine.speech

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min

/**
 * Whisper's input: [BINS] log-mel bins by [FRAMES] frames for a window of 30 s, as `[BINS * FRAMES]`, bin after bin.
 * Frames of 400 samples every 160, Hann window, centred with reflection at both ends, Slaney mel scale with area
 * normalisation; the values are cut 8 below the highest (in log10) and moved to about -1.5 to 1.5.
 */
internal object MelSpectrogram {
    const val BINS = 80
    const val FRAMES = 3000
    const val WINDOW_SAMPLES = 30 * AudioSamples.SAMPLE_RATE
    private const val HOP = 160
    private const val SMALLEST_POWER = 1e-10
    private const val RANGE = 8f

    private val hann = DoubleArray(PowerSpectrum.SIZE) { 0.5 - 0.5 * cos(2 * PI * it / PowerSpectrum.SIZE) }
    private val filters: List<Filter> = MelFilters.build(BINS)

    /** The features of [samples], at most [WINDOW_SAMPLES] of them; a shorter piece is followed by silence. */
    fun of(samples: FloatArray): FloatArray {
        val window = samples.copyOf(WINDOW_SAMPLES)
        val spectrum = PowerSpectrum()
        val frame = DoubleArray(PowerSpectrum.SIZE)
        val power = DoubleArray(PowerSpectrum.BINS)
        val out = FloatArray(BINS * FRAMES)
        var highest = -Float.MAX_VALUE

        for (t in 0 until FRAMES) {
            val start = t * HOP - PowerSpectrum.SIZE / 2
            for (i in frame.indices) {
                frame[i] = window[reflect(start + i)] * hann[i]
            }

            spectrum.of(frame, power)
            for (m in 0 until BINS) {
                val value = log10(max(filters[m].apply(power), SMALLEST_POWER)).toFloat()
                out[m * FRAMES + t] = value
                highest = max(highest, value)
            }
        }

        for (i in out.indices) {
            out[i] = (max(out[i], highest - RANGE) + 4f) / 4f
        }

        return out
    }

    private fun reflect(index: Int): Int =
        when {
            index < 0 -> -index
            index >= WINDOW_SAMPLES -> 2 * WINDOW_SAMPLES - 2 - index
            else -> index
        }

    /** One triangle of the filter bank: [weights] for the spectrum bins from [first] on. */
    private class Filter(private val first: Int, private val weights: DoubleArray) {
        fun apply(power: DoubleArray): Double {
            var sum = 0.0
            for (i in weights.indices) {
                sum += weights[i] * power[first + i]
            }

            return sum
        }
    }

    /** The Slaney scale: linear below 1000 Hz, logarithmic above. */
    private object MelFilters {
        private const val LINEAR_STEP = 200.0 / 3
        private const val BREAK_HERTZ = 1000.0
        private const val BREAK_MEL = BREAK_HERTZ / LINEAR_STEP
        private val logStep = ln(6.4) / 27

        fun build(count: Int): List<Filter> {
            val top = hertzToMel(AudioSamples.SAMPLE_RATE / 2.0)
            val points = DoubleArray(count + 2) { melToHertz(top * it / (count + 1)) }

            return List(count) { filter(points[it], points[it + 1], points[it + 2]) }
        }

        private fun filter(low: Double, centre: Double, high: Double): Filter {
            val weights =
                DoubleArray(PowerSpectrum.BINS) { bin ->
                    val hertz = bin * AudioSamples.SAMPLE_RATE.toDouble() / PowerSpectrum.SIZE
                    val up = (hertz - low) / (centre - low)
                    val down = (high - hertz) / (high - centre)
                    max(0.0, min(up, down)) * 2.0 / (high - low)
                }
            val first = weights.indexOfFirst { it > 0 }.coerceAtLeast(0)
            val last = weights.indexOfLast { it > 0 }.coerceAtLeast(first)

            return Filter(first, weights.copyOfRange(first, last + 1))
        }

        private fun hertzToMel(hertz: Double): Double =
            if (hertz < BREAK_HERTZ) hertz / LINEAR_STEP else BREAK_MEL + ln(hertz / BREAK_HERTZ) / logStep

        private fun melToHertz(mel: Double): Double =
            if (mel < BREAK_MEL) mel * LINEAR_STEP else BREAK_HERTZ * exp(logStep * (mel - BREAK_MEL))
    }
}
