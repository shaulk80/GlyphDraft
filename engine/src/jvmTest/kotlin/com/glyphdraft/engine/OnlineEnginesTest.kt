package com.glyphdraft.engine

import com.glyphdraft.core.ApiKeyProblem
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.keys.OwnerOnlyKeyProtection
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.engine.ocr.AwtImageDecoder
import com.glyphdraft.engine.online.AwtJpegEncoder
import com.glyphdraft.engine.online.OnlineReaderList
import com.glyphdraft.engine.online.OnlineRecognizerList
import com.glyphdraft.engine.online.OnlineTranslatorList
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/** The wiring of the apps. Without a stored key each engine says whose key it needs, and nothing is sent. */
class OnlineEnginesTest {
    private val folder: Path = Files.createTempDirectory("online-engines")

    @OptIn(ExperimentalPathApi::class)
    @AfterTest
    fun deleteFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun everyModelOfEveryReaderAsksForTheKeyOfItsOwnService() =
        runBlocking {
            val reading = reading()

            assertEquals(OnlineReaderList.all, reading.readers)
            for ((provider, keyName) in reading.providers.zip(KEY_NAMES)) {
                for (model in provider.reader.models.all) {
                    val outcome = provider.engines.of(model.id).recognize(ImageInput("page.png", byteArrayOf(1)), null, false)

                    assertEquals(ApiKeyProblem.Missing(keyName, OnlineStep.Reading), (outcome as Outcome.Failure).problem, model.id)
                }
            }
        }

    @Test
    fun everyModelOfEveryTranslatorAsksForTheKeyOfItsOwnService() =
        runBlocking {
            val translation = onlineTranslation(reading())

            assertEquals(OnlineTranslatorList.all, translation.translators)
            for ((provider, keyName) in translation.providers.zip(KEY_NAMES)) {
                for (model in provider.translator.models.all) {
                    val outcome = provider.engines.of(model.id).translate("Hello", Language.English, Language.German)

                    assertEquals(ApiKeyProblem.Missing(keyName, OnlineStep.Translation), (outcome as Outcome.Failure).problem, model.id)
                }
            }
        }

    /** One key serves all the steps of a service, so the steps must call it by the same id. */
    @Test
    fun aServiceHasTheSameIdAtEveryStep() {
        val readers = OnlineReaderList.all.map { it.id }

        assertEquals(readers, OnlineTranslatorList.all.map { it.id })
        assertEquals(readers.drop(1), OnlineRecognizerList.all.map { it.id })
    }

    private fun reading(): OnlineReading {
        val log = FileLog(folder.resolve("test.log"))
        return onlineReading(folder, AwtImageDecoder(), AwtJpegEncoder(), OwnerOnlyKeyProtection(log), log) { _, _, engine -> engine }
    }

    private companion object {
        /** In the order of the lists: Claude, OpenAI, Gemini. */
        val KEY_NAMES = listOf("Anthropic", "OpenAI", "Gemini")
    }
}
