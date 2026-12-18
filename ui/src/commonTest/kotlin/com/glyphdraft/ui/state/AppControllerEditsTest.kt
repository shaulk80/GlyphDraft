package com.glyphdraft.ui.state

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.LanguageDetector
import com.glyphdraft.core.LanguageGuess
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.OnlineTranslation
import com.glyphdraft.core.OnlineTranslationProvider
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.Settings
import com.glyphdraft.core.TranslationDirection
import com.glyphdraft.core.stub.StubModelCatalog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val englishToGerman =
    ModelPack("mt-en-de", "English to German", emptySet(), 1L, TranslationDirection(Language.English, Language.German))

/** Finds [language] in every text; null is a text whose language is not clear. */
private class FakeDetector(var language: Language? = Language.English) : LanguageDetector {
    /** When set, the answer waits for it, also after it was cancelled. */
    var release: CompletableDeferred<Unit>? = null

    override suspend fun detect(text: String, candidates: Set<Language>): LanguageGuess? {
        withContext(NonCancellable) { release?.await() }
        return language?.takeIf { it in candidates }?.let { LanguageGuess(it, confidence = 1.0) }
    }
}

/** Answers once [release] completes, also after it was cancelled, as a native call that nothing can interrupt. */
private class UnstoppableEngine(private val release: CompletableDeferred<Unit>) : OcrEngine {
    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> =
        withContext(NonCancellable) {
            release.await()
            Outcome.Success(sample)
        }
}

