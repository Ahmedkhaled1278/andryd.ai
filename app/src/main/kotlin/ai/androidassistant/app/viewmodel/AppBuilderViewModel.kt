package ai.androidassistant.app.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import ai.androidassistant.app.data.AppDatabase
import ai.androidassistant.app.data.builder.AppGeneratorService
import ai.androidassistant.app.data.builder.AppProjectCodec
import ai.androidassistant.app.data.builder.AppProjectDiff
import ai.androidassistant.app.data.builder.AppProjectExporter
import ai.androidassistant.app.data.builder.AppProjectImporter
import ai.androidassistant.app.data.builder.AppProjectSanitizer
import ai.androidassistant.app.data.builder.AppProjectType
import ai.androidassistant.app.data.builder.AppRevisionStore
import ai.androidassistant.app.data.builder.GeneratedAppFile
import ai.androidassistant.app.data.builder.GeneratedAppProject
import ai.androidassistant.app.data.builder.ProjectDiffSummary
import ai.androidassistant.app.data.builder.ProjectRevision
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "AppBuilderVM"

enum class StudioWorkspaceTab(val label: String) {
    PREVIEW("معاينة حيّة"),
    FILES("الملفات والكود"),
    MODIFY("تطوير بالذكاء")
}

data class AppBuilderUiState(
    val projects: List<GeneratedAppProject> = emptyList(),
    val selectedProjectId: String? = null,
    val selectedFilePath: String? = null,
    val selectedType: AppProjectType = AppProjectType.WEB_APP,
    val workspaceTab: StudioWorkspaceTab = StudioWorkspaceTab.PREVIEW,
    val promptInput: String = "",
    val modifyInput: String = "",
    val isLoading: Boolean = true,
    val isImporting: Boolean = false,
    val isGenerating: Boolean = false,
    val generatedChars: Int = 0,
    val previewReloadKey: Int = 0,
    val isFullscreenPreview: Boolean = false,
    val isEditingCode: Boolean = false,
    val codeDraft: String = "",
    val revisions: List<ProjectRevision> = emptyList(),
    val lastDiff: ProjectDiffSummary? = null,
    val notice: String? = null,
    val error: String? = null
) {
    val selectedProject: GeneratedAppProject?
        get() = projects.firstOrNull { it.id == selectedProjectId }
}

