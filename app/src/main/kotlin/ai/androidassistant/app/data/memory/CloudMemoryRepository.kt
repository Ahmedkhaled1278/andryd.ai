package ai.androidassistant.app.data.memory

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import ai.androidassistant.app.R
import ai.androidassistant.app.data.AgentSummaryEntity
import ai.androidassistant.app.data.AppDatabase
import ai.androidassistant.app.data.ChatMessageItem
import ai.androidassistant.app.data.ChatSessionEntity
import ai.androidassistant.app.data.MemoryFactEntity
import ai.androidassistant.app.data.PinnedContextEntity
import ai.androidassistant.app.data.UserProfileEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class CloudMemoryRepository(
    private val context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    )
) {
    private val auth = Firebase.auth
    private val cacheDao = AppDatabase.get(context.applicationContext).memoryCache()

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("يلزم تسجيل الدخول بحساب Google للوصول إلى الذاكرة السحابية.")
        }
        return uid
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.wrapFirestoreFlow(uid: String, op: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // ---- Profile ----

    fun observeProfile(): Flow<UserProfileDoc?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/profile/main"
        emitAll(
            userRoot(uid).collection("profile").document("main")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.also { cacheProfile(uid, it) }
                }
                .wrapFirestoreFlow(uid, OperationType.GET, path)
        )
    }

    suspend fun saveProfile(profile: UserProfileDoc): Result<Unit> {
        var path = "users/unauthenticated/profile/main"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("profile").document("main")
            path = ref.path
            val existing = ref.get().await()
            val cleanName = profile.displayName.trim().take(100)
            val cleanAddress = profile.preferredAddress.trim().take(60)
            val cleanStyle = ResponseStyle.fromKey(profile.responseStyle).key
            val cleanLang = PreferredLanguage.fromKey(profile.preferredLanguage).key
            val cleanGoals = profile.goals.trim().take(1000)
            val cleanBio = profile.bio.trim().take(1000)

            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "preferredAddress" to cleanAddress,
                    "responseStyle" to cleanStyle,
                    "preferredLanguage" to cleanLang,
                    "goals" to cleanGoals,
                    "bio" to cleanBio,
                    "autoExtract" to profile.autoExtract,
                    "includeDeviceContext" to profile.includeDeviceContext,
                    "includeNotesAndTasks" to profile.includeNotesAndTasks,
                    "includeAgentSummaries" to profile.includeAgentSummaries,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                val payload = mapOf(
                    "displayName" to cleanName,
                    "preferredAddress" to cleanAddress,
                    "responseStyle" to cleanStyle,
                    "preferredLanguage" to cleanLang,
                    "goals" to cleanGoals,
                    "bio" to cleanBio,
                    "autoExtract" to profile.autoExtract,
                    "includeDeviceContext" to profile.includeDeviceContext,
                    "includeNotesAndTasks" to profile.includeNotesAndTasks,
                    "includeAgentSummaries" to profile.includeAgentSummaries,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(payload).await()
            }
            cacheProfile(uid, profile.copy(userId = uid))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ---- Long-term Memories ----

    fun observeMemories(): Flow<List<MemoryFactDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/memories"
        emitAll(
            userRoot(uid).collection("memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(200)
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(MemoryFactDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<MemoryFactDoc> { it.pinned }.thenByDescending { it.importance }.thenByDescending { it.updatedAt?.toDate()?.time ?: 0L })
                    cacheMemories(uid, list)
                    list
                }
                .wrapFirestoreFlow(uid, OperationType.LIST, path)
        )
    }

    suspend fun addMemory(
        text: String,
        category: MemoryCategory,
        source: MemorySource = MemorySource.MANUAL,
        importance: Int = 3,
        pinned: Boolean = false,
        keywords: List<String> = emptyList()
    ): Result<String> {
        var path = "users/unauthenticated/memories"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(600)
            require(cleanText.isNotEmpty()) { "نص الذاكرة لا يمكن أن يكون فارغًا." }
            val safeId = "mem_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val ref = userRoot(uid).collection("memories").document(safeId)
            path = ref.path
            val finalKeywords = (keywords.ifEmpty { ArabicSearchUtils.extractKeywords(cleanText) })
                .map { it.trim().take(40) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(12)
            val payload = mapOf(
                "userId" to uid,
                "text" to cleanText,
                "category" to category.key,
                "source" to source.key,
                "importance" to importance.coerceIn(1, 5),
                "pinned" to pinned,
                "keywords" to finalKeywords,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(safeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMemory(
        memoryId: String,
        text: String,
        category: MemoryCategory,
        importance: Int,
        pinned: Boolean,
        source: MemorySource
    ): Result<Unit> {
        var path = "users/unauthenticated/memories/$memoryId"
        return try {
            val uid = requireUserId()
            require(memoryId.isNotBlank()) { "معرّف الذاكرة فارغ." }
            val cleanText = text.trim().take(600)
            require(cleanText.isNotEmpty()) { "نص الذاكرة لا يمكن أن يكون فارغًا." }
            val ref = userRoot(uid).collection("memories").document(memoryId)
            path = ref.path
            val finalKeywords = ArabicSearchUtils.extractKeywords(cleanText).take(12)
            ref.update(
                mapOf(
                    "text" to cleanText,
                    "category" to category.key,
                    "source" to source.key,
                    "importance" to importance.coerceIn(1, 5),
                    "pinned" to pinned,
                    "keywords" to finalKeywords,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMemoryPinned(memoryId: String, pinned: Boolean): Result<Unit> {
        var path = "users/unauthenticated/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("memories").document(memoryId)
            path = ref.path
            ref.update(
                mapOf(
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        var path = "users/unauthenticated/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("memories").document(memoryId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Archived Chat Sessions ----

    fun observeSessions(): Flow<List<ChatSessionDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sessions"
        emitAll(
            userRoot(uid).collection("sessions")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(ChatSessionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    cacheSessions(uid, list)
                    list
                }
                .wrapFirestoreFlow(uid, OperationType.LIST, path)
        )
    }

    suspend fun archiveSession(
        title: String,
        summary: String,
        messages: List<ChatMessageItem>,
        keywords: List<String> = emptyList()
    ): Result<String> {
        var path = "users/unauthenticated/sessions"
        return try {
            val uid = requireUserId()
            val cleanMessages = messages.filter { it.content.isNotBlank() }.takeLast(120)
            if (cleanMessages.isEmpty()) return Result.failure(IllegalArgumentException("لا توجد رسائل لأرشفتها."))
            val sessionId = "sess_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val sessionRef = userRoot(uid).collection("sessions").document(sessionId)
            path = sessionRef.path

            val safeTitle = title.trim().ifBlank { cleanMessages.first().content.take(48) }.take(160)
            val safeSummary = summary.trim().take(1000)
            val safeKeywords = (keywords.ifEmpty {
                ArabicSearchUtils.extractKeywords("$safeTitle $safeSummary ${cleanMessages.take(4).joinToString(" ") { it.content }}", 15)
            }).map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(15)

            sessionRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "summary" to safeSummary,
                    "messageCount" to cleanMessages.size,
                    "keywords" to safeKeywords,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val batch = db.batch()
            cleanMessages.forEachIndexed { index, msg ->
                val msgId = "msg_${index.toString().padStart(4, '0')}_${UUID.randomUUID().toString().take(6)}"
                val msgRef = sessionRef.collection("messages").document(msgId)
                val msgPayload = buildMap<String, Any?> {
                    put("userId", uid)
                    put("role", msg.role.name)
                    put("content", msg.content.trim().take(12_000))
                    put("agentRole", msg.agentRole?.trim()?.take(120)?.takeIf { it.isNotEmpty() })
                    put("createdAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
                batch.set(msgRef, msgPayload)
            }
            batch.commit().await()
            Result.success(sessionId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun loadSessionMessages(sessionId: String): Result<List<SessionMessageDoc>> {
        var path = "users/unauthenticated/sessions/$sessionId/messages"
        return try {
            val uid = requireUserId()
            val col = userRoot(uid).collection("sessions").document(sessionId).collection("messages")
            path = col.path
            val snap = col.orderBy("createdAt", Query.Direction.ASCENDING).limit(200).get().await()
            val docs = snap.toObjects(SessionMessageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(docs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(sessionId: String): Result<Unit> {
        var path = "users/unauthenticated/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            val sessionRef = userRoot(uid).collection("sessions").document(sessionId)
            path = sessionRef.path
            val msgs = sessionRef.collection("messages").get().await()
            val batch = db.batch()
            msgs.documents.forEach { batch.delete(it.reference) }
            batch.delete(sessionRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Notes ----

    fun observeNotes(): Flow<List<NoteDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notes"
        emitAll(
            userRoot(uid).collection("notes")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(NoteDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .wrapFirestoreFlow(uid, OperationType.LIST, path)
        )
    }

    suspend fun addNote(text: String): Result<String> {
        var path = "users/unauthenticated/notes"
        return try {
            val uid = requireUserId()
            val clean = text.trim().take(4000)
            require(clean.isNotEmpty()) { "نص الملاحظة فارغ." }
            val noteId = "note_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val ref = userRoot(uid).collection("notes").document(noteId)
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "text" to clean,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(noteId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> {
        var path = "users/unauthenticated/notes/$noteId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("notes").document(noteId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Pinned Context (Workspace files & manual snippets) ----

    fun observePinnedContext(): Flow<List<PinnedContextDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/pinned_context"
        emitAll(
            userRoot(uid).collection("pinned_context")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(PinnedContextDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    cachePinnedContext(uid, list)
                    list
                }
                .wrapFirestoreFlow(uid, OperationType.LIST, path)
        )
    }

    suspend fun addPinnedContext(
        title: String,
        content: String,
        kind: PinnedContextKind = PinnedContextKind.MANUAL_SNIPPET
    ): Result<String> {
        var path = "users/unauthenticated/pinned_context"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            val cleanContent = content.trim().take(6000)
            require(cleanTitle.isNotEmpty() && cleanContent.isNotEmpty()) {
                "يرجى إدخال عنوان ومحتوى للسياق المثبّت."
            }
            val itemId = "ctx_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val ref = userRoot(uid).collection("pinned_context").document(itemId)
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "kind" to kind.key,
                    "content" to cleanContent,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(itemId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePinnedContextActive(itemId: String, active: Boolean): Result<Unit> {
        var path = "users/unauthenticated/pinned_context/$itemId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("pinned_context").document(itemId)
            path = ref.path
            ref.update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePinnedContext(itemId: String): Result<Unit> {
        var path = "users/unauthenticated/pinned_context/$itemId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("pinned_context").document(itemId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Agent Summaries ----

    fun observeAgentSummaries(): Flow<List<AgentSummaryDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/agent_summaries"
        emitAll(
            userRoot(uid).collection("agent_summaries")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(AgentSummaryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    cacheAgentSummaries(uid, list)
                    list
                }
                .wrapFirestoreFlow(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveAgentSummary(
        runId: String,
        goal: String,
        status: String,
        summary: String,
        toolsUsed: List<String>
    ): Result<Unit> {
        var path = "users/unauthenticated/agent_summaries/$runId"
        return try {
            val uid = requireUserId()
            val safeId = runId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank {
                "run_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            }
            val ref = userRoot(uid).collection("agent_summaries").document(safeId)
            path = ref.path
            val safeStatus = if (status in setOf("SUCCEEDED", "FAILED", "CANCELLED")) status else "SUCCEEDED"
            val safeTools = toolsUsed.map { it.trim().take(60) }.filter { it.isNotEmpty() }.distinct().take(20)
            ref.set(
                mapOf(
                    "userId" to uid,
                    "goal" to goal.trim().ifBlank { "مهمة وكيل" }.take(500),
                    "status" to safeStatus,
                    "summary" to summary.trim().take(2000),
                    "toolsUsed" to safeTools,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAgentSummary(runId: String): Result<Unit> {
        var path = "users/unauthenticated/agent_summaries/$runId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("agent_summaries").document(runId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Full Cloud Wipe & Export ----

    suspend fun clearAllCloudData(): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val root = userRoot(uid)
            path = root.path

            val subCollections = listOf("memories", "notes", "pinned_context", "agent_summaries")
            for (name in subCollections) {
                val docs = root.collection(name).get().await().documents
                docs.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            val sessions = root.collection("sessions").get().await().documents
            for (sess in sessions) {
                val msgs = sess.reference.collection("messages").get().await().documents
                msgs.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
                sess.reference.delete().await()
            }
            runCatching { root.collection("profile").document("main").delete().await() }
            withContext(Dispatchers.IO) { cacheDao.clearAllForUser(uid) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun loadCachedSnapshot(): Triple<UserProfileDoc?, List<MemoryFactDoc>, List<PinnedContextDoc>> =
        withContext(Dispatchers.IO) {
            val uid = auth.currentUser?.uid ?: return@withContext Triple(null, emptyList(), emptyList())
            val profile = cacheDao.getProfile(uid)?.let {
                UserProfileDoc(
                    id = "main",
                    userId = uid,
                    displayName = it.displayName,
                    preferredAddress = it.preferredAddress,
                    responseStyle = it.responseStyle,
                    preferredLanguage = it.preferredLanguage,
                    goals = it.goals,
                    bio = it.bio,
                    autoExtract = it.autoExtract,
                    includeDeviceContext = it.includeDeviceContext,
                    includeNotesAndTasks = it.includeNotesAndTasks,
                    includeAgentSummaries = it.includeAgentSummaries
                )
            }
            val memories = cacheDao.getMemories(uid).map {
                MemoryFactDoc(
                    id = it.id,
                    userId = it.uid,
                    text = it.text,
                    category = it.category,
                    source = it.source,
                    importance = it.importance.toLong(),
                    pinned = it.pinned,
                    keywords = it.keywordsCsv.split(",").filter { k -> k.isNotBlank() },
                    createdAt = Timestamp(it.createdAtMs / 1000L, 0),
                    updatedAt = Timestamp(it.updatedAtMs / 1000L, 0)
                )
            }
            val pinned = cacheDao.getPinnedContext(uid).map {
                PinnedContextDoc(
                    id = it.id,
                    userId = it.uid,
                    title = it.title,
                    kind = it.kind,
                    content = it.content,
                    active = it.active
                )
            }
            Triple(profile, memories, pinned)
        }

    fun exportAsJson(
        profile: UserProfileDoc?,
        memories: List<MemoryFactDoc>,
        notes: List<NoteDoc>,
        pinned: List<PinnedContextDoc>
    ): String {
        val root = JSONObject()
        profile?.let {
            root.put(
                "profile",
                JSONObject()
                    .put("displayName", it.displayName)
                    .put("preferredAddress", it.preferredAddress)
                    .put("responseStyle", it.responseStyle)
                    .put("preferredLanguage", it.preferredLanguage)
                    .put("goals", it.goals)
                    .put("bio", it.bio)
            )
        }
        val memArr = JSONArray()
        memories.forEach {
            memArr.put(
                JSONObject()
                    .put("category", it.category)
                    .put("source", it.source)
                    .put("importance", it.importance)
                    .put("pinned", it.pinned)
                    .put("text", it.text)
            )
        }
        root.put("memories", memArr)
        val noteArr = JSONArray()
        notes.forEach { noteArr.put(it.text) }
        root.put("notes", noteArr)
        val ctxArr = JSONArray()
        pinned.forEach {
            ctxArr.put(JSONObject().put("title", it.title).put("kind", it.kind).put("content", it.content))
        }
        root.put("pinnedContext", ctxArr)
        return root.toString(2)
    }

    // ---- Room Cache Helpers ----

    private suspend fun cacheProfile(uid: String, profile: UserProfileDoc) = withContext(Dispatchers.IO) {
        runCatching {
            cacheDao.upsertProfile(
                UserProfileEntity(
                    uid = uid,
                    displayName = profile.displayName,
                    preferredAddress = profile.preferredAddress,
                    responseStyle = profile.responseStyle,
                    preferredLanguage = profile.preferredLanguage,
                    goals = profile.goals,
                    bio = profile.bio,
                    autoExtract = profile.autoExtract,
                    includeDeviceContext = profile.includeDeviceContext,
                    includeNotesAndTasks = profile.includeNotesAndTasks,
                    includeAgentSummaries = profile.includeAgentSummaries,
                    updatedAtMs = profile.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            )
        }
    }

    private suspend fun cacheMemories(uid: String, items: List<MemoryFactDoc>) = withContext(Dispatchers.IO) {
        runCatching {
            cacheDao.replaceMemories(
                uid,
                items.map {
                    MemoryFactEntity(
                        id = it.id,
                        uid = uid,
                        text = it.text,
                        category = it.category,
                        source = it.source,
                        importance = it.importance.toInt().coerceIn(1, 5),
                        pinned = it.pinned,
                        keywordsCsv = it.keywords.joinToString(","),
                        createdAtMs = it.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        updatedAtMs = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
            )
        }
    }

    private suspend fun cacheSessions(uid: String, items: List<ChatSessionDoc>) = withContext(Dispatchers.IO) {
        runCatching {
            cacheDao.replaceSessions(
                uid,
                items.map {
                    ChatSessionEntity(
                        id = it.id,
                        uid = uid,
                        title = it.title,
                        summary = it.summary,
                        messageCount = it.messageCount.toInt(),
                        keywordsCsv = it.keywords.joinToString(","),
                        createdAtMs = it.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        updatedAtMs = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
            )
        }
    }

    private suspend fun cachePinnedContext(uid: String, items: List<PinnedContextDoc>) = withContext(Dispatchers.IO) {
        runCatching {
            cacheDao.replacePinnedContext(
                uid,
                items.map {
                    PinnedContextEntity(
                        id = it.id,
                        uid = uid,
                        title = it.title,
                        kind = it.kind,
                        content = it.content,
                        active = it.active,
                        updatedAtMs = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
            )
        }
    }

    private suspend fun cacheAgentSummaries(uid: String, items: List<AgentSummaryDoc>) = withContext(Dispatchers.IO) {
        runCatching {
            cacheDao.replaceAgentSummaries(
                uid,
                items.map {
                    AgentSummaryEntity(
                        id = it.id,
                        uid = uid,
                        goal = it.goal,
                        status = it.status,
                        summary = it.summary,
                        toolsCsv = it.toolsUsed.joinToString(","),
                        createdAtMs = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
            )
        }
    }
}
