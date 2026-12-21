package ai.androidassistant.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ai.androidassistant.app.ui.components.PhoneControlHub
import ai.androidassistant.app.viewmodel.AssistantUiState
import ai.androidassistant.app.voice.MasterVoiceState

/** Dedicated Phone & «ماستر» control screen without legacy local utilities or workspace files. */
@Composable
fun PhoneScreen(
    state: AssistantUiState,
    voiceState: MasterVoiceState,
    initialWakeWord: String,
    initialTtsEnabled: Boolean,
    onToggleMasterVoice: (String, Boolean) -> Unit,
    onMasterPrefsChanged: (String, Boolean) -> Unit,
    onRefreshDeviceInfo: () -> Unit,
    onRequestDefaultAssistant: () -> Unit,
    onToggleFlashlight: (Boolean) -> Unit,
    onAdjustVolume: (String, String) -> Unit,
    onSetRingerMode: (Int) -> Unit = {},
    onRunSampleCommand: (String) -> Unit = {},
    onOpenSettingsTarget: (String) -> Unit,
    onOpenSystemApp: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        PhoneControlHub(
            snapshot = state.phoneSnapshot,
            flashlightOn = state.flashlightOn,
            voiceState = voiceState,
            initialWakeWord = initialWakeWord,
            initialTtsEnabled = initialTtsEnabled,
            onToggleMasterVoice = onToggleMasterVoice,
            onMasterPrefsChanged = onMasterPrefsChanged,
            onRefresh = onRefreshDeviceInfo,
            onRequestDefaultAssistant = onRequestDefaultAssistant,
            onToggleFlashlight = onToggleFlashlight,
            onAdjustVolume = onAdjustVolume,
            onSetRingerMode = onSetRingerMode,
            onRunSampleCommand = onRunSampleCommand,
            onOpenSettingsTarget = onOpenSettingsTarget,
            onOpenSystemApp = onOpenSystemApp
        )
    }
}
