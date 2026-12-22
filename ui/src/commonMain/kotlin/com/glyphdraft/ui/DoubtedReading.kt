package com.glyphdraft.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState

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
