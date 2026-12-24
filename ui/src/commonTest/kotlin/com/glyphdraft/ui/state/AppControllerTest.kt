package com.glyphdraft.ui.state

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImagePicker
import com.glyphdraft.core.InstallProgress
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelInstaller
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.Settings
import com.glyphdraft.core.SettingsStore
import com.glyphdraft.core.TextSaver
import com.glyphdraft.core.ThemeMode
import com.glyphdraft.core.TranslationDirection
import com.glyphdraft.core.stub.StubModelCatalog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal val photo = ImageInput("photo.png", byteArrayOf(1))
internal val sample = RecognitionResult("hello", Language.English, detected = true)

/** The notice of a failure that has a [problem]. */
internal fun failed(problem: Problem): Notice = Notice(Message.Failed(problem))

/** The notice of a failure that has no words of its own, as the fakes give it. */
internal fun failed(message: String): Notice = failed(Problem.Other(message))

internal class FakePicker(var outcome: Outcome<ImageInput?> = Outcome.Success(photo)) : ImagePicker {
    var calls = 0

    override suspend fun pick(): Outcome<ImageInput?> {
        calls++
        return outcome
    }
}

/** Waits on [gate] when set, so a test can look at the state while recognition is running. */
internal class FakeEngine(var outcome: Outcome<RecognitionResult> = Outcome.Success(sample)) : OcrEngine {
    var gate: CompletableDeferred<Unit>? = null
    var lastImage: ImageInput? = null
    var lastHint: Language? = null
    var lastCorrect: Boolean? = null
    var calls = 0

    /** When set, waiting on [gate] cannot be interrupted, like a native call; cancellation shows once it returns. */
    var uncancellable = false

    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> {
        calls++
        lastImage = image
        lastHint = languageHint
        lastCorrect = correct
        if (uncancellable) {
            withContext(NonCancellable) { gate?.await() }
            coroutineContext.ensureActive()
        } else {
            gate?.await()
        }
        return outcome
    }
}

internal class FakeSaver(var outcome: Outcome<Boolean> = Outcome.Success(true)) : TextSaver {
    var savedName: String? = null
    var savedText: String? = null

    override suspend fun save(suggestedName: String, text: String): Outcome<Boolean> {
        savedName = suggestedName
        savedText = text
        return outcome
    }
}

/** Marks the pack installed after a successful call; waits on [gate] first when set, so a test can cancel mid-download. */
internal class FakeInstaller(private val catalog: () -> StubModelCatalog) : ModelInstaller {
    var outcomes = ArrayDeque<Outcome<Unit>>()
    var gate: CompletableDeferred<Unit>? = null
    val installed = ArrayList<String>()
    val removed = ArrayList<String>()
    var removeOutcome: Outcome<Unit> = Outcome.Success(Unit)

    override suspend fun install(pack: ModelPack, onProgress: (InstallProgress) -> Unit): Outcome<Unit> {
        onProgress(InstallProgress(pack.sizeBytes / 2, pack.sizeBytes))
        gate?.await()
        val outcome = outcomes.removeFirstOrNull() ?: Outcome.Success(Unit)
        if (outcome is Outcome.Success) {
            installed.add(pack.id)
            catalog().markInstalled(pack.id)
        }

        return outcome
    }

    override suspend fun remove(pack: ModelPack): Outcome<Unit> {
        if (removeOutcome is Outcome.Success) {
            removed.add(pack.id)
            catalog().markRemoved(pack.id)
        }

        return removeOutcome
    }
}

internal class FakeSettingsStore(var stored: Settings = Settings()) : SettingsStore {
    var saveOutcome: Outcome<Unit> = Outcome.Success(Unit)
    val saves = ArrayList<Settings>()

    override suspend fun load(): Settings = stored

