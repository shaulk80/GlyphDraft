package com.glyphdraft.ui

import java.io.File
import java.text.DecimalFormatSymbols
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.w3c.dom.Element
import org.w3c.dom.NodeList

private const val RESOURCES = "src/commonMain/composeResources"
private const val ENGLISH = "en"
private const val OTHER = "other"

/** The plural forms that a language needs for whole numbers; one that is not here needs [OTHER] only. */
private val pluralForms =
    mapOf(
        ENGLISH to setOf("one", OTHER),
        "ru" to setOf("one", "few", "many", OTHER),
        "he" to setOf("one", "two", OTHER),
    )

/** A text that names another one in quotation marks, so that the user finds it on the screen. */
private val quotations =
    listOf(
        "notice_target_needed" to "translate_into",
        "consent_once_note" to "settings_api_keys",
        "consent_given_where" to "settings_api_keys",
        "batch_correction_note" to "batch_open",
        "batch_fixed_note" to "batch_reset",
        "problem_recording_no_microphone" to "record",
        "draft_waits" to "cancel",
    )

private val placeholder = Regex("""%\d+\$[ds]""")
private val number = Regex("""\d+(?:\.\d+)*""")

/** The string file of the language [code]; a text with plural forms has several wordings, any other one. */
private class StringFile(val code: String, file: File) {
    private val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
    private val strings = root.getElementsByTagName("string").elements()
    private val plurals = root.getElementsByTagName("plurals").elements()

    val names: List<String> = (strings + plurals).map { it.getAttribute("name") }.sorted()

    /** The wordings by the name of the text, then by the plural form. */
    val texts: Map<String, Map<String, String>> =
        strings.associate { it.getAttribute("name") to mapOf(OTHER to it.textContent) } +
            plurals.associate { text ->
                text.getAttribute("name") to
                    text.getElementsByTagName("item").elements().associate { it.getAttribute("quantity") to it.textContent }
            }

    val pluralNames: List<String> = plurals.map { it.getAttribute("name") }

    fun text(name: String): String = texts.getValue(name).getValue(OTHER)

    /** The numbers written in [text], in order of size, all in one notation: "9,000" and "9 000" are 9000, "0,5" is 0.5. */
    fun numbersIn(text: String): List<String> {
        val signs = DecimalFormatSymbols.getInstance(Locale.forLanguageTag(code))
        val plain =
            text
                .replace(placeholder, "")
                .replace(Regex("""(?<=\d)${Regex.escape(signs.groupingSeparator.toString())}(?=\d{3}(?!\d))"""), "")
                .replace(Regex("""(?<=\d)${Regex.escape(signs.decimalSeparator.toString())}(?=\d)"""), ".")
        return number.findAll(plain).map { it.value }.sorted().toList()
    }
}

private fun NodeList.elements(): List<Element> = (0 until length).map { item(it) as Element }

/** Every string file against the English one: the same texts, with the same values and numbers in them. */
class StringFilesTest {
    private val english = StringFile(ENGLISH, File("$RESOURCES/values/strings.xml"))
    private val others =
        APP_LANGUAGES.map { it.code }.filter { it != ENGLISH }.map { StringFile(it, File("$RESOURCES/values-$it/strings.xml")) }

    /** Checks each wording of each text of each other language, next to the English one; all that is wrong shows at once. */
    private fun <T> assertSameInAllLanguages(what: StringFile.(String) -> T) {
        val wrong =
            others.flatMap { file ->
                file.texts.flatMap { (name, wordings) ->
                    val expected = english.what(english.text(name))
                    wordings
                        .filter { (_, wording) -> file.what(wording) != expected }
                        .map { (form, wording) -> "${file.code} $name ($form): ${file.what(wording)} instead of $expected" }
                }
            }
        assertEquals(emptyList(), wrong)
    }

    @Test
    fun everyLanguageHasEveryTextOnce() {
        assertTrue(others.isNotEmpty())
        for (file in others) {
            assertEquals(emptyList(), english.names - file.names.toSet(), "missing in ${file.code}")
            assertEquals(english.names, file.names, file.code)
        }
    }

    @Test
    fun noTextIsEmpty() {
        for (file in others + english) {
            val empty = file.texts.filterValues { wordings -> wordings.values.any { it.isBlank() } }
            assertEquals(emptySet(), empty.keys, file.code)
        }
    }

    @Test
    fun everyTextHasTheSameValues() = assertSameInAllLanguages { text -> placeholder.findAll(text).map { it.value }.toSet() }

    /** A price, a limit or a date that was changed in one language only would mislead the readers of the others. */
    @Test
    fun everyTextHasTheSameNumbers() = assertSameInAllLanguages { text -> numbersIn(text) }

    @Test
    fun numbersAreComparedInTheNotationOfTheLanguage() {
        val cases =
            listOf(
                Triple(ENGLISH, "About 1.7 US cents for 9,000 characters", listOf("1.7", "9000")),
                Triple("ru", "Около 1,7 цента за 9\u00A0000 знаков", listOf("1.7", "9000")),
                Triple("ru", "Лицензия CC-BY 4.0, %1\$d из 5", listOf("4.0", "5")),
                Triple("ru", "Около 17 центов", listOf("17")),
                Triple("he", "כ-1.7 סנט ל-9,000 תווים", listOf("1.7", "9000")),
            )

        for ((code, text, numbers) in cases) {
            assertEquals(numbers, (others + english).first { it.code == code }.numbersIn(text), text)
        }
    }

    @Test
    fun everyPluralHasTheFormsOfItsLanguage() {
        for (file in others + english) {
            val needed = pluralForms[file.code] ?: setOf(OTHER)
            for (name in file.pluralNames) {
                assertEquals(needed, file.texts.getValue(name).keys, "${file.code} $name")
            }
        }
    }

    @Test
    fun aQuotedTextIsQuotedAsItShows() {
        for (file in others + english) {
            for ((text, quoted) in quotations) {
                assertTrue(file.text(quoted) in file.text(text), "${file.code} $text")
            }
        }
    }
}
