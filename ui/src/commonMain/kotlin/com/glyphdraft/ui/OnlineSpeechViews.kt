package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.OnlineStep

internal fun recognitionConsentTitle(recognizer: OnlineRecognizer): String = "Send audio to ${recognizer.name}?"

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

/** Asks before the first audio goes to a service. Shows nothing without a question. */
@Composable
internal fun RecognitionConsentDialog(state: AppState, controller: AppController) {
    val recognizer = state.recognitionConsentPrompt
    if (recognizer == null) {
        return
    }

    AlertDialog(
        onDismissRequest = controller::dismissRecognitionConsent,
        title = { Text(recognitionConsentTitle(recognizer)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(recognizer.note)
                ServiceTerms(recognizer.details())
                Text(ASKED_ONCE_NOTE)
            }
        },
        confirmButton = { TextButton(onClick = controller::confirmRecognitionConsent) { Text("Send") } },
        dismissButton = { TextButton(onClick = controller::dismissRecognitionConsent) { Text("Cancel") } },
    )
}
