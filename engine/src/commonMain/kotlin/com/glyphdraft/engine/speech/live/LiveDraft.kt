package com.glyphdraft.engine.speech.live

import com.glyphdraft.core.LiveSegment
import com.glyphdraft.core.LiveSpeechState
import com.glyphdraft.engine.layout.CjkText
import com.glyphdraft.engine.speech.Transcript

/** The text of a live recording: the finished windows, and the open one with what its last reading gave. */
internal class LiveDraft {
    private val transcript = Transcript()
    private val finished = ArrayList<LiveSegment>()
    private var open: LiveTask? = null
    private var openText = ""
    private var settledLength = 0

    /** Takes what the window of the [task] says now, the [text]; the same text again when it was not read. */
    fun take(task: LiveTask, text: String = openText) {
        settledLength = AgreedText.length(openText, text)
        open = task
        openText = if (task.isGivenUp) "$text$GAP" else text
        if (task.finishes) {
            finish(task)
        }
    }

    /** [state] with the text as it is now. */
    fun shownIn(state: LiveSpeechState): LiveSpeechState {
        val task = open
        if (task == null || openText.isEmpty()) {
            return state.copy(segments = finished.toList(), text = transcript.text, settledLength = transcript.text.length)
        }

        val text = transcript.textWith(openText, task.afterPause)

        return state.copy(
            segments = finished + segmentOf(task, isFinished = false),
            text = text,
            settledLength = if (settledLength == 0) transcript.text.length else text.length - openText.length + settledLength,
        )
    }

    private fun finish(task: LiveTask) {
        transcript.add(openText, task.afterPause)
        if (openText.isNotEmpty()) {
            finished.add(segmentOf(task, isFinished = true))
        }
        open = null
        openText = ""
        settledLength = 0
    }

    private fun segmentOf(task: LiveTask, isFinished: Boolean) =
        LiveSegment(timeOf(task.from), timeOf(task.to), openText, isFinished)

    private companion object {
        /** Stands where speech was given up. */
        const val GAP = "…"
    }
}

/** Compares two readings of the same window. */
internal object AgreedText {
    private class Word(val text: String, val end: Int)

    /**
     * How much of the start of [now] says the same as [before]: until the last word that both have. Letter case and the
     * marks between the words do not count; each Chinese or Japanese character is a word.
     */
    fun length(before: String, now: String): Int {
        val earlier = wordsOf(before)
        val words = wordsOf(now)
        val agreed = words.zip(earlier).takeWhile { (word, other) -> word.text == other.text }.size

        return when (agreed) {
            0 -> 0
            words.size -> now.length
            else -> words[agreed - 1].end
        }
    }

    private fun wordsOf(text: String): List<Word> {
        val words = ArrayList<Word>()
        var start = 0
        for (at in 0..text.length) {
            val goesOn = at < text.length && text[at].isLetterOrDigit() && !CjkText.isCjk(text[at])
            if (goesOn) {
                continue
            }

            if (at > start) {
                words.add(Word(text.substring(start, at).lowercase(), at))
            }
            if (at < text.length && text[at].isLetterOrDigit()) {
                words.add(Word(text[at].toString(), at + 1))
            }
            start = at + 1
        }

        return words
    }
}
