package ai.androidassistant.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.androidassistant.app.R
import ai.androidassistant.app.data.AppFontOption
import ai.androidassistant.app.data.AppearanceMode
import ai.androidassistant.app.data.AppearanceSettings
import ai.androidassistant.app.ui.components.AgentHistorySheet
import ai.androidassistant.app.ui.components.ApprovalGateDialog
import ai.androidassistant.app.ui.components.AwarenessInspectorSheet
import ai.androidassistant.app.ui.components.ModernFloatingDock
import ai.androidassistant.app.ui.components.ambientBackdrop
import ai.androidassistant.app.ui.screens.AppBuilderScreen
import ai.androidassistant.app.ui.screens.ChatScreen
import ai.androidassistant.app.ui.screens.MemoryHubScreen
import ai.androidassistant.app.ui.screens.PhoneScreen
import ai.androidassistant.app.ui.screens.SettingsScreen
import ai.androidassistant.app.ui.theme.LocalSpatialConfig
import ai.androidassistant.app.viewmodel.AgentViewModel
import ai.androidassistant.app.viewmodel.AppBuilderViewModel
import ai.androidassistant.app.viewmodel.AssistantViewModel
import ai.androidassistant.app.viewmodel.MemoryViewModel
import ai.androidassistant.app.viewmodel.TaskStatus
import ai.androidassistant.app.voice.MasterCommandProcessor
import ai.androidassistant.app.voice.MasterVoiceService
import kotlinx.coroutines.launch

