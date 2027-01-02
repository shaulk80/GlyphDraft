package com.glyphdraft.engine.speech.live

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.speech.AudioSamples
import com.glyphdraft.engine.speech.SpeechChunk

/** Sound for the tests of live speech: what [FakeVoice] takes for speech and for quiet. */
internal object LiveSounds {
    fun speech(seconds: Double): FloatArray = FloatArray(samplesIn(seconds)) { 0.5f }

    fun quiet(seconds: Double): FloatArray = FloatArray(samplesIn(seconds))

    /** The frames that a detector would make of the [parts], which are whole frames long. */
    fun framesOf(vararg parts: FloatArray): List<HeardFrame> =
        parts.flatMap { part ->
            List(part.size / SpeechChunk.FRAME) { frame ->
                val samples = part.copyOfRange(frame * SpeechChunk.FRAME, (frame + 1) * SpeechChunk.FRAME)
                HeardFrame(samples, isSpeech = samples[0] != 0f)
            }
        }

    private fun samplesIn(seconds: Double): Int = (seconds * AudioSamples.SAMPLE_RATE + 0.5).toInt()
}

/** Takes the loudness of the first sample of a block for the probability of speech. */
internal class FakeVoice : VoiceNetwork {
    val blocks = ArrayList<FloatArray>()
    var failure: Outcome.Failure? = null
    var isClosed = false
        private set

    override fun probability(block: FloatArray): Outcome<Float> {
        blocks.add(block.copyOf())

        return failure ?: Outcome.Success(block[0])
    }

    override fun close() {
        isClosed = true
    }
}
