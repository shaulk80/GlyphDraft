package com.glyphdraft.ui.studio

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.core.Language
import com.glyphdraft.core.Problem
import com.glyphdraft.ui.AUTO_DETECT_LABEL
import com.glyphdraft.ui.FakePlayer
import com.glyphdraft.ui.click
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.FakeAudioRecorder
import com.glyphdraft.ui.state.FakeAudioSaver
import com.glyphdraft.ui.state.FakeLiveRecognizer
import com.glyphdraft.ui.state.RecordingHost
import com.glyphdraft.ui.waitForText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.UnconfinedTestDispatcher

private const val RECORD_SPEECH = "Record speech"
private const val STOP_RECORDING = "Stop recording"
private const val NEWEST = "Newest words"

/** Recording on the screen of a computer, as the mock-up of M14 has it. The second reading never ends by itself. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
internal class RecordingStudioTest : StudioTest() {
    private val recorder = FakeAudioRecorder()
    private val live = FakeLiveRecognizer()
    private val audioSaver = FakeAudioSaver()
    override val recordingHost = RecordingHost(recorder, live, audioSaver) { "Recording 1.wav" }

    private fun ComposeUiTest.startRecording(player: FakePlayer? = null): AppController {
        val controller = showStudio(player = player)
        click("Audio")
        onNodeWithContentDescription(RECORD_SPEECH).performClick()
        waitForText("Recording: 0:00")
        return controller
    }

    private fun ComposeUiTest.write(text: String, language: Language? = Language.English, settled: Int = text.length) {
        live.write(text, language, settled)
        waitForIdle()
    }

    @Test
    fun theTextAppearsWhileOneSpeaksAndIsADraftAfterwards() =
        runComposeUiTest {
            showStudio()
            click("Audio")
            onNodeWithText("Choose the language spoken first: detecting it can fail, above all for Hebrew.").assertExists()
            pressWithCtrl(Key.R)
            waitForText("Speak. The text appears here", substring = true)
            onNodeWithText("Microphone: Headset").assertExists()
            recorder.pass { it.copy(duration = 62.seconds, loudness = 0.5f) }
            waitForText("Recording: 1:02")
            val loudness = SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(0.5f, 0f..1f))
            onNode(hasContentDescription("Loudness") and loudness).assertExists()

            write("good mourning to you", settled = 4)
            onNodeWithText("good mourning to you").assertExists()
            onNodeWithText("English, detected").assertExists()
            onNodeWithText("Draft").assertExists()
            onNodeWithContentDescription("Copy the whole text").performClick()
            waitForIdle()
            assertEquals("good mourning to you", clipboard.text)

            pressWithCtrl(Key.R)
            waitForText("The draft stays until the new text is there. Press Cancel to keep the draft and edit it.")
            onNodeWithText("Recording 1.wav (0.0 MB)").assertExists()
            click("Cancel")
            waitForText("Draft, written on this device while you spoke. Written down again, it may have fewer mistakes.")
            editor().performTextInput("Oh, ")
            onNodeWithText("Oh, good mourning to you").assertExists()
            onNodeWithText("Write it down again").assertIsEnabled()
            onNodeWithText("Not saved").assertExists()
            click("Save recording…")
            waitForText("Saved.")
            assertEquals(listOf("Recording 1.wav"), audioSaver.saved)
        }

    @Test
    fun nothingButTheLanguageCanBeChangedWhileRecording() =
        runComposeUiTest {
            val player = FakePlayer()
            startRecording(player)
            press(Key.Escape)
            assertNotNull(recorder.running)
            for (button in listOf("Open audio…", "Record", "Settings", "Translate", "Don't translate")) {
                onNode(hasText(button) and hasClick()).assertIsNotEnabled()
            }
            onNode(hasText(AUTO_DETECT_LABEL) and hasClick()).assertIsEnabled()
            openMenu("Action")
            menuItem("Cancel").assertIsNotEnabled()
            menuItem("Record or stop recording").performClick()
            waitForIdle()
            assertNull(recorder.running)
            assertEquals(listOf("Recording 1.wav"), player.loaded)
        }

    private fun hasClick() = SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)

    @Test
    fun theDetectedLanguageIsAQuestionWithTwoAnswers() {
        for ((answer, chosen) in mapOf("Yes" to "Russian, chosen", "Hebrew" to "Hebrew, chosen")) {
            runComposeUiTest {
                startRecording()
                write("Boker tov", Language.Russian)
                onNodeWithText("Are you speaking Russian?").assertExists()
                if (answer != "Yes") {
                    click("No, it is…")
                }
                click(answer)
                waitForText(chosen)
                onNodeWithText("Are you speaking Russian?").assertDoesNotExist()
            }
        }
    }

    /** What is wrong, as the recorder or the live recognizer tells it; the recording goes on in each case. */
    @Test
    fun aHintSaysWhatIsWrong() =
        runComposeUiTest {
            startRecording()
            val cases =
                listOf<Pair<String, () -> Unit>>(
                    "No sound comes from the microphone." to { recorder.pass { it.copy(isSilent = true) } },
                    "goes on with the smaller speech model" to
                        {
                            recorder.pass { it.copy(isSilent = false) }
                            live.change { it.copy(tookSmallerModel = true) }
                        },
                    "it is about 17 seconds behind" to { live.change { it.copy(isFarBehind = true, delay = 17.seconds) } },
                    "Live text has stopped because of an error." to { live.change { it.copy(problem = Problem.Other("gone")) } },
                )
            for ((hint, cause) in cases) {
                cause()
                waitForText(hint, substring = true)
                assertNotNull(recorder.running, hint)
            }
            for ((hint, _) in cases.dropLast(1)) {
                onNodeWithText(hint, substring = true).assertDoesNotExist()
            }
        }

    /** The effects run at once, as they may in the app: before the text was laid out for the first time. */
    @Test
    fun theLiveTextFollowsTheNewestWordsUntilOneScrollsUp() =
        runComposeUiTest(effectContext = UnconfinedTestDispatcher()) {
            startRecording()
            write("A few words.")
            onNodeWithText(NEWEST).assertDoesNotExist()
            var text = ""
            fun speak() {
                text += "One more sentence that fills a line of the pane and then another.\n".repeat(20)
                write(text)
            }
            val words = hasText("One more sentence", substring = true) and hasScrollAction()
            fun fromEnd(): Float = onNode(words).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].run { maxValue() - value() }

            repeat(3) {
                speak()
                assertEquals(0f, fromEnd())
            }
            onNodeWithText(NEWEST).assertDoesNotExist()

            onNode(words).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -500f) }
            waitForText(NEWEST)
            val away = fromEnd()
            assertTrue(away > 0f)
            speak()
            assertTrue(fromEnd() > away)

            click(NEWEST)
            assertEquals(0f, fromEnd())
            speak()
            assertEquals(0f, fromEnd())
            onNodeWithText(NEWEST).assertDoesNotExist()
        }

    @Test
    fun theTranslationSaysThatItComesAfterStop() =
        runComposeUiTest {
            val controller = showStudio()
            click("Audio")
            chooseGerman()
            onNodeWithContentDescription(RECORD_SPEECH).performClick()
            waitForText("The translation into German is made after Stop.")
            onNodeWithContentDescription(STOP_RECORDING).performClick()
            waitForIdle()
            assertTrue(controller.state.value.translatesAfter)
        }

    @Test
    fun closingWhileRecordingIsAsked() =
        runComposeUiTest {
            val controller = startRecording()
            fun close() = CoroutineScope(Dispatchers.Unconfined).async { controller.mayClose() }

            val stays = close()
            waitForText("Stop recording and close?")
            click("Go on recording")
            waitForIdle()
            assertFalse(stays.getCompleted())
            assertNotNull(recorder.running)

            val saves = close()
            waitForText("Stop recording and close?")
            onNodeWithText("Close without saving").assertExists()
            val isInDialog = hasText("Save recording…") and hasClick()
            onNode(isInDialog).performClick()
            waitForIdle()
            assertTrue(saves.getCompleted())
            assertEquals(listOf("Recording 1.wav"), audioSaver.saved)
        }

    @Test
    fun aRecordingThatWouldBeLostIsAskedAbout() =
        runComposeUiTest {
            startRecording()
            recorder.pass { it.copy(duration = 75.seconds) }
            pressWithCtrl(Key.R)
            click("Cancel")
            pressWithCtrl(Key.R)
            waitForText("Save the recording first?")
            onNodeWithText("Recording 1.wav (1:15) is not saved and would be deleted.").assertExists()
            click("Don't save")
            waitForText("Recording: 0:00")
            assertEquals(listOf("Recording 1.wav"), recorder.deleted)
        }
}
