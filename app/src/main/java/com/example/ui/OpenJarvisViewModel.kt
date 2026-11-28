package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.GeminiIntentClassifier
import com.example.data.firestore.OpenJarvisRepository
import com.example.data.model.CommandLog
import com.example.data.model.IntentClassificationResult
import com.example.data.model.IntentModule
import com.example.data.model.IntentModuleDraft
import com.example.data.prefs.ApiKeyStore
import com.example.data.prefs.LocalApiKeys
import com.example.service.IncomingMessageItem
import com.example.service.JarvisRuntimeCoordinator
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface ClassificationUiState {
    data object Idle : ClassificationUiState
    data class Classifying(val transcript: String) : ClassificationUiState
    data class Result(
        val transcript: String,
        val inputSource: String,
        val classification: IntentClassificationResult
    ) : ClassificationUiState
    data class Error(val message: String) : ClassificationUiState
}

sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState
    data object Testing : ConnectionTestState
    data class Success(val latencyMs: Long) : ConnectionTestState
    data class Failure(val message: String) : ConnectionTestState
}

data class AssistantPreferences(
    val autoSpeakReplies: Boolean = true,
    val requireWakePhrase: Boolean = false,
    val wakePhrase: String = "Jarvis",
    val speechRate: Float = 1.0f,
    val orbStyle: String = "Neural Orb",
    val themeMode: String = "Dark",
    val customAvatarPath: String? = null,
    val characterId: String = "aria",
    val alwaysOnEnabled: Boolean = false,
    val autoReplyMessages: Boolean = false
)

class AssistantPrefsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("openjarvis_prefs", Context.MODE_PRIVATE)

    fun load(): AssistantPreferences {
        return AssistantPreferences(
            autoSpeakReplies = prefs.getBoolean(KEY_AUTO_SPEAK, true),
            requireWakePhrase = prefs.getBoolean(KEY_REQUIRE_WAKE, false),
            wakePhrase = prefs.getString(KEY_WAKE_PHRASE, "Jarvis") ?: "Jarvis",
            speechRate = prefs.getFloat(KEY_SPEECH_RATE, 1.0f).coerceIn(0.75f, 1.5f),
            orbStyle = prefs.getString(KEY_ORB_STYLE, "Neural Orb") ?: "Neural Orb",
            themeMode = prefs.getString(KEY_THEME_MODE, "Dark") ?: "Dark",
            customAvatarPath = prefs.getString(KEY_CUSTOM_AVATAR_PATH, null),
            characterId = prefs.getString(KEY_CHARACTER_ID, "aria") ?: "aria",
            alwaysOnEnabled = prefs.getBoolean(KEY_ALWAYS_ON, false),
            autoReplyMessages = prefs.getBoolean(KEY_AUTO_REPLY, false)
        )
    }

    fun save(value: AssistantPreferences) {
        prefs.edit()
            .putBoolean(KEY_AUTO_SPEAK, value.autoSpeakReplies)
            .putBoolean(KEY_REQUIRE_WAKE, value.requireWakePhrase)
            .putString(KEY_WAKE_PHRASE, value.wakePhrase.ifBlank { "Jarvis" })
            .putFloat(KEY_SPEECH_RATE, value.speechRate.coerceIn(0.75f, 1.5f))
            .putString(KEY_ORB_STYLE, value.orbStyle)
            .putString(KEY_THEME_MODE, value.themeMode)
            .putString(KEY_CUSTOM_AVATAR_PATH, value.customAvatarPath)
            .putString(KEY_CHARACTER_ID, value.characterId.ifBlank { "aria" })
            .putBoolean(KEY_ALWAYS_ON, value.alwaysOnEnabled)
            .putBoolean(KEY_AUTO_REPLY, value.autoReplyMessages)
            .apply()
    }

    private companion object {
        const val KEY_AUTO_SPEAK = "auto_speak_replies"
        const val KEY_REQUIRE_WAKE = "require_wake_phrase"
        const val KEY_WAKE_PHRASE = "wake_phrase"
        const val KEY_SPEECH_RATE = "speech_rate"
        const val KEY_ORB_STYLE = "orb_style"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_CUSTOM_AVATAR_PATH = "custom_avatar_path"
        const val KEY_CHARACTER_ID = "character_id"
        const val KEY_ALWAYS_ON = "always_on_enabled"
        const val KEY_AUTO_REPLY = "auto_reply_messages"
    }
}

