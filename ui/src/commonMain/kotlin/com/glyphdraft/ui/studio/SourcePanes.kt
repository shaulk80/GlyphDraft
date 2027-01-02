package com.glyphdraft.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.ui.AppIcons
import com.glyphdraft.ui.HintCard
import com.glyphdraft.ui.ImagePane
import com.glyphdraft.ui.ImageTools
import com.glyphdraft.ui.InputChoice
import com.glyphdraft.ui.LanguageDropdown
import com.glyphdraft.ui.OptionDropdown
import com.glyphdraft.ui.OutlinedAction
import com.glyphdraft.ui.PlayerPane
import com.glyphdraft.ui.PreviewState
import com.glyphdraft.ui.ScrollingColumn
import com.glyphdraft.ui.SoundState
import com.glyphdraft.ui.SpeechLanguageNote
import com.glyphdraft.ui.TargetDropdown
import com.glyphdraft.ui.TextAction
import com.glyphdraft.ui.describe
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.all_stays_note
import com.glyphdraft.ui.resources.audio_goes_to
import com.glyphdraft.ui.resources.batch_link
import com.glyphdraft.ui.resources.correction_online_only
import com.glyphdraft.ui.resources.correction_title
import com.glyphdraft.ui.resources.drop_hint
import com.glyphdraft.ui.resources.image_goes_to
import com.glyphdraft.ui.resources.language_of_text
import com.glyphdraft.ui.resources.language_spoken
import com.glyphdraft.ui.resources.leaves_device_note
import com.glyphdraft.ui.resources.on_this_device
import com.glyphdraft.ui.resources.open_audio
import com.glyphdraft.ui.resources.open_audio_hint
import com.glyphdraft.ui.resources.open_image
import com.glyphdraft.ui.resources.open_image_hint
import com.glyphdraft.ui.resources.read_with
import com.glyphdraft.ui.resources.record_hint
import com.glyphdraft.ui.resources.record_language_hint
import com.glyphdraft.ui.resources.recording_leaves_note
import com.glyphdraft.ui.resources.text_goes_to
import com.glyphdraft.ui.resources.translate_into
import com.glyphdraft.ui.resources.translate_with
import com.glyphdraft.ui.resources.type_instead_hint
import com.glyphdraft.ui.resources.write_down_with
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppLayout
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.state.RecordingController
import com.glyphdraft.ui.state.Source
import com.glyphdraft.ui.state.chosenRecording
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val PreviewShape = RoundedCornerShape(8.dp)
private val PreviewIconSize = 40.dp
private val TwoColumnsMinWidth = 400.dp
private val OptionSpacing = 12.dp

private const val DISABLED_ALPHA = 0.6f

/** The file that the next text is taken from, to open it and to look at it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SourcePane(state: AppState, controller: AppController, view: StudioView, modifier: Modifier) {
    val kind = state.session.inputKind
    val recorder = controller.recording.takeIf { state.takesAudio }
    Pane(modifier) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            InputChoice(state, controller)
            val label = if (kind == InputKind.Audio) Res.string.open_audio else Res.string.open_image
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedAction(stringResource(label), { controller.openFile(kind) }, enabled = !state.busy, icon = AppIcons.Open)
                recorder?.let { RecordButton(state, it) }
            }
        }
        val running = state.recording
        if (recorder != null && running != null) {
            RecorderPane(running, recorder, Modifier.weight(1f))
            return@Pane
        }

        ChosenFile(state, view.preview, view.sound, emptyHint(state), Modifier.weight(1f), view.fileIsOver, recorder) {
            controller.batch?.let { TextAction(stringResource(Res.string.batch_link), it::open, enabled = !state.busy) }
        }
        val kept = state.chosenRecording.takeIf { state.takesAudio }
        if (recorder != null && kept != null) {
            RecordingLine(kept, state, recorder)
        } else {
            FileLine(state, controller, view.preview)
        }
    }
}

@Composable
private fun emptyHint(state: AppState): String =
    stringResource(
        when {
            !state.takesAudio -> Res.string.open_image_hint
            state.offersRecording -> Res.string.record_hint
            else -> Res.string.open_audio_hint
        },
    )

/**
 * What was opened; [emptyHint] stands in its place before that, with the [otherWay] to work on files and, with a
 * [recorder], the way to record. While a file that can be dropped [fileIsOver] the window, the pane says so. The mouse
 * wheel and the keys work in it on a computer only.
 */
