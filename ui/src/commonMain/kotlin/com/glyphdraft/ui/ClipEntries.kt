package com.glyphdraft.ui

import androidx.compose.ui.platform.ClipEntry
import com.glyphdraft.core.Outcome

internal const val CLIPBOARD_FAILED = "The clipboard could not be read. Try again."

/** Builds a clipboard entry holding plain [text]; the entry type is platform-specific. */
internal expect fun plainTextClipEntry(text: String): ClipEntry

/** The plain text of the entry, with line feeds only; null when it holds none. */
internal expect fun ClipEntry.plainText(): Outcome<String?>
