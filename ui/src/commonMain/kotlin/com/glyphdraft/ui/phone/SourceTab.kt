package com.glyphdraft.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.AppIcons
import com.glyphdraft.ui.InputChoice
import com.glyphdraft.ui.OutlinedAction
import com.glyphdraft.ui.PreviewState
import com.glyphdraft.ui.SoundState
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.studio.ChosenFile
import com.glyphdraft.ui.studio.FileLine
import com.glyphdraft.ui.studio.Pane

internal const val CHOOSE_IMAGE_LABEL = "Choose image…"
internal const val CHOOSE_AUDIO_LABEL = "Choose audio…"
internal const val TAKE_PHOTO_LABEL = "Take photo"

internal const val NO_IMAGE_HINT = "Choose an image to start."
internal const val NO_AUDIO_HINT = "Choose an audio file to start."

private val ButtonSpacing = 8.dp

/** The file that the next text is taken from, to choose it and to look at it. */
@Composable
internal fun SourceTab(
    state: AppState,
    controller: AppController,
    preview: PreviewState,
    sound: SoundState,
    low: Boolean,
    modifier: Modifier,
) {
    Pane(modifier) {
        if (low) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ButtonSpacing)) {
                InputChoice(state, controller)
                OpeningButtons(state, controller)
            }
        } else {
            InputChoice(state, controller)
            OpeningButtons(state, controller)
        }
        ChosenFile(state, preview, sound, if (state.takesAudio) NO_AUDIO_HINT else NO_IMAGE_HINT, Modifier.weight(1f))
        FileLine(state, controller, preview)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpeningButtons(state: AppState, controller: AppController) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(ButtonSpacing)) {
        if (state.takesAudio) {
            OutlinedAction(CHOOSE_AUDIO_LABEL, controller::pickAudio, enabled = !state.busy, icon = AppIcons.Open)
        } else {
            OutlinedAction(CHOOSE_IMAGE_LABEL, controller::pickImage, enabled = !state.busy, icon = AppIcons.Open)
        }
        if (state.offersCameraHere) {
            OutlinedAction(TAKE_PHOTO_LABEL, controller::openCamera, enabled = !state.busy && !state.asking, icon = AppIcons.Camera)
        }
    }
}
