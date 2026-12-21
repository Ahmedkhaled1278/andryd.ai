package ai.androidassistant.app.data

import ai.androidassistant.core.ai.ModelProvider
import ai.androidassistant.core.ai.ModelRequest
import ai.androidassistant.core.ai.ModelResponse
import ai.androidassistant.core.ai.ModelToolCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * OpenAI Chat Completions-compatible adapter (cancellable blocking & SSE streaming).
 * Credentials are supplied by the user and are never bundled in the APK.
 */
class OpenAiCompatibleProvider(
    private val settings: CloudSettings,
    private val client: OkHttpClient = defaultClient()
) : ModelProvider {
    override val id: String = "cloud:${settings.model}"

    private suspend fun Call.awaitResponse(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                if (cont.isActive) {
                    cont.resume(response)
                } else {
                    response.close()
                }
            }
        })
    }

    private suspend fun executeWithTransientRetry(request: Request): Pair<Int, String> {
        var attempt = 0
        while (true) {
            client.newCall(request).awaitResponse().use { response ->
                val code = response.code
                val bodyText = if (response.isSuccessful) {
                    RetryPolicy.readBodyBounded(response.body, RetryPolicy.MAX_JSON_RESPONSE_BYTES)
                } else {
                    ""
                }
                if (response.isSuccessful) return code to bodyText
                if (attempt < 1 && RetryPolicy.isTransientHttpCode(code)) {
                    val waitMs = RetryPolicy.parseRetryAfterMs(response.header("Retry-After"))
                        ?: RetryPolicy.retryDelayWithJitterMs(attempt, baseMs = 600L, maxMs = 2_500L)
                    attempt++
                    delay(waitMs)
                } else {
                    if (code == 429) {
                        throw IOException("تم تجاوز حد الطلبات مؤقتًا لدى المزود (HTTP 429). حاول بعد قليل.")
                    }
                    throw IOException("فشل الاتصال بالمزود (HTTP $code).")
                }
            }
        }
    }

    suspend fun testConnection(): String = withContext(Dispatchers.IO) {
        validateSettings(ignoreEnabledFlag = true)
        val url = settings.baseUrl.trimEnd('/') + "/models"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${settings.apiKey}")
            .header("Accept", "application/json")
            .get()
            .build()
        val (code, body) = executeWithTransientRetry(req)
        val count = runCatching { JSONObject(body).optJSONArray("data")?.length() ?: 0 }
            .getOrDefault(0)
        if (count > 0) "متصل بنجاح — تم العثور على $count نموذج متاح."
        else "متصل بنجاح — استجاب الخادم (HTTP $code)."
    }

    override suspend fun generate(request: ModelRequest): ModelResponse = withContext(Dispatchers.IO) {
        val (_, responseText) = executeWithTransientRetry(buildHttpRequest(request, stream = false))
        val message = JSONObject(responseText)
            .getJSONArray("choices").getJSONObject(0).getJSONObject("message")
        val content = if (message.isNull("content")) "" else message.optString("content").orEmpty()
        val calls = mutableListOf<ModelToolCall>()
        val rawCalls = message.optJSONArray("tool_calls")
        if (rawCalls != null) {
            for (index in 0 until rawCalls.length()) {
                val call = rawCalls.getJSONObject(index)
                val function = call.getJSONObject("function")
                calls += ModelToolCall(
                    id = call.optString("id"),
                    name = function.optString("name"),
                    argumentsJson = function.optString("arguments", "{}")
                )
            }
        }
        if (content.isBlank() && calls.isEmpty()) throw IOException("Cloud provider returned an empty response.")
        ModelResponse(content, id, calls)
    }

    override suspend fun generateStream(request: ModelRequest, onDelta: (String) -> Unit): ModelResponse =
        withContext(Dispatchers.IO) {
            val httpCall = client.newCall(buildHttpRequest(request, stream = true))
            httpCall.awaitResponse().use { response ->
                if (!response.isSuccessful) {
                    if (response.code == 429) {
                        throw IOException("تم تجاوز حد الطلبات مؤقتًا لدى المزود (HTTP 429). حاول بعد قليل.")
                    }
                    throw IOException("Cloud request failed (HTTP ${response.code}).")
                }
                val source = response.body?.source() ?: throw IOException("Empty response body.")
                val text = StringBuilder()
                val calls = sortedMapOf<Int, PartialCall>()
                while (!source.exhausted() && !httpCall.isCanceled()) {
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data.isEmpty()) continue
                    if (data == "[DONE]") break
                    val choice = runCatching {
                        JSONObject(data).optJSONArray("choices")?.optJSONObject(0)
                    }.getOrNull() ?: continue
                    val delta = choice.optJSONObject("delta") ?: continue
                    if (!delta.isNull("content")) {
                        val piece = delta.optString("content")
                        if (piece.isNotEmpty() && text.length < RetryPolicy.MAX_STREAM_TEXT_CHARS) {
                            text.append(piece)
                            onDelta(piece)
                        }
                    }
                    val toolDeltas = delta.optJSONArray("tool_calls")
                    if (toolDeltas != null) {
                        for (i in 0 until toolDeltas.length()) {
                            val item = toolDeltas.getJSONObject(i)
                            val partial = calls.getOrPut(item.optInt("index", i)) { PartialCall() }
                            if (item.has("id") && !item.isNull("id")) partial.id = item.optString("id")
                            val fn = item.optJSONObject("function")
                            if (fn != null) {
                                if (fn.has("name") && !fn.isNull("name")) partial.name += fn.optString("name")
                                if (fn.has("arguments") && !fn.isNull("arguments") &&
                                    partial.args.length < RetryPolicy.MAX_TOOL_ARGS_CHARS
                                ) {
                                    partial.args.append(fn.optString("arguments"))
                                }
                            }
                        }
                    }
                }
                val toolCalls = calls.values.filter { it.name.isNotBlank() }.map {
                    ModelToolCall(it.id, it.name, it.args.toString().ifBlank { "{}" })
                }
                if (text.isBlank() && toolCalls.isEmpty()) throw IOException("Cloud provider returned an empty response.")
                ModelResponse(text.toString(), id, toolCalls)
            }
        }

    private class PartialCall(var id: String = "", var name: String = "", val args: StringBuilder = StringBuilder())

    private fun validateSettings(ignoreEnabledFlag: Boolean = false) {
        if (!ignoreEnabledFlag) {
            require(settings.enabled) { "Cloud provider is disabled." }
        }
        require(settings.apiKey.isNotBlank()) { "مفتاح API غير مُدخل." }
        require(settings.baseUrl.startsWith("https://", ignoreCase = true)) { "يجب استخدام رابط HTTPS فقط." }
        require(settings.model.isNotBlank()) { "اسم النموذج مفقود." }
    }

    private fun buildHttpRequest(request: ModelRequest, stream: Boolean): Request {
        validateSettings()

        val messages = JSONArray().put(JSONObject().put("role", "system").put("content", request.systemPrompt))
        request.history.takeLast(24).forEach { message ->
            val item = JSONObject().put("role", message.role)
            if (message.toolCallId != null) {
                item.put("tool_call_id", message.toolCallId)
                item.put("name", message.toolName ?: "unknown_tool")
                item.put("content", message.content)
            } else if (message.role == "assistant" && message.toolCalls.isNotEmpty()) {
                item.put("content", message.content.ifBlank { JSONObject.NULL })
                val calls = JSONArray()
                message.toolCalls.forEach { call ->
                    calls.put(
                        JSONObject()
                            .put("id", call.id)
                            .put("type", "function")
                            .put(
                                "function",
                                JSONObject().put("name", call.name).put("arguments", call.argumentsJson)
                            )
                    )
                }
                item.put("tool_calls", calls)
            } else {
                item.put("content", message.content.take(8_000))
            }
            messages.put(item)
        }
        messages.put(JSONObject().put("role", "user").put("content", request.prompt))

        val payload = JSONObject().put("model", settings.model).put("messages", messages).put("temperature", 0.4)
        if (stream) payload.put("stream", true)

        if (request.tools.isNotEmpty()) {
            val tools = JSONArray()
            request.tools.forEach { definition ->
                val parameters = try {
                    JSONObject(definition.parametersJson)
                } catch (error: JSONException) {
                    throw IllegalArgumentException("Invalid schema for tool ${definition.name}.")
                }
                tools.put(
                    JSONObject().put("type", "function").put(
                        "function",
                        JSONObject()
                            .put("name", definition.name)
                            .put("description", definition.description)
                            .put("parameters", parameters)
                    )
                )
            }
            payload.put("tools", tools)
            payload.put("tool_choice", "auto")
        }

        return Request.Builder()
            .url(settings.baseUrl.trimEnd('/') + "/chat/completions")
            .header("Authorization", "Bearer ${settings.apiKey}")
            .header("Content-Type", "application/json")
            .apply { if (stream) header("Accept", "text/event-stream") }
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
    }

    companion object {
        private val sharedClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .dispatcher(
                    Dispatcher().apply {
                        maxRequests = 64
                        maxRequestsPerHost = 16
                    }
                )
                .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(90, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .callTimeout(180, TimeUnit.SECONDS)
                .build()
        }

        fun defaultClient(): OkHttpClient = sharedClient
    }
}
