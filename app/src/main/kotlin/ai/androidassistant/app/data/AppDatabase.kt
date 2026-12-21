package ai.androidassistant.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String,
    val content: String,
    val createdAt: Long,
    val agentRole: String? = null
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val createdAt: Long
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val prompt: String,
    val status: String,
    val answer: String? = null,
    val error: String? = null,
    val agentRole: String? = null,
    val createdAt: Long
)

@Entity(tableName = "agent_runs")
data class AgentRunEntity(
    @PrimaryKey val id: String,
    val goal: String,
    val status: String,
    val modelUsed: String? = null,
    val summary: String? = null,
    val error: String? = null,
    val createdAt: Long,
    val finishedAt: Long? = null
)

@Entity(tableName = "agent_steps")
data class AgentStepEntity(
    @PrimaryKey val id: String,
    val runId: String,
    val stepIndex: Int,
    val title: String,
    val detail: String,
    val toolName: String? = null,
    val toolArgumentsJson: String? = null,
    val requiresApproval: Boolean = false,
    val status: String,
    val output: String? = null
)

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages ORDER BY id ASC")
    suspend fun all(): List<MessageEntity>

    @Insert
    suspend fun insertAll(items: List<MessageEntity>)

    @Query("DELETE FROM messages")
    suspend fun clear()

    @Transaction
    suspend fun replaceAll(items: List<MessageEntity>) {
        clear()
        insertAll(items)
    }
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY createdAt DESC, id DESC")
    fun all(): List<NoteEntity>

    @Insert
    fun insert(note: NoteEntity): Long

    @Query("UPDATE notes SET text = :text WHERE id = :id")
    fun update(id: Long, text: String)

    @Query("SELECT COUNT(*) FROM notes")
    fun count(): Int

    @Query("DELETE FROM notes WHERE id = :id")
    fun delete(id: Long)

    @Query("DELETE FROM notes")
    fun clear()
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY createdAt ASC")
    suspend fun all(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM tasks WHERE status IN ('SUCCEEDED', 'FAILED', 'CANCELLED')")
    suspend fun clearFinished()

    @Query("DELETE FROM tasks")
    suspend fun clearAll()
}

@Dao
interface AgentDao {
    @Query("SELECT * FROM agent_runs ORDER BY createdAt DESC LIMIT 50")
    suspend fun allRuns(): List<AgentRunEntity>

    @Query("SELECT * FROM agent_steps WHERE runId = :runId ORDER BY stepIndex ASC")
    suspend fun stepsForRun(runId: String): List<AgentStepEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRun(run: AgentRunEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStep(step: AgentStepEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSteps(steps: List<AgentStepEntity>)

    @Query("DELETE FROM agent_steps WHERE runId = :runId")
    suspend fun deleteStepsForRun(runId: String)

    @Query("DELETE FROM agent_runs WHERE id = :runId")
    suspend fun deleteRunById(runId: String)

    @Query("DELETE FROM agent_steps")
    suspend fun clearSteps()

    @Query("DELETE FROM agent_runs")
    suspend fun clearRuns()

    @Transaction
    suspend fun deleteRun(runId: String) {
        deleteStepsForRun(runId)
        deleteRunById(runId)
    }

    @Transaction
    suspend fun clearAll() {
        clearSteps()
        clearRuns()
    }
}

@Entity(tableName = "user_profile_cache")
data class UserProfileEntity(
    @PrimaryKey val uid: String,
    val displayName: String,
    val preferredAddress: String,
    val responseStyle: String,
    val preferredLanguage: String,
    val goals: String,
    val bio: String,
    val autoExtract: Boolean,
    val includeDeviceContext: Boolean,
    val includeNotesAndTasks: Boolean,
    val includeAgentSummaries: Boolean,
    val updatedAtMs: Long
)

@Entity(tableName = "memory_facts_cache")
data class MemoryFactEntity(
    @PrimaryKey val id: String,
    val uid: String,
    val text: String,
    val category: String,
    val source: String,
    val importance: Int,
    val pinned: Boolean,
    val keywordsCsv: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "chat_sessions_cache")
data class ChatSessionEntity(
    @PrimaryKey val id: String,
    val uid: String,
    val title: String,
    val summary: String,
    val messageCount: Int,
    val keywordsCsv: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "session_messages_cache")
data class SessionMessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val uid: String,
    val role: String,
    val content: String,
    val agentRole: String?,
    val createdAtMs: Long
)

@Entity(tableName = "pinned_context_cache")
data class PinnedContextEntity(
    @PrimaryKey val id: String,
    val uid: String,
    val title: String,
    val kind: String,
    val content: String,
    val active: Boolean,
    val updatedAtMs: Long
)

@Entity(tableName = "agent_summaries_cache")
data class AgentSummaryEntity(
    @PrimaryKey val id: String,
    val uid: String,
    val goal: String,
    val status: String,
    val summary: String,
    val toolsCsv: String,
    val createdAtMs: Long
)

@Dao
interface MemoryCacheDao {
    @Query("SELECT * FROM user_profile_cache WHERE uid = :uid LIMIT 1")
    suspend fun getProfile(uid: String): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(item: UserProfileEntity)

