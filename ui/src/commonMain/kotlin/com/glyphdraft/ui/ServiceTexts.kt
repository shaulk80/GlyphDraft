package com.glyphdraft.ui

import com.glyphdraft.core.ServiceFact
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.google_audience
import com.glyphdraft.ui.resources.google_free_key_audio
import com.glyphdraft.ui.resources.google_free_key_images
import com.glyphdraft.ui.resources.google_free_key_text
import com.glyphdraft.ui.resources.google_key_kind
import com.glyphdraft.ui.resources.google_own_log
import com.glyphdraft.ui.resources.google_speech_daily_limit
import com.glyphdraft.ui.resources.google_speech_gaps
import com.glyphdraft.ui.resources.model_haiku_reading
import com.glyphdraft.ui.resources.model_haiku_translation
import com.glyphdraft.ui.resources.model_opus_reading
import com.glyphdraft.ui.resources.model_opus_translation
import com.glyphdraft.ui.resources.model_sonnet_reading
import com.glyphdraft.ui.resources.model_sonnet_translation
import com.glyphdraft.ui.resources.price_google_reading
import com.glyphdraft.ui.resources.price_google_speech
import com.glyphdraft.ui.resources.price_google_translation
import com.glyphdraft.ui.resources.price_openai_reading
import com.glyphdraft.ui.resources.price_openai_speech
import com.glyphdraft.ui.resources.price_openai_translation
import com.glyphdraft.ui.resources.service_anthropic_gets_image
import com.glyphdraft.ui.resources.service_anthropic_gets_text
import com.glyphdraft.ui.resources.service_google_gets_audio
import com.glyphdraft.ui.resources.service_google_gets_image
import com.glyphdraft.ui.resources.service_google_gets_text
import com.glyphdraft.ui.resources.service_openai_gets_audio
import com.glyphdraft.ui.resources.service_openai_gets_image
import com.glyphdraft.ui.resources.service_openai_gets_text
import org.jetbrains.compose.resources.StringResource

/** The text of [fact]; each fact is named here, so a new one without a text does not compile. */
internal fun textOf(fact: ServiceFact): StringResource =
    when (fact) {
        ServiceFact.AnthropicGetsImage -> Res.string.service_anthropic_gets_image
        ServiceFact.AnthropicGetsText -> Res.string.service_anthropic_gets_text
        ServiceFact.OpenAiGetsImage -> Res.string.service_openai_gets_image
        ServiceFact.OpenAiGetsAudio -> Res.string.service_openai_gets_audio
        ServiceFact.OpenAiGetsText -> Res.string.service_openai_gets_text
        ServiceFact.GoogleGetsImage -> Res.string.service_google_gets_image
        ServiceFact.GoogleGetsAudio -> Res.string.service_google_gets_audio
        ServiceFact.GoogleGetsText -> Res.string.service_google_gets_text
        ServiceFact.OpenAiReadingPrice -> Res.string.price_openai_reading
        ServiceFact.OpenAiSpeechPrice -> Res.string.price_openai_speech
        ServiceFact.OpenAiTranslationPrice -> Res.string.price_openai_translation
        ServiceFact.GoogleReadingPrice -> Res.string.price_google_reading
        ServiceFact.GoogleSpeechPrice -> Res.string.price_google_speech
        ServiceFact.GoogleTranslationPrice -> Res.string.price_google_translation
        ServiceFact.OpusForReading -> Res.string.model_opus_reading
        ServiceFact.SonnetForReading -> Res.string.model_sonnet_reading
        ServiceFact.HaikuForReading -> Res.string.model_haiku_reading
        ServiceFact.HaikuForTranslation -> Res.string.model_haiku_translation
        ServiceFact.SonnetForTranslation -> Res.string.model_sonnet_translation
        ServiceFact.OpusForTranslation -> Res.string.model_opus_translation
        ServiceFact.GoogleAudience -> Res.string.google_audience
        ServiceFact.GoogleFreeKeyAndImages -> Res.string.google_free_key_images
        ServiceFact.GoogleFreeKeyAndAudio -> Res.string.google_free_key_audio
        ServiceFact.GoogleFreeKeyAndText -> Res.string.google_free_key_text
        ServiceFact.GoogleKeyKindUnknown -> Res.string.google_key_kind
        ServiceFact.GoogleOwnLog -> Res.string.google_own_log
        ServiceFact.GoogleSpeechDailyLimit -> Res.string.google_speech_daily_limit
        ServiceFact.GoogleSpeechGaps -> Res.string.google_speech_gaps
    }
