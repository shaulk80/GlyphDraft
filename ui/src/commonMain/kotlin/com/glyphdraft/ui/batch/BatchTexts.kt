package com.glyphdraft.ui.batch

import androidx.compose.runtime.Composable
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.ui.NAMES_SHOWN
import com.glyphdraft.ui.isolated
import com.glyphdraft.ui.nameOf
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.batch_audio
import com.glyphdraft.ui.resources.batch_cancelled
import com.glyphdraft.ui.resources.batch_finished
import com.glyphdraft.ui.resources.batch_goes_to
import com.glyphdraft.ui.resources.batch_images
import com.glyphdraft.ui.resources.batch_left
import com.glyphdraft.ui.resources.batch_note_already_in
import com.glyphdraft.ui.resources.batch_note_doubtful
import com.glyphdraft.ui.resources.batch_note_doubtful_untranslated
import com.glyphdraft.ui.resources.batch_paused_consent
import com.glyphdraft.ui.resources.batch_plan_heard_here
import com.glyphdraft.ui.resources.batch_plan_heard_online
import com.glyphdraft.ui.resources.batch_plan_read_here
import com.glyphdraft.ui.resources.batch_plan_read_online
import com.glyphdraft.ui.resources.batch_plan_translated_here
import com.glyphdraft.ui.resources.batch_plan_translated_online
import com.glyphdraft.ui.resources.batch_progress
import com.glyphdraft.ui.resources.batch_saved
import com.glyphdraft.ui.resources.batch_saved_joined
import com.glyphdraft.ui.resources.batch_state_done
import com.glyphdraft.ui.resources.batch_state_doubtful
import com.glyphdraft.ui.resources.batch_state_failed
import com.glyphdraft.ui.resources.batch_state_running
import com.glyphdraft.ui.resources.batch_state_untranslated
import com.glyphdraft.ui.resources.batch_state_waiting
import com.glyphdraft.ui.resources.batch_stopping
import com.glyphdraft.ui.resources.batch_texts
import com.glyphdraft.ui.resources.two_names
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.studio.TagTone
import com.glyphdraft.ui.textOf
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The [text] for the number [count], which it has as its first value. */
@Composable
internal fun counted(text: PluralStringResource, count: Int): String = pluralStringResource(text, count, count)

/** The names of files in a sentence; of many only the first ones. */
internal fun namesIn(names: List<String>): String = names.joinToString(limit = NAMES_SHOWN)

@Composable
internal fun namesOf(packs: List<ModelPack>): String = packs.map { nameOf(it) }.joinToString()

internal fun labelOf(state: FileState): StringResource =
    when (state) {
        FileState.Waiting -> Res.string.batch_state_waiting
        FileState.Running -> Res.string.batch_state_running
        FileState.Done -> Res.string.batch_state_done
        FileState.Doubtful -> Res.string.batch_state_doubtful
        FileState.Untranslated -> Res.string.batch_state_untranslated
        FileState.Failed -> Res.string.batch_state_failed
    }

internal fun toneOf(state: FileState): TagTone =
    when (state) {
        FileState.Waiting, FileState.Running -> TagTone.Plain
        FileState.Done -> TagTone.Good
        FileState.Doubtful, FileState.Untranslated -> TagTone.Warning
        FileState.Failed -> TagTone.Error
    }

/** "File 3 of 11: scan.jpg", or that the run is being stopped; null while nothing runs. */
@Composable
internal fun runLabel(batch: BatchState): String? {
    val at = batch.entries.indexOfFirst { it.state == FileState.Running }
    return when {
        batch.activity == BatchActivity.Stopping -> stringResource(Res.string.batch_stopping)
        at < 0 -> null
        else -> stringResource(Res.string.batch_progress, at + 1, batch.entries.size, isolated(batch.entries[at].file.name))
    }
}

/** Why the last run paused. */
@Composable
internal fun textOf(reason: PauseReason): String =
    when (reason) {
        is PauseReason.Fault -> textOf(reason.problem)
        is PauseReason.Consent -> stringResource(Res.string.batch_paused_consent, reason.request.service.name)
    }

