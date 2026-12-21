package com.glyphdraft.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.ui.state.OnlineStep

internal fun heardOnlineLine(recognizerName: String): String = "Written down online by $recognizerName: the audio was sent there."

/** Where the audio that Home takes is written down, said before it is. */
@Composable
internal fun AudioPlaceNote(recognizer: OnlineRecognizer?) {
    if (recognizer == null) {
        Text(AUDIO_STAYS_NOTE, style = MaterialTheme.typography.bodySmall)
    } else {
        HintCard(leavesDeviceNote(OnlineStep.Speech, recognizer.name))
    }
}
