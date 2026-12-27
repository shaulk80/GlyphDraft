package com.glyphdraft.ui.batch

import androidx.compose.ui.input.key.Key
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.batch_add
import com.glyphdraft.ui.resources.batch_all_again
import com.glyphdraft.ui.resources.batch_back_to_main
import com.glyphdraft.ui.resources.batch_menu_empty_list
import com.glyphdraft.ui.resources.batch_menu_folder
import com.glyphdraft.ui.resources.batch_menu_open_folder
import com.glyphdraft.ui.resources.batch_menu_retry
import com.glyphdraft.ui.resources.batch_menu_start
import com.glyphdraft.ui.resources.batch_move_down
import com.glyphdraft.ui.resources.batch_move_up
import com.glyphdraft.ui.resources.batch_select_all
import com.glyphdraft.ui.resources.batch_sort
import com.glyphdraft.ui.resources.batch_take_off
import com.glyphdraft.ui.resources.cancel
import com.glyphdraft.ui.resources.menu_action
import com.glyphdraft.ui.resources.menu_edit
import com.glyphdraft.ui.resources.menu_file
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.studio.CancelKeys
import com.glyphdraft.ui.studio.KeyOwner
import com.glyphdraft.ui.studio.Menu
import com.glyphdraft.ui.studio.MenuItem
import com.glyphdraft.ui.studio.Shortcut
import com.glyphdraft.ui.studio.StudioView
import com.glyphdraft.ui.studio.aboutMenu
import com.glyphdraft.ui.studio.exitItem
import com.glyphdraft.ui.studio.settingsItem

/** Opens the batch from the studio, and leads back. */
internal val BatchKeys = Shortcut(Key.B, "B", ctrl = true)
internal val StartKeys = Shortcut(Key.F5, "F5")
private val AddKeys = Shortcut(Key.O, "O", ctrl = true)
private val SelectAllKeys = Shortcut(Key.A, "A", ctrl = true, owner = KeyOwner.OutsideFields)
private val MoveUpKeys = Shortcut(Key.DirectionUp, "↑", alt = true)
private val MoveDownKeys = Shortcut(Key.DirectionDown, "↓", alt = true)
private val RemoveKeys = Shortcut(Key.Delete, "Del", owner = KeyOwner.OutsideFields)

/** The menus while the batch screen shows. */
internal fun batchMenus(shown: ShownBatch, controller: AppController, batch: BatchController, view: StudioView, onExit: () -> Unit): List<Menu> =
    listOf(
        fileMenu(shown, controller, batch, onExit),
        editMenu(shown, batch.edits),
        actionMenu(shown, batch),
        aboutMenu(shown.app, controller, view),
    )

private fun fileMenu(shown: ShownBatch, controller: AppController, batch: BatchController, onExit: () -> Unit): Menu =
    Menu(
        Res.string.menu_file,
        listOf(
            listOf(
                MenuItem(Res.string.batch_add, shown.canChange, AddKeys, onClick = batch::chooseFiles),
                MenuItem(Res.string.batch_menu_folder, shown.canChange, onClick = batch::chooseFolder),
                MenuItem(Res.string.batch_menu_open_folder, shown.view.folder != null, onClick = batch::openFolder),
            ),
            listOf(MenuItem(Res.string.batch_back_to_main, enabled = true, BatchKeys, onClick = batch::close)),
            listOf(settingsItem(shown.canChange, controller)),
            listOf(exitItem(onExit)),
        ),
    )

private fun editMenu(shown: ShownBatch, edits: BatchEdits): Menu {
    val hasSelection = shown.view.selection.size > 0
    val count = shown.list.entries.size
    return Menu(
        Res.string.menu_edit,
        listOf(
            listOf(
                MenuItem(Res.string.batch_select_all, shown.canChange && count > 0, SelectAllKeys, onClick = edits::selectAll),
                MenuItem(Res.string.batch_move_up, shown.canMove && hasSelection, MoveUpKeys) { edits.moveSelected(up = true) },
                MenuItem(Res.string.batch_move_down, shown.canMove && hasSelection, MoveDownKeys) { edits.moveSelected(up = false) },
                MenuItem(Res.string.batch_sort, shown.canChange && count > 1, onClick = edits::sortByName),
            ),
            listOf(
                MenuItem(Res.string.batch_take_off, shown.canChange && hasSelection, RemoveKeys, onClick = edits::removeSelected),
                MenuItem(Res.string.batch_menu_empty_list, shown.canChange && count > 0, onClick = edits::emptyList),
            ),
        ),
    )
}

private fun actionMenu(shown: ShownBatch, batch: BatchController): Menu =
    Menu(
        Res.string.menu_action,
        listOf(
            listOf(
                MenuItem(Res.string.batch_menu_start, shown.canStart, StartKeys, onClick = batch::start),
                MenuItem(Res.string.cancel, shown.list.activity == BatchActivity.Running, CancelKeys, onClick = batch::cancel),
            ),
            listOf(
                MenuItem(Res.string.batch_menu_retry, shown.canChange && shown.retried.isNotEmpty(), onClick = batch::retryAll),
                MenuItem(Res.string.batch_all_again, shown.canChange && shown.list.isBegun, onClick = batch::doAllAgain),
            ),
        ),
    )
