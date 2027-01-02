package com.glyphdraft.engine.speech

/**
 * One piece of audio for one window of the model: at most 30 s that hold some sound. [afterPause] is true when a long
 * pause stands before it; [endSample] is where it ends, counted from the start of the whole audio. [quiet] tells for
 * every frame of [FRAME] samples whether it is quiet.
 */
internal class SpeechChunk(
    val samples: FloatArray,
    val afterPause: Boolean,
    val endSample: Long,
    private val quiet: BooleanArray,
) {
    /** How long the chunk is without its quiet frames. */
    val soundingSeconds: Double get() = soundingFrames.toDouble() * FRAME / AudioSamples.SAMPLE_RATE
    val soundingFrames: Int get() = quiet.count { !it }

    /** The chunk cut in two in the longest pause of its middle half; empty when there is no pause. */
    fun halves(): List<FloatArray> {
        val at = middleOfLongestPause(quiet, quiet.size / 4, quiet.size * 3 / 4) ?: return emptyList()
        val sample = at * FRAME

        return listOf(samples.copyOfRange(0, sample), samples.copyOfRange(sample, samples.size))
    }

    companion object {
        /** 0.1 s. */
        const val FRAME = AudioSamples.SAMPLE_RATE / 10

        /** 0.3 s: shorter quiet is part of a word or of the flow of a sentence. */
        private const val MIN_PAUSE_FRAMES = 3

        /**
         * The middle of the longest run of [quiet] frames from [from] until [to], of equals the last; null when none is as
         * long as a pause. The longest one is the likeliest end of a sentence: a window that starts in the middle of one
         * often gets only that rest written down, and what follows it is left out.
         */
        fun middleOfLongestPause(quiet: BooleanArray, from: Int, to: Int): Int? {
            var length = 0
            var best = MIN_PAUSE_FRAMES
            var middle: Int? = null
            for (frame in from until to) {
                length = if (quiet[frame]) length + 1 else 0
                if (length >= best) {
                    best = length
                    middle = frame - length / 2
                }
            }

            return middle
        }
    }
}
