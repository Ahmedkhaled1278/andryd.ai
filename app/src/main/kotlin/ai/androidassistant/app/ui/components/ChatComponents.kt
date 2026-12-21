package ai.androidassistant.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.androidassistant.app.R
import ai.androidassistant.app.data.ChatMessageItem
import ai.androidassistant.app.ui.theme.LocalSpatialConfig
import ai.androidassistant.app.viewmodel.AssistantTask
import ai.androidassistant.app.viewmodel.TaskStatus
import ai.androidassistant.core.domain.MessageRole
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Flagship 3D spatial welcome hero featuring the floating frosted glass AI orb,
 * gradient greeting, and sculpted suggestion pills.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatWelcomeBento(
    geminiEnabled: Boolean,
    customCloudEnabled: Boolean,
    isOnline: Boolean,
    showSuggestions: Boolean = true,
    onQuickPrompt: (String) -> Unit,
    onLaunchAgentGoal: (String) -> Unit = onQuickPrompt,
    onPickPhoto: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spatial = LocalSpatialConfig.current
    val floatTransition = if (spatial.depthEnabled) rememberInfiniteTransition(label = "orb_float") else null
    val orbOffsetYState = floatTransition?.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_y"
    )
    val orbGlowScaleState = floatTransition?.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_glow"
    )

    val greetingBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary
        )
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(136.dp)
                .graphicsLayer { translationY = orbOffsetYState?.value ?: 0f }
        ) {
            if (spatial.depthEnabled) {
                Box(
                    modifier = Modifier
                        .size(130.dp)
                        .graphicsLayer {
                            val s = orbGlowScaleState?.value ?: 1f
                            scaleX = s
                            scaleY = s
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = if (spatial.isDark) 0.42f else 0.28f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = if (spatial.isDark) 0.24f else 0.14f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
            Box(
                modifier = Modifier
                    .size(102.dp)
                    .then(
                        if (spatial.depthEnabled) {
                            Modifier.shadow(
                                elevation = 18.dp,
                                shape = CircleShape,
                                ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                spotColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                            )
                        } else Modifier
                    )
                    .clip(CircleShape)
                    .border(
                        width = 1.5.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (spatial.isDark) 0.50f else 0.90f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            )
                        ),
                        shape = CircleShape
                    )
            ) {
                SpatialOrbImage(
                    resId = R.drawable.img_spatial_ai_orb,
                    contentDescription = "Android AI",
                    modifier = Modifier.matchParentSize()
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "مرحبًا بك",
                style = MaterialTheme.typography.displaySmall.merge(
                    TextStyle(brush = greetingBrush)
                ),
                textAlign = TextAlign.Center
            )
            Text(
                text = "ذكاء اصطناعي بذاكرة طويلة المدى ووعي سياقي مباشر",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        if (showSuggestions) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                GeminiSuggestionPill(
                    label = "اشرح Coroutines في Kotlin",
                    onClick = { onQuickPrompt("اشرح الفرق بين Coroutines و Threads في Kotlin باختصار") }
                )
                GeminiSuggestionPill(
                    label = "فحص شامل للهاتف",
                    isAgent = true,
                    onClick = {
                        onLaunchAgentGoal("افحص حالة الهاتف الكاملة (البطارية والذاكرة والتخزين والصوت)، وقدّم تقريرًا مختصرًا مع نصائح لتحسين الأداء.")
                    }
                )
                GeminiSuggestionPill(
                    label = "جلسة تركيز 25 دقيقة",
                    isAgent = true,
                    onClick = {
                        onLaunchAgentGoal("اضبط مؤقت تركيز لمدة 25 دقيقة، واكتب خطة عملية لإنجاز مهمة مهمة خلال الجلسة.")
                    }
                )
                GeminiSuggestionPill(
                    label = "حلّل صورة",
                    onClick = onPickPhoto
                )
                GeminiSuggestionPill(
                    label = "جهّز مسودة بريد",
                    isAgent = true,
                    onClick = {
                        onLaunchAgentGoal("اكتب مسودة بريد احترافية لطلب اجتماع متابعة لمشروع تقني وجهّزها في تطبيق البريد.")
                    }
                )
            }
        }

        if (!geminiEnabled && !customCloudEnabled) {
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("hero_open_settings_button")
            ) {
                Text("تفعيل Gemini من الإعدادات")
            }
        } else if (!isOnline) {
            Text(
                text = "لا يوجد اتصال بالإنترنت — يتطلب Gemini اتصالًا نشطًا",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
private fun GeminiSuggestionPill(
    label: String,
    isAgent: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (isAgent) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = Modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isAgent) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = "مهمة وكيل",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isAgent) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1
            )
        }
    }
}