class AppBuilderViewModel(
    private val appContext: Context,
    private val generator: AppGeneratorService = AppGeneratorService()
) : ViewModel() {

    private val _state = MutableStateFlow(AppBuilderUiState())
    val state: StateFlow<AppBuilderUiState> = _state.asStateFlow()
    private var activeJob: Job? = null
    private val dao by lazy { AppDatabase.get(appContext).generatedApps() }
    private val revisionStore by lazy { AppRevisionStore(appContext) }

    init {
        loadProjects()
    }

    private fun loadProjects() {
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = runCatching {
                dao.all().map { AppProjectCodec.toModel(it) }
            }.getOrElse { err ->
                Log.e(TAG, "Failed to load saved projects", err)
                emptyList()
            }
            _state.update { it.copy(projects = loaded, isLoading = false) }
        }
    }

    fun onPromptChanged(value: String) {
        _state.update { it.copy(promptInput = value) }
    }

    fun onModifyInputChanged(value: String) {
        _state.update { it.copy(modifyInput = value) }
    }

    fun onSelectType(type: AppProjectType) {
        _state.update { it.copy(selectedType = type) }
    }

    fun onSelectWorkspaceTab(tab: StudioWorkspaceTab) {
        _state.update { it.copy(workspaceTab = tab) }
    }

    fun onSelectFile(path: String) {
        _state.update {
            it.copy(
                selectedFilePath = path,
                isEditingCode = false,
                codeDraft = ""
            )
        }
    }

    fun startEditingCurrentFile() {
        val project = _state.value.selectedProject ?: return
        val file = project.files.firstOrNull { it.path == _state.value.selectedFilePath }
            ?: project.files.firstOrNull()
            ?: return
        _state.update {
            it.copy(
                selectedFilePath = file.path,
                isEditingCode = true,
                codeDraft = file.content,
                error = null
            )
        }
    }

    fun onCodeDraftChanged(text: String) {
        if (text.length <= AppProjectSanitizer.MAX_FILE_CHARS) {
            _state.update { it.copy(codeDraft = text) }
        }
    }

    fun cancelEditingCode() {
        _state.update { it.copy(isEditingCode = false, codeDraft = "") }
    }

    fun saveCodeDraft() {
        val st = _state.value
        val project = st.selectedProject ?: return
        val targetPath = st.selectedFilePath ?: project.files.firstOrNull()?.path ?: return
        val newContent = st.codeDraft
        val updatedFiles = project.files.map { file ->
            if (file.path == targetPath) file.copy(content = newContent) else file
        }
        val diff = AppProjectDiff.compute(project.files, updatedFiles)
        if (!diff.hasChanges) {
            _state.update { it.copy(isEditingCode = false, codeDraft = "", notice = "لا توجد تغييرات لحفظها.") }
            return
        }
        val updatedProject = project.copy(
            files = updatedFiles,
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            val revisions = withContext(Dispatchers.IO) {
                val savedRevs = revisionStore.saveSnapshot(project, "قبل تعديل $targetPath")
                dao.upsert(AppProjectCodec.toEntity(updatedProject))
                savedRevs
            }
            _state.update { cur ->
                val list = cur.projects.map { if (it.id == updatedProject.id) updatedProject else it }
                    .sortedByDescending { it.updatedAt }
                cur.copy(
                    projects = list,
                    isEditingCode = false,
                    codeDraft = "",
                    revisions = revisions,
                    lastDiff = diff,
                    previewReloadKey = cur.previewReloadKey + 1,
                    notice = "تم حفظ «$targetPath» وتحديث المعاينة."
                )
            }
        }
    }

    fun addFileToProject(rawPath: String) {
        val project = _state.value.selectedProject ?: return
        val safePath = AppProjectSanitizer.sanitizeRelativePath(rawPath)
        if (safePath == null) {
            _state.update { it.copy(error = "مسار الملف غير صالح. مثال: app.js أو lib/home.dart") }
            return
        }
        if (project.files.size >= AppProjectSanitizer.MAX_FILES) {
            _state.update { it.copy(error = "وصل المشروع للحد الأقصى (${AppProjectSanitizer.MAX_FILES} ملفًا).") }
            return
        }
        if (project.files.any { it.path.equals(safePath, ignoreCase = true) }) {
            _state.update { it.copy(error = "يوجد ملف بنفس الاسم داخل المشروع.") }
            return
        }
        val lang = AppProjectSanitizer.inferLanguage(safePath)
        val starterContent = when (lang) {
            "html" -> "<!DOCTYPE html>\n<html lang=\"ar\" dir=\"rtl\">\n<head><meta charset=\"UTF-8\"><title>صفحة جديدة</title></head>\n<body>\n  <h1>مرحبًا</h1>\n</body>\n</html>\n"
            "css" -> "/* أنماط مخصصة */\n"
            "javascript" -> "// منطق JavaScript\n"
            "kotlin" -> "// كود Kotlin\n"
            "dart" -> "// كود Dart / Flutter\n"
            else -> ""
        }
        val newFile = GeneratedAppFile(path = safePath, language = lang, content = starterContent)
        val updatedFiles = project.files + newFile
        val diff = AppProjectDiff.compute(project.files, updatedFiles)
        val updatedProject = project.copy(files = updatedFiles, updatedAt = System.currentTimeMillis())

        viewModelScope.launch {
            val revisions = withContext(Dispatchers.IO) {
                val savedRevs = revisionStore.saveSnapshot(project, "قبل إضافة $safePath")
                dao.upsert(AppProjectCodec.toEntity(updatedProject))
                savedRevs
            }
            _state.update { cur ->
                val list = cur.projects.map { if (it.id == updatedProject.id) updatedProject else it }
                    .sortedByDescending { it.updatedAt }
                cur.copy(
                    projects = list,
                    selectedFilePath = safePath,
                    isEditingCode = true,
                    codeDraft = starterContent,
                    revisions = revisions,
                    lastDiff = diff,
                    notice = "تمت إضافة الملف «$safePath»."
                )
            }
        }
    }

    fun deleteFileFromProject(path: String) {
        val project = _state.value.selectedProject ?: return
        if (project.files.size <= 1) {
            _state.update { it.copy(error = "يجب أن يحتوي المشروع على ملف واحد على الأقل.") }
            return
        }
        val updatedFiles = project.files.filterNot { it.path == path }
        if (updatedFiles.size == project.files.size) return
        val newEntry = if (project.entryFile == path) updatedFiles.first().path else project.entryFile
        val diff = AppProjectDiff.compute(project.files, updatedFiles)
        val updatedProject = project.copy(
            files = updatedFiles,
            entryFile = newEntry,
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            val revisions = withContext(Dispatchers.IO) {
                val savedRevs = revisionStore.saveSnapshot(project, "قبل حذف $path")
                dao.upsert(AppProjectCodec.toEntity(updatedProject))
                savedRevs
            }
            _state.update { cur ->
                val list = cur.projects.map { if (it.id == updatedProject.id) updatedProject else it }
                    .sortedByDescending { it.updatedAt }
                cur.copy(
                    projects = list,
                    selectedFilePath = newEntry,
                    isEditingCode = false,
                    codeDraft = "",
                    revisions = revisions,
                    lastDiff = diff,
                    previewReloadKey = cur.previewReloadKey + 1,
                    notice = "تم حذف الملف «$path»."
                )
            }
        }
    }

    fun importProjectFromUri(context: Context, uri: Uri) {
        if (_state.value.isImporting || _state.value.isGenerating) return
        val appCtx = context.applicationContext
        viewModelScope.launch {
            _state.update { it.copy(isImporting = true, error = null) }
            try {
                val imported = withContext(Dispatchers.IO) {
                    val project = AppProjectImporter.importFromUri(appCtx, uri)
                    dao.upsert(AppProjectCodec.toEntity(project))
                    project
                }
                val defaultTab = if (imported.type.supportsLivePreview) StudioWorkspaceTab.PREVIEW else StudioWorkspaceTab.FILES
                _state.update { st ->
                    st.copy(
                        projects = listOf(imported) + st.projects.filterNot { it.id == imported.id },
                        selectedProjectId = imported.id,
                        selectedFilePath = imported.entryFile,
                        workspaceTab = defaultTab,
                        isEditingCode = false,
                        codeDraft = "",
                        revisions = emptyList(),
                        lastDiff = null,
                        isImporting = false,
                        previewReloadKey = st.previewReloadKey + 1,
                        notice = "تم استيراد «${imported.name}» (${imported.files.size} ملفات) بنجاح!"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Import failed", e)
                _state.update {
                    it.copy(
                        isImporting = false,
                        error = e.localizedMessage ?: "تعذر استيراد المشروع."
                    )
                }
            }
        }
    }

    fun restoreRevision(revision: ProjectRevision) {
        val project = _state.value.selectedProject ?: return
        val diff = AppProjectDiff.compute(project.files, revision.files)
        val restored = project.copy(
            files = revision.files,
            entryFile = revision.entryFile,
            summary = revision.summary.ifBlank { "تمت استعادة النسخة: ${revision.label}" },
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            val updatedRevisions = withContext(Dispatchers.IO) {
                val savedRevs = revisionStore.saveSnapshot(project, "قبل استعادة: ${revision.label}")
                dao.upsert(AppProjectCodec.toEntity(restored))
                savedRevs
            }
            _state.update { cur ->
                val list = cur.projects.map { if (it.id == restored.id) restored else it }
                    .sortedByDescending { it.updatedAt }
                cur.copy(
                    projects = list,
                    selectedFilePath = restored.entryFile,
                    isEditingCode = false,
                    codeDraft = "",
                    revisions = updatedRevisions,
                    lastDiff = diff,
                    previewReloadKey = cur.previewReloadKey + 1,
                    notice = "تمت استعادة النسخة «${revision.label}»."
                )
            }
        }
    }

    fun toggleFullscreenPreview(fullscreen: Boolean) {
        _state.update { it.copy(isFullscreenPreview = fullscreen) }
    }

    fun reloadPreview() {
        _state.update { it.copy(previewReloadKey = it.previewReloadKey + 1) }
    }

    fun openProject(project: GeneratedAppProject) {
        val defaultTab = if (project.type.supportsLivePreview) StudioWorkspaceTab.PREVIEW else StudioWorkspaceTab.FILES
        _state.update {
            it.copy(
                selectedProjectId = project.id,
                selectedFilePath = project.entryFile.ifBlank { project.files.firstOrNull()?.path },
                workspaceTab = defaultTab,
                modifyInput = "",
                isEditingCode = false,
                codeDraft = "",
                revisions = emptyList(),
                lastDiff = null,
                isFullscreenPreview = false,
                error = null
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val loadedRevs = revisionStore.loadRevisions(project.id)
            _state.update { st ->
                if (st.selectedProjectId == project.id) st.copy(revisions = loadedRevs) else st
            }
        }
    }

    fun closeProject() {
        _state.update {
            it.copy(
                selectedProjectId = null,
                selectedFilePath = null,
                isEditingCode = false,
                codeDraft = "",
                revisions = emptyList(),
                lastDiff = null,
                isFullscreenPreview = false
            )
        }
    }

    fun cancelGeneration() {
        activeJob?.cancel()
        activeJob = null
        _state.update { it.copy(isGenerating = false, generatedChars = 0, notice = "تم إيقاف إنشاء التطبيق.") }
    }

    fun generateNewApp(overridePrompt: String? = null) {
        if (_state.value.isGenerating) return
        val prompt = (overridePrompt ?: _state.value.promptInput).trim()
        if (prompt.length < 6) {
            _state.update { it.copy(error = "اكتب فكرة التطبيق بوضوح (6 أحرف على الأقل).") }
            return
        }
        val type = _state.value.selectedType
        activeJob = viewModelScope.launch {
            _state.update { it.copy(isGenerating = true, generatedChars = 0, error = null) }
            try {
                val project = generator.createProject(
                    prompt = prompt,
                    type = type,
                    onProgressChars = { count ->
                        _state.update { it.copy(generatedChars = count) }
                    }
                )
                withContext(Dispatchers.IO) {
                    dao.upsert(AppProjectCodec.toEntity(project))
                }
                val defaultTab = if (project.type.supportsLivePreview) StudioWorkspaceTab.PREVIEW else StudioWorkspaceTab.FILES
                _state.update { st ->
                    val updated = listOf(project) + st.projects.filterNot { it.id == project.id }
                    st.copy(
                        projects = updated,
                        selectedProjectId = project.id,
                        selectedFilePath = project.entryFile,
                        workspaceTab = defaultTab,
                        promptInput = "",
                        isGenerating = false,
                        generatedChars = 0,
                        previewReloadKey = st.previewReloadKey + 1,
                        notice = "تم إنشاء «${project.name}» بنجاح!"
                    )
                }
            } catch (_: TimeoutCancellationException) {
                _state.update {
                    it.copy(
                        isGenerating = false,
                        generatedChars = 0,
                        error = "انتهت مهلة توليد التطبيق. جرّب وصفًا أبسط وأعد المحاولة."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate app", e)
                _state.update {
                    it.copy(
                        isGenerating = false,
                        generatedChars = 0,
                        error = e.localizedMessage ?: "تعذر إنشاء التطبيق حاليًا."
                    )
                }
            } finally {
                activeJob = null
            }
        }
    }

    fun applyModification(overrideInstruction: String? = null) {
        if (_state.value.isGenerating) return
        val project = _state.value.selectedProject ?: return
        val instruction = (overrideInstruction ?: _state.value.modifyInput).trim()
        if (instruction.length < 4) {
            _state.update { it.copy(error = "اكتب التعديل الذي تريد تطبيقه على التطبيق.") }
            return
        }
        activeJob = viewModelScope.launch {
            _state.update { it.copy(isGenerating = true, generatedChars = 0, error = null) }
            try {
                val updatedProject = generator.modifyProject(
                    existing = project,
                    instruction = instruction,
                    onProgressChars = { count ->
                        _state.update { it.copy(generatedChars = count) }
                    }
                )
                val diff = AppProjectDiff.compute(project.files, updatedProject.files)
                val savedRevs = withContext(Dispatchers.IO) {
                    val revs = revisionStore.saveSnapshot(project, "قبل: ${instruction.take(40)}")
                    dao.upsert(AppProjectCodec.toEntity(updatedProject))
                    revs
                }
                val defaultTab = if (updatedProject.type.supportsLivePreview) StudioWorkspaceTab.PREVIEW else StudioWorkspaceTab.FILES
                _state.update { st ->
                    val updatedList = st.projects.map { if (it.id == updatedProject.id) updatedProject else it }
                        .sortedByDescending { it.updatedAt }
                    st.copy(
                        projects = updatedList,
                        selectedFilePath = updatedProject.entryFile,
                        workspaceTab = defaultTab,
                        modifyInput = "",
                        isEditingCode = false,
                        codeDraft = "",
                        revisions = savedRevs,
                        lastDiff = diff,
                        isGenerating = false,
                        generatedChars = 0,
                        previewReloadKey = st.previewReloadKey + 1,
                        notice = "تم تطوير «${updatedProject.name}» (${diff.toArabicLine()})!"
                    )
                }
            } catch (_: TimeoutCancellationException) {
                _state.update {
                    it.copy(
                        isGenerating = false,
                        generatedChars = 0,
                        error = "انتهت مهلة التعديل. حاول تقسيم التعديل إلى خطوة أصغر."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to modify app", e)
                _state.update {
                    it.copy(
                        isGenerating = false,
                        generatedChars = 0,
                        error = e.localizedMessage ?: "تعذر تعديل التطبيق."
                    )
                }
            } finally {
                activeJob = null
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { dao.deleteById(projectId) }
                revisionStore.deleteRevisions(projectId)
            }
            _state.update { st ->
                val remaining = st.projects.filterNot { it.id == projectId }
                st.copy(
                    projects = remaining,
                    selectedProjectId = if (st.selectedProjectId == projectId) null else st.selectedProjectId,
                    revisions = if (st.selectedProjectId == projectId) emptyList() else st.revisions,
                    lastDiff = if (st.selectedProjectId == projectId) null else st.lastDiff,
                    isFullscreenPreview = if (st.selectedProjectId == projectId) false else st.isFullscreenPreview,
                    notice = "تم حذف المشروع."
                )
            }
        }
    }

    fun clearAllLocalProjects() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { dao.clearAll() }
                revisionStore.clearAll()
            }
            _state.update {
                it.copy(
                    projects = emptyList(),
                    selectedProjectId = null,
                    selectedFilePath = null,
                    isEditingCode = false,
                    codeDraft = "",
                    revisions = emptyList(),
                    lastDiff = null,
                    isFullscreenPreview = false
                )
            }
        }
    }

    fun writeZipToUri(context: Context, project: GeneratedAppProject, uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        AppProjectExporter.writeZip(project, out)
                    } ?: error("تعذر فتح ملف الحفظ.")
                }.isSuccess
            }
            _state.update {
                if (ok) it.copy(notice = "تم حفظ مشروع «${project.name}» كملف ZIP بنجاح.")
                else it.copy(error = "تعذر حفظ ملف ZIP في المسار المختار.")
            }
        }
    }

    fun reportError(message: String) {
        _state.update { it.copy(error = message) }
    }

    fun clearNotices() {
        _state.update { it.copy(notice = null, error = null) }
    }
}

class AppBuilderViewModelFactory(context: Context) : ViewModelProvider.Factory {
    private val appContext = context.applicationContext

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AppBuilderViewModel::class.java)) {
            return AppBuilderViewModel(appContext) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
