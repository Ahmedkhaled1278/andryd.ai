package ai.androidassistant.app.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import ai.androidassistant.app.data.AgentRunRecord
import ai.androidassistant.app.data.AgentRunStatus
import ai.androidassistant.app.data.AgentStepRecord
import ai.androidassistant.app.data.AgentStepStatus
import ai.androidassistant.app.data.AgentStore
import ai.androidassistant.app.data.ApprovalGate
import ai.androidassistant.app.data.ApprovalRequest
import ai.androidassistant.app.data.CompositeToolExecutor
import ai.androidassistant.app.data.DeviceToolRuntime
import ai.androidassistant.app.data.GeminiAgentOrchestrator
import ai.androidassistant.app.data.SecureSettingsStore
import ai.androidassistant.app.data.WebSearchClient
import ai.androidassistant.app.data.WebSearchToolExecutor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

private const val TAG = "AgentViewModel"
private const val AGENT_APPROVAL_TIMEOUT_MS = 120_000L

data class AgentUiState(
    val goalInput: String = "",
    val activeRun: AgentRunRecord? = null,
    val streamingSummary: String = "",
    val history: List<AgentRunRecord> = emptyList(),
    val pendingApproval: ApprovalRequest? = null,
    val isRunning: Boolean = false,
    val error: String? = null,
    val completedRunEvent: AgentRunRecord? = null
)

