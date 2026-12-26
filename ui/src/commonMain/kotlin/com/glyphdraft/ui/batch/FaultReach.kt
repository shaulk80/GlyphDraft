package com.glyphdraft.ui.batch

import com.glyphdraft.core.ApiKeyProblem
import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.Problem

/** Which files of a run a fault is about. */
internal enum class FaultReach {
    /** Only the file it came at. */
    ThisFile,

    /**
     * Cannot be told from one file. A service may refuse this one image, or everything: Claude answers a reached spend
     * limit with the same HTTP 400 as a picture that it cannot read.
     */
    Unclear,

    /** Every file that follows would fail in the same way. */
    EveryFile,
}

/** Problems of the device (a model, a file) count for their file: going on costs nothing, and "Try again" repeats them. */
internal val Problem.reach: FaultReach
    get() =
        when (this) {
            is ApiKeyProblem, is Problem.UnknownService -> FaultReach.EveryFile
            is OnlineProblem -> reachOnline(this)
            else -> FaultReach.ThisFile
        }

private fun reachOnline(problem: OnlineProblem): FaultReach =
    when (problem) {
        is OnlineProblem.NoAnswer,
        is OnlineProblem.KeyRefused,
        is OnlineProblem.Billing,
        is OnlineProblem.NoCredit,
        is OnlineProblem.TooManyRequests,
        is OnlineProblem.DailyLimit,
        -> FaultReach.EveryFile

        is OnlineProblem.RequestFailed,
        is OnlineProblem.Busy,
        is OnlineProblem.Rejected,
        -> FaultReach.Unclear

        is OnlineProblem.AnswerUnreadable,
        is OnlineProblem.ImageNotRead,
        is OnlineProblem.TextNotTranslated,
        is OnlineProblem.PieceRefused,
        is OnlineProblem.PieceNotFinished,
        is OnlineProblem.LinesNotKept,
        is OnlineProblem.NoCorrection,
        -> FaultReach.ThisFile

        is OnlineProblem.InPart -> problem.problem.reach
        is OnlineProblem.StoppedAfter -> problem.problem.reach
    }
