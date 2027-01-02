package com.glyphdraft.engine.speech.live

import com.glyphdraft.core.Language
import com.glyphdraft.core.LiveSpeechState
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.map
import com.glyphdraft.engine.layout.CjkText
import com.glyphdraft.engine.speech.AudioSamples
import com.glyphdraft.engine.speech.SpeechChunk
import com.glyphdraft.engine.speech.WindowText
import java.util.Locale
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.DurationUnit
import kotlin.time.TimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource

/**
 * An audio written down live by the real [LiveSession] and the real models, on a clock of its own: the sound comes at the
 * speed at which it was spoken, a reading takes as long as it really took, [slower] times for a slower computer, and
 * nothing else takes time. So an audio is through as fast as the computer can read it. Other work on the computer spoils
 * the delays.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class LiveRun(
    private val recognizer: OnDeviceLiveRecognizer,
    private val slower: Double = 1.0,
    /** The model to begin with is kept, however slow it is. */
    private val stays: Boolean = false,
) {
    private inner class TimedReader(private val inner: LiveReader) : LiveReader {
        override suspend fun read(chunk: SpeechChunk, language: Language?, isWholePhrase: Boolean): Outcome<WindowText> {
            val started = TimeSource.Monotonic.markNow()
            val outcome = inner.read(chunk, language, isWholePhrase)
            val taken = started.elapsedNow() * slower
            readings.add(taken)
            delay(taken)

            return outcome
        }

        override fun close() {
            inner.close()
        }
    }

    private val readings = ArrayList<Duration>()

    fun of(samples: FloatArray, language: Language?, model: String): LiveReport {
        readings.clear()
        val watcher = LiveWatcher(speechIn(samples))
        runTest(timeout = TIME_LIMIT) {
            val session = session(language, model)
            val start = testTimeSource.markNow()
            val watching = launch(UnconfinedTestDispatcher(testScheduler)) { session.state.collect { watcher.see(it, start.elapsedNow()) } }

            feed(session, samples)
            while (!isDone(session.state.value)) {
                feed(session, FloatArray(AudioSamples.SAMPLE_RATE))
            }
            session.stop()
            watching.cancel()
        }

        return watcher.report(readings.toList(), timeOf(samples.size / SpeechChunk.FRAME))
    }

    private fun TestScope.session(language: Language?, model: String): LiveSession {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val offered = recognizer.modelsFor(model)
        val models = (if (stays) offered.take(1) else offered).map { LiveModel(it.id, it.finishAfter) { it.open().map(::TimedReader) } }

        return LiveSession(language, models, recognizer::openVoice, LiveDispatchers(dispatcher, dispatcher), testTimeSource) { message, _ ->
            println(message)
        }
    }

    private suspend fun feed(session: LiveSession, samples: FloatArray) {
        for (from in samples.indices step SpeechChunk.FRAME) {
            delay(FRAME_TIME)
            session.hear(samples.copyOfRange(from, minOf(samples.size, from + SpeechChunk.FRAME)))
        }
    }

    private fun isDone(state: LiveSpeechState): Boolean {
        assertNull(state.problem)

        return state.model != null && state.delay == Duration.ZERO && state.segments.all { it.isFinished }
    }

    private fun speechIn(samples: FloatArray): List<Boolean> =
        assertIs<Outcome.Success<VoiceNetwork>>(recognizer.openVoice()).value.use { voice ->
            assertIs<Outcome.Success<List<HeardFrame>>>(VoiceDetector(voice).hear(samples)).value.map { it.isSpeech }
        }

    private companion object {
        val FRAME_TIME = 100.milliseconds
        val TIME_LIMIT = 3.hours
    }
}

/** What came of a [LiveRun]. The times are in seconds. */
internal class LiveReport(
    val state: LiveSpeechState,
    private val delays: List<Double>,
    private val busy: Double,
    /** How long each reading took, in order. */
    val readings: List<Double>,
    private val rewritten: Double,
) {
    /** In the order of [HEADER]. */
    val cells: List<String>
        get() =
            listOf(
                listOf(0.5, 0.95, 1.0).joinToString { short(delays.at(it)) },
                "${short(readings.at(0.5))} (${readings.size})",
                short(busy * 100),
                short(rewritten * 100),
                state.model.orEmpty() + if (state.tookSmallerModel) ", after a slower one" else "",
            )

    private fun List<Double>.at(share: Double): Double = if (isEmpty()) 0.0 else sorted()[((size - 1) * share).toInt()]

    private fun short(value: Double): String = "%.1f".format(Locale.ROOT, value)

    companion object {
        val HEADER = listOf("delay median, 95 %, max (s)", "reading median (s) (count)", "busy %", "rewritten %", "model at the end")
    }
}

/** Sees every state of a live recording. [speech] tells for each frame whether someone speaks. */
private class LiveWatcher(private val speech: List<Boolean>) {
    private val delays = ArrayList<Double>()
    private var covered = 0
    private var shown: List<String> = emptyList()
    private var rewritten = 0
    private var last = LiveSpeechState()

    fun see(state: LiveSpeechState, now: Duration) {
        last = state
        val to = minOf(speech.size, state.segments.lastOrNull()?.end?.frames ?: 0)
        for (frame in covered until to) {
            if (speech[frame]) {
                delays.add((now - timeOf(frame + 1)).toDouble(DurationUnit.SECONDS))
            }
        }
        covered = maxOf(covered, to)

        val words = wordsOf(state.text)
        if (words != shown) {
            rewritten += shown.size - kept(shown, words)
            shown = words
        }
    }

    fun report(readings: List<Duration>, length: Duration): LiveReport {
        val seconds = readings.map { it.toDouble(DurationUnit.SECONDS) }

        return LiveReport(
            state = last,
            delays = delays,
            busy = seconds.sum() / length.toDouble(DurationUnit.SECONDS),
            readings = seconds,
            rewritten = rewritten.toDouble() / maxOf(1, shown.size),
        )
    }

    /** Words without case and marks; each Chinese or Japanese character is one. */
    private fun wordsOf(text: String): List<String> =
        text.lowercase()
            .map { character ->
                when {
                    !character.isLetterOrDigit() -> " "
                    CjkText.isCjk(character) -> " $character "
                    else -> character.toString()
                }
            }
            .joinToString("")
            .split(' ')
            .filter { it.isNotEmpty() }

    /** How many words of [old] are still in [new], in their order: the longest common subsequence after the common start. */
    private fun kept(old: List<String>, new: List<String>): Int {
        val same = old.zip(new).takeWhile { (a, b) -> a == b }.size
        val rest = new.drop(same)
        var row = IntArray(rest.size + 1)
        for (word in old.drop(same)) {
            val next = IntArray(rest.size + 1)
            for (at in rest.indices) {
                next[at + 1] = if (word == rest[at]) row[at] + 1 else maxOf(row[at + 1], next[at])
            }
            row = next
        }

        return same + row.last()
    }
}
