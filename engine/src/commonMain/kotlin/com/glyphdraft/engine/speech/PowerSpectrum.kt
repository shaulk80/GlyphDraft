package com.glyphdraft.engine.speech

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The power spectrum of a real frame of [SIZE] samples. The size is Whisper's and not a power of two, so this is a
 * radix-2 FFT of four stages over 16 plain DFTs of 25 samples. It keeps its work arrays: one instance per caller.
 */
internal class PowerSpectrum {
    private val real = DoubleArray(SIZE)
    private val imaginary = DoubleArray(SIZE)

    /** Fills [power] (up to [SIZE] values; [BINS] are distinct) with the squared magnitudes of the spectrum of [frame]. */
    fun of(frame: DoubleArray, power: DoubleArray) {
        for (block in 0 until BLOCKS) {
            transformBlock(frame, REVERSED[block], block * BASE)
        }

        var length = 2 * BASE
        while (length <= SIZE) {
            combine(length)
            length *= 2
        }

        for (k in power.indices) {
            power[k] = real[k] * real[k] + imaginary[k] * imaginary[k]
        }
    }

    /** The DFT of every [BLOCKS]th sample of [frame] from [offset] on, written from [start] on. */
    private fun transformBlock(frame: DoubleArray, offset: Int, start: Int) {
        for (k in 0 until BASE) {
            var re = 0.0
            var im = 0.0
            for (j in 0 until BASE) {
                val angle = (k * j % BASE) * BLOCKS
                val sample = frame[offset + j * BLOCKS]
                re += sample * cosines[angle]
                im -= sample * sines[angle]
            }

            real[start + k] = re
            imaginary[start + k] = im
        }
    }

    /** Joins pairs of transforms of half of [length] into transforms of [length]. */
    private fun combine(length: Int) {
        val half = length / 2
        val step = SIZE / length
        for (start in 0 until SIZE step length) {
            for (k in 0 until half) {
                val c = cosines[k * step]
                val s = sines[k * step]
                val even = start + k
                val odd = even + half
                val re = c * real[odd] + s * imaginary[odd]
                val im = c * imaginary[odd] - s * real[odd]
                real[odd] = real[even] - re
                imaginary[odd] = imaginary[even] - im
                real[even] += re
                imaginary[even] += im
            }
        }
    }

    companion object {
        const val SIZE = 400
        const val BINS = SIZE / 2 + 1
        private const val BLOCKS = 16
        private const val BASE = SIZE / BLOCKS

        private val cosines = DoubleArray(SIZE) { cos(2 * PI * it / SIZE) }
        private val sines = DoubleArray(SIZE) { sin(2 * PI * it / SIZE) }

        // The four bits of the block number in reverse order, the order a radix-2 FFT needs its inputs in.
        private val REVERSED = intArrayOf(0, 8, 4, 12, 2, 10, 6, 14, 1, 9, 5, 13, 3, 11, 7, 15)
    }
}
