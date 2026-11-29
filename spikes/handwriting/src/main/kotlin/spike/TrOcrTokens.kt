package spike

import com.glyphdraft.core.Outcome
import com.glyphdraft.core.flatMap
import com.glyphdraft.engine.translation.JsonReader
import java.io.ByteArrayOutputStream

/**
 * Turns the ids a TrOCR decoder wrote back into text. Only decoding is needed: the small model has a SentencePiece
 * vocabulary (`▁` marks a space), the base models a byte-level one (each character of a token stands for a byte).
 */
class TrOcrTokens private constructor(private val tokens: Map<Int, String>, private val byteLevel: Boolean) {
    fun text(ids: List<Int>): String {
        val joined = ids.filter { it >= SPECIAL_IDS }.mapNotNull { tokens[it] }.joinToString("")
        if (!byteLevel) {
            return joined.replace('▁', ' ').trim()
        }

        val bytes = ByteArrayOutputStream()
        for (character in joined) {
            val byte = byteOf[character]
            if (byte != null) {
                bytes.write(byte)
            }
        }

        return bytes.toString(Charsets.UTF_8).trim()
    }

    companion object {
        /** `<s>`, `<pad>`, `</s>` and `<unk>` are ids 0 to 3 in every one of these vocabularies. */
        private const val SPECIAL_IDS = 4

        /** The table of GPT-2: printable bytes stand for themselves, the others for characters from U+0100 on. */
        private val byteOf: Map<Char, Int> =
            buildMap {
                var next = 0
                for (byte in 0..255) {
                    val printable = byte in '!'.code..'~'.code || byte in 0xA1..0xAC || byte in 0xAE..0xFF
                    if (printable) {
                        put(byte.toChar(), byte)
                    } else {
                        put((256 + next++).toChar(), byte)
                    }
                }
            }

        fun parse(tokenizerJson: String): Outcome<TrOcrTokens> =
            JsonReader.parse(tokenizerJson).flatMap { root ->
                val model = (root as? Map<*, *>)?.get("model") as? Map<*, *>
                when (val vocabulary = model?.get("vocab")) {
                    is Map<*, *> -> Outcome.Success(TrOcrTokens(vocabulary.entries.associate { (token, id) -> (id as Double).toInt() to token as String }, true))
                    is List<*> -> Outcome.Success(TrOcrTokens(vocabulary.indices.associateWith { (vocabulary[it] as List<*>)[0] as String }, false))
                    else -> Outcome.Failure("The tokenizer file has no vocabulary.")
                }
            }
    }
}
