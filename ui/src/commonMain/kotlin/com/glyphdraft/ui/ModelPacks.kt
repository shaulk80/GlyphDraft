package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.InstallProgress
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.speech
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.cancel
import com.glyphdraft.ui.resources.close
import com.glyphdraft.ui.resources.download
import com.glyphdraft.ui.resources.download_experimental_speech_note
import com.glyphdraft.ui.resources.download_experimental_translation_note
import com.glyphdraft.ui.resources.download_failed
import com.glyphdraft.ui.resources.download_for_reading
import com.glyphdraft.ui.resources.download_for_speech
import com.glyphdraft.ui.resources.download_for_translation
import com.glyphdraft.ui.resources.download_models_title
import com.glyphdraft.ui.resources.download_new_models_note
import com.glyphdraft.ui.resources.download_packs_for_reading
import com.glyphdraft.ui.resources.download_retry
import com.glyphdraft.ui.resources.download_running
import com.glyphdraft.ui.resources.download_speech_title
import com.glyphdraft.ui.resources.download_then_audio_sent
import com.glyphdraft.ui.resources.download_then_audio_stays
import com.glyphdraft.ui.resources.download_then_images_sent
import com.glyphdraft.ui.resources.download_then_images_stay
import com.glyphdraft.ui.resources.model_download
import com.glyphdraft.ui.resources.model_experimental
import com.glyphdraft.ui.resources.model_in_use
import com.glyphdraft.ui.resources.model_installed
import com.glyphdraft.ui.resources.model_memory_note
import com.glyphdraft.ui.resources.model_remove_last_speech_note
import com.glyphdraft.ui.resources.model_remove_note
import com.glyphdraft.ui.resources.model_remove_title
import com.glyphdraft.ui.resources.model_use
import com.glyphdraft.ui.resources.models_title
import com.glyphdraft.ui.resources.part_of_whole
import com.glyphdraft.ui.resources.remove
import com.glyphdraft.ui.resources.size_megabytes
import com.glyphdraft.ui.state.AfterInstall
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.InstallPrompt
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val BYTES_PER_MB = 1024L * 1024L
private const val BYTES_PER_GB = 1024L * BYTES_PER_MB
private const val TENTHS = 10L

/** "13.4 MB": the download sizes the user sees, cut (not rounded) after one decimal. */
@Composable
internal fun megabytes(bytes: Long): String = inTenths(Res.string.size_megabytes, bytes * TENTHS / BYTES_PER_MB)

/**
 * "Needs about 1.2 GB of memory while it works.", to the nearest tenth. Null for a pack whose memory need is not worth
 * saying.
 */
@Composable
private fun memoryNote(pack: ModelPack): String? {
    val bytes = pack.memoryBytes
    if (bytes == null) {
        return null
    }

    val halfATenth = BYTES_PER_GB / (2 * TENTHS)
    return inTenths(Res.string.model_memory_note, (bytes + halfATenth) * TENTHS / BYTES_PER_GB)
}

/** The [text] with a number of [tenths] in it; it gets the whole part and the decimal, and has the sign between them. */
@Composable
private fun inTenths(text: StringResource, tenths: Long): String = stringResource(text, tenths / TENTHS, tenths % TENTHS)

@Composable
private fun languagesOf(pack: ModelPack): String = pack.languages.map { nameOf(it) }.joinToString()

/** A speech download is offered on its own (from the model list), never together with other packs. */
private fun isSpeech(prompt: InstallPrompt): Boolean = prompt.packs.all { it.kind == PackKind.Speech }

/** The download dialog of the first use: offer, progress with cancel, failure with retry. Shows nothing without a prompt. */
@Composable
fun InstallDialog(state: AppState, controller: AppController) {
    val prompt = state.installPrompt
    if (prompt == null) {
        return
    }

    AlertDialog(
        onDismissRequest = controller::dismissInstall,
        title = { Text(titleOf(prompt)) },
        text = { InstallDialogBody(prompt, state.chosenReader, state.chosenRecognizer) },
        confirmButton = {
            if (!prompt.running) {
                TextButton(onClick = controller::confirmInstall) {
                    Text(stringResource(if (prompt.error == null) Res.string.download else Res.string.download_retry))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = controller::dismissInstall) {
                Text(stringResource(if (prompt.running || prompt.error == null) Res.string.cancel else Res.string.close))
            }
        },
    )
}

@Composable
private fun titleOf(prompt: InstallPrompt): String =
    when {
        prompt.error != null -> stringResource(Res.string.download_failed)
        prompt.running -> stringResource(Res.string.download_running, namesOf(prompt))
        isSpeech(prompt) -> stringResource(Res.string.download_speech_title)
        else -> stringResource(Res.string.download_models_title)
    }

@Composable
private fun namesOf(prompt: InstallPrompt): String = prompt.packs.map { nameOf(it) }.joinToString()

@Composable
private fun offerOf(prompt: InstallPrompt): String {
    val size = megabytes(prompt.totalBytes)
    if (prompt.then == AfterInstall.Translate) {
        return stringResource(Res.string.download_for_translation, namesOf(prompt), size)
    }

    if (isSpeech(prompt)) {
        return stringResource(Res.string.download_for_speech, namesOf(prompt), size)
    }

    val languages = prompt.packs.map { languagesOf(it) }.joinToString()
    // The names of several packs run into each other ("Latin scripts, Chinese and Japanese, Russian"), so they are counted.
    val only = prompt.packs.singleOrNull()
    if (only != null) {
        return stringResource(Res.string.download_for_reading, languages, nameOf(only), size)
    }

    val count = prompt.packs.size
    return pluralStringResource(Res.plurals.download_packs_for_reading, count, languages, count, size)
}

/** What the download means for privacy and the network; with an [onlineReader] chosen, images do leave the device. */
@Composable
private fun afterwardsNote(onlineReader: OnlineReader?): String =
    if (onlineReader == null) {
        stringResource(Res.string.download_then_images_stay)
    } else {
        stringResource(Res.string.download_then_images_sent, onlineReader.name)
    }

@Composable
private fun InstallDialogBody(prompt: InstallPrompt, onlineReader: OnlineReader?, onlineRecognizer: OnlineRecognizer?) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            prompt.error != null -> Text(textOf(prompt.error))
            prompt.running -> DownloadProgress(prompt.progress)
            else -> {
                if (prompt.replacesModels) {
                    Text(stringResource(Res.string.download_new_models_note))
                }

                Text(offerOf(prompt))
                for (note in prompt.packs.mapNotNull { memoryNote(it) }) {
                    Text(note)
                }
                if (prompt.packs.any { it.experimental }) {
                    Text(stringResource(experimentalNote(prompt)))
                }
                Text(if (isSpeech(prompt)) speechAfterwardsNote(onlineRecognizer) else afterwardsNote(onlineReader))
            }
        }
    }
}

