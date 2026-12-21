package ai.androidassistant.app.data

import android.content.Context

enum class AgentRunStatus {
    PLANNING,
    EXECUTING,
    SYNTHESIZING,
    COMPLETED,
    FAILED,
    CANCELLED
}

enum class AgentStepStatus {
    PENDING,
    AWAITING_APPROVAL,
    RUNNING,
    COMPLETED,
    DENIED,
    FAILED
}

data class AgentStepRecord(
    val id: String,
    val runId: String,
    val stepIndex: Int,
    val title: String,
    val detail: String,
    val toolName: String? = null,
    val toolArgumentsJson: String? = null,
    val requiresApproval: Boolean = false,
    val status: AgentStepStatus = AgentStepStatus.PENDING,
    val output: String? = null
)

data class AgentRunRecord(
    val id: String,
    val goal: String,
    val status: AgentRunStatus = AgentRunStatus.PLANNING,
    val modelUsed: String? = null,
    val summary: String? = null,
    val error: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null,
    val steps: List<AgentStepRecord> = emptyList()
)

/** Durable Room-backed store for autonomous Gemini agent runs and step timelines. */
class AgentStore(context: Context) {
    private val dao = AppDatabase.get(context).agents()

    suspend fun loadRuns(): List<AgentRunRecord> = dao.allRuns().map { run ->
        val steps = dao.stepsForRun(run.id).map { it.toRecord() }
        run.toRecord(steps)
    }

    suspend fun saveRun(run: AgentRunRecord) {
        dao.upsertRun(run.toEntity())
        if (run.steps.isNotEmpty()) {
            dao.upsertSteps(run.steps.map { it.toEntity() })
        }
    }

    suspend fun saveStep(step: AgentStepRecord) {
        dao.upsertStep(step.toEntity())
    }

    suspend fun deleteRun(runId: String) {
        dao.deleteRun(runId)
    }

    suspend fun clearAll() {
        dao.clearAll()
    }

    private fun AgentRunEntity.toRecord(steps: List<AgentStepRecord>) = AgentRunRecord(
        id = id,
        goal = goal,
        status = runCatching { AgentRunStatus.valueOf(status) }.getOrDefault(AgentRunStatus.FAILED),
        modelUsed = modelUsed,
        summary = summary,
        error = error,
        createdAt = createdAt,
        finishedAt = finishedAt,
        steps = steps
    )

    private fun AgentRunRecord.toEntity() = AgentRunEntity(
        id = id,
        goal = goal,
        status = status.name,
        modelUsed = modelUsed,
        summary = summary,
        error = error,
        createdAt = createdAt,
        finishedAt = finishedAt
    )

    private fun AgentStepEntity.toRecord() = AgentStepRecord(
        id = id,
        runId = runId,
        stepIndex = stepIndex,
        title = title,
        detail = detail,
        toolName = toolName,
        toolArgumentsJson = toolArgumentsJson,
        requiresApproval = requiresApproval,
        status = runCatching { AgentStepStatus.valueOf(status) }.getOrDefault(AgentStepStatus.FAILED),
        output = output
    )

    private fun AgentStepRecord.toEntity() = AgentStepEntity(
        id = id,
        runId = runId,
        stepIndex = stepIndex,
        title = title,
        detail = detail,
        toolName = toolName,
        toolArgumentsJson = toolArgumentsJson,
        requiresApproval = requiresApproval,
        status = status.name,
        output = output
    )
}
