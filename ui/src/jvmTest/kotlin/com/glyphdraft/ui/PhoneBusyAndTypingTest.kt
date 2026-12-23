package com.glyphdraft.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.TranslationDirection
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.core.stub.StubModelInstaller
import com.glyphdraft.core.stub.StubTranslator
import com.glyphdraft.ui.phone.DONE_LABEL
import com.glyphdraft.ui.state.Activity
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.FakeEngine
import com.glyphdraft.ui.state.FakeSaver
import com.glyphdraft.ui.studio.PageLines
import com.glyphdraft.ui.studio.PicksScan
import com.glyphdraft.ui.studio.TextPane
import com.glyphdraft.ui.studio.TranslationPane
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.test.Test

private const val OLD_WORDS = "my old words"

private val englishToGerman =
    ModelPack("mt-en-de", "English to German", emptySet(), 1L, TranslationDirection(Language.English, Language.German))

/** On a phone: what shows while a step runs, and the way out of typing. */
@OptIn(ExperimentalTestApi::class)
class PhoneBusyAndTypingTest {
    private val catalog =
        (StubModelCatalog.defaultPacks() + englishToGerman).let { packs -> StubModelCatalog(packs, packs.map { it.id }.toSet()) }
    private val controller =
        AppController(
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            FakeEngine(),
            StubTranslator(latencyMillis = 0),
            PicksScan(),
            FakeSaver(),
            catalog,
            StubModelInstaller(catalog, steps = 2, stepMillis = 0),
            InMemorySettingsStore(),
        )

    private val moving = hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)

    private fun translatedState(): AppState {
        controller.edits.edit(OLD_WORDS)
        controller.selectLanguage(Language.English)
        controller.selectTarget(Language.German)
        controller.translate()
        return controller.state.value
    }

    @Test
    fun whileAStepRunsThePaneThatItFillsShowsOnlyTheProgress() {
        val panes =
            listOf<Pair<Activity, @Composable (AppState) -> Unit>>(
                Activity.Recognizing to { TextPane(it, controller, PageLines(), Modifier) },
                Activity.Translating to { TranslationPane(it, controller, Modifier) },
            )
        val done = translatedState()
        val translated = checkNotNull(done.session.translation).text
        for ((activity, pane) in panes) {
            runSkikoComposeUiTest(size = Size(360f, 640f)) {
                setContent { pane(done.copy(activity = activity)) }

                onNode(moving).assertIsDisplayed()
                onNodeWithText(if (activity == Activity.Translating) translated else OLD_WORDS).assertDoesNotExist()
            }
        }
    }

    @Test
    fun whileTypingDoneLeavesTheTextAndTranslateTranslatesIt() {
        for (label in listOf(DONE_LABEL, TRANSLATE_LABEL)) {
            controller.edits.clear()
            controller.edits.edit(OLD_WORDS)
            controller.selectLanguage(Language.English)
            controller.selectTarget(Language.German)
            runSkikoComposeUiTest(size = Size(360f, 300f)) {
                setContent { TextPane(controller.state.value, controller, PageLines(), Modifier, typing = true) }
                onNode(hasSetTextAction()).performClick()

                click(label)

                onNode(hasSetTextAction()).assertIsNotFocused()
                waitForIdle()
                val translated = controller.state.value.session.translation != null
                check(translated == (label == TRANSLATE_LABEL)) { "$label: translated is $translated" }
            }
        }
    }
}
