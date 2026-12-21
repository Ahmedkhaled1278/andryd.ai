package ai.androidassistant.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.androidassistant.app.data.builder.AppProjectType
import ai.androidassistant.app.data.builder.GeneratedAppFile
import ai.androidassistant.app.data.builder.GeneratedAppProject
import ai.androidassistant.app.data.builder.ProjectRevision
import ai.androidassistant.app.ui.components.CopyIconButton
import ai.androidassistant.app.ui.components.ModernSurfaceCard
import ai.androidassistant.app.viewmodel.AppBuilderUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun quickUpgradeChipsFor(type: AppProjectType): List<String> = when (type) {
    AppProjectType.WEB_APP -> listOf(
        "أضف وضع ليلي/نهاري",
        "حسّن الألوان والتباين",
        "أضف حفظ تلقائي محلي",
        "أصلح أي أخطاء وحسّن التجاوب"
    )
    AppProjectType.ANDROID_COMPOSE -> listOf(
        "أضف دعم Material 3 Dynamic Color",
        "أضف حفظ البيانات بـ Room",
        "حسّن الأداء وإدارة الحالة",
        "أضف اختبارات وحدة وREADME"
    )
    AppProjectType.FLUTTER -> listOf(
        "أضف الوضع الداكن وتبديله",
        "حسّن تقسيم الويدجت والملفات",
        "أضف التحقق من المدخلات",
        "حدّث README بشرح التشغيل"
    )
}

@Composable
fun ColumnScope.FilesAndCodePanel(
    project: GeneratedAppProject,
    state: AppBuilderUiState,
    onSelectFile: (String) -> Unit,
    onStartEditing: () -> Unit,
    onCodeDraftChanged: (String) -> Unit,
    onCancelEditing: () -> Unit,
    onSaveCode: () -> Unit,
    onAddFile: (String) -> Unit,
    onDeleteFile: (String) -> Unit
) {
    val activeFile: GeneratedAppFile? = project.files.firstOrNull { it.path == state.selectedFilePath }
        ?: project.files.firstOrNull()
    var showAddFileDialog by remember { mutableStateOf(false) }
    var pendingDeleteFile by remember { mutableStateOf<String?>(null) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        project.files.forEach { file ->
            FilterChip(
                selected = activeFile?.path == file.path,
                onClick = { onSelectFile(file.path) },
                label = { Text(file.path.substringAfterLast('/'), maxLines = 1) },
                modifier = Modifier.testTag("studio_file_chip_${file.path}")
            )
        }
        Surface(
            onClick = { showAddFileDialog = true },
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("studio_add_file_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "إضافة ملف", modifier = Modifier.size(16.dp))
                Text("ملف", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (activeFile != null) {
        val isDirty = state.isEditingCode && state.codeDraft != activeFile.content
        ModernSurfaceCard(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = if (isDirty) "${activeFile.path} *" else activeFile.path,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isDirty) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (state.isEditingCode) {
                    IconButton(onClick = onCancelEditing, modifier = Modifier.testTag("studio_cancel_edit_code")) {
                        Icon(Icons.Outlined.Close, contentDescription = "إلغاء التعديل")
                    }
                    IconButton(
                        onClick = onSaveCode,
                        modifier = Modifier.testTag("studio_save_code_button")
                    ) {
                        Icon(
                            Icons.Outlined.Save,
                            contentDescription = "حفظ التعديلات",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    IconButton(onClick = onStartEditing, modifier = Modifier.testTag("studio_edit_code_button")) {
                        Icon(Icons.Outlined.Edit, contentDescription = "تعديل الكود")
                    }
                    CopyIconButton(
                        textToCopy = activeFile.content,
                        contentDescription = "نسخ كود الملف"
                    )
                    if (project.files.size > 1) {
                        IconButton(
                            onClick = { pendingDeleteFile = activeFile.path },
                            modifier = Modifier.testTag("studio_delete_file_button")
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "حذف الملف",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                if (state.isEditingCode) {
                    OutlinedTextField(
                        value = state.codeDraft,
                        onValueChange = onCodeDraftChanged,
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("studio_code_editor_input")
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f))
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Text(
                            text = activeFile.content,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

    if (showAddFileDialog) {
        var newPath by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFileDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("إضافة ملف جديد", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "أدخل اسم ومسار الملف النسبي داخل المشروع:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = newPath,
                            onValueChange = { newPath = it },
                            placeholder = { Text("e.g. app.js or lib/theme.dart") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("studio_new_file_path_input")
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newPath.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddFile(trimmed)
                        }
                        showAddFileDialog = false
                    },
                    modifier = Modifier.testTag("studio_confirm_add_file")
                ) {
                    Text("إضافة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddFileDialog = false }) { Text("إلغاء") }
            }
        )
    }

    pendingDeleteFile?.let { filePath ->
        AlertDialog(
            onDismissRequest = { pendingDeleteFile = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("حذف الملف؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف «$filePath» من المشروع (يمكنك التراجع من سجل الإصدارات).") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteFile = null
                        onDeleteFile(filePath)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteFile = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
fun ColumnScope.DevelopAndHistoryPanel(
    project: GeneratedAppProject,
    state: AppBuilderUiState,
    onModifyInputChanged: (String) -> Unit,
    onApplyModification: (String?) -> Unit,
    onCancelGeneration: () -> Unit,
    onRestoreRevision: (ProjectRevision) -> Unit
) {
    val quickChips = remember(project.type) { quickUpgradeChipsFor(project.type) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        state.lastDiff?.let { diff ->
            if (diff.hasChanges) {
                ModernSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = "ملخص آخر تغيير",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = diff.toArabicLine(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (project.summary.isNotBlank()) {
            ModernSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            ) {
                Text(
                    text = "آخر ملخص من الذكاء الاصطناعي",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = project.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        ModernSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "طوّر أو عدّل التطبيق بالذكاء الاصطناعي",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = state.modifyInput,
                    onValueChange = onModifyInputChanged,
                    placeholder = { Text("مثال: أضف شاشة إعدادات، غيّر التصميم للذهبي الداكن، أصلح الخطأ في زر الحفظ…") },
                    minLines = 3,
                    maxLines = 6,
                    enabled = !state.isGenerating,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_modify_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickChips.forEach { chip ->
                        Surface(
                            onClick = { if (!state.isGenerating) onModifyInputChanged(chip) },
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(chip, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                if (state.isGenerating) {
                    GeneratingBanner(
                        chars = state.generatedChars,
                        onCancel = onCancelGeneration
                    )
                } else {
                    Button(
                        onClick = { onApplyModification(null) },
                        enabled = state.modifyInput.trim().length >= 4,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("studio_apply_modify_button")
                    ) {
                        Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("تطبيق التعديل وتحديث المشروع", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (state.revisions.isNotEmpty()) {
            ModernSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "سجل الإصدارات والتراجع (${state.revisions.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    state.revisions.forEach { rev ->
                        val timeText = remember(rev.timestamp) {
                            if (rev.timestamp > 0L) {
                                SimpleDateFormat("d MMM • HH:mm", Locale.forLanguageTag("ar")).format(Date(rev.timestamp))
                            } else ""
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rev.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${rev.files.size} ملفات" + if (timeText.isNotEmpty()) " • $timeText" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = { onRestoreRevision(rev) },
                                enabled = !state.isGenerating,
                                modifier = Modifier.testTag("studio_restore_rev_${rev.id}")
                            ) {
                                Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("استعادة")
                            }
                        }
                    }
                }
            }
        }
    }
}
