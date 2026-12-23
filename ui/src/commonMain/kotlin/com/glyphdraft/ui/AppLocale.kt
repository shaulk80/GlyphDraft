package com.glyphdraft.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key

/** A language the app itself can speak: the code of its string file, and its name as written in that language. */
internal data class AppLanguage(val code: String, val ownName: String)

/** The one of [APP_LANGUAGES] (made by the build from the string files) with [code]; English when there is none. */
internal fun appLanguageOf(code: String): AppLanguage = APP_LANGUAGES.firstOrNull { it.code == code } ?: APP_LANGUAGES.first()

/** Makes [code] the language of the string resources, whatever the system's language is. */
internal expect fun useLocale(code: String)

/**
 * Shows [content] in the language of [code]. The resource library takes the language of the process and does not notice
 * when it changes, so another language builds [content] anew.
 */
@Composable
internal fun AppLocale(code: String, content: @Composable () -> Unit) {
    val language = appLanguageOf(code)
    // Here and not in an effect: the content below reads its texts while it is composed.
    useLocale(language.code)
    key(language.code) { content() }
}
