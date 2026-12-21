package ai.androidassistant.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppearanceMode(val label: String) {
    SYSTEM("النظام"),
    LIGHT("فاتح"),
    DARK("داكن")
}

enum class TextScaleOption(val label: String, val scale: Float) {
    COMPACT("صغير", 0.92f),
    NORMAL("عادي", 1.0f),
    LARGE("كبير", 1.12f),
    XLARGE("أكبر", 1.22f);

    companion object {
        fun fromScale(value: Float): TextScaleOption =
            entries.minByOrNull { kotlin.math.abs(it.scale - value) } ?: NORMAL
    }
}

enum class AppFontOption(val label: String, val tagline: String) {
    READEX_PRO("Readex Pro", "قراءة هادئة وحديثة"),
    IBM_PLEX_ARABIC("IBM Plex", "واضح ودقيق للمحادثات"),
    ALEXANDRIA("Alexandria", "هندسي عصري وأنيق"),
    CAIRO("Cairo", "بارز وحيوي للواجهات")
}

data class AppearanceSettings(
    val mode: AppearanceMode = AppearanceMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val spatialDepthEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val textScale: Float = 1.0f,
    val fontOption: AppFontOption = AppFontOption.READEX_PRO,
    val autoReadReplies: Boolean = false,
    val showQuickSuggestions: Boolean = true
)

/**
 * Lightweight local storage for non-sensitive UI, spatial 3D depth, typography, accessibility, and UX preferences.
 */
class AppearancePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppearanceSettings> = _settings.asStateFlow()

    private fun read(): AppearanceSettings {
        val rawMode = prefs.getString(KEY_MODE, AppearanceMode.SYSTEM.name)
        val mode = runCatching { AppearanceMode.valueOf(rawMode ?: "") }.getOrDefault(AppearanceMode.SYSTEM)
        val rawFont = prefs.getString(KEY_FONT_OPTION, AppFontOption.READEX_PRO.name)
        val font = runCatching { AppFontOption.valueOf(rawFont ?: "") }.getOrDefault(AppFontOption.READEX_PRO)
        return AppearanceSettings(
            mode = mode,
            dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, false),
            spatialDepthEnabled = prefs.getBoolean(KEY_SPATIAL_DEPTH, true),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
            textScale = prefs.getFloat(KEY_TEXT_SCALE, 1.0f).coerceIn(0.85f, 1.3f),
            fontOption = font,
            autoReadReplies = prefs.getBoolean(KEY_AUTO_READ, false),
            showQuickSuggestions = prefs.getBoolean(KEY_QUICK_SUGGESTIONS, true)
        )
    }

    fun setMode(mode: AppearanceMode) {
        prefs.edit().putString(KEY_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(mode = mode)
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
        _settings.value = _settings.value.copy(dynamicColor = enabled)
    }

    fun setSpatialDepthEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SPATIAL_DEPTH, enabled).apply()
        _settings.value = _settings.value.copy(spatialDepthEnabled = enabled)
    }

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
        _settings.value = _settings.value.copy(hapticsEnabled = enabled)
    }

    fun setTextScale(scale: Float) {
        val clamped = scale.coerceIn(0.85f, 1.3f)
        prefs.edit().putFloat(KEY_TEXT_SCALE, clamped).apply()
        _settings.value = _settings.value.copy(textScale = clamped)
    }

    fun setFontOption(font: AppFontOption) {
        prefs.edit().putString(KEY_FONT_OPTION, font.name).apply()
        _settings.value = _settings.value.copy(fontOption = font)
    }

    fun setAutoReadReplies(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_READ, enabled).apply()
        _settings.value = _settings.value.copy(autoReadReplies = enabled)
    }

    fun setShowQuickSuggestions(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_QUICK_SUGGESTIONS, enabled).apply()
        _settings.value = _settings.value.copy(showQuickSuggestions = enabled)
    }

    fun resetToDefaults() {
        prefs.edit().clear().apply()
        _settings.value = AppearanceSettings()
    }

    private companion object {
        const val PREFS_NAME = "android_ai_appearance"
        const val KEY_MODE = "appearance_mode"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
        const val KEY_SPATIAL_DEPTH = "spatial_depth_enabled"
        const val KEY_HAPTICS = "haptics_enabled"
        const val KEY_TEXT_SCALE = "text_scale"
        const val KEY_FONT_OPTION = "font_option"
        const val KEY_AUTO_READ = "auto_read_replies"
        const val KEY_QUICK_SUGGESTIONS = "show_quick_suggestions"
    }
}
