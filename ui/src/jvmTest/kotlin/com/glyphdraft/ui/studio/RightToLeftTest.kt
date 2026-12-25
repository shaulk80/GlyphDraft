package com.glyphdraft.ui.studio

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import com.glyphdraft.ui.App
import com.glyphdraft.ui.FakePlayer
import com.glyphdraft.ui.WAIT_MILLIS
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.divider_source_text
import com.glyphdraft.ui.resources.menu_edit
import com.glyphdraft.ui.resources.menu_file
import com.glyphdraft.ui.resources.menu_state_open
import com.glyphdraft.ui.resources.paste
import com.glyphdraft.ui.resources.picture_of
import com.glyphdraft.ui.resources.player_back
import com.glyphdraft.ui.resources.player_forward
import com.glyphdraft.ui.resources.settings_title
import com.glyphdraft.ui.resources.text_title
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.InputKind
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val HEBREW = "he"
private val languages = listOf("en", "ru", HEBREW)

/** The window in a language that is written from right to left: what changes its side, and what must not. */
@OptIn(ExperimentalTestApi::class)
internal class RightToLeftTest : StudioTest() {
    private val systemLocale = Locale.getDefault()

    @AfterTest
    fun restore() = Locale.setDefault(systemLocale)

    /** The words of the language that shows now. */
    private fun shown(text: StringResource, vararg values: Any): String = runBlocking { getString(text, *values) }

    private fun ComposeUiTest.showIn(language: String, player: FakePlayer? = null, system: LayoutDirection = LayoutDirection.Ltr): AppController {
        val controller = controller()
        controller.setAppLanguage(language)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides system) {
                App(controller, "test", previews = TwoColours(), player = player)
            }
        }
        waitForIdle()
        return controller
    }

    private fun SemanticsNodeInteraction.x(): Float = fetchSemanticsNode().boundsInRoot.center.x

    private fun ComposeUiTest.divider() = onNode(hasContentDescription(shown(Res.string.divider_source_text)))

    /** Whether the source is on the left of the text, and Settings on the right end of the bar above them. */
    private fun ComposeUiTest.goesFromLeftToRight(): Boolean {
        val text = onNode(hasText(shown(Res.string.text_title)) and isHeading()).x()
        val settings = onNodeWithText(shown(Res.string.settings_title)).x()
        val divider = divider().x()
        assertEquals(divider < text, divider < settings)
        return divider < text
    }

    @Test
    fun theLanguageOfTheAppGivesTheDirectionWhateverTheSystemHas() {
        for (system in LayoutDirection.entries) {
            for (language in languages) {
                runComposeUiTest {
                    showIn(language, system = system)

                    assertEquals(language != HEBREW, goesFromLeftToRight(), "$language in a system from $system")
                }
            }
        }
    }

    @Test
    fun theDividerGoesWhereTheMouseAndTheArrowKeysPointTo() {
        for (language in languages) {
            runComposeUiTest {
                showIn(language)
                val start = divider().x()

                divider().performMouseInput {
                    moveTo(center)
                    press()
                    moveBy(Offset(-40f, 0f))
                    release()
                }
                waitForIdle()
                val dragged = divider().x()
                assertTrue(dragged < start - 20f, "$language: dragged from $start to $dragged")

                divider().requestFocus()
                press(Key.DirectionRight)
                assertTrue(divider().x() > dragged, "$language: moved from $dragged to ${divider().x()}")
            }
        }
    }

    @Test
    fun theArrowKeysOpenTheMenuOnTheirSide() {
        val towardsEdit = mapOf("en" to Key.DirectionRight, "ru" to Key.DirectionRight, HEBREW to Key.DirectionLeft)
        for ((language, key) in towardsEdit) {
            runComposeUiTest {
                showIn(language)
                press(Key.F10)
                assertOpen(Res.string.menu_file)

                press(key)
                assertOpen(Res.string.menu_edit)
            }
        }
    }

    private fun ComposeUiTest.assertOpen(menu: StringResource) {
        val isMenu = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList)
        onNode(hasText(shown(menu)) and isMenu and hasStateDescription(shown(Res.string.menu_state_open))).assertExists()
    }

    @Test
    fun thePictureAndTheTimelineKeepTheirDirection() {
        for (language in languages) {
            runComposeUiTest {
                val controller = showIn(language, FakePlayer())
                controller.pickImage()
                val picture = shown(Res.string.picture_of, "scan.png")
                waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasContentDescription(picture)).fetchSemanticsNodes().isNotEmpty() }
                val pixels = onNodeWithContentDescription(picture).captureToImage().toPixelMap()
                assertEquals(Color.Red, pixels[pixels.width * 4 / 10, pixels.height / 2], language)

                controller.chooseInput(InputKind.Audio)
                controller.pickAudio()
                waitForIdle()
                val back = onNodeWithContentDescription(shown(Res.string.player_back)).x()
                val forward = onNodeWithContentDescription(shown(Res.string.player_forward)).x()
                assertTrue(back < forward, language)
                assertTrue(onNodeWithText("0:00").x() < onNodeWithText("2:05").x(), language)
            }
        }
    }

    /** The invisible marks around the name keep "1_scan.png" from showing as "scan.png_1" between Hebrew words. */
    @Test
    fun aFileNameIsSetApartOnlyInARightToLeftSentence() {
        for (language in languages) {
            runComposeUiTest {
                showIn(language).pickImage()
                waitForIdle()

                val name = if (language == HEBREW) "\u2068scan.png\u2069" else "scan.png"
                onNode(hasText("$name (", substring = true)).assertExists()
            }
        }
    }

    @Test
    fun theMenuOfATextFieldFollowsTheLanguage() =
        runComposeUiTest {
            val controller = showIn("en")
            for (language in languages) {
                controller.setAppLanguage(language)
                waitForIdle()
                onNode(hasSetTextAction()).performTextInput("words ")
                onNode(hasSetTextAction()).performMouseInput { rightClick(Offset(5f, 5f)) }
                waitForIdle()

                onNodeWithText(shown(Res.string.paste)).assertExists()
                press(Key.Escape)
            }
        }
}
