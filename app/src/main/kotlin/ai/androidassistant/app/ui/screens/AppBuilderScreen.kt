package ai.androidassistant.app.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ai.androidassistant.app.data.builder.AppProjectExporter
import ai.androidassistant.app.data.builder.AppProjectSanitizer
import ai.androidassistant.app.data.builder.AppProjectType
import ai.androidassistant.app.data.builder.GeneratedAppFile
import ai.androidassistant.app.data.builder.GeneratedAppProject
import ai.androidassistant.app.data.builder.ProjectRevision
import ai.androidassistant.app.ui.components.ModernSurfaceCard
import ai.androidassistant.app.ui.components.SandboxedWebPreview
import ai.androidassistant.app.viewmodel.AppBuilderUiState
import ai.androidassistant.app.viewmodel.StudioWorkspaceTab
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val STARTER_TEMPLATES = listOf(
    "آلة حاسبة أنيقة" to "أنشئ آلة حاسبة علمية حديثة بالوضع الداكن مع سجل للعمليات السابقة وأزرار مريحة للمس.",
    "قائمة مهام يومية" to "أنشئ تطبيق قائمة مهام يومية مع تصنيفات (عمل، شخصي، عاجل) وشريط تقدم وحفظ تلقائي محلي.",
    "مؤقت بومودورو" to "أنشئ تطبيق مؤقت تركيز بومودورو دائري (25 دقيقة عمل / 5 راحة) مع إحصائية الجلسات اليومية.",
    "حاسبة مصروفات" to "أنشئ تطبيق متابعة المصروفات الشهرية مع إضافة عمليات وتصنيفات وملخص بياني دائري بسيط.",
    "عدّاد أذكار" to "أنشئ تطبيق عدّاد أذكار وسبحة إلكترونية بتصميم هادئ مع أذكار متعددة وهدف يومي وزر تصفير.",
    "لعبة إكس أو" to "أنشئ لعبة إكس أو (XO) بتصميم عصري مع خيار اللعب ضد صديق أو ضد الذكاء الاصطناعي وعداد للنتائج."
)