class AgentViewModel(
    private val agentStore: AgentStore,
    private val orchestrator: GeminiAgentOrchestrator,
    private val onNotesChanged: (() -> Unit)? = null
) : ViewModel(), ApprovalGate {
    private val _state = MutableStateFlow(AgentUiState())
    val state: StateFlow<AgentUiState> = _state.asStateFlow()

    private var activeJob: Job? = null
    private var pendingDecision: CompletableDeferred<Boolean>? = null

    init {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { runCatching { agentStore.loadRuns() }.getOrDefault(emptyList()) }
            val reconciled = saved.map { run ->
                if (run.status == AgentRunStatus.PLANNING ||
                    run.status == AgentRunStatus.EXECUTING ||
                    run.status == AgentRunStatus.SYNTHESIZING
                ) {
                    val fixed = run.copy(
                        status = AgentRunStatus.CANCELLED,
                        error = "توقفت الجلسة عند إغلاق التطبيق.",
                        finishedAt = System.currentTimeMillis()
                    )
                    withContext(Dispatchers.IO) { runCatching { agentStore.saveRun(fixed) } }
                    fixed
                } else run
            }
            _state.update { it.copy(history = reconciled) }
        }
    }

    override suspend fun request(request: ApprovalRequest): Boolean {
        val decision = CompletableDeferred<Boolean>()
        pendingDecision = decision
        _state.update { it.copy(pendingApproval = request) }
        val result = withTimeoutOrNull(AGENT_APPROVAL_TIMEOUT_MS) { decision.await() } ?: false
        _state.update { it.copy(pendingApproval = null) }
        pendingDecision = null
        return result
    }

    fun resolveApproval(approved: Boolean) {
        pendingDecision?.complete(approved)
    }

    fun onGoalChanged(value: String) {
        _state.update { it.copy(goalInput = value, error = null) }
    }

    fun setContextProvider(provider: (String) -> String) {
        orchestrator.contextProvider = provider
    }

    fun launchGoal(presetGoal: String? = null) {
        if (_state.value.isRunning) return
        val goal = (presetGoal ?: _state.value.goalInput).trim()
        if (goal.isEmpty()) return

        val runId = UUID.randomUUID().toString()
        val initialRun = AgentRunRecord(
            id = runId,
            goal = goal,
            status = AgentRunStatus.PLANNING,
            createdAt = System.currentTimeMillis()
        )
        _state.update {
            it.copy(
                goalInput = "",
                activeRun = initialRun,
                streamingSummary = "",
                isRunning = true,
                error = null
            )
        }

        activeJob = viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { agentStore.saveRun(initialRun) } }
            try {
                val (summary, modelUsed) = orchestrator.run(
                    runId = runId,
                    goal = goal,
                    onStatusChanged = { status, model ->
                        val updated = _state.value.activeRun?.copy(status = status, modelUsed = model) ?: return@run
                        _state.update { it.copy(activeRun = updated) }
                        withContext(Dispatchers.IO) { runCatching { agentStore.saveRun(updated) } }
                    },
                    onPlanReady = { steps ->
                        val updated = _state.value.activeRun?.copy(steps = steps) ?: return@run
                        _state.update { it.copy(activeRun = updated) }
                        withContext(Dispatchers.IO) { runCatching { agentStore.saveRun(updated) } }
                    },
                    onStepUpdated = { step ->
                        val current = _state.value.activeRun ?: return@run
                        val newSteps = current.steps.map { if (it.id == step.id) step else it }
                        val updated = current.copy(steps = newSteps)
                        _state.update { it.copy(activeRun = updated) }
                        withContext(Dispatchers.IO) { runCatching { agentStore.saveStep(step) } }
                    },
                    onSummaryDelta = { delta ->
                        _state.update { it.copy(streamingSummary = (it.streamingSummary + delta).takeLast(24_000)) }
                    }
                )

                val finished = _state.value.activeRun?.copy(
                    status = AgentRunStatus.COMPLETED,
                    modelUsed = modelUsed,
                    summary = summary,
                    finishedAt = System.currentTimeMillis()
                )
                if (finished != null) {
                    withContext(Dispatchers.IO) { runCatching { agentStore.saveRun(finished) } }
                    _state.update { st ->
                        st.copy(
                            activeRun = finished,
                            streamingSummary = "",
                            isRunning = false,
                            history = listOf(finished) + st.history.filterNot { it.id == finished.id },
                            completedRunEvent = finished
                        )
                    }
                }
                onNotesChanged?.invoke()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Agent run timed out", e)
                failRun("انتهت مهلة الاتصال بنموذج Gemini. يرجى المحاولة مرة أخرى.")
            } catch (e: CancellationException) {
                cancelRunRecord()
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Agent run failed", e)
                val msg = e.localizedMessage?.take(220) ?: "تعذر تشغيل الوكيل عبر Gemini."
                failRun(msg)
            } finally {
                activeJob = null
            }
        }
    }

    fun stopActiveRun() {
        pendingDecision?.complete(false)
        activeJob?.cancel()
        cancelRunRecord()
    }

    fun selectHistoryRun(run: AgentRunRecord) {
        if (_state.value.isRunning) return
        _state.update { it.copy(activeRun = run, streamingSummary = "", error = run.error) }
    }

    fun clearCurrentRun() {
        if (_state.value.isRunning) return
        _state.update { it.copy(activeRun = null, streamingSummary = "", error = null) }
    }

    fun consumeCompletedRun() {
        _state.update { it.copy(completedRunEvent = null) }
    }

    fun deleteHistoryRun(runId: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { agentStore.deleteRun(runId) } }
            _state.update { st ->
                st.copy(
                    history = st.history.filterNot { it.id == runId },
                    activeRun = if (st.activeRun?.id == runId) null else st.activeRun
                )
            }
        }
    }

    fun clearHistory() {
        if (_state.value.isRunning) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { agentStore.clearAll() } }
            _state.update { it.copy(history = emptyList(), activeRun = null, error = null) }
        }
    }

    private fun failRun(message: String) {
        val current = _state.value.activeRun
        val failed = current?.copy(
            status = AgentRunStatus.FAILED,
            error = message,
            finishedAt = System.currentTimeMillis(),
            steps = current.steps.map { step ->
                if (step.status == AgentStepStatus.RUNNING || step.status == AgentStepStatus.AWAITING_APPROVAL) {
                    step.copy(status = AgentStepStatus.FAILED, output = message)
                } else step
            }
        )
        _state.update { st ->
            st.copy(
                activeRun = failed,
                streamingSummary = "",
                isRunning = false,
                pendingApproval = null,
                error = message,
                history = if (failed != null) listOf(failed) + st.history.filterNot { it.id == failed.id } else st.history
            )
        }
        if (failed != null) {
            viewModelScope.launch(Dispatchers.IO) { runCatching { agentStore.saveRun(failed) } }
        }
    }

    private fun cancelRunRecord() {
        val current = _state.value.activeRun
        val cancelled = current?.copy(
            status = AgentRunStatus.CANCELLED,
            error = "تم إيقاف الجلسة يدويًا.",
            finishedAt = System.currentTimeMillis(),
            steps = current.steps.map { step ->
                if (step.status == AgentStepStatus.RUNNING || step.status == AgentStepStatus.AWAITING_APPROVAL) {
                    step.copy(status = AgentStepStatus.DENIED, output = "تم الإيقاف يدويًا.")
                } else step
            }
        )
        _state.update { st ->
            st.copy(
                activeRun = cancelled,
                streamingSummary = "",
                isRunning = false,
                pendingApproval = null,
                history = if (cancelled != null) listOf(cancelled) + st.history.filterNot { it.id == cancelled.id } else st.history
            )
        }
        if (cancelled != null) {
            viewModelScope.launch(Dispatchers.IO) { runCatching { agentStore.saveRun(cancelled) } }
        }
    }
}

class AgentViewModelFactory(context: Context) : ViewModelProvider.Factory {
    private val appContext = context.applicationContext

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AgentViewModel::class.java)) {
            val secureStore = SecureSettingsStore(appContext)
            val webSearch = WebSearchClient({ runCatching { secureStore.load().searchApiKey }.getOrDefault("") })
            val deviceTools = DeviceToolRuntime(appContext)
            val composite = CompositeToolExecutor(listOf(deviceTools, WebSearchToolExecutor(webSearch)))
            val agentStore = AgentStore(appContext)

            // Late-bound gate reference so the orchestrator routes sensitive approvals directly to the ViewModel.
            var gateRef: ApprovalGate? = null
            val delegatingGate = ApprovalGate { req -> gateRef?.request(req) ?: false }
            val orchestrator = GeminiAgentOrchestrator(
                toolExecutor = composite,
                approvalGate = delegatingGate,
                autoExecuteSafeProvider = { runCatching { secureStore.load().autoExecuteSafeTools }.getOrDefault(true) }
            )
            val vm = AgentViewModel(agentStore, orchestrator)
            gateRef = vm
            return vm as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
