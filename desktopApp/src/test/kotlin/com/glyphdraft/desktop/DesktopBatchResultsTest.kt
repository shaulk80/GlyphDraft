package com.glyphdraft.desktop

import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.ImageProblem
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.Translation
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.ui.batch.BatchEntry
import com.glyphdraft.ui.batch.BatchFile
import com.glyphdraft.ui.batch.BatchText
import com.glyphdraft.ui.batch.FileState
import com.glyphdraft.ui.batch.ResultPlace
import com.glyphdraft.ui.batch.SavedFiles
import com.glyphdraft.ui.state.InputKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

private fun waiting(name: String) = BatchEntry(BatchFile(name, name, InputKind.Image) { Outcome.Failure("not opened here") })

private fun BatchEntry.read(target: Language? = null, text: String = "text of ${file.name}", language: Language = Language.English) =
    copy(state = FileState.Running, target = target, text = BatchText(RecognitionResult(text, language, detected = true)))

private fun BatchEntry.translated(to: Language) =
    copy(state = FileState.Done, translation = Translation("[${to.code}] ${text?.working}", Language.English, to, listOf(Language.English, to)))

private fun BatchEntry.failed(target: Language? = null) = copy(state = FileState.Failed, target = target, problem = ImageProblem.NoText)

class DesktopBatchResultsTest {
    private val dir = Files.createTempDirectory("glyphdraft-results")
    private val texts = Files.createDirectory(dir.resolve("texts"))
    private val results = DesktopBatchResults(FileLog(dir.resolve("glyphdraft.log")), Dispatchers.Unconfined)
    private val separate = ResultPlace(texts.toString())
    private val joined = ResultPlace(texts.toString(), "book")
    private val localeBefore = Locale.getDefault()

    @BeforeTest
    fun useEnglish() = Locale.setDefault(Locale.ENGLISH)

    @AfterTest
    fun restoreTheLocale() = Locale.setDefault(localeBefore)

    private fun save(entry: BatchEntry, place: ResultPlace = separate, all: List<BatchEntry> = listOf(entry)): BatchEntry {
        val outcome = runBlocking { results.save(entry, all, place) }
        return entry.copy(saved = assertIs<Outcome.Success<SavedFiles?>>(outcome, "$outcome").value)
    }

    private fun problem(entry: BatchEntry, place: ResultPlace): Problem =
        assertIs<Outcome.Failure>(runBlocking { results.save(entry, listOf(entry), place) }).problem

    private fun contents(folder: Path = texts): Map<String, String> =
        Files.list(folder).use { files -> files.toList().associate { it.name to it.readText() }.toSortedMap() }

    @Test
    fun aTextIsSavedAtOnceAndItsTranslationBesideIt() {
        val read = save(waiting("Страница.jpg").read(Language.German))
        assertEquals(mapOf("Страница.txt" to "text of Страница.jpg"), contents())

        val done = save(read.translated(Language.German))

        assertEquals(listOf("Страница.txt", "Страница.de.txt"), done.saved?.names)
        assertEquals(mapOf("Страница.de.txt" to "[de] text of Страница.jpg", "Страница.txt" to "text of Страница.jpg"), contents())
    }

    @Test
    fun aNameThatIsTakenGivesTheTextAndItsTranslationTheSameNumber() {
        // what is in the folder, the target, the files of the result
        val cases =
            listOf(
                Triple(listOf("scan.txt"), Language.German, listOf("scan (2).txt", "scan (2).de.txt")),
                Triple(listOf("scan.de.txt"), Language.German, listOf("scan (2).txt", "scan (2).de.txt")),
                Triple(listOf("scan.txt", "scan (2).de.txt"), Language.German, listOf("scan (3).txt", "scan (3).de.txt")),
                Triple(listOf("scan.de.txt"), null, listOf("scan.txt")),
                // Nothing is translated from English into English, so no name is needed for it.
                Triple(listOf("scan.en.txt"), Language.English, listOf("scan.txt")),
            )

        for ((taken, target, expected) in cases) {
            val folder = Files.createTempDirectory(dir, "case")
            taken.forEach { folder.resolve(it).writeText("not mine") }
            val place = ResultPlace(folder.toString())

            val read = save(waiting("scan.jpg").read(target), place)
            val done = if (target == Language.German) save(read.translated(target), place) else read

            assertEquals(expected, done.saved?.names, "$taken")
            assertEquals(taken.toSet(), contents(folder).filterValues { it == "not mine" }.keys)
            assertEquals(taken.size + expected.size, contents(folder).size)
        }
    }

    @Test
    fun filesOfTheSameNameDoNotShareAResult() {
        save(waiting("scan.jpg").read())
        save(waiting("scan.png").read())

        assertEquals(mapOf("scan (2).txt" to "text of scan.png", "scan.txt" to "text of scan.jpg"), contents())
    }

    @Test
    fun aNameTakenBetweenTheTextAndItsTranslationGivesANewPair() {
        val read = save(waiting("scan.jpg").read(Language.German))
        texts.resolve("scan.de.txt").writeText("not mine")

        val done = save(read.translated(Language.German))

        assertEquals(listOf("scan (2).txt", "scan (2).de.txt"), done.saved?.names)
        assertEquals("not mine", contents()["scan.de.txt"])
    }

