package com.glyphdraft.engine.speech.live

import com.glyphdraft.core.Language
import com.glyphdraft.core.LiveSpeech
import com.glyphdraft.core.LiveSpeechState
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.map
import com.glyphdraft.engine.speech.SpeechChunk
import com.glyphdraft.engine.speech.WindowText
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Where a [LiveSession] does its work: everything it knows is touched on [own] alone, which runs one thing at a time;
 * the models are opened and read on [models].
 */
internal class LiveDispatchers(val own: CoroutineDispatcher, val models: CoroutineDispatcher)

/**
 * One live recording. Two coroutines share the [queue]: one follows the sound with the voice detector and the [cutter]
 * and adds what is to be read, the other reads and shows it. The first of [models] is the one to read with; when it
 * proves too slow ([ReadingPace]) the next one takes over.
 */
internal class LiveSession(
    chosen: Language?,
    private val models: List<LiveModel>,
    private val openVoice: () -> Outcome<VoiceNetwork>,
    private val dispatchers: LiveDispatchers,
    private val clock: TimeSource,
    private val log: (String, Throwable?) -> Unit,
) : LiveSpeech {
    private val mutableState = MutableStateFlow(LiveSpeechState(language = chosen))
    private val sound = Channel<FloatArray>(Channel.UNLIMITED)
    private val newWork = Channel<Unit>(Channel.CONFLATED)
    private val queue = LiveQueue()
    private val cutter = LiveWindowCutter(finishAfter = 0)
    private val draft = LiveDraft()
    private val unread = UnreadSpeech()
    private var pace = ReadingPace()
    private var language = chosen
    private var voice: VoiceNetwork? = null
    private var reader: LiveReader? = null
    private var isReading = false

    override val state: StateFlow<LiveSpeechState> = mutableState.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.own)
    private val work = scope.launch(start = CoroutineStart.LAZY) { run() }

    init {
        // Not before everything above is there: the work may begin on another thread at once.
        work.start()
    }

    override fun hear(samples: FloatArray) {
        // Refused after the end, which is as it should be.
        sound.trySend(samples)
    }

    override fun changeLanguage(language: Language) {
        scope.launch {
            if (!work.isActive) {
                return@launch
            }

            this@LiveSession.language = language
            mutableState.update { it.copy(language = language) }
            cutter.readAgain()?.let(::ask)
        }
    }

    override suspend fun stop() {
        // Whoever asks may need the memory of the models next, so this cannot be broken off half way.
        withContext(NonCancellable) { work.cancelAndJoin() }
    }

    private suspend fun run() {
        try {
            val failure = openAll()
            if (failure == null) {
                coroutineScope {
                    launch { endOn(listen()) }
                    launch { endOn(readAll()) }
                }
            } else {
                endOn(failure)
            }
        } finally {
            sound.cancel()
            withContext(NonCancellable + dispatchers.models) {
                reader?.close()
                voice?.close()
            }
        }
    }

    /** Null on success. */
    private suspend fun openAll(): Outcome.Failure? {
        val opened = open(openVoice) { voice = it }
        if (opened is Outcome.Failure) {
            return opened
        }

        val first = models.firstOrNull() ?: return Outcome.Failure(ModelProblem.SpeechNotInstalled)
        cutter.finishAfter = first.finishAfter.frames

        return null
    }

    /** Ends the whole session: what is written stays, and the recording does not know of it. */
    private fun endOn(failure: Outcome.Failure) {
        log("live text has stopped: ${failure.message}", failure.cause)
        mutableState.update { it.copy(problem = failure.problem, delay = Duration.ZERO, isFarBehind = false) }
        work.cancel()
    }

    /** Follows the sound until something fails. */
    private suspend fun listen(): Outcome.Failure {
        val detector = VoiceDetector(checkNotNull(voice) { "the detector is opened before" })
        while (true) {
            when (val frames = detector.hear(sound.receive())) {
                is Outcome.Failure -> return frames
                is Outcome.Success -> frames.value.forEach(::take)
            }
        }
    }

    private fun take(frame: HeardFrame) {
        if (frame.isSpeech) {
            unread.heard(cutter.position)
        }
        val isIdle = reader != null && !isReading && queue.isEmpty
        cutter.take(frame, isIdle).forEach(::ask)
        showDelay()
    }

    private fun ask(task: LiveTask) {
        queue.add(task)
        newWork.trySend(Unit)
    }

    /** Does what is in the queue until something fails. */
    private suspend fun readAll(): Outcome.Failure {
        for (model in models) {
            val failure = use(model) ?: readUntilTooSlow(isLast = model == models.last())
            if (failure != null) {
                return failure
            }

            log("live text: ${model.id} is too slow for this device", null)
        }

        return Outcome.Failure("no speech model is left")
    }

    /** Opens [model] in place of the one before. Null on success. */
    private suspend fun use(model: LiveModel): Outcome.Failure? {
        val before = reader
        reader = null
        // Not both at once: each takes more than a gigabyte.
        withContext(NonCancellable + dispatchers.models) {
            before?.close()
        }
        val opened = open(model.open) { reader = it }
        if (opened is Outcome.Failure) {
            return opened
        }

        cutter.finishAfter = model.finishAfter.frames
        pace = ReadingPace()
        mutableState.update { it.copy(model = model.id, tookSmallerModel = before != null) }

        return null
    }

    /**
     * What [action] opens is given to [keep] also when the work is broken off meanwhile; else nobody would close it.
     */
    private suspend fun <T> open(action: () -> Outcome<T>, keep: (T) -> Unit): Outcome<Unit> =
        withContext(NonCancellable) {
            withContext(dispatchers.models) { action() }.map(keep)
        }

    /** Null when the model is too slow and is not the last one. */
    private suspend fun readUntilTooSlow(isLast: Boolean): Outcome.Failure? {
        while (isLast || !pace.isTooSlow) {
            val task = queue.next()
            if (task == null) {
                newWork.receive()
                continue
            }

            val failure = carryOut(task)
            if (failure != null) {
                return failure
            }
        }

        return null
    }

    /** Null on success. */
    private suspend fun carryOut(task: LiveTask): Outcome.Failure? {
        val chunk = task.chunk
        if (chunk == null) {
            draft.take(task)
        } else {
            when (val read = read(chunk, task.isWholePhrase)) {
                is Outcome.Failure -> return read
                is Outcome.Success -> draft.take(task, read.value.text)
            }
        }

        unread.readUntil(task.to)
        if (!task.isFollowed) {
            mutableState.update { draft.shownIn(it).copy(language = language) }
            showDelay()
        }

        return null
    }

    private suspend fun read(chunk: SpeechChunk, isWholePhrase: Boolean): Outcome<WindowText> {
        if (chunk.soundingFrames < LEAST_SPEECH.frames) {
            return Outcome.Success(WindowText(null, "", 0))
        }

        val open = checkNotNull(reader) { "a model is opened before" }
        val asked = language
        val started = clock.markNow()
        isReading = true
        val outcome = withContext(dispatchers.models) { open.read(chunk, asked, isWholePhrase) }
        isReading = false
        pace.add(started.elapsedNow())
        if (outcome is Outcome.Success && language == null && chunk.soundingFrames >= ENOUGH_FOR_LANGUAGE.frames) {
            language = outcome.value.language
        }

        return outcome
    }

    private fun showDelay() {
        val delay = unread.delayAt(cutter.position)
        val isFarBehind = unread.isFarBehind(delay)
        mutableState.update { it.copy(delay = delay.inWholeSeconds.seconds, isFarBehind = isFarBehind) }
    }

    private companion object {
        /** Less is a cough or a click, of which the model would only make words up (#93). */
        val LEAST_SPEECH = 300.milliseconds

        /** From here on the language that the model hears is nearly always right (docs/spikes/m14-live-text.md). */
        val ENOUGH_FOR_LANGUAGE = 3.seconds
    }
}
