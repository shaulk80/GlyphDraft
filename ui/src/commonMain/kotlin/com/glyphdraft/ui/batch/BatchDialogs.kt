package com.glyphdraft.ui.batch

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
import com.glyphdraft.ui.joinedNames
import com.glyphdraft.ui.megabytes
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.batch_download_and_start
import com.glyphdraft.ui.resources.batch_empty_list
import com.glyphdraft.ui.resources.batch_empty_title
import com.glyphdraft.ui.resources.batch_not_now
import com.glyphdraft.ui.resources.batch_plan_bill
import com.glyphdraft.ui.resources.batch_plan_download
import com.glyphdraft.ui.resources.batch_plan_folder
import com.glyphdraft.ui.resources.batch_remove
import com.glyphdraft.ui.resources.batch_remove_note
import com.glyphdraft.ui.resources.batch_remove_title
import com.glyphdraft.ui.resources.batch_replace_note
import com.glyphdraft.ui.resources.batch_rest_confirm
import com.glyphdraft.ui.resources.batch_rest_download
import com.glyphdraft.ui.resources.batch_rest_note
import com.glyphdraft.ui.resources.batch_rest_title
import com.glyphdraft.ui.resources.batch_start_none
import com.glyphdraft.ui.resources.batch_start_title
import com.glyphdraft.ui.resources.batch_unfinished
import com.glyphdraft.ui.resources.cancel
import com.glyphdraft.ui.resources.replace
import com.glyphdraft.ui.resources.replace_edited_title
import com.glyphdraft.ui.resources.replace_typed_title
import com.glyphdraft.ui.state.AppState
import org.jetbrains.compose.resources.stringResource

/** The question that the batch waits for an answer to; nothing without one. */
@Composable
internal fun BatchDialog(question: BatchQuestion?, app: AppState, onAnswer: (Boolean) -> Unit) {
    when (question) {
        null -> Unit
        is BatchQuestion.Consent ->
            ConsentDialog(question.request, app, onAgree = { onAnswer(true) }, onRefuse = { onAnswer(false) })
        is BatchQuestion.Start -> StartDialog(question, onAnswer)
        is BatchQuestion.TranslateRest -> RestDialog(question, onAnswer)
        is BatchQuestion.Replace ->
            Question(
                stringResource(if (question.typed) Res.string.replace_typed_title else Res.string.replace_edited_title),
                listOf(stringResource(Res.string.batch_replace_note, isolated(question.name))),
                stringResource(Res.string.replace),
                onAnswer,
            )
        is BatchQuestion.Remove ->
            Question(
                counted(Res.plurals.batch_remove_title, question.count),
                removalNotes(question.unfinished),
                stringResource(Res.string.batch_remove),
                onAnswer,
            )
        is BatchQuestion.EmptyList ->
            Question(
                counted(Res.plurals.batch_empty_title, question.count),
                removalNotes(question.unfinished),
                stringResource(Res.string.batch_empty_list),
                onAnswer,
            )
    }
}

@Composable
private fun removalNotes(unfinished: Int): List<String> =
    listOfNotNull(
        if (unfinished > 0) counted(Res.plurals.batch_unfinished, unfinished) else null,
        stringResource(Res.string.batch_remove_note),
    )

/** How many files go where, and what is downloaded first. */
@Composable
private fun StartDialog(question: BatchQuestion.Start, onAnswer: (Boolean) -> Unit) {
    val plan = question.plan
    val packs = question.packs
    val download = if (packs.isEmpty()) null else stringResource(Res.string.batch_plan_download, namesOf(packs), sizeOf(packs))
    val services = plan.services.map { it.name }
    val bill = if (services.isEmpty()) null else stringResource(Res.string.batch_plan_bill, joinedNames(services))
    val folder = stringResource(Res.string.batch_plan_folder, isolated(question.folder))
    Question(
        counted(Res.plurals.batch_start_title, plan.files),
        sentencesOn(plan) + listOfNotNull(download, bill, folder),
        stringResource(if (packs.isEmpty()) Res.string.batch_start_none else Res.string.batch_download_and_start),
        onAnswer,
    )
}

@Composable
private fun RestDialog(question: BatchQuestion.TranslateRest, onAnswer: (Boolean) -> Unit) {
    val packs = question.packs
    Question(
        counted(Res.plurals.batch_rest_title, question.names.size),
        listOf(
            stringResource(Res.string.batch_rest_note, isolated(namesIn(question.names))),
            stringResource(Res.string.batch_rest_download, namesOf(packs), sizeOf(packs)),
        ),
        stringResource(Res.string.batch_rest_confirm),
        onAnswer,
        no = stringResource(Res.string.batch_not_now),
    )
}

@Composable
private fun sizeOf(packs: List<ModelPack>): String = megabytes(packs.sumOf { it.sizeBytes })

@Composable
private fun Question(
    title: String,
    sentences: List<String>,
    yes: String,
    onAnswer: (Boolean) -> Unit,
    no: String = stringResource(Res.string.cancel),
) {
    AlertDialog(
        onDismissRequest = { onAnswer(false) },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                sentences.forEach { Text(it) }
            }
        },
        confirmButton = { TextButton(onClick = { onAnswer(true) }) { Text(yes) } },
        dismissButton = { TextButton(onClick = { onAnswer(false) }) { Text(no) } },
    )
}
