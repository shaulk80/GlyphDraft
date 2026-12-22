package com.glyphdraft.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.core.stub.StubModelInstaller
import com.glyphdraft.core.stub.StubTranslator
import com.glyphdraft.ui.phone.CHOOSE_AUDIO_LABEL
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.FakeEngine
import com.glyphdraft.ui.state.FakeSaver
import com.glyphdraft.ui.state.SpeechInput
import com.glyphdraft.ui.state.WorkTab
import com.glyphdraft.ui.studio.HearsForever
import com.glyphdraft.ui.studio.PicksScan
import com.glyphdraft.ui.studio.PicksTalk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** The player of the chosen audio in the Source tab of the phone. */
@OptIn(ExperimentalTestApi::class)
class PhonePlayerTest {
    private val catalog = StubModelCatalog()
    private val player = FakePlayer()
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
            speech = SpeechInput(PicksTalk(), HearsForever()),
        )

    @Test
    fun theChosenAudioPlaysOnInTheOtherTabsAndPausesInSettings() =
        runSkikoComposeUiTest(size = Size(380f, 640f)) {
            setContent { App(controller, "test", player = player) }
            click(AUDIO_CHOICE)
            click(CHOOSE_AUDIO_LABEL)
            waitForText("2:05")
            onNodeWithContentDescription(FORWARD_LABEL).performScrollTo().performClick()
            onNodeWithContentDescription(PLAY_LABEL).performScrollTo().performClick()
            waitForText("0:10")
            assertTrue(player.state.value.isPlaying)

            openTab(WorkTab.Text)
            waitForIdle()
            assertTrue(player.state.value.isPlaying)

            clickSettings()
            waitForIdle()
            assertFalse(player.state.value.isPlaying)
            backHome()
            openTab(WorkTab.Source)
            waitForText("0:10")
            assertEquals(10.seconds, player.state.value.position)
        }
}
