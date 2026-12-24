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
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.choose_audio
import com.glyphdraft.ui.resources.choose_audio_hint
import com.glyphdraft.ui.resources.choose_image
import com.glyphdraft.ui.resources.choose_image_hint
import com.glyphdraft.ui.resources.take_photo
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.studio.ChosenFile
import com.glyphdraft.ui.studio.FileLine
import com.glyphdraft.ui.studio.Pane
import org.jetbrains.compose.resources.stringResource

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
        val hint = stringResource(if (state.takesAudio) Res.string.choose_audio_hint else Res.string.choose_image_hint)
        ChosenFile(state, preview, sound, hint, Modifier.weight(1f))
        FileLine(state, controller, preview)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpeningButtons(state: AppState, controller: AppController) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(ButtonSpacing)) {
        if (state.takesAudio) {
            OutlinedAction(stringResource(Res.string.choose_audio), controller::pickAudio, enabled = !state.busy, icon = AppIcons.Open)
        } else {
            OutlinedAction(stringResource(Res.string.choose_image), controller::pickImage, enabled = !state.busy, icon = AppIcons.Open)
        }
        if (state.offersCameraHere) {
            OutlinedAction(
                stringResource(Res.string.take_photo),
                controller::openCamera,
                enabled = !state.busy && !state.asking,
                icon = AppIcons.Camera,
            )
        }
    }
}
