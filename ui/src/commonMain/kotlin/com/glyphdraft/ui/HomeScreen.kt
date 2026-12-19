package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.ImageInput
import com.glyphdraft.ui.state.Activity
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.OnlineStep
import com.glyphdraft.ui.state.ReadText
import com.glyphdraft.ui.state.SessionText
import com.glyphdraft.ui.state.Source
import com.glyphdraft.ui.state.TypedText

private val PictureHeight = 260.dp
private val PlayerMinHeight = 120.dp

/** Pick an image or an audio file, or go and type a text; choose the languages, then recognize, with or without translating. */
@Composable
internal fun HomeScreen(state: AppState, controller: AppController, preview: PreviewState, sound: SoundState) {
    BoxWithConstraints {
        val wide = maxWidth >= WideLayoutMinWidth
        CenteredColumn {
            state.session.text?.let { OpenTextButton(backToTextLabel(it), state, controller) }
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    InputCard(state, controller, preview, sound, Modifier.weight(1f))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        LanguageSection(state, controller)
                        TargetSection(state, controller)
                        RecognizeSection(state, controller)
                    }
                }
            } else {
                InputCard(state, controller, preview, sound, Modifier.fillMaxWidth())
                LanguageSection(state, controller)
                TargetSection(state, controller)
                RecognizeSection(state, controller)
            }
        }
    }
}

internal const val TYPE_TEXT_LABEL = "Type or paste text"

/** The way back to the text of the session, also after another file was chosen: it names the file the text came from. */
internal fun backToTextLabel(text: SessionText): String =
    when (text) {
        is ReadText -> "Back to the text of ${text.name}"
        is TypedText -> "Back to your text"
    }

@Composable
private fun OpenTextButton(label: String, state: AppState, controller: AppController) {
    OutlinedAction(label, controller::openResult, enabled = state.canOpenResult)
}

@Composable
private fun InputCard(state: AppState, controller: AppController, preview: PreviewState, sound: SoundState, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (state.takesAudio) "1. Audio" else "1. Image", style = MaterialTheme.typography.titleMedium)
            InputChoice(state, controller)
            Text(describeInput(state), style = MaterialTheme.typography.bodyMedium)
            ChosenPicture(state, controller, preview)
            ChosenSound(state, sound)
            OutlinedAction(
                pickLabel(state),
                onClick = if (state.takesAudio) controller::pickAudio else controller::pickImage,
                enabled = !state.busy,
                icon = AppIcons.Open,
            )
            if (state.offersCamera && !state.takesAudio) {
                OutlinedAction("Take photo", controller::openCamera, enabled = !state.busy && !state.asking, icon = AppIcons.Camera)
            }
            if (state.session.text == null) {
                OpenTextButton(TYPE_TEXT_LABEL, state, controller)
            }
        }
    }
}

/** The image that is read next. A finger moves it only while it is zoomed, else it scrolls the screen. */
@Composable
private fun ChosenPicture(state: AppState, controller: AppController, preview: PreviewState) {
    val source = state.session.source
    if (source !is Source.Image || !preview.canShow) {
        return
    }

    val ground = MaterialTheme.colorScheme.surfaceVariant
    Surface(color = ground, shape = ButtonShape, modifier = Modifier.fillMaxWidth().height(PictureHeight)) {
        ImagePane(source.input, preview)
    }
    ImageTools(source.input, preview, state.canTurnImage, controller::turnImage)
}

/** The audio that is written down next. */
@Composable
private fun ChosenSound(state: AppState, sound: SoundState) {
    val source = state.session.source
    if (source !is Source.Audio || !sound.canShow) {
        return
    }

    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = ButtonShape) {
        PlayerPane(source.input, sound, Modifier.fillMaxWidth().heightIn(min = PlayerMinHeight))
    }
}

internal fun describeInput(state: AppState): String = if (state.takesAudio) describeAudio(state.session.audio?.input) else describe(state.session.image?.input)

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
        SpeechLanguageNote(state)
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
            HintCard(leavesDeviceNote(OnlineStep.Translation, it.name))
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
            state.chosenReader?.let { HintCard(leavesDeviceNote(OnlineStep.Reading, it.name)) }
        }
        if (state.activity != Activity.Recognizing) {
            RecognizeButtons(state, controller)
        } else if (state.takesAudio) {
            SpeechProgressRow(state.speechProgress, state.hearsOnline, controller::cancelRecognition)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator()
                OutlinedAction("Cancel", controller::cancelRecognition, icon = AppIcons.Stop)
            }
        }
    }
}

internal const val RECOGNIZE_AND_TRANSLATE_LABEL = "Recognize + translate"

/** Takes the text alone, or goes on with the translation; the second only when there is a language to translate into. */
@Composable
private fun RecognizeButtons(state: AppState, controller: AppController) {
    val label = if (state.takesAudio) "Recognize speech" else "Recognize text"
    MainButton(label, controller::recognize, enabled = state.canRecognize, icons = listOf(AppIcons.Recognize))
    if (state.target != null) {
        MainButton(
            RECOGNIZE_AND_TRANSLATE_LABEL,
            controller::recognizeAndTranslate,
            enabled = state.canRecognizeAndTranslate,
            icons = listOf(AppIcons.Recognize, AppIcons.Translate),
        )
    }
}

private fun describe(image: ImageInput?): String =
    if (image == null) {
        "No image chosen yet."
    } else {
        "${image.name} (${image.bytes.size} bytes)"
    }
