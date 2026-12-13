package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.Outcome

/** What is asked of a model: how it is to behave ([system]) and the request itself ([user]). */
internal class ModelPrompt(
    val system: String,
    val user: String,
)

/** A finished answer of a model: its text, which may be empty, and the name of the model that wrote it. */
internal class ModelAnswer(
    rawText: String,
    val modelName: String,
) {
    /** With plain line ends and nothing around it, whatever the service sends. */
    val text: String = rawText.replace("\r\n", "\n").trim()
}

/**
 * The name of the model that an answer says it is from; [asked] when it names none, its id when it is neither that nor one
 * of [known].
 */
internal fun answeredModelName(answeredId: String?, asked: OnlineModel, known: List<OnlineModel> = emptyList()): String {
    if (answeredId == null || answeredId == asked.id) {
        return asked.name
    }

    return known.firstOrNull { it.id == answeredId }?.name ?: answeredId
}

/** A model of an online service that reads a page: what differs from vendor to vendor. */
internal interface ReadingService {
    /** What the user calls the service, for messages. */
    val vendor: String

    /**
     * Asks [prompt] about one picture, with the user's key. [jpeg] is called once the key is known to be usable, so that
     * nothing is prepared for a call that cannot be made. Only a finished answer is a success.
     */
    suspend fun ask(prompt: ModelPrompt, jpeg: () -> Outcome<ByteArray>): Outcome<ModelAnswer>
}

/** A model of an online service that translates: what differs from vendor to vendor. */
internal interface TranslatingService {
    /** What the user calls the service, for messages. */
    val vendor: String

    /** Asks [prompt] with the user's key. Only a finished answer is a success. */
    suspend fun ask(prompt: ModelPrompt): Outcome<ModelAnswer>
}
