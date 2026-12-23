package com.glyphdraft.ui

import java.util.Locale

internal actual fun useLocale(code: String) {
    val locale = Locale.forLanguageTag(code)
    if (Locale.getDefault() != locale) {
        Locale.setDefault(locale)
    }
}
