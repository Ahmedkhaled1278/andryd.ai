package ai.androidassistant.app.ui.components

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.androidassistant.app.data.memory.ChatSessionDoc
import ai.androidassistant.app.data.memory.LiveAwarenessSnapshot
import ai.androidassistant.app.data.memory.MemoryCategory
import ai.androidassistant.app.data.memory.MemoryFactDoc
import ai.androidassistant.app.data.memory.PinnedContextDoc
import ai.androidassistant.app.data.memory.PinnedContextKind
import ai.androidassistant.app.data.memory.SessionMessageDoc
import ai.androidassistant.app.ui.theme.JetBrainsMonoFontFamily

@Composable
fun AwarenessCompactStrip(
    memoryCount: Int,
    pinnedCount: Int,
    isPrivateMode: Boolean,
    isSyncing: Boolean,
    isExtracting: Boolean,
    onInspectClick: () -> Unit,
    onTogglePrivateMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onInspectClick,
                shape = RoundedCornerShape(999.dp),
                color = if (isPrivateMode) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("awareness_inspector_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isPrivateMode) Icons.Outlined.VisibilityOff else Icons.Outlined.Psychology,
                        contentDescription = "مفتش الوعي السياقي",
                        tint = if (isPrivateMode) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isPrivateMode) {
                            "الوضع الخاص نشط"
                        } else {
                            "وعي نشط • $memoryCount ذاكرة"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isPrivateMode) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    if (!isPrivateMode && pinnedCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "+$pinnedCount مثبّت",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    if (!isPrivateMode && (isSyncing || isExtracting)) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.6.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if (!isPrivateMode) {
                        Icon(
                            imageVector = Icons.Outlined.CloudSync,
                            contentDescription = "متزامن سحابيًا",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Surface(
                onClick = onTogglePrivateMode,
                shape = RoundedCornerShape(999.dp),
                color = if (isPrivateMode) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("toggle_private_mode_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VisibilityOff,
                        contentDescription = if (isPrivateMode) "إيقاف الوضع الخاص" else "تفعيل الوضع الخاص",
                        tint = if (isPrivateMode) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isPrivateMode) "إلغاء الخاص" else "خاصة",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isPrivateMode) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        AnimatedVisibility(visible = isPrivateMode) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("private_mode_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "وضع المحادثة الخاصة مفعّل: لن تُحفظ الرسائل أو تُرفع للسحابة أو تُستخلص منها حقائق جديدة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AwarenessInspectorSheet(
    snapshot: LiveAwarenessSnapshot,
    onDismiss: () -> Unit,
    onOpenMemoryHub: () -> Unit,
    onTogglePinnedContext: (PinnedContextDoc) -> Unit,
    onDeletePinnedContext: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showRawPrompt by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconBadge(
                    icon = if (snapshot.isPrivateMode) Icons.Outlined.VisibilityOff else Icons.Outlined.Psychology,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    size = 42.dp,
                    iconSize = 22.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "مفتش الوعي السياقي المباشر",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (snapshot.isPrivateMode) "الوضع الخاص: تم إيقاف حقن الذاكرة والحفظ" else "ما يراه المساعد فعليًا عند إرسال سؤالك",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "إغلاق")
                }
            }

            // Live device & app awareness
            ModernSurfaceCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "السياق الحي للجهاز والتطبيق",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    AwarenessMetaRow(Icons.Outlined.Layers, "التبويب النشط", snapshot.activeTabLabel)
                    if (snapshot.currentTimeLabel.isNotBlank()) {
                        AwarenessMetaRow(Icons.Outlined.Schedule, "الوقت والتاريخ", snapshot.currentTimeLabel)
                    }
                    if (snapshot.batteryLabel.isNotBlank()) {
                        AwarenessMetaRow(Icons.Outlined.BatteryStd, "البطارية", snapshot.batteryLabel)
                    }
                    if (snapshot.networkLabel.isNotBlank()) {
                        AwarenessMetaRow(Icons.Outlined.Wifi, "الشبكة", snapshot.networkLabel)
                    }
                }
            }

            // Profile & stats
            ModernSurfaceCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.PersonOutline, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = snapshot.activeProfile?.displayName?.takeIf { it.isNotBlank() }?.let { "الملف الشخصي: $it" }
                                ?: "الملف الشخصي: غير مخصّص بعد",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill("${snapshot.selectedMemories.size}/${snapshot.totalMemoryCount} ذاكرة", MaterialTheme.colorScheme.primary)
                        StatusPill("${snapshot.matchedSessions.size}/${snapshot.totalSessionCount} جلسة", MaterialTheme.colorScheme.secondary)
                        StatusPill("${snapshot.recentNotes.size} ملاحظة", MaterialTheme.colorScheme.tertiary)
                        StatusPill("${snapshot.activeTasksSummary.size} مهمة", MaterialTheme.colorScheme.primary)
                        StatusPill("${snapshot.recentAgentSummaries.size} ملخص وكيل", MaterialTheme.colorScheme.secondary)
                    }
                }
            }

            if (snapshot.selectedMemories.isNotEmpty()) {
                ModernSurfaceCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "الذكريات المضمّنة حاليًا",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        snapshot.selectedMemories.take(6).forEach { mem ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Text(
                                    text = mem.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (snapshot.activePinnedContext.isNotEmpty()) {
                ModernSurfaceCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "الملفات والمقتطفات المثبّتة النشطة",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        snapshot.activePinnedContext.forEach { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.PushPin, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = item.active,
                                    onCheckedChange = { onTogglePinnedContext(item) }
                                )
                                IconButton(onClick = { onDeletePinnedContext(item.id) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "حذف السياق",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible raw prompt preview
            Surface(
                onClick = { showRawPrompt = !showRawPrompt },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("toggle_raw_context_preview")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = "معاينة السياق المرسل للنموذج",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showRawPrompt) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null
                        )
                    }
                    AnimatedVisibility(visible = showRawPrompt) {
                        Text(
                            text = snapshot.composedPromptBlock.ifBlank { "لا يوجد سياق محقون حاليًا." },
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }
            }

            Button(
                onClick = {
                    onDismiss()
                    onOpenMemoryHub()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("inspector_open_memory_hub_button")
            ) {
                Icon(Icons.Outlined.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("إدارة الذاكرة والملف الشخصي")
            }
        }
    }
}

@Composable
private fun AwarenessMetaRow(icon: ImageVector, label: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoryEditorDialog(
    existing: MemoryFactDoc?,
    onDismiss: () -> Unit,
    onSave: (text: String, category: MemoryCategory, importance: Int, pinned: Boolean) -> Unit
) {
    var text by remember(existing) { mutableStateOf(existing?.text.orEmpty()) }
    var category by remember(existing) { mutableStateOf(MemoryCategory.fromKey(existing?.category)) }
    var importance by remember(existing) { mutableIntStateOf((existing?.importance ?: 3L).toInt().coerceIn(1, 5)) }
    var pinned by remember(existing) { mutableStateOf(existing?.pinned ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text(if (existing == null) "إضافة معلومة للذاكرة" else "تعديل المعلومة", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("نص المعلومة") },
                    placeholder = { Text("مثال: أفضّل الردود العربية المختصرة مع أمثلة عملية.") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_editor_text")
                )
                Text("التصنيف", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MemoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("الأهمية", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Row {
                        (1..5).forEach { level ->
                            IconButton(onClick = { importance = level }) {
                                Icon(
                                    imageVector = if (level <= importance) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                                    contentDescription = "أهمية $level",
                                    tint = if (level <= importance) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("تثبيت دائم في السياق", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("تُحقن في كل محادثة جديدة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(text, category, importance, pinned) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("memory_editor_save")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun PinnedContextEditorDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, content: String, kind: PinnedContextKind) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(PinnedContextKind.MANUAL_SNIPPET) }
    var fileError by remember { mutableStateOf<String?>(null) }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching { readTextFromUri(context, uri) }
                .onSuccess { (fileName, text) ->
                    title = title.ifBlank { fileName }
                    content = text
                    kind = PinnedContextKind.WORKSPACE_FILE
                    fileError = null
                }
                .onFailure {
                    fileError = "تعذر قراءة الملف. تأكد أنه ملف نصي صالح."
                }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("تثبيت سياق أو ملف", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = kind == PinnedContextKind.MANUAL_SNIPPET,
                        onClick = { kind = PinnedContextKind.MANUAL_SNIPPET },
                        label = { Text(PinnedContextKind.MANUAL_SNIPPET.label) }
                    )
                    FilterChip(
                        selected = kind == PinnedContextKind.WORKSPACE_FILE,
                        onClick = { kind = PinnedContextKind.WORKSPACE_FILE },
                        label = { Text(PinnedContextKind.WORKSPACE_FILE.label) }
                    )
                }
                OutlinedButton(
                    onClick = {
                        openDocLauncher.launch(
                            arrayOf("text/*", "application/json", "application/xml")
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pick_workspace_file_button")
                ) {
                    Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("استيراد محتوى ملف نصي")
                }
                if (!fileError.isNullOrBlank()) {
                    Text(
                        text = fileError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("العنوان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pinned_context_title")
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(12_000) },
                    label = { Text("المحتوى") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("pinned_context_content")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title.trim(), content.trim(), kind) },
                enabled = title.isNotBlank() && content.isNotBlank(),
                modifier = Modifier.testTag("pinned_context_save")
            ) {
                Text("تثبيت")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun NoteEditorDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("إضافة ملاحظة متزامنة", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("نص الملاحظة") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().testTag("note_editor_text")
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(text.trim()) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("note_editor_save")
            ) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun SessionReaderDialog(
    session: ChatSessionDoc,
    messages: List<SessionMessageDoc>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = session.title.ifBlank { "محادثة مؤرشفة" },
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 380.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                } else if (messages.isEmpty()) {
                    Text(
                        text = session.summary.ifBlank { "لا توجد رسائل متاحة للعرض." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(messages, key = { it.id.ifBlank { it.hashCode().toString() } }) { msg ->
                            val isUser = msg.role == "USER"
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isUser) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (isUser) "أنت" else (msg.agentRole ?: "Android AI"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = msg.content,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        },
        dismissButton = {
            TextButton(
                onClick = onDelete,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text("حذف الجلسة")
            }
        }
    )
}

private fun readTextFromUri(context: Context, uri: Uri): Pair<String, String> {
    var name = "workspace_file.txt"
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) name = cursor.getString(idx) ?: name
        }
    }
    val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
        reader.readText().take(12_000)
    }.orEmpty()
    require(text.isNotBlank()) { "Empty file" }
    return name to text
}
