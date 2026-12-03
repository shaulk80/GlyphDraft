package com.glyphdraft.engine.speech

import com.glyphdraft.core.Outcome
import com.glyphdraft.core.flatMap
import com.glyphdraft.engine.translation.JsonReader

/** The special ids of a Whisper model that the decode loop needs. [languageIds] is by language code ("en", "he"). */
internal class WhisperIds(
    val start: Int,
    val end: Int,
    val transcribe: Int,
    val noTimestamps: Int,
    val noSpeech: Int,
    /** Opens the text that stands before a window, which tells the model how to write. */
    val startOfPrevious: Int,
    val languageIds: Map<String, Int>,
    /** Never written. */
    val suppressed: IntArray,
    /** Not written as the first id. */
    val suppressedFirst: IntArray,
)

/**
 * The vocabulary of a Whisper model: the [ids], and the text of the ids the model writes. Whisper's tokens are pieces of
 * bytes (the GPT-2 byte-level BPE), so a character may span several ids. Only decoding: the app never encodes text.
 */
internal class WhisperVocabulary(
    val ids: WhisperIds,
    private val tokens: Map<Int, String>,
) {
    /** The text of [written]. A character that is cut off at the end is dropped, as are surrounding spaces. */
    fun text(written: List<Int>): String {
        val bytes = ArrayList<Byte>()
        for (id in written) {
            tokens[id]?.forEach { character -> byteOf[character]?.let { bytes.add(it) } }
        }

        return bytes.toByteArray().decodeToString().trimEnd(REPLACEMENT).trim()
    }

    private companion object {
        const val REPLACEMENT = '�'

        /** The GPT-2 table: printable bytes stand for themselves, the others for the characters from U+0100 on. */
        val byteOf: Map<Char, Byte> =
            buildMap {
                val printable = ('!'.code..'~'.code) + (0xA1..0xAC) + (0xAE..0xFF)
                printable.forEach { put(it.toChar(), it.toByte()) }
                (0..255).filter { it !in printable }.forEachIndexed { index, byte -> put((256 + index).toChar(), byte.toByte()) }
            }
    }
}

/** Reads `vocab.json`, `added_tokens.json` and `generation_config.json` of a Whisper export. */
internal object WhisperVocabularyReader {
    private val NO_SPEECH_NAMES = listOf("<|nospeech|>", "<|nocaptions|>")
    private const val START_OF_PREVIOUS = "<|startofprev|>"

    fun read(vocabulary: String, addedTokens: String, generationConfig: String): Outcome<WhisperVocabulary> =
        objectOf(vocabulary, "vocab.json").flatMap { words ->
            objectOf(addedTokens, "added_tokens.json").flatMap { added ->
                objectOf(generationConfig, "generation_config.json").flatMap { config ->
                    idsOf(config, added).flatMap { ids -> Outcome.Success(WhisperVocabulary(ids, tokensOf(words))) }
                }
            }
        }

    private fun tokensOf(words: Map<*, *>): Map<Int, String> =
        words.entries.mapNotNull { (word, id) -> numberOf(id)?.let { it to word.toString() } }.toMap()

    private fun idsOf(config: Map<*, *>, added: Map<*, *>): Outcome<WhisperIds> {
        val start = numberOf(config["decoder_start_token_id"]) ?: return missing("decoder_start_token_id")
        val end = numberOf(config["eos_token_id"]) ?: return missing("eos_token_id")
        val noTimestamps = numberOf(config["no_timestamps_token_id"]) ?: return missing("no_timestamps_token_id")
        val transcribe = numberOf((config["task_to_id"] as? Map<*, *>)?.get("transcribe")) ?: return missing("task_to_id")
        val noSpeech = NO_SPEECH_NAMES.firstNotNullOfOrNull { numberOf(added[it]) } ?: return missing("a no-speech token")
        val startOfPrevious = numberOf(added[START_OF_PREVIOUS]) ?: return missing(START_OF_PREVIOUS)
        val languages =
            (config["lang_to_id"] as? Map<*, *>)
                ?.entries
                ?.mapNotNull { (name, id) -> numberOf(id)?.let { name.toString().trim('<', '|', '>') to it } }
                ?.toMap()
                ?: return missing("lang_to_id")

        return Outcome.Success(
            WhisperIds(
                start = start,
                end = end,
                transcribe = transcribe,
                noTimestamps = noTimestamps,
                noSpeech = noSpeech,
                startOfPrevious = startOfPrevious,
                languageIds = languages,
                suppressed = numbersOf(config["suppress_tokens"]),
                suppressedFirst = numbersOf(config["begin_suppress_tokens"]),
            ),
        )
    }

    private fun objectOf(json: String, name: String): Outcome<Map<*, *>> =
        JsonReader.parse(json).flatMap { root ->
            val fields = root as? Map<*, *> ?: return@flatMap Outcome.Failure("$name is not an object")
            Outcome.Success(fields)
        }

    private fun numberOf(value: Any?): Int? = (value as? Double)?.toInt()

    private fun numbersOf(value: Any?): IntArray = (value as? List<*>).orEmpty().mapNotNull { numberOf(it) }.toIntArray()

    private fun missing(what: String): Outcome.Failure = Outcome.Failure("The speech model's files do not name $what.")
}
