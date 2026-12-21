        package ai.androidassistant.core.domain
        data class AssistantMessage(val role: MessageRole, val content: String)
enum class MessageRole { USER, ASSISTANT, SYSTEM }

data class TaskRequest(val id: String, val instruction: String)
data class TaskResult(val taskId: String, val success: Boolean, val summary: String)
