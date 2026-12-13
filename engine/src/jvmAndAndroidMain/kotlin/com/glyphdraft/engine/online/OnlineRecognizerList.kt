package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineRecognizer

/** The provider list for speech (decision 0050): every online recognizer the app offers, in the order the user sees them. */
object OnlineRecognizerList {
    val OpenAi =
        OnlineRecognizer(
            id = OpenAiApi.ID,
            name = "OpenAI",
            note = "About 0.27 US dollars per hour of audio, paid with your OpenAI key.",
            termsUrl = "https://openai.com/policies/services-agreement/",
            dataUse =
                "The audio is sent to OpenAI in pieces and written down with your own API key, which is billed for it. " +
                    "OpenAI does not train its models on it unless you opt in, and may keep it for up to 30 days.",
        )

    val Gemini =
        OnlineRecognizer(
            id = GeminiApi.ID,
            name = "Gemini (Google)",
            note = "About 0.19 US dollars per hour of audio, or free with limits.",
            termsUrl = "https://ai.google.dev/gemini-api/terms",
            dataUse =
                "The audio is sent to Google in pieces and written down with your own API key. With a paid key Google " +
                    "does not train its models on it and keeps it for a limited time to detect abuse (55 days).",
            conditions =
                listOf(
                    "Google offers this service for professional or business use, not consumer use, and only to people " +
                        "18 or older.",
                    "With a free key, Google may use your audio and its text to improve its products, and people may " +
                        "review them. With a paid key it does not. In the EEA, Switzerland and the UK, use a paid key.",
                    "The app cannot tell which kind of key you have.",
                    "A free key allows 300 requests a day (December 2026), at most about 5 hours of audio.",
                    "The service is sometimes too busy to answer, and in our test it once left out part of a recording.",
                ),
        )

    val all: List<OnlineRecognizer> = listOf(OpenAi, Gemini)
}
