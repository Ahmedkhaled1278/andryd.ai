package ai.androidassistant.app.viewmodel

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import ai.androidassistant.app.data.AgentStore
import ai.androidassistant.app.data.AppDatabase
import ai.androidassistant.app.data.ApprovalGate
import ai.androidassistant.app.data.ApprovalRequest
import ai.androidassistant.app.data.AssistantEngine
import ai.androidassistant.app.data.AssistantReply
import ai.androidassistant.app.data.ChatMessageItem
import ai.androidassistant.app.data.ChatStore
import ai.androidassistant.app.data.CloudSettings
import ai.androidassistant.app.data.DeviceToolRuntime
import ai.androidassistant.app.data.NetworkStatus
import ai.androidassistant.app.data.OpenAiCompatibleProvider
import ai.androidassistant.app.data.PhoneStatusSnapshot
import ai.androidassistant.app.data.RetryPolicy
import ai.androidassistant.app.data.SecureSettingsStore
import ai.androidassistant.app.data.TaskEntity
import ai.androidassistant.app.data.TaskStore
import ai.androidassistant.app.data.WebSearchClient
import ai.androidassistant.app.voice.MasterCommandProcessor
import ai.androidassistant.core.domain.MessageRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class TaskStatus { QUEUED, RUNNING, SUCCEEDED, FAILED, CANCELLED }

enum class UnifiedAssistantMode {
    AUTO,
    AGENT
}