    @Test
    fun aFailedFileLeavesNothingInTheFolder() {
        assertNull(save(waiting("scan.jpg").failed()).saved)

        assertEquals(emptyMap(), contents())
    }

    @Test
    fun inAnotherFolderTheResultIsWrittenAnew() {
        val other = Files.createDirectory(dir.resolve("other"))
        other.resolve("scan.txt").writeText("not mine")
        val read = save(waiting("scan.jpg").read(Language.German))

        val done = save(read.translated(Language.German), ResultPlace(other.toString()))

        assertEquals(SavedFiles(other.toString(), "scan (2).txt", "scan (2).de.txt"), done.saved)
        assertEquals(setOf("scan.txt", "scan (2).txt", "scan (2).de.txt"), contents(other).keys)
        assertEquals(setOf("scan.txt"), contents().keys)
    }

    @Test
    fun aFolderThatIsGoneIsToldAndNotMadeAgain() {
        val gone = dir.resolve("gone")

        for (place in listOf(ResultPlace(gone.toString()), ResultPlace(gone.toString(), "book"))) {
            assertEquals(FileProblem.FolderNotWritable(gone.toString()), problem(waiting("scan.jpg").read(), place))
        }
        assertEquals(false, Files.exists(gone))
    }

    @Test
    fun aJoinedFileThatCannotBeReplacedIsToldAndLeavesNoUnfinishedFile() {
        val saved = save(waiting("scan.jpg").read(), joined)
        // A folder with something in it cannot be written over on any system.
        val file = texts.resolve("book.txt")
        Files.delete(file)
        Files.createDirectory(file).resolve("inside").writeText("not mine")

        assertEquals("book.txt", assertIs<FileProblem.NotSaved>(problem(saved, joined)).name)
        assertEquals(listOf("book.txt"), Files.list(texts).use { files -> files.toList().map { it.name } })
    }

    @Test
    fun theJoinedFileGrowsInTheOrderOfTheList() {
        val german = Language.German
        texts.resolve("book.de.txt").writeText("not mine")
        val third = save(waiting("3.jpg").read(german), joined, listOf(waiting("1.jpg"), waiting("2.jpg"), waiting("3.jpg").read(german)))
        assertEquals(mapOf("book (2).de.txt" to "", "book (2).txt" to "text of 3.jpg", "book.de.txt" to "not mine"), contents())

        val thirdDone = third.translated(german)
        val first = waiting("1.jpg").failed(german)
        val saved = save(first, joined, listOf(first, waiting("2.jpg"), thirdDone))

        assertEquals(listOf("book (2).txt", "book (2).de.txt"), saved.saved?.names)
        assertEquals("[1.jpg: not recognized]\n\ntext of 3.jpg", contents()["book (2).txt"])
        assertEquals("[1.jpg: not recognized]\n\n[de] text of 3.jpg", contents()["book (2).de.txt"])
        assertEquals("not mine", contents()["book.de.txt"])
        assertEquals(3, contents().size)
    }

    @Test
    fun theJoinedTranslationHasALineForWhatWasNotTranslated() {
        val german = Language.German
        val file = waiting("a.jpg")
        // the file, its part of the translation
        val cases =
            listOf(
                file to null,
                file.read(german) to null,
                file.read(german).copy(state = FileState.Waiting) to null,
                file.read(german).translated(german) to "[de] text of a.jpg",
                file.read(german, "schon deutsch", german).copy(state = FileState.Done) to "schon deutsch",
                file.read(german).copy(state = FileState.Doubtful) to "[a.jpg: not translated]",
                file.read(german).copy(state = FileState.Untranslated) to "[a.jpg: not translated]",
                // To be tried again: the line stays until then.
                file.read(german).copy(state = FileState.Waiting, problem = ImageProblem.NoText) to "[a.jpg: not translated]",
                file.failed(german) to "[a.jpg: not recognized]",
                file.failed(german).copy(state = FileState.Waiting) to "[a.jpg: not recognized]",
                // Translated into another language in a run before.
                file.read(Language.French).translated(Language.French) to "[a.jpg: not translated]",
            )

        for ((entry, part) in cases) {
            val written = runBlocking { joinedTexts(listOf(entry), german) }

            assertEquals(part.orEmpty(), written.translation, "$entry")
        }
    }

    @Test
    fun theJoinedFileIsNeverWrittenIntoTheFilesOfSeparateResults() {
        val single = save(waiting("book.jpg").read())
        val next = waiting("next.jpg").read()

        val saved = save(next, joined, listOf(single, next))

        assertEquals("book (2).txt", saved.saved?.text)
        assertEquals("text of book.jpg", contents()["book.txt"])
        assertEquals("text of book.jpg\n\ntext of next.jpg", contents()["book (2).txt"])
    }

    @Test
    fun theGapsAreInTheLanguageOfTheApp() {
        val cases = mapOf("ru" to "[a.jpg: не распознано]", "he" to "[a.jpg: לא זוהה]")

        for ((language, line) in cases) {
            Locale.setDefault(Locale.forLanguageTag(language))

            assertEquals(line, runBlocking { joinedTexts(listOf(waiting("a.jpg").failed()), target = null) }.text)
        }
    }
}
