package com.glyphdraft.ui.state

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.stub.StubModelCatalog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private val shot = ImageInput("shot.jpg", byteArrayOf(7, 8))

@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerCameraTest {
    private val picker = FakePicker()
    private val engine = FakeEngine()
    private val catalog = StubModelCatalog()
    private val installer = FakeInstaller { catalog }

    private fun TestScope.controller(offersCamera: Boolean = true) =
        AppController(
            this,
            engine,
            FakeTranslator(),
            picker,
            FakeSaver(),
            catalog,
            installer,
            FakeSettingsStore(),
            offersCamera = offersCamera,
        )

    @Test
    fun anAppWithoutACameraDoesNotOpenIt() =
        runTest {
            val controller = controller(offersCamera = false)

            controller.openCamera()

            assertEquals(false, controller.state.value.offersCamera)
            assertEquals(Screen.Home, controller.state.value.screen)
        }

    @Test
    fun openingTheCameraShowsItsScreenAndBackClosesIt() =
        runTest {
            val controller = controller()

            controller.openCamera()

            assertEquals(Screen.Camera, controller.state.value.screen)
            assertEquals(true, controller.state.value.handlesBack)

            controller.handleBack()

            assertEquals(Screen.Home, controller.state.value.screen)
            assertNull(controller.state.value.image)
        }

    @Test
    fun aPhotoBecomesTheImageToReadAndClosesTheCamera() =
        runTest {
            val controller = controller()
            controller.pickImage()
            advanceUntilIdle()
            controller.recognize()
            advanceUntilIdle()
            controller.back()
            controller.openCamera()

            controller.photoTaken(shot)

            val state = controller.state.value
            assertEquals(Screen.Home, state.screen)
            assertEquals(shot, state.image)
            assertNull(state.result)
            assertEquals(true, state.canRecognize)
        }

    @Test
    fun aPhotoIsReadLikeAPickedImage() =
        runTest {
            val controller = controller()
            controller.openCamera()
            controller.photoTaken(shot)

            controller.recognize()
            advanceUntilIdle()

            assertEquals(Screen.Result, controller.state.value.screen)
            assertNotNull(controller.state.value.result)
        }

    @Test
    fun aFailedCameraClosesAndTellsTheUser() =
        runTest {
            val controller = controller()
            controller.openCamera()

            controller.cameraFailed("The camera did not start.")

            assertEquals(Screen.Home, controller.state.value.screen)
            assertEquals(Notice("The camera did not start.", isError = true), controller.state.value.notice)
        }

    @Test
    fun aPhotoOrAFailureOutsideTheCameraScreenIsIgnored() =
        runTest {
            val controller = controller()

            controller.photoTaken(shot)
            controller.cameraFailed("late")

            assertNull(controller.state.value.image)
            assertNull(controller.state.value.notice)
        }

    @Test
    fun theCameraDoesNotOpenFromAnotherScreen() =
        runTest {
            val controller = controller()
            controller.openSettings()

            controller.openCamera()

            assertEquals(Screen.Settings, controller.state.value.screen)
        }

    @Test
    fun theCameraDoesNotOpenWhileTheAppIsBusy() =
        runTest {
            val controller = controller()
            controller.pickImage()
            advanceUntilIdle()
            val gate = CompletableDeferred<Unit>()
            engine.gate = gate
            controller.recognize()
            runCurrent()

            controller.openCamera()

            assertEquals(Screen.Home, controller.state.value.screen)
            assertEquals(Activity.Recognizing, controller.state.value.activity)

            gate.complete(Unit)
            advanceUntilIdle()
        }
}
