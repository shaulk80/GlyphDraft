package com.glyphdraft.ui.batch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.AppIcons
import com.glyphdraft.ui.ChoiceChip
import com.glyphdraft.ui.HintCard
import com.glyphdraft.ui.HintLine
import com.glyphdraft.ui.MainButton
import com.glyphdraft.ui.OutlinedAction
import com.glyphdraft.ui.TextAction
import com.glyphdraft.ui.Tip
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.back
import com.glyphdraft.ui.resources.batch_all
import com.glyphdraft.ui.resources.batch_continue
import com.glyphdraft.ui.resources.batch_download
import com.glyphdraft.ui.resources.batch_models_missing
import com.glyphdraft.ui.resources.batch_open_folder
import com.glyphdraft.ui.resources.batch_paused
import com.glyphdraft.ui.resources.batch_reset
import com.glyphdraft.ui.resources.batch_reset_note
import com.glyphdraft.ui.resources.batch_retry_all
import com.glyphdraft.ui.resources.batch_start
import com.glyphdraft.ui.resources.batch_start_none
import com.glyphdraft.ui.resources.batch_title
import com.glyphdraft.ui.resources.cancel
import com.glyphdraft.ui.resources.settings_title
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.studio.KeyTip
import com.glyphdraft.ui.studio.SmallText
import com.glyphdraft.ui.studio.StudioView
import kotlinx.coroutines.Dispatchers
import org.jetbrains.compose.resources.stringResource

private val Gap = 10.dp
private const val OPTIONS_SHARE = 0.32f

/** The state of the [batch] on the screen, at one moment. */
internal class ShownBatch(val list: BatchState, val view: BatchView, val app: AppState) {
    val canChange: Boolean get() = view.canChange(list) && !app.busy
    val canMove: Boolean get() = view.canMove(list) && !app.busy
    val canStart: Boolean get() = canChange && list.waiting.isNotEmpty()
    val retried: List<BatchEntry> get() = list.entries.filter { it.canRetry(app) }
}

@Composable
internal fun rememberShown(batch: BatchController, app: AppState): ShownBatch {
    // Unconfined, as in App: a typed letter is in the state before its field is drawn again.
    val list by batch.state.collectAsState(Dispatchers.Unconfined)
    val view by batch.view.collectAsState(Dispatchers.Unconfined)
    return ShownBatch(list, view, app)
}

/** Many files in one run: what holds for all of them, and the list with what became of each. */
@Composable
internal fun BatchScreen(shown: ShownBatch, controller: AppController, batch: BatchController, view: StudioView, modifier: Modifier) {
    Column(modifier) {
        RunBar(shown, controller, batch)
        Row(
            modifier = Modifier.weight(1f).padding(start = Gap, end = Gap, bottom = Gap),
            horizontalArrangement = Arrangement.spacedBy(Gap),
        ) {
            BatchOptions(shown, controller, batch, view, Modifier.weight(OPTIONS_SHARE).fillMaxHeight())
            FilesPane(shown, batch, view.fileIsOver, Modifier.weight(1 - OPTIONS_SHARE).fillMaxHeight()) { BatchNotes(shown, batch) }
        }
    }
}

/** The way back, and the buttons of the run. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RunBar(shown: ShownBatch, controller: AppController, batch: BatchController) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            KeyTip(BatchKeys) { OutlinedAction(stringResource(Res.string.back), batch::close, icon = AppIcons.Back) }
            Text(
                stringResource(Res.string.batch_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            if (shown.list.isIdle) {
                StartButtons(shown, batch)
            } else {
                OutlinedAction(
                    stringResource(Res.string.cancel),
                    batch::cancel,
                    enabled = shown.list.activity == BatchActivity.Running,
                    icon = AppIcons.Stop,
                )
                runLabel(shown.list)?.let { SmallText(it) }
            }
        }
        TextAction(stringResource(Res.string.settings_title), { controller.openSettings() }, enabled = shown.canChange, icon = AppIcons.Gear)
    }
}

@Composable
private fun StartButtons(shown: ShownBatch, batch: BatchController) {
    val waiting = shown.list.waiting.size
    val label =
        when {
            waiting == 0 -> stringResource(Res.string.batch_start_none)
            shown.list.isBegun || shown.list.end != null -> counted(Res.plurals.batch_continue, waiting)
            else -> counted(Res.plurals.batch_start, waiting)
        }
    KeyTip(StartKeys) { MainButton(label, batch::start, enabled = shown.canStart, icons = listOf(AppIcons.Play)) }
    val retried = shown.retried.size
    if (waiting == 0 && retried > 0) {
        OutlinedAction(counted(Res.plurals.batch_retry_all, retried), batch::retryAll, enabled = shown.canChange, icon = AppIcons.Again)
    }
}

/** What the last run left to say, and the filter by state. */
@Composable
private fun BatchNotes(shown: ShownBatch, batch: BatchController) {
    val list = shown.list
    val pause = list.end as? RunEnd.Paused
    if (pause != null) {
        HintCard(stringResource(Res.string.batch_paused, textOf(pause.reason)))
    }
    if (list.isIdle && list.isBegun) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Text(summaryOf(list, shown.view)) }
            Tip(stringResource(Res.string.batch_reset_note)) {
                TextAction(stringResource(Res.string.batch_reset), batch::reset, enabled = shown.canChange)
            }
            OutlinedAction(stringResource(Res.string.batch_open_folder), batch::openFolder, icon = AppIcons.Folder)
        }
        ModelOffer(shown, batch)
    }
    if (list.isBegun) {
        Filters(shown, batch)
    }
}

@Composable
private fun ModelOffer(shown: ShownBatch, batch: BatchController) {
    val packs = shown.list.packsStillMissing(shown.app)
    if (packs.isEmpty()) {
        return
    }

    val count = shown.list.inState(FileState.Untranslated).count { entry -> entry.missing.any { it in packs } }
    HintLine(counted(Res.plurals.batch_models_missing, count)) {
        OutlinedAction(stringResource(Res.string.batch_download), batch::translateRest, enabled = shown.canChange, icon = AppIcons.Save)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Filters(shown: ShownBatch, batch: BatchController) {
    val present = FILTERS.filter { shown.list.inState(it).isNotEmpty() }
    if (present.isEmpty()) {
        return
    }

    val chosen = shown.view.filterOf(shown.list)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (state in listOf<FileState?>(null) + present) {
            val label = stringResource(if (state == null) Res.string.batch_all else labelOf(state))
            val count = if (state == null) shown.list.entries.size else shown.list.inState(state).size
            ChoiceChip("$label $count", selected = chosen == state, enabled = true, onClick = { batch.edits.show(state) })
        }
    }
}