private fun experimentalNote(prompt: InstallPrompt): StringResource =
    if (isSpeech(prompt)) Res.string.download_experimental_speech_note else Res.string.download_experimental_translation_note

/** The speech twin of [afterwardsNote]; with an [onlineRecognizer] chosen, audio does leave the device. */
@Composable
private fun speechAfterwardsNote(onlineRecognizer: OnlineRecognizer?): String =
    if (onlineRecognizer == null) {
        stringResource(Res.string.download_then_audio_stays)
    } else {
        stringResource(Res.string.download_then_audio_sent, onlineRecognizer.name)
    }

@Composable
private fun DownloadProgress(progress: InstallProgress?) {
    ProgressBar(progress?.fraction)

    if (progress != null && progress.bytesTotal > 0L) {
        val done = stringResource(Res.string.part_of_whole, megabytes(progress.bytesDone), megabytes(progress.bytesTotal))
        Text(done, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * Under the name of a pack: the languages it reads or hears (a translation model names none), the memory a large one
 * needs and the mark of an experimental one.
 */
@Composable
private fun PackDetail(pack: ModelPack) {
    val languages = languagesOf(pack)
    if (languages.isNotEmpty() && languages != nameOf(pack)) {
        Text(languages.asEntry(), style = MaterialTheme.typography.bodySmall)
    }

    val memory = memoryNote(pack)
    if (memory != null) {
        Text(memory, style = MaterialTheme.typography.bodySmall)
    }

    if (pack.experimental) {
        Text(stringResource(Res.string.model_experimental), style = MaterialTheme.typography.bodySmall)
    }
}

/** The settings list of the [packs] of one step: size, whether installed, and the download button for those that are not. */
@Composable
internal fun ModelPackSection(packs: List<ModelPack>, state: AppState, controller: AppController) {
    SettingsBlock(stringResource(Res.string.models_title, packs.count { state.isInstalled(it) }, packs.size)) {
        for (pack in packs) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(nameOf(pack).asEntry())
                    PackDetail(pack)
                }
                if (state.isInstalled(pack)) {
                    InstalledActions(pack, state, controller)
                } else {
                    val download = stringResource(Res.string.model_download, megabytes(pack.sizeBytes))
                    OutlinedAction(download, { controller.requestInstall(pack) }, enabled = !state.busy)
                }
            }
        }
    }
}

/**
 * What an installed pack offers: "Installed"; for a speech pack also "Remove", and, when another speech pack is installed
 * too, which of them hears the audio ("In use", or "Use this model" to switch).
 */
@Composable
private fun InstalledActions(pack: ModelPack, state: AppState, controller: AppController) {
    if (pack.kind != PackKind.Speech) {
        Text(stringResource(Res.string.model_installed))
        return
    }

    Column(horizontalAlignment = Alignment.End) {
        if (!state.choosesSpeechModel) {
            Text(stringResource(Res.string.model_installed))
        } else if (state.activeSpeechPack == pack) {
            Text(stringResource(Res.string.model_in_use))
        } else {
            OutlinedAction(stringResource(Res.string.model_use), { controller.selectSpeechModel(pack.id) }, enabled = !state.busy)
        }
        TextButton(onClick = { controller.requestRemove(pack) }, enabled = !state.busy && !state.asking) {
            Text(stringResource(Res.string.remove))
        }
    }
}

/** The confirmation of a removal, with the space it frees and what stops working; shows nothing without a pack to remove. */
@Composable
fun RemoveDialog(state: AppState, controller: AppController) {
    val pack = state.removePrompt
    if (pack == null) {
        return
    }

    AlertDialog(
        onDismissRequest = controller::dismissRemove,
        title = { Text(stringResource(Res.string.model_remove_title, nameOf(pack))) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.model_remove_note, megabytes(pack.sizeBytes)))
                if (!state.hearsWithout(pack)) {
                    Text(stringResource(Res.string.model_remove_last_speech_note))
                }
            }
        },
        confirmButton = { TextButton(onClick = controller::confirmRemove) { Text(stringResource(Res.string.remove)) } },
        dismissButton = { TextButton(onClick = controller::dismissRemove) { Text(stringResource(Res.string.cancel)) } },
    )
}
