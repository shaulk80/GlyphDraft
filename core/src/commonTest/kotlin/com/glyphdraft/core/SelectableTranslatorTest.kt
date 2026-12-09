package com.glyphdraft.core

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SelectableTranslatorTest {
    private val calls = ArrayList<String>()

    @Test
    fun theChosenTranslatorTranslatesAndNoOtherOne() =
        runTest {
            val cases =
                listOf(
                    Triple(null, Outcome.Success("device"), listOf("device")),
                    Triple("first", Outcome.Success("first"), listOf("first")),
                    // A failure is reported as it is: the device does not translate instead.
                    Triple("failing", Outcome.Failure("failing"), listOf("failing")),
                    Triple("unknown", Outcome.Failure("The online translator \"unknown\" is not part of this version."), emptyList()),
                )

            for ((chosen, expected, called) in cases) {
                calls.clear()
                val online = mapOf("first" to NamedTranslator("first"), "failing" to NamedTranslator("failing", fails = true))
                val translator = SelectableTranslator(NamedTranslator("device"), online) { chosen }

                val outcome = translator.translate("text", Language.English, Language.German)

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
            val translator = SelectableTranslator(NamedTranslator("device"), mapOf("first" to NamedTranslator("first"))) { chosen }

            translator.translate("text", Language.English, Language.German)
            chosen = "first"
            translator.translate("text", Language.English, Language.German)

            assertEquals(listOf("device", "first"), calls)
        }

    @Test
    fun theTextAndTheLanguagesReachTheTranslatorUnchanged() =
        runTest {
            val seen = ArrayList<Triple<String, Language, Language>>()
            val recording =
                object : Translator {
                    override suspend fun translate(text: String, from: Language, to: Language): Outcome<Translation> {
                        seen.add(Triple(text, from, to))
                        return Outcome.Success(Translation(text, from, to, listOf(from, to)))
                    }
                }

            SelectableTranslator(NamedTranslator("device"), mapOf("first" to recording)) { "first" }
                .translate("one\n\ntwo", Language.Russian, Language.Hebrew)

            assertEquals(listOf(Triple("one\n\ntwo", Language.Russian, Language.Hebrew)), seen)
        }

    @Test
    fun onlyATranslationThatWentOnlineNamesItsService() =
        runTest {
            // chosen, expected service, target
            val cases =
                listOf(
                    Triple(null, null, Language.German),
                    Triple("first", "first", Language.German),
                    Triple("first", null, Language.English),
                )

            for ((chosen, service, target) in cases) {
                val translator = SelectableTranslator(NamedTranslator("device"), mapOf("first" to NamedTranslator("first"))) { chosen }

                val outcome = translator.translate("text", Language.English, target)

                assertEquals(service, (outcome as Outcome.Success).value.onlineService, "chosen $chosen, target ${target.code}")
            }
        }

    @Test
    fun noOnlineTranslationOffersNothing() {
        assertEquals(emptyList(), OnlineTranslation.None.translators)
        assertEquals(emptyMap(), OnlineTranslation.None.engines)
    }

    @Test
    fun theEngineOfEachTranslatorIsFoundByItsId() {
        val first = NamedTranslator("first")
        val second = NamedTranslator("second")
        val online =
            OnlineTranslation(
                listOf(
                    OnlineTranslationProvider(describe("first"), first),
                    OnlineTranslationProvider(describe("second"), second),
                ),
            )

        assertEquals(listOf("first", "second"), online.translators.map { it.id })
        assertEquals(mapOf("first" to first, "second" to second), online.engines)
    }

    private fun describe(id: String) = OnlineTranslator(id, "Service $id", "model-$id", "https://example.com/terms", "data use")

    private inner class NamedTranslator(private val name: String, private val fails: Boolean = false) : Translator {
        override suspend fun translate(text: String, from: Language, to: Language): Outcome<Translation> {
            calls.add(name)
            if (fails) {
                return Outcome.Failure(name)
            }

            return Outcome.Success(Translation(name, from, to, listOf(from, to)))
        }
    }
}