    @Query("SELECT * FROM memory_facts_cache WHERE uid = :uid ORDER BY pinned DESC, importance DESC, updatedAtMs DESC")
    suspend fun getMemories(uid: String): List<MemoryFactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemories(items: List<MemoryFactEntity>)

    @Query("DELETE FROM memory_facts_cache WHERE uid = :uid")
    suspend fun clearMemories(uid: String)

    @Transaction
    suspend fun replaceMemories(uid: String, items: List<MemoryFactEntity>) {
        clearMemories(uid)
        upsertMemories(items)
    }

    @Query("SELECT * FROM chat_sessions_cache WHERE uid = :uid ORDER BY updatedAtMs DESC")
    suspend fun getSessions(uid: String): List<ChatSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessions(items: List<ChatSessionEntity>)

    @Query("DELETE FROM chat_sessions_cache WHERE uid = :uid")
    suspend fun clearSessions(uid: String)

    @Transaction
    suspend fun replaceSessions(uid: String, items: List<ChatSessionEntity>) {
        clearSessions(uid)
        upsertSessions(items)
    }

    @Query("SELECT * FROM pinned_context_cache WHERE uid = :uid ORDER BY updatedAtMs DESC")
    suspend fun getPinnedContext(uid: String): List<PinnedContextEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPinnedContext(items: List<PinnedContextEntity>)

    @Query("DELETE FROM pinned_context_cache WHERE uid = :uid")
    suspend fun clearPinnedContext(uid: String)

    @Transaction
    suspend fun replacePinnedContext(uid: String, items: List<PinnedContextEntity>) {
        clearPinnedContext(uid)
        upsertPinnedContext(items)
    }

    @Query("SELECT * FROM agent_summaries_cache WHERE uid = :uid ORDER BY createdAtMs DESC LIMIT 30")
    suspend fun getAgentSummaries(uid: String): List<AgentSummaryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgentSummaries(items: List<AgentSummaryEntity>)

    @Query("DELETE FROM agent_summaries_cache WHERE uid = :uid")
    suspend fun clearAgentSummaries(uid: String)

    @Transaction
    suspend fun replaceAgentSummaries(uid: String, items: List<AgentSummaryEntity>) {
        clearAgentSummaries(uid)
        upsertAgentSummaries(items)
    }

    @Query("DELETE FROM user_profile_cache WHERE uid = :uid")
    suspend fun clearProfile(uid: String)

    @Query("DELETE FROM session_messages_cache WHERE uid = :uid")
    suspend fun clearSessionMessages(uid: String)

    @Transaction
    suspend fun clearAllForUser(uid: String) {
        clearProfile(uid)
        clearMemories(uid)
        clearSessions(uid)
        clearSessionMessages(uid)
        clearPinnedContext(uid)
        clearAgentSummaries(uid)
    }
}

@Entity(tableName = "generated_apps")
data class GeneratedAppEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val projectType: String,
    val prompt: String,
    val entryFile: String,
    val filesJson: String,
    val summary: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Dao
interface GeneratedAppDao {
    @Query("SELECT * FROM generated_apps ORDER BY updatedAt DESC LIMIT 50")
    suspend fun all(): List<GeneratedAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: GeneratedAppEntity)