data class AssistantTask(
    val id: String,
    val prompt: String,
    val status: TaskStatus = TaskStatus.QUEUED,
    val answer: String? = null,
    val error: String? = null,
    val agentRole: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class ConnectionTestState(
    val testing: Boolean = false,
    val success: Boolean? = null,
    val message: String? = null
)

data class AssistantUiState(
    val tasks: List<AssistantTask> = emptyList(),
    val messages: List<ChatMessageItem> = emptyList(),
    val input: String = "",
    val status: String = "Gemini مدمج",
    val isOnline: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
    val cloudSettings: CloudSettings = CloudSettings(),
    val connectionTest: ConnectionTestState = ConnectionTestState(),
    val streamingText: String = "",
    val pendingImageBitmap: Bitmap? = null,
    val pendingApproval: ApprovalRequest? = null,
    val phoneSnapshot: PhoneStatusSnapshot = PhoneStatusSnapshot(),
    val flashlightOn: Boolean = false,
    val lastFailedPrompt: String? = null,
    val assistantMode: UnifiedAssistantMode = UnifiedAssistantMode.AUTO,
    val isPrivateMode: Boolean = false
) {
    val activeTaskCount: Int
        get() = tasks.count { it.status == TaskStatus.QUEUED || it.status == TaskStatus.RUNNING }

    val isRunning: Boolean
        get() = tasks.any { it.status == TaskStatus.RUNNING }
}

class AssistantViewModel(
    private val store: ChatStore,
    private val engine: AssistantEngine,
    private val settingsStore: SecureSettingsStore,
    private val taskStore: TaskStore? = null,
    private val deviceTools: DeviceToolRuntime? = null,
    private val networkStatus: NetworkStatus? = null
) : ViewModel(), ApprovalGate {
    private val _state = MutableStateFlow(AssistantUiState())
    private val queueMutex = Mutex()
    private var pendingDecision: CompletableDeferred<Boolean>? = null
    private var activeTaskJob: Job? = null
    private var queueProcessorJob: Job? = null
    private val pendingTaskImages = ConcurrentHashMap<String, Bitmap>()
    private var torchCallback: CameraManager.TorchCallback? = null
    private var isPrivateMode: Boolean = false
    var onChatTurnCompleted: ((String, String) -> Unit)? = null
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    init {
        torchCallback = deviceTools?.phoneController?.registerTorchCallback { isOn ->
            _state.update { it.copy(flashlightOn = isOn) }
        }
        viewModelScope.launch {
            val online = withContext(Dispatchers.IO) {
                runCatching { networkStatus?.isInternetAvailable() ?: false }.getOrDefault(false)
            }
            withContext(Dispatchers.IO) { runCatching { store.load() } }
                .onSuccess { msgs -> _state.update { it.copy(messages = msgs, isOnline = online) } }
                .onFailure { _state.update { it.copy(error = "تعذر تحميل المحادثات السابقة.", isOnline = online) } }

            withContext(Dispatchers.IO) { runCatching { settingsStore.load() } }
                .onSuccess { settings ->
                    _state.update {
                        it.copy(
                            cloudSettings = settings,
                            status = buildStatusLabel(settings, online)
                        )
                    }
                }

            taskStore?.let { ts ->
                val savedTasks = withContext(Dispatchers.IO) { runCatching { ts.load() }.getOrDefault(emptyList()) }
                val restored = savedTasks.map { entity ->
                    val parsedStatus = runCatching { TaskStatus.valueOf(entity.status) }.getOrDefault(TaskStatus.FAILED)
                    if (parsedStatus == TaskStatus.RUNNING || parsedStatus == TaskStatus.QUEUED) {
                        val reconciled = entity.copy(
                            status = TaskStatus.CANCELLED.name,
                            error = "توقفت عند إغلاق التطبيق"
                        )
                        withContext(Dispatchers.IO) { runCatching { ts.upsert(reconciled) } }
                        reconciled.toModel()
                    } else {
                        entity.toModel()
                    }
                }
                _state.update { it.copy(tasks = restored) }
            }

            refreshDeviceInfo()
        }
    }

    private fun buildStatusLabel(settings: CloudSettings, online: Boolean): String = when {
        settings.enabled && settings.apiKey.isNotBlank() && online -> "مزود OpenAI مخصص"
        settings.builtInGeminiEnabled && online -> "Gemini مدمج — متصل"
        settings.builtInGeminiEnabled -> "Gemini مدمج — بانتظار الإنترنت"
        settings.enabled && settings.apiKey.isNotBlank() -> "سحابي مخصص — بانتظار الإنترنت"
        else -> "غير مفعّل"
    }

    /** Trusted approval: suspends until the person answers the dialog; denies on timeout. */
    override suspend fun request(request: ApprovalRequest): Boolean {
        val decision = CompletableDeferred<Boolean>()
        pendingDecision = decision
        _state.update { it.copy(pendingApproval = request) }
        val result = withTimeoutOrNull(APPROVAL_TIMEOUT_MS) { decision.await() } ?: false
        _state.update { it.copy(pendingApproval = null) }
        pendingDecision = null
        return result
    }

    fun resolveApproval(approved: Boolean) {
        pendingDecision?.complete(approved)
    }

    fun dismissNotice() {
        _state.update { it.copy(notice = null, error = null) }
    }

    // ---- Chat & Queue ----

    fun onInputChanged(value: String) {
        _state.update { it.copy(input = value, error = null) }
    }

    fun setAssistantMode(mode: UnifiedAssistantMode) {
        _state.update { it.copy(assistantMode = mode) }
    }

    fun setContextProvider(provider: (String) -> String) {
        engine.contextProvider = provider
    }

    fun setPrivateMode(enabled: Boolean) {
        isPrivateMode = enabled
        _state.update { it.copy(isPrivateMode = enabled) }
    }

    fun clearInput() {
        _state.update { it.copy(input = "", error = null) }
    }

    /** Records an Agent goal as a user message inside the unified chat timeline and clears the composer. */
    fun recordAgentUserMessage(goal: String) {
        val clean = goal.trim()
        if (clean.isEmpty()) return
        val userMessage = ChatMessageItem(
            role = MessageRole.USER,
            content = clean,
            agentRole = "وكيل",
            createdAt = System.currentTimeMillis()
        )
        val updated = _state.value.messages + userMessage
        _state.update {
            it.copy(
                messages = updated,
                input = "",
                error = null,
                lastFailedPrompt = null
            )
        }
        if (!isPrivateMode) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { store.save(updated) }
            }
        }
    }

    /** Appends a completed Agent report to chat history so follow-up AI turns share full context. */
    fun recordAgentCompletedReply(summary: String, modelUsed: String?) {
        val clean = summary.trim()
        if (clean.isEmpty()) return
        val label = if (!modelUsed.isNullOrBlank()) "وكيل • $modelUsed" else "وكيل المهام"
        val replyMsg = ChatMessageItem(
            role = MessageRole.ASSISTANT,
            content = clean,
            agentRole = label,
            createdAt = System.currentTimeMillis()
        )
        val updated = _state.value.messages + replyMsg
        _state.update { it.copy(messages = updated) }
        if (!isPrivateMode) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { store.save(updated) }
            }
        }
    }

    /** Determines whether a prompt should automatically invoke the multi-step Agent inside Chat. */
    fun shouldRouteToAgent(prompt: String): Boolean {
        val st = _state.value
        if (st.pendingImageBitmap != null) return false
        if (st.assistantMode == UnifiedAssistantMode.AGENT) return true
        val normalized = prompt.trim().lowercase()
        if (normalized.length < 10) return false
        val explicitTriggers = listOf(
            "وكيل:", "agent:", "بخطوات", "متعدد الخطوات", "خطة عمل", "افحص حالة الهاتف",
            "فحص شامل للهاتف", "فحص الهاتف الكامل", "جهّزها في تطبيق البريد",
            "جهزها في تطبيق البريد", "جهز مسودة بريد", "جهّز مسودة بريد",
            "واكتب خطة", "وقدم تقرير", "وقدّم تقرير", "نفذ المهمة", "نفّذ المهمة",
            "اضبط مؤقت تركيز", "شغل الوكيل", "شغّل الوكيل"
        )
        return explicitTriggers.any { normalized.contains(it) }
    }

    fun sendQuickPrompt(prompt: String) {
        _state.update { it.copy(input = prompt, error = null) }
        send()
    }

    fun attachImageFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { decodeScaledBitmap(context, uri, 1280) }
            }.onSuccess { bitmap ->
                if (bitmap != null) {
                    _state.update { it.copy(pendingImageBitmap = bitmap, error = null) }
                } else {
                    _state.update { it.copy(error = "تعذر قراءة الصورة المختارة.") }
                }
            }.onFailure { err ->
                Log.e("AssistantViewModel", "Failed to decode attached image", err)
                _state.update { it.copy(error = "تعذر تحميل الصورة المختارة.") }
            }
        }
    }

    fun clearAttachedImage() {
        _state.update { it.copy(pendingImageBitmap = null) }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxEdge: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = RetryPolicy.calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val sampled = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val largest = maxOf(sampled.width, sampled.height)
        if (largest <= maxEdge) return sampled
        val scale = maxEdge.toFloat() / largest.toFloat()
        val w = (sampled.width * scale).toInt().coerceAtLeast(1)
        val h = (sampled.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(sampled, w, h, true)
        if (scaled !== sampled) {
            sampled.recycle()
        }
        return scaled
    }

    fun send() {
        val rawPrompt = _state.value.input.trim()
        val attached = _state.value.pendingImageBitmap
        if (rawPrompt.isEmpty() && attached == null) return
        val prompt = rawPrompt.ifBlank { "حلّل هذه الصورة واشرح أبرز تفاصيلها." }
        if (_state.value.activeTaskCount >= MAX_PENDING_TASKS) {
            _state.update { it.copy(error = "وصلت قائمة المهام إلى الحد الأقصى ($MAX_PENDING_TASKS).") }
            return
        }

        val now = System.currentTimeMillis()
        val taskId = UUID.randomUUID().toString()
        if (attached != null) {
            pendingTaskImages[taskId] = attached
        }
        val displayContent = if (attached != null) "📷 [صورة مرفقة]\n$prompt" else prompt
        val userMessage = ChatMessageItem(MessageRole.USER, displayContent, createdAt = now)
        val task = AssistantTask(
            id = taskId,
            prompt = prompt,
            status = TaskStatus.QUEUED,
            createdAt = now
        )
        val updatedMessages = _state.value.messages + userMessage
        _state.update {
            it.copy(
                messages = updatedMessages,
                tasks = it.tasks + task,
                input = "",
                pendingImageBitmap = null,
                error = null
            )
        }
        viewModelScope.launch {
            if (!isPrivateMode) {
                withContext(Dispatchers.IO) {
                    runCatching { store.save(updatedMessages) }
                    runCatching { taskStore?.upsert(task.toEntity()) }
                }
            }
            processQueue()
        }
    }

    private fun processQueue() {
        if (queueProcessorJob?.isActive == true) return
        queueProcessorJob = viewModelScope.launch {
            queueMutex.withLock {
                while (true) {
                    val next = _state.value.tasks.firstOrNull { it.status == TaskStatus.QUEUED } ?: break
                    val runningTask = next.copy(status = TaskStatus.RUNNING)
                    val taskImage = pendingTaskImages.remove(next.id)
                    _state.update { st ->
                        st.copy(
                            streamingText = "",
                            tasks = st.tasks.map { if (it.id == next.id) runningTask else it }
                        )
                    }
                    if (!isPrivateMode) {
                        withContext(Dispatchers.IO) {
                            runCatching { taskStore?.upsert(runningTask.toEntity()) }
                        }
                    }

                    val historySnapshot = _state.value.messages.map { it.toDomain() }
                    var outcomeTask: AssistantTask = runningTask
                    var assistantReplyMessage: ChatMessageItem? = null

                    val job = launch {
                        try {
                            val reply = engine.reply(
                                history = historySnapshot,
                                prompt = next.prompt,
                                approvalGate = this@AssistantViewModel,
                                image = taskImage
                            ) { delta ->
                                _state.update { st ->
                                    st.copy(streamingText = (st.streamingText + delta).takeLast(20_000))
                                }
                            }
                            assistantReplyMessage = ChatMessageItem(
                                role = MessageRole.ASSISTANT,
                                content = reply.text,
                                agentRole = reply.agentRole,
                                createdAt = System.currentTimeMillis()
                            )
                            outcomeTask = runningTask.copy(
                                status = TaskStatus.SUCCEEDED,
                                answer = reply.text,
                                agentRole = reply.agentRole
                            )
                        } catch (_: CancellationException) {
                            outcomeTask = runningTask.copy(
                                status = TaskStatus.CANCELLED,
                                error = "تم إيقاف المهمة يدويًا."
                            )
                        } catch (error: Exception) {
                            Log.e("AssistantViewModel", "Task failed", error)
                            outcomeTask = runningTask.copy(
                                status = TaskStatus.FAILED,
                                error = error.message?.take(180) ?: "تعذر تنفيذ المهمة."
                            )
                        }
                    }
                    activeTaskJob = job
                    job.join()
                    activeTaskJob = null

                    val replyMsg = assistantReplyMessage
                    val finalMessages = if (replyMsg != null) _state.value.messages + replyMsg else _state.value.messages
                    _state.update { st ->
                        st.copy(
                            streamingText = "",
                            messages = finalMessages,
                            tasks = st.tasks.map { if (it.id == next.id) outcomeTask else it },
                            lastFailedPrompt = if (outcomeTask.status == TaskStatus.FAILED) outcomeTask.prompt else null,
                            error = if (outcomeTask.status == TaskStatus.FAILED) {
                                outcomeTask.error.orEmpty()
                            } else st.error
                        )
                    }
                    if (!isPrivateMode) {
                        withContext(Dispatchers.IO) {
                            runCatching { taskStore?.upsert(outcomeTask.toEntity()) }
                            if (replyMsg != null) {
                                runCatching { store.save(finalMessages) }
                            }
                        }
                        if (outcomeTask.status == TaskStatus.SUCCEEDED && replyMsg != null) {
                            onChatTurnCompleted?.invoke(next.prompt, replyMsg.content)
                        }
                    }
                }
            }
        }
    }

    fun stopActiveTask() {
        pendingDecision?.complete(false)
        activeTaskJob?.cancel()
        _state.update { it.copy(streamingText = "", pendingApproval = null, notice = "تم إيقاف الطلب النشط.") }
    }

    fun cancelQueuedTask(taskId: String) {
        val target = _state.value.tasks.firstOrNull { it.id == taskId && it.status == TaskStatus.QUEUED } ?: return
        pendingTaskImages.remove(taskId)
        val cancelled = target.copy(status = TaskStatus.CANCELLED, error = "أُلغيت من القائمة.")
        _state.update { st ->
            st.copy(tasks = st.tasks.map { if (it.id == taskId) cancelled else it })
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { taskStore?.upsert(cancelled.toEntity()) }
        }
    }

    fun clearFinishedTasks() {
        _state.update { st ->
            st.copy(tasks = st.tasks.filter { it.status == TaskStatus.QUEUED || it.status == TaskStatus.RUNNING })
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { taskStore?.clearFinished() }
        }
    }

    fun clearConversation() {
        if (_state.value.activeTaskCount > 0) {
            _state.update { it.copy(error = "أوقف أو انتظر انتهاء المهام النشطة قبل مسح المحادثة.") }
            return
        }
        pendingTaskImages.clear()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { store.clear() }
                runCatching { taskStore?.clearAll() }
            }
            _state.update {
                it.copy(
                    messages = emptyList(),
                    tasks = emptyList(),
                    error = null,
                    notice = "تم بدء محادثة جديدة."
                )
            }
        }
    }

    /** Completely wipes chats, tasks, agent history, legacy notes table, and any leftover workspace files. */
    fun clearAllStoredData(context: Context, onComplete: () -> Unit = {}) {
        if (_state.value.activeTaskCount > 0) {
            _state.update { it.copy(error = "أوقف المهام النشطة قبل مسح البيانات.") }
            return
        }
        pendingTaskImages.clear()
        val appContext = context.applicationContext
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val db = AppDatabase.get(appContext)
                    db.messages().clear()
                    db.tasks().clearAll()
                    db.notes().clear()
                    db.agents().clearAll()
                    db.generatedApps().clearAll()
                    Firebase.auth.currentUser?.uid?.let { uid ->
                        db.memoryCache().clearAllForUser(uid)
                    }
                }
                runCatching {
                    val legacyWorkspace = File(appContext.filesDir, "assistant_workspace")
                    if (legacyWorkspace.exists()) legacyWorkspace.deleteRecursively()
                }
                runCatching { AgentStore(appContext).clearAll() }
            }
            _state.update {
                it.copy(
                    messages = emptyList(),
                    tasks = emptyList(),
                    error = null,
                    notice = "تم مسح جميع البيانات المحفوظة من التطبيق."
                )
            }
            onComplete()
        }
    }

    // ---- Cloud Settings & Test ----

    fun updateCloudSettings(settings: CloudSettings) {
        val cleaned = settings.copy(
            baseUrl = settings.baseUrl.trim().trimEnd('/'),
            model = settings.model.trim(),
            searchApiKey = settings.searchApiKey.trim()
        )
        if (cleaned.enabled && !cleaned.baseUrl.startsWith("https://", ignoreCase = true)) {
            _state.update { it.copy(error = "عنوان API يجب أن يبدأ بـ https:// لحماية مفاتيحك.") }
            return
        }
        runCatching { settingsStore.save(cleaned) }
            .onSuccess {
                val online = runCatching { networkStatus?.isInternetAvailable() ?: false }.getOrDefault(false)
                _state.update {
                    it.copy(
                        cloudSettings = cleaned,
                        isOnline = online,
                        status = buildStatusLabel(cleaned, online),
                        connectionTest = ConnectionTestState(),
                        notice = "تم حفظ الإعدادات بشكل مشفّر.",
                        error = null
                    )
                }
            }
            .onFailure {
                _state.update { it.copy(error = "تعذر حفظ إعدادات المزود.") }
            }
    }

    fun testCloudConnection(draft: CloudSettings) {
        val cleaned = draft.copy(
            baseUrl = draft.baseUrl.trim().trimEnd('/'),
            model = draft.model.trim(),
            searchApiKey = draft.searchApiKey.trim()
        )
        _state.update { it.copy(connectionTest = ConnectionTestState(testing = true)) }
        viewModelScope.launch {
            runCatching { OpenAiCompatibleProvider(cleaned).testConnection() }
                .onSuccess { msg ->
                    _state.update {
                        it.copy(connectionTest = ConnectionTestState(testing = false, success = true, message = msg))
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            connectionTest = ConnectionTestState(
                                testing = false,
                                success = false,
                                message = err.message?.take(160) ?: "تعذر الاتصال بالمزود."
                            )
                        )
                    }
                }
        }
    }

    // ---- Phone Controls ----

    fun refreshDeviceInfo() {
        val dt = deviceTools ?: return
        viewModelScope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                runCatching { dt.phoneController.readSnapshot() }.getOrDefault(PhoneStatusSnapshot())
            }
            val online = runCatching { networkStatus?.isInternetAvailable() ?: false }.getOrDefault(false)
            _state.update {
                it.copy(
                    phoneSnapshot = snapshot,
                    isOnline = online,
                    status = buildStatusLabel(it.cloudSettings, online)
                )
            }
        }
    }

    fun getDefaultAssistantIntent(): Intent? = deviceTools?.phoneController?.createDefaultAssistantIntent()

    fun setFlashlight(enabled: Boolean) {
        val dt = deviceTools ?: return
        val (ok, msg) = dt.phoneController.setFlashlight(enabled)
        _state.update {
            it.copy(
                flashlightOn = if (ok) enabled else it.flashlightOn,
                notice = if (ok) msg else null,
                error = if (!ok) msg else null
            )
        }
    }

    fun adjustVolume(streamKey: String, action: String) {
        val dt = deviceTools ?: return
        val (ok, msg) = dt.phoneController.adjustVolume(streamKey, action)
        _state.update {
            it.copy(
                notice = if (ok) msg else null,
                error = if (!ok) msg else null
            )
        }
        refreshDeviceInfo()
    }

    fun openSystemSettings(target: String) {
        val dt = deviceTools ?: return
        val (ok, msg) = dt.phoneController.openSystemSettings(target)
        _state.update {
            it.copy(
                notice = if (ok) msg else null,
                error = if (!ok) msg else null
            )
        }
    }

    fun openSystemApp(appKey: String) {
        val dt = deviceTools ?: return
        val (ok, msg) = dt.phoneController.openSystemApp(appKey)
        _state.update {
            it.copy(
                notice = if (ok) msg else null,
                error = if (!ok) msg else null
            )
        }
    }

    fun setRingerMode(mode: Int) {
        val dt = deviceTools ?: return
        val (ok, msg) = dt.phoneController.setRingerMode(mode)
        _state.update {
            it.copy(
                notice = if (ok) msg else null,
                error = if (!ok) msg else null
            )
        }
        refreshDeviceInfo()
    }

    fun runQuickPhoneCommand(context: Context, command: String) {
        val result = MasterCommandProcessor(context.applicationContext)
            .tryHandleLocalPhoneCommand(command, allowLoosePlaceMatch = true)
        if (result != null) {
            _state.update {
                it.copy(
                    notice = if (result.succeeded) result.spokenReply else null,
                    error = if (!result.succeeded) result.spokenReply else null
                )
            }
            refreshDeviceInfo()
        }
    }

    fun retryLastFailedPrompt() {
        val failed = _state.value.lastFailedPrompt ?: return
        _state.update { it.copy(lastFailedPrompt = null, error = null) }
        sendQuickPrompt(failed)
    }

    override fun onCleared() {
        pendingTaskImages.clear()
        deviceTools?.phoneController?.unregisterTorchCallback(torchCallback)
        torchCallback = null
        super.onCleared()
    }

    private fun TaskEntity.toModel(): AssistantTask = AssistantTask(
        id = id,
        prompt = prompt,
        status = runCatching { TaskStatus.valueOf(status) }.getOrDefault(TaskStatus.FAILED),
        answer = answer,
        error = error,
        agentRole = agentRole,
        createdAt = createdAt
    )

    private fun AssistantTask.toEntity(): TaskEntity = TaskEntity(
        id = id,
        prompt = prompt,
        status = status.name,
        answer = answer,
        error = error,
        agentRole = agentRole,
        createdAt = createdAt
    )

    companion object {
        private const val MAX_PENDING_TASKS = 20
        private const val APPROVAL_TIMEOUT_MS = 120_000L
    }
}

class AssistantViewModelFactory(context: Context) : ViewModelProvider.Factory {
    private val appContext = context.applicationContext

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AssistantViewModel::class.java)) {
            val secureStore = SecureSettingsStore(appContext)
            val taskStore = TaskStore(appContext)
            val network = NetworkStatus(appContext)
            val webSearch = WebSearchClient({ runCatching { secureStore.load().searchApiKey }.getOrDefault("") })
            val deviceTools = DeviceToolRuntime(appContext)
            val masterCommands = MasterCommandProcessor(appContext)
            val engine = AssistantEngine(
                settingsStore = secureStore,
                networkStatus = network,
                deviceTools = deviceTools,
                webSearchClient = webSearch,
                phoneCommandHandler = { prompt ->
                    masterCommands.tryHandleLocalPhoneCommand(prompt, allowLoosePlaceMatch = false)?.let { result ->
                        AssistantReply(
                            text = result.spokenReply,
                            agentRole = "أمر هاتف مباشر"
                        )
                    }
                }
            )
            return AssistantViewModel(
                store = ChatStore(appContext),
                engine = engine,
                settingsStore = secureStore,
                taskStore = taskStore,
                deviceTools = deviceTools,
                networkStatus = network
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
