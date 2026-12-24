package com.glyphdraft.ui.studio

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.core.Problem
import com.glyphdraft.ui.AUDIO_CHOICE
import com.glyphdraft.ui.BACK_LABEL
import com.glyphdraft.ui.FORWARD_LABEL
import com.glyphdraft.ui.FakePlayer
import com.glyphdraft.ui.IMAGE_CHOICE
import com.glyphdraft.ui.OPEN_AUDIO_LABEL
import com.glyphdraft.ui.PAUSE_LABEL
import com.glyphdraft.ui.PLAY_ITEM
import com.glyphdraft.ui.PLAY_LABEL
import com.glyphdraft.ui.POSITION_LABEL
import com.glyphdraft.ui.START_LANGUAGES_TITLE
import com.glyphdraft.ui.WAIT_MILLIS
import com.glyphdraft.ui.click
import com.glyphdraft.ui.waitForText
import kotlinx.coroutines.flow.update
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The audio player in the source pane: its buttons, its slider, the menu item and the keys. */
@OptIn(ExperimentalTestApi::class)
internal class PlayerTest : StudioTest() {
    private val player = FakePlayer()
    private val position: Duration get() = player.state.value.position
    private val isPlaying: Boolean get() = player.state.value.isPlaying

    private fun ComposeUiTest.openTalk(player: FakePlayer = this@PlayerTest.player) {
        showStudio(player = player)
        click(AUDIO_CHOICE)
        click(OPEN_AUDIO_LABEL)
        waitForText("talk.wav (1.0 MB)")
    }

    private fun ComposeUiTest.waitForButton(label: String) {
        waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasContentDescription(label)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun theButtonTheMenuAndTheKeysPlayAndPause() =
        runComposeUiTest {
            openTalk()
            waitForText("2:05")
            onNodeWithText("0:00").assertExists()
            onNodeWithContentDescription(PLAY_LABEL).performClick()
            waitForButton(PAUSE_LABEL)
            assertTrue(isPlaying)

            player.state.update { it.copy(position = 12.seconds) }
            waitForText("0:12")
            menu("Action", PLAY_ITEM)
            waitForButton(PLAY_LABEL)
            // Also while a text is written.
            editor().performTextInput("one")
            pressWithCtrl(Key.P)
            assertTrue(isPlaying)
            editor().performTextInput("two")
            pressWithCtrl(Key.P)
            assertFalse(isPlaying)
        }

    @Test
    fun theStepsAndTheSliderMoveWithinTheFile() =
        runComposeUiTest {
            openTalk()
            waitForText("2:05")
            repeat(2) { onNodeWithContentDescription(FORWARD_LABEL).performClick() }
            waitForText("0:20")
            assertEquals(20.seconds, position)
            repeat(3) { onNodeWithContentDescription(BACK_LABEL).performClick() }
            waitForText("0:00")
            assertEquals(Duration.ZERO, position)

            onNodeWithContentDescription(POSITION_LABEL).performSemanticsAction(SemanticsActions.SetProgress) { it(0.8f) }
            waitForText("1:40")
            repeat(3) { onNodeWithContentDescription(FORWARD_LABEL).performClick() }
            assertEquals(125.seconds, position)
        }

    @Test
    fun spaceAndTheArrowsWorkWhateverPartOfThePlayerWasUsedLast() =
        runComposeUiTest {
            openTalk()
            waitForText("2:05")
            val uses =
                listOf<() -> Unit>(
                    { onNodeWithContentDescription(FORWARD_LABEL).performClick() },
                    { onNodeWithContentDescription(BACK_LABEL).performClick() },
                    { onNodeWithContentDescription(POSITION_LABEL).performClick() },
                    // Beside the buttons.
                    { onNodeWithText("2:05").performClick() },
                )

            for ((index, use) in uses.withIndex()) {
                use()
                waitForIdle()
                player.seekTo(60.seconds)
                waitForText("1:00")
                press(Key.Spacebar)
                assertTrue(isPlaying, "use $index")
                press(Key.DirectionRight)
                press(Key.DirectionRight)
                assertEquals(80.seconds, position, "use $index")
                press(Key.DirectionLeft)
                assertEquals(70.seconds, position, "use $index")
                press(Key.Spacebar)
                assertFalse(isPlaying, "use $index")
            }
        }

    @Test
    fun theKeysOfThePlayerDoNothingInTheText() =
        runComposeUiTest {
            openTalk()
            waitForText("2:05")
            player.seekTo(60.seconds)
            editor().performTextInput("one")
            press(Key.Spacebar)
            press(Key.DirectionLeft)
            press(Key.DirectionRight)
            assertFalse(isPlaying)
            assertEquals(60.seconds, position)
        }

    @Test
    fun theSoundJumpsWhenTheSliderIsLetGo() =
        runComposeUiTest {
            openTalk()
            waitForText("2:05")
            val slider = onNodeWithContentDescription(POSITION_LABEL)
            slider.performMouseInput {
                // The node begins a little before the slider.
                moveTo(Offset(width * 0.1f, height * 0.5f))
                press()
                moveTo(Offset(width * 0.25f, height * 0.5f))
                moveTo(center)
            }
            waitForIdle()
            // The time shows where it would go.
            onNodeWithText("0:00").assertDoesNotExist()
            assertEquals(Duration.ZERO, position)
            slider.performMouseInput { release() }
            waitForIdle()
            assertTrue(position in 55.seconds..70.seconds, "$position")
        }

    @Test
    fun itPausesWhereThereIsNoPlayerToSeeAndKeepsThePlace() =
        runComposeUiTest {
            openTalk()
            waitForText("2:05")
            val ways =
                listOf<Pair<() -> Unit, () -> Unit>>(
                    { click(IMAGE_CHOICE) } to { click(AUDIO_CHOICE) },
                    {
                        pressWithCtrl(Key.Comma)
                        waitForText(START_LANGUAGES_TITLE)
                    } to { press(Key.Escape) },
                )
            player.seekTo(30.seconds)
            for ((leave, comeBack) in ways) {
                pressWithCtrl(Key.P)
                assertTrue(isPlaying)
                leave()
                waitForIdle()
                assertFalse(isPlaying)
                pressWithCtrl(Key.P)
                assertFalse(isPlaying)
                comeBack()
                waitForText("0:30")
            }
            assertEquals(listOf("talk.wav"), player.loaded)
        }

    @Test
    fun whatCannotBePlayedSaysWhy() =
        runComposeUiTest {
            openTalk(FakePlayer(refusal = "This file has no sound."))
            waitForText("This file has no sound.")
            onNodeWithContentDescription(PLAY_LABEL).assertDoesNotExist()
            openMenu("Action")
            menuItem(PLAY_ITEM).assertIsNotEnabled()
        }

    @Test
    fun aPlayThatFailsSaysWhyUnderTheButtons() =
        runComposeUiTest {
            openTalk()
            waitForText("2:05")
            player.state.update { it.copy(problem = Problem.Other("No sound output.")) }
            waitForText("No sound output.")
            onNodeWithContentDescription(PLAY_LABEL).performClick()
            waitForButton(PAUSE_LABEL)
            onNodeWithText("No sound output.").assertDoesNotExist()
        }
}
