package spike

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.ByteArrayOutputStream
import java.io.File

/** The ids and the byte-level BPE vocabulary of a Whisper export. Only decoding: the app never encodes text. */
class Tokens(folder: File) {
    private val config = json(File(folder, "generation_config.json"))
    private val words: Map<Int, String> =
        json(File(folder, "vocab.json")).entrySet().associate { it.value.asInt to it.key }
    private val added: Map<String, Int> =
        json(File(folder, "added_tokens.json")).entrySet().associate { it.key to it.value.asInt }
    private val bytes: Map<Char, Int> = byteAlphabet()

    val start = config.get("decoder_start_token_id").asInt
    val end = config.get("eos_token_id").asInt
    val noTimestamps = config.get("no_timestamps_token_id").asInt
    val transcribe = config.getAsJsonObject("task_to_id").get("transcribe").asInt
    val noSpeech = added.getValue("<|nocaptions|>")
    val languages: Map<String, Int> =
        config.getAsJsonObject("lang_to_id").entrySet().associate { it.key.trim('<', '|', '>') to it.value.asInt }
    val suppressed = ids("suppress_tokens")
    val suppressedFirst = ids("begin_suppress_tokens")

    fun text(ids: List<Int>): String {
        val out = ByteArrayOutputStream()
        for (id in ids) {
            words[id]?.forEach { out.write(bytes.getValue(it)) }
        }

        return out.toString("UTF-8").trim()
    }

    private fun ids(name: String): IntArray = config.getAsJsonArray(name).map { it.asInt }.toIntArray()

    private fun json(file: File): JsonObject = JsonParser.parseString(file.readText(Charsets.UTF_8)).asJsonObject

    /** The GPT-2 table: printable bytes stand for themselves, the other 68 for the code points from 256 on. */
    private fun byteAlphabet(): Map<Char, Int> {
        val printable = ('!'.code..'~'.code) + (0xA1..0xAC) + (0xAE..0xFF)
        val table = printable.associate { it.toChar() to it }.toMutableMap()
        var next = 256
        for (byte in 0..255) {
            if (byte !in printable) {
                table[next.toChar()] = byte
                next++
            }
        }

        return table
    }
}
