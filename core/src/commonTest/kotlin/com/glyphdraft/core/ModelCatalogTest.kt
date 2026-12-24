package com.glyphdraft.core

import com.glyphdraft.core.stub.StubModelCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModelCatalogTest {
    private val latin = ModelPack("latin", PackName.LatinChineseJapanese, setOf(Language.English, Language.German), 100)
    private val russian = ModelPack("eslav", PackName.OneLanguage(Language.Russian), setOf(Language.Russian), 50)
    private val russianToo = ModelPack("cyrillic", PackName.OneLanguage(Language.Russian), setOf(Language.Russian), 60)

    private fun catalog(installed: Set<String>) =
        StubModelCatalog(packs = listOf(latin, russian, russianToo), installed = installed)

    @Test
    fun usableLanguagesAreThoseOfInstalledPacks() {
        val cases =
            listOf(
                emptySet<String>() to emptySet(),
                setOf("latin") to setOf(Language.English, Language.German),
                setOf("latin", "eslav") to setOf(Language.English, Language.German, Language.Russian),
            )

        for ((installed, expected) in cases) {
            assertEquals(expected, catalog(installed).usableLanguages(), "installed=$installed")
        }
    }

    @Test
    fun knownLanguagesIgnoreInstallState() {
        assertEquals(
            setOf(Language.English, Language.German, Language.Russian),
            catalog(emptySet()).knownLanguages(),
        )
    }

    @Test
    fun packForPrefersInstalledThenFirstListed() {
        val cases =
            listOf(
                Triple(emptySet<String>(), Language.Russian, russian),
                Triple(setOf("cyrillic"), Language.Russian, russianToo),
                Triple(setOf("eslav", "cyrillic"), Language.Russian, russian),
                Triple(emptySet<String>(), Language.English, latin),
            )

        for ((installed, language, expected) in cases) {
            assertEquals(expected, catalog(installed).packFor(language), "installed=$installed, language=$language")
        }
    }

    @Test
    fun packForUnknownLanguageIsNull() {
        assertNull(catalog(emptySet()).packFor(Language.Hebrew))
    }

    @Test
    fun installedPacksKeepCatalogOrderAndIsInstalledMatches() {
        val catalog = catalog(setOf("cyrillic", "latin"))

        assertEquals(listOf(latin, russianToo), catalog.installedPacks())
        assertTrue(catalog.isInstalled(latin))
        assertFalse(catalog.isInstalled(russian))
    }

    @Test
    fun translationPacksReadNoLanguageAndAreFoundByDirection() {
        val deToEn = TranslationDirection(Language.German, Language.English)
        val enToDe = TranslationDirection(Language.English, Language.German)
        val germanToEnglish = ModelPack("de-en", PackName.Translation(deToEn), emptySet(), 110, deToEn)
        val englishToGerman = ModelPack("en-de", PackName.Translation(enToDe), emptySet(), 112, enToDe, experimental = true)
        val catalog = StubModelCatalog(packs = listOf(latin, germanToEnglish, englishToGerman), installed = setOf("latin", "en-de"))

        assertEquals(listOf(germanToEnglish, englishToGerman), catalog.translationPacks())
        assertEquals(setOf(Language.English, Language.German), catalog.usableLanguages())
        assertEquals(setOf(Language.English, Language.German), catalog.knownLanguages())
        assertEquals(setOf(enToDe), catalog.usableDirections())
        assertEquals(germanToEnglish, catalog.packFor(deToEn))
        assertEquals(englishToGerman, catalog.packFor(enToDe))
        assertNull(catalog.packFor(TranslationDirection(Language.English, Language.Japanese)))
    }

    @Test
    fun speechPacksHearLanguagesButNeverCountAsReadersOfImages() {
        val speech = ModelPack("speech", PackName.SmallerSpeech, setOf(Language.Russian, Language.Hebrew), 78, kind = PackKind.Speech)
        val catalog = StubModelCatalog(packs = listOf(speech, latin, russian), installed = setOf("speech"))

        assertEquals(listOf(latin, russian), catalog.packs.reading())
        assertEquals(emptySet(), catalog.usableLanguages())
        assertEquals(setOf(Language.English, Language.German, Language.Russian), catalog.knownLanguages())
        assertEquals(russian, catalog.packFor(Language.Russian))
        assertNull(catalog.packFor(Language.Hebrew))
        assertEquals(emptyList(), catalog.translationPacks())
    }

    @Test
    fun theSpeechPackIsTheLastInstalledOneThatHearsTheLanguageElseTheFirstListed() {
        val base = ModelPack("base", PackName.SmallerSpeech, setOf(Language.English, Language.Hebrew), 78, kind = PackKind.Speech)
        val small = ModelPack("small", PackName.MoreAccurateSpeech, setOf(Language.English), 250, kind = PackKind.Speech)
        val packs = listOf(latin, base, small)
        val cases =
            listOf(
                Triple(emptySet<String>(), null, base),
                Triple(setOf("latin"), null, base),
                Triple(setOf("base"), null, base),
                Triple(setOf("small"), null, small),
                Triple(setOf("base", "small"), null, small),
                Triple(setOf("base", "small"), Language.Hebrew, base),
                Triple(setOf("small"), Language.Hebrew, base),
                Triple(setOf("base", "small"), Language.Japanese, null),
            )

        for ((installed, language, expected) in cases) {
            assertEquals(expected, packs.speechPack(installed, language), "installed=$installed, language=$language")
        }
    }

    @Test
    fun theChosenSpeechPackIsUsedWhenItIsInstalledAndHearsTheLanguage() {
        val base = ModelPack("base", PackName.SmallerSpeech, setOf(Language.English, Language.Hebrew), 78, kind = PackKind.Speech)
        val small = ModelPack("small", PackName.MoreAccurateSpeech, setOf(Language.English), 250, kind = PackKind.Speech)
        val packs = listOf(latin, base, small)
        val both = setOf("base", "small")
        val cases =
            listOf(
                SpeechChoice("base", both, null, base),
                SpeechChoice("small", both, null, small),
                SpeechChoice(null, both, null, small),
                // A choice that is not installed (removed, or never downloaded) counts as none.
                SpeechChoice("base", setOf("small"), null, small),
                SpeechChoice("small", setOf("base"), null, base),
                SpeechChoice("nonsense", both, null, small),
                // A choice that does not hear the language gives way to one that does.
                SpeechChoice("small", both, Language.Hebrew, base),
                SpeechChoice("base", emptySet(), null, base),
            )

        for (case in cases) {
            assertEquals(case.expected, packs.speechPack(case.installed, case.language, case.chosen), "$case")
        }
    }

    private data class SpeechChoice(val chosen: String?, val installed: Set<String>, val language: Language?, val expected: ModelPack)

    @Test
    fun thePreferredSpeechPackIsOfferedButAnInstalledOneIsUsed() {
        val base = ModelPack("base", PackName.SmallerSpeech, setOf(Language.English, Language.Hebrew), 78, kind = PackKind.Speech)
        val small =
            ModelPack("small", PackName.MoreAccurateSpeech, setOf(Language.English), 250, kind = PackKind.Speech, preferred = true)
        val packs = listOf(latin, base, small)
        val cases =
            listOf(
                Triple(emptySet<String>(), null, small),
                Triple(setOf("latin"), null, small),
                Triple(setOf("base"), null, base),
                Triple(setOf("small"), null, small),
                Triple(setOf("base", "small"), null, small),
                Triple(emptySet<String>(), Language.Hebrew, base),
                Triple(emptySet<String>(), Language.Japanese, null),
            )

        for ((installed, language, expected) in cases) {
            assertEquals(expected, packs.speechPack(installed, language), "installed=$installed, language=$language")
        }
    }

    @Test
    fun theKindFollowsFromTheDirectionUnlessItIsGiven() {
        val translation = StubModelCatalog.translationPack(Language.German, Language.English)

        assertEquals(PackKind.Reading, latin.kind)
        assertEquals(PackKind.Translation, translation.kind)
    }

    @Test
    fun installProgressFraction() {
        val cases =
            listOf(
                InstallProgress(0, 0) to null,
                InstallProgress(10, 0) to null,
                InstallProgress(0, 200) to 0.0,
                InstallProgress(50, 200) to 0.25,
                InstallProgress(200, 200) to 1.0,
                InstallProgress(300, 200) to 1.0,
            )

        for ((progress, expected) in cases) {
            assertEquals(expected, progress.fraction, "progress=$progress")
        }
    }
}
