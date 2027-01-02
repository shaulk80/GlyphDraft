package com.glyphdraft.engine.speech.live

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.speech.SpeechChunk
import kotlin.math.min

/** The neural part of the voice detector. It remembers what it heard before. */
internal interface VoiceNetwork : AutoCloseable {
    /** How likely the next [BLOCK] samples are speech, from 0 to 1. Blocks for less than a millisecond. */
    fun probability(block: FloatArray): Outcome<Float>

    companion object {
        /** 32 ms. */
        const val BLOCK = 512
    }
}

/** [SpeechChunk.FRAME] samples and whether someone speaks in them. */
internal class HeardFrame(val samples: FloatArray, val isSpeech: Boolean)

/**
 * Cuts sound that arrives piece by piece into frames and tells which of them are speech. Speech starts at a probability
 * of [STARTS] and ends below [ENDS], as in Silero's own code; a frame with any speech in it counts as speech.
 */
internal class VoiceDetector(private val network: VoiceNetwork) {
    private val frame = FloatArray(SpeechChunk.FRAME)
    private var frameSize = 0
    private val block = FloatArray(VoiceNetwork.BLOCK)
    private var blockSize = 0
    private var isSpeaking = false
    private var hasSpeech = false

    /** Takes the next [samples] and returns the frames that are complete now. */
    fun hear(samples: FloatArray): Outcome<List<HeardFrame>> {
        val frames = ArrayList<HeardFrame>()
        var from = 0
        while (from < samples.size) {
            val count = min(samples.size - from, min(frame.size - frameSize, block.size - blockSize))
            samples.copyInto(frame, frameSize, from, from + count)
            samples.copyInto(block, blockSize, from, from + count)
            frameSize += count
            blockSize += count
            from += count

            if (blockSize == block.size) {
                val failure = judgeBlock()
                if (failure != null) {
                    return failure
                }
            }
            if (frameSize == frame.size) {
                frames.add(HeardFrame(frame.copyOf(), hasSpeech))
                frameSize = 0
                hasSpeech = false
            }
        }

        return Outcome.Success(frames)
    }

    /** Null on success. */
    private fun judgeBlock(): Outcome.Failure? {
        blockSize = 0
        when (val probability = network.probability(block)) {
            is Outcome.Failure -> return probability
            is Outcome.Success -> isSpeaking = probability.value >= if (isSpeaking) ENDS else STARTS
        }
        hasSpeech = hasSpeech || isSpeaking

        return null
    }

    private companion object {
        const val STARTS = 0.5f
        const val ENDS = 0.35f
    }
}