/** What there is to say about the result of [entry] beside its state; null when that says it all. */
@Composable
internal fun noteOn(entry: BatchEntry): String? {
    val problem = entry.problem
    val language = entry.text?.result?.language
    val target = entry.target
    return when {
        problem != null -> textOf(problem)
        entry.state == FileState.Doubtful ->
            stringResource(if (target == null) Res.string.batch_note_doubtful else Res.string.batch_note_doubtful_untranslated)
        language == null || target == null -> null
        entry.state == FileState.Untranslated -> textOf(ModelProblem.DirectionNotInstalled(language, target))
        entry.state == FileState.Done && language == target -> stringResource(Res.string.batch_note_already_in, nameOf(language))
        else -> null
    }
}

/** What leaves the device in a run of [plan], as in "3 images to ..."; null when nothing does. */
@Composable
internal fun leavingData(plan: RunPlan): String? {
    val sent =
        OnlineStep.entries.mapNotNull { step ->
            plan.serviceOf(step)?.let { stringResource(Res.string.batch_goes_to, counted(amountIn(step), plan.countOf(step)), it.name) }
        }
    return sent.joinToString().ifEmpty { null }
}

private fun amountIn(step: OnlineStep): PluralStringResource =
    when (step) {
        OnlineStep.Reading -> Res.plurals.batch_images
        OnlineStep.Speech -> Res.plurals.batch_audio
        OnlineStep.Translation -> Res.plurals.batch_texts
    }

/** What a run of [plan] does, a sentence for each step. */
@Composable
internal fun sentencesOn(plan: RunPlan): List<String> = OnlineStep.entries.filter { plan.countOf(it) > 0 }.map { sentenceOn(it, plan) }

@Composable
private fun sentenceOn(step: OnlineStep, plan: RunPlan): String {
    val service = plan.serviceOf(step)
    val subject =
        when (step) {
            OnlineStep.Translation -> plan.target?.let { nameOf(it) }.orEmpty()
            else -> counted(amountIn(step), plan.countOf(step))
        }
    return if (service == null) stringResource(doneHere(step), subject) else stringResource(doneOnline(step), subject, service.name)
}

private fun doneHere(step: OnlineStep): StringResource =
    when (step) {
        OnlineStep.Reading -> Res.string.batch_plan_read_here
        OnlineStep.Speech -> Res.string.batch_plan_heard_here
        OnlineStep.Translation -> Res.string.batch_plan_translated_here
    }

private fun doneOnline(step: OnlineStep): StringResource =
    when (step) {
        OnlineStep.Reading -> Res.string.batch_plan_read_online
        OnlineStep.Speech -> Res.string.batch_plan_heard_online
        OnlineStep.Translation -> Res.string.batch_plan_translated_online
    }

/** How the last run ended, what is saved and what is left. */
@Composable
internal fun summaryOf(batch: BatchState, view: BatchView): String {
    val saved = batch.entries.filter { it.text != null && it.saved != null }
    val files = saved.lastOrNull()?.saved
    val end =
        when (batch.end) {
            RunEnd.Finished -> stringResource(Res.string.batch_finished)
            RunEnd.Cancelled -> stringResource(Res.string.batch_cancelled)
            is RunEnd.Paused, null -> null
        }
    val place =
        if (files?.joined == true) {
            stringResource(Res.string.batch_saved_joined, saved.size, isolated(files.names.joinToString()))
        } else {
            stringResource(Res.string.batch_saved, saved.size, isolated(view.folder.orEmpty()))
        }
    val waiting = batch.waiting.size
    val left = if (waiting > 0) stringResource(Res.string.batch_left, waiting) else null
    return listOfNotNull(end, place, left).joinToString(" ")
}

/** The names of the results for the first file, or for the joined file, as an example. */
@Composable
internal fun exampleOf(batch: BatchState, view: BatchView, app: AppState, joined: Boolean): String {
    val typed = view.joinedName.trim().removeSuffix(".txt").ifEmpty { BatchView().joinedName }
    val base = if (joined) typed else (batch.entries.firstOrNull()?.file?.name ?: "scan.jpg").substringBeforeLast('.')
    val target = view.targetOf(batch, app)
    val text = isolated("$base.txt")
    return if (target == null) text else stringResource(Res.string.two_names, text, isolated("$base.${target.code}.txt"))
}
