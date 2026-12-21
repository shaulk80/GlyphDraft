package com.glyphdraft.desktop

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.log.FileLog
import io.github.vinceglb.filekit.dialogs.FileKitDialogException
import io.github.vinceglb.filekit.dialogs.FileKitPickerException
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** What the user gets when the dialog of the system ends without a file; the dialog itself is not shown. */
class FileKitFileChooserTest {
    private val dir = Files.createTempDirectory("glyphdraft-chooser")
    private val log = FileLog(dir.resolve("glyphdraft.log"))
    private val chooser = FileKitFileChooser(parent = null, LastFolder(dir.resolve("last-folder.txt"), log), log)

    @Test
    fun aDialogClosedByItsWindowIsACancelAndAnyOtherFailureIsReported() =
        runBlocking {
            val cases: List<Pair<FileKitDialogException, (Outcome<Any?>) -> Unit>> =
                listOf(
                    // The portal of Ubuntu 24.04 (GTK, 1.15) answers so to the X of the dialog and to Esc.
                    FileKitPickerException("open", PortalFailures.response(2)) to { assertEquals<Outcome<Any?>>(Outcome.Success(null), it) },
                    FileKitDialogException("save", PortalFailures.response(2)) to { assertEquals<Outcome<Any?>>(Outcome.Success(null), it) },
                    FileKitPickerException("open", IOException("no portal")) to { assertIs<Outcome.Failure>(it) },
                    FileKitDialogException("save", IllegalStateException("no window")) to { assertIs<Outcome.Failure>(it) },
                )

            for ((failure, check) in cases) {
                check(chooser.show("Cannot open the file dialog") { throw failure })
            }
        }
}
