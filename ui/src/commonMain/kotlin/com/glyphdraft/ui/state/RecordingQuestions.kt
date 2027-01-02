package com.glyphdraft.ui.state

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Shows a question in [AppState.recordingQuestion] and waits for its answer. There is one at a time. */
internal class RecordingQuestions(private val state: MutableStateFlow<AppState>) {
    private var pending: CompletableDeferred<RecordingAnswer>? = null

    /** A question that waits already is taken back, as if it was cancelled: the later one is what the user wants now. */
    suspend fun ask(question: RecordingQuestion): RecordingAnswer {
        pending?.complete(RecordingAnswer.Cancel)
        val answer = CompletableDeferred<RecordingAnswer>()
        pending = answer
        state.update { it.copy(recordingQuestion = question) }
        try {
            return answer.await()
        } finally {
            if (pending === answer) {
                pending = null
                state.update { it.copy(recordingQuestion = null) }
            }
        }
    }

    fun answer(answer: RecordingAnswer) {
        pending?.complete(answer)
    }
}
