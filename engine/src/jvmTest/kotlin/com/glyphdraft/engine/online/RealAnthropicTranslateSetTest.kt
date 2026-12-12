package com.glyphdraft.engine.online

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/**
 * Translates the 30 reference sentences (`src/test/resources/translation`) and one long text with the app's translator
 * and writes the translations to `<folder>/<model id>/`, to be scored and read. Costs money (under a cent a model with
 * Haiku, about half a dollar with Opus at the list price of 2026-12-11), so it runs only when asked, never on CI:
 * `GLYPHDRAFT_ONLINE_TESTS=1` with the key in `CLAUDE_API_KEY` and the folder, as a full path, in
 * `GLYPHDRAFT_ONLINE_SET`. `GLYPHDRAFT_ONLINE_PAIRS` names pairs, comma separated (`en-de,he-ru`);
 * `GLYPHDRAFT_ONLINE_MODEL` another model than the default. Quality never fails the test.
 */
class RealAnthropicTranslateSetTest {
    private val key = System.getenv("CLAUDE_API_KEY")
    private val folder = System.getenv("GLYPHDRAFT_ONLINE_SET")
    private val model by lazy { onlineTestModel(OnlineTranslatorList.Anthropic.models) }
    private val translator by lazy { AnthropicTranslator(EnvironmentKey(key), onlineTestBaseUrl(), model) }

    @Test
    fun theReferenceSetIsTranslated() {
        if (!asked()) {
            return
        }

        val pairs = System.getenv("GLYPHDRAFT_ONLINE_PAIRS")?.takeIf { it.isNotBlank() } ?: PAIRS
        val failures =
            pairs.split(',').mapNotNull { pair ->
                val (from, to) = pair.trim().split('-').map { code -> Language.Supported.first { it.code == code } }
                translate(pair.trim(), sentences(from), from, to)
            }

        assertEquals(emptyList(), failures)
    }

    /** One part of the largest size, into the language whose answer takes the most tokens. */
    @Test
    fun aLongTextIsTranslatedInOnePart() {
        if (!asked()) {
            return
        }

        val paragraphs = sentences(Language.English).lines().chunked(PARAGRAPH_LINES).map { it.joinToString("\n") }
        var text = paragraphs.first()
        var next = 1
        while (text.length + paragraphs[next % paragraphs.size].length + 2 <= TranslationChunks.MAX_CHARACTERS) {
            text += "\n\n" + paragraphs[next % paragraphs.size]
            next++
        }

        assertEquals(1, TranslationChunks.split(text, Language.English).size)
        assertEquals(null, translate("long-en-he", text, Language.English, Language.Hebrew))
    }

    /** Null when the translation was written, else what to report. */
    private fun translate(name: String, text: String, from: Language, to: Language): String? {
        val started = System.currentTimeMillis()
        val outcome = runBlocking { translator.translate(text, from, to) }
        println("RealAnthropicTranslateSetTest: $name with ${model.id}, %.1f s".format((System.currentTimeMillis() - started) / 1000.0))

        return when (outcome) {
            is Outcome.Failure -> "$name: ${outcome.message}"
            is Outcome.Success -> {
                val file = File(folder, "${model.id}/$name.txt")
                file.parentFile.mkdirs()
                file.writeText(outcome.value.text + "\n", Charsets.UTF_8)
                null
            }
        }
    }

    private fun sentences(language: Language): String = File(REFERENCES, "${language.code}.txt").readText(Charsets.UTF_8).trim().replace("\r\n", "\n")

    private fun asked(): Boolean {
        val asked = System.getenv("GLYPHDRAFT_ONLINE_TESTS") == "1" && !key.isNullOrBlank() && !folder.isNullOrBlank()
        if (!asked) {
            println("RealAnthropicTranslateSetTest: skipped; it needs GLYPHDRAFT_ONLINE_TESTS=1, CLAUDE_API_KEY and GLYPHDRAFT_ONLINE_SET.")
        }

        return asked
    }

    private companion object {
        val REFERENCES = File("src/test/resources/translation")

        const val PARAGRAPH_LINES = 5

        /** The directions of the M7 spike (decision 0045). */
        const val PAIRS =
            "en-de,en-fr,en-es,en-ru,en-zh,en-ja,en-he,de-en,fr-en,es-en,ru-en,zh-en,ja-en,he-en," +
                "ru-de,zh-fr,he-ru,ja-ru,ru-he,ru-ja,de-ru,he-de"
    }
}
