package com.glyphdraft.ui.batch

import com.glyphdraft.core.ApiKeyProblem
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioProblem
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImageProblem
import com.glyphdraft.core.Language
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.OnlineTranslation
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PageText
import com.glyphdraft.core.Problem
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.ServiceFact
import com.glyphdraft.core.Settings
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.Translation
import com.glyphdraft.core.TranslationProblem
import com.glyphdraft.core.Translator
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.ui.state.ConsentRequest
import com.glyphdraft.ui.state.FakeAudioPicker
import com.glyphdraft.ui.state.FakeRecognizer
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.state.OnlineService
import com.glyphdraft.ui.state.Source
import com.glyphdraft.ui.state.SpeechInput
import com.glyphdraft.ui.state.StepChoices
import com.glyphdraft.ui.state.WorkSteps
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
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val models = OnlineModels(OnlineModel("model", "Model"), emptyList())
private const val TERMS = "https://example.test/terms"
private val onlineReader = OnlineReader("alpha", "Alpha", models, TERMS, ServiceFact.OpenAiGetsImage)
private val onlineTranslator = OnlineTranslator("gamma", "Gamma", models, TERMS, ServiceFact.OpenAiGetsText)
private val englishToGerman = StubModelCatalog.translationPack(Language.English, Language.German, 100)
private val englishToFrench = StubModelCatalog.translationPack(Language.English, Language.French, 100)

private val broken = Problem.Other("broken")
private val noCredit = OnlineProblem.NoCredit("Alpha")
private val rejected = OnlineProblem.Rejected("Alpha", 400, "limit reached")

internal fun english(text: String) = RecognitionResult(text, Language.English, detected = true)

internal fun textOf(name: String) = "text of $name"

/** Reads each image as its [answers] say, by name; one without an answer has the text "text of (name)". */
internal class NamedEngine : OcrEngine {
    val answers = HashMap<String, Outcome<RecognitionResult>>()
    val read = ArrayList<String>()

    /** Waited on in the image of this name, like a native step that "Cancel" cannot interrupt. */
    var gates = HashMap<String, CompletableDeferred<Unit>>()

    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> {
        read.add(image.name)
        withContext(NonCancellable) { gates[image.name]?.await() }
        return answers[image.name] ?: Outcome.Success(english(textOf(image.name)))
    }
}

internal class NamedTranslator : Translator {
    val problems = HashMap<String, Problem>()
    val translated = ArrayList<String>()

    override suspend fun translate(text: String, from: Language, to: Language): Outcome<Translation> {
        translated.add(text)
        return problems[text]?.let { Outcome.Failure(it) } ?: Outcome.Success(Translation("[${to.code}] $text", from, to, listOf(from, to)))
    }
}

