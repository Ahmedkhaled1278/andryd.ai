package ai.androidassistant.app.data

/** A sensitive tool call that needs an explicit, trusted decision from the person using the app. */
data class ApprovalRequest(
    val id: String,
    val toolName: String,
    val title: String,
    val details: String
)

/**
 * Trusted approval channel. Implementations must show the request in the real UI;
 * text typed in a prompt (or produced by a model) is never an approval.
 */
fun interface ApprovalGate {
    suspend fun request(request: ApprovalRequest): Boolean
}

/** Default gate: refuses everything. Used when no UI is attached (tests, background paths). */
object DenyAllGate : ApprovalGate {
    override suspend fun request(request: ApprovalRequest): Boolean = false
}

/**
 * Tools that read untrusted external web pages or prepare external communications
 * (calls, SMS, email). These ALWAYS require explicit UI approval.
 */
val ALWAYS_CONFIRM_TOOLS: Set<String> = setOf(
    "fetch_url", "dial_number", "compose_sms", "compose_email"
)

/**
 * Reversible everyday device/utility actions that can run immediately when the user enables
 * automatic execution in Settings; otherwise they prompt for UI approval like sensitive tools.
 */
val SAFE_AUTO_TOOLS: Set<String> = setOf(
    "set_timer", "set_alarm", "create_calendar_event", "open_url", "share_text",
    "clipboard_write", "web_page_search_hint", "open_system_settings", "adjust_volume",
    "toggle_flashlight", "open_maps", "open_system_app"
)

/** Union of all tools guarded by the approval gate policy. */
val SENSITIVE_TOOLS: Set<String> = ALWAYS_CONFIRM_TOOLS + SAFE_AUTO_TOOLS

/**
 * Returns true if [toolName] must pause and request explicit UI confirmation under the current setting.
 * External-comms and network-read tools in [ALWAYS_CONFIRM_TOOLS] always return true.
 */
fun requiresUiApproval(
    toolName: String,
    autoExecuteSafe: Boolean,
    @Suppress("UNUSED_PARAMETER") explicitSave: Boolean = false
): Boolean = when {
    toolName in ALWAYS_CONFIRM_TOOLS -> true
    toolName in SAFE_AUTO_TOOLS -> !autoExecuteSafe
    else -> false
}

fun describeToolCall(toolName: String, argumentsJson: String): Pair<String, String> {
    val title = when (toolName) {
        "fetch_url" -> "قراءة صفحة ويب"
        "open_url" -> "فتح رابط في المتصفح"
        "set_timer" -> "ضبط مؤقت"
        "set_alarm" -> "ضبط منبّه"
        "create_calendar_event" -> "إنشاء حدث في التقويم"
        "dial_number" -> "فتح الطالب برقم"
        "compose_email" -> "تجهيز رسالة بريد"
        "share_text" -> "مشاركة نص"
        "clipboard_write" -> "النسخ إلى الحافظة"
        "web_page_search_hint" -> "بحث في المتصفح"
        "open_system_settings" -> "فتح إعدادات الهاتف"
        "adjust_volume" -> "تعديل مستوى الصوت"
        "toggle_flashlight" -> "التحكم في الكشاف"
        "open_maps" -> "فتح الخرائط"
        "compose_sms" -> "تجهيز رسالة نصية SMS"
        "open_system_app" -> "فتح تطبيق من النظام"
        else -> "تنفيذ أداة: $toolName"
    }
    val details = runCatching {
        val o = org.json.JSONObject(argumentsJson)
        o.keys().asSequence().joinToString("\n") { k ->
            val v = o.opt(k)?.toString().orEmpty()
            "$k: ${if (v.length > 200) v.take(200) + "…" else v}"
        }
    }.getOrDefault(argumentsJson.take(400))
    return title to details
}
