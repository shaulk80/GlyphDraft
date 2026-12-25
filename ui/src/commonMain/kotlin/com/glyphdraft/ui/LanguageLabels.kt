package com.glyphdraft.ui

import androidx.compose.runtime.Composable
import com.glyphdraft.core.Language
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.language_download_needed
import com.glyphdraft.ui.resources.language_experimental
import com.glyphdraft.ui.resources.language_not_available
import com.glyphdraft.ui.resources.language_via
import com.glyphdraft.ui.resources.two_names
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.state.RouteInfo
import com.glyphdraft.ui.state.routeInfo
import org.jetbrains.compose.resources.stringResource

/** The name of [language] in the pickers; one that needs a download before a file of the kind [input] can be used says so. */
@Composable
internal fun languageLabel(state: AppState, language: Language, input: InputKind): String {
    val notes = if (state.needsDownload(language, input)) listOf(stringResource(Res.string.language_download_needed)) else emptyList()
    return withNotes(language, notes)
}

/**
 * The name of [target] in the pickers. With a known [source] it tells how the pair is translated: "Hebrew (via
 * Russian, download needed, experimental)". Without one (auto-detect) the route is not known yet and only the name shows.
 */
@Composable
internal fun targetLabel(state: AppState, target: Language, source: Language?): String {
    if (source == null) {
        return nameOf(target).asEntry()
    }

    val info = state.routeInfo(source, target)
    return withNotes(target, if (info == null) listOf(stringResource(Res.string.language_not_available)) else notesOf(info))
}

/** Short remarks for a picker entry, in the order the user needs them. */
@Composable
private fun notesOf(info: RouteInfo): List<String> {
    val via = if (info.via.isEmpty()) null else stringResource(Res.string.language_via, namesOf(info.via))
    val download = if (info.missing.isEmpty()) null else stringResource(Res.string.language_download_needed)
    val experimental = if (info.experimental) stringResource(Res.string.language_experimental) else null
    return listOfNotNull(via, download, experimental)
}

@Composable
private fun withNotes(language: Language, notes: List<String>): String {
    val name = nameOf(language).asEntry()
    return if (notes.isEmpty()) name else "$name (${notes.joinToString()})"
}

/** "English" or "English and Russian". */
@Composable
internal fun namesOf(languages: List<Language>): String = joinedNames(languages.map { nameOf(it) })

/** [names] in one phrase; empty for none. */
@Composable
internal fun joinedNames(names: List<String>): String {
    var joined = names.firstOrNull().orEmpty()
    for (name in names.drop(1)) {
        joined = stringResource(Res.string.two_names, joined, name)
    }
    return joined
}
