package ai.androidassistant.core.security

import org.junit.Assert.assertEquals
import org.junit.Test

class PermissionPolicyTest {
    private val policy = PermissionPolicy()

    @Test fun readOnlyOperationIsAllowed() {
        assertEquals(Decision.ALLOW, policy.evaluate(Operation("read_status", RiskLevel.READ_ONLY)))
    }

    @Test fun sensitiveOperationRequiresConfirmation() {
        assertEquals(Decision.REQUIRE_CONFIRMATION, policy.evaluate(Operation("send_message", RiskLevel.SENSITIVE)))
    }

    @Test fun prohibitedOperationIsDenied() {
        assertEquals(Decision.DENY, policy.evaluate(Operation("bypass_security", RiskLevel.PROHIBITED)))
    }
}