@Composable
internal fun ChosenFile(
    state: AppState,
    preview: PreviewState,
    sound: SoundState,
    emptyHint: String,
    modifier: Modifier,
    fileIsOver: Boolean = false,
    recorder: RecordingController? = null,
    otherWay: @Composable () -> Unit = {},
) {
    val source = state.session.source
    val onComputer = state.layout == AppLayout.Pc
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceVariant,
        contentColor = colors.onSurface,
        shape = PreviewShape,
        border = if (fileIsOver) BorderStroke(2.dp, colors.primary) else null,
        modifier = modifier.fillMaxWidth(),
    ) {
        if (source is Source.Image && preview.canShow && !fileIsOver) {
            ImagePane(source.input, preview, Modifier.fillMaxSize(), wheelZooms = onComputer)
            return@Surface
        }

        if (source is Source.Audio && sound.canShow && !fileIsOver) {
            val keys = if (onComputer && sound.canPlay(source.input)) Modifier.playedWithKeys(sound, PreviewShape) else Modifier
            // A low pane scrolls instead of cutting the slider off.
            Box(keys.fillMaxSize(), contentAlignment = Alignment.Center) {
                PlayerPane(source.input, sound, Modifier.verticalScroll(rememberScrollState()))
            }
            return@Surface
        }

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            if (fileIsOver) {
                Text(stringResource(Res.string.drop_hint), textAlign = TextAlign.Center)
            } else if (source == null) {
                recorder?.let { RoundRecordButton(state, it) }
                Text(emptyHint, textAlign = TextAlign.Center)
                // A wrong language spoils the whole text, and there is no second chance to speak.
                val note = if (recorder != null && state.language == null) Res.string.record_language_hint else Res.string.type_instead_hint
                SmallText(stringResource(note), textAlign = TextAlign.Center)
                otherWay()
            } else {
                val icon = if (state.takesAudio) AppIcons.Audio else AppIcons.Image
                Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(PreviewIconSize))
            }
        }
    }
}

/** The name of the opened file, and the tools for a picture. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FileLine(state: AppState, controller: AppController, preview: PreviewState) {
    val source = state.session.source ?: return
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        SmallText(describe(source))
        if (source is Source.Image) {
            ImageTools(source.input, preview, state.canTurnImage, controller::turnImage)
        }
    }
}

@Composable
internal fun OptionsPane(state: AppState, controller: AppController, modifier: Modifier) {
    Surface(shape = PaneShape, modifier = modifier) {
        ScrollingColumn { Options(state, controller) }
    }
}

/** The short options of the next step. A service chosen here is the one in Settings. */
@Composable
internal fun Options(state: AppState, controller: AppController) {
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(OptionSpacing)) {
        OptionFields(listOfNotNull(languageField(state, controller), targetField(state, controller)))
        SpeechLanguageNote(state)
        OptionFields(listOfNotNull(takingField(state, controller), translatingField(state, controller)))
        if (!state.takesAudio && state.onlineReaders.isNotEmpty()) {
            CorrectionOption(state, controller)
        }
        PlaceNote(state)
    }
}

/** A choice under its [label]. */
internal class OptionField(val label: StringResource, val choice: @Composable () -> Unit)

private fun languageField(state: AppState, controller: AppController) =
    OptionField(if (state.takesAudio) Res.string.language_spoken else Res.string.language_of_text) {
        LanguageDropdown(state.language, state, enabled = !state.busy || state.recording != null, controller::selectLanguage, input = state.session.inputKind)
    }

private fun targetField(state: AppState, controller: AppController): OptionField? {
    if (state.targets.isEmpty()) {
        return null
    }

    return OptionField(Res.string.translate_into) {
        TargetDropdown(state.target, source = state.textLanguage ?: state.language, state, enabled = !state.busy, controller::selectTarget)
    }
}

/** Who reads the image, or writes down the audio; null when there is only the device. */
private fun takingField(state: AppState, controller: AppController): OptionField? =
    if (state.takesAudio) {
        serviceField(Res.string.write_down_with, OnlineStep.Speech, state, controller)
    } else {
        serviceField(Res.string.read_with, OnlineStep.Reading, state, controller)
    }

