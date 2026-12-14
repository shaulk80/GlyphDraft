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

internal const val SPEECH_SECTION_TITLE = "Speech recognition"

internal const val HEAR_ON_DEVICE_LABEL = "Write down speech on this device"

internal const val RECOGNITION_ASKED_ONCE_NOTE = "You are asked once. In Settings you can go back to writing down speech on this device."

internal const val ONLINE_SPEECH_USE = "Online speech recognition"

internal fun onlineSpeechLabel(recognizer: OnlineRecognizer): String = "$ONLINE_SPEECH_USE: ${recognizer.name}"

internal fun audioLeavesDeviceNote(recognizer: OnlineRecognizer): String = "$ONLINE_SPEECH_USE: the audio is sent to ${recognizer.name}."

internal fun recognitionConsentTitle(recognizer: OnlineRecognizer): String = "Send audio to ${recognizer.name}?"

internal fun heardOnlineLine(recognizerName: String): String = "Written down online by $recognizerName: the audio was sent there."

internal fun OnlineRecognizer.keyed() = KeyedService(id, name, ONLINE_SPEECH_USE, "write down speech online")

/** Where the audio that Home takes is written down, said before it is. */
@Composable
internal fun AudioPlaceNote(recognizer: OnlineRecognizer?) {
    if (recognizer == null) {
        Text(AUDIO_STAYS_NOTE, style = MaterialTheme.typography.bodySmall)
    } else {
        HintCard(audioLeavesDeviceNote(recognizer))
    }
}

/**
 * Where speech is written down: on the device (the default) or by one of the online services, with what choosing one of
 * them means and its key. Shown when the app takes audio and offers a service.
 */
@Composable
internal fun OnlineSpeechSection(state: AppState, controller: AppController) {
    if (!state.offersAudio || state.onlineRecognizers.isEmpty()) {
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(SPEECH_SECTION_TITLE, style = MaterialTheme.typography.titleMedium)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            RadioOption(HEAR_ON_DEVICE_LABEL, selected = !state.hearsOnline, onSelect = { controller.chooseRecognizer(null) })
            for (recognizer in state.onlineRecognizers) {
                RadioOption(
                    onlineSpeechLabel(recognizer),
                    selected = recognizer == state.chosenRecognizer,
                    onSelect = { controller.chooseRecognizer(recognizer.id) },
                    note = recognizer.note,
                )
            }
        }
        val recognizer = state.chosenRecognizer
        if (recognizer == null) {
            Text(AUDIO_STAYS_NOTE)
        } else {
            HintCard(audioLeavesDeviceNote(recognizer))
            RecognizerTerms(recognizer)
            StepKey(OnlineStep.Speech, recognizer.keyed(), state, controller)
        }
    }
}

/** What happens to the audio at [recognizer], the conditions of the service and where its terms are. */
@Composable
private fun RecognizerTerms(recognizer: OnlineRecognizer) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(recognizer.dataUse)
        for (condition in recognizer.conditions) {
            Text(condition)
        }
        TermsAddress(recognizer.termsUrl)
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
                RecognizerTerms(recognizer)
                Text(RECOGNITION_ASKED_ONCE_NOTE)
            }
        },
        confirmButton = { TextButton(onClick = controller::confirmRecognitionConsent) { Text("Send") } },
        dismissButton = { TextButton(onClick = controller::dismissRecognitionConsent) { Text("Cancel") } },
    )
}
