package com.glyphdraft.engine.online

import com.glyphdraft.core.ServiceFact

/** The conditions of the Gemini API that the app states wherever Gemini can be chosen (decisions 0050 and 0052). */
internal object GeminiTerms {
    /** For any step: who may use the service and what a free key means for what is sent ([freeKey]). */
    fun conditions(freeKey: ServiceFact): List<ServiceFact> =
        listOf(ServiceFact.GoogleAudience, freeKey, ServiceFact.GoogleKeyKindUnknown)
}
