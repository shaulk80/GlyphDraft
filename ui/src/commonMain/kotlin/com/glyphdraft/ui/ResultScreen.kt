package com.glyphdraft.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.ReadText

/**
 * The text of the session to read, correct or write, and its translation below it. Each is copied and saved apart. A text
 * that was read says in which language and by whom.
 */
@Composable
fun ResultScreen(state: AppState, controller: AppController) {
    CenteredColumn {
        val read = state.session.read
        if (read == null) {
            OwnTextHeader(state, controller)
        } else {
            ReadTextHeader(read, state, controller)
        }
        CorrectionHeader(state, controller)
        TextSection(state, controller)
        TranslationControls(state, controller)
        TranslationOutput(state, controller)
    }
}

/** The user's own text: its language is chosen here, because no reading finds it out. */
@Composable
private fun OwnTextHeader(state: AppState, controller: AppController) {
    if (state.session.text != null) {
        Text(OWN_TEXT_LINE, style = MaterialTheme.typography.bodyMedium)
    }
    Text("Language of the text", style = MaterialTheme.typography.titleMedium)
    LanguageDropdown(selected = state.language, state = state, enabled = !state.busy, onSelected = controller::selectLanguage, input = null)
}

@Composable
private fun ReadTextHeader(read: ReadText, state: AppState, controller: AppController) {
    val result = read.result
    Text(languageLine(result), style = MaterialTheme.typography.titleMedium)
    Text(readStepLine(read), style = MaterialTheme.typography.bodyMedium)
    // The language of speech is often detected, so what to expect of the device's model is said here too.
    if (read.isSpoken && read.heardBy == null) {
        speechAccuracyNote(state, result.language)?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
    DoubtedReadingHint(result, state, controller)
}

/** Warns that the text is probably wrong and says what to try; the text stays visible and can still be copied. */
@Composable
internal fun DoubtedReadingHint(result: RecognitionResult, state: AppState, controller: AppController) {
    if (!result.lowQuality) {
        return
    }

    val free = !state.busy && !state.asking
    HintCard(LOW_QUALITY_HINT) {
        if (state.canRetake) {
            OutlinedAction(RETAKE_LABEL, controller::openCamera, enabled = free, icon = AppIcons.Camera)
            Text(RETAKE_NOTE, style = MaterialTheme.typography.bodySmall)
        }
        if (state.canInstallMissingReaders) {
            OutlinedAction(installMissingLabel(state.missingReadingPacks), controller::installMissingReaders, enabled = free)
        }
        val reader = state.hintReader
        if (state.canReadOnline && reader != null) {
            OutlinedAction(readOnlineLabel(reader), controller::readOnline, enabled = free, icon = AppIcons.Recognize)
            Text(readOnlineNote(reader), style = MaterialTheme.typography.bodySmall)
        }
    }
}

internal const val LOW_QUALITY_HINT =
    "This text looks wrong. The language models for this image may not be installed, or another language was chosen. " +
        "Install the models in Settings or choose the language of the image, then read it again."

internal const val RETAKE_LABEL = "Retake photo"

internal const val RETAKE_NOTE = "A dark or blurred photo reads badly: take it again in more light and hold the phone steady."

internal fun installMissingLabel(packs: List<ModelPack>): String =
    "Install ${packs.joinToString { it.displayName }} (${megabytes(packs.sumOf { it.sizeBytes })}) and read again"

internal fun readOnlineLabel(reader: OnlineReader): String = "Read with ${reader.name}"

internal fun readOnlineNote(reader: OnlineReader): String =
    "Once, for this image: it is sent to ${reader.name}. Reading stays on this device afterwards."

private fun languageLine(result: RecognitionResult): String {
    val how = if (result.detected) "detected" else "chosen"
    return "Language: ${result.language.displayName} ($how)"
}
