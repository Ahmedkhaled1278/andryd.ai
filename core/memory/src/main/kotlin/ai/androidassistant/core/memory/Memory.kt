        package ai.androidassistant.core.memory
        data class MemoryEntry(val id: String, val text: String, val category: String)

interface MemoryRepository {
    suspend fun save(entry: MemoryEntry)
    suspend fun find(query: String): List<MemoryEntry>
    suspend fun delete(id: String)
}
