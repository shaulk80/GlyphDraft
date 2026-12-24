package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.Accuracy
import com.glyphdraft.core.Language
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.speech
import com.glyphdraft.core.speechPack
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.input_audio
import com.glyphdraft.ui.resources.input_image
import com.glyphdraft.ui.resources.part_of_whole
import com.glyphdraft.ui.resources.speech_better_model_note
import com.glyphdraft.ui.resources.speech_detection_note
import com.glyphdraft.ui.resources.speech_experimental_note
import com.glyphdraft.ui.resources.speech_loading_model
import com.glyphdraft.ui.resources.speech_poor_note
import com.glyphdraft.ui.resources.speech_preparing
import com.glyphdraft.ui.resources.speech_time_done
import com.glyphdraft.ui.resources.speech_writing_down
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.InputKind
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

internal const val AUDIO_STAYS_NOTE = "Speech is recognized on this device; the audio never leaves it."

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
                stringResource(if (kind == InputKind.Audio) Res.string.input_audio else Res.string.input_image),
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
    val note = if (language == null) stringResource(Res.string.speech_detection_note) else speechAccuracyNote(state, language)
    note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
}

/**
 * How much of the audio is written down. Nothing is reported before the model is loaded, or the file opened to be sent;
 * the length of some files is not known.
 */
@Composable
internal fun speechProgressLabel(progress: SpeechProgress?, online: Boolean): String {
    if (progress == null) {
        return stringResource(if (online) Res.string.speech_preparing else Res.string.speech_loading_model)
    }

    val done = timeLabel(progress.done)
    val total = progress.total ?: return stringResource(Res.string.speech_time_done, done)
    return stringResource(Res.string.speech_writing_down, stringResource(Res.string.part_of_whole, done, timeLabel(total)))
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
@Composable
internal fun speechAccuracyNote(state: AppState, language: Language): String? {
    val pack = state.packs.speechPack(state.installedPackIds, language) ?: return null
    val warning =
        when (pack.accuracy[language]) {
            Accuracy.Poor -> stringResource(Res.string.speech_poor_note, language.displayName)
            Accuracy.Experimental -> stringResource(Res.string.speech_experimental_note, language.displayName)
            Accuracy.Good, null -> return null
        }

    val better = state.packs.speech().last()
    if (better == pack || state.isInstalled(better)) {
        return warning
    }

    return "$warning ${stringResource(Res.string.speech_better_model_note, better.displayName)}"
}
