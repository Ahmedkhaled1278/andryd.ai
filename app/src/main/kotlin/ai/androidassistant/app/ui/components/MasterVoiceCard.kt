package ai.androidassistant.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import ai.androidassistant.app.voice.MasterVoiceState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MasterVoiceCard(
    voiceState: MasterVoiceState,
    initialWakeWord: String,
    initialTtsEnabled: Boolean,
    onToggleService: (wakeWord: String, ttsEnabled: Boolean) -> Unit,
    onPrefsChanged: (wakeWord: String, ttsEnabled: Boolean) -> Unit,
    onRunSampleCommand: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var wakeWord by remember(initialWakeWord) { mutableStateOf(initialWakeWord) }
    var ttsEnabled by remember(initialTtsEnabled) { mutableStateOf(initialTtsEnabled) }

    val statusColor = when {
        voiceState.error != null -> MaterialTheme.colorScheme.error
        voiceState.isSpeaking -> MaterialTheme.colorScheme.secondary
        voiceState.isRunning -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outline
    }

    ModernSurfaceCard(
        shape = RoundedCornerShape(24.dp),
        containerColor = if (voiceState.isRunning) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f)
        },
        borderColor = statusColor.copy(alpha = 0.45f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconBadge(
                    icon = if (voiceState.isRunning) Icons.Outlined.Mic else Icons.Outlined.MicOff,
                    tint = if (voiceState.isRunning) MaterialTheme.colorScheme.onTertiaryContainer
                    else MaterialTheme.colorScheme.onPrimaryContainer,
                    containerColor = if (voiceState.isRunning) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.primaryContainer,
                    size = 44.dp,
                    iconSize = 22.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "«$wakeWord» — المساعد الصوتي",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = voiceState.error ?: voiceState.statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (voiceState.error != null) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = if (voiceState.isRunning) "نشط" else "متوقف",
                    dotColor = statusColor,
                    pulsing = voiceState.isRunning
                )
            }

            Text(
                text = "قل «$wakeWord» متبوعًا بأمرك لتنفيذه فورًا حتى خارج التطبيق عبر إشعار أمامي واضح مع زر إيقاف فوري.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = wakeWord,
                onValueChange = {
                    wakeWord = it
                    onPrefsChanged(it, ttsEnabled)
                },
                label = { Text("كلمة النداء الصوتية") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("master_wake_word_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.RecordVoiceOver,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "الرد الصوتي التلقائي (TTS)",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = ttsEnabled,
                    onCheckedChange = {
                        ttsEnabled = it
                        onPrefsChanged(wakeWord, it)
                    },
                    modifier = Modifier.testTag("master_tts_switch")
                )
            }

            Button(
                onClick = { onToggleService(wakeWord, ttsEnabled) },
                colors = if (voiceState.isRunning) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("master_toggle_button")
            ) {
                Icon(
                    imageVector = if (voiceState.isRunning) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    if (voiceState.isRunning) "إيقاف الاستماع في الخلفية"
                    else "تشغيل «$wakeWord» في الخلفية"
                )
            }

            if (voiceState.lastHeard.isNotBlank() || voiceState.lastReply.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (voiceState.lastHeard.isNotBlank()) {
                            Text(
                                text = "آخر ما سُمع: ${voiceState.lastHeard}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (voiceState.lastReply.isNotBlank()) {
                            Text(
                                text = "آخر رد: ${voiceState.lastReply}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Text(
                text = "أمثلة أوامر صوتية:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    "شغل الكشاف",
                    "علي الصوت",
                    "البطارية كام",
                    "افتح الواي فاي",
                    "مؤقت 5 دقائق"
                ).forEach { cmd ->
                    AssistChip(
                        onClick = { onRunSampleCommand(cmd) },
                        label = { Text("$wakeWord $cmd") }
                    )
                }
            }
        }
    }
}
