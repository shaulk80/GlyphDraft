package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.stub.StubModelCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** The chosen image turned by the user. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerTurnTest {
    private val catalog = StubModelCatalog(installed = StubModelCatalog.defaultPacks().map { it.id }.toSet())
    private val doubted = RecognitionResult("xq zzv", Language.English, detected = true, lowQuality = true)
    private val engine = FakeEngine(Outcome.Success(doubted))

    private fun TestScope.controller() =
        AppController(
            this,
            engine,
            FakeTranslator(),
            FakePicker(),
            FakeSaver(),
            catalog,
            FakeInstaller { catalog },
            FakeSettingsStore(),
            speech = SpeechInput(FakeAudioPicker(), FakeRecognizer()),
            layout = AppLayout.Pc,
        )

    private fun TestScope.open(controller: AppController, source: Source) {
        controller.takeFile { Outcome.Success(source) }
        advanceUntilIdle()
    }

    private val AppController.turns: Int? get() = state.value.session.image?.input?.quarterTurns

    @Test
    fun theImageIsReadAsItWasTurnedAndAfterFourTurnsAsItWas() =
        runTest {
            val controller = controller()
            open(controller, Source.Image(photo))
            val read = mutableListOf<Int?>()

            repeat(5) {
                controller.recognize()
                advanceUntilIdle()
                read += engine.lastImage?.quarterTurns
                controller.turnImage()
            }

            assertEquals(listOf<Int?>(0, 1, 2, 3, 0), read)
        }

    @Test
    fun theTextStaysAndCanStillBeReadAgainFromItsHint() =
        runTest {
            val controller = controller()
            open(controller, Source.Image(photo))
            controller.recognize()
            advanceUntilIdle()

            controller.turnImage()

            val session = controller.state.value.session
            assertEquals("xq zzv", session.working)
            assertEquals(true, session.textIsOfSource)
            assertEquals(doubted, session.doubtedReading)
        }

    @Test
    fun nothingTurnsWhileTheImageIsReadAndWhenAudioIsTheInput() =
        runTest {
            val controller = controller()
            controller.turnImage()
            assertEquals(null, controller.turns)

            open(controller, Source.Image(photo))
            engine.gate = CompletableDeferred()
            controller.recognize()
            runCurrent()
            controller.turnImage()
            assertEquals(0, controller.turns)
            engine.gate?.complete(Unit)
            advanceUntilIdle()

            controller.chooseInput(InputKind.Audio)
            controller.turnImage()
            assertEquals(0, controller.turns)
        }
}
