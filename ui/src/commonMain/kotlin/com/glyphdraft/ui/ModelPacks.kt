package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AfterInstall
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.InstallPrompt

private const val BYTES_PER_MB = 1024L * 1024L
private const val BYTES_PER_GB = 1024L * BYTES_PER_MB
private const val TENTHS = 10L

/** "13.4 MB": the download sizes the user sees, to one decimal. */
internal fun megabytes(bytes: Long): String = "${tenthsOf(bytes, BYTES_PER_MB)} MB"

/**
 * "Needs about 1.2 GB of memory while it works.", to the nearest tenth. Null for a pack whose memory need is not worth
 * saying.
 */
internal fun memoryNote(pack: ModelPack): String? {
    val bytes = pack.memoryBytes
    if (bytes == null) {
        return null
    }

    val halfATenth = BYTES_PER_GB / (2 * TENTHS)
    return "Needs about ${tenthsOf(bytes + halfATenth, BYTES_PER_GB)} GB of memory while it works."
}

/** [bytes] in units of [unit], cut (not rounded) after one decimal. */
private fun tenthsOf(bytes: Long, unit: Long): String {
    val tenths = bytes * TENTHS / unit
    return "${tenths / TENTHS}.${tenths % TENTHS}"
}

private fun languagesOf(pack: ModelPack): String = pack.languages.joinToString { it.displayName }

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
                TextButton(onClick = controller::confirmInstall) { Text(if (prompt.error == null) "Download" else "Retry") }
            }
        },
        dismissButton = {
            TextButton(onClick = controller::dismissInstall) { Text(if (prompt.running || prompt.error == null) "Cancel" else "Close") }
        },
    )
}

private fun titleOf(prompt: InstallPrompt): String =
    when {
        prompt.error != null -> "Download failed"
        prompt.running -> "Downloading ${namesOf(prompt)}"
        isSpeech(prompt) -> "Download a speech model?"
        else -> "Download language models?"
    }

private fun namesOf(prompt: InstallPrompt): String = prompt.packs.joinToString { it.displayName }

private fun offerOf(prompt: InstallPrompt): String {
    val size = megabytes(prompt.totalBytes)
    if (prompt.then == AfterInstall.Translate) {
        return "Translating needs ${namesOf(prompt)}: $size, downloaded once."
    }

    if (isSpeech(prompt)) {
        return "Recognizing speech needs the model \"${namesOf(prompt)}\": $size, downloaded once."
    }

    val languages = prompt.packs.joinToString { languagesOf(it) }
    // The names of several packs run into each other ("Latin scripts, Chinese and Japanese, Russian"), so they are counted.
    val only = prompt.packs.singleOrNull()
    val models = if (only == null) "${prompt.packs.size} model packs" else "the ${only.displayName} models"
    return "Reading $languages needs $models: $size, downloaded once."
}

/** What the download means for privacy and the network; with an [onlineReader] chosen, images do leave the device. */
internal fun afterwardsNote(onlineReader: OnlineReader?): String {
    if (onlineReader == null) {
        return "Afterwards it works offline. Images never leave this device."
    }

    return "Afterwards these models work offline. Images are still sent to ${onlineReader.name} to be read, as chosen in Settings."
}

@Composable
private fun InstallDialogBody(prompt: InstallPrompt, onlineReader: OnlineReader?, onlineRecognizer: OnlineRecognizer?) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            prompt.error != null -> Text(prompt.error)
            prompt.running -> DownloadProgress(prompt.progress)
            else -> {
                if (prompt.replacesModels) {
                    Text("This version reads with new models, so a download is needed again.")
                }

                Text(offerOf(prompt))
                for (note in prompt.packs.mapNotNull(::memoryNote)) {
                    Text(note)
                }
                if (prompt.packs.any { it.experimental }) {
                    Text(experimentalNote(prompt))
                }
                Text(if (isSpeech(prompt)) speechAfterwardsNote(onlineRecognizer) else afterwardsNote(onlineReader))
            }
        }
    }
}

