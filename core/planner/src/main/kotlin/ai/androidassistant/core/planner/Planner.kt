        package ai.androidassistant.core.planner
        data class PlannedStep(val id: String, val description: String, val toolId: String?)
data class ExecutionPlan(val steps: List<PlannedStep>)
