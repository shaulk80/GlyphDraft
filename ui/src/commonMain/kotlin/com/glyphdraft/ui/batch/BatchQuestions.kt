package com.glyphdraft.ui.batch

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Shows a question in the [view] and waits for its answer. There is one at a time. */
internal class BatchQuestions(private val view: MutableStateFlow<BatchView>) {
    private var pending: CompletableDeferred<Boolean>? = null

    /** False for "no", and at once when another question waits. */
    suspend fun ask(question: BatchQuestion): Boolean {
        if (pending != null) {
            return false
        }

        val answer = CompletableDeferred<Boolean>()
        pending = answer
        view.update { it.copy(question = question) }
        try {
            return answer.await()
        } finally {
            pending = null
            view.update { it.copy(question = null) }
        }
    }

    fun answer(yes: Boolean) {
        pending?.complete(yes)
    }
}
