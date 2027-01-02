package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineRecognition
import com.glyphdraft.core.OnlineRecognitionProvider
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.OnlineTranslation
import com.glyphdraft.core.OnlineTranslationProvider
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.PackName
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.RecordingProblem
import com.glyphdraft.core.ServiceFact
import com.glyphdraft.core.Settings
import com.glyphdraft.core.stub.StubModelCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

private val speechModel =
    ModelPack("speech-small", PackName.MoreAccurateSpeech, Language.Supported.toSet(), 250, kind = PackKind.Speech, preferred = true)
private val voiceDetector = ModelPack("voice", PackName.VoiceDetector, emptySet(), 2, kind = PackKind.VoiceDetection)
private val toGerman = StubModelCatalog.translationPack(Language.English, Language.German, 100)
private const val TYPED_TEXT = "my own words"

private val alpha = OnlineRecognizer("alpha", "Alpha", ServiceFact.OpenAiSpeechPrice, "https://example.test/a", ServiceFact.OpenAiGetsAudio)
private val beta =
    OnlineTranslator("beta", "Beta", OnlineModels(OnlineModel("one", "One")), "https://example.test/b", ServiceFact.GoogleGetsText)

/** Recording in the studio: what is asked before it, and what becomes of it (decision 0077). */
@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerRecordingTest {
    private val recorder = FakeAudioRecorder()
    private val live = FakeLiveRecognizer()
    private val audioSaver = FakeAudioSaver()
    private val recognizer = FakeRecognizer()
    private val translator = FakeTranslator()
    private val audioPicker = FakeAudioPicker()
    private val settingsStore = FakeSettingsStore()
    private var catalog = catalogWith(speechModel, voiceDetector, toGerman)
    private val installer = FakeInstaller { catalog }
    private var names = 0

    private fun catalogWith(vararg installed: ModelPack): StubModelCatalog {
        val reading = StubModelCatalog.defaultPacks()
        return StubModelCatalog(reading + speechModel + voiceDetector + toGerman, (reading + installed).map { it.id }.toSet())
    }

    private fun TestScope.controller(
        recognition: OnlineRecognition = OnlineRecognition.None,
        translation: OnlineTranslation = OnlineTranslation.None,
    ): AppController {
        val controller =
            AppController(
                this,
                FakeEngine(),
                translator,
                FakePicker(),
                FakeSaver(),
                catalog,
                installer,
                settingsStore,
                speech = SpeechInput(audioPicker, recognizer, recognition),
                onlineTranslation = translation,
                layout = AppLayout.Pc,
                recordingHost = RecordingHost(recorder, live, audioSaver) { "recording ${++names}.wav" },
            )
        advanceUntilIdle()
        return controller
    }

    private val AppController.recorder: RecordingController get() = assertNotNull(recording)

    private val AppController.session: WorkSession get() = state.value.session

    private fun TestScope.record(controller: AppController) {
        controller.recorder.record()
        advanceUntilIdle()
    }

    private fun TestScope.stop(controller: AppController) {
        controller.recorder.stop()
        advanceUntilIdle()
    }

    private fun TestScope.answer(controller: AppController, answer: RecordingAnswer) {
        controller.recorder.answer(answer)
        advanceUntilIdle()
    }

    private fun TestScope.write(text: String, language: Language? = Language.English) {
        live.write(text, language)
        advanceUntilIdle()
    }

    @Test
    fun theLiveTextIsTheDraftUntilTheRecordingIsWrittenDownAndTranslated() =
        runTest {
            val controller = controller()
            controller.selectLanguage(Language.English)
            controller.selectTarget(Language.German)
            record(controller)
            assertEquals(Activity.Recording, controller.state.value.activity)
            assertEquals(RecordingPlan(live = true, write = true, translate = true), controller.state.value.recording?.plan)

            write("good mourning")
            assertEquals("good mourning", controller.state.value.shownWords)
            assertEquals(0, recognizer.calls)

            val reading = CompletableDeferred<Unit>()
            recognizer.gate = reading
            stop(controller)
            assertNull(controller.state.value.recording)
            assertEquals(Activity.Recognizing, controller.state.value.activity)
            val draft = assertIs<ReadText>(controller.session.text)
            assertTrue(draft.isDraft)
            assertEquals("good mourning", draft.working)
            assertEquals("recording 1.wav", controller.session.audio?.name)

            reading.complete(Unit)
            advanceUntilIdle()
            val text = assertIs<ReadText>(controller.session.text)
            assertFalse(text.isDraft)
            assertEquals("good morning", text.working)
            assertNotNull(controller.session.translated)
            assertEquals(1, live.stops)
            assertEquals(false, controller.state.value.keptRecording?.isSaved)
        }

    /** Both hold more than a gigabyte of memory. */
    @Test
    fun theSecondReadingWaitsForTheLiveRecognizer() =
        runTest {
            val controller = controller()
            record(controller)
            live.gate = CompletableDeferred()
            stop(controller)
            assertEquals(Activity.Recognizing, controller.state.value.activity)
            assertEquals(0, recognizer.calls)

            live.gate?.complete(Unit)
            advanceUntilIdle()
            assertEquals(1, recognizer.calls)
        }

    @Test
    fun cancelKeepsTheDraftAndTranslatesNothing() =
        runTest {
            for (letsGoFirst in listOf(true, false)) {
                val controller = controller()
                controller.selectTarget(Language.German)
                record(controller)
                write("good mourning")
                val reading = CompletableDeferred<Unit>()
                live.gate = reading.takeUnless { letsGoFirst }
                recognizer.gate = reading
                val calls = recognizer.calls
                stop(controller)
                controller.cancelRecognition()
                assertFalse(controller.state.value.busy)
                reading.complete(Unit)
                advanceUntilIdle()
                assertEquals(Activity.Idle, controller.state.value.activity)
                assertEquals(if (letsGoFirst) 1 else 0, recognizer.calls - calls)
                assertEquals("good mourning", controller.session.working)
                assertTrue(assertIs<ReadText>(controller.session.text).isDraft)
                assertNull(controller.session.translated)
            }
        }

    @Test
    fun whenNothingWasSaidTheEarlierTextComesBack() =
        runTest {
            recognizer.outcome = Outcome.Success(RecognitionResult("", Language.English, detected = true))
            val controller = controller()
            controller.edits.edit(TYPED_TEXT)
            record(controller)
            assertEquals(RecordingQuestion.ReplaceWords(typed = true), controller.state.value.recordingQuestion)
            answer(controller, RecordingAnswer.Yes)
            assertEquals("", controller.state.value.shownWords)
            assertNull(controller.session.text)
            stop(controller)
            assertEquals(TYPED_TEXT, controller.session.working)
            assertEquals(Message.NoSpeechIn("recording 1.wav"), controller.state.value.notice?.message)
        }

    @Test
    fun cancelInAQuestionRecordsNothingAndKeepsTheWords() =
        runTest {
            val controller = controller()
            controller.edits.edit(TYPED_TEXT)
            record(controller)
            assertTrue(controller.state.value.asking)
            answer(controller, RecordingAnswer.Cancel)
            assertNull(recorder.running)
            assertEquals(TYPED_TEXT, controller.session.working)
            assertFalse(controller.state.value.asking)
        }

    private class ModelCase(
        val installed: List<ModelPack>,
        val language: Language?,
        val target: Language?,
        val asked: RecordingQuestion.Download?,
        val without: RecordingPlan,
    )

    @Test
    fun missingModelsAreOneQuestionAndOneCanRecordWithoutThem() =
        runTest {
            val all = listOf(speechModel, voiceDetector, toGerman)
            val english = Language.English
            val german = Language.German
            val cases =
                listOf(
                    ModelCase(all, english, german, null, RecordingPlan(live = true, write = true, translate = true)),
                    ModelCase(all, german, german, null, RecordingPlan(live = true, write = true, translate = false)),
                    ModelCase(
                        emptyList(),
                        english,
                        german,
                        RecordingQuestion.Download(listOf(speechModel, voiceDetector), listOf(toGerman)),
                        RecordingPlan(live = false, write = false, translate = false),
                    ),
                    // Whoever has the speech model of an earlier version lacks only the detector.
                    ModelCase(
                        listOf(speechModel),
                        english,
                        null,
                        RecordingQuestion.Download(listOf(voiceDetector), emptyList()),
                        RecordingPlan(live = false, write = true, translate = false),
                    ),
                    ModelCase(
                        listOf(speechModel, voiceDetector),
                        english,
                        german,
                        RecordingQuestion.Download(emptyList(), listOf(toGerman)),
                        RecordingPlan(live = true, write = true, translate = false),
                    ),
                    // Only the text will tell which model it needs.
                    ModelCase(listOf(speechModel, voiceDetector), null, german, null, RecordingPlan(live = true, write = true, translate = true)),
                )
            for ((index, case) in cases.withIndex()) {
                catalog = catalogWith(*case.installed.toTypedArray())
                val controller = controller()
                controller.selectLanguage(case.language)
                controller.selectTarget(case.target)
                record(controller)
                assertEquals(case.asked, controller.state.value.recordingQuestion, "case $index")
                if (case.asked != null) {
                    answer(controller, RecordingAnswer.Other)
                }
                assertEquals(case.without, controller.state.value.recording?.plan, "case $index")
                stop(controller)
            }
        }

    @Test
    fun theModelsAreDownloadedBeforeTheRecordingStarts() =
        runTest {
            catalog = catalogWith()
            val controller = controller()
            controller.selectLanguage(Language.English)
            controller.selectTarget(Language.German)
            record(controller)
            installer.gate = CompletableDeferred()
            answer(controller, RecordingAnswer.Yes)
            assertEquals(Activity.Installing, controller.state.value.activity)
            assertNull(recorder.running)

            installer.gate?.complete(Unit)
            advanceUntilIdle()
            assertEquals(listOf(speechModel.id, voiceDetector.id, toGerman.id), installer.installed)
            assertEquals(RecordingPlan(live = true, write = true, translate = true), controller.state.value.recording?.plan)
            stop(controller)
        }

    @Test
    fun aDownloadThatIsCancelledRecordsNothing() =
        runTest {
            catalog = catalogWith()
            val controller = controller()
            record(controller)
            installer.gate = CompletableDeferred()
            answer(controller, RecordingAnswer.Yes)
            controller.dismissInstall()
            advanceUntilIdle()
            assertNull(recorder.running)
            assertTrue(controller.state.value.canRecord)
        }

    @Test
    fun aMicrophoneThatCannotBeUsedIsToldBeforeAnythingIsAsked() =
        runTest {
            val controller = controller()
            controller.edits.edit(TYPED_TEXT)
            recorder.checked = Outcome.Failure(RecordingProblem.NoMicrophone)
            record(controller)
            assertEquals(failed(RecordingProblem.NoMicrophone), controller.state.value.notice)
            assertNull(controller.state.value.recordingQuestion)

            recorder.checked = Outcome.Success(Unit)
            recorder.startProblem = RecordingProblem.MicrophoneTaken
            record(controller)
            answer(controller, RecordingAnswer.Yes)
            assertEquals(failed(RecordingProblem.MicrophoneTaken), controller.state.value.notice)
            assertEquals(TYPED_TEXT, controller.session.working)
            assertEquals(live.starts, live.stops)
            assertEquals(0, recognizer.calls)
            assertFalse(controller.state.value.busy)
        }

    @Test
    fun aRecordingThatEndsByItselfIsWorkedThroughAndSaysWhy() =
        runTest {
            val controller = controller()
            record(controller)
            write("good mourning")
            recorder.pass { it.copy(end = RecordingProblem.DiskFull) }
            advanceUntilIdle()
            assertEquals("good morning", controller.session.working)
            assertEquals(failed(RecordingProblem.DiskFull), controller.state.value.notice)
            assertNotNull(controller.state.value.chosenRecording)
        }

    @Test
    fun aRecordingThatCannotBeFinishedLeavesItsDraft() =
        runTest {
            val controller = controller()
            record(controller)
            write("good mourning")
            val problem = RecordingProblem.NotWritten("gone")
            recorder.stopProblem = problem
            stop(controller)
            assertEquals("good mourning", controller.session.working)
            assertEquals(failed(problem), controller.state.value.notice)
            assertEquals(0, recognizer.calls)
            assertNull(controller.state.value.keptRecording)
        }

    @Test
    fun aDetectedLanguageIsAskedAboutUntilOneIsChosen() =
        runTest {
            val controller = controller()
            record(controller)
            assertNull(controller.state.value.languageToConfirm)
            write("Boker tov", Language.Russian)
            assertEquals(Language.Russian, controller.state.value.languageToConfirm)

            controller.selectLanguage(Language.Hebrew)
            advanceUntilIdle()
            assertNull(controller.state.value.languageToConfirm)
            assertEquals(listOf(null, Language.Hebrew), live.languages)
            assertEquals(Message.SpokenLanguageChanged(Language.Hebrew), controller.state.value.notice?.message)
            stop(controller)
            assertEquals(Language.Hebrew, recognizer.lastHint)
        }

    @Test
    fun theDetectedLanguageIsConfirmedWithoutReadingAnythingAgain() =
        runTest {
            val controller = controller()
            record(controller)
            write("good morning")
            controller.selectLanguage(Language.English)
            assertNull(controller.state.value.languageToConfirm)
            assertEquals(listOf<Language?>(null), live.languages)
            assertNull(controller.state.value.notice)
            stop(controller)
        }

    private class LossCase(val answer: RecordingAnswer, val saves: Outcome<Boolean>, val isLost: Boolean, val isSaved: Boolean)

    private val lossCases =
        listOf(
            LossCase(RecordingAnswer.Yes, Outcome.Success(true), isLost = true, isSaved = true),
            LossCase(RecordingAnswer.Yes, Outcome.Success(false), isLost = false, isSaved = true),
            LossCase(RecordingAnswer.Yes, Outcome.Failure("no room"), isLost = false, isSaved = true),
            LossCase(RecordingAnswer.Other, Outcome.Success(true), isLost = true, isSaved = false),
            LossCase(RecordingAnswer.Cancel, Outcome.Success(true), isLost = false, isSaved = false),
        )

    private suspend fun TestScope.eachLoss(check: suspend (AppController, LossCase, String) -> Unit) {
        for ((index, case) in lossCases.withIndex()) {
            audioSaver.saved.clear()
            recorder.deleted.clear()
            audioSaver.outcome = case.saves
            val controller = controller()
            record(controller)
            stop(controller)
            check(controller, case, "case $index")
            assertEquals(if (case.isSaved) listOf("recording $names.wav") else emptyList(), audioSaver.saved, "case $index")
        }
    }

    @Test
    fun anotherAudioFileTakesThePlaceOfARecordingOnlyWhenTheUserAgrees() =
        runTest {
            eachLoss { controller, case, name ->
                val recorded = controller.session.audio?.name
                controller.pickAudio()
                advanceUntilIdle()
                assertIs<RecordingQuestion.SaveFirst>(controller.state.value.recordingQuestion, name)
                answer(controller, case.answer)
                assertEquals(if (case.isLost) "talk.m4a" else recorded, controller.session.audio?.name, name)
                assertEquals(if (case.isLost) listOf(recorded) else emptyList(), recorder.deleted, name)
                assertEquals(case.isLost, controller.state.value.keptRecording == null, name)
            }
        }

    @Test
    fun theAppClosesOnlyWhenTheUserLetsTheRecordingGo() =
        runTest {
            eachLoss { controller, case, name ->
                val closes = async { controller.mayClose() }
                advanceUntilIdle()
                answer(controller, case.answer)
                assertEquals(case.isLost, closes.await(), name)
                if (case.isLost) {
                    controller.stopWork()
                }
                assertEquals(if (case.isLost) 1 else 0, recorder.deleted.size, name)
            }
        }

    @Test
    fun aDroppedFileAsksTooAndAPictureDoesNot() =
        runTest {
            val controller = controller()
            record(controller)
            stop(controller)
            controller.takeFile { Outcome.Success(Source.Image(photo)) }
            advanceUntilIdle()
            assertNull(controller.state.value.recordingQuestion)
            assertNotNull(controller.state.value.keptRecording)

            controller.takeFile { Outcome.Success(Source.Audio(talk)) }
            advanceUntilIdle()
            answer(controller, RecordingAnswer.Cancel)
            assertEquals(InputKind.Image, controller.session.inputKind)
            assertEquals("recording 1.wav", controller.session.audio?.name)
        }

    @Test
    fun aSavedRecordingIsLetGoWithoutAQuestion() =
        runTest {
            val controller = controller()
            record(controller)
            stop(controller)
            controller.recorder.save()
            advanceUntilIdle()
            assertEquals(true, controller.state.value.keptRecording?.isSaved)
            assertEquals(Message.Saved, controller.state.value.notice?.message)

            controller.chooseInput(InputKind.Image)
            record(controller)
            assertEquals(InputKind.Audio, controller.session.inputKind)
            assertNotNull(recorder.running)
            assertEquals(listOf("recording 1.wav"), recorder.deleted)
            stop(controller)
            assertEquals("recording 2.wav", controller.session.audio?.name)
        }

    @Test
    fun aRecordingGoesOnWhileTheUserIsAskedAboutClosing() =
        runTest {
            val controller = controller()
            record(controller)
            write("good mourning")
            val closes = async { controller.mayClose() }
            advanceUntilIdle()
            assertEquals(RecordingQuestion.CloseWhileRecording, controller.state.value.recordingQuestion)
            recorder.pass()
            answer(controller, RecordingAnswer.Cancel)
            assertFalse(closes.await())
            assertNotNull(controller.state.value.recording)

            val saves = async { controller.mayClose() }
            advanceUntilIdle()
            answer(controller, RecordingAnswer.Yes)
            assertTrue(saves.await())
            assertEquals(listOf("recording 1.wav"), audioSaver.saved)
            assertEquals(0, recognizer.calls)
            assertEquals("good mourning", controller.session.working)
        }

    @Test
    fun closingWithoutSavingEndsTheRecordingAndDeletesIt() =
        runTest {
            val controller = controller()
            record(controller)
            val closes = async { controller.mayClose() }
            advanceUntilIdle()
            answer(controller, RecordingAnswer.Other)
            assertTrue(closes.await())
            controller.stopWork()
            assertNull(recorder.running)
            assertEquals(1, live.stops)
            assertEquals(listOf("recording 1.wav"), recorder.deleted)
            assertEquals(0, recognizer.calls)
        }

    @Test
    fun whatIsSentAfterStopIsAgreedToBeforeRecording() =
        runTest {
            settingsStore.stored = Settings(onlineRecognizer = alpha.id, onlineTranslator = beta.id)
            catalog = catalogWith(speechModel, voiceDetector)
            val controller = controller(
                    OnlineRecognition(listOf(OnlineRecognitionProvider(alpha, recognizer))),
                    OnlineTranslation(listOf(OnlineTranslationProvider(beta) { translator })),
                )
            controller.selectLanguage(Language.English)
            controller.selectTarget(Language.German)
            record(controller)
            assertEquals(Message.KeyNeededToRecord("Alpha"), controller.state.value.notice?.message)
            assertEquals(SettingsPage.ApiKeys, controller.state.value.settingsPage)

            listOf(alpha.id, beta.id).forEach { controller.saveApiKey(it, "key") {} }
            advanceUntilIdle()
            controller.back()
            controller.back()
            record(controller)
            assertConsent("Alpha", OnlineStep.Speech, controller)
            answer(controller, RecordingAnswer.Yes)
            assertConsent("Beta", OnlineStep.Translation, controller)
            answer(controller, RecordingAnswer.Yes)
            assertNotNull(controller.state.value.recording)
            stop(controller)
            assertNull(controller.state.value.consentPrompt)
            assertNotNull(controller.session.translated)
        }

    private fun assertConsent(name: String, step: OnlineStep, controller: AppController) {
        val request = assertIs<RecordingQuestion.Consent>(controller.state.value.recordingQuestion).request
        assertEquals(name to step, request.service.name to request.step)
    }
}
