package ai.androidassistant.app.data

data class CloudSettings(
    val baseUrl: String = "https://api.openai.com/v1",
    val model: String = "gpt-4o-mini",
    val apiKey: String = "",
    val enabled: Boolean = false,
    /** Optional Brave Search API subscription token. Empty = web search tool is not offered. */
    val searchApiKey: String = "",
    /** Uses built-in Gemini via Firebase AI Logic (no API key needed) in Chat when no custom OpenAI provider is active. */
    val builtInGeminiEnabled: Boolean = true,
    /** Runs safe reversible everyday commands directly without approval popups; destructive/comms/fetch tools still require approval. */
    val autoExecuteSafeTools: Boolean = true
)
