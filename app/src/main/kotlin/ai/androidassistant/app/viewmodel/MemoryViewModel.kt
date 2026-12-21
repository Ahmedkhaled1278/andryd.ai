package ai.androidassistant.app.viewmodel

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import ai.androidassistant.app.data.ChatMessageItem
import ai.androidassistant.app.data.PhoneStatusSnapshot
import ai.androidassistant.app.data.memory.AgentSummaryDoc
import ai.androidassistant.app.data.memory.ArabicSearchUtils
import ai.androidassistant.app.data.memory.ChatSessionDoc
import ai.androidassistant.app.data.memory.CloudMemoryRepository
import ai.androidassistant.app.data.memory.ContextComposer
import ai.androidassistant.app.data.memory.LiveAwarenessSnapshot
import ai.androidassistant.app.data.memory.MemoryCategory
import ai.androidassistant.app.data.memory.MemoryExtractor
import ai.androidassistant.app.data.memory.MemoryFactDoc
import ai.androidassistant.app.data.memory.MemorySource
import ai.androidassistant.app.data.memory.NoteDoc
import ai.androidassistant.app.data.memory.PinnedContextDoc
import ai.androidassistant.app.data.memory.PinnedContextKind
import ai.androidassistant.app.data.memory.SessionMessageDoc
import ai.androidassistant.app.data.memory.UserProfileDoc
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "MemoryViewModel"
private const val MIN_EXTRACT_INTERVAL_MS = 25_000L

data class MemoryUiState(
    val profile: UserProfileDoc = UserProfileDoc(),
    val hasProfileDoc: Boolean = false,
    val memories: List<MemoryFactDoc> = emptyList(),
    val sessions: List<ChatSessionDoc> = emptyList(),
    val notes: List<NoteDoc> = emptyList(),
    val pinnedContext: List<PinnedContextDoc> = emptyList(),
    val agentSummaries: List<AgentSummaryDoc> = emptyList(),
    val isPrivateMode: Boolean = false,
    val activeTabLabel: String = "المحادثة والوكيل",
    val isSyncing: Boolean = true,
    val isExtracting: Boolean = false,
    val isLoadingSessionMessages: Boolean = false,
    val selectedSession: ChatSessionDoc? = null,
    val selectedSessionMessages: List<SessionMessageDoc> = emptyList(),
    val memorySearchQuery: String = "",
    val selectedCategory: MemoryCategory? = null,
    val notice: String? = null,
    val error: String? = null,
    val lastAutoSavedMemory: MemoryFactDoc? = null
)

