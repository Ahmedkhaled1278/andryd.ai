package ai.androidassistant.app.voice

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import ai.androidassistant.app.data.GeminiChatProvider
import ai.androidassistant.app.data.NetworkStatus
import ai.androidassistant.app.data.PhoneController
import ai.androidassistant.app.data.SecureSettingsStore
import kotlinx.coroutines.CancellationException
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class MasterCommandResult(
    val wakeWordMatched: Boolean,
    val commandText: String,
    val spokenReply: String,
    val succeeded: Boolean = true
)

/**
 * Parses Arabic/Egyptian & English voice utterances addressed to the wake word ("ماستر" by default),
 * executes safe real Android phone actions via [PhoneController] and standard Intents, and delegates
 * open-ended questions to Gemini (Firebase AI Logic) when enabled and online.
 */
class MasterCommandProcessor(private val context: Context) {

    private val phone = PhoneController(context)
    private val network = NetworkStatus(context)
    private val settingsStore = SecureSettingsStore(context)
    private val gemini = GeminiChatProvider()

    fun extractCommand(rawText: String, customWakeWord: String): String? {
        val normalized = normalizeArabic(rawText)
        val wakeCandidates = buildSet {
            add(normalizeArabic(customWakeWord))
            add("ماستر")
            add("يا ماستر")
            add("مستر")
            add("يا مستر")
            add("master")
            add("hey master")
            add("ok master")
        }.filter { it.isNotBlank() }.sortedByDescending { it.length }

        for (wake in wakeCandidates) {
            val idx = normalized.indexOf(wake)
            if (idx >= 0) {
                val after = normalized.substring(idx + wake.length)
                    .trim(' ', ',', '،', ':', '.', '!', '؟', '?')
                return after
            }
        }
        return null
    }

