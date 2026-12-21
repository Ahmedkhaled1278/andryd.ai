package ai.androidassistant.app.data

import android.app.ActivityManager
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import java.util.Locale

data class VolumeStreamInfo(
    val key: String,
    val label: String,
    val current: Int,
    val max: Int
) {
    val percent: Int get() = if (max > 0) ((current * 100f) / max).toInt().coerceIn(0, 100) else 0
}

data class PhoneStatusSnapshot(
    val androidVersion: String = "",
    val apiLevel: Int = 0,
    val deviceName: String = "",
    val batteryPercent: Int = -1,
    val batteryTempCelsius: Float? = null,
    val isCharging: Boolean = false,
    val networkLabel: String = "غير معروف",
    val usedRamMb: Long = 0L,
    val totalRamMb: Long = 0L,
    val freeStorageGb: Double = 0.0,
    val totalStorageGb: Double = 0.0,
    val ringerMode: Int = AudioManager.RINGER_MODE_NORMAL,
    val ringerModeLabel: String = "غير معروف",
    val volumes: List<VolumeStreamInfo> = emptyList(),
    val hasFlashlight: Boolean = false,
    val isDefaultAssistant: Boolean = false,
    val localeTag: String = ""
)

/**
 * Safe, Google Play-compliant Android Phone Responsibility controller.
 * Uses standard Intents, AudioManager, CameraManager torch, RoleManager, and system telemetry
 * without requesting dangerous runtime permissions, Accessibility abuse, or Device Admin wipe powers.
 */
class PhoneController(private val context: Context) {

    private val audioManager by lazy { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private val cameraManager by lazy { context.getSystemService(Context.CAMERA_SERVICE) as CameraManager }

    fun hasFlashlight(): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)

