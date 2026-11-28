package com.example.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

object ExternalAiClient {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val groqRotationIndex = AtomicInteger(0)
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun callGroqJson(
        apiKeys: List<String>,
        systemPrompt: String,
        userMessage: String
    ): String = withContext(Dispatchers.IO) {
        require(apiKeys.isNotEmpty()) { "No Groq API keys configured." }

        val startIndex = Math.floorMod(groqRotationIndex.getAndIncrement(), apiKeys.size)
        var lastError: String = "Groq request failed."

        for (offset in apiKeys.indices) {
            val key = apiKeys[(startIndex + offset) % apiKeys.size]
            val bodyJson = JSONObject().apply {
                put("model", "llama-3.3-70b-versatile")
                put("temperature", 0.25)
                put("response_format", JSONObject().put("type", "json_object"))
                put(
                    "messages",
                    JSONArray().apply {
                        put(JSONObject().put("role", "system").put("content", systemPrompt))
                        put(JSONObject().put("role", "user").put("content", userMessage))
                    }
                )
            }

            val request = Request.Builder()
                .url("https://api.groq.com/openai/v1/chat/completions")
                .addHeader("Authorization", "Bearer $key")
                .addHeader("Content-Type", "application/json")
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val parsed = JSONObject(rawBody)
                    val content = parsed
                        .optJSONArray("choices")
                        ?.optJSONObject(0)
                        ?.optJSONObject("message")
                        ?.optString("content")
                        .orEmpty()
                    if (content.isNotBlank()) {
                        return@withContext content
                    }
                    lastError = "Groq returned an empty response."
                } else {
                    val errMsg = extractErrorMessage(rawBody) ?: "HTTP ${response.code}"
                    lastError = "Groq API error (${response.code}): $errMsg"
                    // Rotate to next key on rate limit (429) or auth failure (401/403)
                    if (response.code !in setOf(401, 403, 429, 500, 502, 503)) {
                        throw IllegalStateException(lastError)
                    }
                }
            }
        }

        throw IllegalStateException(lastError)
    }

    suspend fun callGeminiRestJson(
        apiKey: String,
        prompt: String
    ): String = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "No Gemini API key configured." }

        val bodyJson = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", prompt))
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.25)
                    put("responseMimeType", "application/json")
                }
            )
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${apiKey.trim()}"
        val request = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = extractErrorMessage(rawBody) ?: "HTTP ${response.code}"
                throw IllegalStateException("Gemini API key error (${response.code}): $errMsg")
            }

            val parsed = JSONObject(rawBody)
            val text = parsed
                .optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                .orEmpty()

            if (text.isBlank()) {
                throw IllegalStateException("Gemini returned an empty response.")
            }
            text
        }
    }

    suspend fun synthesizeElevenLabsSpeech(
        apiKey: String,
        voiceId: String,
        text: String
    ): ByteArray = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "No ElevenLabs API key configured." }

        val bodyJson = JSONObject().apply {
            put("text", text.take(1600))
            put("model_id", "eleven_multilingual_v2")
            put(
                "voice_settings",
                JSONObject().apply {
                    put("stability", 0.5)
                    put("similarity_boost", 0.75)
                }
            )
        }

        val request = Request.Builder()
            .url("https://api.elevenlabs.io/v1/text-to-speech/$voiceId")
            .addHeader("xi-api-key", apiKey.trim())
            .addHeader("Accept", "audio/mpeg")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty()
                val errMsg = extractErrorMessage(errBody) ?: "HTTP ${response.code}"
                throw IllegalStateException("ElevenLabs error (${response.code}): $errMsg")
            }
            val bytes = response.body?.bytes()
            if (bytes == null || bytes.isEmpty()) {
                throw IllegalStateException("ElevenLabs returned empty audio.")
            }
            bytes
        }
    }

    private fun extractErrorMessage(rawBody: String): String? {
        return try {
            val obj = JSONObject(rawBody)
            obj.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: obj.optString("detail")?.takeIf { it.isNotBlank() }
                ?: obj.optString("message")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }
}
