package com.glyphdraft.engine.speech

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ResamplerTest {
    private val rates = listOf(8_000, 11_025, 16_000, 22_050, 24_000, 32_000, 44_100, 48_000, 96_000)

    @Test
    fun aToneKeepsItsShapeAtTheNewRate() {
        for (rate in rates) {
            val output = resample(rate, Signals.tone(rate, TONE, rate))

            assertEquals(MODEL_RATE, output.size, "one second from $rate Hz")
            val expected = Signals.tone(MODEL_RATE, TONE, MODEL_RATE)
            val worst = (EDGE until output.size - EDGE).maxOf { abs(output[it] - expected[it]) }
            assertTrue(worst < TOLERANCE, "$rate Hz: off by $worst")
        }
    }

    @Test
    fun theOutputDoesNotDependOnHowTheInputIsCut() {
        for (rate in rates) {
            val input = Signals.tone(rate, TONE, rate / 2)
            for (pieceSize in listOf(1, 7, 1_000)) {
                val resampler = Resampler(rate)
                val pieces = input.indices.step(pieceSize).map {
                    resampler.process(input.copyOfRange(it, minOf(it + pieceSize, input.size)))
                }

                val output = Signals.join(pieces + resampler.finish())

                assertContentEquals(resample(rate, input), output, "$rate Hz in pieces of $pieceSize")
            }
        }
    }

    @Test
    fun aToneAboveTheNewNyquistRateIsRemoved() {
        for (rate in listOf(32_000, 44_100, 48_000)) {
            val output = resample(rate, Signals.tone(rate, TOO_HIGH, rate))

            val level = Signals.level(Signals.middle(output))
            assertTrue(level < TOLERANCE, "$rate Hz: $level of the tone that cannot be carried is left")
        }
    }

    private fun resample(rate: Int, input: FloatArray): FloatArray {
        val resampler = Resampler(rate)

        return resampler.process(input) + resampler.finish()
    }

    private companion object {
        const val MODEL_RATE = AudioSamples.SAMPLE_RATE
        const val TONE = 440.0
        const val TOO_HIGH = 11_000.0
        const val EDGE = 200
        const val TOLERANCE = 0.01f
    }
}