    suspend fun processUtterance(
        rawText: String,
        wakeWord: String = DEFAULT_WAKE_WORD,
        requireWakeWord: Boolean = true
    ): MasterCommandResult {
        val extracted = extractCommand(rawText, wakeWord)
        if (requireWakeWord && extracted == null) {
            return MasterCommandResult(wakeWordMatched = false, commandText = "", spokenReply = "")
        }
        val command = (extracted ?: rawText.trim()).trim()
        if (command.isBlank()) {
            return MasterCommandResult(
                wakeWordMatched = true,
                commandText = "",
                spokenReply = "أيوة، أنا سامعك. تحب أعمل إيه؟"
            )
        }

        tryHandleLocalPhoneCommand(command, allowLoosePlaceMatch = true)?.let { return it }

        // 10. Delegate open-ended question to Gemini (Firebase AI Logic) if enabled & online
        val settings = runCatching { settingsStore.load() }.getOrNull()
        val geminiAllowed = settings?.builtInGeminiEnabled ?: true
        if (geminiAllowed && network.isInternetAvailable()) {
            return try {
                val contextBlock = sharedContextProvider?.invoke(command)?.takeIf { it.isNotBlank() }
                val voicePrompt = "أجب باختصار شديد (جملة أو جملتين مناسبتين للنطق الصوتي بالعربية، بدون رموز أو تنسيق markdown) على هذا الطلب الصوتي:\n$command"
                val reply = gemini.generateReply(
                    history = emptyList(),
                    prompt = voicePrompt,
                    contextBlock = contextBlock
                )
                MasterCommandResult(true, command, reply.text.take(400), true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MasterCommandResult(true, command, "تعذر التواصل مع Gemini الآن: ${e.message?.take(80) ?: "خطأ"}", false)
            }
        }

        return MasterCommandResult(
            wakeWordMatched = true,
            commandText = command,
            spokenReply = "سمعت أمرك: $command. لكن لتنفيذ الأسئلة المفتوحة يرجى التأكد من تفعيل Gemini والاتصال بالإنترنت.",
            succeeded = false
        )
    }

    /**
     * Attempts to execute a direct, safe local phone command without calling Gemini.
     * Returns null if [rawText] does not match a known phone command.
     * When [allowLoosePlaceMatch] is false (e.g., typed Chat input), general questions containing
     * words like "فين" or "مكان" are left for Gemini instead of launching Maps unexpectedly.
     */
    fun tryHandleLocalPhoneCommand(
        rawText: String,
        allowLoosePlaceMatch: Boolean = true
    ): MasterCommandResult? {
        val command = rawText.trim()
        if (command.isBlank()) return null
        val c = normalizeArabic(command)
        val looksLikeQuestion = listOf("ما هو", "ما هي", "ايه هو", "ايه هي", "ازاي", "كيف", "ليه", "لماذا", "اشرح", "معني", "الفرق بين").any { it in c }

        // 1. Flashlight ON/OFF
        if (("كشاف" in c || "فلاش" in c || "flashlight" in c || "torch" in c) && (!looksLikeQuestion || allowLoosePlaceMatch)) {
            val turnOff = listOf("اطفي", "اقفل", "سكر", "طفي", "off", "stop", "اوقف").any { it in c }
            val (ok, msg) = phone.setFlashlight(!turnOff)
            return MasterCommandResult(true, command, msg, ok)
        }

        // 2. Volume Controls
        if (listOf("صوت", "رنين", "منبه", "وسائط", "volume", "اكتم", "كتم", "mute").any { it in c }) {
            val stream = when {
                "رنين" in c || "ring" in c -> "ring"
                "منبه" in c || "alarm" in c -> "alarm"
                else -> "media"
            }
            val action = when {
                listOf("اكتم", "كتم", "اسكت", "mute").any { it in c } -> "mute"
                listOf("فك", "الغي كتم", "unmute", "شغل الصوت").any { it in c } -> "unmute"
                listOf("وطي", "خفض", "نقص", "قلل", "down", "lower").any { it in c } -> "down"
                listOf("علي", "ارفع", "زود", "up", "raise").any { it in c } -> "up"
                else -> null
            }
            if (action != null) {
                val (ok, msg) = phone.adjustVolume(stream, action)
                return MasterCommandResult(true, command, msg, ok)
            }
        }

        // 3. Battery & Phone Status
        val statusTerms = listOf("بطارية", "شحن", "battery", "حالة الجهاز", "حالة الهاتف", "معلومات الجهاز", "رام", "تخزين", "مساحة")
        val normalizedStatusTerms = statusTerms.map(::normalizeArabic)
        val hasStatusTerm = normalizedStatusTerms.any { it in c }
        val explicitStatusIntent = allowLoosePlaceMatch ||
            (!looksLikeQuestion && (c.length <= 36 || listOf("كام", "حاله", "معلومات", "نسبه", "المتاحه", "المتبقي", "شيك", "status").any { it in c }))
        if (hasStatusTerm && explicitStatusIntent) {
            val s = phone.readSnapshot()
            val batteryPart = if (s.batteryPercent >= 0) {
                "البطارية ${s.batteryPercent} بالمية" + if (s.isCharging) " وبتشحن حاليًا" else ""
            } else "نسبة البطارية غير معروفة"
            val storagePart = "والمساحة المتاحة ${String.format(Locale.US, "%.1f", s.freeStorageGb)} جيجا"
            val ramPart = "والذاكرة المستخدمة ${String.format(Locale.US, "%.1f", s.usedRamMb / 1024.0)} من ${String.format(Locale.US, "%.1f", s.totalRamMb / 1024.0)} جيجا"
            return MasterCommandResult(true, command, "$batteryPart، $storagePart، $ramPart.")
        }

        // 4. Time query
        if (listOf("الساعة كام", "الوقت كام", "الوقت الان", "الوقت الآن", "time").any { normalizeArabic(it) in c } &&
            (allowLoosePlaceMatch || c.length <= 28)
        ) {
            val now = LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm a", Locale.US))
            return MasterCommandResult(true, command, "الساعة دلوقتي $now.")
        }

        // 5. Timer
        if ("مؤقت" in c || "تايمر" in c || "timer" in c) {
            val number = NUMBER_REGEX.find(c)?.value?.toIntOrNull()
            if (number != null && number > 0) {
                val seconds = when {
                    listOf("ساعة", "ساعات", "hour").map(::normalizeArabic).any { it in c } -> number * 3600
                    listOf("ثانية", "ثواني", "ثانيه", "sec").map(::normalizeArabic).any { it in c } -> number
                    else -> number * 60
                }.coerceIn(1, 86_400)
                return launchSafe(
                    Intent(AlarmClock.ACTION_SET_TIMER)
                        .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                        .putExtra(AlarmClock.EXTRA_MESSAGE, "ماستر")
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, true),
                    command,
                    "تم ضبط مؤقت لمدة $number ${if ("ثان" in c) "ثانية" else if ("ساع" in c) "ساعة" else "دقيقة"}."
                )
            }
        }

        // 6. Dial number (opens dialer only — user presses Call)
        if (listOf("اتصل", "اطلب رقم", "رن على", "call").map(::normalizeArabic).any { it in c }) {
            val digits = PHONE_REGEX.find(command)?.value?.replace(" ", "")
            if (!digits.isNullOrBlank()) {
                return launchSafe(
                    Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", digits, null)),
                    command,
                    "فتحت لك شاشة الاتصال بالرقم $digits، اضغط اتصال للإتمام."
                )
            }
        }

        // 7. System Settings shortcuts
        if (listOf("واي فاي", "wifi", "بلوتوث", "bluetooth", "شاشة", "تطبيقات", "إشعارات", "اشعارات", "إعدادات", "اعدادات", "settings").map(::normalizeArabic).any { it in c } &&
            listOf("افتح", "شغل", "وديني", "open", "إعدادات", "اعدادات").map(::normalizeArabic).any { it in c }
        ) {
            val target = when {
                "واي فاي" in c || "wifi" in c -> "wifi"
                "بلوتوث" in c || "bluetooth" in c -> "bluetooth"
                "شاشه" in c -> "display"
                "بطاريه" in c -> "battery"
                "تطبيقات" in c -> "apps"
                "تخزين" in c -> "storage"
                "صوت" in c -> "sound"
                "اشعارات" in c -> "notifications"
                "مساعد" in c -> "assistant"
                else -> "main"
            }
            val (ok, msg) = phone.openSystemSettings(target)
            return MasterCommandResult(true, command, msg, ok)
        }

        // 8. Standard System Apps
        val wantsOpenApp = listOf("افتح", "شغل", "open").any { it in c }
        if (wantsOpenApp) {
            val appKey = when {
                "كاميرا" in c || "camera" in c -> "camera"
                "تقويم" in c || "calendar" in c -> "calendar"
                "ساعه" in c || "منبه" in c || "clock" in c -> "clock"
                "خرائط" in c || "خريطه" in c || "maps" in c -> "maps"
                "رسائل" in c || "sms" in c -> "messages"
                "هاتف" in c || "مكالمات" in c || "phone" in c -> "dialer"
                "متصفح" in c || "جوجل" in c || "browser" in c -> "browser"
                "ايميل" in c || "بريد" in c || "email" in c -> "email"
                else -> null
            }
            if (appKey != null) {
                val (ok, msg) = phone.openSystemApp(appKey)
                return MasterCommandResult(true, command, msg, ok)
            }
        }

        // 9. Maps search
        val mapsTriggers = if (allowLoosePlaceMatch) {
            listOf("وديني", "فين", "مكان", "directions", "طريق")
        } else {
            listOf("وديني", "directions", "افتح الخريطه علي", "افتح الخرائط علي", "خريطه")
        }
        if (mapsTriggers.any { it in c }) {
            val place = command.replace(Regex("^(وديني|فين|طريق|افتح الخريطة على|افتح الخرائط على|خريطة)\\s*"), "").trim()
            if (place.isNotBlank()) {
                return launchSafe(
                    Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(place))),
                    command,
                    "فتحت لك الخرائط للبحث عن $place."
                )
            }
        }

        return null
    }

    private fun launchSafe(intent: Intent, command: String, okMessage: String): MasterCommandResult = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        MasterCommandResult(true, command, okMessage, true)
    } catch (e: Exception) {
        MasterCommandResult(true, command, "تعذر تنفيذ الأمر على الجهاز: ${e.message?.take(80) ?: "غير مدعوم"}", false)
    }

    private fun normalizeArabic(input: String): String = input
        .lowercase(Locale.getDefault())
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace('ة', 'ه')
        .replace('ى', 'ي')
        .replace(Regex("[\\u064B-\\u0652]"), "")
        .trim()

    companion object {
        const val DEFAULT_WAKE_WORD = "ماستر"
        @Volatile
        var sharedContextProvider: ((String) -> String)? = null
        private val NUMBER_REGEX = Regex("\\d+")
        private val PHONE_REGEX = Regex("\\+?\\d[\\d\\s()-]{4,}")
    }
}
