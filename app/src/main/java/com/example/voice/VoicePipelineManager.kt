package com.example.voice

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.ai.ExternalAiClient
import com.example.data.prefs.LocalApiKeys
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class VoicePipelineState(
    val isSpeechAvailable: Boolean = false,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val partialTranscript: String = "",
    val rmsDb: Float = 0f,
    val voiceError: String? = null
)

class VoicePipelineManager(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val ttsScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var mediaPlayer: MediaPlayer? = null
    private var elevenLabsJob: Job? = null
    private var ttsReady = false
    private var currentSpeechRate = 1.0f
    private var elevenLabsApiKey: String = ""
    private var elevenLabsVoiceId: String = LocalApiKeys.DEFAULT_ELEVENLABS_VOICE_ID

    private val _state = MutableStateFlow(
        VoicePipelineState(
            isSpeechAvailable = SpeechRecognizer.isRecognitionAvailable(appContext)
        )
    )
    val state: StateFlow<VoicePipelineState> = _state.asStateFlow()

    init {
        initTts()
    }

    private fun initTts() {
        try {
            textToSpeech = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val result = textToSpeech?.setLanguage(Locale.getDefault())
                    ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                        result != TextToSpeech.LANG_NOT_SUPPORTED
                    textToSpeech?.setSpeechRate(currentSpeechRate)
                    textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _state.value = _state.value.copy(isSpeaking = true)
                        }

                        override fun onDone(utteranceId: String?) {
                            _state.value = _state.value.copy(isSpeaking = false)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _state.value = _state.value.copy(isSpeaking = false)
                        }
                    })
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "TextToSpeech unavailable", e)
        }
    }

    fun setSpeechRate(rate: Float) {
        currentSpeechRate = rate.coerceIn(0.6f, 1.8f)
        try {
            textToSpeech?.setSpeechRate(currentSpeechRate)
        } catch (_: Exception) {
        }
    }

    fun configureElevenLabs(apiKey: String, voiceId: String) {
        elevenLabsApiKey = apiKey.trim()
        elevenLabsVoiceId = voiceId.ifBlank { LocalApiKeys.DEFAULT_ELEVENLABS_VOICE_ID }
    }

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _state.value = _state.value.copy(
                isSpeechAvailable = false,
                isListening = false,
                voiceError = "On-device speech recognition service is unavailable on this device. Use the command bar below."
            )
            return
        }

        stopSpeaking()
        destroyRecognizer()

        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = _state.value.copy(
                        isListening = true,
                        partialTranscript = "",
                        voiceError = null
                    )
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _state.value = _state.value.copy(rmsDb = normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _state.value = _state.value.copy(isListening = false, rmsDb = 0f)
                }

                override fun onError(error: Int) {
                    val message = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Try speaking again or type your command."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out. Tap the orb to speak again."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice capture."
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Speech service network error. You can type commands below."
                        else -> "Voice capture stopped (code $error). You can type commands below."
                    }
                    _state.value = _state.value.copy(
                        isListening = false,
                        rmsDb = 0f,
                        voiceError = message
                    )
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    _state.value = _state.value.copy(
                        isListening = false,
                        rmsDb = 0f,
                        partialTranscript = best
                    )
                    if (best.isNotBlank()) {
                        onFinalTranscript(best)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val partial = matches?.firstOrNull()?.trim().orEmpty()
                    if (partial.isNotBlank()) {
                        _state.value = _state.value.copy(partialTranscript = partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }

            speechRecognizer = recognizer
            _state.value = _state.value.copy(isListening = true, voiceError = null, partialTranscript = "")
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            _state.value = _state.value.copy(
                isListening = false,
                rmsDb = 0f,
                voiceError = e.localizedMessage ?: "Failed to start voice capture."
            )
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(isListening = false, rmsDb = 0f)
    }

    fun clearVoiceError() {
        _state.value = _state.value.copy(voiceError = null)
    }

    fun speak(text: String) {
        if (text.isBlank()) return
        stopSpeaking()

        val key = elevenLabsApiKey
        if (key.isNotBlank()) {
            elevenLabsJob = ttsScope.launch {
                _state.value = _state.value.copy(isSpeaking = true)
                try {
                    val audioBytes = ExternalAiClient.synthesizeElevenLabsSpeech(
                        apiKey = key,
                        voiceId = elevenLabsVoiceId,
                        text = text
                    )
                    val audioFile = withContext(Dispatchers.IO) {
                        File(appContext.cacheDir, "elevenlabs_tts.mp3").apply {
                            writeBytes(audioBytes)
                        }
                    }
                    playAudioFile(audioFile.absolutePath)
                } catch (e: Exception) {
                    Log.w(TAG, "ElevenLabs TTS failed, falling back to device TTS", e)
                    _state.value = _state.value.copy(isSpeaking = false)
                    speakWithDeviceTts(text)
                }
            }
        } else {
            speakWithDeviceTts(text)
        }
    }

    private fun playAudioFile(path: String) {
        try {
            releaseMediaPlayer()
            val player = MediaPlayer().apply {
                setDataSource(path)
                setOnPreparedListener { mp ->
                    try {
                        mp.start()
                        _state.value = _state.value.copy(isSpeaking = true)
                    } catch (e: Exception) {
                        Log.w(TAG, "MediaPlayer start failed", e)
                        _state.value = _state.value.copy(isSpeaking = false)
                        releaseMediaPlayer()
                    }
                }
                setOnCompletionListener {
                    _state.value = _state.value.copy(isSpeaking = false)
                    releaseMediaPlayer()
                }
                setOnErrorListener { _, _, _ ->
                    _state.value = _state.value.copy(isSpeaking = false)
                    releaseMediaPlayer()
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
            _state.value = _state.value.copy(isSpeaking = true)
        } catch (e: Exception) {
            Log.w(TAG, "MediaPlayer failed for ElevenLabs audio", e)
            _state.value = _state.value.copy(isSpeaking = false)
            releaseMediaPlayer()
        }
    }

    private fun speakWithDeviceTts(text: String) {
        if (!ttsReady || text.isBlank()) return
        try {
            textToSpeech?.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "openjarvis_${System.currentTimeMillis()}"
            )
        } catch (e: Exception) {
            Log.w(TAG, "TTS speak failed", e)
        }
    }

    fun stopSpeaking() {
        elevenLabsJob?.cancel()
        elevenLabsJob = null
        releaseMediaPlayer()
        try {
            textToSpeech?.stop()
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(isSpeaking = false)
    }

    private fun releaseMediaPlayer() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    private fun destroyRecognizer() {
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    fun release() {
        ttsScope.cancel()
        destroyRecognizer()
        releaseMediaPlayer()
        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        } catch (_: Exception) {
        }
        textToSpeech = null
    }

    private companion object {
        const val TAG = "VoicePipelineManager"
    }
}
