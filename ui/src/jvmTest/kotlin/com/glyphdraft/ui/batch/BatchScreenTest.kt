package com.glyphdraft.ui.batch

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImageProblem
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.AUTO_DETECT_LABEL
import com.glyphdraft.ui.CLOSE_LABEL
import com.glyphdraft.ui.click
import com.glyphdraft.ui.english
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.batch_back_to_files
import com.glyphdraft.ui.resources.batch_empty_hint
import com.glyphdraft.ui.resources.batch_joined_name
import com.glyphdraft.ui.resources.batch_link
import com.glyphdraft.ui.resources.batch_move_down_file
import com.glyphdraft.ui.resources.batch_move_up_file
import com.glyphdraft.ui.resources.batch_note_doubtful
import com.glyphdraft.ui.resources.batch_open_file
import com.glyphdraft.ui.resources.batch_remove_note
import com.glyphdraft.ui.resources.batch_retry_file
import com.glyphdraft.ui.resources.batch_select_all
import com.glyphdraft.ui.resources.batch_select_file
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.state.Source
import com.glyphdraft.ui.studio.StudioTest
import com.glyphdraft.ui.waitForText
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals

/** Names the results as the folder would: "scan.txt" and "scan.de.txt" for "scan.png". */
private class SavesTexts : BatchResults {
    val texts = LinkedHashMap<String, String>()
    var place: ResultPlace? = null

    override suspend fun save(entry: BatchEntry, all: List<BatchEntry>, place: ResultPlace): Outcome<SavedFiles?> {
        this.place = place
        val text = entry.text ?: return Outcome.Success(null)
        val base = place.joinedName ?: entry.file.name.substringBeforeLast('.')
        val translation = entry.translation
        texts["$base.txt"] = text.working
        translation?.let { texts["$base.${it.to.code}.txt"] = it.text }
        return Outcome.Success(SavedFiles(place.folder, "$base.txt", translation?.let { "$base.${it.to.code}.txt" }, place.joinedName != null))
    }
}

