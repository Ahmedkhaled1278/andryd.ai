package ai.androidassistant.app.data.memory

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import ai.androidassistant.app.data.ChatMessageItem
import ai.androidassistant.app.data.RetryPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "MemoryExtractor"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 20_000L
private const val FALLBACK_TIMEOUT_MS = 25_000L

private val TRANSIENT_HTTP = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_WORDS = listOf("unavailable", "overloaded", "high demand", "quota", "rate limit", "resource_exhausted", "deadline exceeded")

/**
 * Extracts structured long-term memory facts and session summaries in the background via Firebase AI Logic.
 */
class MemoryExtractor {

    private val extractSchema = Schema.obj(
        properties = mapOf(
            "memories" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "text" to Schema.string(description = "Concise Arabic fact or preference written in third person"),
                        "category" to Schema.enumeration(
                            values = listOf("personal", "preference", "goal", "project", "rule"),
                            description = "Category of the durable memory"
                        ),
                        "importance" to Schema.integer(description = "Importance from 1 to 5"),
                        "keywords" to Schema.array(items = Schema.string(), description = "Up to 6 short search keywords")
                    )
                ),
                description = "Up to 3 genuinely durable facts worth remembering long-term; empty if nothing durable"
            )
        )
    )

    private val sessionSummarySchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short Arabic title (3 to 7 words)"),
            "summary" to Schema.string(description = "Concise Arabic summary in 1 to 2 sentences"),
            "keywords" to Schema.array(items = Schema.string(), description = "Up to 8 search keywords")
        )
    )

    private val extractSystem = content {
        text(
            "أنت محلل ذاكرة طويلة المدى لتطبيق Android AI. مهمتك استخلاص الحقائق الدائمة فقط عن المستخدم " +
                "(مثل اسمه، عمله، تفضيلات الرد، أهدافه، مشاريعه الحالية، أو القواعد التي يطلب الالتزام بها). " +
                "تجاهل التحيات والأسئلة العامة المؤقتة وأي بيانات حساسة ككلمات المرور أو أرقام البطاقات. " +
                "إن لم توجد معلومة دائمة جديدة، أرجع قائمة memories فارغة."
        )
    }

    private val summarySystem = content {
        text("لخّص المحادثة بالعربية بإيجاز ودقة مع عنوان مناسب وكلمات مفتاحية تساعد على البحث لاحقًا.")
    }

    private fun extractConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = extractSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun summaryConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = sessionSummarySchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryExtractModel by lazy {
        Firebase.ai.generativeModel(PRIMARY_MODEL, generationConfig = extractConfig(ThinkingLevel.LOW), systemInstruction = extractSystem)
    }
    private val fallbackExtractModel by lazy {
        Firebase.ai.generativeModel(FALLBACK_MODEL, generationConfig = extractConfig(ThinkingLevel.MINIMAL), systemInstruction = extractSystem)
    }
    private val primarySummaryModel by lazy {
        Firebase.ai.generativeModel(PRIMARY_MODEL, generationConfig = summaryConfig(ThinkingLevel.LOW), systemInstruction = summarySystem)
    }
    private val fallbackSummaryModel by lazy {
        Firebase.ai.generativeModel(FALLBACK_MODEL, generationConfig = summaryConfig(ThinkingLevel.MINIMAL), systemInstruction = summarySystem)
    }

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP.containsMatchIn(msg) || TRANSIENT_WORDS.any { it in msg }
        }
        return false
    }

    private fun isQuotaExhausted(e: Exception): Boolean {
        if (e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            return "429" in msg || "quota" in msg || "resource_exhausted" in msg || "resource exhausted" in msg
        }
        return false
    }

    private suspend fun <T> withFailover(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        skipFallbackOnQuota: Boolean = false,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary extractor timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            if (skipFallbackOnQuota && isQuotaExhausted(e)) throw e
            Log.w(TAG, "Primary extractor hit transient error; falling back", e)
        }
        delay(RetryPolicy.retryDelayWithJitterMs(0, baseMs = 600L, maxMs = 1_800L))
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun extractMemories(
        userMessage: String,
        assistantReply: String,
        existingMemories: List<MemoryFactDoc>
    ): List<ExtractedMemoryCandidate> {
        val cleanUser = userMessage.trim()
        if (cleanUser.length < 14) return emptyList()
        if (isTrivialGreeting(cleanUser)) return emptyList()

        val existingBlock = existingMemories.take(25).joinToString("\n") { "- ${it.text}" }
        val prompt = buildString {
            appendLine("الذكريات المحفوظة حاليًا (لا تكررها):")
            appendLine(existingBlock.ifBlank { "(لا توجد ذكريات بعد)" })
            appendLine()
            appendLine("رسالة المستخدم الجديدة:")
            appendLine(cleanUser.take(1500))
            appendLine()
            appendLine("رد المساعد:")
            appendLine(assistantReply.take(800))
        }

        return try {
            val json = withFailover(primaryExtractModel, fallbackExtractModel, skipFallbackOnQuota = true) { model ->
                val buf = StringBuilder()
                model.generateContentStream(prompt).collect { chunk -> buf.append(chunk.text.orEmpty()) }
                buf.toString()
            }
            if (json.isBlank()) return emptyList()
            val arr = JSONObject(json).optJSONArray("memories") ?: return emptyList()
            buildList {
                for (i in 0 until minOf(arr.length(), 3)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val text = obj.optString("text").trim().take(500)
                    if (text.length < 6) continue
                    if (existingMemories.any { ArabicSearchUtils.isNearDuplicate(it.text, text) }) continue
                    val cat = MemoryCategory.fromKey(obj.optString("category"))
                    val importance = obj.optInt("importance", 3).coerceIn(1, 5)
                    val kwArr = obj.optJSONArray("keywords")
                    val kws = buildList {
                        if (kwArr != null) {
                            for (j in 0 until minOf(kwArr.length(), 8)) {
                                kwArr.optString(j).trim().takeIf { it.isNotEmpty() }?.let(::add)
                            }
                        }
                    }
                    add(ExtractedMemoryCandidate(text, cat, importance, kws.ifEmpty { ArabicSearchUtils.extractKeywords(text, 6) }))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Memory extraction skipped due to error: ${e.message}")
            emptyList()
        }
    }

    suspend fun summarizeSession(messages: List<ChatMessageItem>): Triple<String, String, List<String>> {
        val fallbackTitle = messages.firstOrNull { it.content.isNotBlank() }?.content?.take(46) ?: "محادثة مؤرشفة"
        val fallbackSummary = messages.lastOrNull { it.content.isNotBlank() }?.content?.take(180).orEmpty()
        val fallbackKeywords = ArabicSearchUtils.extractKeywords(messages.take(6).joinToString(" ") { it.content }, 8)
        if (messages.size < 2) return Triple(fallbackTitle, fallbackSummary, fallbackKeywords)

        val transcript = messages.take(16).joinToString("\n") { msg ->
            "${if (msg.role.name == "USER") "المستخدم" else "المساعد"}: ${msg.content.take(350)}"
        }

        return try {
            val json = withFailover(primarySummaryModel, fallbackSummaryModel) { model ->
                val buf = StringBuilder()
                model.generateContentStream(transcript).collect { chunk -> buf.append(chunk.text.orEmpty()) }
                buf.toString()
            }
            val obj = JSONObject(json)
            val title = obj.optString("title").trim().ifBlank { fallbackTitle }.take(120)
            val summary = obj.optString("summary").trim().ifBlank { fallbackSummary }.take(600)
            val kwArr = obj.optJSONArray("keywords")
            val kws = buildList {
                if (kwArr != null) {
                    for (i in 0 until minOf(kwArr.length(), 10)) {
                        kwArr.optString(i).trim().takeIf { it.isNotEmpty() }?.let(::add)
                    }
                }
            }.ifEmpty { fallbackKeywords }
            Triple(title, summary, kws)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Session summary fallback used: ${e.message}")
            Triple(fallbackTitle, fallbackSummary, fallbackKeywords)
        }
    }

    private fun isTrivialGreeting(text: String): Boolean {
        val norm = ArabicSearchUtils.normalize(text)
        return norm in setOf(
            "مرحبا", "اهلا", "السلام عليكم", "صباح الخير", "مساء الخير", "شكرا",
            "تمام", "حسنا", "اوكي", "ok", "hello", "hi", "thanks", "thank you", "ازيك", "عامل ايه"
        )
    }
}
