package com.glyphdraft.engine

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.Translation
import com.glyphdraft.core.TranslationDirection
import com.glyphdraft.engine.models.ModelManifest
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.models.TranslationManifest
import com.glyphdraft.engine.ocr.AwtImageDecoder
import com.glyphdraft.engine.ocr.TestModels
import com.glyphdraft.engine.speech.JvmAudioDecoder
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The wiring the apps use: [OnDeviceEngine] over a models folder. */
class OnDeviceEngineTest {
    private val page = ImageInput("en-clean.png", File(TestModels.fixtures, "en-clean.png").readBytes())

    @Test
    fun anEmptyModelsFolderOffersEveryReadingSpeechAndTranslationPackAndInstallsNone() {
        val folder = Files.createTempDirectory("glyphdraft-engine")
        try {
            for (preferred in listOf(SpeechManifest.BASE, SpeechManifest.SMALL)) {
                OnDeviceEngine(folder, AwtImageDecoder(), JvmAudioDecoder(), preferred).use { engine ->
                    val speech = SpeechManifest.packsPreferring(preferred)
                    val expected = ModelManifest.packs + speech + SpeechManifest.voiceDetector + TranslationManifest.packs
                    assertEquals(expected.map { it.pack }, engine.catalog.packs, preferred)
                    assertTrue(engine.catalog.installedPackIds.value.isEmpty(), preferred)
                }
            }
        } finally {
            folder.toFile().deleteRecursively()
        }
    }

    @Test
    fun recognizingWithoutModelsIsAFailureThatSaysWhichAreMissing() {
        val folder = Files.createTempDirectory("glyphdraft-engine")
        try {
            OnDeviceEngine(folder, AwtImageDecoder(), JvmAudioDecoder()).use { engine ->
                for ((hint, problem) in listOf(null to ModelProblem.NoneInstalled, Language.English to ModelProblem.NotInstalled(Language.English))) {
                    val outcome = runBlocking { engine.engine.recognize(page, hint) }

                    assertEquals(Outcome.Failure(problem), outcome)
                }
            }
        } finally {
            folder.toFile().deleteRecursively()
        }
    }

    @Test
    fun hearingWithoutASpeechModelIsAFailure() {
        val folder = Files.createTempDirectory("glyphdraft-engine")
        try {
            OnDeviceEngine(folder, AwtImageDecoder(), JvmAudioDecoder()).use { engine ->
                val audio = AudioInput("talk.wav", null) { Outcome.Failure("not to be opened") }

                val outcome = runBlocking { engine.speech.recognize(audio, null) }

                assertEquals(Outcome.Failure(ModelProblem.SpeechNotInstalled), outcome)
            }
        } finally {
            folder.toFile().deleteRecursively()
        }
    }

    @Test
    fun translatingWithoutTheModelIsAFailureThatNamesTheMissingModel() {
        val folder = Files.createTempDirectory("glyphdraft-engine")
        try {
            OnDeviceEngine(folder, AwtImageDecoder(), JvmAudioDecoder()).use { engine ->
                val outcome = runBlocking { engine.translator.translate("Hello", Language.English, Language.German) }

                assertEquals(Outcome.Failure(ModelProblem.DirectionNotInstalled(Language.English, Language.German)), outcome)
            }
        } finally {
            folder.toFile().deleteRecursively()
        }
    }

    /** Opt-in, like the fixture tests: the Latin pack from the shared test models folder, read through the factory. */
    @Test
    fun readsAnEnglishPageWithTheRealModels() {
        TestModels.catalogWith("OnDeviceEngineTest", setOf(ModelManifest.LATIN_CJK)) ?: return

        OnDeviceEngine(TestModels.modelsFolder(), AwtImageDecoder(), JvmAudioDecoder()).use { engine ->
            val outcome = runBlocking { engine.engine.recognize(page, null) }

            val result = assertIs<Outcome.Success<RecognitionResult>>(outcome).value
            assertEquals(Language.English, result.language)
            assertTrue(result.detected)
            assertFalse(result.text.isBlank())
        }
    }

    /** Opt-in: one translation model (English to German) from the shared test models folder, run through the factory. */
    @Test
    fun translatesWithTheRealModelThroughTheFactory() {
        TestModels.catalogWith("OnDeviceEngineTest", setOf(TranslationManifest.packId(TranslationDirection(Language.English, Language.German)))) ?: return

        OnDeviceEngine(TestModels.modelsFolder(), AwtImageDecoder(), JvmAudioDecoder()).use { engine ->
            val outcome = runBlocking { engine.translator.translate("The house is old.", Language.English, Language.German) }

            val translation = assertIs<Outcome.Success<Translation>>(outcome).value
            assertEquals(listOf(Language.English, Language.German), translation.route)
            assertTrue("Haus" in translation.text, translation.text)
        }
    }
}
