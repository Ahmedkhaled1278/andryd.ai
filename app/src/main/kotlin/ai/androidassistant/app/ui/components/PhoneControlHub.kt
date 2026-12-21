package ai.androidassistant.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Assistant
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import android.media.AudioManager
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.androidassistant.app.data.PhoneStatusSnapshot
import ai.androidassistant.app.data.VolumeStreamInfo
import ai.androidassistant.app.ui.theme.JetBrainsMonoFontFamily
import ai.androidassistant.app.voice.MasterVoiceState
import java.util.Locale

private data class QuickSettingShortcut(
    val key: String,
    val label: String,
    val icon: ImageVector
)

private val SETTINGS_SHORTCUTS = listOf(
    QuickSettingShortcut("wifi", "Wi-Fi", Icons.Outlined.Wifi),
    QuickSettingShortcut("bluetooth", "Bluetooth", Icons.Outlined.Bluetooth),
    QuickSettingShortcut("display", "الشاشة", Icons.Outlined.Brightness6),
    QuickSettingShortcut("sound", "الصوت", Icons.AutoMirrored.Outlined.VolumeUp),
    QuickSettingShortcut("battery", "البطارية", Icons.Outlined.BatteryChargingFull),
    QuickSettingShortcut("apps", "التطبيقات", Icons.Outlined.Apps),
    QuickSettingShortcut("storage", "التخزين", Icons.Outlined.Storage),
    QuickSettingShortcut("notifications", "الإشعارات", Icons.Outlined.Notifications),
    QuickSettingShortcut("default_apps", "الافتراضية", Icons.Outlined.Settings)
)

