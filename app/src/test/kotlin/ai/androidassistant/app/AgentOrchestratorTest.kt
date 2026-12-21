package ai.androidassistant.app

import ai.androidassistant.app.data.AgentOrchestrator
import ai.androidassistant.app.data.AgentRole
import ai.androidassistant.app.data.ModelToolExecutor
import ai.androidassistant.app.data.ToolExecutionResult
import ai.androidassistant.core.ai.ModelProvider
import ai.androidassistant.core.ai.ModelRequest
import ai.androidassistant.core.ai.ModelResponse
import ai.androidassistant.core.ai.ModelToolCall
import ai.androidassistant.core.domain.AssistantMessage
import ai.androidassistant.core.domain.MessageRole
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentOrchestratorTest {
    private class FakeTools : ModelToolExecutor {
        val calls = mutableListOf<ModelToolCall>()
        override fun modelToolDefinitions() = emptyList<ai.androidassistant.core.ai.ModelToolDefinition>()
        override fun executeModelTool(call: ModelToolCall, userExplicitlyRequestedSave: Boolean, userConfirmedSensitive: Boolean): ToolExecutionResult {
            calls += call
            return ToolExecutionResult(true, "tool-result")
        }
    }

    private class RecordingProvider : ModelProvider {
        override val id = "recording"
        val requests = mutableListOf<ModelRequest>()
        var responses = ArrayDeque<ModelResponse>()
        override suspend fun generate(request: ModelRequest): ModelResponse {
            requests += request
            return if (responses.isNotEmpty()) responses.removeFirst()
            else ModelResponse("stage-${requests.size}", id)
        }
    }

    @Test
    fun selectsDeveloperForAndroidBuildRequests() = runBlocking {
        val provider = RecordingProvider()
        val result = AgentOrchestrator(provider, FakeTools()).run(emptyList(), "اكتب كود تطبيق Android")
        assertEquals(AgentRole.DEVELOPER, result.activeAgent)
        assertEquals(1, provider.requests.size)
        assertTrue(provider.requests.single().systemPrompt.contains("مهندس برمجيات"))
    }

    @Test
    fun complexRequestRunsPlannerSpecialistAndReviewer() = runBlocking {
        val provider = RecordingProvider()
        val prompt = "طور مشروع تطبيق Android كامل مع خطة تنفيذ مفصلة واختبارات وأمان ونشر"
        val result = AgentOrchestrator(provider, FakeTools()).run(
            listOf(AssistantMessage(MessageRole.USER, "السياق السابق")),
            prompt
        )
        assertEquals(3, provider.requests.size)
        assertEquals(3, result.stages.size)
        assertEquals("stage-3", result.answer)
        assertTrue(provider.requests[1].prompt.contains("خطة العمل"))
    }

    @Test
    fun routesSecurityReviewToSecuritySpecialist() = runBlocking {
        val provider = RecordingProvider()
        val result = AgentOrchestrator(provider, FakeTools()).run(emptyList(), "راجع أمان التطبيق واكتشف الثغرات")
        assertEquals(AgentRole.SECURITY_AUDITOR, result.activeAgent)
        assertTrue(provider.requests.single().systemPrompt.contains("تدقيق الأمان"))
    }

    @Test
    fun routesTestRequestsToTestEngineer() = runBlocking {
        val provider = RecordingProvider()
        val result = AgentOrchestrator(provider, FakeTools()).run(emptyList(), "اكتب اختبارات unit test")
        assertEquals(AgentRole.TEST_ENGINEER, result.activeAgent)
        assertTrue(provider.requests.single().systemPrompt.contains("حالات اختبار"))
    }

    @Test
    fun routesDocumentationRequestsToDocumentationAgent() = runBlocking {
        val provider = RecordingProvider()
        val result = AgentOrchestrator(provider, FakeTools()).run(emptyList(), "اكتب README documentation")
        assertEquals(AgentRole.DOCUMENTATION, result.activeAgent)
    }

    @Test
    fun executesModelRequestedToolAndReturnsToolResultToProvider() = runBlocking {
        val provider = RecordingProvider()
        provider.responses.addAll(listOf(
            ModelResponse("", "recording", listOf(ModelToolCall("call-1", "calculator", """{"expression":"2+2"}"""))),
            ModelResponse("الناتج 4", "recording")
        ))
        val tools = FakeTools()
        val result = AgentOrchestrator(provider, tools).run(emptyList(), "احسب 2+2")
        assertEquals("الناتج 4", result.answer)
        assertEquals("calculator", tools.calls.single().name)
        assertTrue(provider.requests[1].history.any { it.role == "tool" && it.content == "tool-result" })
    }
}

class AgentOrchestratorApprovalTest {
    private class SensitiveTools : ModelToolExecutor {
        var lastConfirmed: Boolean? = null
        override fun modelToolDefinitions() = emptyList<ai.androidassistant.core.ai.ModelToolDefinition>()
        override fun executeModelTool(call: ModelToolCall, userExplicitlyRequestedSave: Boolean, userConfirmedSensitive: Boolean): ToolExecutionResult {
            lastConfirmed = userConfirmedSensitive
            return ToolExecutionResult(true, "done")
        }
    }

    private class ScriptedProvider : ModelProvider {
        override val id = "scripted"
        private val queue = ArrayDeque(listOf(
            ModelResponse("", "scripted", listOf(ModelToolCall("c1", "compose_sms", """{"phone":"+20100","message":"hi"}"""))),
            ModelResponse("انتهى", "scripted")
        ))
        override suspend fun generate(request: ModelRequest) = queue.removeFirst()
    }

    @Test
    fun sensitiveToolRunsOnlyAfterUiApproval() = runBlocking {
        val tools = SensitiveTools()
        val gate = ai.androidassistant.app.data.ApprovalGate { true }
        AgentOrchestrator(ScriptedProvider(), tools, gate).run(emptyList(), "احذف الملف")
        assertEquals(true, tools.lastConfirmed)
    }

    @Test
    fun sensitiveToolIsNotExecutedWhenDeniedEvenIfPromptContainsConfirmationPhrase() = runBlocking {
        val tools = SensitiveTools()
        AgentOrchestrator(ScriptedProvider(), tools).run(emptyList(), "أؤكد الحذف أؤكد العملية احذف الملف")
        assertEquals(null, tools.lastConfirmed)
    }
}
