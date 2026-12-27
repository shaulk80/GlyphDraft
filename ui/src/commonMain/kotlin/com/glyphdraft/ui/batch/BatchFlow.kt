package com.glyphdraft.ui.batch

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.ui.state.StepChoices
import com.glyphdraft.ui.state.WorkSteps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The batch (M13): a list of files that are worked through one after another, each saved at once to [results]. A fault of
 * one file is noted at it and the run goes on; one that would hit every file pauses the run (decision 0070).
 *
 * [choices], [target] and [place] are what the user chose for all files, asked for as each file has its turn. A run asks nothing:
 * where a consent is missing it pauses, and a file whose translation lacks a model stays [FileState.Untranslated].
 *
 * The list can be changed only while nothing runs. Call it from one thread (the UI thread); [scope] decides where the work
 * runs. It does not know of the studio: whoever holds both must not let their engines run side by side. For that a run
 * waits for [engineFree] before its first file, and [onEnd] is called when it has let go of the engines.
 */
internal class BatchFlow(
    private val scope: CoroutineScope,
    steps: WorkSteps,
    private val results: BatchResults,
    choices: () -> StepChoices,
    private val target: () -> Language?,
    private val place: () -> ResultPlace,
    private val engineFree: suspend () -> Unit = {},
    private val onEnd: () -> Unit = {},
) {
    private val mutableState = MutableStateFlow(BatchState())
    private val work = FileWork(steps, choices)
    private var job: Job? = null

    val state: StateFlow<BatchState> = mutableState.asStateFlow()

    // ---- The list ----

    /** Files that are in the list already are left out; the order made by hand stays, the new ones follow by name. */
    fun add(files: List<BatchFile>) = edit { it.copy(entries = it.entries.withAdded(files), end = null) }

    fun remove(ids: Set<String>) = edit { it.copy(entries = it.entries.filterNot { entry -> entry.id in ids }) }

    /** What was saved stays in the folder. */
    fun clear() = edit { BatchState() }

    fun sortByName() = edit { it.copy(entries = it.entries.sortedByName()) }

    fun moveByOne(ids: Set<String>, up: Boolean) = edit { it.copy(entries = it.entries.movedByOne(ids, up)) }

    fun moveBeside(ids: Set<String>, target: String, after: Boolean) =
        edit { it.copy(entries = it.entries.movedBeside(ids, target, after)) }

    /** Every file waits again, as if it was just added; the next results go into new files. */
    fun doAllAgain() = edit { it.copy(entries = it.entries.map { entry -> BatchEntry(entry.file) }, end = null) }

    private fun edit(change: (BatchState) -> BatchState) {
        mutableState.update { if (it.isIdle) change(it) else it }
    }

    // ---- The run ----

    /** Works through the files that wait: the first start, and "Continue" after a pause or "Cancel". */
    fun start() {
        run(state.value.waiting.map { it.id }) { target() }
    }

    /**
     * Tries those of the files [ids] again that failed or were not translated. Of the latter only the translation is made,
     * into the language that it was asked for. They count as waiting from now on, so when the run is stopped, "Continue"
     * takes those that it did not reach.
     */
    fun retry(ids: Set<String>) {
        val chosen = state.value.entries.filter { it.id in ids && it.state in RETRIED }
        val targets = chosen.filter { it.state == FileState.Untranslated }.associate { it.id to it.target }
        edit { current ->
            val entries = current.entries.map { if (it.id in ids && it.state in RETRIED) it.copy(state = FileState.Waiting) else it }
            current.copy(entries = entries)
        }
        run(chosen.map { it.id }) { id -> targets[id] ?: target() }
    }

    /** What is done stays. The file at work waits again, once the engine has left its current step. */
    fun cancel() {
        if (state.value.activity != BatchActivity.Running) {
            return
        }

        mutableState.update { it.copy(activity = BatchActivity.Stopping) }
        job?.cancel()
    }

    private fun run(ids: List<String>, targetOf: (id: String) -> Language?) {
        if (!state.value.isIdle || ids.isEmpty()) {
            return
        }

        mutableState.update { it.copy(activity = BatchActivity.Running, end = null) }
        // Started at once: a job that is cancelled before its first step would never come to the end that frees the list.
        job =
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                var end: RunEnd = RunEnd.Cancelled
                try {
                    end = workThrough(ids, targetOf)
                } finally {
                    finish(end)
                }
            }
    }

    private suspend fun workThrough(ids: List<String>, targetOf: (id: String) -> Language?): RunEnd {
        engineFree()
        var unclearInRow = 0
        for (id in ids) {
            currentCoroutineContext().ensureActive()
            val reason = workOn(id, targetOf(id))
            if (reason != null) {
                return RunEnd.Paused(reason)
            }

            val unclear = entry(id).problem?.takeIf { it.reach == FaultReach.Unclear }
            unclearInRow = if (unclear == null) 0 else unclearInRow + 1
            if (unclear != null && unclearInRow >= UNCLEAR_LIMIT && id != ids.last()) {
                return RunEnd.Paused(PauseReason.Fault(unclear))
            }
        }

        return RunEnd.Finished
    }

    /** Null when the run can go on with the next file. */
    private suspend fun workOn(id: String, target: Language?): PauseReason? {
        mutableState.update { it.copy(entries = it.entries.with(entry(id).started(target)), progress = null) }
        val stopped = step(id) { work.takeText(it) { progress -> showProgress(id, progress) } }
        if (stopped != null || entry(id).state != FileState.Running) {
            return stopped
        }

        return step(id) { work.translate(it) }
    }

    private suspend fun step(id: String, action: suspend (BatchEntry) -> StepEnd): PauseReason? {
        val end = action(entry(id))
        // An engine may come back with a result though the run was cancelled meanwhile.
        currentCoroutineContext().ensureActive()
        return when (end) {
            is StepEnd.Went -> save(end.entry)
            is StepEnd.Stopped -> end.reason
        }
    }

    /**
     * Saves [entry] and shows it in the list. When it cannot be saved it waits again, with its text. "Cancel" does not
     * interrupt it: the list has to know every file that was written, or the next run would write a second one.
     */
    private suspend fun save(entry: BatchEntry): PauseReason? {
        val all = state.value.entries.with(entry)
        return when (val outcome = withContext(NonCancellable) { results.save(entry, all, place()) }) {
            is Outcome.Success -> {
                replace(entry.copy(saved = outcome.value))
                null
            }
            is Outcome.Failure -> {
                replace(entry.copy(state = FileState.Waiting))
                PauseReason.Fault(outcome.problem)
            }
        }
    }

    /** The engine reports from its own thread, and may still do so when the file is done. */
    private fun showProgress(id: String, progress: SpeechProgress) {
        mutableState.update { current ->
            val runs = current.activity == BatchActivity.Running && current.entries.any { it.id == id && it.state == FileState.Running }
            if (runs) current.copy(progress = progress) else current
        }
    }

    private fun finish(end: RunEnd) {
        mutableState.update { current ->
            val entries = current.entries.map { if (it.state == FileState.Running) it.copy(state = FileState.Waiting) else it }
            // After trying single files again others may still wait: then the batch is not finished.
            val shown = end.takeUnless { it == RunEnd.Finished && entries.any { entry -> entry.state == FileState.Waiting } }
            BatchState(entries, end = shown)
        }
        onEnd()
    }

    private fun entry(id: String): BatchEntry = state.value.entries.first { it.id == id }

    private fun replace(entry: BatchEntry) {
        mutableState.update { it.copy(entries = it.entries.with(entry)) }
    }

    private companion object {
        val RETRIED = setOf(FileState.Failed, FileState.Untranslated)

        /** So many files in a row with a fault of unclear reach are taken for one that hits every file. */
        const val UNCLEAR_LIMIT = 3
    }
}
