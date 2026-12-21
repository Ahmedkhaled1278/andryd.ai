package ai.androidassistant.app.ui.screens

import android.os.Build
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assistant
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.androidassistant.app.BuildConfig
import ai.androidassistant.app.data.AppFontOption
import ai.androidassistant.app.data.AppearanceMode
import ai.androidassistant.app.data.AppearanceSettings
import ai.androidassistant.app.data.CloudSettings
import ai.androidassistant.app.data.TextScaleOption
import ai.androidassistant.app.data.memory.UserProfileDoc
import ai.androidassistant.app.ui.components.CustomAiProviderSection
import ai.androidassistant.app.ui.components.SettingsGroupCard
import ai.androidassistant.app.ui.components.SettingsHeroAccountCard
import ai.androidassistant.app.ui.components.SettingsSwitchRow
import ai.androidassistant.app.ui.components.StatusPill
import ai.androidassistant.app.ui.theme.fontFamilyFor
import ai.androidassistant.app.viewmodel.ConnectionTestState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: CloudSettings,
    appearance: AppearanceSettings,
    isDefaultAssistant: Boolean,
    isOnline: Boolean = false,
    connectionTest: ConnectionTestState = ConnectionTestState(),
    profile: UserProfileDoc = UserProfileDoc(),
    userEmail: String? = null,
    userDisplayName: String? = null,
    memoryCount: Int = 0,
    sessionCount: Int = 0,
    pinnedCount: Int = 0,
    wakeWord: String = "ماستر",
    voiceTtsEnabled: Boolean = true,
    masterVoiceRunning: Boolean = false,
    onSave: (CloudSettings) -> Unit,
    onTestCloudConnection: (CloudSettings) -> Unit = {},
    onSaveProfile: (UserProfileDoc) -> Unit = {},
    onMasterPrefsChanged: (String, Boolean) -> Unit = { _, _ -> },
    onToggleMasterVoice: (String, Boolean) -> Unit = { _, _ -> },
    onExportMemory: () -> Unit = {},
    onOpenMemoryHub: () -> Unit = {},
    onClearFinishedTasks: () -> Unit = {},
    onWipeCloudMemory: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onRequestDefaultAssistant: () -> Unit,
    onAppearanceModeChanged: (AppearanceMode) -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit,
    onSpatialDepthChanged: (Boolean) -> Unit = {},
    onHapticsChanged: (Boolean) -> Unit = {},
    onTextScaleChanged: (Float) -> Unit = {},
    onFontOptionChanged: (AppFontOption) -> Unit = {},
    onAutoReadRepliesChanged: (Boolean) -> Unit = {},
    onShowQuickSuggestionsChanged: (Boolean) -> Unit = {},
    onResetUiDefaults: () -> Unit = {},
    onWipeAllData: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var draftWakeWord by remember(wakeWord) { mutableStateOf(wakeWord) }
    var draftVoiceTts by remember(voiceTtsEnabled) { mutableStateOf(voiceTtsEnabled) }

    val matches: (String) -> Boolean = { keywords ->
        val q = searchQuery.trim().lowercase()
        q.isBlank() || keywords.lowercase().contains(q)
    }

    val currentScaleOption = remember(appearance.textScale) {
        TextScaleOption.fromScale(appearance.textScale)
    }

    Column(
        modifier = Modifier
            .widthIn(max = 740.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 0. Hero 3D Account & Stats Card
        SettingsHeroAccountCard(
            userDisplayName = userDisplayName,
            userEmail = userEmail,
            memoryCount = memoryCount,
            sessionCount = sessionCount,
            pinnedCount = pinnedCount,
            isOnline = isOnline,
            onSignOut = onSignOut
        )

        // Instant Search across all settings categories
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("ابحث في جميع الإعدادات…") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = "مسح البحث")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_search_input")
        )

        val anySectionMatches = listOf(
            "مظهر واجهة ثيم داكن فاتح الوان ديناميكية ثلاثي الابعاد عمق خط نوع الخط حجم اهتزاز اقتراحات appearance theme 3d font typography readex ibm alexandria cairo",
            "ذكاء اصطناعي gemini openai مزود api مفتاح بحث brave تنفيذ تلقائي ادوات model cloud",
            "صوت ماستر ميكروفون تنبيه نطق tts قراءة افتراضي مساعد الهاتف voice wake word",
            "ذاكرة وعي سياق خصوصية استخلاص بطارية شبكة ملاحظات وكيل memory awareness privacy",
            "بيانات نسخ احتياطي تصدير json حذف مسح سحابة امان data backup wipe export",
            "حول اصدار معلومات تطبيق about version"
        ).any(matches)

        if (searchQuery.isNotBlank() && !anySectionMatches) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "لا توجد إعدادات مطابقة لـ «${searchQuery.trim()}»",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(onClick = { searchQuery = "" }) {
                        Text("عرض جميع الإعدادات")
                    }
                }
            }
        }

        // 1. Appearance, Spatial 3D Depth & Accessibility
        if (matches("مظهر واجهة ثيم داكن فاتح الوان ديناميكية ثلاثي الابعاد عمق خط نوع الخط حجم اهتزاز اقتراحات appearance theme 3d font typography readex ibm alexandria cairo")) {
            SettingsGroupCard(
                icon = Icons.Outlined.Palette,
                title = "المظهر والتجربة ثلاثية الأبعاد",
                subtitle = "الألوان، العمق المكاني، نوع وحجم الخط، والاستجابة التفاعلية",
                badgeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                badgeTint = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Text(
                    text = "وضع الواجهة",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    AppearanceMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = appearance.mode == mode,
                            onClick = { onAppearanceModeChanged(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = AppearanceMode.entries.size
                            ),
                            modifier = Modifier.testTag("appearance_${mode.name.lowercase()}")
                        ) {
                            Text(mode.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                Text(
                    text = "نوع الخط (${appearance.fontOption.label})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppFontOption.entries.forEach { option ->
                        val chipFamily = remember(option) { fontFamilyFor(option) }
                        FilterChip(
                            selected = appearance.fontOption == option,
                            onClick = { onFontOptionChanged(option) },
                            label = {
                                Text(
                                    text = option.label,
                                    fontFamily = chipFamily,
                                    fontWeight = if (appearance.fontOption == option) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.testTag("font_option_${option.name.lowercase()}")
                        )
                    }
                }

                // Live Arabic + English typography preview card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "معاينة الخط — ${appearance.fontOption.tagline}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "أهلاً بك في Android AI! أساعدك في التخطيط والتحليل والإجابة بوضوح وسلاسة طوال اليوم.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Text(
                    text = "حجم الخط (${currentScaleOption.label})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TextScaleOption.entries.forEach { option ->
                        FilterChip(
                            selected = currentScaleOption == option,
                            onClick = { onTextScaleChanged(option.scale) },
                            label = { Text(option.label) },
                            modifier = Modifier.testTag("text_scale_${option.name.lowercase()}")
                        )
                    }
                }

                SettingsSwitchRow(
                    title = "العمق ثلاثي الأبعاد والإضاءة",
                    subtitle = "تفعيل الطبقات الزجاجية، الحواف المضيئة، والظلال الناعمة",
                    checked = appearance.spatialDepthEnabled,
                    testTag = "spatial_depth_switch",
                    onCheckedChange = onSpatialDepthChanged
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SettingsSwitchRow(
                        title = "الألوان الديناميكية (Material You)",
                        subtitle = "مزامنة ألوان التطبيق مع خلفية جهازك",
                        checked = appearance.dynamicColor,
                        testTag = "dynamic_color_switch",
                        onCheckedChange = onDynamicColorChanged
                    )
                }

                SettingsSwitchRow(
                    title = "الاهتزاز التفاعلي (Haptics)",
                    subtitle = "استجابة لمسية لطيفة عند التنقل والضغط على البطاقات",
                    checked = appearance.hapticsEnabled,
                    testTag = "haptics_switch",
                    onCheckedChange = onHapticsChanged
                )

                SettingsSwitchRow(
                    title = "اقتراحات البداية السريعة",
                    subtitle = "إظهار شرائح الأوامر المقترحة في شاشة المحادثة الجديدة",
                    checked = appearance.showQuickSuggestions,
                    testTag = "quick_suggestions_switch",
                    onCheckedChange = onShowQuickSuggestionsChanged
                )

                OutlinedButton(
                    onClick = onResetUiDefaults,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("reset_ui_defaults_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("إعادة ضبط إعدادات المظهر")
                }
            }
        }

        // 2. AI Engine & Cloud Provider
        if (matches("ذكاء اصطناعي gemini openai مزود api مفتاح بحث brave تنفيذ تلقائي ادوات model cloud")) {
            SettingsGroupCard(
                icon = Icons.Outlined.AutoAwesome,
                title = "محرك الذكاء الاصطناعي والوكيل",
                subtitle = "إعدادات Gemini المدمج والمزود المخصص وتنفيذ الأدوات",
                badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                badgeTint = MaterialTheme.colorScheme.onPrimaryContainer,
                trailing = {
                    StatusPill(
                        text = if (settings.enabled && settings.apiKey.isNotBlank()) "مخصص" else "Gemini",
                        dotColor = if (isOnline) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline
                    )
                }
            ) {
                SettingsSwitchRow(
                    title = "تفعيل Gemini المدمج",
                    subtitle = "يعمل مباشرة عبر Firebase AI Logic بدون الحاجة لمفتاح API",
                    checked = settings.builtInGeminiEnabled,
                    testTag = "built_in_gemini_switch",
                    onCheckedChange = { onSave(settings.copy(builtInGeminiEnabled = it)) }
                )

                SettingsSwitchRow(
                    title = "التنفيذ الفوري للأوامر اليومية",
                    subtitle = if (settings.autoExecuteSafeTools) {
                        "ينفّذ الأوامر الآمنة مباشرة بدون تأكيد متكرر"
                    } else {
                        "يطلب تأكيدك قبل تنفيذ أي أمر على الجهاز"
                    },
                    checked = settings.autoExecuteSafeTools,
                    testTag = "auto_execute_safe_switch",
                    onCheckedChange = { onSave(settings.copy(autoExecuteSafeTools = it)) }
                )

                CustomAiProviderSection(
                    settings = settings,
                    connectionTest = connectionTest,
                    onSave = onSave,
                    onTestConnection = onTestCloudConnection
                )
            }
        }

        // 3. Voice, Wake Word & Default Assistant
        if (matches("صوت ماستر ميكروفون تنبيه نطق tts قراءة افتراضي مساعد الهاتف voice wake word")) {
            SettingsGroupCard(
                icon = Icons.Outlined.Mic,
                title = "الصوت ومساعد الهاتف الافتراضي",
                subtitle = "كلمة التنبيه في الخلفية، النطق الصوتي، ودور النظام",
                badgeContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                badgeTint = MaterialTheme.colorScheme.onTertiaryContainer,
                trailing = {
                    StatusPill(
                        text = if (masterVoiceRunning) "يستمع" else if (isDefaultAssistant) "معيّن" else "جاهز",
                        dotColor = if (masterVoiceRunning || isDefaultAssistant) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
                        pulsing = masterVoiceRunning
                    )
                }
            ) {
                OutlinedTextField(
                    value = draftWakeWord,
                    onValueChange = { draftWakeWord = it.take(30) },
                    label = { Text("كلمة التنبيه الصوتية") },
                    placeholder = { Text("مثال: ماستر") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_wake_word_input")
                )

                SettingsSwitchRow(
                    title = "الرد الصوتي في الخلفية",
                    subtitle = "قراءة ردود أوامر الصوت تلقائيًا عند استدعاء كلمة التنبيه",
                    checked = draftVoiceTts,
                    testTag = "settings_voice_tts_switch",
                    onCheckedChange = { checked ->
                        draftVoiceTts = checked
                        onMasterPrefsChanged(draftWakeWord.ifBlank { "ماستر" }, checked)
                    }
                )

                SettingsSwitchRow(
                    title = "القراءة الصوتية التلقائية للمحادثة",
                    subtitle = "تشغيل قراءة النص تلقائيًا عند وصول رد جديد في الدردشة",
                    checked = appearance.autoReadReplies,
                    testTag = "auto_read_replies_switch",
                    onCheckedChange = onAutoReadRepliesChanged
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val clean = draftWakeWord.trim().ifBlank { "ماستر" }
                            onMasterPrefsChanged(clean, draftVoiceTts)
                            onToggleMasterVoice(clean, draftVoiceTts)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = if (masterVoiceRunning) {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        } else ButtonDefaults.buttonColors(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_toggle_voice_button")
                    ) {
                        Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (masterVoiceRunning) "إيقاف الاستماع" else "تشغيل الصوت")
                    }
                    OutlinedButton(
                        onClick = onRequestDefaultAssistant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_default_assistant_button")
                    ) {
                        Icon(Icons.Outlined.Assistant, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (isDefaultAssistant) "إدارة الدور" else "تعيين افتراضي")
                    }
                }
            }
        }

        // 4. Memory, Awareness & Privacy
        if (matches("ذاكرة وعي سياق خصوصية استخلاص بطارية شبكة ملاحظات وكيل memory awareness privacy")) {
            SettingsGroupCard(
                icon = Icons.Outlined.Psychology,
                title = "الذاكرة والوعي والخصوصية",
                subtitle = "التحكم الكامل فيما يتذكره المساعد ويقرأه في كل محادثة",
                badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                badgeTint = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                SettingsSwitchRow(
                    title = "استخلاص الحقائق تلقائيًا",
                    subtitle = "حفظ التفضيلات والأهداف من محادثاتك غير الخاصة",
                    checked = profile.autoExtract,
                    testTag = "toggle_auto_extract",
                    onCheckedChange = { onSaveProfile(profile.copy(autoExtract = it)) }
                )
                SettingsSwitchRow(
                    title = "الوعي بحالة الجهاز والوقت",
                    subtitle = "تضمين التاريخ والبطارية والشبكة والتبويب النشط",
                    checked = profile.includeDeviceContext,
                    testTag = "toggle_device_context",
                    onCheckedChange = { onSaveProfile(profile.copy(includeDeviceContext = it)) }
                )
                SettingsSwitchRow(
                    title = "ملاحظاتك ومهامك النشطة",
                    subtitle = "مشاركة الملاحظات والمهام الجارية مع المساعد",
                    checked = profile.includeNotesAndTasks,
                    testTag = "toggle_notes_tasks",
                    onCheckedChange = { onSaveProfile(profile.copy(includeNotesAndTasks = it)) }
                )
                SettingsSwitchRow(
                    title = "ملخصات تشغيلات الوكيل",
                    subtitle = "الاستفادة من نتائج المهام السابقة التي نفّذها الوكيل",
                    checked = profile.includeAgentSummaries,
                    testTag = "toggle_agent_summaries",
                    onCheckedChange = { onSaveProfile(profile.copy(includeAgentSummaries = it)) }
                )

                OutlinedButton(
                    onClick = onOpenMemoryHub,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_open_memory_hub_button")
                ) {
                    Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("فتح مركز الذاكرة والأرشيف")
                }
            }
        }

        // 5. Data, Backup & Security
        if (matches("بيانات نسخ احتياطي تصدير json حذف مسح سحابة امان data backup wipe export")) {
            SettingsGroupCard(
                icon = Icons.Outlined.Security,
                title = "البيانات والنسخ الاحتياطي",
                subtitle = "تصدير ذاكرتك السحابية أو تنظيف البيانات المحلية والسحابية",
                badgeContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                badgeTint = MaterialTheme.colorScheme.onErrorContainer
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportMemory,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_memory_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("تصدير JSON")
                    }
                    OutlinedButton(
                        onClick = onClearFinishedTasks,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_clear_finished_tasks_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("مسح المنتهية")
                    }
                }

                OutlinedButton(
                    onClick = onWipeCloudMemory,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("wipe_cloud_memory_button")
                ) {
                    Icon(Icons.Outlined.CloudOff, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("مسح الذاكرة السحابية فقط")
                }

                Button(
                    onClick = onWipeAllData,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("wipe_all_data_button")
                ) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("مسح كل بيانات التطبيق بالكامل")
                }
            }
        }

        // 6. About Android AI
        if (matches("حول اصدار معلومات تطبيق about version")) {
            SettingsGroupCard(
                icon = Icons.Outlined.Info,
                title = "حول التطبيق",
                subtitle = "Android AI — مساعد ووكيل ذكي متزامن",
                badgeContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                badgeTint = MaterialTheme.colorScheme.onSurface
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الإصدار",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = BuildConfig.VERSION_NAME,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "التشفير والأمان",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill("Keystore + Firestore", MaterialTheme.colorScheme.tertiary)
                }
            }
        }

        Spacer(Modifier.height(104.dp))
    }
}
