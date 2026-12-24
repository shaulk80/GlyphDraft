package com.glyphdraft.engine.models

import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.Outcome

/** What was read from the files of a model; a fault in them, which its reader names in English, means that the model is unusable. */
internal fun <T> Outcome<T>.fromModelFiles(): Outcome<T> =
    when (this) {
        is Outcome.Success -> this
        is Outcome.Failure -> Outcome.Failure(ModelProblem.Unusable(message), cause)
    }
