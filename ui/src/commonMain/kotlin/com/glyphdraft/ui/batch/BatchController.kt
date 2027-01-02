package com.glyphdraft.ui.batch

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.BatchStudio
import com.glyphdraft.ui.state.Message
import com.glyphdraft.ui.state.ReadText
import com.glyphdraft.ui.state.Source
import com.glyphdraft.ui.state.StepChoices
import com.glyphdraft.ui.state.WorkSteps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The batch as the user works with it: the list and the run ([state], kept by [BatchFlow]), what is chosen on its screen
 * ([view]) and the questions before a run. The languages and the services are those of the [app].
 *
 * While a run goes on, the [studio] starts no step, and the other way round, so that never two engines run side by side.
 */
internal class BatchController(
    private val scope: CoroutineScope,
    private val app: StateFlow<AppState>,
    catalog: ModelCatalog,
    private val host: BatchHost,
    steps: WorkSteps,
    private val studio: BatchStudio,
) {
    private val mutableView = MutableStateFlow(BatchView())
    private val questions = BatchQuestions(mutableView)
    private val flow =
        BatchFlow(scope, steps, host.results, ::choices, ::target, ::place, studio::awaitEngine, ::onRunEnd)
    private val beforeRun = BatchStart(app, catalog, host.files, mutableView, questions, studio)

    val state: StateFlow<BatchState> = flow.state
    val view: StateFlow<BatchView> = mutableView.asStateFlow()

    /** What the user does to the list. */
    val edits = BatchEdits(scope, flow, mutableView, questions)

    private fun choices(): StepChoices =
        app.value.run { StepChoices(settings, language, chosenReader, chosenRecognizer, chosenTranslator) }

    private fun target(): Language? = view.value.targetOf(state.value, app.value)

    private fun place(): ResultPlace = view.value.run { ResultPlace(folder.orEmpty(), joinedName.takeIf { joined }) }

    // ---- The screen ----

    /** Shows the batch screen, also while a run goes on. */
    fun open() = studio.showBatch()

    /** Goes back to the studio. The list stays, and so does a run. */
    fun close() = studio.showStudio()

    fun answer(yes: Boolean) = questions.answer(yes)

    // ---- Files and folder ----

    fun chooseFiles() =
        whenFree {
            when (val outcome = locked { host.files.chooseFiles() }) {
                is Outcome.Failure -> studio.tell(Message.Failed(outcome.problem))
                is Outcome.Success -> outcome.value?.let(::add)
            }
        }

    /** The user dropped files on the window; [open] gets them. */
    fun takeFiles(open: suspend () -> Outcome<ChosenFiles>) =
        whenFree {
            when (val outcome = locked(open)) {
                is Outcome.Failure -> studio.tell(Message.Failed(outcome.problem))
                is Outcome.Success -> add(outcome.value)
            }
        }

    private fun add(chosen: ChosenFiles) {
        val before = state.value.entries.size
        flow.add(chosen.files)
        mutableView.update { it.copy(filter = null) }
        studio.showBatch()
        if (chosen.leftOut.isNotEmpty()) {
            studio.tell(Message.FilesLeftOut(chosen.leftOut))
        } else if (state.value.entries.size == before) {
            studio.tell(Message.FilesListedAlready)
        }
    }

    fun chooseFolder() = whenFree { locked { beforeRun.chooseFolder() } }

    /** Shows the results in the file manager, also while a run goes on. */
    fun openFolder() {
        val folder = view.value.folder ?: return
        scope.launch {
            val outcome = host.files.openFolder(folder)
            if (outcome is Outcome.Failure) {
                studio.tell(Message.Failed(outcome.problem))
            }
        }
    }

    /** One file for all texts, or one for each. */
    fun setJoined(joined: Boolean) = choose { it.copy(joined = joined) }

    fun setJoinedName(name: String) = choose { it.copy(joinedName = name) }

    private fun choose(change: (BatchView) -> BatchView) {
        if (view.value.canChange(state.value) && !view.value.isFixed(state.value)) {
            mutableView.update(change)
        }
    }

    // ---- The run ----

    /** Works through the files that wait: the first start, and "Continue". */
    fun start() = run(state.value.waiting) { flow.start() }

    /** Tries the files [ids] again that failed or were not translated. */
    fun retry(ids: Set<String>) {
        val again = state.value.entries.filter { it.id in ids && it.canRetry(app.value) }
        run(again) { flow.retry(again.map { it.id }.toSet()) }
    }

    fun retryAll() = retry(state.value.entries.map { it.id }.toSet())

    private fun run(entries: List<BatchEntry>, begin: () -> Unit) {
        if (entries.isEmpty()) {
            return
        }

        whenFree {
            if (locked { beforeRun.isReady(entries, target()) } && !app.value.busy) {
                begin(begin)
            }
        }
    }

    private fun begin(run: () -> Unit) {
        mutableView.update { it.copy(selection = FileSelection(), filter = null) }
        run()
        // The run may be over by now, when nothing in it had to wait.
        studio.setBatchRuns(!state.value.isIdle)
    }

    fun cancel() = flow.cancel()

    /** Every file waits again, and its next result goes into a new file. */
    fun reset() {
        if (view.value.canChange(state.value)) {
            flow.reset()
            edits.startOver()
        }
    }

    private fun onRunEnd() {
        studio.setBatchRuns(false)
        // Nobody is asked about the list while they look at something else; the line above it keeps the offer.
        if (state.value.end == RunEnd.Finished && app.value.showsBatch) {
            translateRest()
        }
    }

    /** Offers the models that files still wait for, and then translates these files. */
    fun translateRest() {
        val packs = state.value.packsStillMissing(app.value)
        val untranslated = state.value.inState(FileState.Untranslated).filter { entry -> entry.missing.any { it in packs } }
        if (untranslated.isEmpty()) {
            return
        }

        val question = BatchQuestion.TranslateRest(untranslated.map { it.file.name }, packs)
        whenFree {
            if (locked { questions.ask(question) && studio.download(packs) } && !app.value.busy) {
                begin { flow.retry(untranslated.map { it.id }.toSet()) }
            }
        }
    }

    /** Starts [action] unless the list is locked or the studio is at work. */
    private fun whenFree(action: suspend () -> Unit) {
        if (!view.value.canChange(state.value) || app.value.busy || app.value.asking) {
            return
        }

        // Started at once, so that a second click finds the list locked.
        scope.launch(start = CoroutineStart.UNDISPATCHED) { action() }
    }

    /** Nothing else may change the list or start a run while [action] waits for the user. */
    private suspend fun <T> locked(action: suspend () -> T): T {
        mutableView.update { it.copy(preparing = true) }
        try {
            return action()
        } finally {
            mutableView.update { it.copy(preparing = false) }
        }
    }

    // ---- A result in the studio ----

    /** Shows the text and the translation of the file [id] in the studio, also while a run goes on. */
    fun openInStudio(id: String) {
        val entry = state.value.entries.firstOrNull { it.id == id }
        val text = entry?.text
        if (text == null || view.value.question != null) {
            return
        }

        scope.launch {
            if (!mayReplaceWords(entry.file.name)) {
                return@launch
            }

            when (val source = entry.file.open()) {
                is Outcome.Failure -> studio.tell(Message.Failed(source.problem))
                is Outcome.Success ->
                    if (source.value is Source.Image || studio.mayLoseRecording()) {
                        studio.show(ReadText(source.value, text.result, text.readBy, text.heardBy), entry.translation)
                    }
            }
        }
    }

    private suspend fun mayReplaceWords(name: String): Boolean {
        val session = app.value.session
        return !session.hasOwnWords || questions.ask(BatchQuestion.Replace(name, typed = session.read == null))
    }
}