    override suspend fun save(settings: Settings): Outcome<Unit> {
        saves.add(settings)
        return saveOutcome
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerTest {
    private val picker = FakePicker()
    private val engine = FakeEngine()
    private val translator = FakeTranslator()
    private val saver = FakeSaver()
    private var catalog = StubModelCatalog()
    private val installer = FakeInstaller { catalog }
    private val settingsStore = FakeSettingsStore()

    private fun TestScope.controller() = AppController(this, engine, translator, picker, saver, catalog, installer, settingsStore)

    private fun TestScope.controllerWithImage(): AppController {
        val controller = controller()
        controller.pickImage()
        advanceUntilIdle()
        return controller
    }

    @Test
    fun pickingStoresImageAndCancelKeepsPreviousOne() =
        runTest {
            val controller = controllerWithImage()

            picker.outcome = Outcome.Success(null)
            controller.pickImage()
            advanceUntilIdle()

            assertEquals(photo, controller.state.value.session.image?.input)
            assertEquals(Activity.Idle, controller.state.value.activity)
        }

    @Test
    fun pickFailureBecomesErrorNotice() =
        runTest {
            picker.outcome = Outcome.Failure("cannot read")
            val controller = controller()

            controller.pickImage()
            advanceUntilIdle()

            assertEquals(failed("cannot read"), controller.state.value.notice)
            assertNull(controller.state.value.session.image?.input)
            assertEquals(Activity.Idle, controller.state.value.activity)
        }

    @Test
    fun recognizeFailureBecomesErrorNoticeAndStaysOnHome() =
        runTest {
            engine.outcome = Outcome.Failure("no engine")
            val controller = controllerWithImage()

            controller.recognize()
            advanceUntilIdle()

            assertEquals(failed("no engine"), controller.state.value.notice)
            assertEquals(Screen.Home, controller.state.value.screen)
            assertEquals(Activity.Idle, controller.state.value.activity)
        }

    @Test
    fun recognizeWithoutImageDoesNothing() =
        runTest {
            val controller = controller()

            controller.recognize()
            advanceUntilIdle()

            assertEquals(Activity.Idle, controller.state.value.activity)
            assertNull(controller.state.value.session.result)
        }

    @Test
    fun recognizeSendsLanguageHintAndOpensTheText() =
        runTest {
            val cases = listOf<Language?>(null, Language.Russian)

            for (hint in cases) {
                val controller = controllerWithImage()
                controller.selectLanguage(hint)

                controller.recognize()
                advanceUntilIdle()

                assertEquals(hint, engine.lastHint)
                assertEquals(sample, controller.state.value.session.result)
                assertEquals(WorkTab.Text, controller.state.value.tab)
            }
        }

    @Test
    fun requestsWhileRecognizingAreIgnoredAndCancelReturnsToIdle() =
        runTest {
            val controller = controllerWithImage()
            engine.gate = CompletableDeferred()

            controller.recognize()
            runCurrent()
            controller.pickImage()
            controller.openSettings()
            controller.back()
            runCurrent()

            assertEquals(Activity.Recognizing, controller.state.value.activity)
            assertEquals(1, picker.calls)

            controller.cancelRecognition()
            advanceUntilIdle()

            assertEquals(Activity.Idle, controller.state.value.activity)
            assertNull(controller.state.value.session.result)
        }

    @Test
    fun saveUsesImageNameWithTxtExtensionAndConfirmsOnlyWhenSaved() =
        runTest {
            val cases: List<Pair<Outcome<Boolean>, Notice?>> =
                listOf(
                    Outcome.Success(true) to Notice(Message.Saved),
                    Outcome.Success(false) to null,
                    Outcome.Failure("disk full") to failed("disk full"),
                )

            for ((saveOutcome, expectedNotice) in cases) {
                saver.outcome = saveOutcome
                val controller = controllerWithImage()
                controller.recognize()
                advanceUntilIdle()

                controller.saveText()
                advanceUntilIdle()

                assertEquals("photo.txt", saver.savedName)
                assertEquals("hello", saver.savedText)
                assertEquals(expectedNotice, controller.state.value.notice)
            }
        }

    @Test
    fun navigationKeepsHomeAtTheBottom() =
        runTest {
            val controller = controller()

            controller.back()
            controller.openSettings()
            controller.openSettings()
            assertEquals(listOf(Screen.Home, Screen.Settings), controller.state.value.backStack)

            controller.back()
            controller.back()
            assertEquals(listOf(Screen.Home), controller.state.value.backStack)
        }

    /** Hand test finding 9: the progress indicator stayed until the engine's current native step returned. */
    @Test
    fun cancelShowsAtOnceWhileTheEngineIsStillFinishingItsStep() =
        runTest {
            val controller = controllerWithImage()
            engine.gate = CompletableDeferred()
            engine.uncancellable = true

            controller.recognize()
            runCurrent()
            controller.cancelRecognition()
            runCurrent()

            try {
                assertEquals(Activity.Cancelling, controller.state.value.activity)
                assertEquals(false, controller.state.value.busy)
                assertEquals(true, controller.state.value.canRecognize)
            } finally {
                engine.gate?.complete(Unit)
            }

            advanceUntilIdle()

            assertEquals(Activity.Idle, controller.state.value.activity)
            assertNull(controller.state.value.session.result)
            assertEquals(true, controller.state.value.canRecognize)
        }

    /** After Cancel the screen is free at once; a new read waits for the engine to leave its step, never runs beside it. */
    @Test
    fun readingAgainAfterCancelWaitsForTheEngineAndThenReads() =
        runTest {
            val controller = controllerWithImage()
            engine.gate = CompletableDeferred()
            engine.uncancellable = true

            controller.recognize()
            runCurrent()
            controller.cancelRecognition()
            controller.recognize()
            runCurrent()

            try {
                assertEquals(Activity.Recognizing, controller.state.value.activity)
                assertEquals(1, engine.calls)
            } finally {
                engine.gate?.complete(Unit)
            }

            advanceUntilIdle()

            assertEquals(2, engine.calls)
            assertEquals(Activity.Idle, controller.state.value.activity)
            assertEquals(sample, controller.state.value.session.result)
        }

    @Test
    fun backKeyCancelsRecognitionThenGoesToTheSourceAndIsNotHandledThere() =
        runTest {
            val controller = controllerWithImage()
            assertEquals(false, controller.state.value.handlesBack)

            engine.gate = CompletableDeferred()
            controller.recognize()
            runCurrent()
            assertEquals(true, controller.state.value.handlesBack)
            controller.handleBack()
            advanceUntilIdle()
            assertEquals(Activity.Idle, controller.state.value.activity)
            assertEquals(WorkTab.Text, controller.state.value.tab)

            assertEquals(true, controller.state.value.handlesBack)
            controller.handleBack()
            assertEquals(WorkTab.Source, controller.state.value.tab)
            assertEquals(false, controller.state.value.handlesBack)

            controller.openSettings()
            assertEquals(true, controller.state.value.handlesBack)
            controller.handleBack()
            assertEquals(Screen.Home, controller.state.value.screen)
            assertEquals(false, controller.state.value.handlesBack)
        }

    @Test
    fun defaultLanguagePreselectsLanguageAndThemeIsStored() =
        runTest {
            val controller = controller()

            controller.setDefaultLanguage(Language.Hebrew)
            controller.setTheme(ThemeMode.Dark)

            val state = controller.state.value
            assertEquals(Language.Hebrew, state.language)
            assertEquals(Language.Hebrew, state.settings.defaultLanguage)
            assertEquals(ThemeMode.Dark, state.settings.theme)
        }

    @Test
    fun storedSettingsAreAppliedAtStartAndPreselectTheLanguage() =
        runTest {
            settingsStore.stored = Settings(ThemeMode.Dark, Language.Hebrew)
            val controller = controller()

            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(ThemeMode.Dark, state.settings.theme)
            assertEquals(Language.Hebrew, state.settings.defaultLanguage)
            assertEquals(Language.Hebrew, state.language)
            assertEquals(0, settingsStore.saves.size)
        }

    @Test
    fun everyChangeIsSavedAndALaterOneWinsOverTheLoad() =
        runTest {
            settingsStore.stored = Settings(ThemeMode.Light, Language.German)
            val controller = controller()

            controller.setTheme(ThemeMode.Dark)
            controller.setDefaultLanguage(Language.Russian)
            advanceUntilIdle()

            val expected = Settings(ThemeMode.Dark, Language.Russian)
            assertEquals(expected, controller.state.value.settings)
            assertEquals(listOf(expected, expected), settingsStore.saves)
        }

    @Test
    fun aFailedSaveIsShownAndTheChangeStaysForThisRun() =
        runTest {
            settingsStore.saveOutcome = Outcome.Failure("disk full")
            val controller = controller()

            controller.setTheme(ThemeMode.Dark)
            advanceUntilIdle()

            assertEquals(ThemeMode.Dark, controller.state.value.settings.theme)
            assertEquals(failed("disk full"), controller.state.value.notice)
        }

    @Test
    fun noticeCanBeDismissedAndIsClearedByNavigation() =
        runTest {
            val controller = controller()
            controller.showCopied()
            assertNotNull(controller.state.value.notice)

            controller.dismissNotice()
            assertNull(controller.state.value.notice)

            controller.showCopied()
            controller.openSettings()
            assertNull(controller.state.value.notice)
        }

    @Test
    fun recognizeOffersTheDownloadOnlyWhenTheModelsAreMissing() =
        runTest {
            // language, installed packs, pack offered (null: reads at once)
            val cases =
                listOf(
                    Triple(Language.Russian, emptySet<String>(), "eslav"),
                    Triple(null, emptySet<String>(), "latin-cjk"),
                    Triple(Language.English, setOf("eslav"), "latin-cjk"),
                    Triple(Language.English, setOf("latin-cjk"), null),
                    Triple(null, setOf("hebrew"), null),
                )

            for ((language, installedPacks, offered) in cases) {
                catalog = StubModelCatalog(installed = installedPacks)
                engine.calls = 0
                val controller = controllerWithImage()
                controller.selectLanguage(language)

                controller.recognize()
                advanceUntilIdle()

                assertEquals(offered, controller.state.value.installPrompt?.packs?.singleOrNull()?.id, "language $language, installed $installedPacks")
                assertEquals(if (offered == null) 1 else 0, engine.calls, "language $language, installed $installedPacks")
            }
        }

    @Test
    fun afterAnUpdateThatReplacedModelsAutoDetectOffersThemBeforeItReadsWithWhatIsLeft() =
        runTest {
            // language, packs offered (empty: reads at once). Hebrew stayed installed; the other two need a download.
            val cases =
                listOf(
                    null to listOf("latin-cjk", "eslav"),
                    Language.Russian to listOf("eslav"),
                    Language.Hebrew to emptyList(),
                )

            for ((language, offered) in cases) {
                catalog = StubModelCatalog(installed = setOf("hebrew"), outdated = setOf("latin-cjk", "eslav"))
                engine.calls = 0
                val controller = controllerWithImage()
                controller.selectLanguage(language)

                controller.recognize()
                advanceUntilIdle()

                val prompt = controller.state.value.installPrompt
                assertEquals(offered, prompt?.packs.orEmpty().map { it.id }, "language $language")
                assertEquals(offered.isNotEmpty(), prompt?.replacesModels == true, "language $language")
                assertEquals(if (offered.isEmpty()) 1 else 0, engine.calls, "language $language")
            }
        }

    @Test
    fun anInstalledTranslationModelDoesNotCountAsAnInstalledReadingModel() =
        runTest {
            val translation =
                ModelPack("mt-en-de", "English to German", emptySet(), 100, TranslationDirection(Language.English, Language.German))
            catalog = StubModelCatalog(StubModelCatalog.defaultPacks() + translation, installed = setOf(translation.id))
            val controller = controllerWithImage()
            controller.selectLanguage(null)

            controller.recognize()
            advanceUntilIdle()

            assertEquals("latin-cjk", controller.state.value.installPrompt?.packs?.singleOrNull()?.id)
            assertEquals(0, engine.calls)
        }

    @Test
    fun confirmingTheDownloadInstallsThePackAndThenReads() =
        runTest {
            catalog = StubModelCatalog(installed = emptySet())
            val controller = controllerWithImage()
            controller.selectLanguage(Language.Russian)
            controller.recognize()

            controller.confirmInstall()
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(listOf("eslav"), installer.installed)
            assertEquals(setOf("eslav"), state.installedPackIds)
            assertNull(state.installPrompt)
            assertEquals(sample, state.session.result)
            assertEquals(WorkTab.Text, state.tab)
            assertEquals(Activity.Idle, state.activity)
        }

    @Test
    fun installingFromSettingsDoesNotRecognize() =
        runTest {
            catalog = StubModelCatalog(installed = emptySet())
            val controller = controllerWithImage()
            val hebrew = catalog.packs.first { it.id == "hebrew" }

            controller.requestInstall(hebrew)
            assertEquals(listOf(hebrew), controller.state.value.installPrompt?.packs)
            controller.confirmInstall()
            advanceUntilIdle()

            assertEquals(setOf("hebrew"), controller.state.value.installedPackIds)
            assertNull(controller.state.value.installPrompt)
            assertEquals(0, engine.calls)
            assertEquals(Screen.Home, controller.state.value.screen)
        }

    @Test
    fun failedDownloadKeepsTheDialogWithItsMessageAndRetrySucceeds() =
        runTest {
            catalog = StubModelCatalog(installed = emptySet())
            installer.outcomes.add(Outcome.Failure("No network."))
            val controller = controllerWithImage()
            controller.recognize()
            controller.confirmInstall()
            advanceUntilIdle()

            val failed = controller.state.value
            assertEquals(Problem.Other("No network."), failed.installPrompt?.error)
            assertEquals(false, failed.installPrompt?.running)
            assertEquals(Activity.Idle, failed.activity)
            assertEquals(emptySet(), failed.installedPackIds)

            controller.confirmInstall()
            advanceUntilIdle()

            assertNull(controller.state.value.installPrompt)
            assertEquals(sample, controller.state.value.session.result)
        }

    @Test
    fun cancellingTheDownloadAndDismissingTheOfferCloseTheDialog() =
        runTest {
            catalog = StubModelCatalog(installed = emptySet())
            val controller = controllerWithImage()
            controller.recognize()

            controller.dismissInstall()
            assertNull(controller.state.value.installPrompt)

            installer.gate = CompletableDeferred()
            controller.recognize()
            controller.confirmInstall()
            runCurrent()
            assertEquals(Activity.Installing, controller.state.value.activity)
            assertEquals(InstallProgress(bytesDone = 15_728_640, bytesTotal = 31_457_280), controller.state.value.installPrompt?.progress)

            controller.handleBack()
            advanceUntilIdle()

            assertNull(controller.state.value.installPrompt)
            assertEquals(Activity.Idle, controller.state.value.activity)
            assertEquals(emptySet(), controller.state.value.installedPackIds)
            assertEquals(0, engine.calls)
        }

    @Test
    fun pickersListEveryKnownLanguageAndMarkTheOnesThatNeedADownload() =
        runTest {
            catalog = StubModelCatalog(installed = setOf("latin-cjk"))
            val state = controller().state.value

            assertEquals(Language.Supported.toSet(), state.languages.toSet())
            assertEquals(false, state.needsDownload(Language.German))
            assertEquals(true, state.needsDownload(Language.Hebrew))
        }
}
