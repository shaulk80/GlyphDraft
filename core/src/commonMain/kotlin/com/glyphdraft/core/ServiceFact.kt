package com.glyphdraft.core

/**
 * What the user gets to know about an online service or one of its models: what happens to the data, what it costs and
 * under which conditions it works. Each is one text of the screens (decision 0066), with the figures and terms of the
 * decision that is named here: when one of them changes, the text changes in every language.
 */
enum class ServiceFact {
    // What happens to an image, an audio file or a text that is sent (decisions 0024, 0045, 0050 and 0052).
    AnthropicGetsImage,
    AnthropicGetsText,
    OpenAiGetsImage,
    OpenAiGetsAudio,
    OpenAiGetsText,
    GoogleGetsImage,
    GoogleGetsAudio,
    GoogleGetsText,

    // What a service with one model costs (decisions 0050 and 0052).
    OpenAiReadingPrice,
    OpenAiSpeechPrice,
    OpenAiTranslationPrice,
    GoogleReadingPrice,
    GoogleSpeechPrice,
    GoogleTranslationPrice,

    // How the models of Claude compare (decision 0049).
    OpusForReading,
    SonnetForReading,
    HaikuForReading,
    HaikuForTranslation,
    SonnetForTranslation,
    OpusForTranslation,

    // The conditions of the Gemini API (decisions 0050 and 0052).
    GoogleAudience,
    GoogleFreeKeyAndImages,
    GoogleFreeKeyAndAudio,
    GoogleFreeKeyAndText,
    GoogleKeyKindUnknown,
    GoogleOwnLog,
    GoogleSpeechDailyLimit,
    GoogleSpeechGaps,
}
