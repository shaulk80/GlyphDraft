package com.glyphdraft.ui.studio

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.ui.AUDIO_CHOICE
import com.glyphdraft.ui.CLEAR_ITEM
import com.glyphdraft.ui.CLOSE_LABEL
import com.glyphdraft.ui.EMPTY_TEXT_HINT
import com.glyphdraft.ui.OPEN_IMAGE_HINT
import com.glyphdraft.ui.RECOGNIZE_LABEL
import com.glyphdraft.ui.REPLACE_TYPED_TITLE
import com.glyphdraft.ui.SHORTCUTS_ITEM
import com.glyphdraft.ui.START_LANGUAGES_TITLE
import com.glyphdraft.ui.WAIT_MILLIS
import com.glyphdraft.ui.click
import com.glyphdraft.ui.waitForText
import kotlin.test.Test
import kotlin.test.assertEquals

/** The shortcuts of the menus, pressed wherever the focus is. */
@OptIn(ExperimentalTestApi::class)
internal class StudioKeysTest : StudioTest() {
    @Test
    fun theWorkIsDoneWithTheKeysAlone() =
        runComposeUiTest {
            showStudio()
            chooseGerman()
            pressWithCtrl(Key.O)
            waitForText("scan.png (3 bytes)")
            press(Key.F5)
            waitForText("English, detected")
            press(Key.F6)
            waitForText("[de] $STUB_TEXT", substring = true)

            pressWithCtrl(Key.S)
            pressWithCtrl(Key.S, shift = true)
            assertEquals(listOf("scan.txt", "scan.de.txt"), saver.names)
            pressWithCtrl(Key.C, shift = true)
            waitUntil(timeoutMillis = WAIT_MILLIS) { clipboard.text?.startsWith("[de] ") == true }

            menu("Edit", CLEAR_ITEM)
            waitForText(EMPTY_TEXT_HINT)
            pressWithCtrl(Key.NumPadEnter)
            waitForText("[de] $STUB_TEXT", substring = true)
        }

    @Test
    fun escStopsTheStepThatRunsAndThenDoesNothing() =
        runComposeUiTest {
            showStudio()
            pressWithCtrl(Key.O, shift = true)
            waitForText("talk.wav (1.0 MB)")
            press(Key.F5)
            waitForText("Writing down the speech: 0:12 of 1:05")

            press(Key.Escape)
            onNodeWithText("Writing down the speech: 0:12 of 1:05").assertDoesNotExist()
            press(Key.Escape)
            onNodeWithText("talk.wav (1.0 MB)").assertExists()
        }

    @Test
    fun settingsOpenAndCloseWithTheKeysAndLetNoOtherKeyWork() =
        runComposeUiTest {
            showStudio()
            pressWithCtrl(Key.Comma)
            waitForText(START_LANGUAGES_TITLE)
            pressWithCtrl(Key.O, shift = true)
            press(Key.Escape)
            onNodeWithText(START_LANGUAGES_TITLE).assertDoesNotExist()
            onNodeWithText(OPEN_IMAGE_HINT).assertExists()
        }

    @Test
    fun theKeysOfAnItemThatIsOffDoNothingInTheText() =
        runComposeUiTest {
            showStudio()
            editor().performTextInput("one")
            editor().performClick()
            pressWithCtrl(Key.Enter)
            press(Key.F5)
            editor().assertTextEquals("one")
            onNodeWithText(RECOGNIZE_LABEL).assertIsNotEnabled()
        }

    @Test
    fun undoWorksWithoutTheFocusInTheText() =
        runComposeUiTest {
            showStudio()
            recognizeScan()
            menu("Edit", CLEAR_ITEM)
            waitForText(EMPTY_TEXT_HINT)

            click(AUDIO_CHOICE)
            pressWithCtrl(Key.Z)
            waitForText(STUB_TEXT, substring = true)
            pressWithCtrl(Key.Y)
            waitForText(EMPTY_TEXT_HINT)
        }

    @Test
    fun theKeysWaitForTheAnswerToAQuestion() =
        runComposeUiTest {
            showStudio()
            editor().performTextInput("My own words.")
            pressWithCtrl(Key.O)
            press(Key.F5)
            waitForText(REPLACE_TYPED_TITLE)

            pressWithCtrl(Key.Comma)
            pressWithCtrl(Key.S)
            press(Key.F1)
            onNodeWithText(REPLACE_TYPED_TITLE).assertExists()
            onNodeWithText(START_LANGUAGES_TITLE).assertDoesNotExist()
            onNodeWithText(CLOSE_LABEL).assertDoesNotExist()
            assertEquals(emptyList(), saver.names)
        }

    @Test
    fun theListOfTheShortcutsOpensEverywhere() =
        runComposeUiTest {
            showStudio()
            press(Key.F1)
            waitForText("Ctrl+Shift+O")
            onNodeWithText("Ctrl+Enter").assertExists()
            onNodeWithText("Alt+F4").assertExists()
            onNodeWithText("Space").assertExists()
            onNodeWithText("Left").assertExists()
            onNodeWithText("Right").assertExists()
            click(CLOSE_LABEL)
            onNodeWithText("Ctrl+Shift+O").assertDoesNotExist()

            pressWithCtrl(Key.Comma)
            menu("About", SHORTCUTS_ITEM)
            waitForText("Ctrl+Shift+O")
            click(CLOSE_LABEL)
            onNodeWithText("Ctrl+Shift+O").assertDoesNotExist()
            onNodeWithText(START_LANGUAGES_TITLE).assertExists()
        }

    @Test
    fun aKeyOfAnotherAlphabetIsFoundByItsPlace() {
        // What AWT reports for the key, and the key of the English layout; measured on Windows.
        val cases =
            listOf(
                0x1000431 to ',', // Russian б
                0x10005ea to ',', // Hebrew ת
                0x1000449 to 'O', // Russian щ
                0x10005dd to 'O', // Hebrew ם
                0x100044b to 'S', // Russian ы
                0x10005d3 to 'S', // Hebrew ד
                0x10000e9 to null, // French é
                0x2c to null,
            )

        for ((code, expected) in cases) {
            assertEquals(expected, latinKeyOf(code), code.toString(radix = 16))
        }
    }
}
