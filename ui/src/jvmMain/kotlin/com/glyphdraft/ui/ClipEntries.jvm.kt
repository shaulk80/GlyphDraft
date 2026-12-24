package com.glyphdraft.ui

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.asAwtTransferable
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.IOException

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun plainTextClipEntry(text: String): ClipEntry = ClipEntry(StringSelection(text))

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun ClipEntry.plainText(): Outcome<String?> {
    val content = asAwtTransferable
    if (content == null || !content.isDataFlavorSupported(DataFlavor.stringFlavor)) {
        return Outcome.Success(null)
    }

    return try {
        val text = content.getTransferData(DataFlavor.stringFlavor) as? String
        Outcome.Success(text?.replace("\r\n", "\n"))
    } catch (e: UnsupportedFlavorException) {
        Outcome.Failure(Problem.ClipboardUnreadable, e)
    } catch (e: IOException) {
        Outcome.Failure(Problem.ClipboardUnreadable, e)
    }
}
