package com.glyphdraft.core

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SelectableOcrEngineTest {
    private val image = ImageInput("page.png", byteArrayOf(1))
    private val calls = ArrayList<String>()
    private val corrections = ArrayList<Boolean>()

    @Test
    fun theChosenEngineReadsAndNoOtherOne() =
        runTest {
            val cases =
                listOf(
                    Triple(null, Outcome.Success("device"), listOf("device")),
                    Triple("first", Outcome.Success("first"), listOf("first")),
                    // A failure is reported as it is: the device does not read instead.
                    Triple("failing", Outcome.Failure("failing"), listOf("failing")),
                    Triple("unknown", Outcome.Failure("The online reader \"unknown\" is not part of this version."), emptyList()),
                )

            for ((chosen, expected, called) in cases) {
                calls.clear()
                val online = mapOf("first" to engines("first"), "failing" to engines("failing", fails = true))
                val engine = SelectableOcrEngine(NamedEngine("device"), online) { chosen?.let { OnlineChoice(it) } }

                val outcome = engine.recognize(image, Language.German)

                val actual =
                    when (outcome) {
                        is Outcome.Success -> Outcome.Success(outcome.value.text)
                        is Outcome.Failure -> outcome
                    }
                assertEquals(expected, actual, "chosen $chosen")
                assertEquals(called, calls, "chosen $chosen")
            }
        }

    @Test
    fun theChoiceIsAskedOnEveryCall() =
        runTest {
            var chosen: String? = null
            val engine = SelectableOcrEngine(NamedEngine("device"), mapOf("first" to engines("first"))) { chosen?.let { OnlineChoice(it) } }

            engine.recognize(image, null)
            chosen = "first"
            engine.recognize(image, null)

            assertEquals(listOf("device", "first"), calls)
        }

    @Test
    fun theEngineThatReadsIsAskedForACorrectionAsTheCallerAsked() =
        runTest {
            for (chosen in listOf(null, "first")) {
                for (correct in listOf(false, true)) {
                    corrections.clear()
                    val engine = SelectableOcrEngine(NamedEngine("device"), mapOf("first" to engines("first"))) { chosen?.let { OnlineChoice(it) } }

                    engine.recognize(image, null, correct)

                    assertEquals(listOf(correct), corrections, "chosen $chosen, correct $correct")
                }
            }
        }

    @Test
    fun theEngineOfTheChosenModelReads() =
        runTest {
            val models = OnlineModels(OnlineModel("small", "Small"), listOf(OnlineModel("big", "Big")))
            val online = mapOf("first" to ModelEngines<OcrEngine>(models) { NamedEngine(it.id) })
            // chosen model, the engine that reads
            val cases = listOf(null to "small", "small" to "small", "big" to "big", "gone" to "small")

            for ((model, called) in cases) {
                calls.clear()
                val engine = SelectableOcrEngine(NamedEngine("device"), online) { OnlineChoice("first", model) }

                engine.recognize(image, null)

                assertEquals(listOf(called), calls, "model $model")
            }
        }

    /** The engines of a service with one model; its engine is called [name]. */
    private fun engines(name: String, fails: Boolean = false): ModelEngines<OcrEngine> =
        ModelEngines(OnlineModels(OnlineModel("model", "Model"))) { NamedEngine(name, fails) }

    private inner class NamedEngine(private val name: String, private val fails: Boolean = false) : OcrEngine {
        override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> {
            calls.add(name)
            corrections.add(correct)
            if (fails) {
                return Outcome.Failure(name)
            }

            return Outcome.Success(RecognitionResult(name, Language.English, detected = true))
        }
    }
}
