package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PageText
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.ServiceFact
import com.glyphdraft.core.Settings
import com.glyphdraft.core.Translation
import com.glyphdraft.core.stub.StubModelCatalog
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** The work goes into names and texts and comes back in a new start of the app. */
@OptIn(ExperimentalCoroutinesApi::class)
class KeptWorkTest {
    private val reader =
        OnlineReader("fake", "Fake reader", OnlineModels(OnlineModel("fake-model", "Fake model")), "https://example.test/terms", ServiceFact.OpenAiGetsImage)
    private val started = AppState(onlineReaders = listOf(reader))

    private val doubted =
        RecognitionResult(
            text = "one wrapped\nline",
            language = Language.Hebrew,
            detected = true,
            lowQuality = true,
            runningText = "one wrapped line",
            corrected = Outcome.Success(PageText("One wrapped\nline.", "One wrapped line.")),
            onlineModel = "Fake model",
        )
    private val readText =
        ReadText(
            source = Source.Image(photo),
            result = doubted,
            readBy = reader,
            variant = TextVariant.Corrected,
            edits = mapOf(TextVariant.AsWritten to "one line", TextVariant.Corrected to "שורה אחת\nשנייה"),
        )
    private val translation =
        Translation(
            text = "Eine Zeile",
            from = Language.Hebrew,
            to = Language.German,
            route = listOf(Language.Hebrew, Language.English, Language.German),
            onlineService = "fake",
            onlineModels = listOf("One", "Two"),
        )

    private fun AppState.closedAndStartedAgain(): AppState = started.withKeptWork(workToKeep())

    @Test
    fun aTextThatWasReadComesBackWithItsEditsAndWhatIsKnownAboutIt() {
        val before = started.copy(session = WorkSession(text = readText), tab = WorkTab.Text)

        val after = assertIs<ReadText>(before.closedAndStartedAgain().session.text)

        assertEquals(readText.result, after.result)
        assertEquals(readText.working, after.working)
        assertEquals(readText.variant, after.variant)
        assertEquals(readText.edits, after.edits)
        assertEquals(readText.readBy, after.readBy)
        assertEquals(readText.name, after.name)
    }

    @Test
    fun aMissingCorrectionComesBackWithTheServiceItWasAskedOf() {
        val uncorrected: Outcome<PageText> = Outcome.Failure(OnlineProblem.NoCorrection("Fake"))
        val read = ReadText(Source.Image(photo), doubted.copy(corrected = uncorrected), readBy = reader)

        val after = assertIs<ReadText>(started.copy(session = WorkSession(text = read)).closedAndStartedAgain().session.text)

        assertEquals(uncorrected, after.result.corrected)
    }

    @Test
    fun aTypedTextTheLanguagesAndTheTabComeBack() {
        val before =
            started.copy(
                session = WorkSession(inputKind = InputKind.Audio, text = TypedText("my words", Language.French)),
                language = Language.Russian,
                target = Language.German,
                tab = WorkTab.Translation,
            )

        assertEquals(before, before.closedAndStartedAgain())
    }

    @Test
    fun aTranslationStaysOutdatedOrUpToDate() {
        for (of in listOf("my words", "other words")) {
            val session = WorkSession(text = TypedText("my words"), translated = TranslatedText(translation, of, "scan.png"))

            val after = started.copy(session = session, tab = WorkTab.Text).closedAndStartedAgain().session

            assertEquals(session.translated, after.translated, of)
            assertEquals(of != "my words", after.isOutdated, of)
        }
    }

    @Test
    fun theChosenFileIsNamedToBeChosenAgainAndTheTextShowsInstead() {
        val before = started.copy(session = WorkSession(image = Source.Image(photo), text = TypedText("my words")))

        val after = before.closedAndStartedAgain()

        assertNull(after.session.source)
        assertEquals(WorkTab.Text, after.tab)
        assertEquals(Notice(Message.FileToChooseAgain(photo.name)), after.notice)
    }

    @Test
    fun aTextInALanguageThatIsNotKnownAnyMoreIsKeptAsWords() {
        val kept = started.copy(session = WorkSession(text = readText)).workToKeep() + ("read.language" to "xx")

        val after = started.withKeptWork(kept).session.text

        assertEquals(TypedText(readText.working), after)
    }

    @Test
    fun theSettingsDoNotReplaceTheKeptLanguages() =
        runTest {
            // the kept work, the target after the start
            val cases =
                listOf(
                    started.copy(target = null).workToKeep() to null,
                    started.copy(target = Language.German).workToKeep() to Language.German,
                    null to Language.French,
                )

            for ((kept, target) in cases) {
                assertEquals(target, startedWith(kept).state.value.target, "kept $kept")
            }
        }

    private fun TestScope.startedWith(kept: Map<String, String>?): AppController {
        val catalog = StubModelCatalog()
        val settings = FakeSettingsStore(Settings(defaultTarget = Language.French))
        val controller =
            AppController(this, FakeEngine(), FakeTranslator(), FakePicker(), FakeSaver(), catalog, FakeInstaller { catalog }, settings, keptWork = kept)
        advanceUntilIdle()
        return controller
    }
}