private fun translatingField(state: AppState, controller: AppController): OptionField? =
    serviceField(Res.string.translate_with, OnlineStep.Translation, state, controller)

/** The names of the services that offer [step], by their ids. */
private fun AppState.servicesFor(step: OnlineStep): Map<String, String> =
    when (step) {
        OnlineStep.Reading -> onlineReaders.associate { it.id to it.name }
        OnlineStep.Speech -> onlineRecognizers.associate { it.id to it.name }
        OnlineStep.Translation -> onlineTranslators.associate { it.id to it.name }
    }

private fun AppController.chooseService(step: OnlineStep, id: String?) =
    when (step) {
        OnlineStep.Reading -> chooseReader(id)
        OnlineStep.Speech -> chooseRecognizer(id)
        OnlineStep.Translation -> chooseTranslator(id)
    }

/** Who does [step], here or online; null when there is only the device. */
internal fun serviceField(
    label: StringResource,
    step: OnlineStep,
    state: AppState,
    controller: AppController,
    enabled: Boolean = !state.busy,
): OptionField? {
    val services = state.servicesFor(step)
    if (services.isEmpty()) {
        return null
    }

    return OptionField(label) {
        OptionDropdown(
            selected = state.chosenServiceId(step),
            options = listOf<String?>(null) + services.keys,
            labelOf = { services[it] ?: stringResource(Res.string.on_this_device) },
            enabled = enabled,
            onSelected = { controller.chooseService(step, it) },
        )
    }
}

/** Two beside each other where there is room for them. */
@Composable
internal fun OptionFields(fields: List<OptionField>) {
    BoxWithConstraints {
        val columns = if (maxWidth >= TwoColumnsMinWidth) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(OptionSpacing)) {
            for (row in fields.chunked(columns)) {
                Row(horizontalArrangement = Arrangement.spacedBy(OptionSpacing)) {
                    for (field in row) {
                        Column(Modifier.weight(1f)) {
                            SmallText(stringResource(field.label))
                            field.choice()
                        }
                    }
                }
            }
        }
    }
}

/** The setting of the same name; what it costs is said in Settings. The device cannot correct. A [note] says more about it. */
@Composable
internal fun CorrectionOption(state: AppState, controller: AppController, enabled: Boolean = !state.busy, note: String? = null) {
    val usable = state.readsOnline && enabled
    val on = state.settings.correctMistakes
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.toggleable(value = on, enabled = usable, role = Role.Switch, onValueChange = controller::setCorrection),
    ) {
        Switch(checked = on, onCheckedChange = null, enabled = usable)
        Column(Modifier.padding(start = 12.dp)) {
            val ink = MaterialTheme.colorScheme.onSurface
            Text(
                stringResource(Res.string.correction_title),
                color = if (state.readsOnline) ink else ink.copy(alpha = DISABLED_ALPHA),
            )
            if (!state.readsOnline) {
                SmallText(stringResource(Res.string.correction_online_only))
            } else if (note != null) {
                SmallText(note)
            }
        }
    }
}

/** What leaves the device with the options chosen now, as in "the image to ..."; null when nothing does. */
@Composable
internal fun leavingData(state: AppState): String? {
    val taking = if (state.takesAudio) OnlineStep.Speech else OnlineStep.Reading
    val translates = state.recording?.plan?.translate ?: (state.target != null)
    val steps = listOfNotNull(taking, OnlineStep.Translation.takeIf { translates })
    val sent =
        steps.mapNotNull { step ->
            val service = state.onlineServices.firstOrNull { it.id == state.chosenServiceId(step) }
            service?.let { stringResource(goesTo(step), it.name) }
        }
    return sent.joinToString().ifEmpty { null }
}

private fun goesTo(step: OnlineStep): StringResource =
    when (step) {
        OnlineStep.Reading -> Res.string.image_goes_to
        OnlineStep.Speech -> Res.string.audio_goes_to
        OnlineStep.Translation -> Res.string.text_goes_to
    }

@Composable
private fun PlaceNote(state: AppState) {
    val leaving = leavingData(state)
    if (leaving == null) {
        SmallText(stringResource(Res.string.all_stays_note))
    } else {
        val note = if (state.recording == null) Res.string.leaves_device_note else Res.string.recording_leaves_note
        HintCard(stringResource(note, leaving))
    }
}
