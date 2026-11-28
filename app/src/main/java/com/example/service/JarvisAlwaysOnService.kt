package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ai.GeminiIntentClassifier
import com.example.data.model.CommandLog
import com.example.data.model.IntentModule
import com.example.data.model.StarterIntentModules
import com.example.data.prefs.ApiKeyStore
import com.example.device.MobileControlExecutor
import com.example.ui.AssistantPrefsStore
import com.example.voice.VoicePipelineManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class JarvisAlwaysOnService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val classifier by lazy { GeminiIntentClassifier() }
    private lateinit var voiceSpeaker: VoicePipelineManager

    private var speechRecognizer: SpeechRecognizer? = null
    private var isProcessingCommand = false
    private var isDestroyed = false
    private var consecutiveErrors = 0
    @Volatile
    private var cachedWakePhrase: String = "Jarvis"

    private val starterModules: List<IntentModule> by lazy {
        StarterIntentModules.defaults.mapIndexed { idx, draft ->
            IntentModule(
                id = "bg_starter_$idx",
                name = draft.name,
                intentKey = draft.intentKey,
                description = draft.description,
                triggerPhrases = draft.triggerPhrases,
                slotNames = draft.slotNames,
                actionType = draft.actionType.name,
                responseTemplate = draft.responseTemplate,
                enabled = draft.enabled,
                priorityWeight = draft.priorityWeight.toLong()
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        voiceSpeaker = VoicePipelineManager(applicationContext) {}

        serviceScope.launch {
            JarvisRuntimeCoordinator.isForegroundMicActive.collectLatest { fgActive ->
                if (fgActive) {
                    destroyRecognizer()
                    JarvisRuntimeCoordinator.updateAlwaysOnStatus("Paused while app mic is active")
                } else if (!isDestroyed && !isProcessingCommand) {
                    scheduleNextListen(600L)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopAlwaysOnAndSelf()
            return START_NOT_STICKY
        }

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            JarvisRuntimeCoordinator.setAlwaysOnRunning(false, "Microphone permission required")
            stopSelf()
            return START_NOT_STICKY
        }

        val prefs = AssistantPrefsStore(applicationContext).load()
        cachedWakePhrase = prefs.wakePhrase.trim().ifBlank { "Jarvis" }
        val notification = buildNotification(
            contentText = "Listening in background for \"$cachedWakePhrase\""
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        JarvisRuntimeCoordinator.setAlwaysOnRunning(
            running = true,
            status = "Listening for \"$cachedWakePhrase\""
        )
        scheduleNextListen(350L)
        return START_STICKY
    }

    private fun scheduleNextListen(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        if (!isDestroyed) {
            mainHandler.postDelayed(restartRunnable, delayMs)
        }
    }

    private val restartRunnable = Runnable {
        startWakeListeningCycle()
    }

    private fun startWakeListeningCycle() {
        if (isDestroyed || isProcessingCommand || JarvisRuntimeCoordinator.isForegroundMicActive.value) {
            return
        }
        if (voiceSpeaker.state.value.isSpeaking) {
            scheduleNextListen(800L)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(applicationContext)) {
            JarvisRuntimeCoordinator.updateAlwaysOnStatus("Speech recognizer unavailable on device")
            return
        }

        destroyRecognizer()

        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(applicationContext)
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    consecutiveErrors = 0
                    JarvisRuntimeCoordinator.updateAlwaysOnStatus("Listening for \"$cachedWakePhrase\"…")
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    destroyRecognizer()
                    consecutiveErrors = (consecutiveErrors + 1).coerceAtMost(5)
                    val delay = when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            stopAlwaysOnAndSelf()
                            return
                        }
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 2000L
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> (650L * consecutiveErrors).coerceAtMost(2600L)
                        else -> (1000L * consecutiveErrors).coerceAtMost(5000L)
                    }
                    scheduleNextListen(delay)
                }

                override fun onResults(results: Bundle?) {
                    consecutiveErrors = 0
                    destroyRecognizer()
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val transcript = matches?.firstOrNull()?.trim().orEmpty()
                    handleRecognizedPhrase(transcript)
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            speechRecognizer = recognizer
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Wake recognizer failed to start", e)
            destroyRecognizer()
            scheduleNextListen(2200L)
        }
    }

    private fun handleRecognizedPhrase(transcript: String) {
        if (transcript.isBlank()) {
            scheduleNextListen(450L)
            return
        }

        serviceScope.launch {
            val prefs = withContext(Dispatchers.IO) { AssistantPrefsStore(applicationContext).load() }
            val wake = prefs.wakePhrase.trim().ifBlank { "Jarvis" }
            cachedWakePhrase = wake
            val wakeIndex = transcript.lowercase().indexOf(wake.lowercase())

            if (wakeIndex == -1) {
                scheduleNextListen(400L)
                return@launch
            }

            val command = transcript.removeRange(wakeIndex, wakeIndex + wake.length)
                .trimStart(',', ' ', ':', '-', '.')
                .trim()

            if (command.isBlank()) {
                val keys = withContext(Dispatchers.IO) { ApiKeyStore(applicationContext).load() }
                voiceSpeaker.configureElevenLabs(
                    apiKey = keys.elevenLabsApiKey,
                    voiceId = keys.elevenLabsVoiceId
                )
                voiceSpeaker.setSpeechRate(prefs.speechRate)
                voiceSpeaker.speak("Yes, I am listening.")
                updateNotification("Heard \"$wake\" — ready for command")
                scheduleNextListen(1600L)
                return@launch
            }

            isProcessingCommand = true
            JarvisRuntimeCoordinator.updateAlwaysOnStatus("Processing: \"$command\"")
            updateNotification("Handling: $command")

            try {
                val keys = withContext(Dispatchers.IO) { ApiKeyStore(applicationContext).load() }
                voiceSpeaker.configureElevenLabs(keys.elevenLabsApiKey, keys.elevenLabsVoiceId)
                voiceSpeaker.setSpeechRate(prefs.speechRate)

                val result = classifier.classifyAndRespond(
                    utterance = command,
                    enabledModules = starterModules,
                    recentLogs = emptyList(),
                    inputSource = "VOICE",
                    localApiKeys = keys
                )

                val deviceCmd = result.slots[CommandLog.SLOT_DEVICE_COMMAND]
                val deviceTarget = result.slots[CommandLog.SLOT_DEVICE_TARGET]
                if (!deviceCmd.isNullOrBlank()) {
                    MobileControlExecutor.runAction(
                        context = applicationContext,
                        actionType = result.actionType,
                        moduleName = result.matchedModuleName,
                        transcript = command,
                        reply = result.assistantReply,
                        slots = result.slots,
                        deviceCommand = deviceCmd,
                        deviceTarget = deviceTarget
                    )
                }

                voiceSpeaker.speak(result.assistantReply)
                updateNotification("Replied: ${result.assistantReply.take(70)}")
            } catch (e: Exception) {
                Log.w(TAG, "Background command execution failed", e)
                updateNotification("Listening in background for \"$wake\"")
            } finally {
                isProcessingCommand = false
                scheduleNextListen(1800L)
            }
        }
    }

    private fun stopAlwaysOnAndSelf() {
        val prefsStore = AssistantPrefsStore(applicationContext)
        prefsStore.save(prefsStore.load().copy(alwaysOnEnabled = false))
        JarvisRuntimeCoordinator.setAlwaysOnRunning(false, "Inactive")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "OpenJarvis Always-On",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps OpenJarvis ready in the background for wake-word voice commands."
            }
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, JarvisAlwaysOnService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("OpenJarvis Always-On")
            .setContentText(contentText)
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, "Stop", stopPending)
            .build()
    }

    private fun updateNotification(contentText: String) {
        try {
            val manager = getSystemService(NotificationManager::class.java)
            manager?.notify(NOTIFICATION_ID, buildNotification(contentText))
        } catch (_: Exception) {
        }
    }

    private fun destroyRecognizer() {
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    override fun onDestroy() {
        isDestroyed = true
        mainHandler.removeCallbacks(restartRunnable)
        destroyRecognizer()
        voiceSpeaker.release()
        serviceScope.cancel()
        JarvisRuntimeCoordinator.setAlwaysOnRunning(false, "Inactive")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "JarvisAlwaysOnService"
        private const val CHANNEL_ID = "openjarvis_always_on"
        private const val NOTIFICATION_ID = 4401
        const val ACTION_STOP = "com.example.action.STOP_ALWAYS_ON"

        fun start(context: Context) {
            val intent = Intent(context, JarvisAlwaysOnService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, JarvisAlwaysOnService::class.java))
        }
    }
}
