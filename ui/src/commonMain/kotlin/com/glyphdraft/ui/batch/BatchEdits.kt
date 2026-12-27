package com.glyphdraft.ui.batch

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What the user does to the list: selecting, moving, sorting and removing files, and showing only some of them. All but
 * the last is possible only while nothing runs.
 */
internal class BatchEdits(
    private val scope: CoroutineScope,
    private val flow: BatchFlow,
    private val view: MutableStateFlow<BatchView>,
    private val questions: BatchQuestions,
) {
    /** Shows only the files in [state]; null for all. What was selected may be hidden then, so nothing is any more. */
    fun show(state: FileState?) {
        view.update { it.copy(filter = state, selection = FileSelection()) }
    }

    /** A click on the file [id], see [FileSelection.clicked]. */
    fun click(id: String, adds: Boolean = false, reaches: Boolean = false) {
        change { it.copy(selection = it.selection.clicked(id, shownIds(), adds, reaches)) }
    }

    fun selectAll() {
        change { it.copy(selection = FileSelection(shownIds().toSet())) }
    }

    fun selectNone() {
        change { it.copy(selection = FileSelection()) }
    }

    /** Moves the file [id] by one place, together with the selected files when it is one of them. */
    fun move(id: String, up: Boolean) = moveByOne(view.value.selection.with(id), up)

    fun moveSelected(up: Boolean) = moveByOne(view.value.selection.ids, up)

    private fun moveByOne(ids: Set<String>, up: Boolean) {
        if (view.value.canMove(flow.state.value)) {
            flow.moveByOne(ids, up)
        }
    }

    /** The file [id] was dragged to the file [target], together with the selected files when it is one of them. */
    fun moveBeside(id: String, target: String, after: Boolean) {
        val ids = view.value.selection.with(id)
        if (view.value.canMove(flow.state.value) && target !in ids) {
            flow.moveBeside(ids, target, after)
        }
    }

    fun sortByName() {
        if (canChange()) {
            flow.sortByName()
        }
    }

    /** Takes one file off the list, without a question. */
    fun remove(id: String) {
        if (canChange()) {
            removeNow(setOf(id))
        }
    }

    /** Takes the selected files off the list, several only after a question. */
    fun removeSelected() {
        val ids = view.value.selection.ids
        if (!canChange() || ids.isEmpty()) {
            return
        }

        if (ids.size == 1) {
            removeNow(ids)
            return
        }

        scope.launch {
            if (questions.ask(BatchQuestion.Remove(ids.size, unfinished()))) {
                removeNow(ids)
            }
        }
    }

    private fun removeNow(ids: Set<String>) {
        flow.remove(ids)
        view.update { it.copy(selection = it.selection.without(ids)) }
    }

    /** Empties the list after a question. The folder and the kind of result stay as chosen, and so does what was saved. */
    fun emptyList() {
        val count = flow.state.value.entries.size
        if (!canChange() || count == 0) {
            return
        }

        scope.launch {
            if (questions.ask(BatchQuestion.EmptyList(count, unfinished()))) {
                flow.clear()
                startOver()
            }
        }
    }

    /** Nothing is selected or hidden any more, and the next start asks again. */
    fun startOver() {
        view.update { it.copy(selection = FileSelection(), filter = null, agreed = null) }
    }

    /** The files that would be given up half way; before a run was begun the user knows that nothing is done. */
    private fun unfinished(): Int = if (flow.state.value.isBegun) flow.state.value.waiting.size else 0

    private fun shownIds(): List<String> = view.value.shown(flow.state.value).map { it.id }

    private fun canChange(): Boolean = view.value.canChange(flow.state.value)

    private fun change(change: (BatchView) -> BatchView) {
        if (canChange()) {
            view.update(change)
        }
    }
}
