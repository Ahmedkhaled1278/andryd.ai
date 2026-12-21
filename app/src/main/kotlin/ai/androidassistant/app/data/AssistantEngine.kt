package ai.androidassistant.app.data

import android.graphics.Bitmap
import android.util.Log
import ai.androidassistant.core.ai.ModelProvider
import ai.androidassistant.core.ai.ModelRequest
import ai.androidassistant.core.ai.ModelResponse
import ai.androidassistant.core.domain.AssistantMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext

private const val TAG = "AssistantEngine"

data class AssistantReply(
    val text: String,
    val agentRole: String,
    val stages: List<String> = emptyList()
)

/**
 * Pure cloud AI engine powered by built-in Gemini (Firebase AI Logic) with optional
 * user-configured OpenAI-compatible provider and direct safe phone commands.
 */
class AssistantEngine(
    private val settingsStore: SecureSettingsStore,
    private val networkStatus: NetworkStatus,
    private val deviceTools: DeviceToolRuntime,
    private val webSearchClient: WebSearchClient? = null,
    private val geminiChat: GeminiChatProvider = GeminiChatProvider(),
    private val phoneCommandHandler: ((String) -> AssistantReply?)? = null,
    var contextProvider: ((String) -> String)? = null
) {
    suspend fun reply(
        history: List<AssistantMessage>,
        prompt: String,
        approvalGate: ApprovalGate = DenyAllGate,
        image: Bitmap? = null,
        onDelta: ((String) -> Unit)? = null
    ): AssistantReply = withContext(Dispatchers.IO) {
        replyInternal(history, prompt, approvalGate, image, onDelta)
    }

    private suspend fun replyInternal(
        history: List<AssistantMessage>,
        prompt: String,
        approvalGate: ApprovalGate,
        image: Bitmap?,
        onDelta: ((String) -> Unit)?
    ): AssistantReply {
        val settings = settingsStore.load()

        // 1. Direct phone commands typed in Chat (flashlight, volume, timer, settings, system apps, maps)
        if (image == null && settings.autoExecuteSafeTools && phoneCommandHandler != null) {
            phoneCommandHandler.invoke(prompt)?.let { return it }
        }

        val online = networkStatus.isInternetAvailable()
        val priorHistory = if (history.lastOrNull()?.content == prompt) history.dropLast(1) else history

        // 2. Multimodal image queries always route through built-in Gemini AI Logic
        if (image != null) {
            if (!settings.builtInGeminiEnabled) {
                throw IllegalStateException("فعّل «Gemini المدمج» من الإعدادات لتحليل الصور.")
            }
            if (!online) {
                throw IllegalStateException("تحليل الصور يتطلب اتصالًا بالإنترنت.")
            }
            val contextBlock = contextProvider?.invoke(prompt)?.takeIf { it.isNotBlank() }
            return try {
                geminiChat.generateReply(priorHistory, prompt, image, contextBlock, onDelta)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini image analysis timed out", e)
                throw IllegalStateException("انتهت مهلة تحليل الصورة. يرجى المحاولة مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            }
        }

        // 3. Optional user-configured OpenAI-compatible provider (takes precedence when enabled + key present)
        val cloud: ModelProvider? = if (settings.enabled && settings.apiKey.isNotBlank() && online) {
            OpenAiCompatibleProvider(settings)
        } else null
        if (cloud != null) {
            return try {
                val executors = buildList<ModelToolExecutor> {
                    add(deviceTools)
                    if (webSearchClient != null) add(WebSearchToolExecutor(webSearchClient))
                }
                val result = AgentOrchestrator(
                    provider = cloud,
                    tools = CompositeToolExecutor(executors),
                    approvalGate = approvalGate,
                    autoExecuteSafeProvider = { runCatching { settingsStore.load().autoExecuteSafeTools }.getOrDefault(true) }
                ).run(priorHistory, prompt, onDelta)
                val roleLabel = if (result.stages.size > 1) {
                    result.stages.joinToString(" ← ")
                } else {
                    result.activeAgent.title
                }
                AssistantReply(text = result.answer, agentRole = roleLabel, stages = result.stages)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "Custom OpenAI provider failed", error)
                throw IllegalStateException(
                    "تعذر إكمال طلب المزود السحابي: ${error.message?.take(180) ?: "خطأ اتصال"}"
                )
            }
        }

        // 4. Built-in Gemini via Firebase AI Logic (no API key required)
        if (settings.builtInGeminiEnabled && online) {
            val contextBlock = contextProvider?.invoke(prompt)?.takeIf { it.isNotBlank() }
            return try {
                geminiChat.generateReply(priorHistory, prompt, image = null, contextBlock = contextBlock, onDelta = onDelta)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini chat timed out", e)
                throw IllegalStateException("انتهت مهلة الاتصال بـ Gemini. يرجى المحاولة مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            }
        }

        if (!online) {
            throw IllegalStateException("لا يوجد اتصال بالإنترنت. يرجى الاتصال لتشغيل الذكاء الاصطناعي السحابي.")
        }
        throw IllegalStateException("فعّل «Gemini المدمج» أو أضف مزودًا سحابيًا من الإعدادات.")
    }
}
