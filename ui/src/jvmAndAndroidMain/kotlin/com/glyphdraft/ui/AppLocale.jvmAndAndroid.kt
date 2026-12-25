package com.glyphdraft.ui

import java.text.Bidi
import java.util.Locale

internal actual fun isWrittenRightToLeft(text: String): Boolean =
    Bidi(text, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT).baseIsLeftToRight().not()

internal actual fun useLocale(code: String) {
    val locale = Locale.forLanguageTag(code)
    if (Locale.getDefault() != locale) {
        Locale.setDefault(locale)
    }
}