@Composable
fun AndroidAiApp(
    viewModel: AssistantViewModel,
    agentViewModel: AgentViewModel,
    memoryViewModel: MemoryViewModel,
    appBuilderViewModel: AppBuilderViewModel,
    appearanceSettings: AppearanceSettings,
    userEmail: String? = null,
    userDisplayName: String? = null,
    onSignOut: () -> Unit = {},
    onAppearanceModeChanged: (AppearanceMode) -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit,
    onSpatialDepthChanged: (Boolean) -> Unit = {},
    onHapticsChanged: (Boolean) -> Unit = {},
    onTextScaleChanged: (Float) -> Unit = {},
    onFontOptionChanged: (AppFontOption) -> Unit = {},
    onAutoReadRepliesChanged: (Boolean) -> Unit = {},
    onShowQuickSuggestionsChanged: (Boolean) -> Unit = {},
    onResetUiDefaults: () -> Unit = {}
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val agentState by agentViewModel.state.collectAsStateWithLifecycle()
    val memoryState by memoryViewModel.state.collectAsStateWithLifecycle()
    val studioState by appBuilderViewModel.state.collectAsStateWithLifecycle()
    val masterVoiceState by MasterVoiceService.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val initialVoicePrefs = remember { MasterVoiceService.loadPrefs(context) }
    var pendingWakeWord by remember { mutableStateOf(initialVoicePrefs.first) }
    var pendingTts by remember { mutableStateOf(initialVoicePrefs.second) }

    var currentTab by rememberSaveable { mutableStateOf(AppTab.CHAT) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showWipeAllDialog by remember { mutableStateOf(false) }
    var showWipeCloudDialog by remember { mutableStateOf(false) }
    var showAgentHistorySheet by remember { mutableStateOf(false) }
    var showAwarenessSheet by remember { mutableStateOf(false) }
    var committedAgentRunId by rememberSaveable { mutableStateOf<String?>(null) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()

    // Bind live awareness context provider to Chat, Agent, and Voice command processor.
    val buildPromptContext: (String) -> String = remember(viewModel, memoryViewModel) {
        { query ->
            val activeTasksSummary = viewModel.state.value.tasks
                .filter { it.status == TaskStatus.QUEUED || it.status == TaskStatus.RUNNING }
                .map { it.prompt.take(120) }
            memoryViewModel.buildAwarenessSnapshot(
                query = query,
                phoneSnapshot = viewModel.state.value.phoneSnapshot,
                activeTasksSummary = activeTasksSummary
            ).composedPromptBlock
        }
    }

    DisposableEffect(viewModel, agentViewModel, memoryViewModel) {
        viewModel.setContextProvider(buildPromptContext)
        agentViewModel.setContextProvider(buildPromptContext)
        MasterCommandProcessor.sharedContextProvider = buildPromptContext
        viewModel.onChatTurnCompleted = { userPrompt, assistantReply ->
            memoryViewModel.extractFromChatTurn(userPrompt, assistantReply)
        }
        onDispose {
            viewModel.onChatTurnCompleted = null
            MasterCommandProcessor.sharedContextProvider = null
        }
    }

    LaunchedEffect(memoryState.isPrivateMode) {
        viewModel.setPrivateMode(memoryState.isPrivateMode)
    }

    LaunchedEffect(currentTab) {
        memoryViewModel.setActiveTabLabel(currentTab.label)
    }

    val voicePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val audioGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (audioGranted) {
            MasterVoiceService.start(context, pendingWakeWord, pendingTts)
        } else {
            uiScope.launch {
                snackbarHostState.showSnackbar("يلزم منح إذن الميكروفون لتشغيل «$pendingWakeWord» في الخلفية.")
            }
        }
    }

    val toggleMasterVoice: (String, Boolean) -> Unit = { wake, tts ->
        val cleanWake = wake.trim().ifBlank { initialVoicePrefs.first }
        pendingWakeWord = cleanWake
        pendingTts = tts
        if (masterVoiceState.isRunning) {
            MasterVoiceService.stop(context)
        } else {
            val needsAudio = ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
            val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            if (needsAudio || needsNotif) {
                val perms = buildList {
                    if (needsAudio) add(Manifest.permission.RECORD_AUDIO)
                    if (needsNotif) add(Manifest.permission.POST_NOTIFICATIONS)
                }.toTypedArray()
                voicePermissionLauncher.launch(perms)
            } else {
                MasterVoiceService.start(context, cleanWake, tts)
            }
        }
    }

    val assistantRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshDeviceInfo()
    }

    val launchDefaultAssistantSetup: () -> Unit = {
        val intent = viewModel.getDefaultAssistantIntent()
        if (intent != null) {
            runCatching { assistantRoleLauncher.launch(intent) }
                .onFailure { viewModel.openSystemSettings("default_apps") }
        } else {
            viewModel.openSystemSettings("default_apps")
        }
    }

    val exportMemoryJson: () -> Unit = {
        val json = memoryViewModel.exportMemoryJson()
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Android AI Memory Export")
            putExtra(Intent.EXTRA_TEXT, json)
        }
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "تصدير الذاكرة السحابية"))
        }.onFailure {
            uiScope.launch { snackbarHostState.showSnackbar("تعذر فتح قائمة المشاركة.") }
        }
    }

    val navigateTo: (AppTab) -> Unit = { tab ->
        if (tab == AppTab.PHONE || tab == AppTab.SETTINGS) {
            viewModel.refreshDeviceInfo()
        }
        currentTab = tab
        uiScope.launch { drawerState.close() }
    }

    if (drawerState.isOpen) {
        BackHandler { uiScope.launch { drawerState.close() } }
    } else if (currentTab != AppTab.CHAT) {
        BackHandler { currentTab = AppTab.CHAT }
    }

    LaunchedEffect(state.notice, state.error) {
        val msg = state.error ?: state.notice
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissNotice()
        }
    }

    LaunchedEffect(memoryState.notice, memoryState.error) {
        val msg = memoryState.error ?: memoryState.notice
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            memoryViewModel.clearNotices()
        }
    }

    LaunchedEffect(studioState.notice, studioState.error) {
        val msg = studioState.error ?: studioState.notice
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            appBuilderViewModel.clearNotices()
        }
    }

    LaunchedEffect(memoryState.lastAutoSavedMemory) {
        val saved = memoryState.lastAutoSavedMemory ?: return@LaunchedEffect
        val res = snackbarHostState.showSnackbar(
            message = "تم حفظ في الذاكرة: ${saved.text.take(60)}",
            actionLabel = "تراجع"
        )
        if (res == SnackbarResult.ActionPerformed && saved.id.isNotBlank()) {
            memoryViewModel.deleteMemory(saved.id)
        }
        memoryViewModel.consumeAutoSavedMemory()
    }

    // Bridge completed Agent reports into shared AI chat & cloud memory summaries.
    LaunchedEffect(agentState.completedRunEvent?.id) {
        val completed = agentState.completedRunEvent ?: return@LaunchedEffect
        val summary = completed.summary?.trim().orEmpty()
        if (summary.isNotBlank()) {
            committedAgentRunId = completed.id
            viewModel.recordAgentCompletedReply(summary, completed.modelUsed)
            memoryViewModel.recordAgentRunSummary(
                runId = completed.id,
                goal = completed.goal,
                status = "SUCCEEDED",
                summary = summary,
                toolsUsed = completed.steps.mapNotNull { it.toolName }.distinct()
            )
        }
        agentViewModel.consumeCompletedRun()
    }

    val launchAgentInline: (String) -> Unit = { goal ->
        val cleanGoal = goal.trim()
        if (cleanGoal.isNotEmpty()) {
            if (agentState.isRunning) {
                uiScope.launch { snackbarHostState.showSnackbar("الوكيل ينفذ مهمة أخرى حاليًا، أوقفها أو انتظر انتهاءها.") }
            } else {
                committedAgentRunId = null
                viewModel.recordAgentUserMessage(cleanGoal)
                agentViewModel.launchGoal(cleanGoal)
            }
        }
    }

    val handleUnifiedSend: () -> Unit = {
        val prompt = state.input.trim()
        if (prompt.isNotEmpty() && viewModel.shouldRouteToAgent(prompt)) {
            launchAgentInline(prompt)
        } else {
            viewModel.send()
        }
    }

    val handleUnifiedQuickPrompt: (String) -> Unit = { prompt ->
        if (viewModel.shouldRouteToAgent(prompt)) {
            launchAgentInline(prompt)
        } else {
            viewModel.sendQuickPrompt(prompt)
        }
    }

    val handleUnifiedStop: () -> Unit = {
        if (agentState.isRunning) agentViewModel.stopActiveRun()
        if (state.isRunning) viewModel.stopActiveTask()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = stringResource(R.string.brand_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Surface(
                        onClick = {
                            if (state.messages.isNotEmpty()) showClearDialog = true
                            navigateTo(AppTab.CHAT)
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .height(48.dp)
                            .testTag("drawer_new_chat")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text("محادثة جديدة", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    NavigationDrawerItem(
                        label = { Text("المحادثة والوكيل") },
                        icon = { Icon(AppTab.CHAT.unselectedIcon, contentDescription = null) },
                        badge = {
                            if (agentState.isRunning) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.tertiary)
                                )
                            }
                        },
                        selected = currentTab == AppTab.CHAT,
                        onClick = { navigateTo(AppTab.CHAT) },
                        shape = RoundedCornerShape(999.dp),
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier.testTag(AppTab.CHAT.tag)
                    )

                    NavigationDrawerItem(
                        label = { Text("استوديو التطبيقات") },
                        icon = { Icon(Icons.Outlined.Widgets, contentDescription = null) },
                        badge = {
                            if (studioState.isGenerating) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.tertiary)
                                )
                            } else if (studioState.projects.isNotEmpty()) {
                                Text(
                                    text = "${studioState.projects.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        selected = currentTab == AppTab.STUDIO,
                        onClick = { navigateTo(AppTab.STUDIO) },
                        shape = RoundedCornerShape(999.dp),
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier.testTag(AppTab.STUDIO.tag)
                    )

                    NavigationDrawerItem(
                        label = { Text("الذاكرة والوعي") },
                        icon = { Icon(Icons.Outlined.Psychology, contentDescription = null) },
                        badge = {
                            if (memoryState.memories.isNotEmpty()) {
                                Text(
                                    text = "${memoryState.memories.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        selected = currentTab == AppTab.MEMORY,
                        onClick = { navigateTo(AppTab.MEMORY) },
                        shape = RoundedCornerShape(999.dp),
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier.testTag(AppTab.MEMORY.tag)
                    )

                    NavigationDrawerItem(
                        label = { Text("سجل مهام الوكيل") },
                        icon = { Icon(Icons.Outlined.History, contentDescription = null) },
                        badge = {
                            if (agentState.history.isNotEmpty()) {
                                Text(
                                    text = "${agentState.history.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        selected = false,
                        onClick = {
                            uiScope.launch { drawerState.close() }
                            showAgentHistorySheet = true
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("drawer_agent_history")
                    )

                    NavigationDrawerItem(
                        label = { Text("الهاتف و«$pendingWakeWord»") },
                        icon = {
                            Icon(
                                if (masterVoiceState.isRunning) Icons.Outlined.Mic else Icons.Outlined.PhoneAndroid,
                                contentDescription = null
                            )
                        },
                        badge = {
                            if (masterVoiceState.isRunning) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.tertiary)
                                )
                            }
                        },
                        selected = currentTab == AppTab.PHONE,
                        onClick = { navigateTo(AppTab.PHONE) },
                        shape = RoundedCornerShape(999.dp),
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier.testTag(AppTab.PHONE.tag)
                    )

                    Spacer(Modifier.weight(1f))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    NavigationDrawerItem(
                        label = { Text("الإعدادات والحساب") },
                        icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                        selected = currentTab == AppTab.SETTINGS,
                        onClick = { navigateTo(AppTab.SETTINGS) },
                        shape = RoundedCornerShape(999.dp),
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier.testTag(AppTab.SETTINGS.tag)
                    )
                }
            }
        }
    ) {
        Scaffold(
            modifier = Modifier.ambientBackdrop(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                GeminiTopBar(
                    currentTab = currentTab,
                    hasMessages = state.messages.isNotEmpty() || agentState.activeRun != null,
                    isAgentRunning = agentState.isRunning,
                    isPrivateMode = memoryState.isPrivateMode,
                    onMenuClick = { uiScope.launch { drawerState.open() } },
                    onBackClick = { currentTab = AppTab.CHAT },
                    onTogglePrivateMode = { memoryViewModel.setPrivateMode(!memoryState.isPrivateMode) },
                    onNewChatClick = { showClearDialog = true }
                )
            },
            bottomBar = {
                ModernFloatingDock(
                    currentTab = currentTab,
                    onSelectTab = navigateTo,
                    agentRunning = agentState.isRunning,
                    memoryCount = memoryState.memories.size,
                    studioGenerating = studioState.isGenerating
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding()),
                contentAlignment = Alignment.TopCenter
            ) {
                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "gemini_screen_switch"
                ) { tab ->
                    when (tab) {
                        AppTab.CHAT -> ChatScreen(
                            state = state,
                            agentState = agentState,
                            committedAgentRunId = committedAgentRunId,
                            masterVoiceActive = masterVoiceState.isRunning,
                            onToggleMasterVoice = { toggleMasterVoice(pendingWakeWord, pendingTts) },
                            onModeChanged = viewModel::setAssistantMode,
                            onInputChanged = viewModel::onInputChanged,
                            onSend = handleUnifiedSend,
                            onQuickPrompt = handleUnifiedQuickPrompt,
                            onLaunchAgentGoal = launchAgentInline,
                            onDismissAgentCard = {
                                committedAgentRunId = null
                                agentViewModel.clearCurrentRun()
                            },
                            onOpenAgentHistory = { showAgentHistorySheet = true },
                            onAttachImage = { uri -> viewModel.attachImageFromUri(context, uri) },
                            onClearImage = viewModel::clearAttachedImage,
                            onStopActive = handleUnifiedStop,
                            onCancelQueued = viewModel::cancelQueuedTask,
                            onClearFinishedTasks = viewModel::clearFinishedTasks,
                            onRetryLastFailed = viewModel::retryLastFailedPrompt,
                            onOpenSettings = { navigateTo(AppTab.SETTINGS) },
                            memoryCount = memoryState.memories.size,
                            pinnedContextCount = memoryState.pinnedContext.count { it.active },
                            isSyncingMemory = memoryState.isSyncing,
                            isExtractingMemory = memoryState.isExtracting,
                            showQuickSuggestions = appearanceSettings.showQuickSuggestions,
                            autoReadReplies = appearanceSettings.autoReadReplies,
                            onInspectAwareness = { showAwarenessSheet = true },
                            onTogglePrivateMode = { memoryViewModel.setPrivateMode(!memoryState.isPrivateMode) }
                        )
                        AppTab.STUDIO -> AppBuilderScreen(
                            state = studioState,
                            onPromptChanged = appBuilderViewModel::onPromptChanged,
                            onModifyInputChanged = appBuilderViewModel::onModifyInputChanged,
                            onSelectType = appBuilderViewModel::onSelectType,
                            onSelectWorkspaceTab = appBuilderViewModel::onSelectWorkspaceTab,
                            onSelectFile = appBuilderViewModel::onSelectFile,
                            onStartEditingCode = appBuilderViewModel::startEditingCurrentFile,
                            onCodeDraftChanged = appBuilderViewModel::onCodeDraftChanged,
                            onCancelEditingCode = appBuilderViewModel::cancelEditingCode,
                            onSaveCodeDraft = appBuilderViewModel::saveCodeDraft,
                            onAddFile = appBuilderViewModel::addFileToProject,
                            onDeleteFile = appBuilderViewModel::deleteFileFromProject,
                            onImportProjectUri = { uri ->
                                appBuilderViewModel.importProjectFromUri(context, uri)
                            },
                            onRestoreRevision = appBuilderViewModel::restoreRevision,
                            onGenerateNew = appBuilderViewModel::generateNewApp,
                            onApplyModification = appBuilderViewModel::applyModification,
                            onCancelGeneration = appBuilderViewModel::cancelGeneration,
                            onOpenProject = appBuilderViewModel::openProject,
                            onCloseProject = appBuilderViewModel::closeProject,
                            onDeleteProject = appBuilderViewModel::deleteProject,
                            onReloadPreview = appBuilderViewModel::reloadPreview,
                            onToggleFullscreen = appBuilderViewModel::toggleFullscreenPreview,
                            onSaveZipToUri = { project, uri ->
                                appBuilderViewModel.writeZipToUri(context, project, uri)
                            },
                            onReportError = appBuilderViewModel::reportError
                        )
                        AppTab.MEMORY -> MemoryHubScreen(
                            state = memoryState,
                            onSaveProfile = memoryViewModel::saveProfile,
                            onAddMemory = memoryViewModel::addMemory,
                            onUpdateMemory = memoryViewModel::updateMemory,
                            onToggleMemoryPinned = memoryViewModel::toggleMemoryPinned,
                            onDeleteMemory = memoryViewModel::deleteMemory,
                            onSearchQueryChanged = memoryViewModel::onSearchQueryChanged,
                            onCategoryFilterChanged = memoryViewModel::onCategoryFilterChanged,
                            onOpenSession = memoryViewModel::openSession,
                            onCloseSession = memoryViewModel::closeSession,
                            onDeleteSession = memoryViewModel::deleteSession,
                            onAddNote = memoryViewModel::addNote,
                            onDeleteNote = memoryViewModel::deleteNote,
                            onAddPinnedContext = memoryViewModel::addPinnedContext,
                            onTogglePinnedContextActive = memoryViewModel::togglePinnedContextActive,
                            onDeletePinnedContext = memoryViewModel::deletePinnedContext,
                            onDeleteAgentSummary = memoryViewModel::deleteAgentSummary,
                            onOpenInspector = { showAwarenessSheet = true }
                        )
                        AppTab.PHONE -> PhoneScreen(
                            state = state,
                            voiceState = masterVoiceState,
                            initialWakeWord = pendingWakeWord,
                            initialTtsEnabled = pendingTts,
                            onToggleMasterVoice = toggleMasterVoice,
                            onMasterPrefsChanged = { wake, tts ->
                                pendingWakeWord = wake
                                pendingTts = tts
                                MasterVoiceService.updatePrefs(context, wake, tts)
                            },
                            onRefreshDeviceInfo = viewModel::refreshDeviceInfo,
                            onRequestDefaultAssistant = launchDefaultAssistantSetup,
                            onToggleFlashlight = viewModel::setFlashlight,
                            onAdjustVolume = viewModel::adjustVolume,
                            onSetRingerMode = viewModel::setRingerMode,
                            onRunSampleCommand = { cmd -> viewModel.runQuickPhoneCommand(context, cmd) },
                            onOpenSettingsTarget = viewModel::openSystemSettings,
                            onOpenSystemApp = viewModel::openSystemApp
                        )
                        AppTab.SETTINGS -> SettingsScreen(
                            settings = state.cloudSettings,
                            appearance = appearanceSettings,
                            isDefaultAssistant = state.phoneSnapshot.isDefaultAssistant,
                            isOnline = state.isOnline,
                            connectionTest = state.connectionTest,
                            profile = memoryState.profile,
                            userEmail = userEmail,
                            userDisplayName = userDisplayName,
                            memoryCount = memoryState.memories.size,
                            sessionCount = memoryState.sessions.size,
                            pinnedCount = memoryState.pinnedContext.count { it.active },
                            wakeWord = pendingWakeWord,
                            voiceTtsEnabled = pendingTts,
                            masterVoiceRunning = masterVoiceState.isRunning,
                            onSave = viewModel::updateCloudSettings,
                            onTestCloudConnection = viewModel::testCloudConnection,
                            onSaveProfile = memoryViewModel::saveProfile,
                            onMasterPrefsChanged = { wake, tts ->
                                pendingWakeWord = wake
                                pendingTts = tts
                                MasterVoiceService.updatePrefs(context, wake, tts)
                            },
                            onToggleMasterVoice = toggleMasterVoice,
                            onExportMemory = exportMemoryJson,
                            onOpenMemoryHub = { navigateTo(AppTab.MEMORY) },
                            onClearFinishedTasks = viewModel::clearFinishedTasks,
                            onWipeCloudMemory = { showWipeCloudDialog = true },
                            onSignOut = onSignOut,
                            onRequestDefaultAssistant = launchDefaultAssistantSetup,
                            onAppearanceModeChanged = onAppearanceModeChanged,
                            onDynamicColorChanged = onDynamicColorChanged,
                            onSpatialDepthChanged = onSpatialDepthChanged,
                            onHapticsChanged = onHapticsChanged,
                            onTextScaleChanged = onTextScaleChanged,
                            onFontOptionChanged = onFontOptionChanged,
                            onAutoReadRepliesChanged = onAutoReadRepliesChanged,
                            onShowQuickSuggestionsChanged = onShowQuickSuggestionsChanged,
                            onResetUiDefaults = onResetUiDefaults,
                            onWipeAllData = { showWipeAllDialog = true }
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        val willArchive = !memoryState.isPrivateMode && state.messages.isNotEmpty()
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = if (willArchive) "أرشفة وبدء محادثة جديدة؟" else stringResource(R.string.clear_dialog_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (willArchive) {
                        "سيتم حفظ هذه المحادثة في الأرشيف السحابي قبل بدء محادثة جديدة."
                    } else {
                        stringResource(R.string.clear_dialog_body)
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (willArchive) {
                            memoryViewModel.archiveSession(state.messages) {
                                viewModel.clearConversation()
                            }
                        } else {
                            viewModel.clearConversation()
                        }
                        if (!agentState.isRunning) {
                            committedAgentRunId = null
                            agentViewModel.clearCurrentRun()
                        }
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = if (willArchive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_clear_button")
                ) {
                    Text(if (willArchive) "أرشفة وبدء" else stringResource(R.string.action_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showWipeCloudDialog) {
        AlertDialog(
            onDismissRequest = { showWipeCloudDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("مسح الذاكرة السحابية؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف الملف الشخصي وجميع الذكريات وأرشيف المحادثات والملاحظات والمحتوى المثبّت من حسابك نهائيًا.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showWipeCloudDialog = false
                        memoryViewModel.clearAllCloudData()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_wipe_cloud_button")
                ) {
                    Text("مسح السحابة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeCloudDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showWipeAllDialog) {
        AlertDialog(
            onDismissRequest = { showWipeAllDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("مسح جميع البيانات؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف المحادثات المحلية وسجل الوكيل والمهام والذاكرة السحابية بالكامل.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showWipeAllDialog = false
                        memoryViewModel.clearAllCloudData {
                            viewModel.clearAllStoredData(context) {
                                agentViewModel.clearHistory()
                                appBuilderViewModel.clearAllLocalProjects()
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_wipe_all_button")
                ) {
                    Text("مسح الكل")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeAllDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showAwarenessSheet) {
        val activeTasksSummary = state.tasks
            .filter { it.status == TaskStatus.QUEUED || it.status == TaskStatus.RUNNING }
            .map { it.prompt.take(120) }
        val snapshot = memoryViewModel.buildAwarenessSnapshot(
            query = state.input.ifBlank { state.messages.lastOrNull()?.content.orEmpty() },
            phoneSnapshot = state.phoneSnapshot,
            activeTasksSummary = activeTasksSummary
        )
        AwarenessInspectorSheet(
            snapshot = snapshot,
            onDismiss = { showAwarenessSheet = false },
            onOpenMemoryHub = { navigateTo(AppTab.MEMORY) },
            onTogglePinnedContext = memoryViewModel::togglePinnedContextActive,
            onDeletePinnedContext = memoryViewModel::deletePinnedContext
        )
    }

    if (showAgentHistorySheet) {
        AgentHistorySheet(
            history = agentState.history,
            onDismiss = { showAgentHistorySheet = false },
            onSelectRun = { run ->
                committedAgentRunId = null
                agentViewModel.selectHistoryRun(run)
                currentTab = AppTab.CHAT
            },
            onDeleteRun = agentViewModel::deleteHistoryRun,
            onClearAll = agentViewModel::clearHistory
        )
    }

    val activeApproval = agentState.pendingApproval ?: state.pendingApproval
    val isAgentApproval = agentState.pendingApproval != null
    activeApproval?.let { req ->
        ApprovalGateDialog(
            request = req,
            isAgentApproval = isAgentApproval,
            onResolve = { approved ->
                if (isAgentApproval) agentViewModel.resolveApproval(approved)
                else viewModel.resolveApproval(approved)
            }
        )
    }
}

@Composable
private fun GeminiTopBar(
    currentTab: AppTab,
    hasMessages: Boolean,
    isAgentRunning: Boolean = false,
    isPrivateMode: Boolean = false,
    onMenuClick: () -> Unit,
    onBackClick: () -> Unit,
    onTogglePrivateMode: () -> Unit = {},
    onNewChatClick: () -> Unit
) {
    val spatial = LocalSpatialConfig.current
    val capsuleShape = RoundedCornerShape(24.dp)
    val rimBrush = if (spatial.depthEnabled) {
        Brush.verticalGradient(
            if (spatial.isDark) {
                listOf(Color.White.copy(alpha = 0.16f), MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            } else {
                listOf(Color.White.copy(alpha = 0.95f), MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f))
            }
        )
    } else {
        Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 740.dp)
                .fillMaxWidth()
                .then(
                    if (spatial.depthEnabled) {
                        Modifier.shadow(
                            elevation = if (spatial.isDark) 10.dp else 6.dp,
                            shape = capsuleShape,
                            ambientColor = if (spatial.isDark) Color.Black.copy(alpha = 0.6f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                            spotColor = Color.Black.copy(alpha = if (spatial.isDark) 0.7f else 0.08f)
                        )
                    } else Modifier
                )
                .clip(capsuleShape)
                .background(
                    if (spatial.isDark) MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f)
                    else Color.White.copy(alpha = 0.90f)
                )
                .border(width = 1.dp, brush = rimBrush, shape = capsuleShape)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (currentTab == AppTab.CHAT) {
                IconButton(
                    onClick = onMenuClick,
                    modifier = Modifier.testTag("open_drawer_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Menu,
                        contentDescription = "القائمة"
                    )
                }
            } else {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.testTag("back_to_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "العودة للمحادثة"
                    )
                }
            }

            Spacer(Modifier.size(4.dp))
            Text(
                text = when (currentTab) {
                    AppTab.CHAT -> if (isAgentRunning) "${stringResource(R.string.brand_title)} • وكيل نشط" else stringResource(R.string.brand_title)
                    AppTab.STUDIO -> "استوديو التطبيقات"
                    AppTab.MEMORY -> "الذاكرة والوعي"
                    AppTab.PHONE -> "الهاتف و«ماستر»"
                    AppTab.SETTINGS -> "الإعدادات"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (currentTab == AppTab.CHAT) {
                IconButton(
                    onClick = onTogglePrivateMode,
                    modifier = Modifier.testTag("topbar_private_mode_button")
                ) {
                    Icon(
                        imageVector = if (isPrivateMode) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (isPrivateMode) "إيقاف الوضع الخاص" else "تفعيل الوضع الخاص",
                        tint = if (isPrivateMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (hasMessages) {
                    IconButton(
                        onClick = onNewChatClick,
                        modifier = Modifier.testTag("clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "محادثة جديدة"
                        )
                    }
                }
            }
        }
    }
}
