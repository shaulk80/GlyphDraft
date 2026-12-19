package com.glyphdraft.ui.state

import com.glyphdraft.core.Outcome
import com.glyphdraft.core.stub.StubModelCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** A file that was dropped on the window. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerTakeFileTest {
    private val image = Source.Image(photo)
    private val audio = Source.Audio(talk)
    private val catalog = StubModelCatalog()

    private fun TestScope.controller() =
        AppController(
            this,
            FakeEngine(),
            FakeTranslator(),
            FakePicker(),
            FakeSaver(),
            catalog,
            FakeInstaller { catalog },
            FakeSettingsStore(),
            speech = SpeechInput(FakeAudioPicker(), FakeRecognizer()),
            layout = AppLayout.Pc,
        )

    @Test
    fun aTakenFileIsReadNextAndTheTextAndTheOtherFileStay() =
        runTest {
            val controller = controller()
            controller.edits.edit("My own words.")

            controller.takeFile { Outcome.Success(image) }
            advanceUntilIdle()
            controller.takeFile { Outcome.Success(audio) }
            advanceUntilIdle()

            val session = controller.state.value.session
            assertEquals(InputKind.Audio, session.inputKind)
            assertEquals(audio, session.source)
            assertEquals(image, session.image)
            assertEquals("My own words.", session.working)
        }

    @Test
    fun aFileThatCannotBeOpenedIsAnErrorAndChangesNothing() =
        runTest {
            val controller = controller()

            controller.takeFile { Outcome.Failure("Cannot open notes.pdf.") }
            advanceUntilIdle()

            assertEquals(Notice("Cannot open notes.pdf.", isError = true), controller.state.value.notice)
            assertNull(controller.state.value.session.source)
        }

    @Test
    fun noFileIsTakenInSettingsOrWhileAnotherOneIsOpened() =
        runTest {
            val controller = controller()
            controller.openSettings()
            controller.takeFile { Outcome.Success(image) }
            advanceUntilIdle()
            assertNull(controller.state.value.session.source)

            controller.back()
            val gate = CompletableDeferred<Outcome<Source>>()
            controller.takeFile { gate.await() }
            runCurrent()
            controller.takeFile { Outcome.Success(audio) }
            gate.complete(Outcome.Success(image))
            advanceUntilIdle()

            assertEquals(image, controller.state.value.session.source)
        }
}
