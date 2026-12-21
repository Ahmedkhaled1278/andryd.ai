package ai.androidassistant.app

import ai.androidassistant.app.data.RetryPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class RetryPolicyTest {

    @Test
    fun transientHttpCodes_matchExpectedStatuses() {
        assertTrue(RetryPolicy.isTransientHttpCode(429))
        assertTrue(RetryPolicy.isTransientHttpCode(502))
        assertTrue(RetryPolicy.isTransientHttpCode(503))
        assertTrue(RetryPolicy.isTransientHttpCode(504))

        assertFalse(RetryPolicy.isTransientHttpCode(400))
        assertFalse(RetryPolicy.isTransientHttpCode(401))
        assertFalse(RetryPolicy.isTransientHttpCode(403))
        assertFalse(RetryPolicy.isTransientHttpCode(404))
        assertFalse(RetryPolicy.isTransientHttpCode(500))
    }

    @Test
    fun retryDelayWithJitter_respectsBoundsAndBackoff() {
        val low = RetryPolicy.retryDelayWithJitterMs(attempt = 0, baseMs = 500L, maxMs = 4_000L, jitterFraction = 0.35, randomUnit = 0.0)
        val high = RetryPolicy.retryDelayWithJitterMs(attempt = 0, baseMs = 500L, maxMs = 4_000L, jitterFraction = 0.35, randomUnit = 1.0)
        assertEquals(325L, low)
        assertEquals(675L, high)

        val capped = RetryPolicy.retryDelayWithJitterMs(attempt = 10, baseMs = 500L, maxMs = 2_000L, jitterFraction = 0.5, randomUnit = 1.0)
        assertEquals(2_000L, capped)
    }

    @Test
    fun parseRetryAfterMs_parsesAndClampsNumericValues() {
        assertNull(RetryPolicy.parseRetryAfterMs(null))
        assertNull(RetryPolicy.parseRetryAfterMs("Wed, 21 Oct 2026 07:28:00 GMT"))
        assertNull(RetryPolicy.parseRetryAfterMs("-5"))
        assertEquals(150L, RetryPolicy.parseRetryAfterMs("0"))
        assertEquals(2_000L, RetryPolicy.parseRetryAfterMs("2"))
        assertEquals(4_000L, RetryPolicy.parseRetryAfterMs("120", maxMs = 4_000L))
    }

    @Test
    fun readBodyBounded_readsWithinLimit() {
        val body = """{"ok":true,"msg":"مرحبا"}""".toResponseBody("application/json; charset=utf-8".toMediaType())
        val text = RetryPolicy.readBodyBounded(body, maxBytes = 1024)
        assertTrue(text.contains("مرحبا"))
    }

    @Test(expected = IOException::class)
    fun readBodyBounded_rejectsOversizedPayload() {
        val huge = "A".repeat(2048).toResponseBody("text/plain".toMediaType())
        RetryPolicy.readBodyBounded(huge, maxBytes = 512)
    }

    @Test
    fun calculateInSampleSize_downsamplesLargePhotos() {
        assertEquals(1, RetryPolicy.calculateInSampleSize(1000, 800, maxEdge = 1280))
        assertEquals(1, RetryPolicy.calculateInSampleSize(2560, 1920, maxEdge = 1280))
        assertEquals(2, RetryPolicy.calculateInSampleSize(4000, 3000, maxEdge = 1280))
        assertEquals(4, RetryPolicy.calculateInSampleSize(8000, 6000, maxEdge = 1280))
    }

    @Test
    fun retryTransient_retriesOnceThenSucceeds() = runBlocking {
        var calls = 0
        val result = RetryPolicy.retryTransient(
            maxRetries = 1,
            baseDelayMs = 150L,
            maxDelayMs = 300L,
            shouldRetry = { it is IOException }
        ) {
            calls++
            if (calls == 1) throw IOException("temporary 503")
            "ok"
        }
        assertEquals("ok", result)
        assertEquals(2, calls)
    }

    @Test
    fun retryTransient_propagatesCancellationWithoutRetrying() = runBlocking {
        var calls = 0
        var cancelled = false
        try {
            RetryPolicy.retryTransient<Unit>(
                maxRetries = 3,
                baseDelayMs = 150L,
                shouldRetry = { true }
            ) {
                calls++
                throw CancellationException("cancelled")
            }
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
        assertEquals(1, calls)
    }
}