private val APP_SHORTCUTS = listOf(
    QuickSettingShortcut("camera", "الكاميرا", Icons.Outlined.CameraAlt),
    QuickSettingShortcut("phone", "الهاتف", Icons.Outlined.Phone),
    QuickSettingShortcut("messages", "الرسائل", Icons.Outlined.Sms),
    QuickSettingShortcut("calendar", "التقويم", Icons.Outlined.CalendarMonth),
    QuickSettingShortcut("clock", "الساعة", Icons.Outlined.Alarm),
    QuickSettingShortcut("maps", "الخرائط", Icons.Outlined.Map)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhoneControlHub(
    snapshot: PhoneStatusSnapshot,
    flashlightOn: Boolean,
    voiceState: MasterVoiceState,
    initialWakeWord: String,
    initialTtsEnabled: Boolean,
    onToggleMasterVoice: (String, Boolean) -> Unit,
    onMasterPrefsChanged: (String, Boolean) -> Unit,
    onRefresh: () -> Unit,
    onRequestDefaultAssistant: () -> Unit,
    onToggleFlashlight: (Boolean) -> Unit,
    onAdjustVolume: (stream: String, action: String) -> Unit,
    onSetRingerMode: (Int) -> Unit = {},
    onRunSampleCommand: (String) -> Unit = {},
    onOpenSettingsTarget: (String) -> Unit,
    onOpenSystemApp: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Master Background Voice Assistant Card
        MasterVoiceCard(
            voiceState = voiceState,
            initialWakeWord = initialWakeWord,
            initialTtsEnabled = initialTtsEnabled,
            onToggleService = onToggleMasterVoice,
            onPrefsChanged = onMasterPrefsChanged,
            onRunSampleCommand = onRunSampleCommand
        )

        // 1. Default Digital Assistant Role Card
        ModernSurfaceCard(
            shape = RoundedCornerShape(22.dp),
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconBadge(
                        icon = Icons.Outlined.Assistant,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        size = 42.dp,
                        iconSize = 21.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "مساعد الهاتف الافتراضي",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (snapshot.isDefaultAssistant) "Android AI معيّن كمساعد للهاتف"
                            else "يمكنك تعيينه كمساعد رقمي للنظام",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        text = if (snapshot.isDefaultAssistant) "مفعّل" else "غير معيّن",
                        dotColor = if (snapshot.isDefaultAssistant) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.outline
                    )
                }
                Text(
                    text = "يحصل التطبيق على صلاحيات آمنة للتحكم في الصوت، الكشاف، فتح الإعدادات والتطبيقات، تجهيز المكالمات والرسائل والمنبّهات — مع طلب موافقتك الصريحة قبل أي إجراء حساس عبر الوكيل.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onRequestDefaultAssistant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("set_default_assistant_button")
                ) {
                    Icon(Icons.Outlined.Assistant, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        if (snapshot.isDefaultAssistant) "إدارة إعدادات المساعد"
                        else "تعيين كمساعد الهاتف"
                    )
                }
            }
        }

        // 2. Live Phone Metrics (2x2 Bento)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeader(title = "حالة الهاتف الحية", modifier = Modifier.weight(1f))
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("refresh_phone_hub_button")
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = "تحديث حالة الهاتف")
            }
        }
        val batteryText = if (snapshot.batteryPercent >= 0) "${snapshot.batteryPercent}%" else "—"
        val tempSuffix = snapshot.batteryTempCelsius?.let { " • ${String.format(Locale.US, "%.1f", it)}°C" }.orEmpty()
        val batterySub = (if (snapshot.isCharging) "قيد الشحن" else "غير متصل بالشاحن") + tempSuffix
        val ramText = if (snapshot.totalRamMb > 0) {
            "${String.format(Locale.US, "%.1f", snapshot.usedRamMb / 1024.0)}/${String.format(Locale.US, "%.1f", snapshot.totalRamMb / 1024.0)} GB"
        } else "—"
        val storageText = if (snapshot.totalStorageGb > 0) {
            "${String.format(Locale.US, "%.1f", snapshot.freeStorageGb)} GB"
        } else "—"
        val storageSub = if (snapshot.totalStorageGb > 0) {
            "متاح من ${String.format(Locale.US, "%.0f", snapshot.totalStorageGb)} GB"
        } else "جاري القراءة"

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PhoneMetricTile(
                label = "البطارية",
                value = batteryText,
                subtitle = batterySub,
                icon = Icons.Outlined.BatteryChargingFull,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                container = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.weight(1f)
            )
            PhoneMetricTile(
                label = "الذاكرة RAM",
                value = ramText,
                subtitle = "المستخدم / الكلي",
                icon = Icons.Outlined.Memory,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                container = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PhoneMetricTile(
                label = "التخزين الحر",
                value = storageText,
                subtitle = storageSub,
                icon = Icons.Outlined.Storage,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                container = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.weight(1f)
            )
            PhoneMetricTile(
                label = "وضع الرنين والشبكة",
                value = snapshot.ringerModeLabel,
                subtitle = "${snapshot.networkLabel} • ${snapshot.deviceName.ifBlank { "Android ${snapshot.androidVersion}" }}",
                icon = Icons.AutoMirrored.Outlined.VolumeUp,
                tint = MaterialTheme.colorScheme.onSurface,
                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.weight(1f)
            )
        }

        // 3. Flashlight Control
        ModernSurfaceCard(
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconBadge(
                    icon = if (flashlightOn) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff,
                    tint = if (flashlightOn) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    containerColor = if (flashlightOn) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    size = 42.dp,
                    iconSize = 21.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "كشاف الهاتف",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when {
                            !snapshot.hasFlashlight -> "غير متوفر على هذا الجهاز"
                            flashlightOn -> "مُشغّل الآن"
                            else -> "مُطفأ"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = flashlightOn,
                    onCheckedChange = onToggleFlashlight,
                    enabled = snapshot.hasFlashlight,
                    modifier = Modifier.testTag("flashlight_switch")
                )
            }
        }

        // 4. Volume Controls
        if (snapshot.volumes.isNotEmpty()) {
            ModernSurfaceCard(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "التحكم في مستويات الصوت",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    snapshot.volumes.forEach { stream ->
                        VolumeControlRow(
                            stream = stream,
                            onAction = { action -> onAdjustVolume(stream.key, action) }
                        )
                    }
                    val modes = listOf(
                        AudioManager.RINGER_MODE_NORMAL to "صوت",
                        AudioManager.RINGER_MODE_VIBRATE to "اهتزاز",
                        AudioManager.RINGER_MODE_SILENT to "صامت"
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        modes.forEachIndexed { index, (mode, label) ->
                            SegmentedButton(
                                selected = snapshot.ringerMode == mode,
                                onClick = { onSetRingerMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                                modifier = Modifier.testTag("ringer_mode_$index")
                            ) {
                                Text(label, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // 5. System Settings Shortcuts
        SectionHeader(title = "اختصارات إعدادات النظام")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            SETTINGS_SHORTCUTS.forEach { shortcut ->
                OutlinedButton(
                    onClick = { onOpenSettingsTarget(shortcut.key) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(shortcut.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(shortcut.label, maxLines = 1)
                }
            }
        }

        // 6. Standard System Apps
        SectionHeader(title = "فتح تطبيقات النظام")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            APP_SHORTCUTS.forEach { shortcut ->
                OutlinedButton(
                    onClick = { onOpenSystemApp(shortcut.key) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(shortcut.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(shortcut.label, maxLines = 1)
                }
            }
        }

        Spacer(Modifier.height(112.dp))
    }
}

@Composable
private fun PhoneMetricTile(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    container: Color,
    modifier: Modifier = Modifier
) {
    ModernSurfaceCard(
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconBadge(
                    icon = icon,
                    tint = tint,
                    containerColor = container,
                    size = 32.dp,
                    iconSize = 17.dp
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VolumeControlRow(
    stream: VolumeStreamInfo,
    onAction: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stream.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${stream.percent}%",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(onClick = { onAction("down") }) {
                Icon(Icons.Outlined.Remove, contentDescription = "خفض صوت ${stream.label}", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { onAction("up") }) {
                Icon(Icons.Outlined.Add, contentDescription = "رفع صوت ${stream.label}", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { onAction(if (stream.current == 0) "unmute" else "mute") }) {
                Icon(
                    imageVector = if (stream.current == 0) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                    contentDescription = if (stream.current == 0) "إلغاء كتم ${stream.label}" else "كتم ${stream.label}",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        LinearProgressIndicator(
            progress = { stream.percent / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
    }
}
