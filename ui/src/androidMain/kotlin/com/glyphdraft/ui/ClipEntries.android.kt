package com.glyphdraft.ui

import android.content.ClipData
import androidx.compose.ui.platform.ClipEntry
import com.glyphdraft.core.Outcome

internal actual fun plainTextClipEntry(text: String): ClipEntry = ClipEntry(ClipData.newPlainText("GlyphDraft", text))

internal actual fun ClipEntry.plainText(): Outcome<String?> {
    val item = if (clipData.itemCount == 0) null else clipData.getItemAt(0)
    return Outcome.Success(item?.text?.toString()?.replace("\r\n", "\n"))
}
