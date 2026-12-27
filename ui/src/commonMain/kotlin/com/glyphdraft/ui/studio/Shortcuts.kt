package com.glyphdraft.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.byFirstLetter
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.close
import com.glyphdraft.ui.resources.shortcuts_player_title
import com.glyphdraft.ui.resources.shortcuts_title
import org.jetbrains.compose.resources.stringResource

/** Who takes the keys of a menu item. */
internal enum class KeyOwner {
    /** The window, also while the item cannot be used: they must not do something else then. */
    Window,

    /** The window while the item can be used, else the part that has the focus, which knows the same keys. */
    WindowFirst,

    /** The window, except while a text field has the focus, which has its own use for them. */
    OutsideFields,

    /** The text field or the system; the menu only shows them. */
    Elsewhere,
}

/**
 * The keys that do the same as a menu item. [keyName] is what stands on the [key], the same in every language of the app;
 * it is empty where the [label] is not shown. [otherKeys] do the same without being shown. [shift] is null when it does
 * not matter whether it is held.
 */
internal class Shortcut(
    private val key: Key,
    keyName: String = "",
    private val ctrl: Boolean = false,
    private val shift: Boolean? = false,
    private val alt: Boolean = false,
    private val otherKeys: Set<Key> = emptySet(),
    val owner: KeyOwner = KeyOwner.Window,
) {
    val label: String = listOfNotNull("Ctrl".takeIf { ctrl }, "Alt".takeIf { alt }, "Shift".takeIf { shift == true }, keyName).joinToString("+")

    /** No key has Ctrl and Alt: together they type letters on some keyboards. */
    fun isPressed(event: KeyEvent): Boolean {
        val pressed = event.keyByPlace()
        val sameKey = pressed == key || pressed in otherKeys
        val sameShift = shift == null || event.isShiftPressed == shift
        return sameKey && sameShift && event.isCtrlPressed == ctrl && event.isAltPressed == alt && !event.isMetaPressed
    }
}

/** The pressed key by its place, so that a shortcut is the same key with a Hebrew or a Russian keyboard layout. */
internal expect fun KeyEvent.keyByPlace(): Key

/** Runs the item of [menus] that the keys belong to; true when nothing else may use them. [inField] is true while the user types. */
internal fun MenuBarState.runShortcut(event: KeyEvent, menus: List<Menu>, inField: Boolean = false): Boolean {
    val item = menus.flatMap { it.items }.firstOrNull { it.shortcut?.isPressed(event) == true }
    val owner = item?.shortcut?.owner ?: KeyOwner.Elsewhere
    val isLeft =
        when (owner) {
            KeyOwner.Window -> false
            KeyOwner.WindowFirst -> item?.enabled != true
            KeyOwner.OutsideFields -> inField
            KeyOwner.Elsewhere -> true
        }
    if (item == null || isLeft) {
        return false
    }

    if (event.type == KeyEventType.KeyDown && item.enabled) {
        run(item)
    }
    return true
}

/** Every item of [menus] that has keys, with them, and the keys of the audio player. */
@Composable
internal fun ShortcutsDialog(menus: List<Menu>, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(Res.string.shortcuts_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (item in menus.flatMap { it.items }) {
                    item.shortcut?.let { ShortcutRow(stringResource(item.label), it.label) }
                }
                Text(stringResource(Res.string.shortcuts_player_title), style = MaterialTheme.typography.titleSmall)
                for (key in PlayerKeys) {
                    ShortcutRow(stringResource(key.label), stringResource(key.keyName))
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(Res.string.close)) } },
    )
}

@Composable
private fun ShortcutRow(label: String, keys: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(keys, style = MaterialTheme.typography.bodyMedium.byFirstLetter, color = MaterialTheme.colorScheme.onSurface)
    }
}