/** The text in the user's hands: edited, typed, replaced, cleared, and what may be sent of it. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerEditsTest {
    private val engine = FakeEngine()
    private val translator = FakeTranslator()
    private val online = FakeTranslator()
    private val saver = FakeSaver()
    private val detector = FakeDetector()
    private val settingsStore = FakeSettingsStore()
    private val packs = StubModelCatalog.defaultPacks() + englishToGerman

    private fun TestScope.controller(
        stored: Settings = Settings(),
        installed: Set<String> = packs.map { it.id }.toSet(),
        reader: OcrEngine = engine,
    ): AppController {
        settingsStore.stored = stored
        val catalog = StubModelCatalog(packs, installed)
        val controller =
            AppController(
                this, reader, translator, FakePicker(), saver, catalog, FakeInstaller { catalog }, settingsStore,
                onlineTranslation = OnlineTranslation(listOf(OnlineTranslationProvider(translatorInfo) { online })),
                languageDetector = detector,
            )
        advanceUntilIdle()
        controller.selectTarget(Language.German)
        return controller
    }

    private fun TestScope.controllerAfterReading(stored: Settings = Settings()): AppController {
        val controller = controller(stored)
        controller.pickImage()
        advanceUntilIdle()
        controller.recognizeAndTranslate()
        advanceUntilIdle()
        return controller
    }

    @Test
    fun anEditedTextOutdatesTheTranslationUntilItIsTranslatedAgain() =
        runTest {
            val controller = controllerAfterReading()

            controller.edits.edit("hello there")

            assertEquals("[de] hello", controller.state.value.session.translation?.text)
            assertTrue(controller.state.value.session.isOutdated)

            controller.translate()
            advanceUntilIdle()
            controller.saveText()
            advanceUntilIdle()

            assertEquals("[de] hello there", controller.state.value.session.translation?.text)
            assertEquals(false, controller.state.value.session.isOutdated)
            assertEquals("hello there", saver.savedText)
        }

    @Test
    fun aFailedOrCancelledTranslationKeepsTheOldOne() =
        runTest {
            val controller = controllerAfterReading()
            controller.edits.edit("hello there")

            translator.failure = "Out of memory."
            controller.translate()
            advanceUntilIdle()
            assertEquals("[de] hello", controller.state.value.session.translation?.text)

            translator.gate = CompletableDeferred()
            controller.translate()
            runCurrent()
            controller.cancelRecognition()
            advanceUntilIdle()
            assertEquals("[de] hello", controller.state.value.session.translation?.text)
            assertTrue(controller.state.value.session.isOutdated)
        }

    @Test
    fun theTextCannotBeEditedWhileSomethingWorksOnItOrAsks() =
        runTest {
            val controller = controllerAfterReading(Settings(onlineTranslator = translatorInfo.id))
            assertNotNull(controller.state.value.translationConsentPrompt)
            controller.edits.edit("while it asks")
            assertEquals("hello", controller.state.value.session.working)

            online.gate = CompletableDeferred()
            controller.confirmTranslationConsent()
            runCurrent()
            controller.edits.edit("while it translates")
            controller.edits.clear()

            assertEquals("hello", controller.state.value.session.working)
            online.gate?.complete(Unit)
            advanceUntilIdle()
        }

    @Test
    fun recognizingAsksBeforeItOverwritesTheUsersWords() =
        runTest {
            // what the user did to the text that was read, whether reading again asks first
            val cases =
                listOf<Triple<String, (AppController) -> Unit, Boolean>>(
                    Triple("nothing", {}, false),
                    Triple("edited", { it.edits.edit("my words") }, true),
                    Triple("edited and undone", { it.edits.edit("my words"); it.edits.undoAll() }, false),
                    Triple("cleared", { it.edits.clear() }, false),
                    Triple("cleared and typed", { it.edits.clear(); it.edits.edit("my words") }, true),
                )

            for ((name, change, asks) in cases) {
                val controller = controllerAfterReading()
                change(controller)
                engine.calls = 0

                controller.recognize()
                advanceUntilIdle()

                assertEquals(TextTaking.Recognize.takeIf { asks }, controller.state.value.replacePrompt, name)
                assertEquals(if (asks) 0 else 1, engine.calls, name)
            }
        }

    @Test
    fun keepingTheWordsReadsNothingAndReplacingThemGoesOnWithTheStepsAskedFor() =
        runTest {
            val controller = controllerAfterReading()
            controller.edits.edit("my words")

            controller.recognizeAndTranslate()
            controller.handleBack()
            advanceUntilIdle()

            assertNull(controller.state.value.replacePrompt)
            assertEquals("my words", controller.state.value.session.working)
            assertEquals(1, engine.calls)

            engine.outcome = Outcome.Success(RecognitionResult("read again", Language.English, detected = true))
            controller.recognizeAndTranslate()
            controller.confirmReplace()
            advanceUntilIdle()

            assertEquals("read again", controller.state.value.session.working)
            assertEquals("[de] read again", controller.state.value.session.translation?.text)
        }

    @Test
    fun aTextThatComesAfterCancelDoesNotOverwriteWhatWasTypedSince() =
        runTest {
            val release = CompletableDeferred<Unit>()
            val controller = controller(reader = UnstoppableEngine(release))
            controller.pickImage()
            advanceUntilIdle()
            controller.recognize()
            runCurrent()

            controller.cancelRecognition()
            controller.edits.edit("my words")
            release.complete(Unit)
            advanceUntilIdle()

            assertEquals("my words", controller.state.value.session.working)
            assertEquals(Activity.Idle, controller.state.value.activity)
        }

    @Test
    fun aLanguageFoundAfterCancelDoesNotBringTheOldTextBack() =
        runTest {
            val release = CompletableDeferred<Unit>()
            detector.release = release
            val controller = controller()
            controller.edits.edit("my words")
            controller.translate()
            runCurrent()

            controller.cancelRecognition()
            controller.edits.edit("my words, longer")
            release.complete(Unit)
            advanceUntilIdle()

            assertEquals("my words, longer", controller.state.value.session.working)
            assertEquals(0, translator.calls.size)
        }

    @Test
    fun clearingAndUndoingAllEditsCanBeUndone() =
        runTest {
            val steps = listOf<Pair<(AppController) -> Unit, String>>({ c: AppController -> c.edits.clear() } to "", { c: AppController -> c.edits.undoAll() } to "hello")

            for ((step, left) in steps) {
                val controller = controllerAfterReading()
                controller.edits.edit("my words")
                val before = controller.state.value.session

                step(controller)
                assertEquals(left, controller.state.value.session.working)

                controller.edits.undo()
                assertEquals(before.text to before.translated, controller.state.value.session.let { it.text to it.translated })
                assertNull(controller.state.value.notice)
            }
        }

    @Test
    fun typingOnTakesTheOfferToUndoAway() =
        runTest {
            val controller = controllerAfterReading()
            controller.edits.clear()
            assertEquals(true, controller.state.value.notice?.undoable)

            controller.edits.edit("new words")

            assertNull(controller.state.value.notice)
            assertEquals("new words", controller.state.value.session.working)
        }

    @Test
    fun aTypedTextIsTranslatedFromTheChosenElseTheDetectedLanguageAndSavedAsText() =
        runTest {
            // chosen, detected, the language it is translated from
            val cases =
                listOf(
                    Triple(null, Language.English, Language.English),
                    Triple(Language.English, Language.Russian, Language.English),
                )

            for ((chosen, detected, from) in cases) {
                translator.calls.clear()
                detector.language = detected
                val controller = controller()
                controller.openResult()
                controller.selectLanguage(chosen)

                controller.edits.edit("my words")
                controller.translate()
                advanceUntilIdle()
                controller.saveTranslation()
                advanceUntilIdle()

                assertEquals(listOf(Triple("my words", from, Language.German)), translator.calls, "chosen $chosen")
                assertEquals(from, controller.state.value.textLanguage, "chosen $chosen")
                assertEquals("text.de.txt", saver.savedName, "chosen $chosen")
            }
        }

    @Test
    fun aTypedTextThatCannotBeTranslatedSaysWhy() =
        runTest {
            // detected language, the text, the notice
            val cases =
                listOf(
                    Triple(null, "ok", Notice("The language of the text is not clear. Choose it, then translate again.", isError = true)),
                    Triple(Language.German, "hallo", Notice("The text is already in German.", isError = false)),
                    Triple(Language.English, "  ", null),
                )

            for ((detected, text, notice) in cases) {
                detector.language = detected
                val controller = controller()

                controller.edits.edit(text)
                controller.translate()
                advanceUntilIdle()

                assertEquals(notice, controller.state.value.notice, "text '$text'")
                assertEquals(text, controller.state.value.session.working, "text '$text'")
                assertEquals(0, translator.calls.size, "text '$text'")
            }
        }

    @Test
    fun aMissingModelForATypedTextIsOfferedAndThenTranslates() =
        runTest {
            val controller = controller(installed = emptySet())
            controller.edits.edit("my words")

            controller.translate()
            advanceUntilIdle()
            assertEquals(listOf(englishToGerman), controller.state.value.installPrompt?.packs)

            controller.confirmInstall()
            advanceUntilIdle()

            assertEquals("[de] my words", controller.state.value.session.translation?.text)
        }

    @Test
    fun aTypedTextIsSentOnlineOnlyAfterItsOwnConsent() =
        runTest {
            val id = translatorInfo.id
            val others = Settings(onlineTranslator = id, translationConsents = setOf(id), audioTranslationConsents = setOf(id))
            val controller = controller(others)
            controller.edits.edit("my words")

            controller.translate()
            advanceUntilIdle()
            assertEquals(translatorInfo, controller.state.value.translationConsentPrompt)
            assertEquals(0, online.calls.size)

            controller.dismissTranslationConsent()
            assertEquals(0, online.calls.size)

            controller.translate()
            advanceUntilIdle()
            controller.confirmTranslationConsent()
            advanceUntilIdle()

            assertEquals(listOf("my words"), online.calls.map { it.first })
            assertEquals(others.copy(typedTranslationConsents = setOf(id)), settingsStore.saves.last())
        }

    @Test
    fun aConsentForTypedTextSaysNothingAboutTheTextOfImages() =
        runTest {
            val id = translatorInfo.id
            val typedOnly = Settings(onlineTranslator = id, typedTranslationConsents = setOf(id))

            val controller = controllerAfterReading(typedOnly)
            assertEquals(translatorInfo, controller.state.value.translationConsentPrompt)
            controller.dismissTranslationConsent()

            // Emptied, then written anew: it is the user's own text now, which was agreed to.
            controller.edits.edit("")
            controller.edits.edit("my words")
            controller.translate()
            advanceUntilIdle()

            assertNull(controller.state.value.translationConsentPrompt)
            assertEquals(listOf("my words"), online.calls.map { it.first })
        }
}
