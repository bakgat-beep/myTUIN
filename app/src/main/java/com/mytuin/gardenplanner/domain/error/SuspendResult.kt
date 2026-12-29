package com.mytuin.gardenplanner.domain.error

import kotlinx.coroutines.CancellationException

/**
 * Runs a suspending [block] and wraps failures in [Result], while always rethrowing
 * [CancellationException] so structured coroutine cancellation is preserved.
 */
@Suppress("TooGenericExceptionCaught")
suspend inline fun <T> runSuspendCatching(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
