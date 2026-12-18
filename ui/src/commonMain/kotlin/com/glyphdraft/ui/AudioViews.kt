package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.Accuracy
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.speech
import com.glyphdraft.core.speechPack
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.InputKind
import kotlin.time.Duration

internal const val IMAGE_CHOICE = "Image"
internal const val AUDIO_CHOICE = "Audio"

internal const val AUDIO_STAYS_NOTE = "Speech is recognized on this device; the audio never leaves it."

internal const val DETECTION_NOTE =
    "The language is detected from the speech, which often fails for Hebrew. Choosing it is safer."

internal const val LOADING_SPEECH_MODEL = "Loading the speech model…"

internal const val PREPARING_AUDIO = "Preparing the audio…"

/** Whisper is OpenAI's, under the MIT license; the ONNX conversions are Xenova's (decision 0032). */
internal const val SPEECH_CREDITS =
    "Speech recognition uses Whisper models by OpenAI (MIT license), converted to ONNX and quantized to int8 by Xenova."

/** The choice between an image and an audio file; shown when the app takes audio at all. */
@Composable
internal fun InputChoice(state: AppState, controller: AppController) {
    if (!state.offersAudio) {
        return
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (kind in InputKind.entries) {
            ChoiceChip(
                if (kind == InputKind.Audio) AUDIO_CHOICE else IMAGE_CHOICE,
                selected = state.session.inputKind == kind,
                enabled = !state.busy,
                onClick = { controller.chooseInput(kind) },
                icon = if (kind == InputKind.Audio) AppIcons.Audio else AppIcons.Image,
            )
        }
    }
}

/** What to expect before audio is written down on this device: how its language is found, or how well the chosen one goes. */
@Composable
internal fun SpeechLanguageNote(state: AppState) {
    if (!state.takesAudio || state.hearsOnline) {
        return
    }

    val language = state.language
    val note = if (language == null) DETECTION_NOTE else speechAccuracyNote(state, language)
    note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
}

/** "talk.wav (3.2 MB)"; the size is left out where the platform does not tell it. */
internal fun describeAudio(audio: AudioInput?): String {
    if (audio == null) {
        return "No audio chosen yet."
    }

    val size = audio.sizeBytes ?: return audio.name
    return "${audio.name} (${megabytes(size)})"
}

/** How much of the audio is written down, and the way to stop. */
@Composable
internal fun SpeechProgressRow(progress: SpeechProgress?, online: Boolean, onCancel: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ProgressBar(progress?.fraction)
        Text(speechProgressLabel(progress, online), style = MaterialTheme.typography.bodySmall)
        OutlinedAction("Cancel", onCancel, icon = AppIcons.Stop)
    }
}

/** Nothing is reported before the model is loaded, or the file opened to be sent; the length of some files is not known. */
internal fun speechProgressLabel(progress: SpeechProgress?, online: Boolean = false): String {
    if (progress == null) {
        return if (online) PREPARING_AUDIO else LOADING_SPEECH_MODEL
    }

    val total = progress.total ?: return "${timeLabel(progress.done)} written down"
    return "${timeLabel(progress.done)} of ${timeLabel(total)}"
}

/** "0:07", "12:30" or "1:02:03". */
internal fun timeLabel(duration: Duration): String =
    duration.toComponents { hours, minutes, seconds, _ ->
        val tail = seconds.toString().padStart(2, '0')
        if (hours > 0) {
            "$hours:${minutes.toString().padStart(2, '0')}:$tail"
        } else {
            "$minutes:$tail"
        }
    }

/**
 * What to expect of the speech model in [language] (decision 0032), with the way to a better one while it is not
 * installed; null when there is nothing to warn about.
 */
internal fun speechAccuracyNote(state: AppState, language: Language): String? {
    val pack = state.packs.speechPack(state.installedPackIds, language) ?: return null
    val warning =
        when (pack.accuracy[language]) {
            Accuracy.Poor -> "${language.displayName} speech is often written down wrongly. Check every line."
            Accuracy.Experimental -> "${language.displayName} speech is experimental: expect mistakes."
            Accuracy.Good, null -> return null
        }

    val better = state.packs.speech().last()
    if (better == pack || state.isInstalled(better)) {
        return warning
    }

    return "$warning The model \"${better.displayName}\" in Settings makes fewer."
}
