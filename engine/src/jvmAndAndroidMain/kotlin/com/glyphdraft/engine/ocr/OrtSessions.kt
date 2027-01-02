package com.glyphdraft.engine.ocr

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtLoggingLevel
import ai.onnxruntime.OrtSession
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import java.nio.file.Path
import kotlin.math.max
import kotlin.math.min

/** Opens ONNX Runtime sessions with the settings every model of the app uses. */
internal object OrtSessions {
    private const val MAX_THREADS = 4

    private val usualThreads: Int get() = max(1, min(MAX_THREADS, Runtime.getRuntime().availableProcessors()))

    fun open(model: Path, threads: Int = usualThreads): Outcome<OrtSession> =
        try {
            val options = OrtSession.SessionOptions()
            // The PP-OCR models carry unused initializers; ONNX Runtime warns about each one at load.
            options.setSessionLogLevel(OrtLoggingLevel.ORT_LOGGING_LEVEL_ERROR)
            options.setIntraOpNumThreads(threads)
            Outcome.Success(OrtEnvironment.getEnvironment().createSession(model.toString(), options))
        } catch (e: OrtException) {
            Outcome.Failure(ModelProblem.Unusable("${model.fileName}: ${e.detail}"), e)
        } catch (e: UnsatisfiedLinkError) {
            Outcome.Failure(ModelProblem.LibraryNotLoaded("ONNX Runtime", e.detail), e)
        }
}