class MemoryViewModel(
    private val repository: CloudMemoryRepository,
    private val extractor: MemoryExtractor = MemoryExtractor()
) : ViewModel() {

    private val _state = MutableStateFlow(MemoryUiState())
    val state: StateFlow<MemoryUiState> = _state.asStateFlow()
    private var lastExtractElapsedMs: Long = 0L
    private var lastExtractedPromptNorm: String = ""

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val (cachedProfile, cachedMemories, cachedPinned) = repository.loadCachedSnapshot()
            _state.update { current ->
                current.copy(
                    profile = cachedProfile ?: current.profile,
                    hasProfileDoc = cachedProfile != null || current.hasProfileDoc,
                    memories = cachedMemories.ifEmpty { current.memories },
                    pinnedContext = cachedPinned.ifEmpty { current.pinnedContext }
                )
            }
        }
        startObservers()
    }

    private fun startObservers() {
        viewModelScope.launch {
            repository.observeProfile()
                .catch { error -> handleStreamError(error, "تعذر مزامنة الملف الشخصي") }
                .collect { doc ->
                    _state.update {
                        it.copy(
                            profile = doc ?: it.profile,
                            hasProfileDoc = doc != null,
                            isSyncing = false
                        )
                    }
                }
        }

        viewModelScope.launch {
            repository.observeMemories()
                .catch { error -> handleStreamError(error, "تعذر مزامنة الذاكرة") }
                .collect { list ->
                    _state.update { it.copy(memories = list, isSyncing = false) }
                }
        }

        viewModelScope.launch {
            repository.observeSessions()
                .catch { error -> handleStreamError(error, "تعذر مزامنة الأرشيف") }
                .collect { list ->
                    _state.update { it.copy(sessions = list) }
                }
        }

        viewModelScope.launch {
            repository.observeNotes()
                .catch { error -> handleStreamError(error, "تعذر مزامنة الملاحظات") }
                .collect { list ->
                    _state.update { it.copy(notes = list) }
                }
        }

        viewModelScope.launch {
            repository.observePinnedContext()
                .catch { error -> handleStreamError(error, "تعذر مزامنة المحتوى المثبّت") }
                .collect { list ->
                    _state.update { it.copy(pinnedContext = list) }
                }
        }

        viewModelScope.launch {
            repository.observeAgentSummaries()
                .catch { error -> handleStreamError(error, "تعذر مزامنة ملخصات الوكيل") }
                .collect { list ->
                    _state.update { it.copy(agentSummaries = list) }
                }
        }
    }

    private fun handleStreamError(error: Throwable, fallback: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) {
            throw error
        }
        val root = firestoreError ?: error
        Log.e(TAG, fallback, root)
        _state.update {
            it.copy(
                isSyncing = false,
                error = root.localizedMessage ?: fallback
            )
        }
    }

    fun clearNotices() {
        _state.update { it.copy(notice = null, error = null) }
    }

    fun consumeAutoSavedMemory() {
        _state.update { it.copy(lastAutoSavedMemory = null) }
    }

    fun setPrivateMode(enabled: Boolean) {
        _state.update {
            it.copy(
                isPrivateMode = enabled,
                notice = if (enabled) "تم تفعيل وضع المحادثة الخاصة: لن تُحفظ الرسائل أو الحقائق."
                else "تم إيقاف الوضع الخاص والعودة للذاكرة المتزامنة."
            )
        }
    }

    fun setActiveTabLabel(label: String) {
        _state.update { it.copy(activeTabLabel = label) }
    }

    fun onSearchQueryChanged(query: String) {
        _state.update { it.copy(memorySearchQuery = query) }
    }

    fun onCategoryFilterChanged(category: MemoryCategory?) {
        _state.update { it.copy(selectedCategory = category) }
    }

    // ---- Live Context Composition ----

    fun buildAwarenessSnapshot(
        query: String,
        phoneSnapshot: PhoneStatusSnapshot,
        activeTasksSummary: List<String> = emptyList()
    ): LiveAwarenessSnapshot {
        val st = _state.value
        return ContextComposer.compose(
            query = query,
            activeTabLabel = st.activeTabLabel,
            isPrivateMode = st.isPrivateMode,
            profile = if (st.hasProfileDoc) st.profile else null,
            memories = st.memories,
            sessions = st.sessions,
            notes = st.notes,
            activeTasksSummary = activeTasksSummary,
            agentSummaries = st.agentSummaries,
            pinnedContext = st.pinnedContext,
            phoneSnapshot = phoneSnapshot
        )
    }

    // ---- Profile ----

    fun saveProfile(profile: UserProfileDoc) {
        viewModelScope.launch {
            val result = repository.saveProfile(profile)
            result.onSuccess {
                _state.update { it.copy(profile = profile, hasProfileDoc = true, notice = "تم حفظ الملف الشخصي ومزامنته.") }
            }.onFailure { err ->
                _state.update { it.copy(error = err.localizedMessage ?: "تعذر حفظ الملف الشخصي.") }
            }
        }
    }

    // ---- Memories CRUD ----

    fun addMemory(
        text: String,
        category: MemoryCategory,
        importance: Int = 3,
        pinned: Boolean = false
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) {
            _state.update { it.copy(error = "أدخل نص المعلومة أولًا.") }
            return
        }
        viewModelScope.launch {
            repository.addMemory(clean, category, MemorySource.MANUAL, importance, pinned)
                .onSuccess { _state.update { it.copy(notice = "تمت إضافة المعلومة إلى الذاكرة.") } }
                .onFailure { err -> _state.update { it.copy(error = err.localizedMessage ?: "تعذر حفظ المعلومة.") } }
        }
    }

    fun updateMemory(
        memory: MemoryFactDoc,
        newText: String,
        newCategory: MemoryCategory,
        newImportance: Int,
        newPinned: Boolean
    ) {
        val clean = newText.trim()
        if (clean.isEmpty()) {
            _state.update { it.copy(error = "نص المعلومة لا يمكن أن يكون فارغًا.") }
            return
        }
        viewModelScope.launch {
            repository.updateMemory(
                memoryId = memory.id,
                text = clean,
                category = newCategory,
                importance = newImportance,
                pinned = newPinned,
                source = MemorySource.fromKey(memory.source)
            ).onSuccess {
                _state.update { it.copy(notice = "تم تحديث المعلومة.") }
            }.onFailure { err ->
                _state.update { it.copy(error = err.localizedMessage ?: "تعذر تحديث المعلومة.") }
            }
        }
    }

    fun toggleMemoryPinned(memory: MemoryFactDoc) {
        viewModelScope.launch {
            repository.toggleMemoryPinned(memory.id, !memory.pinned)
                .onFailure { err -> _state.update { it.copy(error = err.localizedMessage ?: "تعذر تحديث التثبيت.") } }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            repository.deleteMemory(memoryId)
                .onSuccess { _state.update { it.copy(notice = "تم حذف المعلومة من الذاكرة.") } }
                .onFailure { err -> _state.update { it.copy(error = err.localizedMessage ?: "تعذر حذف المعلومة.") } }
        }
    }

    // ---- Automatic Extraction ----

    fun extractFromChatTurn(userPrompt: String, assistantReply: String) {
        val st = _state.value
        if (st.isPrivateMode) return
        if (st.hasProfileDoc && !st.profile.autoExtract) return
        if (st.isExtracting) return

        val promptNorm = ArabicSearchUtils.normalize(userPrompt)
        if (promptNorm.length < 14 || promptNorm == lastExtractedPromptNorm) return
        val nowElapsed = SystemClock.elapsedRealtime()
        if (lastExtractElapsedMs > 0L && (nowElapsed - lastExtractElapsedMs) < MIN_EXTRACT_INTERVAL_MS) return
        lastExtractElapsedMs = nowElapsed
        lastExtractedPromptNorm = promptNorm

        viewModelScope.launch {
            _state.update { it.copy(isExtracting = true) }
            try {
                val extracted = extractor.extractMemories(
                    userMessage = userPrompt,
                    assistantReply = assistantReply,
                    existingMemories = _state.value.memories
                )
                for (candidate in extracted) {
                    val saved = repository.addMemory(
                        text = candidate.text,
                        category = candidate.category,
                        source = MemorySource.AUTO,
                        importance = candidate.importance,
                        pinned = candidate.importance >= 5,
                        keywords = candidate.keywords
                    )
                    saved.onSuccess { id ->
                        _state.update {
                            it.copy(
                                lastAutoSavedMemory = MemoryFactDoc(
                                    id = id,
                                    text = candidate.text,
                                    category = candidate.category.key,
                                    source = MemorySource.AUTO.key,
                                    importance = candidate.importance.toLong(),
                                    pinned = candidate.importance >= 5,
                                    keywords = candidate.keywords
                                )
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _state.update { it.copy(isExtracting = false) }
            }
        }
    }

    // ---- Archive Sessions ----

    fun archiveSession(messages: List<ChatMessageItem>, onDone: (() -> Unit)? = null) {
        if (_state.value.isPrivateMode || messages.isEmpty()) {
            onDone?.invoke()
            return
        }
        viewModelScope.launch {
            val (title, summary, keywords) = extractor.summarizeSession(messages)
            repository.archiveSession(title, summary, messages, keywords)
                .onSuccess { _state.update { it.copy(notice = "تم حفظ المحادثة السابقة في الأرشيف.") } }
                .onFailure { err -> _state.update { it.copy(error = err.localizedMessage ?: "تعذر أرشفة المحادثة.") } }
            onDone?.invoke()
        }
    }

    fun openSession(session: ChatSessionDoc) {
        _state.update { it.copy(selectedSession = session, isLoadingSessionMessages = true, selectedSessionMessages = emptyList()) }
        viewModelScope.launch {
            repository.loadSessionMessages(session.id)
                .onSuccess { msgs ->
                    _state.update { it.copy(selectedSessionMessages = msgs, isLoadingSessionMessages = false) }
                }
                .onFailure { err ->
                    _state.update { it.copy(isLoadingSessionMessages = false, error = err.localizedMessage ?: "تعذر تحميل رسائل الجلسة.") }
                }
        }
    }

    fun closeSession() {
        _state.update { it.copy(selectedSession = null, selectedSessionMessages = emptyList(), isLoadingSessionMessages = false) }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
                .onSuccess {
                    _state.update {
                        it.copy(
                            selectedSession = if (it.selectedSession?.id == sessionId) null else it.selectedSession,
                            notice = "تم حذف المحادثة من الأرشيف."
                        )
                    }
                }
                .onFailure { err -> _state.update { it.copy(error = err.localizedMessage ?: "تعذر حذف المحادثة.") } }
        }
    }

    // ---- Notes ----

    fun addNote(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.addNote(clean)
                .onSuccess { _state.update { it.copy(notice = "تم حفظ الملاحظة ومزامنتها.") } }
                .onFailure { err -> _state.update { it.copy(error = err.localizedMessage ?: "تعذر حفظ الملاحظة.") } }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
                .onFailure { err -> _state.update { it.copy(error = err.localizedMessage ?: "تعذر حذف الملاحظة.") } }
        }
    }

    // ---- Pinned Context ----

    fun addPinnedContext(title: String, content: String, kind: PinnedContextKind) {
        if (title.isBlank() || content.isBlank()) {
            _state.update { it.copy(error = "أدخل عنوانًا ومحتوى للسياق المثبّت.") }
            return
        }
        viewModelScope.launch {
            repository.addPinnedContext(title, content, kind)
                .onSuccess { _state.update { it.copy(notice = "تم تثبيت المحتوى في الوعي السياقي.") } }
                .onFailure { err -> _state.update { it.copy(error = err.localizedMessage ?: "تعذر تثبيت المحتوى.") } }
        }
    }

    fun togglePinnedContextActive(item: PinnedContextDoc) {
        viewModelScope.launch {
            repository.togglePinnedContextActive(item.id, !item.active)
                .onFailure { err -> _state.update { it.copy(error = err.localizedMessage ?: "تعذر تعديل حالة التفعيل.") } }
        }
    }

    fun deletePinnedContext(itemId: String) {
        viewModelScope.launch {
            repository.deletePinnedContext(itemId)
                .onSuccess { _state.update { it.copy(notice = "تم حذف السياق المثبّت.") } }
                .onFailure { err -> _state.update { it.copy(error = err.localizedMessage ?: "تعذر حذف السياق.") } }
        }
    }

    // ---- Agent Summaries ----

    fun recordAgentRunSummary(
        runId: String,
        goal: String,
        status: String,
        summary: String,
        toolsUsed: List<String>
    ) {
        if (_state.value.isPrivateMode) return
        viewModelScope.launch {
            repository.saveAgentSummary(runId, goal, status, summary, toolsUsed)
            val shortFact = "أنجز الوكيل هدف «${goal.take(65)}»: ${summary.replace("\n", " ").take(180)}"
            if (status == "SUCCEEDED" && summary.isNotBlank() &&
                _state.value.memories.none { ArabicSearchUtils.isNearDuplicate(it.text, shortFact) }
            ) {
                repository.addMemory(
                    text = shortFact,
                    category = MemoryCategory.AGENT_SUMMARY,
                    source = MemorySource.AGENT,
                    importance = 3,
                    pinned = false
                )
            }
        }
    }

    fun deleteAgentSummary(runId: String) {
        viewModelScope.launch {
            repository.deleteAgentSummary(runId)
                .onFailure { err -> _state.update { it.copy(error = err.localizedMessage ?: "تعذر حذف الملخص.") } }
        }
    }

    // ---- Export & Clear All ----

    fun exportMemoryJson(): String {
        val st = _state.value
        return repository.exportAsJson(
            profile = if (st.hasProfileDoc) st.profile else null,
            memories = st.memories,
            notes = st.notes,
            pinned = st.pinnedContext
        )
    }

    fun clearAllCloudData(onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            repository.clearAllCloudData()
                .onSuccess {
                    _state.update {
                        MemoryUiState(
                            isPrivateMode = it.isPrivateMode,
                            activeTabLabel = it.activeTabLabel,
                            isSyncing = false,
                            notice = "تم مسح الذاكرة السحابية والأرشيف بالكامل."
                        )
                    }
                    onDone?.invoke()
                }
                .onFailure { err ->
                    _state.update { it.copy(error = err.localizedMessage ?: "تعذر مسح الذاكرة السحابية.") }
                }
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MemoryViewModel(CloudMemoryRepository(context.applicationContext)) as T
                }
            }
    }
}
