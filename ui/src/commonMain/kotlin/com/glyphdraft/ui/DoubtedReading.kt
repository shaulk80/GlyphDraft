package com.glyphdraft.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.doubted_note
import com.glyphdraft.ui.resources.install_and_read_again
import com.glyphdraft.ui.resources.read_with_service
import com.glyphdraft.ui.resources.read_with_service_note
import com.glyphdraft.ui.resources.retake_photo
import com.glyphdraft.ui.resources.retake_photo_note
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import org.jetbrains.compose.resources.stringResource

/** Warns that the text is probably wrong and says what to try; the text stays visible and can still be copied. */
@Composable
internal fun DoubtedReadingHint(result: RecognitionResult, state: AppState, controller: AppController) {
    if (!result.lowQuality) {
        return
    }

    val free = !state.busy && !state.asking
    HintCard(stringResource(Res.string.doubted_note)) {
        if (state.canRetake) {
            OutlinedAction(stringResource(Res.string.retake_photo), controller::openCamera, enabled = free, icon = AppIcons.Camera)
            Text(stringResource(Res.string.retake_photo_note), style = MaterialTheme.typography.bodySmall)
        }
        if (state.canInstallMissingReaders) {
            val packs = state.missingReadingPacks
            val names = packs.map { nameOf(it) }.joinToString()
            val label = stringResource(Res.string.install_and_read_again, names, megabytes(packs.sumOf { it.sizeBytes }))
            OutlinedAction(label, controller::installMissingReaders, enabled = free)
        }
        val reader = state.hintReader
        if (state.canReadOnline && reader != null) {
            val label = stringResource(Res.string.read_with_service, reader.name)
            OutlinedAction(label, controller::readOnline, enabled = free, icon = AppIcons.Recognize)
            Text(stringResource(Res.string.read_with_service_note, reader.name), style = MaterialTheme.typography.bodySmall)
        }
    }
}