@Composable
fun AppBuilderScreen(
    state: AppBuilderUiState,
    onPromptChanged: (String) -> Unit,
    onModifyInputChanged: (String) -> Unit,
    onSelectType: (AppProjectType) -> Unit,
    onSelectWorkspaceTab: (StudioWorkspaceTab) -> Unit,
    onSelectFile: (String) -> Unit,
    onStartEditingCode: () -> Unit,
    onCodeDraftChanged: (String) -> Unit,
    onCancelEditingCode: () -> Unit,
    onSaveCodeDraft: () -> Unit,
    onAddFile: (String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onImportProjectUri: (android.net.Uri) -> Unit,
    onRestoreRevision: (ProjectRevision) -> Unit,
    onGenerateNew: (String?) -> Unit,
    onApplyModification: (String?) -> Unit,
    onCancelGeneration: () -> Unit,
    onOpenProject: (GeneratedAppProject) -> Unit,
    onCloseProject: () -> Unit,
    onDeleteProject: (String) -> Unit,
    onReloadPreview: () -> Unit,
    onToggleFullscreen: (Boolean) -> Unit,
    onSaveZipToUri: (GeneratedAppProject, android.net.Uri) -> Unit,
    onReportError: (String) -> Unit
) {
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<GeneratedAppProject?>(null) }
    var pendingSaveZipProject by remember { mutableStateOf<GeneratedAppProject?>(null) }

    val saveZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val project = pendingSaveZipProject
        pendingSaveZipProject = null
        if (uri != null && project != null) {
            onSaveZipToUri(project, uri)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportProjectUri(uri)
        }
    }

    val launchImport: () -> Unit = {
        runCatching {
            importLauncher.launch(
                arrayOf(
                    "application/zip",
                    "application/x-zip-compressed",
                    "text/html",
                    "text/plain",
                    "text/css",
                    "application/javascript",
                    "text/javascript",
                    "application/json",
                    "application/xml",
                    "text/xml",
                    "*/*"
                )
            )
        }.onFailure {
            onReportError("تعذر فتح متصفح الملفات للاستيراد.")
        }
    }

    val shareZip: (GeneratedAppProject) -> Unit = { project ->
        runCatching {
            val intent = AppProjectExporter.createShareZipIntent(context, project)
            context.startActivity(Intent.createChooser(intent, "تصدير ومشاركة المشروع (ZIP)"))
        }.onFailure { err ->
            onReportError(err.localizedMessage ?: "تعذر إنشاء ملف ZIP للمشاركة.")
        }
    }

    val shareHtml: (GeneratedAppProject) -> Unit = { project ->
        runCatching {
            val intent = AppProjectExporter.createShareHtmlIntent(context, project)
            context.startActivity(Intent.createChooser(intent, "مشاركة ملف التطبيق (HTML)"))
        }.onFailure { err ->
            onReportError(err.localizedMessage ?: "تعذر مشاركة ملف HTML.")
        }
    }

    val saveZip: (GeneratedAppProject) -> Unit = { project ->
        pendingSaveZipProject = project
        val fileName = AppProjectSanitizer.sanitizeExportFileName(project.name, "zip")
        runCatching {
            saveZipLauncher.launch(fileName)
        }.onFailure {
            pendingSaveZipProject = null
            onReportError("تعذر فتح نافذة حفظ الملف على جهازك.")
        }
    }

    val selected = state.selectedProject
    if (selected != null) {
        if (state.isFullscreenPreview && selected.type.supportsLivePreview) {
            FullscreenPreviewDialog(
                project = selected,
                reloadKey = state.previewReloadKey,
                onReload = onReloadPreview,
                onDismiss = { onToggleFullscreen(false) }
            )
        } else {
            BackHandler { onCloseProject() }
        }

        ProjectWorkspaceView(
            project = selected,
            state = state,
            onBack = onCloseProject,
            onSelectTab = onSelectWorkspaceTab,
            onSelectFile = onSelectFile,
            onStartEditingCode = onStartEditingCode,
            onCodeDraftChanged = onCodeDraftChanged,
            onCancelEditingCode = onCancelEditingCode,
            onSaveCodeDraft = onSaveCodeDraft,
            onAddFile = onAddFile,
            onDeleteFile = onDeleteFile,
            onRestoreRevision = onRestoreRevision,
            onModifyInputChanged = onModifyInputChanged,
            onApplyModification = onApplyModification,
            onCancelGeneration = onCancelGeneration,
            onReloadPreview = onReloadPreview,
            onOpenFullscreen = { onToggleFullscreen(true) },
            onShareZip = { shareZip(selected) },
            onSaveZip = { saveZip(selected) },
            onShareHtml = { shareHtml(selected) },
            onRequestDelete = { pendingDelete = selected }
        )
    } else {
        StudioHubView(
            state = state,
            onPromptChanged = onPromptChanged,
            onSelectType = onSelectType,
            onGenerateNew = onGenerateNew,
            onCancelGeneration = onCancelGeneration,
            onImportProject = launchImport,
            onOpenProject = onOpenProject,
            onShareZip = shareZip,
            onRequestDelete = { pendingDelete = it }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("حذف المشروع؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف «${target.name}» وجميع ملفاته من التطبيق نهائيًا.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDeleteProject(target.id)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_project_button")
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun StudioHubView(
    state: AppBuilderUiState,
    onPromptChanged: (String) -> Unit,
    onSelectType: (AppProjectType) -> Unit,
    onGenerateNew: (String?) -> Unit,
    onCancelGeneration: () -> Unit,
    onImportProject: () -> Unit,
    onOpenProject: (GeneratedAppProject) -> Unit,
    onShareZip: (GeneratedAppProject) -> Unit,
    onRequestDelete: (GeneratedAppProject) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 740.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ModernSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.tertiary
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Widgets,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "استوديو إنشاء التطبيقات",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "اصف فكرتك وسيبني الذكاء الاصطناعي التطبيق كاملًا مع معاينة حية وتصدير الكود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppProjectType.entries.forEach { type ->
                            FilterChip(
                                selected = state.selectedType == type,
                                onClick = { onSelectType(type) },
                                label = { Text(type.title, maxLines = 1) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (type.supportsLivePreview) Icons.Outlined.PlayArrow else Icons.Outlined.Code,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("studio_type_${type.key}")
                            )
                        }
                    }

                    Text(
                        text = state.selectedType.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = state.promptInput,
                        onValueChange = onPromptChanged,
                        placeholder = { Text("مثال: أنشئ تطبيق متابعة عادات يومية بتصميم عصري داكن مع رسم تقدم أسبوعي…") },
                        minLines = 3,
                        maxLines = 5,
                        enabled = !state.isGenerating,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_prompt_input")
                    )

                    if (state.isGenerating) {
                        GeneratingBanner(
                            chars = state.generatedChars,
                            onCancel = onCancelGeneration
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onGenerateNew(null) },
                                enabled = state.promptInput.trim().length >= 6 && !state.isImporting,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("studio_generate_button")
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("أنشئ التطبيق الآن", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onImportProject,
                                enabled = !state.isImporting,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("studio_import_project_button")
                            ) {
                                if (state.isImporting) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (state.isImporting) "جارٍ استيراد المشروع…" else "استيراد تطبيق أو مشروع للتعديل (ZIP / HTML)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "قوالب جاهزة للانطلاق",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    STARTER_TEMPLATES.forEach { (label, prompt) ->
                        Surface(
                            onClick = {
                                if (!state.isGenerating) {
                                    onPromptChanged(prompt)
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("studio_template_$label")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.AutoFixHigh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "مشاريعي (${state.projects.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (state.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }
            }
        }

        if (!state.isLoading && state.projects.isEmpty()) {
            item {
                ModernSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Code,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "لا توجد مشاريع محفوظة بعد",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "اختر قالبًا سريعًا أو اكتب فكرة تطبيقك بالأعلى لبناء أول مشروع لك.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.projects, key = { it.id }) { project ->
                ProjectListCard(
                    project = project,
                    onOpen = { onOpenProject(project) },
                    onShareZip = { onShareZip(project) },
                    onDelete = { onRequestDelete(project) }
                )
            }
        }
    }
}

@Composable
private fun ProjectListCard(
    project: GeneratedAppProject,
    onOpen: () -> Unit,
    onShareZip: () -> Unit,
    onDelete: () -> Unit
) {
    val dateLabel = remember(project.updatedAt) {
        SimpleDateFormat("d MMM • HH:mm", Locale.forLanguageTag("ar")).format(Date(project.updatedAt))
    }
    ModernSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_project_card_${project.id}"),
        onClick = onOpen
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (project.type.supportsLivePreview) Icons.Outlined.PlayArrow else Icons.Outlined.Code,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${project.type.shortLabel} • ${project.files.size} ملفات • $dateLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onShareZip,
                    modifier = Modifier.testTag("studio_share_zip_${project.id}")
                ) {
                    Icon(Icons.Outlined.FolderZip, contentDescription = "مشاركة ZIP")
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("studio_delete_${project.id}")
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "حذف المشروع",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            if (project.description.isNotBlank()) {
                Text(
                    text = project.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProjectWorkspaceView(
    project: GeneratedAppProject,
    state: AppBuilderUiState,
    onBack: () -> Unit,
    onSelectTab: (StudioWorkspaceTab) -> Unit,
    onSelectFile: (String) -> Unit,
    onStartEditingCode: () -> Unit,
    onCodeDraftChanged: (String) -> Unit,
    onCancelEditingCode: () -> Unit,
    onSaveCodeDraft: () -> Unit,
    onAddFile: (String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onRestoreRevision: (ProjectRevision) -> Unit,
    onModifyInputChanged: (String) -> Unit,
    onApplyModification: (String?) -> Unit,
    onCancelGeneration: () -> Unit,
    onReloadPreview: () -> Unit,
    onOpenFullscreen: () -> Unit,
    onShareZip: () -> Unit,
    onSaveZip: () -> Unit,
    onShareHtml: () -> Unit,
    onRequestDelete: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Workspace header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("studio_back_to_hub")
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "العودة للمشاريع")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${project.type.title} • ${project.files.size} ملفات",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onSaveZip, modifier = Modifier.testTag("studio_save_zip_button")) {
                Icon(Icons.Outlined.Download, contentDescription = "حفظ ZIP")
            }
            IconButton(onClick = onShareZip, modifier = Modifier.testTag("studio_share_zip_button")) {
                Icon(Icons.Outlined.Share, contentDescription = "مشاركة ZIP")
            }
            IconButton(onClick = onRequestDelete, modifier = Modifier.testTag("studio_workspace_delete")) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "حذف المشروع",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }

        // Segmented workspace mode bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            StudioWorkspaceTab.entries.forEach { tab ->
                val selected = state.workspaceTab == tab
                Surface(
                    onClick = { onSelectTab(tab) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .testTag("studio_tab_${tab.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Tab content
        when (state.workspaceTab) {
            StudioWorkspaceTab.PREVIEW -> {
                if (project.type.supportsLivePreview) {
                    val previewHtml = remember(project.id, project.updatedAt, project.files) {
                        AppProjectSanitizer.buildSandboxedHtml(project)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "معاينة معزولة آمنة",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = onShareHtml, modifier = Modifier.testTag("studio_share_html")) {
                            Icon(Icons.Outlined.Share, contentDescription = "مشاركة HTML")
                        }
                        IconButton(onClick = onReloadPreview, modifier = Modifier.testTag("studio_reload_preview")) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "إعادة تشغيل المعاينة")
                        }
                        IconButton(onClick = onOpenFullscreen, modifier = Modifier.testTag("studio_fullscreen_preview")) {
                            Icon(Icons.Outlined.Fullscreen, contentDescription = "ملء الشاشة")
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(22.dp)
                            )
                    ) {
                        SandboxedWebPreview(
                            html = previewHtml,
                            reloadKey = state.previewReloadKey,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    NonPreviewProjectCard(
                        project = project,
                        onOpenFiles = { onSelectTab(StudioWorkspaceTab.FILES) },
                        onSaveZip = onSaveZip,
                        onShareZip = onShareZip
                    )
                }
            }

            StudioWorkspaceTab.FILES -> FilesAndCodePanel(
                project = project,
                state = state,
                onSelectFile = onSelectFile,
                onStartEditing = onStartEditingCode,
                onCodeDraftChanged = onCodeDraftChanged,
                onCancelEditing = onCancelEditingCode,
                onSaveCode = onSaveCodeDraft,
                onAddFile = onAddFile,
                onDeleteFile = onDeleteFile
            )

            StudioWorkspaceTab.MODIFY -> DevelopAndHistoryPanel(
                project = project,
                state = state,
                onModifyInputChanged = onModifyInputChanged,
                onApplyModification = onApplyModification,
                onCancelGeneration = onCancelGeneration,
                onRestoreRevision = onRestoreRevision
            )
        }
    }
}

@Composable
private fun NonPreviewProjectCard(
    project: GeneratedAppProject,
    onOpenFiles: () -> Unit,
    onSaveZip: () -> Unit,
    onShareZip: () -> Unit
) {
    ModernSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Outlined.Code,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Column {
                    Text(
                        text = "مشروع ${project.type.title} جاهز للتصدير",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${project.files.size} ملفات مصدرية منظّمة",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "لا يمكن بناء أو تشغيل ملفات ${project.type.shortLabel} مباشرة داخل الهاتف دون مترجم خارجي. يمكنك استعراض ونسخ جميع ملفات الكود أو تصدير المشروع كملف ZIP وفتحه مباشرة في ${if (project.type == AppProjectType.ANDROID_COMPOSE) "Android Studio" else "VS Code / Flutter"}.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (project.summary.isNotBlank()) {
                Text(
                    text = project.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onSaveZip,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("حفظ ZIP")
                }
                FilledTonalButton(
                    onClick = onShareZip,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مشاركة")
                }
            }
            OutlinedButton(
                onClick = onOpenFiles,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Outlined.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("استعراض جميع الملفات والكود")
            }
        }
    }
}

@Composable
internal fun GeneratingBanner(
    chars: Int,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(
                    text = if (chars > 0) "جارٍ كتابة الكود… ($chars حرف)" else "جارٍ تصميم هيكل التطبيق…",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
            TextButton(
                onClick = onCancel,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("studio_cancel_generation")
            ) {
                Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("إيقاف")
            }
        }
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun FullscreenPreviewDialog(
    project: GeneratedAppProject,
    reloadKey: Int,
    onReload: () -> Unit,
    onDismiss: () -> Unit
) {
    val html = remember(project.id, project.updatedAt, project.files) {
        AppProjectSanitizer.buildSandboxedHtml(project)
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("studio_close_fullscreen")) {
                        Icon(Icons.Outlined.Close, contentDescription = "إغلاق ملء الشاشة")
                    }
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onReload) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "إعادة تشغيل")
                    }
                }
                SandboxedWebPreview(
                    html = html,
                    reloadKey = reloadKey,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}
