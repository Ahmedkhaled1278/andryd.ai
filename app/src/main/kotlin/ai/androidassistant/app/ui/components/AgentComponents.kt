package ai.androidassistant.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ai.androidassistant.app.data.AgentRunRecord
import ai.androidassistant.app.data.AgentRunStatus
import ai.androidassistant.app.data.AgentStepRecord
import ai.androidassistant.app.data.AgentStepStatus
import ai.androidassistant.app.ui.theme.JetBrainsMonoFontFamily

@Composable
fun AgentMissionEmptyBento(onSelectPreset: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ModernSurfaceCard(
            shape = RoundedCornerShape(26.dp),
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconBadge(
                    icon = Icons.Outlined.AutoAwesome,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    size = 46.dp,
                    iconSize = 24.dp
                )
                Text(
                    text = "وكيل المهام متعدد الخطوات",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "يحلّل هدفك تلقائيًا بـ Gemini، يضع خطة عمل مرئية، ينفّذ أوامر الهاتف والأدوات السحابية، ويقدّم تقريرًا نهائيًا متكاملًا.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SectionHeader(title = "مهام جاهزة للتجربة")

        AgentPresetCard(
            title = "فحص شامل لحالة الهاتف",
            description = "يفحص البطارية والذاكرة والتخزين والصوت ثم يقدّم توصيات لتحسين الأداء.",
            icon = Icons.Outlined.Smartphone,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            container = MaterialTheme.colorScheme.primaryContainer,
            onClick = { onSelectPreset("افحص حالة الهاتف الكاملة (البطارية والذاكرة والتخزين والصوت)، وقدّم تقريرًا مختصرًا مع نصائح لتحسين الأداء.") }
        )
        AgentPresetCard(
            title = "تنظيم جلسة تركيز",
            description = "يضبط مؤقت 25 دقيقة ويقترح خطة إنجاز واضحة للجلسة.",
            icon = Icons.AutoMirrored.Outlined.ReceiptLong,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            container = MaterialTheme.colorScheme.secondaryContainer,
            onClick = { onSelectPreset("اضبط مؤقت تركيز لمدة 25 دقيقة، واكتب خطة عملية لإنجاز مهمة مهمة خلال الجلسة.") }
        )
        AgentPresetCard(
            title = "تحليل وتجهيز رسالة بريد",
            description = "يصيغ مسودة بريد احترافية ويجهّزها للإرسال بعد موافقتك.",
            icon = Icons.Outlined.Security,
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
            container = MaterialTheme.colorScheme.tertiaryContainer,
            onClick = { onSelectPreset("اكتب مسودة بريد احترافية لطلب اجتماع متابعة لمشروع تقني وجهّزها في تطبيق البريد.") }
        )
    }
}

@Composable
private fun AgentPresetCard(
    title: String,
    description: String,
    icon: ImageVector,
    tint: Color,
    container: Color,
    onClick: () -> Unit
) {
    ModernSurfaceCard(
        shape = RoundedCornerShape(20.dp),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconBadge(
                icon = icon,
                tint = tint,
                containerColor = container,
                size = 44.dp,
                iconSize = 21.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AgentRunProgressCard(run: AgentRunRecord, isRunning: Boolean) {
    val total = run.steps.size
    val done = run.steps.count {
        it.status == AgentStepStatus.COMPLETED || it.status == AgentStepStatus.DENIED
    }
    val progressTarget = if (total > 0) done.toFloat() / total.toFloat() else 0f
    val progress by animateFloatAsState(targetValue = progressTarget, label = "agent_progress")
    val statusColor = when (run.status) {
        AgentRunStatus.COMPLETED -> MaterialTheme.colorScheme.tertiary
        AgentRunStatus.FAILED -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }

    ModernSurfaceCard(
        shape = RoundedCornerShape(22.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        borderColor = statusColor.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPill(
                    text = agentRunStatusLabel(run.status),
                    dotColor = statusColor,
                    pulsing = isRunning
                )
                Spacer(Modifier.weight(1f))
                if (total > 0) {
                    Text(
                        text = "$done / $total",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = run.goal,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (total > 0) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }
    }
}

@Composable
fun AgentStepTimelineCard(step: AgentStepRecord, isLast: Boolean) {
    val dotColor = when (step.status) {
        AgentStepStatus.COMPLETED -> MaterialTheme.colorScheme.tertiary
        AgentStepStatus.RUNNING -> MaterialTheme.colorScheme.primary
        AgentStepStatus.AWAITING_APPROVAL -> MaterialTheme.colorScheme.secondary
        AgentStepStatus.DENIED -> MaterialTheme.colorScheme.outline
        AgentStepStatus.FAILED -> MaterialTheme.colorScheme.error
        AgentStepStatus.PENDING -> MaterialTheme.colorScheme.outlineVariant
    }
    val isActive = step.status == AgentStepStatus.RUNNING || step.status == AgentStepStatus.AWAITING_APPROVAL

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .padding(top = 14.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                when (step.status) {
                    AgentStepStatus.RUNNING -> CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 2.dp,
                        color = dotColor
                    )
                    AgentStepStatus.COMPLETED -> Icon(Icons.Outlined.CheckCircle, null, Modifier.size(17.dp), tint = dotColor)
                    AgentStepStatus.AWAITING_APPROVAL -> Icon(Icons.Outlined.Shield, null, Modifier.size(17.dp), tint = dotColor)
                    AgentStepStatus.DENIED -> Icon(Icons.Outlined.Cancel, null, Modifier.size(17.dp), tint = dotColor)
                    AgentStepStatus.FAILED -> Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(17.dp), tint = dotColor)
                    AgentStepStatus.PENDING -> Icon(Icons.Outlined.HourglassEmpty, null, Modifier.size(15.dp), tint = dotColor)
                }
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(40.dp)
                        .background(
                            if (step.status == AgentStepStatus.COMPLETED) dotColor.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                )
            }
        }

        ModernSurfaceCard(
            shape = RoundedCornerShape(18.dp),
            borderColor = if (isActive) dotColor.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${step.stepIndex + 1}. ${step.title}",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = dotColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = agentStepStatusLabel(step.status),
                            style = MaterialTheme.typography.labelSmall,
                            color = dotColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = step.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                step.toolName?.let { tool ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Build,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = tool,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            if (step.requiresApproval) {
                                Icon(
                                    Icons.Outlined.Shield,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = !step.output.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = step.output.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

fun agentRunStatusLabel(status: AgentRunStatus): String = when (status) {
    AgentRunStatus.PLANNING -> "جاري التخطيط…"
    AgentRunStatus.EXECUTING -> "جاري تنفيذ الخطوات…"
    AgentRunStatus.SYNTHESIZING -> "جاري إعداد التقرير النهائي…"
    AgentRunStatus.COMPLETED -> "اكتملت الجلسة"
    AgentRunStatus.FAILED -> "فشلت الجلسة"
    AgentRunStatus.CANCELLED -> "أُلغيت"
}

fun agentStepStatusLabel(status: AgentStepStatus): String = when (status) {
    AgentStepStatus.PENDING -> "في الانتظار"
    AgentStepStatus.AWAITING_APPROVAL -> "بانتظار موافقتك"
    AgentStepStatus.RUNNING -> "قيد التنفيذ"
    AgentStepStatus.COMPLETED -> "مكتملة"
    AgentStepStatus.DENIED -> "مرفوضة"
    AgentStepStatus.FAILED -> "فشلت"
}

/**
 * Compact, collapsible Agent execution card rendered inline inside the unified Chat timeline.
 * Shows live plan steps while executing, and collapses neatly after completion with 1-tap expand.
 */
@Composable
fun InlineAgentRunCard(
    run: AgentRunRecord,
    isRunning: Boolean,
    streamingSummary: String,
    showSummary: Boolean = true,
    onRetry: (String) -> Unit,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var stepsExpanded by androidx.compose.runtime.remember(run.id, isRunning) {
        androidx.compose.runtime.mutableStateOf(isRunning || run.status == AgentRunStatus.FAILED)
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val total = run.steps.size
    val done = run.steps.count {
        it.status == AgentStepStatus.COMPLETED || it.status == AgentStepStatus.DENIED
    }
    val progressTarget = if (total > 0) done.toFloat() / total.toFloat() else 0f
    val progress by animateFloatAsState(targetValue = progressTarget, label = "inline_agent_progress")
    val statusColor = when (run.status) {
        AgentRunStatus.COMPLETED -> MaterialTheme.colorScheme.tertiary
        AgentRunStatus.FAILED -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    val summaryText = streamingSummary.ifBlank { run.summary.orEmpty() }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ModernSurfaceCard(
            shape = RoundedCornerShape(22.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            borderColor = statusColor.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconBadge(
                        icon = Icons.Outlined.AutoAwesome,
                        tint = statusColor,
                        containerColor = statusColor.copy(alpha = 0.14f),
                        size = 30.dp,
                        iconSize = 16.dp
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "وكيل المهام • ${agentRunStatusLabel(run.status)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = statusColor,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (total > 0) {
                            Text(
                                text = "الخطوات: $done / $total",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!isRunning && onDismiss != null) {
                        androidx.compose.material3.TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("إخفاء", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                if (total > 0) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = statusColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }

                if (run.steps.isNotEmpty()) {
                    Surface(
                        onClick = { stepsExpanded = !stepsExpanded },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Build,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (stepsExpanded) "إخفاء خطوات التنفيذ" else "عرض خطوات التنفيذ ($total)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (stepsExpanded) "▲" else "▼",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    AnimatedVisibility(visible = stepsExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            run.steps.forEachIndexed { idx, step ->
                                AgentStepTimelineCard(
                                    step = step,
                                    isLast = idx == run.steps.lastIndex
                                )
                            }
                        }
                    }
                } else if (isRunning) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "جاري تحليل الهدف وبناء خطة تنفيذ متعددة الخطوات…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (showSummary && summaryText.isNotBlank()) {
                    androidx.compose.material3.HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = if (streamingSummary.isNotEmpty()) "التقرير (جاري الكتابة…)" else "التقرير النهائي",
                            style = MaterialTheme.typography.labelLarge,
                            color = statusColor,
                            modifier = Modifier.weight(1f)
                        )
                        CopyIconButton(
                            textToCopy = summaryText,
                            clipLabel = "Android AI Agent",
                            contentDescription = "نسخ التقرير"
                        )
                        androidx.compose.material3.IconButton(
                            onClick = {
                                val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_TEXT, summaryText)
                                }
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent.createChooser(sendIntent, "مشاركة التقرير")
                                    )
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = "مشاركة التقرير",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    RichMarkdownText(
                        markdown = if (streamingSummary.isNotEmpty()) "$summaryText ▍" else summaryText,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                run.error?.takeIf { run.status == AgentRunStatus.FAILED }?.let { errMsg ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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
                                text = errMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            androidx.compose.material3.TextButton(onClick = { onRetry(run.goal) }) {
                                Text("إعادة")
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable modal bottom sheet showing past Agent runs inside the unified AI workspace.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AgentHistorySheet(
    history: List<AgentRunRecord>,
    onDismiss: () -> Unit,
    onSelectRun: (AgentRunRecord) -> Unit,
    onDeleteRun: (String) -> Unit,
    onClearAll: () -> Unit
) {
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "سجل مهام الوكيل (${history.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (history.isNotEmpty()) {
                    androidx.compose.material3.TextButton(onClick = onClearAll) {
                        Text(
                            text = "مسح الكل",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            if (history.isEmpty()) {
                Text(
                    text = "لا توجد جلسات وكيل محفوظة بعد. اطلب أي مهمة متعددة الخطوات وسوف تُحفظ هنا تلقائيًا.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(history.size, key = { history[it].id }) { idx ->
                        val run = history[idx]
                        val dateText = androidx.compose.runtime.remember(run.createdAt) {
                            java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                                .format(java.util.Date(run.createdAt))
                        }
                        ModernSurfaceCard(
                            onClick = {
                                onSelectRun(run)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = run.goal,
                                        maxLines = 2,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${agentRunStatusLabel(run.status)} • ${run.steps.size} خطوات • $dateText",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                androidx.compose.material3.IconButton(onClick = { onDeleteRun(run.id) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "حذف الجلسة",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
