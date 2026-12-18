package com.glyphdraft.ui.state

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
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
            assertNull(controller.state.value.session.image?.input)
        }

    private fun AppController.takeAndUse(photo: ImageInput) {
        openCamera()
        photoTaken(photo)
        usePhoto()
    }

    /** Reads a photo taken with the camera; the engine doubts the reading when [doubted] is set. */
    private fun TestScope.readPhoto(controller: AppController, doubted: Boolean) {
        engine.outcome = Outcome.Success(RecognitionResult(", . 4", Language.English, detected = true, lowQuality = doubted))
        controller.takeAndUse(shot)
        controller.recognize()
        advanceUntilIdle()
    }

    @Test
    fun aPhotoIsShownOnTheCameraScreenUntilItIsUsed() =
        runTest {
            val controller = controller()
            controller.openCamera()

            controller.photoTaken(shot)

            assertEquals(Screen.Camera, controller.state.value.screen)
            assertEquals(shot, controller.state.value.shot)
            assertNull(controller.state.value.session.image?.input)
        }

    @Test
    fun aUsedPhotoBecomesTheImageToReadAndClosesTheCamera() =
        runTest {
            val controller = controller()
            controller.pickImage()
            advanceUntilIdle()
            controller.recognize()
            advanceUntilIdle()
            controller.back()

            controller.takeAndUse(shot)

            val state = controller.state.value
            assertEquals(Screen.Home, state.screen)
            assertEquals(shot, state.session.image?.input)
            assertNull(state.shot)
            assertNotNull(state.session.result, "the text of the other image stays until this one is read")
            assertEquals(false, state.session.textIsOfSource)
            assertEquals(true, state.canRecognize)
        }

    @Test
    fun retakeAndBackDropThePhotoAndStayOnTheCamera() =
        runTest {
            val controller = controller()
            controller.openCamera()

            for (drop in listOf(controller::retakePhoto, controller::back, controller::handleBack)) {
                controller.photoTaken(shot)

                drop()

                assertEquals(Screen.Camera, controller.state.value.screen)
                assertNull(controller.state.value.shot)
                assertNull(controller.state.value.session.image?.input)
            }
        }

    @Test
    fun aPhotoIsReadLikeAPickedImage() =
        runTest {
            val controller = controller()
            controller.takeAndUse(shot)

            controller.recognize()
            advanceUntilIdle()

            assertEquals(Screen.Result, controller.state.value.screen)
            assertNotNull(controller.state.value.session.result)
        }

    @Test
    fun aDoubtedPhotoCanBeTakenAgainFromTheResult() =
        runTest {
            val controller = controller()
            readPhoto(controller, doubted = true)

            assertEquals(true, controller.state.value.canRetake)
            controller.openCamera()
            assertEquals(Screen.Camera, controller.state.value.screen)

            // Back keeps the reading that was there.
            controller.back()
            assertEquals(Screen.Result, controller.state.value.screen)
            assertNotNull(controller.state.value.session.result)

            controller.takeAndUse(ImageInput("again.jpg", byteArrayOf(9)))

            assertEquals(listOf(Screen.Home), controller.state.value.backStack)
            assertEquals("again.jpg", controller.state.value.session.image?.name)
            assertEquals(false, controller.state.value.canRetake, "the doubted text is not of this photo")
        }

    @Test
    fun aTrustedPhotoOrADoubtedPickedImageOffersNoRetake() =
        runTest {
            val controller = controller()
            readPhoto(controller, doubted = false)
            assertEquals(false, controller.state.value.canRetake)
            controller.openCamera()
            assertEquals(Screen.Result, controller.state.value.screen)

            controller.back()
            engine.outcome = Outcome.Success(RecognitionResult(", . 4", Language.English, detected = true, lowQuality = true))
            controller.pickImage()
            advanceUntilIdle()
            controller.recognize()
            advanceUntilIdle()

            assertEquals(false, controller.state.value.canRetake)
            controller.openCamera()
            assertEquals(Screen.Result, controller.state.value.screen)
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
            controller.usePhoto()
            controller.cameraFailed("late")

            assertNull(controller.state.value.shot)
            assertNull(controller.state.value.session.image?.input)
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
