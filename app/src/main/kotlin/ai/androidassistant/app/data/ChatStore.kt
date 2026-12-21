package ai.androidassistant.app.data

import android.content.Context
import ai.androidassistant.core.domain.AssistantMessage
import ai.androidassistant.core.domain.MessageRole
import org.json.JSONArray

data class ChatMessageItem(
    val role: MessageRole,
    val content: String,
    val agentRole: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): AssistantMessage = AssistantMessage(role, content)
}

/** Durable chat history in Room. Legacy SharedPreferences history is imported once, then removed. */
class ChatStore(context: Context) {
    private val dao = AppDatabase.get(context).messages()
    private val legacy = context.getSharedPreferences("android_ai_chat", Context.MODE_PRIVATE)

    suspend fun load(): List<ChatMessageItem> {
        migrateLegacyIfNeeded()
        return dao.all().map {
            ChatMessageItem(
                role = runCatching { MessageRole.valueOf(it.role) }.getOrDefault(MessageRole.ASSISTANT),
                content = it.content,
                agentRole = it.agentRole,
                createdAt = it.createdAt
            )
        }
    }

    suspend fun save(messages: List<ChatMessageItem>) {
        val baseTime = System.currentTimeMillis()
        dao.replaceAll(
            messages.takeLast(MAX_MESSAGES).mapIndexed { i, m ->
                MessageEntity(
                    role = m.role.name,
                    content = m.content,
                    createdAt = if (m.createdAt > 0L) m.createdAt else baseTime + i,
                    agentRole = m.agentRole
                )
            }
        )
    }

    suspend fun clear() {
        dao.clear()
        legacy.edit().remove(LEGACY_KEY).commit()
    }

    private suspend fun migrateLegacyIfNeeded() {
        val raw = legacy.getString(LEGACY_KEY, null) ?: return
        if (dao.all().isEmpty()) {
            val array = runCatching { JSONArray(raw) }.getOrNull()
            if (array != null) {
                val now = System.currentTimeMillis()
                val items = buildList {
                    for (i in 0 until array.length()) {
                        val o = array.optJSONObject(i) ?: continue
                        add(
                            MessageEntity(
                                role = o.optString("role", "ASSISTANT"),
                                content = o.optString("content"),
                                createdAt = now + i
                            )
                        )
                    }
                }
                dao.insertAll(items)
            }
        }
        legacy.edit().remove(LEGACY_KEY).commit()
    }

    private companion object {
        const val LEGACY_KEY = "messages"
        const val MAX_MESSAGES = 300
    }
}
