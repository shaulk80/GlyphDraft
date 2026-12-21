package com.glyphdraft.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.AudioInput
import kotlin.time.Duration

internal const val PLAY_LABEL = "Play"
internal const val PAUSE_LABEL = "Pause"
internal const val PLAY_ITEM = "Play or pause the audio"
internal const val BACK_LABEL = "Back 10 seconds"
internal const val FORWARD_LABEL = "Forward 10 seconds"
internal const val POSITION_LABEL = "Position in the audio"

private val PlayButtonSize = 56.dp
private val PlayIconSize = 26.dp
private val SliderMaxWidth = 420.dp

/** Plays [audio], to check the text against it. A file that cannot be played says why in its place. */
@Composable
internal fun PlayerPane(audio: AudioInput, sound: SoundState, modifier: Modifier = Modifier) {
    val refusal = sound.refusalOf(audio)
    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (refusal != null) {
            Text(refusal, textAlign = TextAlign.Center)
        } else if (!sound.canPlay(audio)) {
            CircularProgressIndicator()
        } else {
            PlayButtons(sound)
            PositionRow(sound)
            sound.problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
        }
    }
}

@Composable
private fun PlayButtons(sound: SoundState) {
    val colors = MaterialTheme.colorScheme
    val label = if (sound.isPlaying) PAUSE_LABEL else PLAY_LABEL
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tip(BACK_LABEL) { TextAction("−10 s", { sound.moveBy(-SoundStep) }, description = BACK_LABEL) }
        Tip(label) {
            OutlinedIconButton(
                onClick = sound::playOrPause,
                modifier = Modifier.size(PlayButtonSize),
                shape = CircleShape,
                colors = IconButtonDefaults.outlinedIconButtonColors(colors.secondaryContainer, colors.onSecondaryContainer),
                border = BorderStroke(1.dp, colors.outline),
            ) {
                val icon = if (sound.isPlaying) AppIcons.Pause else AppIcons.Play
                Icon(icon, contentDescription = label, modifier = Modifier.size(PlayIconSize))
            }
        }
        Tip(FORWARD_LABEL) { TextAction("+10 s", { sound.moveBy(SoundStep) }, description = FORWARD_LABEL) }
    }
}

/** The place in the file, to see and to change. While the slider is dragged the sound stays where it is. */
@Composable
private fun PositionRow(sound: SoundState) {
    var dragged by remember(sound) { mutableStateOf<Float?>(null) }
    val length = sound.duration
    val shown = dragged?.let { (length ?: Duration.ZERO) * it.toDouble() } ?: sound.position
    val part = if (length == null || length == Duration.ZERO) 0f else (shown / length).toFloat()
    Row(
        modifier = Modifier.widthIn(max = SliderMaxWidth),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(timeLabel(shown), style = MaterialTheme.typography.bodyMedium)
        Slider(
            value = part,
            onValueChange = { dragged = it },
            modifier =
                Modifier.weight(1f).semantics {
                    contentDescription = POSITION_LABEL
                    stateDescription = timeLabel(shown)
                },
            enabled = length != null,
            onValueChangeFinished = {
                dragged?.let { sound.seekTo((length ?: Duration.ZERO) * it.toDouble()) }
                dragged = null
            },
        )
        length?.let { Text(timeLabel(it), style = MaterialTheme.typography.bodyMedium) }
    }
}
