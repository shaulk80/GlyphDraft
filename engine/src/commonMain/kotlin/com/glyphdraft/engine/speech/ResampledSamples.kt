package com.glyphdraft.engine.speech

import com.glyphdraft.core.Outcome
import kotlin.time.Duration

/** The sound of a [PcmSource] as the models take it: the channels averaged to one, at [AudioSamples.SAMPLE_RATE]. */
class ResampledSamples(private val source: PcmSource) : AudioSamples {
    private var resampler: Resampler? = null
    private var finished = false

    override val duration: Duration?
        get() = source.duration

    override fun read(): Outcome<FloatArray> {
        while (!finished) {
            val piece =
                when (val next = source.read()) {
                    is Outcome.Failure -> return next
                    is Outcome.Success -> convert(next.value)
                }

            when (piece) {
                is Outcome.Failure -> return piece
                // A block can be too short to complete one sample: go on to the next.
                is Outcome.Success -> if (piece.value.isNotEmpty()) return piece
            }
        }

        return Outcome.Success(FloatArray(0))
    }

    override fun close() {
        source.close()
    }

    private fun convert(block: PcmBlock?): Outcome<FloatArray> {
        if (block == null) {
            finished = true
            return Outcome.Success(resampler?.finish() ?: FloatArray(0))
        }

        if (block.sampleRate !in SAMPLE_RATES || block.channels !in CHANNEL_COUNTS) {
            return Outcome.Failure(
                "The audio cannot be read: it says it has ${block.channels} channels at ${block.sampleRate} Hz.",
            )
        }

        // The rate can change within a file (a decoder may announce it late); what the old rate still owes comes first.
        val current = resampler
        if (current != null && current.inputRate == block.sampleRate) {
            return Outcome.Success(current.process(mono(block)))
        }

        val replacement = Resampler(block.sampleRate)
        resampler = replacement
        val tail = current?.finish() ?: FloatArray(0)

        return Outcome.Success(tail + replacement.process(mono(block)))
    }

    private fun mono(block: PcmBlock): FloatArray {
        val channels = block.channels
        if (channels == 1) {
            return block.samples
        }

        return FloatArray(block.samples.size / channels) { frame ->
            var sum = 0f
            for (channel in 0 until channels) {
                sum += block.samples[frame * channels + channel]
            }

            sum / channels
        }
    }

    private companion object {
        val SAMPLE_RATES = 1_000..768_000
        val CHANNEL_COUNTS = 1..32
    }
}
