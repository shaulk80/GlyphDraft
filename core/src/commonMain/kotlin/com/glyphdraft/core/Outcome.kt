package com.glyphdraft.core

/**
 * Result of an operation that can fail in an expected way (bad input, missing file, I/O error).
 * Used instead of exceptions: callers get a value, or a [Problem] that the UI words and the log names.
 */
sealed interface Outcome<out T> {
    data class Success<out T>(val value: T) : Outcome<T>

    data class Failure(val problem: Problem, val cause: Throwable? = null) : Outcome<Nothing> {
        /** For a failure that has no words in the UI: see [Problem.Other]. */
        constructor(message: String, cause: Throwable? = null) : this(Problem.Other(message), cause)

        /** What the log says; the user is shown the UI's words for the [problem]. */
        val message: String get() = problem.toString()
    }
}

fun <T, R> Outcome<T>.map(transform: (T) -> R): Outcome<R> =
    when (this) {
        is Outcome.Success -> Outcome.Success(transform(value))
        is Outcome.Failure -> this
    }

fun <T> Outcome<T>.valueOrNull(): T? =
    when (this) {
        is Outcome.Success -> value
        is Outcome.Failure -> null
    }

/** Runs [next] on the value of a success; a failure passes through unchanged. */
fun <T, R> Outcome<T>.flatMap(next: (T) -> Outcome<R>): Outcome<R> =
    when (this) {
        is Outcome.Success -> next(value)
        is Outcome.Failure -> this
    }
