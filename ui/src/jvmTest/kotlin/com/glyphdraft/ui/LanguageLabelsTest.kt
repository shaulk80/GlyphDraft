package com.glyphdraft.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.PackName
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.state.Source
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

private fun modelOf(from: Language, to: Language, experimental: Boolean = false): ModelPack =
    StubModelCatalog.translationPack(from, to, experimental = experimental)

private val englishToGerman = modelOf(Language.English, Language.German)
private val germanToEnglish = modelOf(Language.German, Language.English)
private val englishToRussian = modelOf(Language.English, Language.Russian)
private val russianToHebrew = modelOf(Language.Russian, Language.Hebrew, experimental = true)

/** What the labels say in the language [code]: a [target] with all its notes, and the word for 1, 2, 5 and 20 bytes. */
private data class SpokenLabels(val code: String, val target: String, val bytes: List<String>)

/** The names of languages and files with what is said about them, put together from the texts of the app. */
@OptIn(ExperimentalTestApi::class)
class LanguageLabelsTest {
    private val systemLocale = Locale.getDefault()
    private val state =
        AppState(
            packs = listOf(englishToGerman, germanToEnglish, englishToRussian, russianToHebrew),
            installedPackIds = setOf(englishToGerman.id, germanToEnglish.id),
        )

    @BeforeTest
    fun speakEnglish() {
        Locale.setDefault(Locale.ENGLISH)
    }

    @AfterTest
    fun restore() {
        Locale.setDefault(systemLocale)
    }

    /** What [label] says for each of [cases]. */
    private fun <T> ComposeUiTest.labelsOf(cases: List<T>, label: @Composable (T) -> String): List<String> {
        var labels = emptyList<String>()
        setContent { labels = cases.map { label(it) } }
        waitForIdle()
        return labels
    }

    @Test
    fun theLabelOfATargetTellsHowThePairIsTranslated() =
        runComposeUiTest {
            val cases =
                listOf(
                    Triple(Language.English, Language.German, "German"),
                    Triple(Language.English, Language.Russian, "Russian (download needed)"),
                    Triple(Language.English, Language.Hebrew, "Hebrew (via Russian, download needed, experimental)"),
                    Triple(Language.German, Language.Russian, "Russian (via English, download needed)"),
                    Triple(Language.German, Language.Hebrew, "Hebrew (via English and Russian, download needed, experimental)"),
                    Triple(Language.Hebrew, Language.German, "German (not available)"),
                    Triple(Language.German, Language.German, "German"),
                    Triple(null, Language.Hebrew, "Hebrew"),
                )

            assertEquals(cases.map { it.third }, labelsOf(cases) { (source, target) -> targetLabel(state, target, source) })
        }

    @Test
    fun aLanguageThatNeedsADownloadSaysSo() =
        runComposeUiTest {
            val reader = ModelPack("latin", PackName.LatinChineseJapanese, setOf(Language.German), 1L)
            val withReader = AppState(packs = listOf(reader), installedPackIds = setOf(reader.id))
            val cases = listOf(Language.German to "German", Language.Hebrew to "Hebrew (download needed)")

            assertEquals(cases.map { it.second }, labelsOf(cases) { (language) -> languageLabel(withReader, language, InputKind.Image) })
        }

    @Test
    fun theSizeOfAnImageIsCountedInBytes() =
        runComposeUiTest {
            val cases = listOf(1 to "scan.png (1 byte)", 2 to "scan.png (2 bytes)", 0 to "scan.png (0 bytes)")

            assertEquals(cases.map { it.second }, labelsOf(cases) { (size) -> describe(Source.Image(ImageInput("scan.png", ByteArray(size)))) })
        }

    /** A name has a capital at the start of an entry and stays as it is inside the brackets. */
    @Test
    fun anotherLanguageHasItsOwnFormsOfNamesAndNumbers() {
        val cases =
            listOf(
                SpokenLabels("ru", "Иврит (через английский и русский, нужно скачать, экспериментально)", listOf("байт", "байта", "байт", "байт")),
                SpokenLabels("he", "עברית (דרך אנגלית וגם רוסית, נדרשת הורדה, ניסיוני)", listOf("בית", "בתים", "בתים", "בתים")),
            )

        for (case in cases) {
            Locale.setDefault(Locale.forLanguageTag(case.code))
            runComposeUiTest {
                val sizes = listOf(1, 2, 5, 20)
                val labels =
                    labelsOf(sizes + null) { size ->
                        if (size == null) {
                            targetLabel(state, Language.Hebrew, Language.German)
                        } else {
                            describe(Source.Image(ImageInput("scan.png", ByteArray(size))))
                        }
                    }

                assertEquals(case.target, labels.last())
                assertEquals(case.bytes, labels.dropLast(1).map { label -> label.substringAfter('(').filter { it.isLetter() } })
            }
        }
    }
}
