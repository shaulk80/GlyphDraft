package com.glyphdraft.ui.state

import com.glyphdraft.core.InstallProgress
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.Settings
import com.glyphdraft.core.Translation
import com.glyphdraft.core.TranslationDirection
import com.glyphdraft.core.Translator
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
import kotlin.test.assertTrue

private const val MB = 1024L * 1024L

private fun modelOf(from: Language, to: Language, megabytes: Long): ModelPack =
    ModelPack("mt-${from.code}-${to.code}", "${from.displayName} to ${to.displayName}", emptySet(), megabytes * MB, TranslationDirection(from, to))

private val englishToGerman = modelOf(Language.English, Language.German, 100)
private val englishToRussian = modelOf(Language.English, Language.Russian, 110)
private val russianToHebrew = modelOf(Language.Russian, Language.Hebrew, 144)

/** Answers with the text marked by the target code, like the stub; waits on [gate] when set. */
internal class FakeTranslator(var failure: String? = null) : Translator {
    var gate: CompletableDeferred<Unit>? = null
    val calls = ArrayList<Triple<String, Language, Language>>()

    override suspend fun translate(text: String, from: Language, to: Language): Outcome<Translation> {
        calls.add(Triple(text, from, to))
        gate?.await()
        val message = failure
        if (message != null) {
            return Outcome.Failure(message)
        }

        return Outcome.Success(Translation("[${to.code}] $text", from, to, listOf(from, to)))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerTranslationTest {
    private val picker = FakePicker()
    private val engine = FakeEngine()
    private val translator = FakeTranslator()
    private val saver = FakeSaver()
    private val installer = FakeInstaller { catalog }
    private val settingsStore = FakeSettingsStore()
    private var catalog = catalogWith(installed = setOf(englishToGerman.id))

    private fun catalogWith(installed: Set<String>) =
        StubModelCatalog(StubModelCatalog.defaultPacks() + listOf(englishToGerman, englishToRussian, russianToHebrew), installed + StubModelCatalog.defaultPacks().map { it.id })

    private fun TestScope.controllerWithImage(target: Language?): AppController {
        val controller = AppController(this, engine, translator, picker, saver, catalog, installer, settingsStore)
        controller.pickImage()
        advanceUntilIdle()
        controller.selectTarget(target)
        return controller
    }

    @Test
    fun recognizeAloneTranslatesNothingAlsoWithATarget() =
        runTest {
            for (target in listOf(null, Language.German)) {
                val controller = controllerWithImage(target)

                controller.recognize()
                advanceUntilIdle()

                assertEquals(sample, controller.state.value.session.result, "target $target")
                assertNull(controller.state.value.session.translation, "target $target")
                assertEquals(0, translator.calls.size, "target $target")
            }
        }

    @Test
    fun recognizeAndTranslateNeedsATargetOtherThanTheChosenLanguage() =
        runTest {
            // chosen language, target, whether both steps can run
            val cases =
                listOf(
                    Triple(null, null, false),
                    Triple(null, Language.German, true),
                    Triple(Language.English, Language.German, true),
                    Triple(Language.German, Language.German, false),
                )

            for ((language, target, possible) in cases) {
                engine.calls = 0
                val controller = controllerWithImage(target)
                controller.selectLanguage(language)

                controller.recognizeAndTranslate()
                advanceUntilIdle()

                assertEquals(if (possible) 1 else 0, engine.calls, "$language to $target")
            }
        }

    @Test
    fun aTargetWithInstalledModelsTranslatesRightAfterTheRead() =
        runTest {
            val controller = controllerWithImage(Language.German)

            controller.recognizeAndTranslate()
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(listOf(Triple("hello", Language.English, Language.German)), translator.calls)
            assertEquals("[de] hello", state.session.translation?.text)
            assertEquals(sample, state.session.result)
            assertEquals(Screen.Result, state.screen)
            assertEquals(Activity.Idle, state.activity)
            assertNull(state.installPrompt)
        }

    @Test
    fun theRunningTextIsTranslatedAndSavedAndTheLinesOfThePageStayToLookAt() =
        runTest {
            val read = RecognitionResult("one wrapped\nline", Language.English, detected = true, runningText = "one wrapped line")
            engine.outcome = Outcome.Success(read)
            val controller = controllerWithImage(Language.German)

            controller.recognizeAndTranslate()
            advanceUntilIdle()
            controller.saveText()
            advanceUntilIdle()

            assertEquals("one wrapped line", translator.calls.single().first)
            assertEquals("one wrapped line", saver.savedText)
            assertEquals("one wrapped\nline", controller.state.value.session.read?.shown?.text)
            assertEquals(true, controller.state.value.session.read?.hasPageLines)
        }

    @Test
    fun aReadThatIsNotToBeTrustedOrNeedsNoTranslationIsNotTranslated() =
        runTest {
            val cases =
                listOf(
                    Triple(RecognitionResult("hello", Language.English, detected = true, lowQuality = true), Language.German, null),
                    Triple(RecognitionResult("hallo", Language.German, detected = true), Language.German, "The text is already in German."),
                )

            for ((read, target, notice) in cases) {
                engine.outcome = Outcome.Success(read)
                translator.calls.clear()
                val controller = controllerWithImage(target)

                controller.recognizeAndTranslate()
                advanceUntilIdle()

                assertEquals(read, controller.state.value.session.result, "read $read")
                assertNull(controller.state.value.session.translation, "read $read")
                assertEquals(0, translator.calls.size, "read $read")
                assertEquals(notice, controller.state.value.notice?.text, "read $read")
            }
        }

    @Test
    fun aMissingModelIsOfferedAfterTheReadAndTheRouteRunsOnceDownloaded() =
        runTest {
            catalog = catalogWith(installed = emptySet())
            val controller = controllerWithImage(Language.Hebrew)
            controller.recognizeAndTranslate()
            advanceUntilIdle()

            val offer = controller.state.value.installPrompt
            assertEquals(listOf(englishToRussian.id, russianToHebrew.id), offer?.packs?.map { it.id })
            assertEquals((110 + 144) * MB, offer?.totalBytes)
            assertEquals(AfterInstall.Translate, offer?.then)
            assertEquals(sample, controller.state.value.session.result)
            assertEquals(0, translator.calls.size)

            controller.confirmInstall()
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(listOf(englishToRussian.id, russianToHebrew.id), installer.installed)
            assertEquals("[he] hello", state.session.translation?.text)
            assertNull(state.installPrompt)
            assertEquals(Activity.Idle, state.activity)
        }

    @Test
    fun aFailedDownloadOfARouteIsRetriedWithoutTheModelsAlreadyInstalled() =
        runTest {
            catalog = catalogWith(installed = emptySet())
            installer.outcomes.addAll(listOf(Outcome.Success(Unit), Outcome.Failure("No network.")))
            val controller = controllerWithImage(Language.Hebrew)
            controller.recognizeAndTranslate()
            advanceUntilIdle()
            controller.confirmInstall()
            advanceUntilIdle()

            assertEquals("No network.", controller.state.value.installPrompt?.error)
            assertEquals(listOf(englishToRussian.id), installer.installed)

            controller.confirmInstall()
            advanceUntilIdle()

            assertEquals(listOf(englishToRussian.id, russianToHebrew.id), installer.installed)
            assertEquals("[he] hello", controller.state.value.session.translation?.text)
        }

    @Test
    fun theProgressOfARouteCountsAllItsModels() =
        runTest {
            catalog = catalogWith(installed = emptySet())
            val controller = controllerWithImage(Language.Hebrew)
            controller.recognizeAndTranslate()
            advanceUntilIdle()
            installer.gate = CompletableDeferred()

            controller.confirmInstall()
            runCurrent()

            val total = (110 + 144) * MB
            assertEquals(InstallProgress(55 * MB, total), controller.state.value.installPrompt?.progress)

            controller.dismissInstall()
            advanceUntilIdle()
        }

    @Test
    fun aPairWithoutARouteAndAFailedTranslationAreShownAsErrors() =
        runTest {
            val cases =
                listOf(
                    Triple(Language.Japanese, null, "There is no translation from English to Japanese."),
                    Triple(Language.German, "Out of memory.", "Out of memory."),
                )

            for ((target, failure, message) in cases) {
                translator.failure = failure
                val controller = controllerWithImage(target)

                controller.recognizeAndTranslate()
                advanceUntilIdle()

                val state = controller.state.value
                assertEquals(Notice(message, isError = true), state.notice, "target $target")
                assertNull(state.session.translation, "target $target")
                assertEquals(sample, state.session.result, "target $target")
                assertEquals(Activity.Idle, state.activity, "target $target")
            }
        }

    @Test
    fun translateOnTheResultScreenUsesTheTargetChosenThere() =
        runTest {
            val controller = controllerWithImage(target = null)
            controller.recognize()
            advanceUntilIdle()

            controller.translate()
            advanceUntilIdle()
            assertEquals(0, translator.calls.size)

            controller.selectTarget(Language.German)
            controller.translate()
            advanceUntilIdle()

            assertEquals("[de] hello", controller.state.value.session.translation?.text)

            controller.selectTarget(Language.Russian)
            controller.translate()
            advanceUntilIdle()

            assertTrue(controller.state.value.installPrompt != null)
            assertEquals("[de] hello", controller.state.value.session.translation?.text, "the old one stays until there is a new one")
        }

    @Test
    fun cancellingATranslationKeepsTheReadText() =
        runTest {
            translator.gate = CompletableDeferred()
            val controller = controllerWithImage(Language.German)
            controller.recognizeAndTranslate()
            runCurrent()

            assertEquals(Activity.Translating, controller.state.value.activity)
            assertEquals(sample, controller.state.value.session.result)

            controller.handleBack()
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(Activity.Idle, state.activity)
            assertEquals(sample, state.session.result)
            assertNull(state.session.translation)
            assertEquals(Screen.Result, state.screen)
        }

    @Test
    fun anotherImageKeepsTheTextAndOnceItIsReadTheTranslationIsOutdated() =
        runTest {
            val controller = controllerWithImage(Language.German)
            controller.recognizeAndTranslate()
            advanceUntilIdle()
            val before = controller.state.value.session
            assertNotNull(before.translation)

            controller.back()
            controller.pickImage()
            advanceUntilIdle()

            assertEquals(before.text, controller.state.value.session.text)
            assertEquals(before.translation, controller.state.value.session.translation)

            engine.outcome = Outcome.Success(sample.copy(text = "other", runningText = "other"))
            controller.recognize()
            advanceUntilIdle()

            assertEquals("other", controller.state.value.session.working)
            assertEquals(before.translation, controller.state.value.session.translation)
            assertTrue(controller.state.value.session.isOutdated)
        }

    @Test
    fun aTextWithoutATargetAsksForTheLanguageAndNeedsNoFile() =
        runTest {
            val controller = AppController(this, engine, translator, picker, saver, catalog, installer, settingsStore)
            advanceUntilIdle()
            assertEquals(false, controller.state.value.canTranslate)

            controller.edits.edit("Good day")
            assertTrue(controller.state.value.canTranslate)
            controller.translate()
            advanceUntilIdle()

            assertEquals("Choose a language under \"Translate into\", then translate again.", controller.state.value.notice?.text)
            assertEquals(Activity.Idle, controller.state.value.activity)
            assertEquals(0, translator.calls.size)
        }

    @Test
    fun theResultOpensAgainFromHomeWithItsTranslation() =
        runTest {
            val controller = controllerWithImage(Language.German)
            controller.recognizeAndTranslate()
            advanceUntilIdle()
            val before = controller.state.value.session
            controller.back()
            controller.openResult()

            assertEquals(listOf(Screen.Home, Screen.Result), controller.state.value.backStack)
            assertEquals(before, controller.state.value.session)
        }

    @Test
    fun theResultDoesNotOpenWhileAnotherFileIsRead() =
        runTest {
            val controller = controllerWithImage(target = null)
            controller.recognize()
            advanceUntilIdle()
            controller.back()
            engine.gate = CompletableDeferred()
            controller.recognize()
            runCurrent()

            controller.openResult()

            assertEquals(Screen.Home, controller.state.value.screen)
            engine.gate?.complete(Unit)
            advanceUntilIdle()
        }

    @Test
    fun theDefaultTargetIsStoredAppliedAtStartAndPreselectsTheTarget() =
        runTest {
            settingsStore.stored = Settings(defaultTarget = Language.French)
            val loaded = AppController(this, engine, translator, picker, saver, catalog, installer, settingsStore)
            advanceUntilIdle()

            assertEquals(Language.French, loaded.state.value.target)

            loaded.setDefaultTarget(null)
            advanceUntilIdle()

            assertNull(loaded.state.value.target)
            assertEquals(listOf(Settings()), settingsStore.saves)
        }

    @Test
    fun theTextAndTheTranslationAreSavedApartTheSecondUnderTheNameOfTheTarget() =
        runTest {
            val controller = controllerWithImage(Language.German)
            controller.recognizeAndTranslate()
            advanceUntilIdle()
            val name = photo.name.substringBeforeLast('.')

            controller.saveTranslation()
            advanceUntilIdle()
            assertEquals("$name.de.txt", saver.savedName)
            assertEquals("[de] hello", saver.savedText)

            controller.saveText()
            advanceUntilIdle()
            assertEquals("$name.txt", saver.savedName)
            assertEquals("hello", saver.savedText)
        }

    @Test
    fun aTranslationThatDoesNotExistIsNotSaved() =
        runTest {
            val controller = controllerWithImage(target = null)
            controller.recognize()
            advanceUntilIdle()

            controller.saveTranslation()
            advanceUntilIdle()

            assertNull(saver.savedName)
        }
}
