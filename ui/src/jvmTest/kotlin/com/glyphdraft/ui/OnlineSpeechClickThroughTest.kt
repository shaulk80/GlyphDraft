package com.glyphdraft.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioPicker
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImagePicker
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineRecognition
import com.glyphdraft.core.OnlineRecognitionProvider
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.TextSaver
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.core.stub.StubModelInstaller
import com.glyphdraft.core.stub.StubOcrEngine
import com.glyphdraft.core.stub.StubTranslator
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.KeyStatus
import com.glyphdraft.ui.state.SpeechInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.test.Test
import kotlin.test.assertEquals

private val serviceInfo =
    OnlineRecognizer(
        "fake-speech", "Fake hearing", "Costs nothing.", "https://example.test/terms", "The audio goes to a fake.",
        conditions = listOf("Only for people who test."),
    )

private class NoImage : ImagePicker {
    override suspend fun pick(): Outcome<ImageInput?> = Outcome.Success(null)
}

private class SaveCancelled : TextSaver {
    override suspend fun save(suggestedName: String, text: String): Outcome<Boolean> = Outcome.Success(false)
}

private class TalkPicked : AudioPicker {
    override suspend fun pick(): Outcome<AudioInput?> =
        Outcome.Success(AudioInput("talk.wav", 3_000_000) { Outcome.Failure("never opened") })
}

/** Answers with [text]; counts its calls. */
private class HeardText(private val text: String) : SpeechRecognizer {
    var calls = 0

    override suspend fun recognize(
        audio: AudioInput,
        languageHint: Language?,
        model: String?,
        onProgress: (SpeechProgress) -> Unit,
    ): Outcome<RecognitionResult> {
        calls++
        return Outcome.Success(RecognitionResult(text, Language.English, detected = true))
    }
}

/** The way the owner clicks through online speech: choose a service, read what it means, enter the key, agree once. */
@OptIn(ExperimentalTestApi::class)
class OnlineSpeechClickThroughTest {
    private val onDevice = HeardText("Heard here.")
    private val online = HeardText("Heard there.")

    /** No speech model is installed: online speech must not ask for one. */
    private val speechPack = ModelPack("speech-base", "Speech", Language.Supported.toSet(), 1, kind = PackKind.Speech)
    private val catalog =
        StubModelCatalog(StubModelCatalog.defaultPacks() + speechPack, StubModelCatalog.defaultPacks().map { it.id }.toSet())
    private val controller =
        AppController(
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            StubOcrEngine(latencyMillis = 0),
            StubTranslator(latencyMillis = 0),
            NoImage(),
            SaveCancelled(),
            catalog,
            StubModelInstaller(catalog, steps = 2, stepMillis = 0),
            InMemorySettingsStore(),
            speech = SpeechInput(TalkPicked(), onDevice, OnlineRecognition(listOf(OnlineRecognitionProvider(serviceInfo, online)))),
        )

    @Test
    fun chooseAServiceAgreeOnceAndSeeWhereTheAudioWent() =
        runComposeUiTest {
            setContent { App(controller, "test") }

            click("Settings")
            waitForText(SPEECH_SECTION_TITLE)
            onNodeWithText(serviceInfo.dataUse).assertDoesNotExist()
            click(onlineSpeechLabel(serviceInfo))
            waitForText(audioLeavesDeviceNote(serviceInfo))
            onNodeWithText(serviceInfo.dataUse).assertExists()
            onNodeWithText(serviceInfo.conditions.single()).assertExists()
            waitForText(keyLine(KeyStatus.Missing, ONLINE_SPEECH_USE))
            onNodeWithText(serviceInfo.keyed().fieldLabel).performScrollTo().performTextInput("secret-key")
            onNodeWithText("Save key").performScrollTo()
            click("Save key")
            waitForText(keyLine(KeyStatus.Stored, ONLINE_SPEECH_USE))
            click("← Back")

            click(AUDIO_CHOICE)
            click("Choose audio file…")
            waitForText("talk.wav", substring = true)
            onNodeWithText(audioLeavesDeviceNote(serviceInfo)).assertExists()
            onNodeWithText(AUDIO_STAYS_NOTE).assertDoesNotExist()
            onNodeWithText(DETECTION_NOTE).assertDoesNotExist()

            click("Recognize speech")
            waitForText(recognitionConsentTitle(serviceInfo))
            onNodeWithText(serviceInfo.note).assertExists()
            onNodeWithText(serviceInfo.conditions.single()).assertExists()
            click("Cancel")
            waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(recognitionConsentTitle(serviceInfo))).fetchSemanticsNodes().isEmpty() }
            assertEquals(0, online.calls)

            click("Recognize speech")
            waitForText(recognitionConsentTitle(serviceInfo))
            click("Send")
            waitForText("Heard there.")
            onNodeWithText(heardOnlineLine(serviceInfo.name)).assertExists()
            assertEquals(1, online.calls)

            // Back on the device: the notes say so again, and the service gets nothing more.
            click("← Back")
            click("Settings")
            click(HEAR_ON_DEVICE_LABEL)
            click("← Back")
            onNodeWithText(AUDIO_STAYS_NOTE).assertExists()
            onNodeWithText(audioLeavesDeviceNote(serviceInfo)).assertDoesNotExist()
            assertEquals(1, online.calls)
            assertEquals(0, onDevice.calls)
        }
}
