package com.glyphdraft.ui.batch

import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineProvider
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.ServiceFact
import com.glyphdraft.core.Settings
import com.glyphdraft.core.stub.InMemoryApiKeyStore
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.ui.state.Activity
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppLayout
import com.glyphdraft.ui.state.FakeInstaller
import com.glyphdraft.ui.state.FakePicker
import com.glyphdraft.ui.state.FakeSaver
import com.glyphdraft.ui.state.FakeSettingsStore
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.state.Message
import com.glyphdraft.ui.state.Screen
import com.glyphdraft.ui.state.SettingsPage
import com.glyphdraft.ui.state.Source
import com.glyphdraft.ui.state.failed
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val service =
    OnlineReader("alpha", "Alpha", OnlineModels(OnlineModel("model", "Model")), "https://example.test/terms", ServiceFact.OpenAiGetsImage)
private val toGerman = StubModelCatalog.translationPack(Language.English, Language.German, 100)
private val toFrench = StubModelCatalog.translationPack(Language.English, Language.French, 100)

internal class FakeBatchFiles : BatchFilePicker {
    var chosen: ChosenFiles? = null
    var folder: String? = "D:/Texts"
    val opened = ArrayList<String>()
    var folderAsked = 0
    var openOutcome: Outcome<Unit> = Outcome.Success(Unit)

    override suspend fun chooseFiles(): Outcome<ChosenFiles?> = Outcome.Success(chosen)

    override suspend fun chooseFolder(current: String?): Outcome<String?> {
        folderAsked++
        return Outcome.Success(folder)
    }

    override suspend fun openFolder(folder: String): Outcome<Unit> {
        opened.add(folder)
        return openOutcome
    }
}

/** The batch within the app: its questions, and how it shares the engines and the screen with the studio. */
@OptIn(ExperimentalCoroutinesApi::class)
class BatchControllerTest {
    private val engine = NamedEngine()
    private val online = NamedEngine()
    private val translator = NamedTranslator()
    private val results = FakeResults()
    private val files = FakeBatchFiles()
    private val keys = InMemoryApiKeyStore()
    private val saver = FakeSaver()
    private val readers = StubModelCatalog.defaultPacks()
    private var catalog = catalogWith(readers + toGerman)
    private val installer = FakeInstaller { catalog }

    private fun catalogWith(installed: List<ModelPack>) = StubModelCatalog(readers + toGerman + toFrench, installed.map { it.id }.toSet())

    private fun TestScope.app(stored: Settings = Settings()): AppController {
        val app =
            AppController(
                this,
                engine,
                translator,
                FakePicker(),
                saver,
                catalog,
                installer,
                FakeSettingsStore(stored),
                OnlineReading(listOf(OnlineProvider(service) { online }), keys),
                layout = AppLayout.Pc,
                batchHost = BatchHost(files, results),
            )
        advanceUntilIdle()
        return app
    }

    private val AppController.many: BatchController get() = assertNotNull(batch)

    private fun image(name: String) =
        BatchFile(name, name, InputKind.Image) { Outcome.Success(Source.Image(ImageInput(name, byteArrayOf(1)))) }

    private fun TestScope.add(app: AppController, names: String, leftOut: List<String> = emptyList()) {
        app.many.takeFiles { Outcome.Success(ChosenFiles(names.split(' ').map(::image), leftOut)) }
        advanceUntilIdle()
    }

    private fun TestScope.start(app: AppController) {
        app.many.start()
        advanceUntilIdle()
    }

    private fun TestScope.answer(app: AppController, yes: Boolean) {
        app.many.answer(yes)
        advanceUntilIdle()
    }

    private fun AppController.states(): String = many.state.value.entries.joinToString(" ") { "${it.id}:${it.state}" }

    private fun AppController.order(): String = many.state.value.entries.joinToString(" ") { it.id }

    private val AppController.question: BatchQuestion? get() = many.view.value.question

