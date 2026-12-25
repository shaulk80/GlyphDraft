package com.glyphdraft.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection

private const val FIRST_STRONG_ISOLATE = '\u2068'
private const val POP_ISOLATE = '\u2069'

/** Whether the screen goes from right to left, as in Hebrew. */
@Composable
internal fun isRightToLeft(): Boolean = LocalLayoutDirection.current == LayoutDirection.Rtl

/** For a text whose first letter gives its direction, whatever the language of the app: keys, the name of a file. */
internal val TextStyle.byFirstLetter: TextStyle get() = copy(textDirection = TextDirection.Content)

/** The direction of a text in the language of the app. */
@Composable
private fun directionOfApp(): TextDirection = if (isRightToLeft()) TextDirection.Rtl else TextDirection.Ltr

/**
 * Lays [content] out from left to right in every language, as a timeline and its buttons are. The words in it keep the
 * direction of the app's language, unless [ofTexts] is another one.
 */
@Composable
internal fun LeftToRight(ofTexts: TextDirection = directionOfApp(), content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Ltr,
        LocalTextStyle provides LocalTextStyle.current.copy(textDirection = ofTexts),
        content = content,
    )
}

/**
 * [text] from elsewhere (the name of a file, the words of a service) for a place in a sentence of the app. In a
 * right-to-left sentence its signs and numbers would else change places: "1_scan.png" would show as "scan.png_1".
 */
@Composable
internal fun isolated(text: String): String = if (isRightToLeft()) "$FIRST_STRONG_ISOLATE$text$POP_ISOLATE" else text