private fun experimentalNote(prompt: InstallPrompt): String {
    if (isSpeech(prompt)) {
        return "This speech model is experimental: expect mistakes."
    }

    return "Part of this translation is experimental: the quality is lower."
}

/** The speech twin of [afterwardsNote]; with an [onlineRecognizer] chosen, audio does leave the device. */
internal fun speechAfterwardsNote(onlineRecognizer: OnlineRecognizer?): String {
    if (onlineRecognizer == null) {
        return "Afterwards it works offline. Audio never leaves this device."
    }

    return "Afterwards this model works offline. Audio is still sent to ${onlineRecognizer.name} to be written down, as chosen in Settings."
}

@Composable
private fun DownloadProgress(progress: InstallProgress?) {
    ProgressBar(progress?.fraction)

    if (progress != null && progress.bytesTotal > 0L) {
        Text("${megabytes(progress.bytesDone)} of ${megabytes(progress.bytesTotal)}", style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * Under the name of a pack: the languages it reads or hears (a translation model names none), the memory a large one
 * needs and the mark of an experimental one.
 */
@Composable
private fun PackDetail(pack: ModelPack) {
    val languages = languagesOf(pack)
    if (languages.isNotEmpty() && languages != pack.displayName) {
        Text(languages, style = MaterialTheme.typography.bodySmall)
    }

    val memory = memoryNote(pack)
    if (memory != null) {
        Text(memory, style = MaterialTheme.typography.bodySmall)
    }

    if (pack.experimental) {
        Text("Experimental", style = MaterialTheme.typography.bodySmall)
    }
}

internal fun modelsTitle(packs: List<ModelPack>, state: AppState): String =
    "Models on this device (${packs.count { state.isInstalled(it) }} of ${packs.size} installed)"

/** The settings list of the [packs] of one step: size, whether installed, and the download button for those that are not. */
@Composable
internal fun ModelPackSection(packs: List<ModelPack>, state: AppState, controller: AppController) {
    SettingsBlock(modelsTitle(packs, state)) {
        for (pack in packs) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(pack.displayName)
                    PackDetail(pack)
                }
                if (state.isInstalled(pack)) {
                    InstalledActions(pack, state, controller)
                } else {
                    OutlinedButton(onClick = { controller.requestInstall(pack) }, enabled = !state.busy) {
                        Text("Download ${megabytes(pack.sizeBytes)}")
                    }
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
        Text("Installed")
        return
    }

    Column(horizontalAlignment = Alignment.End) {
        if (!state.choosesSpeechModel) {
            Text("Installed")
        } else if (state.activeSpeechPack == pack) {
            Text("In use")
        } else {
            OutlinedButton(onClick = { controller.selectSpeechModel(pack.id) }, enabled = !state.busy) { Text("Use this model") }
        }
        TextButton(onClick = { controller.requestRemove(pack) }, enabled = !state.busy && !state.asking) { Text("Remove") }
    }
}

/** The confirmation of a removal; shows nothing without a pack to remove. */
@Composable
fun RemoveDialog(state: AppState, controller: AppController) {
    val pack = state.removePrompt
    if (pack == null) {
        return
    }

    AlertDialog(
        onDismissRequest = controller::dismissRemove,
        title = { Text("Remove \"${pack.displayName}\"?") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { removeNotes(pack, state).forEach { Text(it) } } },
        confirmButton = { TextButton(onClick = controller::confirmRemove) { Text("Remove") } },
        dismissButton = { TextButton(onClick = controller::dismissRemove) { Text("Cancel") } },
    )
}

/** What the removal means: the space it frees, that the model can be downloaded again, and what stops working. */
internal fun removeNotes(pack: ModelPack, state: AppState): List<String> {
    val freed = megabytes(pack.sizeBytes)
    val notes = mutableListOf("The model is deleted from this device and $freed are freed. It can be downloaded again in Settings.")
    val others = state.packs.speech().filter { it != pack && state.isInstalled(it) }
    if (others.isEmpty()) {
        notes.add("Audio cannot be read until a speech model is downloaded again.")
    }

    return notes
}