    @Test
    fun droppedFilesOpenTheScreenAndTheOnesLeftOutAreNamed() =
        runTest {
            val app = app()

            add(app, "a b", leftOut = listOf("budget.xlsx"))

            assertEquals(Screen.Batch, app.state.value.screen)
            assertEquals(Message.FilesLeftOut(listOf("budget.xlsx")), app.state.value.notice?.message)

            add(app, "a")
            assertEquals(Message.FilesListedAlready, app.state.value.notice?.message)
            assertEquals("a b", app.order())

            app.many.close()
            assertEquals(Screen.Home, app.state.value.screen)
        }

    @Test
    fun aRunOnTheDeviceAsksForTheFolderOnlyAndOnlyOnce() =
        runTest {
            val app = app()
            add(app, "a b")
            files.folder = null

            start(app)
            assertEquals("a:Waiting b:Waiting", app.states())
            assertNull(app.question)

            files.folder = "D:/Texts"
            start(app)
            assertEquals("a:Done b:Done", app.states())
            assertEquals("D:/Texts", results.places.last().folder)

            app.many.doAllAgain()
            start(app)
            assertEquals("a:Done b:Done", app.states())
            assertEquals(2, files.folderAsked)
        }

    @Test
    fun aServiceNeedsAKeyThenTheConsentThenAYesToTheStart() =
        runTest {
            val app = app(Settings(onlineReader = service.id))
            add(app, "a b")

            start(app)
            assertEquals(SettingsPage.ApiKeys, app.state.value.settingsPage)
            assertEquals(Message.KeyNeededForBatch("Alpha"), app.state.value.notice?.message)
            app.saveApiKey(service.id, "key") {}
            advanceUntilIdle()
            app.back()
            assertEquals(Screen.Batch, app.state.value.screen)

            start(app)
            assertEquals(OnlineStep.Reading, assertIs<BatchQuestion.Consent>(app.question).request.step)
            answer(app, yes = false)
            assertEquals("a:Waiting b:Waiting", app.states())

            start(app)
            answer(app, yes = true)
            val plan = assertIs<BatchQuestion.Start>(app.question).plan
            assertEquals(2, plan.images)
            assertEquals(listOf("Alpha"), plan.services.map { it.name })
            assertTrue(online.read.isEmpty())
            answer(app, yes = true)

            assertEquals("a:Done b:Done", app.states())
            assertEquals(listOf("a", "b"), online.read)
            assertTrue(engine.read.isEmpty())
        }

    @Test
    fun continueAsksAgainOnlyWhenTheServicesOrTheLanguageChanged() =
        runTest {
            keys.save(service.id, "key")
            val app = app(Settings(onlineReader = service.id, serviceConsents = setOf(service.id)))
            add(app, "a b c")
            online.gates["a"] = CompletableDeferred()
            online.gates["b"] = CompletableDeferred()

            app.many.start()
            runCurrent()
            app.many.answer(true)
            runCurrent()
            app.many.cancel()
            online.gates.getValue("a").complete(Unit)
            advanceUntilIdle()
            assertEquals("a:Waiting b:Waiting c:Waiting", app.states())

            app.many.start()
            runCurrent()
            assertNull(app.question)
            assertEquals("a:Done b:Running c:Waiting", app.states())
            app.many.cancel()
            online.gates.getValue("b").complete(Unit)
            advanceUntilIdle()

            app.selectTarget(Language.German)
            start(app)
            assertIs<BatchQuestion.Start>(app.question)
            answer(app, yes = false)
        }

    @Test
    fun missingModelsAreDownloadedAfterAYesAndAFailedDownloadStartsNothing() =
        runTest {
            catalog = catalogWith(emptyList())
            val app = app()
            app.selectLanguage(Language.English)
            app.selectTarget(Language.German)
            add(app, "a")
            installer.outcomes.add(Outcome.Failure("no network"))

            start(app)
            val packs = assertIs<BatchQuestion.Start>(app.question).packs
            assertEquals(listOf(readers.first { Language.English in it.languages }.id, toGerman.id), packs.map { it.id })
            answer(app, yes = true)
            assertNotNull(app.state.value.installPrompt?.error)
            app.dismissInstall()
            advanceUntilIdle()
            assertEquals("a:Waiting", app.states())
            assertTrue(app.many.view.value.canChange(app.many.state.value))

            start(app)
            answer(app, yes = true)
            assertEquals("a:Done", app.states())
            assertEquals("[de] text of a", results.files["a.de"])
        }