    @Query("DELETE FROM generated_apps WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM generated_apps")
    suspend fun clearAll()
}

@Database(
    entities = [
        MessageEntity::class,
        NoteEntity::class,
        TaskEntity::class,
        AgentRunEntity::class,
        AgentStepEntity::class,
        UserProfileEntity::class,
        MemoryFactEntity::class,
        ChatSessionEntity::class,
        SessionMessageEntity::class,
        PinnedContextEntity::class,
        AgentSummaryEntity::class,
        GeneratedAppEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun messages(): MessageDao
    abstract fun notes(): NoteDao
    abstract fun tasks(): TaskDao
    abstract fun agents(): AgentDao
    abstract fun memoryCache(): MemoryCacheDao
    abstract fun generatedApps(): GeneratedAppDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN agentRole TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tasks (
                        id TEXT NOT NULL PRIMARY KEY,
                        prompt TEXT NOT NULL,
                        status TEXT NOT NULL,
                        answer TEXT,
                        error TEXT,
                        agentRole TEXT,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS agent_runs (
                        id TEXT NOT NULL PRIMARY KEY,
                        goal TEXT NOT NULL,
                        status TEXT NOT NULL,
                        modelUsed TEXT,
                        summary TEXT,
                        error TEXT,
                        createdAt INTEGER NOT NULL,
                        finishedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS agent_steps (
                        id TEXT NOT NULL PRIMARY KEY,
                        runId TEXT NOT NULL,
                        stepIndex INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        detail TEXT NOT NULL,
                        toolName TEXT,
                        toolArgumentsJson TEXT,
                        requiresApproval INTEGER NOT NULL DEFAULT 0,
                        status TEXT NOT NULL,
                        output TEXT
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS user_profile_cache (
                        uid TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        preferredAddress TEXT NOT NULL,
                        responseStyle TEXT NOT NULL,
                        preferredLanguage TEXT NOT NULL,
                        goals TEXT NOT NULL,
                        bio TEXT NOT NULL,
                        autoExtract INTEGER NOT NULL,
                        includeDeviceContext INTEGER NOT NULL,
                        includeNotesAndTasks INTEGER NOT NULL,
                        includeAgentSummaries INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS memory_facts_cache (
                        id TEXT NOT NULL PRIMARY KEY,
                        uid TEXT NOT NULL,
                        text TEXT NOT NULL,
                        category TEXT NOT NULL,
                        source TEXT NOT NULL,
                        importance INTEGER NOT NULL,
                        pinned INTEGER NOT NULL,
                        keywordsCsv TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chat_sessions_cache (
                        id TEXT NOT NULL PRIMARY KEY,
                        uid TEXT NOT NULL,
                        title TEXT NOT NULL,
                        summary TEXT NOT NULL,
                        messageCount INTEGER NOT NULL,
                        keywordsCsv TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS session_messages_cache (
                        id TEXT NOT NULL PRIMARY KEY,
                        sessionId TEXT NOT NULL,
                        uid TEXT NOT NULL,
                        role TEXT NOT NULL,
                        content TEXT NOT NULL,
                        agentRole TEXT,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS pinned_context_cache (
                        id TEXT NOT NULL PRIMARY KEY,
                        uid TEXT NOT NULL,
                        title TEXT NOT NULL,
                        kind TEXT NOT NULL,
                        content TEXT NOT NULL,
                        active INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS agent_summaries_cache (
                        id TEXT NOT NULL PRIMARY KEY,
                        uid TEXT NOT NULL,
                        goal TEXT NOT NULL,
                        status TEXT NOT NULL,
                        summary TEXT NOT NULL,
                        toolsCsv TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS generated_apps (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        projectType TEXT NOT NULL,
                        prompt TEXT NOT NULL,
                        entryFile TEXT NOT NULL,
                        filesJson TEXT NOT NULL,
                        summary TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "android_ai.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
                .also { instance = it }
        }
    }
}
