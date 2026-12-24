package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.ServiceFact

/** The provider list for speech (decision 0050): every online recognizer the app offers, in the order the user sees them. */
object OnlineRecognizerList {
    val OpenAi =
        OnlineRecognizer(
            id = OpenAiApi.ID,
            name = "OpenAI",
            note = ServiceFact.OpenAiSpeechPrice,
            termsUrl = "https://openai.com/policies/services-agreement/",
            dataUse = ServiceFact.OpenAiGetsAudio,
        )

    val Gemini =
        OnlineRecognizer(
            id = GeminiApi.ID,
            name = "Gemini (Google)",
            note = ServiceFact.GoogleSpeechPrice,
            termsUrl = "https://ai.google.dev/gemini-api/terms",
            dataUse = ServiceFact.GoogleGetsAudio,
            conditions =
                GeminiTerms.conditions(ServiceFact.GoogleFreeKeyAndAudio) +
                    listOf(ServiceFact.GoogleSpeechDailyLimit, ServiceFact.GoogleSpeechGaps),
        )

    val all: List<OnlineRecognizer> = listOf(OpenAi, Gemini)
}