    @Test
    fun theStudioOnlyShowsWhileARunGoesOn() =
        runTest {
            val app = app()
            add(app, "a b")
            engine.gates["b"] = CompletableDeferred()

            app.many.start()
            runCurrent()
            app.many.openInStudio("a")
            runCurrent()

            val state = app.state.value
            assertEquals(Screen.Home, state.screen)
            assertEquals("text of a", state.session.working)
            assertFalse(state.canEdit || state.canRecognize || state.canTranslate || state.canOpenFile)
            assertTrue(state.canSaveText)
            app.saveText()
            app.recognize()
            app.openSettings()
            runCurrent()
            assertEquals("text of a", saver.savedText)
            assertEquals(listOf("a", "b"), engine.read)

            engine.gates.getValue("b").complete(Unit)
            advanceUntilIdle()
            assertTrue(app.state.value.canEdit)
            assertEquals("a:Done b:Done", app.states())
        }

    @Test
    fun aRunWaitsForTheEngineOfACancelledStep() =
        runTest {
            val app = app()
            app.pickImage()
            advanceUntilIdle()
            engine.gates["photo.png"] = CompletableDeferred()
            app.recognize()
            runCurrent()
            app.cancelRecognition()
            runCurrent()
            assertEquals(Activity.Cancelling, app.state.value.activity)

            app.many.takeFiles { Outcome.Success(ChosenFiles(listOf(image("a")), emptyList())) }
            runCurrent()
            app.many.start()
            runCurrent()
            assertTrue(app.state.value.batchRuns)
            assertEquals(listOf("photo.png"), engine.read)

            engine.gates.getValue("photo.png").complete(Unit)
            advanceUntilIdle()
            assertEquals(listOf("photo.png", "a"), engine.read)
            assertFalse(app.state.value.busy)
        }

    @Test
    fun theWorkIsStoppedOnlyWhenTheEngineOfARunOrOfACancelledStepHasStopped() =
        runTest {
            val app = app()
            add(app, "a b")
            engine.gates["a"] = CompletableDeferred()
            app.many.start()
            runCurrent()
            val batchStops = launch { app.stopWork() }
            runCurrent()
            assertTrue(batchStops.isActive)
            engine.gates.getValue("a").complete(Unit)
            advanceUntilIdle()
            assertTrue(batchStops.isCompleted)
            assertEquals("a:Waiting b:Waiting", app.states())

            app.many.close()
            app.pickImage()
            advanceUntilIdle()
            engine.gates["photo.png"] = CompletableDeferred()
            app.recognize()
            runCurrent()
            val stepStops = launch { app.stopWork() }
            runCurrent()
            assertTrue(stepStops.isActive)
            engine.gates.getValue("photo.png").complete(Unit)
            advanceUntilIdle()
            assertTrue(stepStops.isCompleted)
            assertEquals(listOf("a", "photo.png"), engine.read)
        }

    @Test
    fun aResultIsShownWithItsTranslationButNotOverTheUsersWordsWithoutAQuestion() =
        runTest {
            val app = app()
            app.selectTarget(Language.German)
            add(app, "a")
            start(app)
            app.many.close()
            app.edits.edit("my words")
            app.many.open()

            app.many.openInStudio("a")
            advanceUntilIdle()
            assertEquals(BatchQuestion.Replace("a", typed = true), app.question)
            answer(app, yes = false)
            assertEquals("my words", app.state.value.session.working)

            app.many.openInStudio("a")
            advanceUntilIdle()
            answer(app, yes = true)
            val session = app.state.value.session
            assertEquals("text of a", session.working)
            assertEquals("[de] text of a", session.translation?.text)
            assertFalse(session.isOutdated)
            assertEquals("a", session.source?.name)
        }

    @Test
    fun atTheEndTheMissingModelsAreOfferedAndTheFilesAreFinished() =
        runTest {
            val app = app()
            app.selectTarget(Language.French)
            add(app, "a b")

            start(app)
            assertEquals("a:Untranslated b:Untranslated", app.states())
            assertEquals(BatchQuestion.TranslateRest(listOf("a", "b"), listOf(toFrench)), app.question)
            answer(app, yes = false)
            assertEquals(emptyList(), app.many.state.value.entries.filter { it.canRetry(app.state.value) })

            app.many.translateRest()
            advanceUntilIdle()
            answer(app, yes = true)
            assertEquals("a:Done b:Done", app.states())
            assertEquals(listOf("a", "b"), engine.read)
            assertEquals("[fr] text of a", results.files["a.fr"])
        }

