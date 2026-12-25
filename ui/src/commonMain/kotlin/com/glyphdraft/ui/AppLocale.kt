package com.glyphdraft.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/** A language the app itself can speak: the code of its string file, and its name as written in that language. */
internal data class AppLanguage(val code: String, val ownName: String)

/** The one of [APP_LANGUAGES] (made by the build from the string files) with [code]; English when there is none. */
internal fun appLanguageOf(code: String): AppLanguage = APP_LANGUAGES.firstOrNull { it.code == code } ?: APP_LANGUAGES.first()

/** Whether [text] is of a script that is written from right to left. */
internal expect fun isWrittenRightToLeft(text: String): Boolean

/** Its own name tells the direction, so a new language needs nothing but its file. */
internal val AppLanguage.direction: LayoutDirection
    get() = if (isWrittenRightToLeft(ownName)) LayoutDirection.Rtl else LayoutDirection.Ltr

/** Makes [code] the language of the string resources, whatever the system's language is. */
internal expect fun useLocale(code: String)

/** Gives the menu that a text field opens at a right click the words of the app, where the platform lets it. */
@Composable
internal expect fun FieldMenuInAppLanguage(content: @Composable () -> Unit)

/**
 * Shows [content] in the language of [code], and in its direction. The resource library takes the language of the process
 * and does not notice when it changes, so another language builds [content] anew.
 */
@Composable
internal fun AppLocale(code: String, content: @Composable () -> Unit) {
    val language = appLanguageOf(code)
    // Here and not in an effect: the content below reads its texts while it is composed.
    useLocale(language.code)
    key(language.code) {
        CompositionLocalProvider(LocalLayoutDirection provides language.direction) {
            FieldMenuInAppLanguage(content)
        }
    }
}
