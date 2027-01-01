package spike

import com.glyphdraft.engine.speech.SpeechChunk
import com.glyphdraft.engine.speech.Transcript
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.Future

/** Something the recognizer has to do: read the frames [from] until [to] of the audio, or only finish what is shown. */
data class Job(val from: Int, val to: Int, val commits: Boolean, val careful: Boolean, val afterPause: Boolean, val hold: Boolean = false, val reads: Boolean = true)

/** A [job] that is done: started, finished (seconds since the start of the audio) and what was read. */
class Done(val job: Job, val started: Double, val finished: Double, val text: String)

/** The one thread of the recognizer. A draft that has not begun gives way to a newer job over the same window. */
interface Worker : AutoCloseable {
    fun submit(job: Job, now: Double)

    /** What has been finished until [now]. */
    fun poll(now: Double): List<Done>

    fun isIdle(now: Double): Boolean

    /** Everything still to be done. */
    fun drain(): List<Done>
}

private class Pending(val job: Job, val since: Double)

private fun MutableList<Pending>.enqueue(job: Job, now: Double) {
    val last = lastOrNull()?.job
    if (last != null && last.reads && !last.commits && last.from == job.from && job.reads) {
        removeAt(lastIndex)
    }
    add(Pending(job, now))
}

/**
 * Reads at once and only counts how long it took: an audio is through as fast as the computer can read it.
 * `-Dslower=2` counts every reading double, for a computer half as fast.
 */
class CountingWorker(private val read: (Job) -> String) : Worker {
    private val slower = System.getProperty("slower", "1").toDouble()
    private val pending = ArrayList<Pending>()
    private var freeAt = 0.0
    private val done = ArrayList<Done>()

    override fun submit(job: Job, now: Double) = pending.enqueue(job, now)

    override fun poll(now: Double): List<Done> {
        while (pending.isNotEmpty() && maxOf(freeAt, pending.first().since) <= now) {
            runFirst()
        }
        val ready = done.filter { it.finished <= now }
        done.removeAll(ready)

        return ready
    }

    override fun isIdle(now: Double): Boolean = pending.isEmpty() && freeAt <= now

    override fun drain(): List<Done> {
        while (pending.isNotEmpty()) {
            runFirst()
        }

        return done.toList().also { done.clear() }
    }

    private fun runFirst() {
        val next = pending.removeAt(0)
        val started = maxOf(freeAt, next.since)
        val clock = System.nanoTime()
        val text = read(next.job)
        freeAt = started + slower * (System.nanoTime() - clock) / 1e9
        done.add(Done(next.job, started, freeAt, text))
    }

    override fun close() = Unit
}

/** Reads on a thread of its own while the audio goes on. [clock] gives the seconds since the start of the audio. */
class ThreadWorker(private val clock: () -> Double, private val read: (Job) -> String) : Worker {
    private val executor = Executors.newSingleThreadExecutor()
    private val pending = ArrayList<Pending>()
    private var running: Future<Done>? = null

    override fun submit(job: Job, now: Double) = pending.enqueue(job, now)

    override fun poll(now: Double): List<Done> {
        val ready = ArrayList<Done>()
        if (running?.isDone == true) {
            running?.get()?.let { ready.add(it) }
            running = null
        }
        if (running == null && pending.isNotEmpty()) {
            val job = pending.removeAt(0).job
            running =
                executor.submit(
                    Callable {
                        val started = clock()
                        val text = read(job)
                        Done(job, started, clock(), text)
                    },
                )
        }

        return ready
    }

    override fun isIdle(now: Double): Boolean = running == null && pending.isEmpty()

    override fun drain(): List<Done> {
        val all = ArrayList<Done>()
        while (!isIdle(0.0)) {
            all += poll(0.0)
            Thread.sleep(10)
        }

        return all
    }

    override fun close() = executor.shutdown()
}

/** Follows the sound frame by frame and asks the worker to read, by the [rule]. */
class Cutter(private val rule: Rule, private val levels: FloatArray, private val timeline: Timeline, private val worker: Worker) {
    private val pause = Math.round(rule.pause * FRAMES_PER_SECOND).toInt()
    private val commit = Math.round(rule.commit * FRAMES_PER_SECOND).toInt()
    private val interim = Math.round(rule.interim * FRAMES_PER_SECOND).toInt()
    private val max = Math.round(rule.max * FRAMES_PER_SECOND).toInt()
    private var from = 0
    private var open = false
    private var afterPause = false
    private var quietRun = 0
    private var unread = 0