    @Test
    fun nobodyIsAskedAboutMissingModelsAwayFromTheList() =
        runTest {
            val app = app()
            app.selectTarget(Language.French)
            add(app, "a")
            engine.gates["a"] = CompletableDeferred()
            app.many.start()
            runCurrent()
            app.many.close()

            engine.gates.getValue("a").complete(Unit)
            advanceUntilIdle()

            assertNull(app.question)
            assertEquals(listOf(toFrench), app.many.state.value.packsStillMissing(app.state.value))
        }

    @Test
    fun aJoinedFileThatWasBegunKeepsItsKindAndItsLanguage() =
        runTest {
            val app = app()
            app.selectTarget(Language.German)
            add(app, "a")
            app.many.setJoined(true)
            app.many.setJoinedName("book")
            start(app)
            val saved = assertNotNull(app.many.state.value.entries.single().saved)
            assertEquals(ResultPlace("D:/Texts", "book"), results.places.last())
            // The fake names a file of its own for each input; the writer of the desktop says that it is a joined one.
            assertFalse(saved.joined)

            val begun = BatchState(app.many.state.value.entries.map { it.copy(saved = saved.copy(joined = true)) })
            val view = app.many.view.value
            app.selectTarget(Language.French)
            assertTrue(view.isFixed(begun))
            assertEquals(Language.German, view.targetOf(begun, app.state.value))
            assertEquals(Language.French, view.targetOf(BatchState(begun.entries.map { BatchEntry(it.file) }), app.state.value))
        }

    @Test
    fun selectedFilesMoveTogetherAndNothingMovesUnderAFilter() =
        runTest {
            val app = app()
            engine.answers["c"] = Outcome.Failure("broken")
            add(app, "a b c d")
            val edits = app.many.edits

            edits.click("c")
            edits.click("d", adds = true)
            edits.move("d", up = true)
            assertEquals("a c d b", app.order())
            edits.moveBeside("c", target = "a", after = false)
            assertEquals("c d a b", app.order())
            edits.moveBeside("c", target = "d", after = true)
            assertEquals("c d a b", app.order())
            edits.sortByName()

            start(app)
            edits.show(FileState.Failed)
            edits.selectAll()
            assertEquals(setOf("c"), app.many.view.value.selection.ids)
            edits.moveSelected(up = true)
            assertEquals("a b c d", app.order())
        }

    @Test
    fun oneFileIsRemovedAtOnceAndSeveralAfterAQuestion() =
        runTest {
            val app = app()
            add(app, "a b c d")
            val edits = app.many.edits

            edits.remove("a")
            assertEquals("b c d", app.order())

            edits.click("b")
            edits.click("c", reaches = true)
            edits.removeSelected()
            advanceUntilIdle()
            assertEquals(BatchQuestion.Remove(count = 2, unfinished = 0), app.question)
            answer(app, yes = false)
            assertEquals("b c d", app.order())
            edits.removeSelected()
            advanceUntilIdle()
            answer(app, yes = true)
            assertEquals("d", app.order())
            assertEquals(0, app.many.view.value.selection.size)

            edits.emptyList()
            advanceUntilIdle()
            assertEquals(BatchQuestion.EmptyList(count = 1, unfinished = 0), app.question)
            answer(app, yes = true)
            assertEquals("", app.order())
        }

    @Test
    fun aFolderThatCannotBeShownIsReported() =
        runTest {
            val app = app()
            val problem = FileProblem.FolderNotOpened("D:/Texts", "gone")
            files.openOutcome = Outcome.Failure(problem)
            app.many.openFolder()
            assertTrue(files.opened.isEmpty())

            app.many.chooseFolder()
            advanceUntilIdle()
            app.many.openFolder()
            advanceUntilIdle()

            assertEquals(listOf("D:/Texts"), files.opened)
            assertEquals(failed(problem), app.state.value.notice)
        }
}
