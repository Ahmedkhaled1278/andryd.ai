        package ai.androidassistant.core.models
        data class ModelProfile(
    val id: String,
    val displayName: String,
    val location: ModelLocation
)
enum class ModelLocation { LOCAL, CLOUD }
