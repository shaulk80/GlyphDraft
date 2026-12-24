package com.glyphdraft.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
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
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.PackName
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.ServiceFact
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.TextSaver
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.core.stub.StubModelInstaller
import com.glyphdraft.core.stub.StubOcrEngine
import com.glyphdraft.core.stub.StubTranslator
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.heard_online
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.KeyStatus
import com.glyphdraft.ui.state.SettingsPage
import com.glyphdraft.ui.state.SpeechInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.test.Test
import kotlin.test.assertEquals

private val serviceInfo =
    OnlineRecognizer(
        "fake-speech", "Fake hearing", ServiceFact.GoogleSpeechPrice, "https://example.test/terms", ServiceFact.GoogleGetsAudio,
        conditions = listOf(ServiceFact.GoogleAudience),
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
    private val speechPack = ModelPack("speech-base", PackName.SmallerSpeech, Language.Supported.toSet(), 1, kind = PackKind.Speech)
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

            openSettings(SettingsPage.Speech)
            onNodeWithText(english(serviceInfo.dataUse)).assertDoesNotExist()
            click(onlineLabel(serviceInfo.name))
            waitForText(leavesDeviceNote(OnlineStep.Speech, serviceInfo.name))
            // The service has conditions, so they show without unfolding anything (decision 0050).
            onNodeWithText(english(serviceInfo.dataUse)).assertExists()
            onNodeWithText(english(serviceInfo.conditions.single())).assertExists()
            click(ENTER_KEY_LABEL)
            enterKey(serviceInfo.name)
            waitForText(keyLine(KeyStatus.Stored, listOf(OnlineStep.Speech)))
            backHome()

            click(AUDIO_CHOICE)
            click(CHOOSE_AUDIO_LABEL)
            waitForText("talk.wav", substring = true)
            onNodeWithText("Sends the audio to ${serviceInfo.name}").assertExists()
            openOptions()
            waitForText("Leaves this device: the audio to ${serviceInfo.name}.")
            onNodeWithText(DETECTION_NOTE).assertDoesNotExist()

            click(RECOGNIZE_LABEL)
            waitForText(consentTitle(serviceInfo.name))
            onNodeWithText(english(serviceInfo.note)).assertExists()
            onNodeWithText(english(serviceInfo.conditions.single())).assertExists()
            click("Cancel")
            waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(consentTitle(serviceInfo.name))).fetchSemanticsNodes().isEmpty() }
            assertEquals(0, online.calls)

            click(RECOGNIZE_LABEL)
            waitForText(consentTitle(serviceInfo.name))
            click("Send")
            waitForText("Heard there.")
            onNodeWithText(english(Res.string.heard_online, serviceInfo.name)).assertExists()
            assertEquals(1, online.calls)

            // Back on the device: the language line says so again, and the service gets nothing more.
            openSettings(SettingsPage.Speech)
            click(ON_DEVICE_LABEL)
            backHome()
            onNodeWithText(ON_DEVICE_LABEL).assertExists()
            assertEquals(1, online.calls)
            assertEquals(0, onDevice.calls)
        }
}
