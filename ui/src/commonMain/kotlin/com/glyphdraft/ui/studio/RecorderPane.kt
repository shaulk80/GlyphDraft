package com.glyphdraft.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.AppIcons
import com.glyphdraft.ui.LeftToRight
import com.glyphdraft.ui.OutlinedAction
import com.glyphdraft.ui.RoundAction
import com.glyphdraft.ui.TextAction
import com.glyphdraft.ui.describe
import com.glyphdraft.ui.isolated
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.record
import com.glyphdraft.ui.resources.record_speech
import com.glyphdraft.ui.resources.recording_loudness
import com.glyphdraft.ui.resources.recording_microphone
import com.glyphdraft.ui.resources.recording_not_saved
import com.glyphdraft.ui.resources.recording_saved
import com.glyphdraft.ui.resources.recording_time
import com.glyphdraft.ui.resources.save_recording
import com.glyphdraft.ui.resources.stop
import com.glyphdraft.ui.resources.stop_recording
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.KeptRecording
import com.glyphdraft.ui.state.RecordingController
import com.glyphdraft.ui.state.Source
import com.glyphdraft.ui.state.StudioRecording
import com.glyphdraft.ui.state.canRecord
import com.glyphdraft.ui.state.canSaveRecording
import com.glyphdraft.ui.timeLabel
import org.jetbrains.compose.resources.stringResource

private val MeterWidth = 320.dp
private val MeterHeight = 8.dp
private val LightSize = 14.dp

/** "Record speech (Ctrl+R)". */
@Composable
private fun withKeys(text: String): String = "$text (${RecordKeys.label})"

@Composable
internal fun RecordButton(state: AppState, controller: RecordingController) {
    KeyTip(RecordKeys) {
        OutlinedAction(stringResource(Res.string.record), controller::record, enabled = state.canRecord, icon = AppIcons.Microphone)
    }
}

/** The same in the empty pane, where it is the first thing to see. */
@Composable
internal fun RoundRecordButton(state: AppState, controller: RecordingController) {
    val label = stringResource(Res.string.record_speech)
    RoundAction(label, AppIcons.Microphone, controller::record, MaterialTheme.colorScheme.error, state.canRecord, tip = withKeys(label))
}

/** Stands where "Cancel" is while anything else runs. */
@Composable
internal fun StopRecording(recording: StudioRecording, controller: RecordingController, modifier: Modifier = Modifier) {
    val sound by recording.sound.collectAsState()
    KeyTip(RecordKeys) {
        OutlinedAction(stringResource(Res.string.stop), controller::stop, modifier, icon = AppIcons.EndRecording)
    }
    SmallText(stringResource(Res.string.recording_time, timeLabel(sound.duration)))
}

/** The recording that runs: how long it is, and whether the microphone hears something. */
@Composable
internal fun RecorderPane(recording: StudioRecording, controller: RecordingController, modifier: Modifier) {
    val sound by recording.sound.collectAsState()
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surfaceVariant, contentColor = colors.onSurface, shape = PreviewShape, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        ) {
            LeftToRight {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val label = stringResource(Res.string.stop_recording)
                    RoundAction(label, AppIcons.EndRecording, controller::stop, colors.error, tip = withKeys(label))
                    Box(Modifier.size(LightSize).background(colors.error, CircleShape))
                    Text(timeLabel(sound.duration), style = MaterialTheme.typography.headlineMedium)
                }
                LoudnessMeter(sound.loudness)
            }
            sound.microphone?.let { SmallText(stringResource(Res.string.recording_microphone, isolated(it)), textAlign = TextAlign.Center) }
        }
    }
}

@Composable
private fun LoudnessMeter(loudness: Float) {
    val description = stringResource(Res.string.recording_loudness)
    LinearProgressIndicator(
        progress = { loudness },
        modifier =
            Modifier
                .widthIn(max = MeterWidth)
                .fillMaxWidth()
                .height(MeterHeight)
                .semantics { contentDescription = description },
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

/** The name of the recording that is the chosen audio, and the way to keep it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecordingLine(kept: KeptRecording, state: AppState, controller: RecordingController) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallText(describe(Source.Audio(kept.recording.audio)), Modifier.weight(1f, fill = false))
            Tag(stringResource(if (kept.isSaved) Res.string.recording_saved else Res.string.recording_not_saved))
        }
        TextAction(stringResource(Res.string.save_recording), controller::save, enabled = state.canSaveRecording, icon = AppIcons.Save)
    }
}
