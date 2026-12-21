package ai.androidassistant.app.ui.screens

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.androidassistant.app.R
import ai.androidassistant.app.data.AgentRunStatus
import ai.androidassistant.app.data.ChatMessageItem
import ai.androidassistant.app.ui.components.AwarenessCompactStrip
import ai.androidassistant.app.ui.components.ChatWelcomeBento
import ai.androidassistant.app.ui.components.InlineAgentRunCard
import ai.androidassistant.app.ui.components.ModernMessageBubble
import ai.androidassistant.app.ui.components.ModernTaskQueueCard
import ai.androidassistant.app.ui.components.ThinkingIndicatorBubble
import ai.androidassistant.app.ui.theme.LocalSpatialConfig
import ai.androidassistant.app.viewmodel.AgentUiState
import ai.androidassistant.app.viewmodel.AssistantUiState
import ai.androidassistant.app.viewmodel.UnifiedAssistantMode
import ai.androidassistant.core.domain.MessageRole
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

@Composable
fun ChatScreen(
    state: AssistantUiState,
    agentState: AgentUiState,
    committedAgentRunId: String? = null,
    masterVoiceActive: Boolean,
    onToggleMasterVoice: () -> Unit,
    onModeChanged: (UnifiedAssistantMode) -> Unit,
    onInputChanged: (String) -> Unit,
    onSend: () -> Unit,
    onQuickPrompt: (String) -> Unit,
    onLaunchAgentGoal: (String) -> Unit,
    onDismissAgentCard: () -> Unit,
    onOpenAgentHistory: () -> Unit,
    onAttachImage: (Uri) -> Unit,
    onClearImage: () -> Unit,
    onStopActive: () -> Unit,
    onCancelQueued: (String) -> Unit,
    onClearFinishedTasks: () -> Unit,
    onRetryLastFailed: () -> Unit = {},
    onOpenSettings: () -> Unit,
    memoryCount: Int = 0,
    pinnedContextCount: Int = 0,
    isSyncingMemory: Boolean = false,
    isExtractingMemory: Boolean = false,
    showQuickSuggestions: Boolean = true,
    autoReadReplies: Boolean = false,
    onInspectAwareness: () -> Unit = {},
    onTogglePrivateMode: () -> Unit = {}
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var queueExpanded by remember { mutableStateOf(false) }

    val anyRunning = state.isRunning || agentState.isRunning
    val hasActiveAgentCard = agentState.activeRun != null
    val hasAnyContent = state.messages.isNotEmpty() || hasActiveAgentCard

    // On-demand TTS reader for assistant replies
    var speakingKey by remember { mutableStateOf<String?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val ttsHolder = remember { arrayOfNulls<TextToSpeech>(1) }
    DisposableEffect(context) {
        val engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = ttsHolder[0]?.setLanguage(Locale.forLanguageTag("ar-EG"))
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    ttsHolder[0]?.setLanguage(Locale.forLanguageTag("ar"))
                }
                mainHandler.post { ttsReady = true }
            }
        }
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) {
                mainHandler.post { speakingKey = null }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post { speakingKey = null }
            }
        })
        ttsHolder[0] = engine
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            runCatching { engine.stop() }
            runCatching { engine.shutdown() }
            ttsHolder[0] = null
            ttsReady = false
        }
    }

    val toggleSpeak: (String, String) -> Unit = { key, rawText ->
        val engine = ttsHolder[0]
        if (speakingKey == key) {
            runCatching { engine?.stop() }
            speakingKey = null
        } else if (engine != null && ttsReady) {
            val cleanText = rawText
                .replace(Regex("```[\\s\\S]*?```"), " كود برمجي ")
                .replace(Regex("[*_`#]"), "")
                .take(3_500)
            speakingKey = key
            runCatching {
                engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
            }.onFailure { speakingKey = null }
        }
    }

    var lastAutoReadTimestamp by remember { mutableStateOf(0L) }
    var initializedAutoRead by remember { mutableStateOf(false) }
    LaunchedEffect(state.messages.size, autoReadReplies, state.isRunning, ttsReady) {
        val newest = state.messages.lastOrNull()
        if (!initializedAutoRead) {
            lastAutoReadTimestamp = newest?.createdAt ?: 0L
            initializedAutoRead = true
            return@LaunchedEffect
        }
        if (state.isRunning) return@LaunchedEffect
        if (autoReadReplies && ttsReady && newest != null && newest.role == MessageRole.ASSISTANT && newest.createdAt > lastAutoReadTimestamp) {
            lastAutoReadTimestamp = newest.createdAt
            val key = "${newest.createdAt}_${state.messages.lastIndex}"
            if (speakingKey != key) toggleSpeak(key, newest.content)
        } else if (newest != null && newest.createdAt > lastAutoReadTimestamp) {
            lastAutoReadTimestamp = newest.createdAt
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAttachImage(uri)
    }
    val launchPhotoPicker: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }
    val hasPayload = state.input.isNotBlank() || state.pendingImageBitmap != null

    val showScrollToBottom by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 3 && lastVisible < total - 2
        }
    }

    val lastUserPrompt = remember(state.messages) {
        state.messages.lastOrNull { it.role == MessageRole.USER }?.content
            ?.removePrefix("📷 [صورة مرفقة]\n")
            ?.trim()
    }

    val activeAgentStepCount = agentState.activeRun?.steps?.count {
        it.status.name == "COMPLETED" || it.status.name == "RUNNING" || it.status.name == "FAILED"
    } ?: 0

    LaunchedEffect(
        state.messages.size,
        state.streamingText.length,
        agentState.activeRun?.id,
        activeAgentStepCount,
        agentState.streamingSummary.length
    ) {
        val total = listState.layoutInfo.totalItemsCount
        if (total > 0 && !showScrollToBottom) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AwarenessCompactStrip(
            memoryCount = memoryCount,
            pinnedCount = pinnedContextCount,
            isPrivateMode = state.isPrivateMode,
            isSyncing = isSyncingMemory,
            isExtracting = isExtractingMemory,
            onInspectClick = onInspectAwareness,
            onTogglePrivateMode = onTogglePrivateMode
        )

        if (state.activeTaskCount > 0) {
            ModernTaskQueueCard(
                tasks = state.tasks,
                activeCount = state.activeTaskCount,
                expanded = queueExpanded,
                onToggleExpand = { queueExpanded = !queueExpanded },
                onCancelQueued = onCancelQueued,
                onClearFinished = onClearFinishedTasks
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("chat_messages_list"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!hasAnyContent) {
                    item(key = "welcome_hero") {
                        ChatWelcomeBento(
                            geminiEnabled = state.cloudSettings.builtInGeminiEnabled,
                            customCloudEnabled = state.cloudSettings.enabled && state.cloudSettings.apiKey.isNotBlank(),
                            isOnline = state.isOnline,
                            showSuggestions = showQuickSuggestions,
                            onQuickPrompt = onQuickPrompt,
                            onLaunchAgentGoal = onLaunchAgentGoal,
                            onPickPhoto = launchPhotoPicker,
                            onOpenSettings = onOpenSettings
                        )
                    }
                }

                itemsIndexed(
                    items = state.messages,
                    key = { idx, item -> "${item.createdAt}_$idx" }
                ) { idx, message ->
                    val itemKey = "${message.createdAt}_$idx"
                    val isLastAssistant = idx == state.messages.lastIndex && message.role == MessageRole.ASSISTANT
                    ModernMessageBubble(
                        message = message,
                        isSpeaking = speakingKey == itemKey,
                        onToggleSpeak = { text -> toggleSpeak(itemKey, text) },
                        onRetry = if (isLastAssistant && !anyRunning && !lastUserPrompt.isNullOrBlank()) {
                            { onQuickPrompt(lastUserPrompt) }
                        } else null
                    )
                }

                agentState.activeRun?.let { run ->
                    item(key = "inline_agent_${run.id}") {
                        val isCommitted = run.id == committedAgentRunId && run.status == AgentRunStatus.COMPLETED
                        InlineAgentRunCard(
                            run = run,
                            isRunning = agentState.isRunning,
                            streamingSummary = agentState.streamingSummary,
                            showSummary = !isCommitted,
                            onRetry = onLaunchAgentGoal,
                            onDismiss = if (!agentState.isRunning) onDismissAgentCard else null,
                            modifier = Modifier.testTag("inline_agent_run_card")
                        )
                    }
                }

                if (state.streamingText.isNotEmpty()) {
                    item(key = "streaming_bubble") {
                        ModernMessageBubble(
                            message = ChatMessageItem(
                                role = MessageRole.ASSISTANT,
                                content = state.streamingText + " ▍",
                                agentRole = "بث مباشر"
                            ),
                            isStreaming = true
                        )
                    }
                } else if (state.isRunning) {
                    item(key = "thinking_row") {
                        ThinkingIndicatorBubble(label = stringResource(R.string.thinking))
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(6.dp))
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showScrollToBottom,
                enter = fadeIn(tween(150)) + scaleIn(tween(150)),
                exit = fadeOut(tween(120)) + scaleOut(tween(120)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        scope.launch {
                            val total = listState.layoutInfo.totalItemsCount
                            if (total > 0) listState.animateScrollToItem(total - 1)
                        }
                    },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("scroll_to_bottom_fab")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowDownward,
                        contentDescription = "النزول لآخر رسالة"
                    )
                }
            }
        }

        // Inline Retry Banner when the last request failed
        AnimatedVisibility(visible = !state.lastFailedPrompt.isNullOrBlank() && !anyRunning) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("retry_failed_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "تعذر إرسال: ${state.lastFailedPrompt.orEmpty()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onRetryLastFailed,
                        modifier = Modifier.testTag("retry_failed_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.size(4.dp))
                        Text("إعادة")
                    }
                }
            }
        }

        state.pendingImageBitmap?.let { bitmap ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pending_image_preview")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "معاينة الصورة المرفقة",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Text(
                        text = "صورة مرفقة للتحليل",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onClearImage,
                        modifier = Modifier.testTag("clear_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "إزالة الصورة"
                        )
                    }
                }
            }
        }

        // Sleek unified mode strip directly above the composer pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            UnifiedModePill(
                label = "تلقائي",
                selected = state.assistantMode == UnifiedAssistantMode.AUTO,
                onClick = { onModeChanged(UnifiedAssistantMode.AUTO) },
                modifier = Modifier.testTag("mode_auto_chip")
            )
            UnifiedModePill(
                label = "وضع الوكيل",
                selected = state.assistantMode == UnifiedAssistantMode.AGENT,
                showSparkle = true,
                onClick = { onModeChanged(UnifiedAssistantMode.AGENT) },
                modifier = Modifier.testTag("mode_agent_chip")
            )
            Spacer(Modifier.weight(1f))
            if (agentState.history.isNotEmpty()) {
                Surface(
                    onClick = onOpenAgentHistory,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("chat_agent_history_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = "سجل الوكيل",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${agentState.history.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Signature floating 3D glass bottom composer pill (cleared cleanly above bottom dock)
        val spatial = LocalSpatialConfig.current
        val composerShape = RoundedCornerShape(30.dp)
        val composerRim = if (spatial.depthEnabled) {
            Brush.verticalGradient(
                if (spatial.isDark) {
                    listOf(Color.White.copy(alpha = 0.20f), MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                } else {
                    listOf(Color.White.copy(alpha = 0.96f), MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }
            )
        } else {
            Brush.verticalGradient(listOf(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 86.dp)
                .then(
                    if (spatial.depthEnabled) {
                        Modifier.shadow(
                            elevation = if (spatial.isDark) 14.dp else 10.dp,
                            shape = composerShape,
                            ambientColor = if (spatial.isDark) Color.Black.copy(alpha = 0.65f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            spotColor = Color.Black.copy(alpha = if (spatial.isDark) 0.72f else 0.10f)
                        )
                    } else Modifier
                )
                .clip(composerShape)
                .background(
                    if (spatial.isDark) MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f)
                    else Color.White.copy(alpha = 0.94f)
                )
                .border(width = 1.dp, brush = composerRim, shape = composerShape)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = launchPhotoPicker,
                    modifier = Modifier.testTag("attach_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddPhotoAlternate,
                        contentDescription = "إرفاق صورة",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextField(
                    value = state.input,
                    onValueChange = onInputChanged,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input"),
                    placeholder = {
                        Text(
                            if (state.assistantMode == UnifiedAssistantMode.AGENT) {
                                "اكتب هدفًا متعدد الخطوات للوكيل…"
                            } else {
                                "اسأل Gemini أو اطلب مهمة…"
                            }
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = { if (hasPayload) onSend() }
                    ),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    maxLines = 4
                )
                IconButton(
                    onClick = onToggleMasterVoice,
                    modifier = Modifier.testTag("composer_master_mic_button")
                ) {
                    Icon(
                        imageVector = if (masterVoiceActive) Icons.Outlined.Mic else Icons.Outlined.MicOff,
                        contentDescription = if (masterVoiceActive) "إيقاف ماستر الصوتي" else "تشغيل ماستر الصوتي",
                        tint = if (masterVoiceActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AnimatedContent(
                    targetState = anyRunning && !hasPayload,
                    transitionSpec = {
                        (fadeIn(tween(140)) + scaleIn(tween(140))) togetherWith fadeOut(tween(110))
                    },
                    label = "send_stop_swap"
                ) { showStop ->
                    if (showStop) {
                        FilledIconButton(
                            onClick = onStopActive,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            modifier = Modifier.testTag("stop_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Stop,
                                contentDescription = "إيقاف"
                            )
                        }
                    } else if (hasPayload) {
                        FilledIconButton(
                            onClick = onSend,
                            colors = if (state.assistantMode == UnifiedAssistantMode.AGENT) {
                                IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary
                                )
                            } else {
                                IconButtonDefaults.filledIconButtonColors()
                            },
                            modifier = Modifier.testTag("send_button")
                        ) {
                            Icon(
                                imageVector = if (state.assistantMode == UnifiedAssistantMode.AGENT) {
                                    Icons.Outlined.AutoAwesome
                                } else {
                                    Icons.AutoMirrored.Filled.Send
                                },
                                contentDescription = if (state.assistantMode == UnifiedAssistantMode.AGENT) {
                                    "تشغيل الوكيل"
                                } else {
                                    stringResource(R.string.action_send)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedModePill(
    label: String,
    selected: Boolean,
    showSparkle: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (showSparkle) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1
            )
        }
    }
}
