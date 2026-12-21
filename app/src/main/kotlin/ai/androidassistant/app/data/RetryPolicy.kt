package ai.androidassistant.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import okhttp3.ResponseBody
import java.io.IOException
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * Shared resilience primitives for high-concurrency usage:
 * - Bounded exponential backoff with jitter to prevent thundering-herd retries.
 * - Bounded HTTP response reading to prevent OutOfMemoryError on oversized payloads.
 * - Safe image downsampling sample-size math.
 */
object RetryPolicy {
    const val MAX_JSON_RESPONSE_BYTES: Int = 2 * 1024 * 1024 // 2 MB
    const val MAX_SEARCH_RESPONSE_BYTES: Int = 512 * 1024    // 512 KB
    const val MAX_STREAM_TEXT_CHARS: Int = 200_000
    const val MAX_TOOL_ARGS_CHARS: Int = 64_000

    private const val MIN_DELAY_MS = 150L

    fun isTransientHttpCode(code: Int): Boolean =
        code == 429 || code == 502 || code == 503 || code == 504

    /**
     * Computes an exponential backoff delay with random jitter in [base * 2^attempt * (1 - j), base * 2^attempt * (1 + j)],
     * clamped to [MIN_DELAY_MS, maxMs].
     */
    fun retryDelayWithJitterMs(
        attempt: Int,
        baseMs: Long = 500L,
        maxMs: Long = 4_000L,
        jitterFraction: Double = 0.35,
        randomUnit: Double = Random.nextDouble()
    ): Long {
        val safeBase = baseMs.coerceAtLeast(MIN_DELAY_MS)
        val safeMax = maxMs.coerceAtLeast(safeBase)
        val exp = attempt.coerceIn(0, 6)
        val raw = (safeBase.toDouble() * (1L shl exp)).coerceAtMost(safeMax.toDouble())
        val j = jitterFraction.coerceIn(0.0, 0.75)
        val unit = randomUnit.coerceIn(0.0, 1.0)
        val factor = (1.0 - j) + (2.0 * j * unit)
        return (raw * factor).roundToLong().coerceIn(MIN_DELAY_MS, safeMax)
    }

    /**
     * Parses a numeric Retry-After HTTP header (seconds) and clamps it for interactive UX.
     * Returns null when absent or non-numeric (e.g., HTTP-date).
     */
    fun parseRetryAfterMs(headerValue: String?, maxMs: Long = 4_000L): Long? {
        val seconds = headerValue?.trim()?.toLongOrNull() ?: return null
        if (seconds < 0L) return null
        val millis = if (seconds > Long.MAX_VALUE / 1000L) maxMs else seconds * 1000L
        return millis.coerceIn(MIN_DELAY_MS, maxMs)
    }

    /**
     * Reads at most [maxBytes] UTF-8 bytes from [body] without buffering an unbounded payload in RAM.
     * Throws [IOException] if the server sends more than [maxBytes].
     */
    fun readBodyBounded(body: ResponseBody?, maxBytes: Int): String {
        if (body == null) return ""
        require(maxBytes > 0) { "maxBytes must be positive" }
        val declaredLength = body.contentLength()
        if (declaredLength > maxBytes) {
            throw IOException("حجم استجابة الخادم تجاوز الحد الآمن (${maxBytes / 1024} KB).")
        }
        val source = body.source()
        // Request one extra byte to detect overflow without loading the full stream.
        if (source.request(maxBytes.toLong() + 1L)) {
            throw IOException("حجم استجابة الخادم تجاوز الحد الآمن (${maxBytes / 1024} KB).")
        }
        val bytes = source.buffer.readByteArray(min(source.buffer.size, maxBytes.toLong()))
        val charset = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
        return String(bytes, charset)
    }

    /**
     * Computes a power-of-2 BitmapFactory inSampleSize so decoded images stay close to [maxEdge]
     * without allocating full multi-megapixel bitmaps in memory.
     */
    fun calculateInSampleSize(rawWidth: Int, rawHeight: Int, maxEdge: Int): Int {
        if (rawWidth <= 0 || rawHeight <= 0 || maxEdge <= 0) return 1
        var sampleSize = 1
        val largest = maxOf(rawWidth, rawHeight)
        while ((largest / sampleSize) > maxEdge * 2) {
            sampleSize *= 2
        }
        return sampleSize
    }

    /**
     * Executes [block] with bounded jittered retries when [shouldRetry] returns true.
     * Always propagates coroutine cancellation.
     */
    suspend fun <T> retryTransient(
        maxRetries: Int = 1,
        baseDelayMs: Long = 500L,
        maxDelayMs: Long = 4_000L,
        shouldRetry: (Exception) -> Boolean,
        onRetry: ((attempt: Int, delayMs: Long, error: Exception) -> Unit)? = null,
        block: suspend (attempt: Int) -> T
    ): T {
        var attempt = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            try {
                return block(attempt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                if (attempt >= maxRetries || !shouldRetry(e)) {
                    throw e
                }
                val delayMs = retryDelayWithJitterMs(attempt, baseMs = baseDelayMs, maxMs = maxDelayMs)
                onRetry?.invoke(attempt + 1, delayMs, e)
                delay(delayMs)
                attempt++
            }
        }
    }
}