class OpenJarvisViewModel(
    private val repository: OpenJarvisRepository,
    private val classifier: GeminiIntentClassifier,
    private val prefsStore: AssistantPrefsStore,
    private val apiKeyStore: ApiKeyStore,
    private val currentUserId: String
) : ViewModel() {

    private var seedAttempted = false

    val modulesState: StateFlow<UiState<List<IntentModule>>> =
        repository.observeModules(currentUserId)
            .map<List<IntentModule>, UiState<List<IntentModule>>> { list ->
                if (list.isEmpty() && !seedAttempted) {
                    seedAttempted = true
                    seedStarterModules()
                }
                UiState.Success(list)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing intent modules", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load intent modules"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val logsState: StateFlow<UiState<List<CommandLog>>> =
        repository.observeCommandLogs(currentUserId)
            .map<List<CommandLog>, UiState<List<CommandLog>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing command logs", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load command logs"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _classificationState =
        MutableStateFlow<ClassificationUiState>(ClassificationUiState.Idle)
    val classificationState: StateFlow<ClassificationUiState> = _classificationState.asStateFlow()

    private val _connectionTestState =
        MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val connectionTestState: StateFlow<ConnectionTestState> = _connectionTestState.asStateFlow()

    private val _preferences = MutableStateFlow(prefsStore.load())
    val preferences: StateFlow<AssistantPreferences> = _preferences.asStateFlow()

    private val _localApiKeys = MutableStateFlow(apiKeyStore.load())
    val localApiKeys: StateFlow<LocalApiKeys> = _localApiKeys.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private fun seedStarterModules() {
        viewModelScope.launch {
            repository.seedStarterModulesIfEmpty(currentUserId)
                .onFailure { e ->
                    Log.w(TAG, "Starter module seed failed", e)
                }
        }
    }

    fun submitCommand(
        rawTranscript: String,
        inputSource: String,
        onSpeakReply: (String) -> Unit,
        onClassificationSuccess: (IntentClassificationResult) -> Unit = {}
    ) {
        val trimmed = rawTranscript.trim()
        if (trimmed.isBlank()) return

        val prefs = _preferences.value
        val cleanedUtterance = if (inputSource == "VOICE" && prefs.requireWakePhrase) {
            val wake = prefs.wakePhrase.trim().ifBlank { "Jarvis" }
            val idx = trimmed.lowercase().indexOf(wake.lowercase())
            if (idx == -1) {
                _classificationState.value = ClassificationUiState.Error(
                    "Wake phrase \"$wake\" not detected in \"$trimmed\". Say \"$wake, ...\" or disable Wake Gate in Voice settings."
                )
                return
            }
            val stripped = trimmed.removeRange(idx, idx + wake.length)
                .trimStart(',', ' ', ':', '-', '.')
                .trim()
            stripped.ifBlank { trimmed }
        } else {
            trimmed
        }

        val currentModules = (modulesState.value as? UiState.Success)?.data.orEmpty()
        val enabledModules = currentModules.filter { it.enabled }
        val recentLogs = (logsState.value as? UiState.Success)?.data.orEmpty()
        val keys = _localApiKeys.value

        viewModelScope.launch {
            _classificationState.value = ClassificationUiState.Classifying(cleanedUtterance)
            try {
                val result = classifier.classifyAndRespond(
                    utterance = cleanedUtterance,
                    enabledModules = enabledModules,
                    recentLogs = recentLogs,
                    inputSource = inputSource,
                    localApiKeys = keys
                )
                _classificationState.value = ClassificationUiState.Result(
                    transcript = cleanedUtterance,
                    inputSource = inputSource,
                    classification = result
                )
                onClassificationSuccess(result)
                if (prefs.autoSpeakReplies) {
                    onSpeakReply(result.assistantReply)
                }
                repository.saveCommandLog(
                    userId = currentUserId,
                    transcript = cleanedUtterance,
                    inputSource = inputSource,
                    result = result
                ).onFailure { err ->
                    Log.w(TAG, "Failed to persist command log", err)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Command classification failed", e)
                _classificationState.value = ClassificationUiState.Error(
                    e.localizedMessage ?: "Failed to classify intent."
                )
            }
        }
    }

    fun testAiConnection() {
        val keys = _localApiKeys.value
        viewModelScope.launch {
            _connectionTestState.value = ConnectionTestState.Testing
            try {
                val currentModules = (modulesState.value as? UiState.Success)?.data.orEmpty()
                val result = classifier.classifyAndRespond(
                    utterance = "Ping",
                    enabledModules = currentModules.filter { it.enabled }.take(2),
                    recentLogs = emptyList(),
                    inputSource = if (keys.hasGroqKeys) "TEXT" else "VOICE",
                    localApiKeys = keys
                )
                _connectionTestState.value = ConnectionTestState.Success(result.latencyMs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI connection check failed", e)
                _connectionTestState.value = ConnectionTestState.Failure(
                    e.localizedMessage ?: "Connection check failed."
                )
            }
        }
    }

    fun saveGeminiKey(key: String) {
        val updated = apiKeyStore.saveGeminiKey(key)
        _localApiKeys.value = updated
        _statusMessage.value = if (updated.hasGeminiKey) {
            "Gemini key saved on this phone."
        } else {
            "Gemini key cleared (using built-in Firebase AI Logic)."
        }
    }

    fun saveGroqKeys(keysRaw: String) {
        val updated = apiKeyStore.saveGroqKeys(keysRaw)
        _localApiKeys.value = updated
        val count = updated.groqKeysList().size
        _statusMessage.value = if (count > 0) {
            "Saved $count Groq key${if (count == 1) "" else "s"} on this phone."
        } else {
            "Groq keys cleared."
        }
    }

    fun saveElevenLabsKey(key: String) {
        val updated = apiKeyStore.saveElevenLabsKey(key)
        _localApiKeys.value = updated
        _statusMessage.value = if (updated.hasElevenLabsKey) {
            "ElevenLabs key saved on this phone."
        } else {
            "ElevenLabs key cleared (using device TTS)."
        }
    }

    fun saveElevenLabsVoice(voiceId: String) {
        val updated = apiKeyStore.saveElevenLabsVoice(voiceId)
        _localApiKeys.value = updated
        val label = LocalApiKeys.ELEVENLABS_VOICES.firstOrNull { it.first == voiceId }?.second ?: "Voice"
        _statusMessage.value = "Selected ElevenLabs voice: $label"
    }

    fun createModule(draft: IntentModuleDraft, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val result = repository.createModule(currentUserId, draft)
            result.onSuccess {
                _statusMessage.value = "Created module \"${draft.name.trim()}\""
                onSuccess()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not create module."
            }
        }
    }

    fun updateModule(moduleId: String, draft: IntentModuleDraft, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val result = repository.updateModule(currentUserId, moduleId, draft)
            result.onSuccess {
                _statusMessage.value = "Updated module \"${draft.name.trim()}\""
                onSuccess()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not update module."
            }
        }
    }

    fun toggleModuleEnabled(moduleId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleModuleEnabled(currentUserId, moduleId, enabled)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to update module state."
                }
        }
    }

    fun deleteModule(moduleId: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            repository.deleteModule(currentUserId, moduleId)
                .onSuccess {
                    _statusMessage.value = "Module removed."
                    onSuccess()
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to delete module."
                }
        }
    }

    fun restoreStarterModules() {
        viewModelScope.launch {
            repository.restoreStarterModules(currentUserId)
                .onSuccess {
                    _statusMessage.value = "Starter modules synchronized."
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to restore starter modules."
                }
        }
    }

    fun deleteCommandLog(logId: String) {
        viewModelScope.launch {
            repository.deleteCommandLog(currentUserId, logId)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to delete log."
                }
        }
    }

    fun clearCommandLogs() {
        viewModelScope.launch {
            repository.clearCommandLogs(currentUserId)
                .onSuccess {
                    _statusMessage.value = "Command history cleared."
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to clear logs."
                }
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        val updated = _preferences.value.copy(autoSpeakReplies = enabled)
        _preferences.value = updated
        prefsStore.save(updated)
    }

    fun setWakePhraseRequired(required: Boolean) {
        val updated = _preferences.value.copy(requireWakePhrase = required)
        _preferences.value = updated
        prefsStore.save(updated)
    }

    fun setWakePhrase(phrase: String) {
        val updated = _preferences.value.copy(wakePhrase = phrase.trim().take(24).ifBlank { "Jarvis" })
        _preferences.value = updated
        prefsStore.save(updated)
    }

    fun setSpeechRate(rate: Float) {
        val updated = _preferences.value.copy(speechRate = rate.coerceIn(0.75f, 1.5f))
        _preferences.value = updated
        prefsStore.save(updated)
    }

    fun setOrbStyle(style: String) {
        val updated = _preferences.value.copy(orbStyle = style)
        _preferences.value = updated
        prefsStore.save(updated)
    }

    fun setThemeMode(mode: String) {
        val updated = _preferences.value.copy(themeMode = mode)
        _preferences.value = updated
        prefsStore.save(updated)
    }

    fun setCustomAvatarPath(path: String?) {
        val updated = _preferences.value.copy(customAvatarPath = path)
        _preferences.value = updated
        prefsStore.save(updated)
    }

    fun setCharacterId(characterId: String) {
        val updated = _preferences.value.copy(
            characterId = characterId.ifBlank { "aria" },
            customAvatarPath = null
        )
        _preferences.value = updated
        prefsStore.save(updated)
    }

    fun setAlwaysOnEnabled(enabled: Boolean) {
        val updated = _preferences.value.copy(alwaysOnEnabled = enabled)
        _preferences.value = updated
        prefsStore.save(updated)
    }

    fun setAutoReplyMessages(enabled: Boolean) {
        val updated = _preferences.value.copy(autoReplyMessages = enabled)
        _preferences.value = updated
        prefsStore.save(updated)
        _statusMessage.value = if (enabled) {
            "Smart AI message auto-reply enabled."
        } else {
            "Smart AI message auto-reply paused."
        }
    }

    fun sendSmartReplyToIncoming(context: Context, item: IncomingMessageItem) {
        val keys = _localApiKeys.value
        val appContext = context.applicationContext
        viewModelScope.launch {
            try {
                _statusMessage.value = "Drafting AI reply for ${item.sender}…"
                val reply = classifier.generateMessageReply(
                    sender = item.sender,
                    incomingMessage = item.messageText,
                    appName = item.appLabel,
                    localApiKeys = keys
                )
                val sent = JarvisRuntimeCoordinator.sendNotificationReply(
                    context = appContext,
                    item = item,
                    replyText = reply
                )
                _statusMessage.value = if (sent) {
                    "Replied to ${item.sender}: \"$reply\""
                } else {
                    "Could not send reply directly to ${item.appLabel} notification."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Smart reply failed", e)
                _statusMessage.value = e.localizedMessage ?: "Failed to send AI reply."
            }
        }
    }

    fun refreshPreferences() {
        _preferences.value = prefsStore.load()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private companion object {
        const val TAG = "OpenJarvisVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
