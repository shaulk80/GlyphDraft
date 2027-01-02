package com.glyphdraft.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.ModelPack
import com.glyphdraft.ui.ConsentDialog
import com.glyphdraft.ui.isolated
import com.glyphdraft.ui.megabytes
import com.glyphdraft.ui.nameOf
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.cancel
import com.glyphdraft.ui.resources.close_recording_lose
import com.glyphdraft.ui.resources.close_recording_no
import com.glyphdraft.ui.resources.close_recording_note
import com.glyphdraft.ui.resources.close_recording_title
import com.glyphdraft.ui.resources.download
import com.glyphdraft.ui.resources.download_experimental_translation_note
import com.glyphdraft.ui.resources.record_models_note
import com.glyphdraft.ui.resources.record_models_speech
import com.glyphdraft.ui.resources.record_models_title
import com.glyphdraft.ui.resources.record_models_translation
import com.glyphdraft.ui.resources.record_replace
import com.glyphdraft.ui.resources.record_replace_note
import com.glyphdraft.ui.resources.record_without_live
import com.glyphdraft.ui.resources.record_without_models
import com.glyphdraft.ui.resources.record_without_translating
import com.glyphdraft.ui.resources.replace_edited_title
import com.glyphdraft.ui.resources.replace_typed_title
import com.glyphdraft.ui.resources.save_as
import com.glyphdraft.ui.resources.save_first_no
import com.glyphdraft.ui.resources.save_first_note
import com.glyphdraft.ui.resources.save_first_title
import com.glyphdraft.ui.resources.save_recording
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.RecordingAnswer
import com.glyphdraft.ui.state.RecordingQuestion
import com.glyphdraft.ui.timeLabel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The question that a recording waits for an answer to; nothing without one. */
@Composable
internal fun RecordingDialog(question: RecordingQuestion?, state: AppState, onAnswer: (RecordingAnswer) -> Unit) {
    when (question) {
        null -> Unit
        is RecordingQuestion.Consent ->
            ConsentDialog(
                question.request,
                state,
                onAgree = { onAnswer(RecordingAnswer.Yes) },
                onRefuse = { onAnswer(RecordingAnswer.Cancel) },
            )
        is RecordingQuestion.SaveFirst -> {
            val length = timeLabel(question.kept.recording.duration)
            Question(
                Res.string.save_first_title,
                listOf(stringResource(Res.string.save_first_note, isolated(question.kept.name), length)),
                yes = Res.string.save_as,
                other = Res.string.save_first_no,
                onAnswer = onAnswer,
            )
        }
        is RecordingQuestion.ReplaceWords ->
            Question(
                if (question.typed) Res.string.replace_typed_title else Res.string.replace_edited_title,
                listOf(stringResource(Res.string.record_replace_note)),
                yes = Res.string.record_replace,
                onAnswer = onAnswer,
            )
        is RecordingQuestion.Download -> DownloadQuestion(question, onAnswer)
        RecordingQuestion.CloseWhileRecording ->
            Question(
                Res.string.close_recording_title,
                listOf(stringResource(Res.string.close_recording_note)),
                yes = Res.string.save_recording,
                other = Res.string.close_recording_lose,
                cancel = Res.string.close_recording_no,
                onAnswer = onAnswer,
            )
    }
}

/** One question for all models, with the way to record without them. */
@Composable
private fun DownloadQuestion(question: RecordingQuestion.Download, onAnswer: (RecordingAnswer) -> Unit) {
    val experimental = question.translation.any { it.experimental }
    Question(
        Res.string.record_models_title,
        listOfNotNull(
            neededFor(Res.string.record_models_speech, question.speech),
            neededFor(Res.string.record_models_translation, question.translation),
            if (experimental) stringResource(Res.string.download_experimental_translation_note) else null,
            stringResource(Res.string.record_models_note),
        ),
        yes = Res.string.download,
        other =
            when {
                question.speech.isEmpty() -> Res.string.record_without_translating
                question.translation.isEmpty() -> Res.string.record_without_live
                else -> Res.string.record_without_models
            },
        onAnswer = onAnswer,
    )
}

@Composable
private fun neededFor(purpose: StringResource, packs: List<ModelPack>): String? {
    if (packs.isEmpty()) {
        return null
    }

    return stringResource(purpose, packs.map { nameOf(it) }.joinToString(), megabytes(packs.sumOf { it.sizeBytes }))
}

@Composable
private fun Question(
    title: StringResource,
    sentences: List<String>,
    yes: StringResource,
    onAnswer: (RecordingAnswer) -> Unit,
    other: StringResource? = null,
    cancel: StringResource = Res.string.cancel,
) {
    AlertDialog(
        onDismissRequest = { onAnswer(RecordingAnswer.Cancel) },
        title = { Text(stringResource(title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                sentences.forEach { Text(it) }
            }
        },
        confirmButton = { Answer(yes) { onAnswer(RecordingAnswer.Yes) } },
        dismissButton = {
            Answer(cancel) { onAnswer(RecordingAnswer.Cancel) }
            other?.let { Answer(it) { onAnswer(RecordingAnswer.Other) } }
        },
    )
}

@Composable
private fun Answer(label: StringResource, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(stringResource(label)) }
}
