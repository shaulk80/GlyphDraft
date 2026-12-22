package com.glyphdraft.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.core.stub.StubModelInstaller
import com.glyphdraft.core.stub.StubTranslator
import com.glyphdraft.ui.phone.TAKE_PHOTO_LABEL
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.FakeEngine
import com.glyphdraft.ui.state.FakePicker
import com.glyphdraft.ui.state.FakeSaver
import com.glyphdraft.ui.studio.RECOGNIZE_LABEL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.test.Test

private val photo = ImageInput("shot.jpg", byteArrayOf(7, 8))

/** Stands in for a camera: a shutter, a light switch that it keeps with `rememberSaveable`, and the photo as its name. */
private class FakeCamera : CameraHost {
    @Composable
    override fun Preview(onPhoto: (ImageInput) -> Unit, onFailed: (String) -> Unit) {
        var light by rememberSaveable { mutableStateOf(false) }
        Column {
            Button(onClick = { light = !light }) { Text(if (light) "Light on" else "Light off") }
            Button(onClick = { onPhoto(photo) }) { Text("Capture") }
        }
    }

    @Composable
    override fun Photo(photo: ImageInput, modifier: Modifier) {
        Text("picture of ${photo.name}", modifier)
    }
}

@OptIn(ExperimentalTestApi::class)
class CameraClickThroughTest {
    private val catalog = StubModelCatalog()
    private val doubted = RecognitionResult(", . 4", Language.English, detected = true, lowQuality = true)
    private val controller =
        AppController(
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            FakeEngine(Outcome.Success(doubted)),
            StubTranslator(latencyMillis = 0),
            FakePicker(),
            FakeSaver(),
            catalog,
            StubModelInstaller(catalog, steps = 2, stepMillis = 0),
            InMemorySettingsStore(),
            offersCamera = true,
        )

    @Test
    fun aPhotoIsLookedAtThenRetakenOrUsed() =
        runComposeUiTest {
            setContent { App(controller, "test", camera = FakeCamera()) }

            click(TAKE_PHOTO_LABEL)
            click("Light off")
            click("Capture")
            waitForText("picture of shot.jpg")
            waitForText(REVIEW_QUESTION)

            click("Retake")
            // The preview comes back as it was left.
            waitForText("Light on")
            click("Capture")
            click("Use photo")
            waitForText("shot.jpg (2 bytes)")

            // Another visit starts afresh.
            click(TAKE_PHOTO_LABEL)
            waitForText("Light off")
        }

    @Test
    fun aDoubtedPhotoOffersARetakeAboveItsText() =
        runComposeUiTest {
            setContent { App(controller, "test", camera = FakeCamera()) }

            click(TAKE_PHOTO_LABEL)
            click("Capture")
            click("Use photo")
            click(RECOGNIZE_LABEL)
            waitForText(RETAKE_NOTE)

            click(RETAKE_LABEL)

            waitForText("Capture")
        }
}
