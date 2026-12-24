package com.glyphdraft.engine.ocr

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PackName
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PaddleReaderTest {
    private val image = TestImages.solid(400, 100, PixelImage.WHITE)
    private val rows = listOf(listOf(lineBox(20.0, 100.0)), listOf(lineBox(50.0, 300.0)), listOf(lineBox(80.0, 200.0)))

    @Test
    fun choosesThePackWithTheHighestMeanConfidenceAndTiesGoToTheFirst() =
        runTest {
            val cases =
                listOf(
                    listOf("a" to 0.5f, "b" to 0.9f, "c" to 0.7f) to "b",
                    listOf("a" to 0.9f, "b" to 0.9f) to "a",
                    listOf("a" to 0.0f, "b" to 0.0f) to "a",
                    listOf("only" to 0.1f) to "only",
                )

            for ((confidences, expected) in cases) {
                val recognizers = confidences.associate { (id, confidence) -> id to FakeRecognizer(id, confidence) }
                val reader = PaddleReader(FakeModelSource(FakeDetector(emptyList()), recognizers))
                val best = reader.chooseBest(image, rows, confidences.map { pack(it.first) })
                assertEquals(Outcome.Success(pack(expected)), best, "confidences: $confidences")
            }
        }

    /** The recognizers' confidences do not compare, but a script that only one pack serves tells which one can read (#64). */
    @Test
    fun aPackThatReadsAScriptOnlyItServesWinsOverConfidence() =
        runTest {
            val latin = pack("latin", Language.English, Language.Chinese)
            val russian = pack("russian", Language.Russian)

            class Case(val name: String, val latinRead: Pair<String, Float>, val russianRead: Pair<String, Float>, val expected: ModelPack)

            val cases =
                listOf(
                    Case("Cyrillic from the Russian pack", "Bcem npuBem" to 0.83f, "Всем привет" to 0.53f, russian),
                    Case("Latin letters say nothing", "Hello there" to 0.99f, "Hello there" to 0.97f, latin),
                    Case("Latin letters say nothing, whoever is surer", "Hello there" to 0.90f, "Hello there" to 0.91f, russian),
                    // Each probe line gives one Cyrillic letter, two in all.
                    Case("too few letters to count", "Hello" to 0.9f, "в 12:30" to 0.5f, latin),
                    Case("a mixed page that is mostly Cyrillic", "Hello, , !" to 0.9f, "Hello, добро пожаловать" to 0.8f, russian),
                    Case("both read a script of their own", "今天天气很好" to 1.0f, "Всем привет" to 0.4f, latin),
                    Case("both read a script of their own, the other way round", "今天天气很好" to 0.3f, "Всем привет" to 0.4f, russian),
                )

            for (case in cases) {
                val recognizers =
                    mapOf(
                        latin.id to FakeRecognizer(case.latinRead.first, case.latinRead.second),
                        russian.id to FakeRecognizer(case.russianRead.first, case.russianRead.second),
                    )
                val reader = PaddleReader(FakeModelSource(FakeDetector(emptyList()), recognizers))

                assertEquals(Outcome.Success(case.expected), reader.chooseBest(image, rows, listOf(latin, russian)), case.name)
            }
        }

    @Test
    fun aScriptThatTwoPacksServeIsDecidedByConfidence() =
        runTest {
            val russian = pack("russian", Language.Russian)
            val other = pack("other", Language.Russian)
            val recognizers = mapOf(russian.id to FakeRecognizer("Всем привет", 0.5f), other.id to FakeRecognizer("Всем привет", 0.6f))
            val reader = PaddleReader(FakeModelSource(FakeDetector(emptyList()), recognizers))

            assertEquals(Outcome.Success(other), reader.chooseBest(image, rows, listOf(russian, other)))
        }

    private fun pack(id: String, vararg languages: Language): ModelPack = ModelPack(id, PackName.LatinChineseJapanese, languages.toSet(), 1)

    @Test
    fun probesOnlyTheTwoLongestLinesAndOpensOnlyWhatItNeeds() =
        runTest {
            val recognizers = mapOf("a" to FakeRecognizer("a", 0.5f), "b" to FakeRecognizer("b", 0.6f), "unused" to FakeRecognizer("unused", 0.9f))
            val source = FakeModelSource(FakeDetector(emptyList()), recognizers)

            PaddleReader(source).chooseBest(image, rows, listOf(pack("a"), pack("b")))

            assertEquals(listOf("a", "b"), source.opened)
            assertEquals(listOf(300, 200), recognizers.getValue("a").widths)
            assertEquals(listOf(300, 200), recognizers.getValue("b").widths)
        }

    @Test
    fun aSingleCandidateIsNotProbed() =
        runTest {
            val recognizer = FakeRecognizer("a", 0.5f)
            val source = FakeModelSource(FakeDetector(emptyList()), mapOf("a" to recognizer))

            assertEquals(Outcome.Success(pack("a")), PaddleReader(source).chooseBest(image, rows, listOf(pack("a"))))
            assertEquals(emptyList(), recognizer.widths)
        }

    @Test
    fun keepsRecognizersOpenBetweenCallsAndClosesThemOnClose() =
        runTest {
            val detector = FakeDetector(listOf(lineBox(50.0, 300.0)))
            val recognizer = FakeRecognizer("a", 0.5f)
            val source = FakeModelSource(detector, mapOf("a" to recognizer))
            val reader = PaddleReader(source)

            reader.read(image, rows, "a")
            reader.read(image, rows, "a")
            reader.detectRows(image)

            assertEquals(listOf("a"), source.opened)
            assertEquals(false, recognizer.closed)
            reader.close()
            assertEquals(true, recognizer.closed)
            assertEquals(true, detector.closed)
        }

    @Test
    fun aPackThatCannotBeOpenedIsAFailure() =
        runTest {
            val reader = PaddleReader(FakeModelSource(FakeDetector(emptyList()), emptyMap()))

            assertIs<Outcome.Failure>(reader.read(image, rows, "missing"))
            assertIs<Outcome.Failure>(reader.chooseBest(image, rows, listOf(pack("missing"), pack("other"))))
        }
}
