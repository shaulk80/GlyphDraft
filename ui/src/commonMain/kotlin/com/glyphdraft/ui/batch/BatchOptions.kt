package com.glyphdraft.ui.batch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.ui.AppIcons
import com.glyphdraft.ui.HintCard
import com.glyphdraft.ui.LanguageDropdown
import com.glyphdraft.ui.OutlinedAction
import com.glyphdraft.ui.RadioOption
import com.glyphdraft.ui.ScrollingColumn
import com.glyphdraft.ui.TargetDropdown
import com.glyphdraft.ui.byFirstLetter
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.all_stays_note
import com.glyphdraft.ui.resources.batch_choose_folder
import com.glyphdraft.ui.resources.batch_correction_note
import com.glyphdraft.ui.resources.batch_fixed_note
import com.glyphdraft.ui.resources.batch_folder
import com.glyphdraft.ui.resources.batch_joined
import com.glyphdraft.ui.resources.batch_joined_name
import com.glyphdraft.ui.resources.batch_joined_note
import com.glyphdraft.ui.resources.batch_language
import com.glyphdraft.ui.resources.batch_languages_title
import com.glyphdraft.ui.resources.batch_no_folder
import com.glyphdraft.ui.resources.batch_options_title
import com.glyphdraft.ui.resources.batch_read_with
import com.glyphdraft.ui.resources.batch_results_title
import com.glyphdraft.ui.resources.batch_separate
import com.glyphdraft.ui.resources.batch_ways_title
import com.glyphdraft.ui.resources.batch_write_down_with
import com.glyphdraft.ui.resources.leaves_device_note
import com.glyphdraft.ui.resources.translate_into
import com.glyphdraft.ui.resources.translate_with
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.studio.CorrectionOption
import com.glyphdraft.ui.studio.OptionField
import com.glyphdraft.ui.studio.OptionFields
import com.glyphdraft.ui.studio.PaneShape
import com.glyphdraft.ui.studio.SmallText
import com.glyphdraft.ui.studio.StudioView
import com.glyphdraft.ui.studio.serviceField
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What holds for all files. The languages and the services are the same as in the studio. */
@Composable
internal fun BatchOptions(shown: ShownBatch, controller: AppController, batch: BatchController, view: StudioView, modifier: Modifier) {
    Surface(shape = PaneShape, modifier = modifier) {
        ScrollingColumn {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(Res.string.batch_options_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() },
                )
                GroupTitle(Res.string.batch_languages_title)
                OptionFields(languageFields(shown, controller))
                GroupTitle(Res.string.batch_ways_title)
                Ways(shown, controller)
                GroupTitle(Res.string.batch_results_title)
                FolderChoice(shown, batch)
                ResultChoice(shown, batch, view)
            }
        }
    }
}

@Composable
private fun GroupTitle(title: StringResource) {
    Text(stringResource(title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
}

/** True when the list has files of [kind], or none at all: then the options for both kinds show. */
private fun ShownBatch.mayHave(kind: InputKind): Boolean = list.entries.isEmpty() || list.entries.any { it.file.kind == kind }

private fun languageFields(shown: ShownBatch, controller: AppController): List<OptionField> {
    val app = shown.app
    val kind = if (shown.mayHave(InputKind.Image)) InputKind.Image else InputKind.Audio
    val language =
        OptionField(Res.string.batch_language) {
            LanguageDropdown(app.language, app, shown.canChange, controller::selectLanguage, input = kind)
        }
    val target =
        OptionField(Res.string.translate_into) {
            val chosen = shown.view.targetOf(shown.list, app)
            TargetDropdown(chosen, app.language, app, shown.canChange && !shown.view.isFixed(shown.list), controller::selectTarget)
        }
    return listOfNotNull(language, target.takeIf { app.targets.isNotEmpty() })
}

@Composable
private fun Ways(shown: ShownBatch, controller: AppController) {
    val app = shown.app
    val images = shown.mayHave(InputKind.Image)
    val target = shown.view.targetOf(shown.list, app)
    OptionFields(
        listOfNotNull(
            serviceField(Res.string.batch_read_with, OnlineStep.Reading, app, controller, shown.canChange).takeIf { images },
            serviceField(Res.string.batch_write_down_with, OnlineStep.Speech, app, controller, shown.canChange)
                .takeIf { shown.mayHave(InputKind.Audio) },
            serviceField(Res.string.translate_with, OnlineStep.Translation, app, controller, shown.canChange).takeIf { target != null },
        ),
    )
    if (images && app.readsOnline) {
        CorrectionOption(app, controller, shown.canChange, note = stringResource(Res.string.batch_correction_note))
    }

    val unfinished = shown.list.entries.filter { it.state == FileState.Waiting || it.state == FileState.Running }
    val leaving = leavingData(planOf(unfinished, app, target))
    if (leaving == null) {
        SmallText(stringResource(Res.string.all_stays_note))
    } else {
        HintCard(stringResource(Res.string.leaves_device_note, leaving))
    }
}

@Composable
private fun FolderChoice(shown: ShownBatch, batch: BatchController) {
    Column {
        SmallText(stringResource(Res.string.batch_folder))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val folder = shown.view.folder
            Text(
                folder ?: stringResource(Res.string.batch_no_folder),
                style = MaterialTheme.typography.bodyMedium.let { if (folder == null) it else it.byFirstLetter },
                modifier = Modifier.weight(1f),
            )
            OutlinedAction(
                stringResource(Res.string.batch_choose_folder),
                batch::chooseFolder,
                enabled = shown.canChange,
                icon = AppIcons.Folder,
            )
        }
    }
}

@Composable
private fun ResultChoice(shown: ShownBatch, batch: BatchController, view: StudioView) {
    val fixed = shown.view.isFixed(shown.list)
    val enabled = shown.canChange && !fixed
    val joined = shown.view.joined
    RadioOption(
        stringResource(Res.string.batch_separate),
        selected = !joined,
        onSelect = { batch.setJoined(false) },
        note = exampleOf(shown.list, shown.view, shown.app, joined = false),
        enabled = enabled,
    )
    RadioOption(
        stringResource(Res.string.batch_joined),
        selected = joined,
        onSelect = { batch.setJoined(true) },
        note = stringResource(Res.string.batch_joined_note),
        enabled = enabled,
    )
    if (joined) {
        JoinedName(shown.view.joinedName, enabled, batch::setJoinedName, view)
        SmallText(exampleOf(shown.list, shown.view, shown.app, joined = true))
    }
    if (fixed) {
        SmallText(stringResource(Res.string.batch_fixed_note))
    }
}

/** While it has the focus, the keys of the list belong to it ([StudioView.typesName]). */
@Composable
private fun JoinedName(name: String, enabled: Boolean, onChange: (String) -> Unit, view: StudioView) {
    DisposableEffect(view) {
        onDispose { view.typesName = false }
    }
    OutlinedTextField(
        value = name,
        onValueChange = onChange,
        enabled = enabled,
        singleLine = true,
        label = { Text(stringResource(Res.string.batch_joined_name)) },
        modifier = Modifier.fillMaxWidth().onFocusChanged { view.typesName = it.isFocused },
    )
}
