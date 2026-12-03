package com.glyphdraft.engine.speech

import com.glyphdraft.core.Outcome
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class WhisperVocabularyReaderTest {
    // "é" is the bytes C3 A9, which the byte table writes as "Ã©"; a space (0x20) is "Ġ".
    private val words = """{"Hello": 0, "ĠcafÃ©": 1, "Ã": 2, "©": 3, "<|endoftext|>": 9}"""
    private val added = """{"<|nocaptions|>": 13, "<|startofprev|>": 18}"""
    private val config =
        """{"decoder_start_token_id": 11, "eos_token_id": 10, "no_timestamps_token_id": 20,
            "task_to_id": {"transcribe": 12}, "lang_to_id": {"<|en|>": 14, "<|he|>": 15},
            "suppress_tokens": [3, 4], "begin_suppress_tokens": [5]}"""

    @Test
    fun theSpecialIdsAreRead() {
        val ids = read().ids

        assertEquals(listOf(11, 10, 12, 20, 13), listOf(ids.start, ids.end, ids.transcribe, ids.noTimestamps, ids.noSpeech))
        assertEquals(18, ids.startOfPrevious)
        assertEquals(mapOf("en" to 14, "he" to 15), ids.languageIds)
        assertContentEquals(intArrayOf(3, 4), ids.suppressed)
        assertContentEquals(intArrayOf(5), ids.suppressedFirst)
    }

    @Test
    fun idsAreTurnedBackIntoText() {
        val vocabulary = read()
        val cases =
            listOf(
                listOf(0, 1) to "Hello café",
                // The two bytes of one character in two ids.
                listOf(0, 2, 3) to "Helloé",
                // Only the first byte of it: the model stopped in the middle.
                listOf(0, 2) to "Hello",
                // The space in front and an id with no word are dropped.
                listOf(1, 99) to "café",
                emptyList<Int>() to "",
            )

        for ((ids, text) in cases) {
            assertEquals(text, vocabulary.text(ids), "$ids")
        }
    }

    @Test
    fun filesThatAreNotThoseOfAWhisperModelAreRefused() {
        val cases =
            mapOf(
                "vocab.json is not JSON" to Triple("{", added, config),
                "added_tokens.json is a list" to Triple(words, "[]", config),
                "no start id" to Triple(words, added, config.replace("decoder_start_token_id", "other")),
                "no languages" to Triple(words, added, config.replace("lang_to_id", "other")),
                "no no-speech token" to Triple(words, added.replace("nocaptions", "other"), config),
                "no start-of-previous token" to Triple(words, added.replace("startofprev", "other"), config),
            )

        for ((what, files) in cases) {
            val outcome = WhisperVocabularyReader.read(files.first, files.second, files.third)

            assertTrue(outcome is Outcome.Failure, what)
        }
    }

    private fun read(): WhisperVocabulary =
        assertIs<Outcome.Success<WhisperVocabulary>>(WhisperVocabularyReader.read(words, added, config)).value
}
