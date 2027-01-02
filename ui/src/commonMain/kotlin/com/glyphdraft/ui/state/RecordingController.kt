package com.glyphdraft.ui.state

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioRecorder
import com.glyphdraft.core.AudioSaver
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.Language
import com.glyphdraft.core.LiveSpeech
import com.glyphdraft.core.LiveSpeechRecognizer
import com.glyphdraft.core.LiveSpeechState
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.Recording
import com.glyphdraft.core.RunningRecording
import com.glyphdraft.core.valueOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What the app needs to record: the [recorder] and the [live] recognizer from the composition root, and the platform's
 * [saver]. [nameNow] is what a recording is called that starts now, like a file name.
 */
class RecordingHost(
    val recorder: AudioRecorder,
    val live: LiveSpeechRecognizer,
    val saver: AudioSaver,
    val nameNow: suspend () -> String,
)

/** What only the [AppController] can do for a recording, because it holds the jobs and the engines. */
internal interface RecordingHelp {
    /** Runs [work] as the one thing that the app does, unless something runs already. */
    fun run(activity: Activity, work: suspend () -> Unit)

    /** Writes the chosen audio down, and then translates the text when [AppState.translatesAfter] says so. */
    suspend fun recognize()

    suspend fun detectLanguage(text: String): Language?
}

/**
 * Recording in the studio, as the user works with it (decision 0077): the questions before it, the live text while it
 * goes on, the second reading after Stop, and the recording that is there until it is saved or let go.
 */
