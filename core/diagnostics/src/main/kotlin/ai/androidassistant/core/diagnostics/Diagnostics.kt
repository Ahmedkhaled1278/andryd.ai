        package ai.androidassistant.core.diagnostics
        enum class ComponentState { READY, DEGRADED, UNAVAILABLE }
data class ComponentHealth(val component: String, val state: ComponentState, val detail: String)
