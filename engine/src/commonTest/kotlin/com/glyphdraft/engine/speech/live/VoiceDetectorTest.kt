package com.glyphdraft.engine.speech.live

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.speech.Signals
import com.glyphdraft.engine.speech.SpeechChunk
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs

class VoiceDetectorTest {
    private val network = FakeVoice()
    private val detector = VoiceDetector(network)

    @Test
    fun framesAndBlocksAreTheSameHoweverTheSoundArrives() {
        val sound = FloatArray(4 * SpeechChunk.FRAME + 100) { it / 10_000f }

        for (piece in listOf(1, 160, 512, 1600, 1601, sound.size)) {
            val network = FakeVoice()
            val detector = VoiceDetector(network)
            val frames = sound.toList().chunked(piece).flatMap { heard(detector, it.toFloatArray()) }

            assertEquals(4, frames.size, "pieces of $piece")
            assertContentEquals(sound.copyOf(4 * SpeechChunk.FRAME), Signals.join(frames.map { it.samples }), "pieces of $piece")
            assertContentEquals(sound.copyOf(12 * VoiceNetwork.BLOCK), Signals.join(network.blocks), "pieces of $piece")
        }
    }

    @Test
    fun speechStartsAtAHighProbabilityAndEndsAtALowOne() {
        // Each value is as long as 25 blocks, which are 8 frames.
        val probabilities = listOf(0.49f, 0.5f, 0.35f, 0.34f, 0.49f)
        val sound = Signals.join(probabilities.map { value -> FloatArray(25 * VoiceNetwork.BLOCK) { value } })

        val frames = heard(detector, sound)

        assertEquals(listOf(false, true, true, false, false).flatMap { speech -> List(8) { speech } }, frames.map { it.isSpeech })
    }

    @Test
    fun aFailureOfTheModelIsTheResult() {
        val broken = Outcome.Failure("broken")
        network.failure = broken

        assertEquals(broken, detector.hear(LiveSounds.speech(1.0)))
    }

    private fun heard(detector: VoiceDetector, samples: FloatArray): List<HeardFrame> =
        assertIs<Outcome.Success<List<HeardFrame>>>(detector.hear(samples)).value
}
