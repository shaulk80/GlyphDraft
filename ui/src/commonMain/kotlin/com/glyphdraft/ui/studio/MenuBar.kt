package com.glyphdraft.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import com.glyphdraft.ui.byFirstLetter
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.menu_state_checked
import com.glyphdraft.ui.resources.menu_state_closed
import com.glyphdraft.ui.resources.menu_state_open
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val MenuMinWidth = 280.dp
private val RowMinHeight = 32.dp
private val CheckWidth = 22.dp
private val HeadShape = RoundedCornerShape(4.dp)
private val ListShape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)

private const val DISABLED_ALPHA = 0.42f

/** One line of a menu. The [shortcut] does the same. */
internal class MenuItem(
    val label: StringResource,
    val enabled: Boolean,
    val shortcut: Shortcut? = null,
    val checked: Boolean = false,
    val onClick: () -> Unit,
)

/** A menu of the bar; a line is drawn between its [groups]. */
internal class Menu(val name: StringResource, val groups: List<List<MenuItem>>) {
    val items: List<MenuItem> get() = groups.flatten()
}

/** Which menu is [open] and which of its items the arrow keys or the mouse are on; -1 is none. */
internal class MenuBarState {
    var open by mutableIntStateOf(NONE)
        private set
    var marked by mutableIntStateOf(NONE)

    /** The name that the mouse is over: a click on it is its own, not one beside the menu. */
    var hovered by mutableIntStateOf(NONE)

    fun show(menu: Int) {
        open = menu
        marked = NONE
    }

    fun close() = show(NONE)

    fun run(item: MenuItem) {
        close()
        item.onClick()
    }

    /**
     * F10 opens the first menu. In an open one the arrows move, Enter runs the item and Esc closes. [rightToLeft] is how the
     * menus stand beside each other.
     */
    fun onKey(event: KeyEvent, menus: List<Menu>, rightToLeft: Boolean): Boolean {
        if (open == NONE) {
            return event.key == Key.F10 && onDown(event) { show(0) }
        }

        return when (event.key) {
            Key.DirectionRight -> onDown(event) { showBeside(if (rightToLeft) -1 else 1, menus) }
            Key.DirectionLeft -> onDown(event) { showBeside(if (rightToLeft) 1 else -1, menus) }
            Key.DirectionDown -> onDown(event) { mark(menus[open].items, 1) }
            Key.DirectionUp -> onDown(event) { mark(menus[open].items, -1) }
            Key.Enter, Key.NumPadEnter -> onDown(event) { menus[open].items.getOrNull(marked)?.let(::run) }
            Key.Escape, Key.F10 -> onDown(event) { close() }
            else -> false
        }
    }

    private fun showBeside(step: Int, menus: List<Menu>) = show((open + step + menus.size) % menus.size)

    /** Goes to the next item that can be used, and around at the end. */
    private fun mark(items: List<MenuItem>, step: Int) {
        val usable = items.indices.filter { items[it].enabled }
        if (usable.isEmpty()) {
            return
        }

        val at = usable.indexOf(marked)
        marked = if (at < 0 && step < 0) usable.last() else usable[(at + step + usable.size) % usable.size]
    }

    /** The release of a key that was used here is used up too. */
    private fun onDown(event: KeyEvent, action: () -> Unit): Boolean {
        if (event.type == KeyEventType.KeyDown) {
            action()
        }
        return true
    }

    companion object {
        const val NONE = -1
    }
}

/**
 * The menus of the window, drawn by the app so that they follow its theme. They take no focus, so that a text keeps its
 * selection while its menu is open; the keys come through [MenuBarState.onKey].
 */
@Composable
internal fun MenuBar(menus: List<Menu>, state: MenuBarState, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 6.dp)) {
        menus.forEachIndexed { index, menu -> MenuHead(menu, index, state) }
    }
}

@Composable
private fun MenuHead(menu: Menu, index: Int, state: MenuBarState) {
    val open = state.open == index
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    LaunchedEffect(hovered) {
        if (hovered) {
            state.hovered = index
            // With one menu open, moving to another opens that one.
            if (state.open != MenuBarState.NONE && state.open != index) {
                state.show(index)
            }
        } else if (state.hovered == index) {
            state.hovered = MenuBarState.NONE
        }
    }

    var height by remember { mutableIntStateOf(0) }
    val openOrClosed = stringResource(if (open) Res.string.menu_state_open else Res.string.menu_state_closed)
    Box(Modifier.onSizeChanged { height = it.height }) {
        Text(
            stringResource(menu.name),
            style = MaterialTheme.typography.bodyMedium,
            color = if (open || hovered) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
            modifier =
                Modifier
                    .clip(HeadShape)
                    .background(if (open || hovered) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                    .focusProperties { canFocus = false }
                    .hoverable(interactions)
                    .clickable(role = Role.DropdownList) { if (open) state.close() else state.show(index) }
                    .semantics { stateDescription = openOrClosed }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
        )
        if (open) {
            Popup(
                offset = IntOffset(0, height),
                onDismissRequest = {
                    if (state.hovered == MenuBarState.NONE) {
                        state.close()
                    }
                },
            ) {
                MenuList(menu, state)
            }
        }
    }
}

@Composable
private fun MenuList(menu: Menu, state: MenuBarState) {
    Surface(
        shape = ListShape,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.width(IntrinsicSize.Max).widthIn(min = MenuMinWidth).padding(4.dp)) {
            var index = 0
            menu.groups.forEachIndexed { groupIndex, group ->
                if (groupIndex > 0) {
                    HorizontalDivider(Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
                for (item in group) {
                    MenuRow(item, index++, state)
                }
            }
        }
    }
}

@Composable
private fun MenuRow(item: MenuItem, index: Int, state: MenuBarState) {
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    LaunchedEffect(hovered) {
        if (hovered) {
            state.marked = if (item.enabled) index else MenuBarState.NONE
        }
    }

    val marked = state.marked == index && item.enabled
    val colors = MaterialTheme.colorScheme
    val ink = if (marked) colors.onSecondaryContainer else colors.onSurface
    val checked = stringResource(Res.string.menu_state_checked)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(HeadShape)
                .background(if (marked) colors.secondaryContainer else Color.Transparent)
                .hoverable(interactions)
                .clickable(enabled = item.enabled, role = Role.Button) { state.run(item) }
                .semantics {
                    if (item.checked) {
                        stateDescription = checked
                    }
                }.heightIn(min = RowMinHeight)
                .padding(horizontal = 8.dp)
                .alpha(if (item.enabled) 1f else DISABLED_ALPHA),
    ) {
        Text(if (item.checked) "✓" else "", color = ink, modifier = Modifier.width(CheckWidth))
        Text(stringResource(item.label), color = ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            item.shortcut?.label.orEmpty(),
            color = if (marked) ink else colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall.byFirstLetter,
            modifier = Modifier.padding(start = 24.dp),
        )
    }
}
