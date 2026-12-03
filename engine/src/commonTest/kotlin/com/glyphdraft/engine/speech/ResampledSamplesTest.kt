package com.glyphdraft.engine.speech

import com.glyphdraft.core.Outcome
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class ResampledSamplesTest {
    private class FakeSource(blocks: List<Outcome<PcmBlock?>>) : PcmSource {
        private val left = blocks.toMutableList()
        var closed = false

        override val duration: Duration = 3.seconds

        override fun read(): Outcome<PcmBlock?> = left.removeFirstOrNull() ?: Outcome.Success(null)

        override fun close() {
            closed = true
        }
    }

    private fun block(vararg samples: Float, rate: Int = MODEL_RATE, channels: Int = 1) =
        Outcome.Success(PcmBlock(samples, rate, channels))

    @Test
    fun theChannelsAreAveragedToOne() {
        val cases =
            listOf(
                1 to floatArrayOf(0.5f, -0.5f, 0.25f, 0.75f),
                2 to floatArrayOf(0f, 0.5f),
                4 to floatArrayOf(0.25f),
            )
        for ((channels, expected) in cases) {
            val source = FakeSource(listOf(block(0.5f, -0.5f, 0.25f, 0.75f, channels = channels)))

            val mono = Signals.readAll(ResampledSamples(source))

            assertContentEquals(expected, mono, "$channels channels")
        }
    }

    @Test
    fun aRateThatChangesInTheMiddleKeepsTheSoundOfBothParts() {
        val first = Signals.tone(8_000, 440.0, 8_000)
        val second = Signals.tone(48_000, 440.0, 48_000)
        val source = FakeSource(listOf(block(*first, rate = 8_000), block(*second, rate = 48_000)))

        val output = Signals.readAll(ResampledSamples(source))

        assertEquals(2 * MODEL_RATE, output.size)
    }

    @Test
    fun anEndedAudioStaysEnded() {
        val audio = ResampledSamples(FakeSource(listOf(block(0.5f))))
        Signals.readAll(audio)

        val again = assertIs<Outcome.Success<FloatArray>>(audio.read())

        assertEquals(0, again.value.size)
    }

    @Test
    fun aFailureOfTheSourceIsPassedOn() {
        val failure = Outcome.Failure("broken")
        val audio = ResampledSamples(FakeSource(listOf(failure)))

        assertEquals(failure, audio.read())
    }

    @Test
    fun anImpossibleFormatIsAFailure() {
        val cases = listOf(0 to 1, -1 to 1, 1_000_000 to 1, MODEL_RATE to 0, MODEL_RATE to 100)
        for ((rate, channels) in cases) {
            val audio = ResampledSamples(FakeSource(listOf(block(0.5f, rate = rate, channels = channels))))

            val outcome = audio.read()

            assertTrue(outcome is Outcome.Failure, "$channels channels at $rate Hz")
        }
    }

    @Test
    fun theDurationAndTheClosingAreThoseOfTheSource() {
        val source = FakeSource(emptyList())
        val audio = ResampledSamples(source)

        audio.close()

        assertEquals(3.seconds, audio.duration)
        assertTrue(source.closed)
    }

    private companion object {
        const val MODEL_RATE = AudioSamples.SAMPLE_RATE
    }
}
