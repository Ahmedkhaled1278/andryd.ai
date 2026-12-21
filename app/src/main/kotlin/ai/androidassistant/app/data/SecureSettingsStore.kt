package ai.androidassistant.app.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Stores provider credentials encrypted with an Android Keystore-backed key.
 */
class SecureSettingsStore(context: Context) {
    private val preferences = EncryptedSharedPreferences.create(
        context,
        "android_ai_secure_settings",
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun load(): CloudSettings = CloudSettings(
        baseUrl = preferences.getString(KEY_BASE_URL, "https://api.openai.com/v1").orEmpty(),
        model = preferences.getString(KEY_MODEL, "gpt-4o-mini").orEmpty(),
        apiKey = preferences.getString(KEY_API_KEY, "").orEmpty(),
        enabled = preferences.getBoolean(KEY_ENABLED, false),
        searchApiKey = preferences.getString(KEY_SEARCH_KEY, "").orEmpty(),
        builtInGeminiEnabled = preferences.getBoolean(KEY_GEMINI_ENABLED, true),
        autoExecuteSafeTools = preferences.getBoolean(KEY_AUTO_EXECUTE_SAFE, true)
    )

    fun save(settings: CloudSettings) {
        preferences.edit()
            .putString(KEY_BASE_URL, settings.baseUrl.trim().trimEnd('/'))
            .putString(KEY_MODEL, settings.model.trim())
            .putString(KEY_API_KEY, settings.apiKey)
            .putBoolean(KEY_ENABLED, settings.enabled)
            .putString(KEY_SEARCH_KEY, settings.searchApiKey.trim())
            .putBoolean(KEY_GEMINI_ENABLED, settings.builtInGeminiEnabled)
            .putBoolean(KEY_AUTO_EXECUTE_SAFE, settings.autoExecuteSafeTools)
            .apply()
    }

    fun clearKey() {
        preferences.edit().remove(KEY_API_KEY).apply()
    }

    private companion object {
        const val KEY_BASE_URL = "base_url"
        const val KEY_MODEL = "model"
        const val KEY_API_KEY = "api_key"
        const val KEY_ENABLED = "enabled"
        const val KEY_SEARCH_KEY = "search_api_key"
        const val KEY_GEMINI_ENABLED = "built_in_gemini_enabled"
        const val KEY_AUTO_EXECUTE_SAFE = "auto_execute_safe_tools"
    }
}
