package com.example.data.prefs

import android.content.Context

data class LocalApiKeys(
    val geminiApiKey: String = "",
    val groqApiKeysRaw: String = "",
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = DEFAULT_ELEVENLABS_VOICE_ID
) {
    fun groqKeysList(): List<String> {
        return groqApiKeysRaw
            .split(',', '\n', ';', ' ')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    val hasGeminiKey: Boolean get() = geminiApiKey.isNotBlank()
    val hasGroqKeys: Boolean get() = groqKeysList().isNotEmpty()
    val hasElevenLabsKey: Boolean get() = elevenLabsApiKey.isNotBlank()

    companion object {
        const val DEFAULT_ELEVENLABS_VOICE_ID = "21m00Tcm4TlvDq8ikWAM"

        val ELEVENLABS_VOICES: List<Pair<String, String>> = listOf(
            "21m00Tcm4TlvDq8ikWAM" to "Rachel",
            "EXAVITQu4vr4xnSDxMaL" to "Bella",
            "ErXwobaYiN019PkySvjV" to "Antoni",
            "pNInz6obpgDQGcFmaJgB" to "Adam",
            "TxGEqnHWrfWFTfGW9XjX" to "Josh"
        )
    }
}

class ApiKeyStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("openjarvis_local_keys", Context.MODE_PRIVATE)

    fun load(): LocalApiKeys {
        return LocalApiKeys(
            geminiApiKey = prefs.getString(KEY_GEMINI, "")?.trim().orEmpty(),
            groqApiKeysRaw = prefs.getString(KEY_GROQ, "")?.trim().orEmpty(),
            elevenLabsApiKey = prefs.getString(KEY_ELEVENLABS, "")?.trim().orEmpty(),
            elevenLabsVoiceId = prefs.getString(KEY_ELEVENLABS_VOICE, LocalApiKeys.DEFAULT_ELEVENLABS_VOICE_ID)
                ?.takeIf { it.isNotBlank() }
                ?: LocalApiKeys.DEFAULT_ELEVENLABS_VOICE_ID
        )
    }

    fun saveGeminiKey(key: String): LocalApiKeys {
        prefs.edit().putString(KEY_GEMINI, key.trim()).apply()
        return load()
    }

    fun saveGroqKeys(keysRaw: String): LocalApiKeys {
        prefs.edit().putString(KEY_GROQ, keysRaw.trim()).apply()
        return load()
    }

    fun saveElevenLabsKey(key: String): LocalApiKeys {
        prefs.edit().putString(KEY_ELEVENLABS, key.trim()).apply()
        return load()
    }

    fun saveElevenLabsVoice(voiceId: String): LocalApiKeys {
        prefs.edit().putString(KEY_ELEVENLABS_VOICE, voiceId).apply()
        return load()
    }

    private companion object {
        const val KEY_GEMINI = "user_gemini_api_key"
        const val KEY_GROQ = "user_groq_api_keys"
        const val KEY_ELEVENLABS = "user_elevenlabs_api_key"
        const val KEY_ELEVENLABS_VOICE = "user_elevenlabs_voice_id"
    }
}
