package com.glyphdraft.engine.speech

import com.glyphdraft.core.Outcome
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.assertIs

/** Test sounds and what can be measured on them. */
internal object Signals {
    fun tone(rate: Int, hertz: Double, samples: Int, amplitude: Float = 0.5f): FloatArray =
        FloatArray(samples) { (amplitude * sin(2.0 * PI * hertz * it / rate)).toFloat() }

    /** The root mean square; a sine of amplitude `a` has `a / sqrt(2)`. */
    fun level(samples: FloatArray): Double {
        if (samples.isEmpty()) {
            return 0.0
        }

        return sqrt(samples.sumOf { it.toDouble() * it } / samples.size)
    }

    /** The frequency of a clean tone at [rate], from the times it crosses zero upwards. */
    fun frequency(samples: FloatArray, rate: Int): Double {
        val crossings = (1 until samples.size).filter { samples[it - 1] < 0f && samples[it] >= 0f }
        if (crossings.size < 2) {
            return 0.0
        }

        return (crossings.size - 1).toDouble() * rate / (crossings.last() - crossings.first())
    }

    /** The samples without the first and last tenth, where a filter or a codec is settling. */
    fun middle(samples: FloatArray): FloatArray = samples.copyOfRange(samples.size / 10, samples.size - samples.size / 10)

    /** Everything [audio] gives; every read must succeed. */
    fun readAll(audio: AudioSamples): FloatArray {
        val pieces = mutableListOf<FloatArray>()
        while (true) {
            val piece = assertIs<Outcome.Success<FloatArray>>(audio.read()).value
            if (piece.isEmpty()) {
                break
            }

            pieces += piece
        }

        return join(pieces)
    }

    fun join(pieces: List<FloatArray>): FloatArray {
        val all = FloatArray(pieces.sumOf { it.size })
        var at = 0
        for (piece in pieces) {
            piece.copyInto(all, at)
            at += piece.size
        }

        return all
    }
}
