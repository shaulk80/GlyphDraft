package com.glyphdraft.ui.batch

import com.glyphdraft.core.AudioProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.ui.state.AlreadyInTarget
import com.glyphdraft.ui.state.ConsentMissing
import com.glyphdraft.ui.state.ModelsMissing
import com.glyphdraft.ui.state.NoSpeech
import com.glyphdraft.ui.state.ReadText
import com.glyphdraft.ui.state.Source
import com.glyphdraft.ui.state.StepChoices
import com.glyphdraft.ui.state.StepFailed
import com.glyphdraft.ui.state.TextResult
import com.glyphdraft.ui.state.TextTaken
import com.glyphdraft.ui.state.Translated
import com.glyphdraft.ui.state.WorkSteps

/** How a step on one file ended. */
internal sealed interface StepEnd {
    /** [entry] is the file with what became of it; a failure of this file alone is in it, too. */
    data class Went(val entry: BatchEntry) : StepEnd

    /** The run cannot go on. Nothing came of the step. */
    data class Stopped(val reason: PauseReason) : StepEnd
}

/**
 * The two steps on one file of the batch. It changes no state and saves nothing. [choices] are asked for anew before each
 * step, so that a consent that was withdrawn during the run counts.
 */
internal class FileWork(
    private val steps: WorkSteps,
    private val choices: () -> StepChoices,
) {
    /** Takes the text from the file, unless an earlier run did. [onProgress] as in [WorkSteps.listen]. */
    suspend fun takeText(entry: BatchEntry, onProgress: (SpeechProgress) -> Unit): StepEnd {
        if (entry.text != null) {
            return StepEnd.Went(entry.withText(entry.text))
        }

        return when (val result = textOf(entry.file, onProgress)) {
            is TextTaken -> StepEnd.Went(entry.withText(batchTextOf(result.text)))
            is NoSpeech -> StepEnd.Went(entry.without(FileState.Failed, AudioProblem.NoSpeech(entry.file.name)))
            is ConsentMissing -> StepEnd.Stopped(PauseReason.Consent(result.request))
            is StepFailed -> endOf(entry, FileState.Failed, result.problem)
        }
    }

    /** Lets go of the file that the text was taken from. */
    private fun batchTextOf(text: ReadText): BatchText = BatchText(text.result, text.readBy, text.heardBy)

    private suspend fun textOf(file: BatchFile, onProgress: (SpeechProgress) -> Unit): TextResult =
        when (val opened = file.open()) {
            is Outcome.Failure -> StepFailed(opened.problem)
            is Outcome.Success ->
                when (val source = opened.value) {
                    is Source.Image -> steps.read(source, choices())
                    is Source.Audio -> steps.listen(source, choices(), onProgress = onProgress)
                }
        }

    /** Translates the text of the file into its target, unless an earlier run did. */
    suspend fun translate(entry: BatchEntry): StepEnd {
        val text = entry.text
        val target = entry.target
        if (text == null || target == null || entry.translation != null) {
            return StepEnd.Went(entry.copy(state = FileState.Done))
        }

        return when (val result = steps.translate(text.working, text.result.language, target, choices())) {
            is Translated -> StepEnd.Went(entry.copy(state = FileState.Done, translation = result.translation))
            is AlreadyInTarget -> StepEnd.Went(entry.copy(state = FileState.Done))
            is ModelsMissing -> StepEnd.Went(entry.copy(state = FileState.Untranslated, missing = result.packs))
            is ConsentMissing -> StepEnd.Stopped(PauseReason.Consent(result.request))
            is StepFailed -> endOf(entry, FileState.Untranslated, result.problem)
        }
    }

    /** The [problem] stops the run when it would hit every file; else it leaves this one in [state]. */
    private fun endOf(entry: BatchEntry, state: FileState, problem: Problem): StepEnd =
        if (problem.reach == FaultReach.EveryFile) {
            StepEnd.Stopped(PauseReason.Fault(problem))
        } else {
            StepEnd.Went(entry.without(state, problem))
        }

    private fun BatchEntry.without(state: FileState, problem: Problem): BatchEntry = copy(state = state, problem = problem)
}
