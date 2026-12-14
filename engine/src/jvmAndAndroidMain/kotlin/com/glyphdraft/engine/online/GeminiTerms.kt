package com.glyphdraft.engine.online

/** The conditions of the Gemini API that the app states wherever Gemini can be chosen (decisions 0050 and 0052). */
internal object GeminiTerms {
    private const val AUDIENCE =
        "Google offers this service for professional or business use, not consumer use, and only to people 18 or older."

    private const val KEY_KIND = "The app cannot tell which kind of key you have."

    /** [sent] is what goes to Google, as in "your audio and its text". */
    private fun freeKey(sent: String): String =
        "With a free key, Google may use $sent to improve its products, and people may review them. With a paid key it " +
            "does not. In the EEA, Switzerland and the UK, use a paid key."

    /** For any step: who may use the service and what a free key means for [sent]. */
    fun conditions(sent: String): List<String> = listOf(AUDIENCE, freeKey(sent), KEY_KIND)

    /** For reading and translating: the requests also go to the log of the user's own project. */
    const val OWN_LOG =
        "By default Google also logs requests in your own Google project (projects created from 26 October 2026); you " +
            "can switch that off in AI Studio."
}
