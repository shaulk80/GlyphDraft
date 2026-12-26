package com.glyphdraft.ui.batch

import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.Problem
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.ui.state.ConsentRequest

/**
 * [Stopping] is the time between "Cancel" and the engine returning from the native step it cannot interrupt. The list is
 * still locked then, and nothing else may start an engine.
 */
enum class BatchActivity { Idle, Running, Stopping }

/** Why a run stopped by itself before its end. */
sealed interface PauseReason {
    /** The [problem] would hit the files that follow, too. */
    data class Fault(val problem: Problem) : PauseReason

    /** The user has not agreed that a service gets the file or its text, or no longer does. */
    data class Consent(val request: ConsentRequest) : PauseReason
}

/** How the last run ended. */
sealed interface RunEnd {
    data object Finished : RunEnd

    data object Cancelled : RunEnd

    data class Paused(val reason: PauseReason) : RunEnd
}

/** The list of the batch, in the order it is worked through, and the run. */
data class BatchState(
    val entries: List<BatchEntry> = emptyList(),
    val activity: BatchActivity = BatchActivity.Idle,
    /** Null before the first run, during one, and when files wait though no run was stopped. */
    val end: RunEnd? = null,
    /** How far the writing down of the running audio file is; null before its first report and for an image. */
    val progress: SpeechProgress? = null,
) {
    /** True when the list may be changed and a run may start. */
    val isIdle: Boolean get() = activity == BatchActivity.Idle

    /** The files that the next run takes, in its order. */
    val waiting: List<BatchEntry> get() = inState(FileState.Waiting)

    /** The models that the files without a translation lacked, each once. */
    val missingPacks: List<ModelPack> get() = inState(FileState.Untranslated).flatMap { it.missing }.distinct()

    fun inState(state: FileState): List<BatchEntry> = entries.filter { it.state == state }
}