@Composable
fun ModernTaskQueueCard(
    tasks: List<AssistantTask>,
    activeCount: Int,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onCancelQueued: (String) -> Unit,
    onClearFinished: () -> Unit
) {
    if (activeCount == 0 && !expanded) return
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_queue_card")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(vertical = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            if (activeCount > 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline
                        )
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "المهام النشطة: $activeCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "إخفاء المهام" else "عرض المهام",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tasks.takeLast(5).forEach { task ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = task.prompt,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = when (task.status) {
                                        TaskStatus.QUEUED -> "في الانتظار"
                                        TaskStatus.RUNNING -> "قيد التنفيذ…"
                                        TaskStatus.SUCCEEDED -> "اكتملت"
                                        TaskStatus.FAILED -> "فشلت: ${task.error.orEmpty()}"
                                        TaskStatus.CANCELLED -> task.error ?: "أُلغيت"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (task.status == TaskStatus.FAILED) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            if (task.status == TaskStatus.QUEUED) {
                                TextButton(onClick = { onCancelQueued(task.id) }) {
                                    Text(stringResource(R.string.action_cancel))
                                }
                            }
                        }
                    }
                    if (tasks.any { it.status != TaskStatus.QUEUED && it.status != TaskStatus.RUNNING }) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(
                                onClick = onClearFinished,
                                modifier = Modifier.testTag("clear_finished_tasks_button")
                            ) {
                                Text(stringResource(R.string.clear_finished_tasks))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Gemini-style clean messages: soft pill bubble for the user, open borderless editorial text
 * with a quiet sparkle icon for the assistant.
 */
@Composable
fun ModernMessageBubble(
    message: ChatMessageItem,
    isStreaming: Boolean = false,
    isSpeaking: Boolean = false,
    onToggleSpeak: ((String) -> Unit)? = null,
    onRetry: (() -> Unit)? = null
) {
    val isUser = message.role == MessageRole.USER
    val context = LocalContext.current
    val timeText = remember(message.createdAt) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.createdAt))
    }

    if (isUser) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 320.dp),
                shape = RoundedCornerShape(
                    topStart = 22.dp,
                    topEnd = 22.dp,
                    bottomStart = 22.dp,
                    bottomEnd = 6.dp
                ),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
                )
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 3.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RichMarkdownText(
                    markdown = message.content,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!isStreaming) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        CopyIconButton(
                            textToCopy = message.content,
                            clipLabel = "Android AI",
                            contentDescription = "نسخ الرسالة",
                            modifier = Modifier.testTag("copy_message_button")
                        )
                        if (onToggleSpeak != null) {
                            IconButton(
                                onClick = { onToggleSpeak(message.content) },
                                modifier = Modifier.testTag("speak_message_button")
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Outlined.StopCircle else Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = if (isSpeaking) "إيقاف القراءة" else "قراءة صوتية",
                                    modifier = Modifier.size(18.dp),
                                    tint = if (isSpeaking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, message.content)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, "مشاركة الرد"))
                                }
                            },
                            modifier = Modifier.testTag("share_message_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = "مشاركة الرد",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (onRetry != null) {
                            IconButton(
                                onClick = onRetry,
                                modifier = Modifier.testTag("retry_message_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "إعادة التوليد",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = if (!message.agentRole.isNullOrBlank()) "$timeText • ${message.agentRole}" else timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThinkingIndicatorBubble(label: String) {
    val transition = rememberInfiniteTransition(label = "thinking_dots")
    val a1State = transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "d1"
    )
    val a2State = transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 160), RepeatMode.Reverse),
        label = "d2"
    )
    val a3State = transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 320), RepeatMode.Reverse),
        label = "d3"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer { alpha = a2State.value }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(a1State, a2State, a3State).forEach { alphaState ->
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .graphicsLayer { alpha = alphaState.value }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