internal class RecordingController(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<AppState>,
    private val host: RecordingHost,
    private val start: RecordingStart,
    private val questions: RecordingQuestions,
    private val help: RecordingHelp,
) {
    /** What follows when the running recording ends. */
    private enum class Ending { WriteDown, Nothing }

    private val ending = MutableStateFlow<Ending?>(null)
    private var live: LiveSpeech? = null

    fun answer(answer: RecordingAnswer) = questions.answer(answer)

    /** The one button and the one shortcut for both. */
    fun recordOrStop() {
        if (state.value.recording == null) {
            record()
        } else {
            stop()
        }
    }

    // ---- Before recording ----

    /** Asks whatever has to be asked, then records. */
    fun record() {
        if (!state.value.canRecord) {
            return
        }

        // Started at once, so that a second click finds the studio locked.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val plan = prepared()
            if (plan != null) {
                help.run(Activity.Recording) { carryOut(plan) }
            }
        }
    }

    /** Null when nothing is to be recorded. */
    private suspend fun prepared(): RecordingPlan? {
        state.update { it.copy(session = it.session.copy(inputKind = InputKind.Audio), preparesRecording = true, notice = null) }
        try {
            val ready = host.recorder.check()
            if (ready is Outcome.Failure) {
                state.showProblem(ready.problem)
                return null
            }

            return if (mayLoseRecording() && mayReplaceWords()) start.plan() else null
        } finally {
            state.update { it.copy(preparesRecording = false) }
        }
    }

    private suspend fun mayReplaceWords(): Boolean {
        val session = state.value.session
        return !session.hasOwnWords || questions.ask(RecordingQuestion.ReplaceWords(typed = session.read == null)) == RecordingAnswer.Yes
    }

    // ---- While recording ----

    private suspend fun carryOut(plan: RecordingPlan) {
        ending.value = null
        val name = host.nameNow()
        val heard = if (plan.live) host.live.start(state.value.language, state.value.settings.speechModel) else null
        live = heard
        var writes = false
        try {
            when (val started = host.recorder.start(name, heard)) {
                is Outcome.Failure -> state.showProblem(started.problem)
                is Outcome.Success -> writes = recordUntilStopped(started.value, name, plan)
            }
        } finally {
            live = null
            heard?.stop()
            state.update { it.copy(recording = null) }
        }

        // Cancel may have freed the screen while the live recognizer let go of its models.
        currentCoroutineContext().ensureActive()
        if (writes) {
            help.recognize()
        }
    }

    /** True when the recording is to be written down now. */
    private suspend fun recordUntilStopped(running: RunningRecording, name: String, plan: RecordingPlan): Boolean {
        // The recording before this one is saved, or the user let it go.
        val before = state.value.run { if (chosenRecording == null) session else session.copy(audio = null) }
        state.update {
            val emptied = before.copy(text = null, history = TextHistory())
            it.copy(recording = StudioRecording(plan, running.state, live?.state?.value), session = emptied, translatesAfter = plan.translate)
        }
        dropRecording()
        val end = endOf(running)
        val sound = running.state.value
        val recorded = running.stop()
        val writes = recorded is Outcome.Success && plan.write && end == Ending.WriteDown
        keep(recorded.valueOrNull(), before, name, writes)
        val problem = (recorded as? Outcome.Failure)?.problem ?: sound.end
        problem?.let(state::showProblem)
        return writes
    }

    /** Shows the live text until the user ends the recording, or until it ended by itself. */
    private suspend fun endOf(running: RunningRecording): Ending =
        coroutineScope {
            val following = launch { live?.state?.collect(::show) }
            val end =
                combine(running.state, ending) { sound, asked -> asked ?: Ending.WriteDown.takeIf { sound.end != null } }
                    .first { it != null }
            following.cancel()
            end ?: Ending.WriteDown
        }

    private fun show(written: LiveSpeechState) {
        state.update { it.copy(recording = it.recording?.copy(live = written)) }
    }

    /** What is spoken is in [language] from now on; what is finished is put right by the second reading. */
    fun speakIn(language: Language) {
        val before = state.value.recording?.live
        if (before == null || before.language == language) {
            return
        }

        live?.changeLanguage(language)
        if (before.language != null && before.text.isNotEmpty()) {
            state.showNotice(Message.SpokenLanguageChanged(language))
        }
    }

    fun stop() {
        endWith(Ending.WriteDown)
    }

    private fun endWith(end: Ending) {
        ending.compareAndSet(null, end)
    }

    // ---- After recording ----

    /**
     * Shows what was [recorded] as the chosen audio, with the live text as its draft; without one the text is there again
     * that was there [before]. When the second reading [follows], the studio turns to it in the same moment.
     */
    private suspend fun keep(recorded: Recording?, before: WorkSession, name: String, follows: Boolean) {
        val source = recorded?.let { Source.Audio(it.audio) }
        val withSource = source?.let(before::withSource) ?: before
        val written = live?.state?.value?.takeIf { it.text.isNotBlank() }
        val draft = written?.let { draftOf(it, source ?: lostRecording(name)) }
        state.update {
            val ended =
                it.copy(
                    recording = null,
                    keptRecording = recorded?.let(::KeptRecording),
                    session = draft?.let(withSource::withText) ?: withSource,
                )
            if (follows) ended.working(Activity.Recognizing) else ended
        }
    }

    private suspend fun draftOf(written: LiveSpeechState, source: Source.Audio): ReadText {
        val chosen = state.value.language
        // A few words can be too short for the recognizer to settle on a language.
        val language = written.language ?: chosen ?: help.detectLanguage(written.text) ?: Language.English
        return ReadText(source, RecognitionResult(written.text, language, detected = chosen == null), isDraft = true)
    }

    /** The source of a draft whose recording could not be written to the end. */
    private fun lostRecording(name: String) = Source.Audio(AudioInput(name, sizeBytes = null) { Outcome.Failure(FileProblem.ToChooseAgain) })

    fun save() {
        val kept = state.value.keptRecording
        if (kept != null && state.value.canSaveRecording) {
            help.run(Activity.Saving) { saved(kept) }
        }
    }

    /** False when it was not saved: the user closed the dialog, or the file could not be written. */
    private suspend fun saved(kept: KeptRecording): Boolean {
        val outcome = host.saver.save(kept.name, kept.recording.audio)
        val isSaved = outcome.valueOrNull() == true
        if (outcome is Outcome.Failure) {
            state.showProblem(outcome.problem)
        } else if (isSaved) {
            state.update { it.copy(keptRecording = kept.copy(isSaved = true)) }
            state.showNotice(Message.Saved)
        }
        return isSaved
    }

    // ---- Before the recording is lost ----

    /** False when the recording is not saved and the user wants to keep it. */
    suspend fun mayLoseRecording(): Boolean {
        val kept = state.value.keptRecording?.takeUnless { it.isSaved } ?: return true
        return when (questions.ask(RecordingQuestion.SaveFirst(kept))) {
            RecordingAnswer.Yes -> saved(kept)
            RecordingAnswer.Other -> true
            RecordingAnswer.Cancel -> false
        }
    }

    /** Deletes the recording when another file has taken its place. */
    suspend fun dropReplaced() {
        if (state.value.chosenRecording == null) {
            dropRecording()
        }
    }

    private suspend fun dropRecording() {
        val kept = state.value.keptRecording ?: return
        state.update { it.copy(keptRecording = null) }
        // A file that cannot be deleted now is in the log, and goes at the next start of the app.
        kept.recording.delete()
    }

    /** Whether the app may be closed now. A recording goes on while the user is asked. */
    suspend fun mayClose(): Boolean {
        if (state.value.recording == null) {
            return mayLoseRecording()
        }

        return when (questions.ask(RecordingQuestion.CloseWhileRecording)) {
            RecordingAnswer.Yes -> stopAndSave()
            RecordingAnswer.Other -> true
            RecordingAnswer.Cancel -> false
        }
    }

    private suspend fun stopAndSave(): Boolean {
        endWith(Ending.Nothing)
        state.first { it.recording == null }
        val kept = state.value.keptRecording
        return kept != null && saved(kept)
    }

    /** The app closes: a recording that still runs is ended and not written down. Returns at once. */
    fun breakOff() = endWith(Ending.Nothing)

    /** The app closes and nothing runs any more: the temporary recording goes. */
    suspend fun close() = dropRecording()
}
