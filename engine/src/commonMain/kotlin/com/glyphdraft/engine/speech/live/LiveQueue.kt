package com.glyphdraft.engine.speech.live

import kotlin.time.Duration.Companion.seconds

/**
 * What the recognizer still has to do, in order. A reading that has not begun gives way to a newer one of the same
 * window. When more than [MOST_WAITING] of speech waits, the windows that wait are given up, so that the text stays near
 * what is said and the sound of a long recording does not fill the memory: the recording is read again afterwards.
 */
internal class LiveQueue {
    private val tasks = ArrayDeque<LiveTask>()

    val isEmpty: Boolean get() = tasks.isEmpty()

    fun add(task: LiveTask) {
        val last = tasks.lastOrNull()
        if (task.chunk != null && last?.chunk != null && !last.finishes && last.from == task.from) {
            tasks.removeLast()
        }

        if (tasks.sumOf { it.soundingFrames } > MOST_WAITING.frames) {
            giveUpFor(task)
        } else {
            tasks.addLast(task)
        }
    }

    fun next(): LiveTask? = tasks.removeFirstOrNull()

    /**
     * Drops every reading that waits. Of the windows only their ends stay, and [newest]. An end whose window was read, or
     * is being read now, is not touched: that text is whole.
     */
    private fun giveUpFor(newest: LiveTask) {
        val unread = tasks.filter { it.chunk != null }.map { it.from }.toSet()
        val ends = tasks.filter { it.finishes }.map { if (it.from in unread) it.givenUp() else it }
        tasks.clear()
        tasks.addAll(ends)
        tasks.addLast(if (newest.chunk == null && newest.from in unread) newest.givenUp() else newest)
    }

    private fun LiveTask.givenUp(): LiveTask = copy(chunk = null, isFollowed = false, isGivenUp = true)

    private val LiveTask.soundingFrames: Int get() = chunk?.soundingFrames ?: 0

    private companion object {
        val MOST_WAITING = 60.seconds
    }
}
