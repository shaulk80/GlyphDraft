package com.glyphdraft.desktop

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.engine.speech.fileAudioInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class FakeChooser(var toOpen: Path? = null, var toSave: Path? = null) : FileChooser {
    var several: List<Path>? = null
    var folder: Path? = null
    var startFolder: Path? = null
    var extensions: Set<String> = emptySet()
    var suggestedName: String? = null
    val titles = mutableListOf<String>()
    var failure: Outcome.Failure? = null

    override suspend fun chooseToOpen(title: String, extensions: Set<String>): Outcome<Path?> {
        titles += title
        return failure ?: Outcome.Success(toOpen)
    }

    override suspend fun chooseSeveralToOpen(title: String, extensions: Set<String>): Outcome<List<Path>?> {
        titles += title
        this.extensions = extensions
        return failure ?: Outcome.Success(several)
    }

    override suspend fun chooseFolder(title: String, current: Path?): Outcome<Path?> {
        titles += title
        startFolder = current
        return failure ?: Outcome.Success(folder)
    }

    override suspend fun chooseToSave(title: String, suggestedName: String): Outcome<Path?> {
        titles += title
        this.suggestedName = suggestedName
        return failure ?: Outcome.Success(toSave)
    }
}

class FilePlatformTest {
    private val dir = Files.createTempDirectory("glyphdraft-files")
    private val logFile = dir.resolve("logs").resolve("glyphdraft.log")
    private val chooser = FakeChooser()
    private val picker = DesktopImagePicker(chooser, FileLog(logFile), Dispatchers.Unconfined)
    private val audioPicker = DesktopAudioPicker(chooser, FileLog(logFile), Dispatchers.Unconfined)
    private val batchFiles = DesktopBatchFiles(chooser, DesktopSources(picker, audioPicker), FileLog(logFile), Dispatchers.Unconfined)
    private val saver = DesktopTextSaver(chooser, FileLog(logFile), Dispatchers.Unconfined)
    private val audioSaver = DesktopAudioSaver(chooser, FileLog(logFile), Dispatchers.Unconfined)

    private fun audioOf(sound: ByteArray): AudioInput = fileAudioInput(dir.resolve("talk.wav").also { Files.write(it, sound) }.toFile())

    @Test
    fun pickerReadsTheChosenFile() =
        runBlocking {
            val file = dir.resolve("scan.png")
            Files.write(file, byteArrayOf(1, 2, 3))
            chooser.toOpen = file

            val image = assertIs<Outcome.Success<ImageInput?>>(picker.pick()).value

            assertEquals("scan.png", image?.name)
            assertContentEquals(byteArrayOf(1, 2, 3), image?.bytes)
        }

