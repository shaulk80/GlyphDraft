package com.glyphdraft.engine.speech

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpeechLevellerTest {
    @Test
    fun aStretchIsBroughtUpToTheTargetByFortyDecibelsAtMostAndNothingIsMadeQuieter() {
        // The peak of a steady tone, and the peak it has afterwards.
        val cases = listOf(0.007f to 0.7f, 0.07f to 0.7f, 0.001f to 0.1f, 0.7f to 0.7f, 0.95f to 0.95f, 0f to 0f)

        for ((before, after) in cases) {
            val levelled = SpeechLeveller.level(tone(seconds = 2.0, before))

            assertEquals(after, peak(levelled), absoluteTolerance = 0.005f, "a tone with a peak of $before")
        }
    }

    @Test
    fun aQuietStretchBesideALoudOneIsBroughtUpAndTheLoudOneStaysAsItIs() {
        val loud = tone(seconds = 3.0, amplitude = 0.7f)
        val quiet = tone(seconds = 4.0, amplitude = 0.01f)

        val levelled = SpeechLeveller.level(Signals.join(listOf(loud, quiet)))

        assertContentEquals(loud, levelled.copyOfRange(0, loud.size))
        // Past the second that the loud stretch reaches into.
        assertEquals(0.7f, peak(levelled.copyOfRange(loud.size + RATE * 2, levelled.size)), absoluteTolerance = 0.005f)
    }

    @Test
    fun theGainMovesEvenlyAndNoSampleEndsAboveTheTarget() {
        // Loud and quiet in turns, shorter and longer than the reach of a peak.
        val parts = listOf(0.3 to 0.005f, 2.5 to 0.6f, 0.05 to 0.001f, 4.0 to 0.02f, 0.2 to 0.7f, 3.0 to 0.001f)
        val samples = Signals.join(parts.map { (seconds, amplitude) -> tone(seconds, amplitude) })

        val levelled = SpeechLeveller.level(samples)

        assertEquals(samples.size, levelled.size)
        assertTrue(peak(levelled) <= 0.7f + 0.001f, "peak ${peak(levelled)}")
        // A click would be a jump of the gain between two samples.
        val gains = samples.indices.filter { abs(samples[it]) > 0.0005f }.map { it to levelled[it] / samples[it] }
        val largestStep = gains.zipWithNext().filter { (a, b) -> b.first == a.first + 1 }.maxOf { (a, b) -> abs(b.second - a.second) }
        assertTrue(largestStep < 0.1f, "largest step of the gain: $largestStep")
    }

    @Test
    fun noAudioStaysNoAudio() {
        assertEquals(0, SpeechLeveller.level(FloatArray(0)).size)
    }

    private fun tone(seconds: Double, amplitude: Float): FloatArray = Signals.tone(RATE, HERTZ, (seconds * RATE).toInt(), amplitude)

    private fun peak(samples: FloatArray): Float = samples.maxOf { abs(it) }

    private companion object {
        const val RATE = AudioSamples.SAMPLE_RATE
        const val HERTZ = 250.0
    }
}
