package org.tcftrainer.app.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoroutineResultsTest {
    @Test
    fun returnsSuccessfulSuspendResult() = runBlocking {
        val result = runCatchingCancellable { "local result" }
        assertTrue(result.isSuccess)
        assertEquals("local result", result.getOrNull())
    }

    @Test
    fun convertsOrdinaryFailureToResult() = runBlocking {
        val result = runCatchingCancellable<String> { error("inference failed") }
        assertTrue(result.isFailure)
        assertEquals("inference failed", result.exceptionOrNull()?.message)
    }

    @Test
    fun propagatesCoroutineCancellation() = runBlocking {
        val cancellation = CancellationException("screen disposed")
        val actual = try {
            runCatchingCancellable<Unit> { throw cancellation }
            null
        } catch (error: CancellationException) {
            error
        }
        assertTrue(actual === cancellation)
    }
}
