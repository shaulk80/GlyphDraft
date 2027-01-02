package com.glyphdraft.engine.speech.live

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Tells from the last [COUNT] readings whether a model is too slow for this device: when their median is over [LIMIT].
 * By this measure small takes 2.3 to 3.6 s on a computer that keeps up with it, and 4.6 s or more on one half as fast
 * (decision 0079). Fewer readings tell less: a few long sentences in a row would look like a slow computer.
 */
internal class ReadingPace {
    private val times = ArrayDeque<Duration>()

    val isTooSlow: Boolean get() = times.size == COUNT && times.sorted()[COUNT / 2] > LIMIT

    fun add(time: Duration) {
        times.addLast(time)
        if (times.size > COUNT) {
            times.removeFirst()
        }
    }

    private companion object {
        const val COUNT = 15
        val LIMIT = 4.seconds
    }
}

/** Which speech is not in the text yet, and for how long it has waited. */
internal class UnreadSpeech {
    private val frames = ArrayDeque<Int>()
    private var wasFarBehind = false

    /** There is speech in this [frame]. */
    fun heard(frame: Int) {
        frames.addLast(frame)
    }

    /** What was said before the frame [to] is in the text. */
    fun readUntil(to: Int) {
        while (frames.isNotEmpty() && frames.first() < to) {
            frames.removeFirst()
        }
    }

    /** How long the oldest of it has waited when [position] frames were heard. */
    fun delayAt(position: Int): Duration {
        val oldest = frames.firstOrNull() ?: return Duration.ZERO

        return timeOf(position - oldest)
    }

    /** Whether a [delay] is so long that the user should know. It has to go well down before it is not any more. */
    fun isFarBehind(delay: Duration): Boolean {
        wasFarBehind = delay >= if (wasFarBehind) NEAR_AGAIN else FAR

        return wasFarBehind
    }

    private companion object {
        /** The longest delay of small in the spike, on a computer that keeps up, was 12.8 s. */
        val FAR = 15.seconds
        val NEAR_AGAIN = 10.seconds
    }
}