/** The batch screen, the way the owner works with it: files are added, run, looked at and moved. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
internal class BatchScreenTest : StudioTest() {
    private val engine = NamedEngine()
    private val results = SavesTexts()
    private val files = FakeBatchFiles()
    override val batchHost = BatchHost(files, results)

    private fun image(name: String) =
        BatchFile(name, name, InputKind.Image, sizeBytes = 2L * 1024 * 1024) {
            Outcome.Success(Source.Image(ImageInput(name, byteArrayOf(1))))
        }

    /** Opens the batch from the empty studio and adds the files [names]. */
    private fun ComposeUiTest.showBatch(vararg names: String, reader: OcrEngine = engine) {
        files.chosen = ChosenFiles(names.map(::image), emptyList())
        showStudio(reader)
        click(english(Res.string.batch_link))
        waitForText(english(Res.string.batch_empty_hint))
        click("Add files…")
        waitForText(names.first())
    }

    /** The files from the top of the list to its end. */
    private fun ComposeUiTest.order(vararg names: String): List<String> =
        names.sortedBy { onNodeWithText(it).fetchSemanticsNode().boundsInRoot.top }

    private fun ComposeUiTest.box(name: String) = onNodeWithContentDescription(english(Res.string.batch_select_file, name))

    private fun ComposeUiTest.pressWithAlt(key: Key) {
        onAllNodes(isRoot()).onFirst().performKeyInput {
            keyDown(Key.AltLeft)
            pressKey(key)
            keyUp(Key.AltLeft)
        }
        waitForIdle()
    }

    @Test
    fun filesAreRunFilteredAndOpenedOnTheMainScreen() =
        runComposeUiTest {
            engine.answers["b.png"] = Outcome.Failure(ImageProblem.NoText)
            engine.answers["c.png"] = Outcome.Success(english("?").copy(lowQuality = true))
            showBatch("a.png", "b.png", "c.png")
            onNodeWithText("Everything stays on this device.").assertExists()
            onNodeWithText("a.txt").assertExists()

            click("Start (3 files)")
            waitForText("Finished. Texts saved in D:/Texts: 2.")
            assertEquals(setOf("a.txt", "c.txt"), results.texts.keys)
            onNodeWithText(english(Res.string.batch_note_doubtful), substring = true).assertExists()
            onNodeWithText("No text was found", substring = true).assertExists()
            onNodeWithText("Start").assertIsNotEnabled()

            click("Failed 1")
            onNodeWithText("a.png").assertDoesNotExist()
            engine.answers.remove("b.png")
            onNodeWithContentDescription(english(Res.string.batch_retry_file, "b.png")).performClick()
            waitForText("Finished. Texts saved in D:/Texts: 3.")
            onNodeWithText("a.png").assertExists()

            onNodeWithContentDescription(english(Res.string.batch_open_file, "b.png")).performClick()
            waitForText("English, detected")
            editor().assertTextContains("text of b.png")
            click(english(Res.string.batch_back_to_files))
            waitForText("Done 2")

            click("Open the folder")
            assertEquals(listOf("D:/Texts"), files.opened)

            click("Reset batch")
            onNodeWithText("Start (3 files)").assertIsEnabled()
            onNodeWithText("Done 2").assertDoesNotExist()
        }

    @Test
    fun aRunShowsHowFarItIsOnBothScreensAndCanBeCancelled() =
        runComposeUiTest {
            engine.gates["b.png"] = CompletableDeferred()
            showBatch("a.png", "b.png", "c.png")
            press(Key.F5)
            waitForText("File 2 of 3: b.png")
            onNodeWithText("Reading the text…").assertExists()
            onNodeWithText(AUTO_DETECT_LABEL).assertIsNotEnabled()
            onNodeWithText("Add files…").assertIsNotEnabled()
            box("a.png").assertIsNotEnabled()

            click("Back")
            waitForText("File 2 of 3: b.png")
            onNodeWithText("Settings").assertIsNotEnabled()
            pressWithCtrl(Key.B)

            press(Key.Escape)
            waitForText("Stopping…")
            engine.gates.getValue("b.png").complete(Unit)
            waitForText("Cancelled. Texts saved in D:/Texts: 1. Still to do: 2.")
            click("Continue (2 files)")
            waitForText("Finished. Texts saved in D:/Texts: 3.")
        }

    @Test
    fun filesAreSelectedWithTheMouseAndMovedWithButtonsAndKeys() =
        runComposeUiTest {
            showBatch("a.png", "b.png", "c.png", "d.png")
            onNodeWithText("b.png").performClick()
            holdingCtrl { onNodeWithText("d.png").performClick() }
            waitForText("2 selected")
            box("b.png").assertIsOn()
            box("c.png").assertIsOff()

            pressWithAlt(Key.DirectionUp)
            assertEquals(listOf("b.png", "a.png", "d.png", "c.png"), order("a.png", "b.png", "c.png", "d.png"))
            onNodeWithContentDescription(english(Res.string.batch_move_up_file, "b.png")).assertIsNotEnabled()
            onNodeWithContentDescription(english(Res.string.batch_move_down_file, "c.png")).assertIsNotEnabled()
            click("Down")
            assertEquals(listOf("a.png", "b.png", "c.png", "d.png"), order("a.png", "b.png", "c.png", "d.png"))

            pressWithAlt(Key.DirectionUp)
            click("Sort by name")
            assertEquals(listOf("a.png", "b.png", "c.png", "d.png"), order("a.png", "b.png", "c.png", "d.png"))
            onNodeWithText("2 selected").assertExists()

            box("a.png").performClick()
            waitForText("3 selected")
            press(Key.Delete)
            waitForText("Take 3 files off the list?")
            onNodeWithText(english(Res.string.batch_remove_note)).assertExists()
            onAllNodes(hasText("Remove") and hasClickAction()).onLast().performClick()
            waitForText("Start (1 file)")
            onNodeWithText("c.png").assertExists()
        }

    @Test
    fun aFileIsDraggedToItsPlace() =
        runComposeUiTest {
            showBatch("a.png", "b.png", "c.png")
            val way = onNodeWithText("c.png").getUnclippedBoundsInRoot().bottom - onNodeWithText("a.png").getUnclippedBoundsInRoot().top

            onNodeWithText("a.png").performMouseInput {
                moveTo(center)
                press()
                repeat(10) { moveBy(Offset(0f, way.toPx() / 10)) }
                release()
            }
            waitForIdle()

            assertEquals(listOf("b.png", "c.png", "a.png"), order("a.png", "b.png", "c.png"))
            onNodeWithText("Sort by name").performClick()
            assertEquals(listOf("a.png", "b.png", "c.png"), order("a.png", "b.png", "c.png"))
        }

    @Test
    fun theKeysOfTheListBelongToTheNameWhileItIsTyped() =
        runComposeUiTest {
            showBatch("a.png", "b.png")
            pressWithCtrl(Key.A)
            waitForText("2 selected")
            onNodeWithContentDescription(english(Res.string.batch_select_all)).performClick()

            onNodeWithText("One joined file").performScrollTo().performClick()
            val name = onNode(hasSetTextAction() and hasText(english(Res.string.batch_joined_name)))
            name.performScrollTo().performClick()
            name.performTextReplacement("book")
            pressWithCtrl(Key.A)
            press(Key.Delete)
            onNodeWithText("2 selected").assertDoesNotExist()
            name.performTextReplacement("book")
            onNodeWithText("book.txt").assertExists()

            press(Key.F5)
            waitForText("Finished. Texts in book.txt: 2.")
            onNodeWithText("One joined file").assertIsNotEnabled()
            assertEquals("book", results.place?.joinedName)
        }

    @Test
    fun beforeSomethingIsDownloadedOrSentTheStartSaysHowManyFilesGoWhere() =
        runComposeUiTest {
            showBatch("a.png", "b.png")
            chooseReader()
            waitForText("Leaves this device: 2 images to Fake reader.")
            click("Start (2 files)")
            waitForText("This run needs your own key for Fake reader. Enter it below, then go back and start again.")
            click("Back")

            onNodeWithText("Start (2 files)").assertIsEnabled()
        }

    private fun ComposeUiTest.chooseReader() {
        onAllNodes(hasText("On this device")).onFirst().performScrollTo().performClick()
        click("Fake reader")
    }

    @Test
    fun theMenusAreThoseOfTheListAndTheKeysAreListed() =
        runComposeUiTest {
            showStudio(engine)
            menu("File", "Batch processing…")
            waitForText(english(Res.string.batch_empty_hint))
            openMenu("Edit")
            menuItem("Empty the list…").assertIsNotEnabled()
            press(Key.Escape)

            press(Key.F1)
            waitForText("Alt+↑")
            click(CLOSE_LABEL)
            menu("File", "Back to the main screen")
            onNodeWithText(english(Res.string.batch_link)).assertExists()
        }

    @Test
    fun aTranslationGoesIntoAFileBesideTheText() =
        runComposeUiTest {
            showBatch("a.png")
            click("Don't translate")
            click("German")
            onNodeWithText("a.txt and a.de.txt").assertExists()

            click("Start (1 file)")
            waitForText("Finished.", substring = true)
            assertEquals(mapOf("a.txt" to "text of a.png", "a.de.txt" to "[de] text of a.png"), results.texts.toMap())
            onNodeWithText("a.txt, a.de.txt").assertExists()
        }
}
