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
import com.glyphdraft.ui.AppIcons
import com.glyphdraft.ui.CORRECTION_LABEL
import com.glyphdraft.ui.HintCard
import com.glyphdraft.ui.ImagePane
import com.glyphdraft.ui.ImageTools
import com.glyphdraft.ui.InputChoice
import com.glyphdraft.ui.LanguageDropdown
import com.glyphdraft.ui.ON_DEVICE_LABEL
import com.glyphdraft.ui.OptionDropdown
import com.glyphdraft.ui.OutlinedAction
import com.glyphdraft.ui.PlayerPane
import com.glyphdraft.ui.PreviewState
import com.glyphdraft.ui.ScrollingColumn
import com.glyphdraft.ui.SoundState
import com.glyphdraft.ui.SpeechLanguageNote
import com.glyphdraft.ui.TargetDropdown
import com.glyphdraft.ui.describeInput
import com.glyphdraft.ui.sentIn
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppLayout
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.state.OnlineStep
import com.glyphdraft.ui.state.Source

internal const val OPEN_IMAGE_HINT = "Drop an image here, or open one."
internal const val OPEN_AUDIO_HINT = "Drop an audio file here, or open one."
internal const val DROP_HINT = "Drop the file to open it."
internal const val TYPE_INSTEAD_HINT = "You can also type or paste text and translate it."
internal const val STAYS_NOTE = "Everything stays on this device."
internal const val ONLINE_ONLY_NOTE = "Only with an online reader"

private val PreviewShape = RoundedCornerShape(8.dp)
private val PreviewIconSize = 40.dp
private val TwoColumnsMinWidth = 400.dp
private val OptionSpacing = 12.dp

private const val DISABLED_ALPHA = 0.6f

/** The file that the next text is taken from, to open it and to look at it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SourcePane(state: AppState, controller: AppController, view: StudioView, modifier: Modifier) {
    val kind = state.session.inputKind
    Pane(modifier) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            InputChoice(state, controller)
            val label = if (kind == InputKind.Audio) OPEN_AUDIO_LABEL else OPEN_IMAGE_LABEL
            OutlinedAction(label, { controller.openFile(kind) }, enabled = !state.busy, icon = AppIcons.Open)
        }
        val hint = if (state.takesAudio) OPEN_AUDIO_HINT else OPEN_IMAGE_HINT
        ChosenFile(state, view.preview, view.sound, hint, Modifier.weight(1f), view.fileIsOver)
        FileLine(state, controller, view.preview)
    }
}

/**
 * What was opened; [emptyHint] stands in its place before that. While a file that can be dropped [fileIsOver] the window,
 * the pane says so. The mouse wheel and the keys work in it on a computer only.
 */
@Composable
internal fun ChosenFile(
    state: AppState,
    preview: PreviewState,
    sound: SoundState,
    emptyHint: String,
    modifier: Modifier,
    fileIsOver: Boolean = false,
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
            modifier = Modifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            if (fileIsOver) {
                Text(DROP_HINT, textAlign = TextAlign.Center)
            } else if (source == null) {
                Text(emptyHint, textAlign = TextAlign.Center)
                SmallText(TYPE_INSTEAD_HINT)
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
        SmallText(describeInput(state))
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

private class OptionField(val label: String, val choice: @Composable () -> Unit)

private fun languageField(state: AppState, controller: AppController) =
    OptionField(if (state.takesAudio) "Language spoken" else "Language of the text") {
        LanguageDropdown(state.language, state, enabled = !state.busy, controller::selectLanguage, input = state.session.inputKind)
    }

private fun targetField(state: AppState, controller: AppController): OptionField? {
    if (state.targets.isEmpty()) {
        return null
    }

    return OptionField("Translate into") {
        TargetDropdown(state.target, source = state.textLanguage ?: state.language, state, enabled = !state.busy, controller::selectTarget)
    }
}

/** Who reads the image, or writes down the audio; null when there is only the device. */
private fun takingField(state: AppState, controller: AppController): OptionField? =
    if (state.takesAudio) {
        val services = state.onlineRecognizers.associate { it.id to it.name }
        serviceField("Write down with", OnlineStep.Speech, services, state, controller::chooseRecognizer)
    } else {
        val services = state.onlineReaders.associate { it.id to it.name }
        serviceField("Read with", OnlineStep.Reading, services, state, controller::chooseReader)
    }

private fun translatingField(state: AppState, controller: AppController): OptionField? {
    val services = state.onlineTranslators.associate { it.id to it.name }
    return serviceField("Translate with", OnlineStep.Translation, services, state, controller::chooseTranslator)
}

/** [services] are the names by their ids. */
private fun serviceField(
    label: String,
    step: OnlineStep,
    services: Map<String, String>,
    state: AppState,
    onChoose: (String?) -> Unit,
): OptionField? {
    if (services.isEmpty()) {
        return null
    }

    return OptionField(label) {
        OptionDropdown(
            selected = state.chosenServiceId(step),
            options = listOf<String?>(null) + services.keys,
            labelOf = { services[it] ?: ON_DEVICE_LABEL },
            enabled = !state.busy,
            onSelected = onChoose,
        )
    }
}

/** Two beside each other where there is room for them. */
@Composable
private fun OptionFields(fields: List<OptionField>) {
    BoxWithConstraints {
        val columns = if (maxWidth >= TwoColumnsMinWidth) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(OptionSpacing)) {
            for (row in fields.chunked(columns)) {
                Row(horizontalArrangement = Arrangement.spacedBy(OptionSpacing)) {
                    for (field in row) {
                        Column(Modifier.weight(1f)) {
                            SmallText(field.label)
                            field.choice()
                        }
                    }
                }
            }
        }
    }
}

/** The setting of the same name; what it costs is said in Settings. The device cannot correct. */
@Composable
private fun CorrectionOption(state: AppState, controller: AppController) {
    val usable = state.readsOnline && !state.busy
    val on = state.settings.correctMistakes
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.toggleable(value = on, enabled = usable, role = Role.Switch, onValueChange = controller::setCorrection),
    ) {
        Switch(checked = on, onCheckedChange = null, enabled = usable)
        Column(Modifier.padding(start = 12.dp)) {
            val ink = MaterialTheme.colorScheme.onSurface
            Text(CORRECTION_LABEL, color = if (state.readsOnline) ink else ink.copy(alpha = DISABLED_ALPHA))
            if (!state.readsOnline) {
                SmallText(ONLINE_ONLY_NOTE)
            }
        }
    }
}

/** What leaves the device with the options chosen now, as in "the image to ..."; null when nothing does. */
internal fun leavingData(state: AppState): String? {
    val taking = if (state.takesAudio) OnlineStep.Speech else OnlineStep.Reading
    val steps = listOfNotNull(taking, OnlineStep.Translation.takeIf { state.target != null })
    val sent =
        steps.mapNotNull { step ->
            val service = state.onlineServices.firstOrNull { it.id == state.chosenServiceId(step) }
            service?.let { "${sentIn(step)} to ${it.name}" }
        }
    return sent.joinToString().ifEmpty { null }
}

internal fun leavingNote(leavingData: String): String = "Leaves this device: $leavingData."

@Composable
private fun PlaceNote(state: AppState) {
    val leaving = leavingData(state)
    if (leaving == null) {
        SmallText(STAYS_NOTE)
    } else {
        HintCard(leavingNote(leaving))
    }
}
