package org.tcftrainer.app.util

import kotlinx.coroutines.CancellationException

/**
 * Like [runCatching], but preserves structured-concurrency cancellation for suspend operations.
 * UI scopes and effects must not turn cancellation into an ordinary error result.
 */
suspend inline fun <T> runCatchingCancellable(crossinline block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    } catch (error: LinkageError) {
        // A missing/incompatible native library should be rendered as a usable setup error.
        Result.failure(error)
    }
