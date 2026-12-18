package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.ImageInput
import com.glyphdraft.ui.state.Activity
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.SessionText

/** Pick an image or an audio file, choose the language (or auto-detect), start recognition. */
@Composable
fun HomeScreen(state: AppState, controller: AppController) {
    BoxWithConstraints {
        val wide = maxWidth >= WideLayoutMinWidth
        CenteredColumn {
            BackToResult(state, controller)
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    InputCard(state, controller, Modifier.weight(1f))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        LanguageSection(state, controller)
                        TargetSection(state, controller)
                        RecognizeSection(state, controller)
                    }
                }
            } else {
                InputCard(state, controller, Modifier.fillMaxWidth())
                LanguageSection(state, controller)
                TargetSection(state, controller)
                RecognizeSection(state, controller)
            }
        }
    }
}

/**
 * The way back to the text of the session, also after another file was chosen: the button names the file the text came
 * from. Nothing shows before the first text.
 */
@Composable
private fun BackToResult(state: AppState, controller: AppController) {
    val text = state.session.text ?: return
    OutlinedButton(onClick = controller::openResult, enabled = state.canOpenResult) { Text(backToResultLabel(text)) }
}

internal fun backToResultLabel(text: SessionText): String = "Back to the text of ${text.source.name}"

@Composable
private fun InputCard(state: AppState, controller: AppController, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (state.takesAudio) "1. Audio" else "1. Image", style = MaterialTheme.typography.titleMedium)
            InputChoice(state, controller)
            Text(describeInput(state), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(
                onClick = if (state.takesAudio) controller::pickAudio else controller::pickImage,
                enabled = !state.busy,
            ) {
                Text(pickLabel(state))
            }
            if (state.offersCamera && !state.takesAudio) {
                OutlinedButton(onClick = controller::openCamera, enabled = !state.busy && !state.asking) {
                    Text("Take photo")
                }
            }
        }
    }
}

private fun describeInput(state: AppState): String = if (state.takesAudio) describeAudio(state.session.audio?.input) else describe(state.session.image?.input)

private fun pickLabel(state: AppState): String {
    val kind = if (state.takesAudio) "audio file" else "image"
    return if (state.inputName == null) "Choose $kind…" else "Choose another $kind…"
}

@Composable
private fun LanguageSection(state: AppState, controller: AppController) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (state.takesAudio) "2. Language spoken" else "2. Language of the text", style = MaterialTheme.typography.titleMedium)
        LanguageDropdown(
            selected = state.language,
            state = state,
            enabled = !state.busy,
            onSelected = controller::selectLanguage,
            input = state.session.inputKind,
        )
        // Both notes are about the speech models of the device.
        if (state.takesAudio && !state.hearsOnline) {
            val language = state.language
            val note = if (language == null) DETECTION_NOTE else speechAccuracyNote(state, language)
            note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

/** The language to translate into, or "Don't translate"; shown when the models can translate at all. */
@Composable
private fun TargetSection(state: AppState, controller: AppController) {
    if (state.targets.isEmpty()) {
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("3. Translate into", style = MaterialTheme.typography.titleMedium)
        TargetDropdown(
            selected = state.target,
            source = state.language,
            state = state,
            enabled = !state.busy,
            onSelected = controller::selectTarget,
        )
        Text(targetNote(state), style = MaterialTheme.typography.bodySmall)
        state.chosenTranslator?.takeIf { state.target != null && state.target != state.language }?.let {
            HintCard(translationLeavesDeviceNote(it))
        }
    }
}

private fun targetNote(state: AppState): String {
    val source = if (state.takesAudio) "speech" else "text"
    return when {
        state.target == null && state.takesAudio -> "The speech is only written down, not translated."
        state.target == null -> "The text is only read, not translated."
        state.target == state.language -> "The $source is already in ${state.target.displayName}, so it will not be translated."
        state.translatesOnline -> "Translated online; no models are needed."
        state.language == null && state.takesAudio -> "The route and the models it needs are shown after the speech is written down."
        state.language == null -> "The route and the models it needs are shown after the text is read."
        else -> "Translated on this device; models are downloaded once."
    }
}

@Composable
private fun RecognizeSection(state: AppState, controller: AppController) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val step = if (state.targets.isEmpty()) 3 else 4
        val title = if (state.takesAudio) "Write down the speech" else "Read the text"
        Text("$step. $title", style = MaterialTheme.typography.titleMedium)
        if (state.takesAudio) {
            AudioPlaceNote(state.chosenRecognizer)
        } else {
            state.chosenReader?.let { LeavesDeviceMark(it) }
        }
        if (state.activity != Activity.Recognizing) {
            Button(onClick = controller::recognize, enabled = state.canRecognize) {
                Text(if (state.takesAudio) "Recognize speech" else "Recognize text")
            }
        } else if (state.takesAudio) {
            SpeechProgressRow(state.speechProgress, state.hearsOnline, controller::cancelRecognition)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator()
                OutlinedButton(onClick = controller::cancelRecognition) { Text("Cancel") }
            }
        }
    }
}

private fun describe(image: ImageInput?): String =
    if (image == null) {
        "No image chosen yet."
    } else {
        "${image.name} (${image.bytes.size} bytes)"
    }
