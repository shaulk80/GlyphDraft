package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import kotlin.test.assertNotNull

/**
 * The model that the tests with the real API ask: the one that `GLYPHDRAFT_ONLINE_MODEL` names, else the default of
 * [models]. An id that [models] does not hold fails the test, so that no money goes to another model than the one meant.
 */
internal fun onlineTestModel(models: OnlineModels): OnlineModel {
    val id = System.getenv("GLYPHDRAFT_ONLINE_MODEL")
    if (id.isNullOrBlank()) {
        return models.default
    }

    return assertNotNull(models.all.firstOrNull { it.id == id }, "GLYPHDRAFT_ONLINE_MODEL names no offered model: $id")
}

/**
 * Where the tests with the real API send their calls: the API itself, or the recorder of a spike on this computer
 * (`spikes/model-choice/record.py`) when `GLYPHDRAFT_ONLINE_RECORDER_PORT` names its port. Only a port can be named, so
 * the key cannot be sent to another computer.
 */
internal fun onlineTestBaseUrl(): String {
    val port = System.getenv("GLYPHDRAFT_ONLINE_RECORDER_PORT")?.toIntOrNull() ?: return ClaudeClient.BASE_URL

    return "http://127.0.0.1:$port"
}
