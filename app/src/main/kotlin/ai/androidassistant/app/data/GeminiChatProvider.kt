package ai.androidassistant.app.data

import android.graphics.Bitmap
import android.util.Log
import ai.androidassistant.core.domain.AssistantMessage
import ai.androidassistant.core.domain.MessageRole
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiChat"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

/**
 * Built-in Gemini conversational & multimodal AI provider via Firebase AI Logic (no API key needed).
 * Uses gemini-4-hydrogen (LOW thinking) with automatic split-timeout failover to gemini-3.5-flash-lite (MINIMAL).
 */
class GeminiChatProvider {
    private val systemPrompt = content {
        text(
            "أنت مساعد ذكي أصيل داخل تطبيق Android AI. أجب بالعربية بوضوح ودقة وإيجاز (إلا إذا طلب المستخدم لغة أخرى). " +
                "عندما تتضمن الرسالة أقسامًا مثل [الملف الشخصي للمستخدم] أو [الوعي اللحظي بالتطبيق والجهاز] أو [الذاكرة طويلة المدى] " +
                "أو [محتوى وملفات مثبّتة] أو [الملاحظات والمهام الحالية] أو [أرشيف المحادثات السابقة]، استخدمها بذكاء واتساق لتقديم رد شخصي وواعٍ بالسياق دون تكرارها حرفيًا. " +
                "لا تدّعِ امتلاك وعي بشري حقيقي، ولا تدّعِ تنفيذ أي أداة أو الوصول لمعلومات غير مقدمة في السياق."
        )
    }

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryModel by lazy { buildModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackModel by lazy { buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        onModelSelected: (String) -> Unit,
        hasEmitted: () -> Boolean = { false },
        block: suspend (GenerativeModel) -> T
    ): T {
        val candidates = listOf(
            Triple(PRIMARY_MODEL, primaryModel, PRIMARY_TIMEOUT_MS),
            Triple(FALLBACK_MODEL, fallbackModel, FALLBACK_TIMEOUT_MS)
        )
        var lastError: Exception? = null
        for ((index, candidate) in candidates.withIndex()) {
            val (modelName, model, timeoutMs) = candidate
            onModelSelected(modelName)
            var attempt = 0
            while (attempt <= 1) {
                currentCoroutineContext().ensureActive()
                try {
                    return withTimeout(timeoutMs) { block(model) }
                } catch (e: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    lastError = e
                    Log.w(TAG, "$modelName timed out (attempt ${attempt + 1})", e)
                    break // Move directly to next candidate on full timeout
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!isTransientAiFailure(e) || hasEmitted()) throw e
                    lastError = e
                    if (attempt < 1) {
                        val backoffMs = RetryPolicy.retryDelayWithJitterMs(attempt, baseMs = 500L, maxMs = 2_000L)
                        Log.w(TAG, "$modelName transient error; retrying in ${backoffMs}ms", e)
                        delay(backoffMs)
                    } else if (index < candidates.lastIndex) {
                        val failoverMs = RetryPolicy.retryDelayWithJitterMs(0, baseMs = 400L, maxMs = 1_200L)
                        Log.w(TAG, "$modelName exhausted retry; failing over in ${failoverMs}ms", e)
                        delay(failoverMs)
                    }
                }
                attempt++
            }
            if (hasEmitted()) {
                throw lastError ?: IllegalStateException("انقطع البث من الخادم.")
            }
        }
        throw lastError ?: IllegalStateException("تعذر الاتصال بـ Gemini مؤقتًا.")
    }

    /**
     * Ensures history sent to Gemini startChat strictly alternates user/model turns,
     * starts with user, and never ends with user (since the new prompt is appended next).
     */
    private fun normalizeHistory(history: List<AssistantMessage>): List<Content> {
        val merged = mutableListOf<Pair<String, String>>()
        for (msg in history.takeLast(24)) {
            val role = when (msg.role) {
                MessageRole.USER -> "user"
                MessageRole.ASSISTANT -> "model"
                MessageRole.SYSTEM -> continue
            }
            val text = msg.content.trim().take(6_000)
            if (text.isEmpty()) continue
            val last = merged.lastOrNull()
            if (last != null && last.first == role) {
                merged[merged.lastIndex] = role to (last.second + "\n\n" + text).take(6_000)
            } else {
                merged.add(role to text)
            }
        }
        while (merged.isNotEmpty() && merged.first().first != "user") {
            merged.removeAt(0)
        }
        while (merged.isNotEmpty() && merged.last().first != "model") {
            merged.removeAt(merged.lastIndex)
        }
        return merged.map { (role, text) -> content(role) { text(text) } }
    }

    suspend fun generateReply(
        history: List<AssistantMessage>,
        prompt: String,
        image: Bitmap? = null,
        contextBlock: String? = null,
        onDelta: ((String) -> Unit)? = null
    ): AssistantReply {
        val role = selectRoleLabel(prompt)
        var usedModel = PRIMARY_MODEL

        val chatHistory: List<Content> = normalizeHistory(history)
        val composedPrompt = if (!contextBlock.isNullOrBlank()) {
            "$contextBlock\n\n[رسالة المستخدم الحالية]\n$prompt"
        } else {
            prompt
        }

        var emittedAny = false
        val text = runWithFallback(
            onModelSelected = { usedModel = it },
            hasEmitted = { emittedAny }
        ) { model ->
            val buffer = StringBuilder()
            if (image != null) {
                val inputContent = content {
                    image(image)
                    text(composedPrompt.ifBlank { "حلّل هذه الصورة ووضّح أبرز تفاصيلها بالعربية." })
                }
                model.generateContentStream(inputContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty() && buffer.length < RetryPolicy.MAX_STREAM_TEXT_CHARS) {
                        emittedAny = true
                        buffer.append(delta)
                        onDelta?.invoke(delta)
                    }
                }
            } else {
                val chat = model.startChat(history = chatHistory)
                chat.sendMessageStream(composedPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty() && buffer.length < RetryPolicy.MAX_STREAM_TEXT_CHARS) {
                        emittedAny = true
                        buffer.append(delta)
                        onDelta?.invoke(delta)
                    }
                }
            }
            buffer.toString().trim()
        }

        if (text.isBlank()) {
            throw IllegalStateException("لم يُرجع Gemini استجابة نصية.")
        }
        return AssistantReply(
            text = text,
            agentRole = "Gemini • $role",
            stages = listOf(usedModel)
        )
    }

    private fun selectRoleLabel(prompt: String): String {
        val value = prompt.lowercase()
        return when {
            listOf("ثغرة", "أمان", "حماية", "security", "permission").any(value::contains) -> AgentRole.SECURITY_AUDITOR.title
            listOf("اختبر", "اختبار", "test").any(value::contains) -> AgentRole.TEST_ENGINEER.title
            listOf("راجع الكود", "code review", "مراجعة الكود").any(value::contains) -> AgentRole.CODE_REVIEWER.title
            listOf("كود", "برمج", "تطبيق", "android", "kotlin", "خطأ").any(value::contains) -> AgentRole.DEVELOPER.title
            listOf("حلل", "قارن", "لماذا", "تحليل").any(value::contains) -> AgentRole.RESEARCH_ANALYST.title
            listOf("خطة", "خطط", "نظم", "خطوات").any(value::contains) -> AgentRole.PLANNER.title
            listOf("اكتب", "لخص", "ترجم", "مقال", "رسالة").any(value::contains) -> AgentRole.WRITER.title
            else -> AgentRole.GENERAL.title
        }
    }
}
