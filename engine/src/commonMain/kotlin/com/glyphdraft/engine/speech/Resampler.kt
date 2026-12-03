package com.glyphdraft.engine.speech

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Changes the sample rate of a mono signal that arrives piece by piece: a windowed sinc that is a low-pass at the lower
 * of the two Nyquist rates. The output is the same however the input is cut into pieces.
 *
 * Output sample `n` lies at input position `n * down / up`. It is kept as a whole number and a remainder, so that a long
 * file does not drift, and each of the `up` remainders has its weights computed once.
 */
class Resampler(val inputRate: Int, outputRate: Int = AudioSamples.SAMPLE_RATE) {
    private val up: Int
    private val down: Int
    private val cutoff: Double
    private val halfWidth: Int
    private val weights: Array<FloatArray?>

    /** The input that later output still needs; its first sample is sample [heldFrom] of the whole input. */
    private var held = FloatArray(0)
    private var heldFrom = 0L
    private var received = 0L
    private var produced = 0L

    init {
        val divisor = greatestCommonDivisor(inputRate, outputRate)
        up = outputRate / divisor
        down = inputRate / divisor
        cutoff = NYQUIST * min(1.0, outputRate.toDouble() / inputRate) * CUTOFF_MARGIN
        halfWidth = ceil(KERNEL_CROSSINGS / (2.0 * cutoff)).toInt()
        weights = arrayOfNulls(up)
    }

    /** The output that [input] and what came before it complete. */
    fun process(input: FloatArray): FloatArray {
        if (up == down) {
            return input
        }

        held += input
        received += input.size

        // An output sample is complete when the input reaches half a kernel past its position.
        val reachable = received - halfWidth
        val complete = if (reachable <= 0) 0L else (reachable * up + down - 1) / down
        val output = produce(complete)
        forget()

        return output
    }

    /** The output that was waiting for input that will not come. */
    fun finish(): FloatArray {
        if (up == down) {
            return FloatArray(0)
        }

        return produce(received * up / down)
    }

    private fun produce(until: Long): FloatArray {
        val count = (until - produced).coerceAtLeast(0L).toInt()
        val output = FloatArray(count) { sample(produced + it) }
        produced += count

        return output
    }

    private fun sample(index: Long): Float {
        val position = index * down
        val base = position / up
        val kernel = weightsFor((position % up).toInt())
        val first = (base - halfWidth + 1 - heldFrom).toInt()
        var sum = 0f
        for (tap in kernel.indices) {
            val at = first + tap
            // Before the start and after the end of the signal there is silence.
            if (at >= 0 && at < held.size) {
                sum += kernel[tap] * held[at]
            }
        }

        return sum
    }

    private fun forget() {
        val needed = produced * down / up - halfWidth + 1
        val drop = (needed - heldFrom).coerceIn(0L, held.size.toLong()).toInt()
        held = held.copyOfRange(drop, held.size)
        heldFrom += drop
    }

    private fun weightsFor(phase: Int): FloatArray = weights[phase] ?: kernel(phase.toDouble() / up).also { weights[phase] = it }

    /** The weights of the input samples around a position that lies [offset] (0 to 1) after a sample. */
    private fun kernel(offset: Double): FloatArray {
        val raw = DoubleArray(2 * halfWidth) { tap ->
            val distance = tap - halfWidth + 1 - offset
            sinc(2.0 * cutoff * distance) * hann(distance / halfWidth)
        }
        val total = raw.sum()

        return FloatArray(raw.size) { (raw[it] / total).toFloat() }
    }

    private fun sinc(x: Double): Double {
        if (x == 0.0) {
            return 1.0
        }

        return sin(PI * x) / (PI * x)
    }

    /** The window over the kernel; [x] runs from -1 to 1. */
    private fun hann(x: Double): Double = 0.5 + 0.5 * cos(PI * x.coerceIn(-1.0, 1.0))

    private fun greatestCommonDivisor(first: Int, second: Int): Int =
        if (second == 0) first else greatestCommonDivisor(second, first % second)

    private companion object {
        /** In cycles per sample. */
        const val NYQUIST = 0.5
        const val CUTOFF_MARGIN = 0.95
        const val KERNEL_CROSSINGS = 8
    }
}
