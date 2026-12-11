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