    /** The language of the app is the locale of the process (decision 0064). */
    @Test
    fun theTitlesOfTheDialogsAreInTheLanguageOfTheApp() {
        val before = Locale.getDefault()
        val cases =
            mapOf(
                "en" to listOf("Choose an image", "Choose an audio file", "Save text", "Save the recording", "Choose images and audio files", "Choose the folder for the results"),
                "ru" to listOf("Выбор изображения", "Выбор аудиофайла", "Сохранение текста", "Сохранение записи", "Выбор изображений и аудиофайлов", "Выбор папки для результатов"),
                "he" to listOf("בחירת תמונה", "בחירת קובץ שמע", "שמירת הטקסט", "שמירת ההקלטה", "בחירת תמונות וקובצי שמע", "בחירת התיקייה לתוצאות"),
            )
        try {
            for ((language, titles) in cases) {
                Locale.setDefault(Locale.forLanguageTag(language))
                chooser.titles.clear()

                runBlocking {
                    picker.pick()
                    audioPicker.pick()
                    saver.save("scan.txt", "text")
                    audioSaver.save("talk.wav", audioOf(byteArrayOf(1)))
                    batchFiles.chooseFiles()
                    batchFiles.chooseFolder(current = null)
                }

                assertEquals(titles, chooser.titles, language)
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun audioPickerHandsOnTheChosenFileWithItsNameAndSize() =
        runBlocking {
            val file = dir.resolve("talk.wav")
            Files.write(file, byteArrayOf(1, 2, 3))
            chooser.toOpen = file

            val audio = assertIs<Outcome.Success<AudioInput?>>(audioPicker.pick()).value

            assertEquals("talk.wav", audio?.name)
            assertEquals(3L, audio?.sizeBytes)
        }

    @Test
    fun audioPickerReportsCancelAsNullAndAMissingFileAsAFailure() =
        runBlocking {
            val cases: List<Pair<Path?, (Outcome<AudioInput?>) -> Unit>> =
                listOf(
                    null to { outcome -> assertEquals(Outcome.Success(null), outcome) },
                    dir.resolve("gone.wav") to { outcome -> assertIs<Outcome.Failure>(outcome) },
                )

            for ((chosen, check) in cases) {
                chooser.toOpen = chosen

                check(audioPicker.pick())
            }
        }

    @Test
    fun dialogFailureIsPassedOnByPickerAndSaver() =
        runBlocking {
            val failure = Outcome.Failure("no dialog available")
            chooser.failure = failure

            assertEquals<Outcome<Any?>>(failure, picker.pick())
            assertEquals<Outcome<Any?>>(failure, audioPicker.pick())
            assertEquals<Outcome<Any?>>(failure, saver.save("scan.txt", "text"))
        }

    @Test
    fun pickerReportsCancelAsNull() =
        runBlocking {
            chooser.toOpen = null

            val outcome = picker.pick()

            assertNull(assertIs<Outcome.Success<ImageInput?>>(outcome).value)
        }

    @Test
    fun pickerFailsOnMissingFileAndLogsIt() =
        runBlocking {
            chooser.toOpen = dir.resolve("gone.png")

            val outcome = picker.pick()

            assertIs<Outcome.Failure>(outcome)
            assertTrue(Files.readString(logFile).contains("ERROR Cannot read image"))
        }

    @Test
    fun saverWritesTextAndPassesSuggestedName() =
        runBlocking {
            val target = dir.resolve("out.txt")
            chooser.toSave = target

            val outcome = saver.save("scan.txt", "Привет, мир")

            assertEquals(Outcome.Success(true), outcome)
            assertEquals("scan.txt", chooser.suggestedName)
            assertEquals("Привет, мир", Files.readString(target))
        }

    @Test
    fun saverReportsCancelAsFalseAndWriteErrorAsFailure() =
        runBlocking {
            val cases: List<Pair<Path?, (Outcome<Boolean>) -> Unit>> =
                listOf(
                    null to { outcome -> assertEquals(Outcome.Success(false), outcome) },
                    dir.resolve("missing-folder").resolve("out.txt") to { outcome -> assertIs<Outcome.Failure>(outcome) },
                )

            for ((target, check) in cases) {
                chooser.toSave = target

                check(saver.save("scan.txt", "text"))
            }
        }

    @Test
    fun aRecordingIsCopiedToTheChosenPlace() =
        runBlocking {
            val sound = ByteArray(200_000) { (it % 251).toByte() }
            val folder = Files.createDirectory(dir.resolve("kept"))
            chooser.toSave = folder.resolve("my talk.wav")
            Files.write(folder.resolve("my talk.wav"), byteArrayOf(9))

            assertEquals(Outcome.Success(true), audioSaver.save("talk.wav", audioOf(sound)))

            assertEquals("talk.wav", chooser.suggestedName)
            assertContentEquals(sound, Files.readAllBytes(folder.resolve("my talk.wav")))
            assertEquals(listOf("my talk.wav"), Files.list(folder).use { files -> files.map { it.fileName.toString() }.toList() })
        }

    @Test
    fun aRecordingThatIsNotSavedLeavesNothingBehind() =
        runBlocking {
            assertEquals(Outcome.Success(false), audioSaver.save("talk.wav", audioOf(byteArrayOf(1))))

            chooser.toSave = dir.resolve("no such folder").resolve("talk.wav")
            assertIs<FileProblem.NotSaved>(assertIs<Outcome.Failure>(audioSaver.save("talk.wav", audioOf(byteArrayOf(1)))).problem)

            val folder = Files.createDirectory(dir.resolve("earlier"))
            val earlier = folder.resolve("talk.wav")
            Files.write(earlier, byteArrayOf(9))
            chooser.toSave = earlier
            val gone = AudioInput("gone.wav", null) { Outcome.Failure(FileProblem.NotOpened("gone.wav")) }
            assertIs<Outcome.Failure>(audioSaver.save("gone.wav", gone))
            assertContentEquals(byteArrayOf(9), Files.readAllBytes(earlier))
        }
}