    fun isDefaultAssistant(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                return runCatching { roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT) }.getOrDefault(false)
            }
        }
        val assistIntent = Intent(Intent.ACTION_ASSIST)
        val resolved = context.packageManager.resolveActivity(assistIntent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved?.activityInfo?.packageName == context.packageName
    }

    fun createDefaultAssistantIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)
            ) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
            }
        }
        val candidates = listOf(
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        return candidates.firstOrNull { it.resolveActivity(context.packageManager) != null }
            ?: Intent(Settings.ACTION_SETTINGS)
    }

    fun readSnapshot(): PhoneStatusSnapshot {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val batteryTempRaw = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val batteryTempCelsius = if (batteryTempRaw != Int.MIN_VALUE) batteryTempRaw / 10f else null
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1

        val networkLabel = readNetworkLabel()

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val usedRamMb = (totalRamMb - availRamMb).coerceAtLeast(0L)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalGb = statFs.totalBytes / 1_000_000_000.0
        val freeGb = statFs.availableBytes / 1_000_000_000.0

        val ringerMode = audioManager.ringerMode
        val ringerLabel = when (ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> "صوت عادي"
            AudioManager.RINGER_MODE_VIBRATE -> "اهتزاز"
            AudioManager.RINGER_MODE_SILENT -> "صامت"
            else -> "غير معروف"
        }

        val volumes = listOf(
            readStream("media", "الوسائط", AudioManager.STREAM_MUSIC),
            readStream("ring", "الرنين", AudioManager.STREAM_RING),
            readStream("alarm", "المنبّه", AudioManager.STREAM_ALARM)
        )

        return PhoneStatusSnapshot(
            androidVersion = Build.VERSION.RELEASE,
            apiLevel = Build.VERSION.SDK_INT,
            deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            batteryPercent = pct,
            batteryTempCelsius = batteryTempCelsius,
            isCharging = charging,
            networkLabel = networkLabel,
            usedRamMb = usedRamMb,
            totalRamMb = totalRamMb,
            freeStorageGb = freeGb,
            totalStorageGb = totalGb,
            ringerMode = ringerMode,
            ringerModeLabel = ringerLabel,
            volumes = volumes,
            hasFlashlight = hasFlashlight(),
            isDefaultAssistant = isDefaultAssistant(),
            localeTag = Locale.getDefault().toLanguageTag()
        )
    }

    private fun readNetworkLabel(): String = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return@runCatching "غير متصل"
        val caps = cm.getNetworkCapabilities(network) ?: return@runCatching "غير متصل"
        when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "بيانات الجوال"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> "متصل"
            else -> "غير متصل"
        }
    }.getOrDefault("غير معروف")

    fun registerTorchCallback(onTorchChanged: (Boolean) -> Unit): CameraManager.TorchCallback? {
        if (!hasFlashlight()) return null
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                onTorchChanged(enabled)
            }
        }
        return runCatching {
            cameraManager.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
            callback
        }.getOrNull()
    }

    fun unregisterTorchCallback(callback: CameraManager.TorchCallback?) {
        if (callback != null) {
            runCatching { cameraManager.unregisterTorchCallback(callback) }
        }
    }

    fun setRingerMode(mode: Int): Pair<Boolean, String> = try {
        audioManager.ringerMode = mode
        val label = when (mode) {
            AudioManager.RINGER_MODE_NORMAL -> "صوت عادي"
            AudioManager.RINGER_MODE_VIBRATE -> "اهتزاز"
            AudioManager.RINGER_MODE_SILENT -> "صامت"
            else -> "محدّث"
        }
        true to "تم تحويل وضع الرنين إلى: $label."
    } catch (_: SecurityException) {
        false to "تحويل الهاتف للصامت يتطلب تعطيل وضع عدم الإزعاج أو منحه إذن الوصول من إعدادات النظام."
    } catch (e: Exception) {
        false to "تعذر تغيير وضع الرنين: ${e.message?.take(90) ?: "غير مدعوم"}"
    }

    private fun readStream(key: String, label: String, streamType: Int): VolumeStreamInfo = VolumeStreamInfo(
        key = key,
        label = label,
        current = audioManager.getStreamVolume(streamType),
        max = audioManager.getStreamMaxVolume(streamType)
    )

    fun formatSummary(): String {
        val s = readSnapshot()
        val batteryText = if (s.batteryPercent >= 0) "${s.batteryPercent}%" else "غير معروف"
        val chargeTag = if (s.isCharging) " (قيد الشحن)" else ""
        val ramText = "${String.format(Locale.US, "%.1f", s.usedRamMb / 1024.0)} / ${String.format(Locale.US, "%.1f", s.totalRamMb / 1024.0)} GB"
        val storageText = "${String.format(Locale.US, "%.1f", s.freeStorageGb)} GB متاح من ${String.format(Locale.US, "%.1f", s.totalStorageGb)} GB"
        val vols = s.volumes.joinToString(" • ") { "${it.label}: ${it.percent}%" }
        val assistantRole = if (s.isDefaultAssistant) "مفعّل كمساعد افتراضي" else "غير معيّن كمساعد افتراضي"
        return buildString {
            appendLine("Android ${s.androidVersion} (API ${s.apiLevel})")
            appendLine("الجهاز: ${s.deviceName}")
            appendLine("البطارية: $batteryText$chargeTag" + (s.batteryTempCelsius?.let { " • ${String.format(Locale.US, "%.1f", it)}°C" } ?: ""))
            appendLine("الشبكة: ${s.networkLabel}")
            appendLine("الذاكرة (RAM): $ramText")
            appendLine("التخزين: $storageText")
            appendLine("وضع الرنين: ${s.ringerModeLabel}")
            appendLine("مستوى الصوت: $vols")
            appendLine("دور المساعد: $assistantRole")
            append("اللغة: ${s.localeTag}")
        }
    }

    fun setFlashlight(enabled: Boolean): Pair<Boolean, String> {
        if (!hasFlashlight()) {
            return false to "هذا الجهاز لا يحتوي على فلاش كاميرا."
        }
        return try {
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false to "لم يتم العثور على وحدة فلاش متاحة."
            cameraManager.setTorchMode(cameraId, enabled)
            true to if (enabled) "تم تشغيل الكشاف." else "تم إطفاء الكشاف."
        } catch (e: Exception) {
            false to "تعذر التحكم في الكشاف: ${e.message?.take(100) ?: "غير متاح"}"
        }
    }

    fun adjustVolume(streamKey: String, action: String, percent: Int? = null): Pair<Boolean, String> {
        val (streamType, label) = when (streamKey.lowercase()) {
            "media", "music", "وسائط" -> AudioManager.STREAM_MUSIC to "الوسائط"
            "ring", "ringer", "رنين" -> AudioManager.STREAM_RING to "الرنين"
            "alarm", "منبه", "منبّه" -> AudioManager.STREAM_ALARM to "المنبّه"
            "notification", "إشعارات" -> AudioManager.STREAM_NOTIFICATION to "الإشعارات"
            else -> return false to "نوع الصوت غير مدعوم. استخدم: media أو ring أو alarm أو notification."
        }
        return try {
            val max = audioManager.getStreamMaxVolume(streamType).coerceAtLeast(1)
            when (action.lowercase()) {
                "up" -> audioManager.adjustStreamVolume(streamType, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                "down" -> audioManager.adjustStreamVolume(streamType, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                "mute" -> audioManager.adjustStreamVolume(streamType, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                "unmute" -> audioManager.adjustStreamVolume(streamType, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                "set" -> {
                    val p = (percent ?: return false to "حدد نسبة الصوت بين 0 و 100.").coerceIn(0, 100)
                    val target = ((max * p) / 100f).toInt().coerceIn(0, max)
                    audioManager.setStreamVolume(streamType, target, AudioManager.FLAG_SHOW_UI)
                }
                else -> return false to "الإجراء غير مدعوم. استخدم: up أو down أو mute أو unmute أو set."
            }
            val nowPct = ((audioManager.getStreamVolume(streamType) * 100f) / max).toInt()
            true to "تم ضبط صوت $label (المستوى الحالي: $nowPct%)."
        } catch (_: SecurityException) {
            false to "يتطلب تغيير هذا الصوت تعطيل وضع عدم الإزعاج أولاً من إعدادات الهاتف."
        } catch (e: Exception) {
            false to "تعذر ضبط الصوت: ${e.message?.take(100) ?: "خطأ"}"
        }
    }

    fun openSystemSettings(target: String): Pair<Boolean, String> {
        val (intent, label) = when (target.lowercase()) {
            "wifi", "واي فاي" -> Intent(Settings.ACTION_WIFI_SETTINGS) to "إعدادات Wi-Fi"
            "bluetooth", "بلوتوث" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS) to "إعدادات Bluetooth"
            "display", "شاشة" -> Intent(Settings.ACTION_DISPLAY_SETTINGS) to "إعدادات الشاشة"
            "sound", "صوت" -> Intent(Settings.ACTION_SOUND_SETTINGS) to "إعدادات الصوت"
            "battery", "بطارية" -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS) to "إعدادات البطارية"
            "apps", "تطبيقات" -> Intent(Settings.ACTION_APPLICATION_SETTINGS) to "إعدادات التطبيقات"
            "storage", "تخزين" -> Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) to "إعدادات التخزين"
            "location", "موقع" -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS) to "إعدادات الموقع"
            "notifications", "إشعارات" -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName) to "إعدادات الإشعارات"
            "date", "وقت" -> Intent(Settings.ACTION_DATE_SETTINGS) to "التاريخ والوقت"
            "default_apps", "تطبيقات افتراضية" -> Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS) to "التطبيقات الافتراضية"
            "assistant", "مساعد" -> createDefaultAssistantIntent() to "إعدادات المساعد الافتراضي"
            "accessibility", "إمكانية الوصول" -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS) to "إمكانية الوصول"
            else -> Intent(Settings.ACTION_SETTINGS) to "إعدادات الهاتف"
        }
        return startIntent(intent, "تم فتح $label.")
    }

    fun openSystemApp(appKey: String): Pair<Boolean, String> {
        val (intent, label) = when (appKey.lowercase()) {
            "camera", "كاميرا" -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA) to "الكاميرا"
            "dialer", "phone", "هاتف" -> Intent(Intent.ACTION_DIAL) to "تطبيق الهاتف"
            "messages", "sms", "رسائل" -> Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")) to "تطبيق الرسائل"
            "calendar", "تقويم" -> Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()) to "التقويم"
            "clock", "ساعة" -> Intent(AlarmClock.ACTION_SHOW_ALARMS) to "الساعة والمنبّهات"
            "maps", "خرائط" -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")) to "الخرائط"
            "browser", "متصفح" -> Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")) to "المتصفح"
            "email", "بريد" -> Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")) to "البريد الإلكتروني"
            "settings", "إعدادات" -> Intent(Settings.ACTION_SETTINGS) to "الإعدادات"
            else -> return false to "التطبيق المطلوب غير مدعوم. المتاح: camera, phone, messages, calendar, clock, maps, browser, email, settings."
        }
        return startIntent(intent, "تم فتح $label.")
    }

    private fun startIntent(intent: Intent, okMessage: String): Pair<Boolean, String> = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true to okMessage
    } catch (_: ActivityNotFoundException) {
        false to "لا يوجد تطبيق متاح على الجهاز لتنفيذ هذا الإجراء."
    } catch (e: Exception) {
        false to "تعذر فتح الشاشة: ${e.message?.take(100) ?: "غير مدعوم"}"
    }
}
