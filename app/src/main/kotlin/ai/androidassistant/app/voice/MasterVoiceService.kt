package ai.androidassistant.app.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.app.NotificationCompat
import ai.androidassistant.app.MainActivity
import ai.androidassistant.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

data class MasterVoiceState(
    val isRunning: Boolean = false,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val wakeWord: String = MasterCommandProcessor.DEFAULT_WAKE_WORD,
    val ttsEnabled: Boolean = true,
    val lastHeard: String = "",
    val lastReply: String = "",
    val statusText: String = "متوقف",
    val error: String? = null
)

/**
 * Visible Foreground Service (microphone type) that listens for the wake word ("ماستر" by default)
 * even when the user is outside the app, executes safe phone commands or Gemini queries, and speaks
 * the reply via TextToSpeech. Displays a persistent notification with a 1-tap Stop button.
 */
class MasterVoiceService : Service(), TextToSpeech.OnInitListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var processor: MasterCommandProcessor
    private lateinit var notificationManager: NotificationManager

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var isProcessingCommand = false
    private var ttsPendingOrSpeaking = false
    private var consecutiveErrors = 0
    private var destroyed = false

    private var currentWakeWord = MasterCommandProcessor.DEFAULT_WAKE_WORD
    private var currentTtsEnabled = true

    override fun onCreate() {
        super.onCreate()
        processor = MasterCommandProcessor(applicationContext)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureNotificationChannel()
        tts = TextToSpeech(this, this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE_PREFS -> {
                currentWakeWord = intent.getStringExtra(EXTRA_WAKE_WORD)
                    ?.trim()?.ifBlank { MasterCommandProcessor.DEFAULT_WAKE_WORD }
                    ?: MasterCommandProcessor.DEFAULT_WAKE_WORD
                currentTtsEnabled = intent.getBooleanExtra(EXTRA_TTS_ENABLED, true)
                _state.update { it.copy(wakeWord = currentWakeWord, ttsEnabled = currentTtsEnabled) }
                updateNotification("بانتظار كلمة النداء: $currentWakeWord")
                return START_STICKY
            }
        }

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        currentWakeWord = intent?.getStringExtra(EXTRA_WAKE_WORD)?.trim()?.ifBlank { null }
            ?: prefs.getString(KEY_WAKE_WORD, MasterCommandProcessor.DEFAULT_WAKE_WORD)
            ?: MasterCommandProcessor.DEFAULT_WAKE_WORD
        currentTtsEnabled = intent?.getBooleanExtra(EXTRA_TTS_ENABLED, prefs.getBoolean(KEY_TTS_ENABLED, true))
            ?: prefs.getBoolean(KEY_TTS_ENABLED, true)

        val initialNotif = buildNotification("يستمع في الخلفية لـ «$currentWakeWord»…")
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startForeground(
                    NOTIFICATION_ID,
                    initialNotif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, initialNotif)
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "Cannot start microphone foreground service without permission", e)
            _state.update {
                it.copy(
                    isRunning = false,
                    isListening = false,
                    error = "يرجى منح إذن الميكروفون لتشغيل «$currentWakeWord» في الخلفية."
                )
            }
            stopSelf()
            return START_NOT_STICKY
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            _state.update {
                it.copy(
                    isRunning = false,
                    error = "خدمة التعرف على الصوت غير متاحة على هذا الجهاز."
                )
            }
            stopSelf()
            return START_NOT_STICKY
        }

        consecutiveErrors = 0
        _state.update {
            it.copy(
                isRunning = true,
                wakeWord = currentWakeWord,
                ttsEnabled = currentTtsEnabled,
                statusText = "يستمع لـ «$currentWakeWord»…",
                error = null
            )
        }
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.post { initAndStartListening(forceRecreate = false) }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val arResult = tts?.setLanguage(Locale.forLanguageTag("ar-EG"))
            if (arResult == TextToSpeech.LANG_MISSING_DATA || arResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.forLanguageTag("ar"))
            }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    ttsPendingOrSpeaking = true
                    _state.update { it.copy(isSpeaking = true, statusText = "يتحدث الآن…") }
                }

                override fun onDone(utteranceId: String?) {
                    ttsPendingOrSpeaking = false
                    _state.update { it.copy(isSpeaking = false) }
                    scheduleRestart(400L)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    ttsPendingOrSpeaking = false
                    _state.update { it.copy(isSpeaking = false) }
                    scheduleRestart(600L)
                }
            })
            ttsReady = true
        }
    }

    private fun recreateRecognizer() {
        runCatching { speechRecognizer?.cancel() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }

    private fun initAndStartListening(forceRecreate: Boolean = false) {
        if (destroyed || isProcessingCommand || ttsPendingOrSpeaking) return
        try {
            if (forceRecreate) recreateRecognizer()
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                    setRecognitionListener(listener)
                }
            } else {
                runCatching { speechRecognizer?.cancel() }
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-EG")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            speechRecognizer?.startListening(intent)
            _state.update {
                it.copy(
                    isListening = true,
                    statusText = "يستمع لـ «$currentWakeWord»…",
                    error = null
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to start SpeechRecognizer", e)
            recreateRecognizer()
            scheduleRestart(nextErrorDelayMs(), forceRecreate = true)
        }
    }

    private fun nextErrorDelayMs(): Long {
        consecutiveErrors = (consecutiveErrors + 1).coerceAtMost(5)
        return when (consecutiveErrors) {
            1 -> 900L
            2 -> 1500L
            3 -> 2500L
            else -> 4000L
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            consecutiveErrors = 0
            _state.update { it.copy(isListening = true, error = null) }
        }

        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _state.update { it.copy(isListening = false) }
        }

        override fun onError(error: Int) {
            _state.update { it.copy(isListening = false) }
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    consecutiveErrors = 0
                    scheduleRestart(300L)
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                SpeechRecognizer.ERROR_CLIENT,
                SpeechRecognizer.ERROR_AUDIO -> {
                    scheduleRestart(nextErrorDelayMs(), forceRecreate = true)
                }
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    _state.update { it.copy(error = "إذن الميكروفون غير متاح.") }
                    stopSelf()
                }
                else -> scheduleRestart(nextErrorDelayMs(), forceRecreate = consecutiveErrors >= 3)
            }
        }

        override fun onResults(results: Bundle?) {
            consecutiveErrors = 0
            _state.update { it.copy(isListening = false) }
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val best = matches.firstOrNull().orEmpty().trim()
            if (best.isBlank()) {
                scheduleRestart(300L)
                return
            }

            val wakeCandidate = matches.firstOrNull { processor.extractCommand(it, currentWakeWord) != null }
            if (wakeCandidate == null) {
                _state.update { it.copy(lastHeard = best) }
                scheduleRestart(300L)
                return
            }

            handleWakeUtterance(wakeCandidate)
        }

        override fun onPartialResults(partialResults: Bundle?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun handleWakeUtterance(utterance: String) {
        isProcessingCommand = true
        mainHandler.removeCallbacks(restartRunnable)
        _state.update {
            it.copy(
                lastHeard = utterance,
                statusText = "جاري تنفيذ أمرك…"
            )
        }
        updateNotification("سمعت: $utterance")

        serviceScope.launch {
            val result = runCatching {
                processor.processUtterance(
                    rawText = utterance,
                    wakeWord = currentWakeWord,
                    requireWakeWord = true
                )
            }.getOrElse { err ->
                MasterCommandResult(
                    wakeWordMatched = true,
                    commandText = utterance,
                    spokenReply = "حدث خطأ أثناء تنفيذ الأمر: ${err.message?.take(80) ?: "حاول مرة أخرى"}",
                    succeeded = false
                )
            }

            isProcessingCommand = false
            val reply = result.spokenReply.ifBlank { "تم." }
            val shouldSpeak = currentTtsEnabled && ttsReady
            if (shouldSpeak) {
                // Set flag synchronously before posting to prevent recognizer from restarting mid-TTS.
                ttsPendingOrSpeaking = true
            }
            _state.update {
                it.copy(
                    lastReply = reply,
                    isSpeaking = shouldSpeak,
                    statusText = if (shouldSpeak) "يتحدث الآن…" else "يستمع لـ «$currentWakeWord»…"
                )
            }
            updateNotification(reply)

            if (shouldSpeak) {
                mainHandler.post {
                    val spoke = runCatching {
                        tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
                    }.getOrNull()
                    if (spoke != TextToSpeech.SUCCESS) {
                        ttsPendingOrSpeaking = false
                        _state.update { it.copy(isSpeaking = false) }
                        scheduleRestart(600L)
                    }
                }
            } else {
                scheduleRestart(650L)
            }
        }
    }

    private var pendingForceRecreate = false

    private fun scheduleRestart(delayMs: Long, forceRecreate: Boolean = false) {
        if (destroyed || isProcessingCommand || ttsPendingOrSpeaking) return
        pendingForceRecreate = pendingForceRecreate || forceRecreate
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    private val restartRunnable = Runnable {
        if (!destroyed && !isProcessingCommand && !ttsPendingOrSpeaking) {
            val recreate = pendingForceRecreate
            pendingForceRecreate = false
            initAndStartListening(forceRecreate = recreate)
        }
    }

    private fun ensureNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "مساعد ماستر الصوتي",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "يعرض حالة الاستماع الصوتي لكلمة النداء في الخلفية مع زر إيقاف فوري."
        }
        runCatching { notificationManager.createNotificationChannel(channel) }
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, MasterVoiceService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("ماستر — مساعد الهاتف الصوتي")
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, "إيقاف", stopIntent)
            .build()
    }

    private fun updateNotification(contentText: String) {
        runCatching { notificationManager.notify(NOTIFICATION_ID, buildNotification(contentText)) }
    }

    override fun onDestroy() {
        destroyed = true
        ttsPendingOrSpeaking = false
        mainHandler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
        recreateRecognizer()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        _state.update {
            it.copy(
                isRunning = false,
                isListening = false,
                isSpeaking = false,
                statusText = "متوقف"
            )
        }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "MasterVoiceService"
        private const val CHANNEL_ID = "master_voice_channel"
        private const val NOTIFICATION_ID = 4401

        const val PREFS_NAME = "master_voice_prefs"
        const val KEY_WAKE_WORD = "wake_word"
        const val KEY_TTS_ENABLED = "tts_enabled"

        const val ACTION_START = "ai.androidassistant.app.voice.START"
        const val ACTION_STOP = "ai.androidassistant.app.voice.STOP"
        const val ACTION_UPDATE_PREFS = "ai.androidassistant.app.voice.UPDATE_PREFS"
        const val EXTRA_WAKE_WORD = "extra_wake_word"
        const val EXTRA_TTS_ENABLED = "extra_tts_enabled"

        private val _state = MutableStateFlow(MasterVoiceState())
        val state: StateFlow<MasterVoiceState> = _state.asStateFlow()

        fun start(context: Context, wakeWord: String, ttsEnabled: Boolean) {
            savePrefs(context, wakeWord, ttsEnabled)
            val intent = Intent(context, MasterVoiceService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_WAKE_WORD, wakeWord)
                putExtra(EXTRA_TTS_ENABLED, ttsEnabled)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, MasterVoiceService::class.java).apply { action = ACTION_STOP }
            runCatching { context.startService(intent) }
        }

        fun updatePrefs(context: Context, wakeWord: String, ttsEnabled: Boolean) {
            savePrefs(context, wakeWord, ttsEnabled)
            if (_state.value.isRunning) {
                val intent = Intent(context, MasterVoiceService::class.java).apply {
                    action = ACTION_UPDATE_PREFS
                    putExtra(EXTRA_WAKE_WORD, wakeWord)
                    putExtra(EXTRA_TTS_ENABLED, ttsEnabled)
                }
                runCatching { context.startService(intent) }
            } else {
                _state.update { it.copy(wakeWord = wakeWord, ttsEnabled = ttsEnabled) }
            }
        }

        fun loadPrefs(context: Context): Pair<String, Boolean> {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val wake = prefs.getString(KEY_WAKE_WORD, MasterCommandProcessor.DEFAULT_WAKE_WORD)
                ?.ifBlank { MasterCommandProcessor.DEFAULT_WAKE_WORD }
                ?: MasterCommandProcessor.DEFAULT_WAKE_WORD
            val tts = prefs.getBoolean(KEY_TTS_ENABLED, true)
            return wake to tts
        }

        private fun savePrefs(context: Context, wakeWord: String, ttsEnabled: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_WAKE_WORD, wakeWord.trim().ifBlank { MasterCommandProcessor.DEFAULT_WAKE_WORD })
                .putBoolean(KEY_TTS_ENABLED, ttsEnabled)
                .apply()
        }
    }
}
