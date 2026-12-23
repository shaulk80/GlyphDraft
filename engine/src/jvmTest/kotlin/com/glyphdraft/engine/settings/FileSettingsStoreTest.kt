package com.glyphdraft.engine.settings

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Settings
import com.glyphdraft.core.ThemeMode
import com.glyphdraft.engine.log.FileLog
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest

class FileSettingsStoreTest {
    private val folder: Path = Files.createTempDirectory("glyphdraft-settings")
    private val file = folder.resolve("settings.properties")
    private val languages = listOf(Language.English, Language.Hebrew, Language.Russian)

    private fun store(target: Path = file) = FileSettingsStore(target, languages, FileLog(folder.resolve("log.txt")), Dispatchers.Unconfined)

    @Test
    fun savedSettingsComeBackUnchanged() =
        runTest {
            val cases =
                listOf(
                    Settings(),
                    Settings(ThemeMode.Dark, null),
                    Settings(ThemeMode.Light, Language.Hebrew),
                    Settings(ThemeMode.System, Language.Russian),
                    Settings(ThemeMode.System, null, Language.English),
                    Settings(ThemeMode.Dark, Language.Hebrew, Language.Russian),
                    Settings(appLanguage = "he"),
                    Settings(onlineReader = "anthropic"),
                    Settings(onlineReader = "anthropic", serviceConsents = setOf("anthropic")),
                    // The consent stays when the user goes back to working on the device.
                    Settings(serviceConsents = setOf("anthropic")),
                    Settings(onlineReader = "anthropic", correctMistakes = true),
                    Settings(correctMistakes = true),
                    Settings(speechModel = "speech-base"),
                    Settings(onlineTranslator = "anthropic"),
                    Settings(readingModel = "claude-haiku-5-5"),
                    Settings(translationModel = "claude-opus-5-5"),
                    Settings(readingModel = "claude-sonnet-5-5", translationModel = "claude-sonnet-5-5"),
                    Settings(onlineRecognizer = "openai"),
                    Settings(onlineRecognizer = "google", serviceConsents = setOf("google", "openai")),
                )

            for (settings in cases) {
                assertTrue(store().save(settings) is Outcome.Success)
                assertEquals(settings, store().load(), "settings $settings")
            }
        }

    @Test
    fun missingUnknownOrBrokenContentGivesTheDefaultsForThatPart() =
        runTest {
            val cases =
                mapOf<String?, Settings>(
                    null to Settings(),
                    "" to Settings(),
                    "theme=Dark\ndefaultLanguage=xx\nfutureKey=1\n" to Settings(ThemeMode.Dark, null),
                    "theme=Purple\ndefaultLanguage=he\n" to Settings(ThemeMode.System, Language.Hebrew),
                    "theme=Light\ndefaultLanguage=\\uZZZZ\n" to Settings(),
                    "appLanguage= ru \n" to Settings(appLanguage = "ru"),
                    "appLanguage=\n" to Settings(),
                    "defaultTarget=ru\n" to Settings(defaultTarget = Language.Russian),
                    "defaultLanguage=he\ndefaultTarget=xx\n" to Settings(defaultLanguage = Language.Hebrew),
                    "onlineReader=anthropic\n" to Settings(onlineReader = "anthropic"),
                    // A reader of another version: the image stays on the device.
                    "theme=Dark\nonlineReader=someone-else\n" to Settings(ThemeMode.Dark),
                    "serviceConsents=someone-else, anthropic, openai,\n" to Settings(serviceConsents = setOf("anthropic", "openai")),
                    "serviceConsents=\n" to Settings(),
                    // What was agreed to before 0.9 was less than what the question covers now, so the user is asked again.
                    "onlineConsents=anthropic\ntranslationConsents=anthropic\naudioTranslationConsents=anthropic\n" +
                        "typedTranslationConsents=anthropic\nrecognitionConsents=openai\n" to Settings(),
                    "correctMistakes=true\n" to Settings(correctMistakes = true),
                    "correctMistakes=yes\n" to Settings(),
                    "speechModel= speech-small \n" to Settings(speechModel = "speech-small"),
                    "speechModel=\n" to Settings(),
                    "onlineTranslator=anthropic\n" to Settings(onlineTranslator = "anthropic"),
                    // A translator of another version: the text stays on the device.
                    "theme=Dark\nonlineTranslator=someone-else\n" to Settings(ThemeMode.Dark),
                    "readingModel= claude-sonnet-5-5 \ntranslationModel=claude-opus-5-5\n" to
                        Settings(readingModel = "claude-sonnet-5-5", translationModel = "claude-opus-5-5"),
                    // A model that this version does not offer: the default one.
                    "theme=Dark\nreadingModel=claude-old\ntranslationModel=\n" to Settings(ThemeMode.Dark),
                    "onlineRecognizer= google \n" to Settings(onlineRecognizer = "google"),
                    // A recognizer of another version: the audio stays on the device.
                    "theme=Dark\nonlineRecognizer=someone-else\n" to Settings(ThemeMode.Dark),
                    // A service that only reads images hears no audio.
                    "onlineRecognizer=anthropic\n" to Settings(),
                )

            for ((content, expected) in cases) {
                Files.deleteIfExists(file)
                if (content != null) {
                    Files.write(file, content.toByteArray(Charsets.UTF_8))
                }

                assertEquals(expected, store().load(), "content $content")
            }
        }

    @Test
    fun aFailedSaveIsReportedAndLeavesNoHalfWrittenFile() =
        runTest {
            val blocker = folder.resolve("not-a-folder")
            Files.write(blocker, byteArrayOf(1))

            val outcome = store(blocker.resolve("settings.properties")).save(Settings(ThemeMode.Dark, null))

            assertTrue(outcome is Outcome.Failure)
            assertEquals(listOf("log.txt", "not-a-folder"), Files.list(folder).use { names -> names.map { it.fileName.toString() }.sorted().toList() })
        }

    @Test
    fun aSecondSaveReplacesTheFirst() =
        runTest {
            store().save(Settings(ThemeMode.Dark, Language.English))
            store().save(Settings(ThemeMode.Light, null))

            assertEquals(Settings(ThemeMode.Light, null), store().load())
            assertTrue(Files.notExists(folder.resolve("settings.properties.tmp")))
        }
}
