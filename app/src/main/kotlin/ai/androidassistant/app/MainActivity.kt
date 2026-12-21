package ai.androidassistant.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import ai.androidassistant.app.auth.AuthScreen
import ai.androidassistant.app.auth.signOut
import ai.androidassistant.app.data.AppearancePreferences
import ai.androidassistant.app.ui.AndroidAiApp
import ai.androidassistant.app.ui.theme.AndroidAiTheme
import ai.androidassistant.app.viewmodel.AgentViewModel
import ai.androidassistant.app.viewmodel.AgentViewModelFactory
import ai.androidassistant.app.viewmodel.AppBuilderViewModel
import ai.androidassistant.app.viewmodel.AppBuilderViewModelFactory
import ai.androidassistant.app.viewmodel.AssistantViewModel
import ai.androidassistant.app.viewmodel.AssistantViewModelFactory
import ai.androidassistant.app.viewmodel.MemoryViewModel
import ai.androidassistant.app.voice.MasterCommandProcessor
import ai.androidassistant.app.voice.MasterVoiceService

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before any UI, ViewModel, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        val assistantFactory = AssistantViewModelFactory(applicationContext)
        val agentFactory = AgentViewModelFactory(applicationContext)
        val memoryFactory = MemoryViewModel.factory(applicationContext)
        val appBuilderFactory = AppBuilderViewModelFactory(applicationContext)
        val appearancePrefs = AppearancePreferences(applicationContext)

        setContent {
            val appearance by appearancePrefs.settings.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            val credentialManager = remember(this) { CredentialManager.create(this) }
            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose {
                    Firebase.auth.removeAuthStateListener(listener)
                }
            }

            AndroidAiTheme(
                appearanceMode = appearance.mode,
                dynamicColor = appearance.dynamicColor,
                spatialDepthEnabled = appearance.spatialDepthEnabled,
                hapticsEnabled = appearance.hapticsEnabled,
                textScale = appearance.textScale,
                fontOption = appearance.fontOption
            ) {
                val user = currentUser
                if (user == null) {
                    AuthScreen(
                        onAuthSuccess = {
                            currentUser = Firebase.auth.currentUser
                        }
                    )
                } else {
                    key(user.uid) {
                        val assistantVm: AssistantViewModel = viewModel(
                            key = "assistant_${user.uid}",
                            factory = assistantFactory
                        )
                        val agentVm: AgentViewModel = viewModel(
                            key = "agent_${user.uid}",
                            factory = agentFactory
                        )
                        val memoryVm: MemoryViewModel = viewModel(
                            key = "memory_${user.uid}",
                            factory = memoryFactory
                        )
                        val appBuilderVm: AppBuilderViewModel = viewModel(
                            key = "appbuilder_${user.uid}",
                            factory = appBuilderFactory
                        )

                        AndroidAiApp(
                            viewModel = assistantVm,
                            agentViewModel = agentVm,
                            memoryViewModel = memoryVm,
                            appBuilderViewModel = appBuilderVm,
                            appearanceSettings = appearance,
                            userEmail = user.email,
                            userDisplayName = user.displayName,
                            onSignOut = {
                                MasterCommandProcessor.sharedContextProvider = null
                                MasterVoiceService.stop(applicationContext)
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = {
                                        currentUser = null
                                    }
                                )
                            },
                            onAppearanceModeChanged = appearancePrefs::setMode,
                            onDynamicColorChanged = appearancePrefs::setDynamicColor,
                            onSpatialDepthChanged = appearancePrefs::setSpatialDepthEnabled,
                            onHapticsChanged = appearancePrefs::setHapticsEnabled,
                            onTextScaleChanged = appearancePrefs::setTextScale,
                            onFontOptionChanged = appearancePrefs::setFontOption,
                            onAutoReadRepliesChanged = appearancePrefs::setAutoReadReplies,
                            onShowQuickSuggestionsChanged = appearancePrefs::setShowQuickSuggestions,
                            onResetUiDefaults = appearancePrefs::resetToDefaults
                        )
                    }
                }
            }
        }
    }
}
