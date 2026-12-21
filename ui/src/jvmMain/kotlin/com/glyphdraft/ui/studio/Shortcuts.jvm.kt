package com.glyphdraft.ui.studio

import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key

/** The keys with a letter or the comma in the English layout, and what the same keys type in the others. */
private const val LATIN_KEYS = "QWERTYUIOPASDFGHJKLZXCVBNM,"
private val otherLayouts =
    listOf(
        "йцукенгшщзфывапролдячсмитьб",
        "/'קראטוןםפשדגכעיחלךזסבהנמצת",
    )

/** AWT marks the code of a key that has no constant of its own with this bit; the rest is the letter it types. */
private const val UNICODE_KEY = 0x01000000

/**
 * Windows reports a letter by its place already. The comma key, and on Linux possibly a letter, comes without a code
 * when it types a letter of another alphabet; that letter then says which key it is.
 */
internal actual fun KeyEvent.keyByPlace(): Key {
    val event = awtEventOrNull
    if (event == null || event.keyCode != java.awt.event.KeyEvent.VK_UNDEFINED) {
        return key
    }

    return latinKeyOf(event.extendedKeyCode)?.let { Key(it.code) } ?: key
}

/** The letter on the key in the English layout; null when [extendedCode] is not a letter of a layout known here. */
internal fun latinKeyOf(extendedCode: Int): Char? {
    if (extendedCode and UNICODE_KEY == 0) {
        return null
    }

    val typed = (extendedCode and UNICODE_KEY.inv()).toChar()
    return otherLayouts.map { it.indexOf(typed) }.firstOrNull { it >= 0 }?.let { LATIN_KEYS[it] }
}
