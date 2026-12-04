package com.glyphdraft.engine.translation

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.map
import com.glyphdraft.engine.OnDeviceEngine
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.ocr.AwtImageDecoder
import com.glyphdraft.engine.ocr.TestModels
import com.glyphdraft.engine.speech.ClipReading
import com.glyphdraft.engine.speech.JvmAudioDecoder
import com.glyphdraft.engine.speech.OnDeviceSpeechRecognizer
import com.glyphdraft.engine.speech.SpeechClip
import com.glyphdraft.engine.speech.SpeechClips
import com.glyphdraft.engine.speech.SpeechScore
import com.glyphdraft.engine.speech.installedRecognizer
import com.glyphdraft.engine.speech.readClip
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.DurationUnit
import kotlin.time.TimeSource
import kotlinx.coroutines.runBlocking

/**
 * A speech fixture to a translation with the real models ([TranslationChain]), as a user would do it: auto-detect, and
 * the language chosen when another one was detected. English goes into German, every other language into English, once
 * with each speech model that is installed. A clip needs the model of its direction; one without is left out.
 *
 * The figure is a chrF: what the recognition mistakes cost the translation, not how good the translation is. It is
 * written to `build/reports/speech/translation.md` (scripts/build.ps1 prints it) and never fails the test; a step that
 * breaks does. Without the models the test does nothing and removes an older report. CI has base and the models for
 * English and German clips.
 * `$env:GLYPHDRAFT_NETWORK_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*FixtureSpeechTranslationTest*"`
 */
class FixtureSpeechTranslationTest {
    private val report = File("build/reports/speech/translation.md")
    private val score = SpeechScore(File(TestModels.fixtures, "speech-numbers.tsv"))

    /** A clip with speech in it, so with a language. */
    private class SpokenClip(val clip: SpeechClip, val language: Language) {
        val to: Language get() = TranslationChain.targetOf(language)
    }

    @Test
    fun aClipIsWrittenDownAndTranslated() {
        val packs = setOf(SpeechManifest.BASE) + TranslationChain.CI_DIRECTIONS
        val catalog = TestModels.catalogWith("FixtureSpeechTranslationTest", packs)
        if (catalog == null) {
            report.delete()
            return
        }

        val (runnable, notRun) =
            SpeechClips.loadAll()
                .mapNotNull { clip -> clip.language?.let { SpokenClip(clip, it) } }
                .partition { TranslationChain.missingModels(catalog, it.language, it.to).isEmpty() }
        val failures = ArrayList<String>()
        val rows = LinkedHashMap<String, List<TranslationRow>>()
        val notes = ArrayList<String>()
        OnDeviceEngine(TestModels.modelsFolder(), AwtImageDecoder(), JvmAudioDecoder()).use { engine ->
            val chain = TranslationChain(engine)
            for (model in listOf(SpeechManifest.BASE, SpeechManifest.SMALL)) {
                val recognizer = installedRecognizer(model)
                if (recognizer == null) {
                    notes.add("$model: not installed, not measured.")
                    continue
                }

                rows[model] = translateAll(chain, recognizer, runnable, failures)
            }
        }

        val markdown = TranslationReport.speech(rows, notRun.map { it.clip.name }, notes)
        report.parentFile.mkdirs()
        report.writeText(markdown, Charsets.UTF_8)
        println(markdown)

        assertTrue(runnable.isNotEmpty(), "No clip could run.")
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    /** The rows of the clips that went the whole way; what broke on the others is added to [failures]. */
    private fun translateAll(
        chain: TranslationChain,
        recognizer: OnDeviceSpeechRecognizer,
        clips: List<SpokenClip>,
        failures: MutableList<String>,
    ): List<TranslationRow> =
        clips.mapNotNull { spoken ->
            when (val outcome = runBlocking { translate(chain, recognizer, spoken) }) {
                is Outcome.Failure -> {
                    failures.add("${spoken.clip.name}: ${outcome.message}")
                    null
                }
                is Outcome.Success -> outcome.value
            }
        }

    private suspend fun translate(
        chain: TranslationChain,
        recognizer: OnDeviceSpeechRecognizer,
        spoken: SpokenClip,
    ): Outcome<TranslationRow> {
        val started = TimeSource.Monotonic.markNow()
        val reading: ClipReading =
            when (val outcome = recognizer.readClip(spoken.clip)) {
                is Outcome.Failure -> return Outcome.Failure("recognition failed: ${outcome.message}", outcome.cause)
                is Outcome.Success -> outcome.value
            }
        val translated =
            when (val outcome = chain.translate(reading.asGiven, spoken.language, spoken.to)) {
                is Outcome.Failure -> return outcome
                is Outcome.Success -> outcome.value
            }
        val seconds = started.elapsedNow().toDouble(DurationUnit.SECONDS)

        val heard = translated.recognition
        println("${spoken.clip.name} heard:      ${heard.runningText.replace("\n", " / ")}")
        println("${spoken.clip.name} translated: ${translated.translation.text.replace("\n", " / ")}")
        val expected = spoken.clip.expected.readText(Charsets.UTF_8).trim()
        val errorRate = score.errorRate(spoken.language, expected, heard.text)
        val note =
            if (reading.detected == spoken.language) {
                ""
            } else {
                "detected ${reading.detected.code}, language chosen"
            }

        return chain.chrfAgainst(translated.translation, expected).map { chrf ->
            TranslationRow(spoken.clip.name, spoken.language, spoken.clip.source, spoken.to, errorRate, chrf, seconds, note)
        }
    }
}