/** Keeps the texts by file name, as the folder would. */
internal class FakeResults : BatchResults {
    val files = LinkedHashMap<String, String>()
    val lists = ArrayList<String>()
    val places = ArrayList<ResultPlace>()
    var problem: Problem? = null
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun save(entry: BatchEntry, all: List<BatchEntry>, place: ResultPlace): Outcome<SavedFiles?> {
        gate?.await()
        problem?.let { return Outcome.Failure(it) }
        lists.add(all.joinToString(" ") { "${it.id}:${it.state}" })
        places.add(place)
        val text = entry.text ?: return Outcome.Success(null)
        val written = listOfNotNull(entry.id to text.working, entry.translation?.let { "${entry.id}.${it.to.code}" to it.text })
        files.putAll(written)
        return Outcome.Success(SavedFiles(place.folder, written.first().first, written.getOrNull(1)?.first))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class BatchFlowTest {
    private val engine = NamedEngine()
    private val recognizer = FakeRecognizer()
    private val translator = NamedTranslator()
    private val results = FakeResults()
    private val catalog = StubModelCatalog(StubModelCatalog.defaultPacks() + englishToGerman + englishToFrench, setOf(englishToGerman.id))
    private val opened = ArrayList<String>()
    private var choices = StepChoices()
    private var target: Language? = null
    private var place = ResultPlace("first")

    private fun image(name: String) =
        BatchFile(name, name, InputKind.Image) {
            opened.add(name)
            Outcome.Success(Source.Image(ImageInput(name, byteArrayOf(1))))
        }

    private fun audio(name: String) =
        BatchFile(name, name, InputKind.Audio) {
            Outcome.Success(Source.Audio(AudioInput(name, 1) { Outcome.Failure("the fake recognizer opens nothing") }))
        }

    private fun TestScope.flowOf(vararg files: BatchFile): BatchFlow {
        val steps =
            WorkSteps(
                engine,
                OnlineReading.None,
                translator,
                OnlineTranslation.None,
                SpeechInput(FakeAudioPicker(), recognizer),
                catalog,
            )
        return BatchFlow(this, steps, results, { choices }, { target }, { place }).also { it.add(files.toList()) }
    }

    private fun TestScope.flowOfImages(names: String): BatchFlow = flowOf(*names.split(' ').map(::image).toTypedArray())

    private fun TestScope.startAndWait(flow: BatchFlow) {
        flow.start()
        advanceUntilIdle()
    }

    private fun BatchFlow.states(): String = state.value.entries.joinToString(" ") { "${it.id}:${it.state}" }

    private fun BatchFlow.entry(id: String): BatchEntry = state.value.entries.first { it.id == id }

    @Test
    fun filesAreWorkedThroughInTheOrderOfTheListAndSavedAtOnce() =
        runTest {
            target = Language.German
            recognizer.outcome = Outcome.Success(english("spoken"))
            val flow = flowOf(image("b"), audio("a"), image("c"))
            flow.moveByOne(setOf("c"), up = true)

            startAndWait(flow)

            assertEquals("a:Done c:Done b:Done", flow.states())
            assertEquals(RunEnd.Finished, flow.state.value.end)
            assertEquals(BatchActivity.Idle, flow.state.value.activity)
            val saved = listOf("a" to "spoken", "a.de" to "[de] spoken", "c" to "text of c", "c.de" to "[de] text of c", "b" to "text of b", "b.de" to "[de] text of b")
            assertEquals(saved, results.files.toList())
            assertEquals(listOf("b", "b.de"), flow.entry("b").saved?.names)
            assertEquals("a:Running c:Waiting b:Waiting", results.lists.first())
        }

    @Test
    fun aFileIsOpenedOnlyAtItsTurn() =
        runTest {
            engine.gates["a"] = CompletableDeferred()
            val flow = flowOfImages("a b")

            flow.start()
            runCurrent()

            assertEquals(listOf("a"), opened)
            assertEquals("a:Running b:Waiting", flow.states())
            engine.gates.getValue("a").complete(Unit)
            advanceUntilIdle()
            assertEquals(listOf("a", "b"), opened)
        }

    @Test
    fun whatBecomesOfAFileFollowsFromItsText() =
        runTest {
            val doubted = english("?").copy(lowQuality = true)
            val german = RecognitionResult("hallo", Language.German, detected = true)
            val corrected = english("teh").copy(corrected = Outcome.Success(PageText("the", "the")))
            // the text read, the target, the state, what is saved
            val cases =
                listOf(
                    listOf(english("hello"), null, FileState.Done, listOf("hello")),
                    listOf(english("hello"), Language.German, FileState.Done, listOf("hello", "[de] hello")),
                    listOf(corrected, Language.German, FileState.Done, listOf("the", "[de] the")),
                    listOf(german, Language.German, FileState.Done, listOf("hallo")),
                    listOf(doubted, Language.German, FileState.Doubtful, listOf("?")),
                    listOf(doubted, null, FileState.Doubtful, listOf("?")),
                    listOf(english("hello"), Language.French, FileState.Untranslated, listOf("hello")),
                )

            for ((read, into, state, saved) in cases) {
                results.files.clear()
                engine.answers["a"] = Outcome.Success(read as RecognitionResult)
                target = into as Language?
                val flow = flowOfImages("a")

                startAndWait(flow)

                assertEquals(state, flow.entry("a").state, "$read into $into")
                assertEquals(saved, results.files.values.toList(), "$read into $into")
            }
        }

    @Test
    fun aFaultOfOneFileIsNotedAndTheRunGoesOn() =
        runTest {
            target = Language.German
            engine.answers["a"] = Outcome.Failure(ImageProblem.NoText)
            translator.problems[textOf("c")] = OnlineProblem.LinesNotKept("Gamma")
            recognizer.outcome = Outcome.Success(english(" "))
            val gone = BatchFile("b", "b", InputKind.Image) { Outcome.Failure(FileProblem.Missing("b")) }
            val flow = flowOf(image("a"), gone, image("c"), audio("d"), image("e"))

            startAndWait(flow)

            assertEquals("a:Failed b:Failed c:Untranslated d:Failed e:Done", flow.states())
            val problems = listOf(ImageProblem.NoText, FileProblem.Missing("b"), OnlineProblem.LinesNotKept("Gamma"), AudioProblem.NoSpeech("d"), null)
            assertEquals(problems, flow.state.value.entries.map { it.problem })
            assertEquals(textOf("c"), results.files["c"])
            assertEquals(RunEnd.Finished, flow.state.value.end)
        }

    @Test
    fun aFaultThatWouldHitEveryFilePausesTheRunAndContinueGoesOn() =
        runTest {
            val faults =
                listOf(
                    noCredit,
                    OnlineProblem.NoAnswer(OnlineStep.Reading),
                    OnlineProblem.KeyRefused("Alpha"),
                    OnlineProblem.StoppedAfter(OnlineProblem.DailyLimit("Alpha"), 5.minutes),
                    OnlineProblem.InPart(OnlineProblem.Billing("Alpha", null), 2, 3),
                    ApiKeyProblem.Missing("Alpha", OnlineStep.Reading),
                    Problem.UnknownService("alpha"),
                )

            for (fault in faults) {
                engine.answers["b"] = Outcome.Failure(fault)
                val flow = flowOfImages("a b c")

                startAndWait(flow)

                assertEquals("a:Done b:Waiting c:Waiting", flow.states(), "$fault")
                assertEquals(RunEnd.Paused(PauseReason.Fault(fault)), flow.state.value.end)

                engine.answers.clear()
                engine.read.clear()
                startAndWait(flow)

                assertEquals("a:Done b:Done c:Done", flow.states(), "$fault")
                assertEquals(listOf("b", "c"), engine.read)
                assertEquals(RunEnd.Finished, flow.state.value.end)
            }
        }

    @Test
    fun aFaultOfUnclearReachPausesTheRunWhenItComesThreeTimesInARow() =
        runTest {
            // the files whose request is refused, the states, whether the run is paused
            val cases =
                listOf(
                    Triple("a", "a:Failed b:Done c:Done d:Done e:Done", false),
                    Triple("a b d e", "a:Failed b:Failed c:Done d:Failed e:Failed", false),
                    Triple("b c d", "a:Done b:Failed c:Failed d:Failed e:Waiting", true),
                    // Nothing is left to save from the fault.
                    Triple("c d e", "a:Done b:Done c:Failed d:Failed e:Failed", false),
                )

            for ((refused, states, paused) in cases) {
                engine.answers.clear()
                refused.split(' ').forEach { engine.answers[it] = Outcome.Failure(rejected) }
                val flow = flowOfImages("a b c d e")

                startAndWait(flow)

                assertEquals(states, flow.states(), refused)
                val end = if (paused) RunEnd.Paused(PauseReason.Fault(rejected)) else RunEnd.Finished
                assertEquals(end, flow.state.value.end, refused)
            }
        }

    @Test
    fun aTextThatWasReadIsNotReadAgainAfterAPause() =
        runTest {
            target = Language.German
            translator.problems[textOf("a")] = noCredit
            val flow = flowOfImages("a b")

            startAndWait(flow)

            assertEquals("a:Waiting b:Waiting", flow.states())
            assertEquals(mapOf("a" to textOf("a")), results.files.toMap())

            translator.problems.clear()
            startAndWait(flow)

            assertEquals("a:Done b:Done", flow.states())
            assertEquals(listOf("a", "b"), engine.read)
            assertEquals(listOf("a", "a.de"), flow.entry("a").saved?.names)
        }

    @Test
    fun aResultThatCannotBeSavedPausesTheRunAndIsSavedLater() =
        runTest {
            target = Language.German
            val full = FileProblem.NotSaved("a.txt", "disk full")
            val flow = flowOfImages("a b")
            results.problem = full

            startAndWait(flow)

            assertEquals("a:Waiting b:Waiting", flow.states())
            assertEquals(RunEnd.Paused(PauseReason.Fault(full)), flow.state.value.end)

            results.problem = null
            place = ResultPlace("second")
            startAndWait(flow)

            assertEquals("a:Done b:Done", flow.states())
            assertEquals(listOf("a", "b"), engine.read)
            assertEquals(4, results.files.size)
            assertEquals(listOf(place), results.places.distinct())
        }

    @Test
    fun aMissingConsentPausesTheRunAlsoWhenItIsWithdrawnDuringIt() =
        runTest {
            target = Language.German
            val agreed = Settings(serviceConsents = setOf(onlineTranslator.id))
            // the choices, the request that the run stops at, the texts read
            val cases =
                listOf(
                    Triple(StepChoices(reader = onlineReader), ConsentRequest(OnlineService("alpha", "Alpha"), OnlineStep.Reading), emptyList()),
                    Triple(
                        StepChoices(agreed, translator = onlineTranslator),
                        ConsentRequest(OnlineService("gamma", "Gamma"), OnlineStep.Translation),
                        listOf("a"),
                    ),
                )

            for ((chosen, request, read) in cases) {
                choices = chosen
                engine.read.clear()
                engine.gates["a"] = CompletableDeferred()
                val flow = flowOfImages("a b")
                flow.start()
                runCurrent()

                choices = chosen.copy(settings = Settings())
                engine.gates.getValue("a").complete(Unit)
                advanceUntilIdle()

                assertEquals("a:Waiting b:Waiting", flow.states())
                assertEquals(RunEnd.Paused(PauseReason.Consent(request)), flow.state.value.end)
                assertEquals(read, engine.read)
                assertEquals(emptyList(), translator.translated)
            }
        }

    @Test
    fun cancelKeepsWhatIsDoneAndLocksTheListUntilTheEngineHasStopped() =
        runTest {
            engine.gates["b"] = CompletableDeferred()
            val flow = flowOfImages("a b c")
            flow.start()
            runCurrent()

            flow.cancel()
            runCurrent()

            assertEquals(BatchActivity.Stopping, flow.state.value.activity)
            flow.start()
            flow.clear()
            assertEquals("a:Done b:Running c:Waiting", flow.states())

            engine.gates.getValue("b").complete(Unit)
            advanceUntilIdle()

            assertEquals("a:Done b:Waiting c:Waiting", flow.states())
            assertEquals(RunEnd.Cancelled, flow.state.value.end)
            assertEquals(BatchActivity.Idle, flow.state.value.activity)
            assertEquals(setOf("a"), results.files.keys)

            startAndWait(flow)
            assertEquals("a:Done b:Done c:Done", flow.states())
        }

    @Test
    fun cancelRightAfterTheStartFreesTheList() =
        runTest {
            engine.gates["a"] = CompletableDeferred()
            val flow = flowOfImages("a")

            flow.start()
            flow.cancel()
            engine.gates.getValue("a").complete(Unit)
            advanceUntilIdle()

            assertEquals("a:Waiting", flow.states())
            assertEquals(BatchActivity.Idle, flow.state.value.activity)
        }

    @Test
    fun aResultThatIsBeingWrittenWhenTheRunIsCancelledIsKept() =
        runTest {
            results.gate = CompletableDeferred()
            val flow = flowOfImages("a b")
            flow.start()
            runCurrent()

            flow.cancel()
            results.gate?.complete(Unit)
            advanceUntilIdle()

            assertEquals("a:Done b:Waiting", flow.states())
            assertEquals(listOf("a"), flow.entry("a").saved?.names)
            assertEquals(RunEnd.Cancelled, flow.state.value.end)
        }

    @Test
    fun tryAgainRepeatsOnlyTheFailedFilesThatWereChosen() =
        runTest {
            listOf("a", "c").forEach { engine.answers[it] = Outcome.Failure(broken) }
            val flow = flowOfImages("a b c")
            startAndWait(flow)
            engine.answers.clear()
            engine.read.clear()

            flow.retry(setOf("a", "b"))
            advanceUntilIdle()

            assertEquals("a:Done b:Done c:Failed", flow.states())
            assertEquals(listOf("a"), engine.read)
            assertNull(flow.entry("a").problem)
            assertEquals(RunEnd.Finished, flow.state.value.end)
        }

    @Test
    fun continueTakesTheFilesThatAStoppedTryDidNotReach() =
        runTest {
            listOf("a", "b").forEach { engine.answers[it] = Outcome.Failure(broken) }
            val flow = flowOfImages("a b")
            startAndWait(flow)

            engine.answers["a"] = Outcome.Failure(noCredit)
            flow.retry(setOf("a", "b"))
            advanceUntilIdle()
            assertEquals("a:Waiting b:Waiting", flow.states())

            engine.answers.clear()
            startAndWait(flow)
            assertEquals("a:Done b:Done", flow.states())
        }

    @Test
    fun theBatchIsNotFinishedWhileOtherFilesWait() =
        runTest {
            engine.answers["a"] = Outcome.Failure(broken)
            engine.answers["b"] = Outcome.Failure(noCredit)
            val flow = flowOfImages("a b")
            startAndWait(flow)
            engine.answers.clear()

            flow.retry(setOf("a"))
            advanceUntilIdle()

            assertEquals("a:Done b:Waiting", flow.states())
            assertNull(flow.state.value.end)
        }

    @Test
    fun aFileWhoseModelWasMissingIsOnlyTranslatedIntoTheLanguageItWasAskedFor() =
        runTest {
            target = Language.French
            val flow = flowOfImages("a b")
            startAndWait(flow)
            assertEquals("a:Untranslated b:Untranslated", flow.states())
            assertEquals(listOf(englishToFrench), flow.state.value.missingPacks)

            catalog.markInstalled(englishToFrench.id)
            target = Language.German
            flow.retry(setOf("a", "b"))
            advanceUntilIdle()

            assertEquals("a:Done b:Done", flow.states())
            assertEquals(listOf("a", "b"), engine.read)
            assertEquals("[fr] text of a", results.files["a.fr"])
            assertEquals(emptyList(), flow.state.value.missingPacks)
        }

    @Test
    fun aPairThatNoModelTranslatesIsNotOfferedForDownload() =
        runTest {
            target = Language.Hebrew
            val flow = flowOfImages("a")

            startAndWait(flow)

            assertEquals(TranslationProblem.NoRoute(Language.English, Language.Hebrew), flow.entry("a").problem)
            assertEquals(emptyList(), flow.state.value.missingPacks)
        }

    @Test
    fun theProgressOfAudioShowsWhileItIsWrittenDown() =
        runTest {
            val report = SpeechProgress(12.seconds, 60.seconds)
            recognizer.progress = report
            recognizer.lateReport = SpeechProgress(13.seconds, 60.seconds)
            recognizer.gate = CompletableDeferred()
            val flow = flowOf(audio("a"))

            flow.start()
            runCurrent()
            assertEquals(report, flow.state.value.progress)

            flow.cancel()
            recognizer.gate?.complete(Unit)
            advanceUntilIdle()
            assertNull(flow.state.value.progress)
        }

    @Test
    fun doAllAgainMakesEveryFileWaitAndForgetsItsResult() =
        runTest {
            val flow = flowOfImages("a b")
            startAndWait(flow)

            flow.doAllAgain()

            assertEquals("a:Waiting b:Waiting", flow.states())
            assertNull(flow.entry("a").saved)
            assertNull(flow.entry("a").text)
            startAndWait(flow)
            assertEquals(listOf("a", "b", "a", "b"), engine.read)
        }

    @Test
    fun theListIsChangedOnlyWhileNothingRuns() =
        runTest {
            engine.gates["b"] = CompletableDeferred()
            val flow = flowOfImages("b a10 a2")
            flow.moveBeside(setOf("b"), "a2", after = false)
            assertEquals("b:Waiting a2:Waiting a10:Waiting", flow.states())
            flow.start()
            runCurrent()

            flow.add(listOf(image("z")))
            flow.remove(setOf("a2"))
            flow.sortByName()
            flow.moveByOne(setOf("a10"), up = true)
            flow.doAllAgain()
            assertEquals("b:Running a2:Waiting a10:Waiting", flow.states())

            engine.gates.getValue("b").complete(Unit)
            advanceUntilIdle()
            flow.sortByName()
            flow.remove(setOf("a10"))
            assertEquals("a2:Done b:Done", flow.states())
            flow.clear()
            assertEquals(BatchState(), flow.state.value)
        }
}
