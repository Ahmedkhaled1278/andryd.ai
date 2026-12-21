        package ai.androidassistant.core.execution
        data class ToolCall(val toolId: String, val arguments: Map<String, String>)
data class ToolResult(val success: Boolean, val message: String)

interface AssistantTool {
    val id: String
    suspend fun execute(call: ToolCall): ToolResult
}

interface ToolRegistry {
    fun find(id: String): AssistantTool?
}
