package com.glyphdraft.engine.speech

/**
 * Notices a model that writes the same ids over and over, which Whisper does on sound it cannot read: a group of ids
 * [MIN_REPEATS] times in a row, and at least [MIN_IDS] ids in all, so that a word said twice or thrice stays.
 */
internal object RepetitionGuard {
    private const val MIN_REPEATS = 4
    private const val MIN_IDS = 12

    /** How many ids at the end of [ids] only repeat the group before them; 0 when [ids] does not end in a loop. */
    fun surplus(ids: List<Int>): Int {
        for (period in 1..ids.size / MIN_REPEATS) {
            val repeats = maxOf(MIN_REPEATS, (MIN_IDS + period - 1) / period)
            val length = period * repeats
            if (length > ids.size) {
                continue
            }

            if ((ids.size - length until ids.size - period).all { ids[it] == ids[it + period] }) {
                return length - period
            }
        }

        return 0
    }
}
