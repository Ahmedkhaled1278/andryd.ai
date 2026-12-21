package ai.androidassistant.core.ai

data class ModelToolDefinition(
    val name: String,
    val description: String,
    /** JSON Schema object encoded as JSON. */
    val parametersJson: String
)

data class ModelToolCall(
    val id: String,
    val name: String,
    /** Raw JSON arguments returned by the model. */
    val argumentsJson: String
)

data class ModelMessage(
    val role: String,
    val content: String,
    val toolCallId: String? = null,
    val toolName: String? = null,
    val toolCalls: List<ModelToolCall> = emptyList()
)

data class ModelRequest(
    val prompt: String,
    val systemPrompt: String = "You are a helpful, accurate assistant.",
    val history: List<ModelMessage> = emptyList(),
    val requiresNetwork: Boolean = false,
    val tools: List<ModelToolDefinition> = emptyList()
)

data class ModelResponse(
    val text: String,
    val provider: String,
    val toolCalls: List<ModelToolCall> = emptyList()
)

interface ModelProvider {
    val id: String
    suspend fun generate(request: ModelRequest): ModelResponse

    /**
     * Streams text deltas through [onDelta] and returns the complete response.
     * Providers without streaming support fall back to a single delta.
     */
    suspend fun generateStream(request: ModelRequest, onDelta: (String) -> Unit): ModelResponse =
        generate(request).also { if (it.text.isNotEmpty()) onDelta(it.text) }
}

class ModelRouter(
    private val local: ModelProvider,
    private val cloud: ModelProvider?
) {
    fun select(networkAvailable: Boolean, cloudAllowed: Boolean): ModelProvider {
        return if (networkAvailable && cloudAllowed && cloud != null) cloud else local
    }
}