    fun take(frame: Int, now: Double) {
        val sounds = timeline.sounding[frame]
        if (!open) {
            if (sounds) {
                open = true
                afterPause = quietRun >= LONG_PAUSE
                from = maxOf(from, frame - LEAD_IN)
                unread = 0
            } else {
                quietRun++
                return
            }
        }
        quietRun = if (sounds) 0 else quietRun + 1
        if (sounds) {
            unread++
        }

        val length = frame + 1 - from
        if (quietRun == pause && unread > 0) {
            val commits = length >= commit
            // Of the pause a little is given to the model, as the product does.
            ask(frame + 1 - quietRun + minOf(quietRun, LEAD_IN), commits, careful = true, now)
            if (commits) {
                close(frame + 1)
            }
        } else if (quietRun == LONG_PAUSE) {
            worker.submit(Job(from, frame + 1, commits = true, careful = false, afterPause, reads = false), now)
            close(frame + 1)
        } else if (length >= max) {
            cut(frame + 1, now)
        } else if (interim > 0 && unread >= interim && worker.isIdle(now)) {
            ask(frame + 1, commits = false, careful = false, now)
        }
    }

    fun finish(now: Double) {
        if (!open) {
            return
        }

        if (unread > 0) {
            ask(timeline.sounding.size, commits = true, careful = true, now)
        } else {
            worker.submit(Job(from, timeline.sounding.size, commits = true, careful = false, afterPause, reads = false), now)
        }
    }

    private fun ask(to: Int, commits: Boolean, careful: Boolean, now: Double) {
        worker.submit(Job(from, to, commits, careful, afterPause), now)
        unread = 0
    }

    private fun close(to: Int) {
        from = to
        open = false
    }

    private fun cut(to: Int, now: Double) {
        val length = to - from
        val quiet = BooleanArray(length) { !timeline.sounding[from + it] }
        val at = from + (SpeechChunk.middleOfLongestPause(quiet, length / 2, length) ?: quietest(length))
        // The rest is read right after it, so that no words leave the screen in between.
        worker.submit(Job(from, at, commits = true, careful = true, afterPause, hold = true), now)
        from = at
        afterPause = false
        ask(to, commits = false, careful = false, now)
    }

    private fun quietest(length: Int): Int =
        (length / 2 until length - 1).minByOrNull { levels[from + it - 1] + levels[from + it] + levels[from + it + 1] } ?: (length - 1)

    private companion object {
        const val LONG_PAUSE = 20
        const val LEAD_IN = 2
    }
}

/** What the user sees: finished text, then the text of the open window; and how it came about. */
class Screen(private val timeline: Timeline, private val cjk: Boolean) {
    private val finished = Transcript()
    private var draft = ""
    private var draftAfterPause = false
    private var shown: List<String> = emptyList()
    private var covered = 0

    /** For every sounding frame how long it took until a text that had heard it was shown. */
    val delays = ArrayList<Double>()
    var rewritten = 0
        private set
    var updates = 0
        private set
    var busy = 0.0
        private set
    val readings = ArrayList<Double>()

    /** The finished texts, for a translation beside. */
    val pieces = ArrayList<String>()
    val text: String get() = finished.text

    /** Every reading: from, to, started, finished (s), commits, after a pause in the speech, the text. */
    val log = ArrayList<String>()

    fun take(done: Done) {
        val job = done.job
        log.add(listOf(seconds(job.from), seconds(job.to), done.started, done.finished, job.commits, job.careful, job.reads, job.hold, done.text.replace('\n', ' ')).joinToString("\t"))
        if (job.reads) {
            busy += done.finished - done.started
            readings.add(done.finished - done.started)
            draft = done.text
            draftAfterPause = job.afterPause
        }
        if (job.commits) {
            finished.add(draft, draftAfterPause)
            if (draft.isNotEmpty()) {
                pieces.add(draft)
            }
            draft = ""
        }
        if (!job.hold) {
            show(job.to, done.finished)
        }
    }

    private fun show(to: Int, at: Double) {
        for (frame in covered until to) {
            if (timeline.sounding.getOrElse(frame) { false }) {
                delays.add(at - seconds(frame + 1))
            }
        }
        covered = maxOf(covered, to)

        val words = wordsOf(finished.text + " " + draft)
        if (words == shown) {
            return
        }

        updates++
        rewritten += shown.size - kept(shown, words)
        shown = words
    }

    private fun wordsOf(text: String): List<String> {
        val plain = text.lowercase().map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("")
        if (cjk) {
            return plain.filterNot { it == ' ' }.map { it.toString() }
        }

        return plain.split(' ').filter { it.isNotEmpty() }
    }

    /** How many words of [old] are still there, in their order (the longest common subsequence after the common start). */
    private fun kept(old: List<String>, new: List<String>): Int {
        var same = 0
        while (same < minOf(old.size, new.size) && old[same] == new[same]) {
            same++
        }
        val a = old.drop(same)
        val b = new.drop(same)
        var row = IntArray(b.size + 1)
        for (word in a) {
            val next = IntArray(b.size + 1)
            for (j in b.indices) {
                next[j + 1] = if (word == b[j]) row[j] + 1 else maxOf(row[j + 1], next[j])
            }
            row = next
        }

        return same + row[b.size]
    }
}
