        package ai.androidassistant.core.security
        enum class RiskLevel { READ_ONLY, LOW, SENSITIVE, PROHIBITED }
enum class Decision { ALLOW, REQUIRE_CONFIRMATION, DENY }

data class Operation(val name: String, val risk: RiskLevel)

class PermissionPolicy {
    fun evaluate(operation: Operation): Decision = when (operation.risk) {
        RiskLevel.READ_ONLY, RiskLevel.LOW -> Decision.ALLOW
        RiskLevel.SENSITIVE -> Decision.REQUIRE_CONFIRMATION
        RiskLevel.PROHIBITED -> Decision.DENY
    }
}
