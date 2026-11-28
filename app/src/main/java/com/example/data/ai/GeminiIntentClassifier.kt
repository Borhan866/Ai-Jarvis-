package com.example.data.ai

import android.util.Log
import com.example.data.model.AssistantEmotion
import com.example.data.model.CommandLog
import com.example.data.model.IntentClassificationResult
import com.example.data.model.IntentModule
import com.example.data.model.ModuleActionType
import com.example.data.prefs.LocalApiKeys
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class GeminiIntentClassifier {

    private val intentSchema = Schema.obj(
        properties = mapOf(
            "matchedModuleId" to Schema.string(
                description = "Exact id of the matched intent module, or 'fallback_general' if no module fits."
            ),
            "matchedIntentKey" to Schema.string(
                description = "The intentKey of the matched module, or 'general_assistant' for fallback."
            ),
            "confidence" to Schema.double(
                description = "Classification confidence between 0.0 and 1.0."
            ),
            "reasoning" to Schema.string(
                description = "Brief 1-sentence explanation of why this module was selected."
            ),
            "slots" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "key" to Schema.string(description = "Slot name from the module's slotNames"),
                        "value" to Schema.string(description = "Extracted slot value from the utterance")
                    )
                ),
                description = "Extracted parameter slots for the matched module."
            ),
            "assistantReply" to Schema.string(
                description = "Helpful natural-language reply in the same language as the user's command (e.g., Bengali or English)."
            ),
            "codeLanguage" to Schema.string(
                description = "Programming language if generating code (e.g., 'kotlin', 'python', 'typescript'), otherwise empty.",
                nullable = true
            ),
            "codeSnippet" to Schema.string(
                description = "Complete, clean runnable code snippet when the user asks to write, fix, or refactor code.",
                nullable = true
            ),
            "designPaletteHexes" to Schema.array(
                items = Schema.string(description = "6-digit hex color like #22D3EE"),
                description = "4-5 cohesive #RRGGBB hex colors when generating UI/UX or graphic design specs.",
                nullable = true
            ),
            "deviceCommand" to Schema.string(
                description = "One of: torch_on, torch_off, wifi_settings, bluetooth_settings, display_settings, sound_settings, battery_settings, location_settings, app_settings, camera, launch_app, volume_up, volume_down, volume_mute, dial, sms, calendar_event, open_url, or empty.",
                nullable = true
            ),
            "deviceTarget" to Schema.string(
                description = "Target argument for deviceCommand (app name for launch_app, phone number for dial/sms, event title for calendar_event, URL for open_url).",
                nullable = true
            ),
            "emotion" to Schema.string(
                description = "Assistant emotion matching the reply mood: HAPPY, EXCITED, CODING, CURIOUS, CARING, or CALM.",
                nullable = true
            )
        ),
        optionalProperties = listOf(
            "codeLanguage",
            "codeSnippet",
            "designPaletteHexes",
            "deviceCommand",
            "deviceTarget",
            "emotion"
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = intentSchema
                temperature = 0.25f
            }
        )
    }

    suspend fun classifyAndRespond(
        utterance: String,
        enabledModules: List<IntentModule>,
        recentLogs: List<CommandLog> = emptyList(),
        inputSource: String = "TEXT",
        localApiKeys: LocalApiKeys = LocalApiKeys()
    ): IntentClassificationResult {
        val startedAt = System.currentTimeMillis()
        val prompt = buildRoutingPrompt(utterance, enabledModules, recentLogs)

        val rawJson = try {
            withTimeout(60_000L) {
                val groqKeys = localApiKeys.groqKeysList()
                when {
                    // Use Groq for typed chat when user has configured Groq keys
                    inputSource == "TEXT" && groqKeys.isNotEmpty() -> {
                        ExternalAiClient.callGroqJson(
                            apiKeys = groqKeys,
                            systemPrompt = prompt + "\n\nReturn ONLY a single valid JSON object matching keys: matchedModuleId, matchedIntentKey, confidence, reasoning, slots (array of {key, value}), assistantReply, codeLanguage, codeSnippet, designPaletteHexes, deviceCommand, deviceTarget, emotion.",
                            userMessage = utterance
                        )
                    }
                    // Use personal Gemini API key when provided by user
                    localApiKeys.hasGeminiKey -> {
                        ExternalAiClient.callGeminiRestJson(
                            apiKey = localApiKeys.geminiApiKey,
                            prompt = prompt + "\n\nReturn ONLY a valid JSON object matching keys: matchedModuleId, matchedIntentKey, confidence, reasoning, slots (array of {key, value}), assistantReply, codeLanguage, codeSnippet, designPaletteHexes, deviceCommand, deviceTarget, emotion."
                        )
                    }
                    // Built-in keyless Firebase AI Logic fallback
                    else -> {
                        val response = model.generateContent(prompt)
                        response.text ?: throw IllegalStateException("Gemini returned an empty classification response.")
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Intent classification timed out", e)
            throw IllegalStateException("Intent classification timed out after 60 seconds. Please try again.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI classification failed", e)
            throw e
        }

        val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
        return parseClassificationJson(rawJson, enabledModules, elapsedMs)
    }

    suspend fun generateMessageReply(
        sender: String,
        incomingMessage: String,
        appName: String,
        localApiKeys: LocalApiKeys
    ): String {
        val prompt = """
You are OpenJarvis, replying to an incoming message on behalf of the user.
Write ONE natural, polite, concise reply (1-2 sentences max) in the SAME language as the incoming message (Bengali if Bengali/Banglish, English if English).
Do not include quotes, markdown, or extra commentary—return ONLY the JSON {"reply": "..."}.

App: $appName
Sender: $sender
Incoming message: "$incomingMessage"
        """.trimIndent()

        val rawJson = withTimeout(30_000L) {
            val groqKeys = localApiKeys.groqKeysList()
            when {
                groqKeys.isNotEmpty() -> {
                    ExternalAiClient.callGroqJson(
                        apiKeys = groqKeys,
                        systemPrompt = "Return ONLY a JSON object with a single string field 'reply'.",
                        userMessage = prompt
                    )
                }
                localApiKeys.hasGeminiKey -> {
                    ExternalAiClient.callGeminiRestJson(
                        apiKey = localApiKeys.geminiApiKey,
                        prompt = prompt
                    )
                }
                else -> {
                    val replyModel = Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
                    val resp = replyModel.generateContent(prompt)
                    resp.text ?: "{\"reply\": \"Thanks for your message, I will get back to you shortly.\"}"
                }
            }
        }

        return try {
            val clean = rawJson.trim().let { text ->
                val s = text.indexOf('{')
                val e = text.lastIndexOf('}')
                if (s != -1 && e > s) text.substring(s, e + 1) else text
            }
            JSONObject(clean).optString("reply", "").takeIf { it.isNotBlank() }
                ?: rawJson.trim().take(240)
        } catch (_: Exception) {
            rawJson.trim().take(240).ifBlank { "Received your message, will reply soon." }
        }
    }

    private fun parseClassificationJson(
        rawJson: String,
        enabledModules: List<IntentModule>,
        elapsedMs: Long
    ): IntentClassificationResult {
        val cleanJson = rawJson.trim().let { text ->
            val start = text.indexOf('{')
            val end = text.lastIndexOf('}')
            if (start != -1 && end > start) text.substring(start, end + 1) else text
        }
        val json = JSONObject(cleanJson)
        val rawModuleId = json.optString("matchedModuleId", "fallback_general")
        val matchedModule = enabledModules.firstOrNull {
            it.id == rawModuleId || it.intentKey == json.optString("matchedIntentKey", "")
        }

        val resolvedModuleId = matchedModule?.id?.ifBlank { rawModuleId } ?: "fallback_general"
        val resolvedModuleName = matchedModule?.name ?: "General Assistant"
        val resolvedIntentKey = matchedModule?.intentKey
            ?: json.optString("matchedIntentKey", "general_assistant").ifBlank { "general_assistant" }
        val resolvedActionType = matchedModule?.resolvedActionType() ?: ModuleActionType.VOICE_REPLY

        val rawEmotion = json.optString("emotion", "").trim()
        val resolvedEmotion = if (rawEmotion.isNotBlank() && rawEmotion != "null") {
            AssistantEmotion.fromRaw(rawEmotion)
        } else {
            when (resolvedActionType) {
                ModuleActionType.CODE_STUDIO -> AssistantEmotion.CODING
                ModuleActionType.DESIGN_STUDIO -> AssistantEmotion.EXCITED
                ModuleActionType.DEVICE_CONTROL -> AssistantEmotion.HAPPY
                else -> AssistantEmotion.HAPPY
            }
        }

        val slotsMap = buildMap {
            val slotsArray = json.optJSONArray("slots")
            if (slotsArray != null) {
                for (i in 0 until slotsArray.length()) {
                    val obj = slotsArray.optJSONObject(i) ?: continue
                    val k = obj.optString("key", "").trim()
                    val v = obj.optString("value", "").trim()
                    if (k.isNotBlank() && v.isNotBlank()) {
                        put(k, v)
                    }
                }
            }

            put(CommandLog.SLOT_EMOTION, resolvedEmotion.name)

            val codeSnippet = json.optString("codeSnippet", "").trim()
            if (codeSnippet.isNotBlank() && codeSnippet != "null") {
                put(CommandLog.SLOT_CODE_SNIPPET, codeSnippet.take(2600))
                val lang = json.optString("codeLanguage", "").trim().takeIf { it.isNotBlank() && it != "null" } ?: "code"
                put(CommandLog.SLOT_CODE_LANGUAGE, lang)
            }

            val paletteArr = json.optJSONArray("designPaletteHexes")
            if (paletteArr != null && paletteArr.length() > 0) {
                val hexes = (0 until paletteArr.length())
                    .mapNotNull { paletteArr.optString(it, "").trim().takeIf { hex -> hex.matches(Regex("^#[0-9A-Fa-f]{6}$")) } }
                if (hexes.isNotEmpty()) {
                    put(CommandLog.SLOT_DESIGN_PALETTE, hexes.joinToString(","))
                }
            }

            val deviceCommand = json.optString("deviceCommand", "").trim()
            if (deviceCommand.isNotBlank() && deviceCommand != "null") {
                put(CommandLog.SLOT_DEVICE_COMMAND, deviceCommand)
                val deviceTarget = json.optString("deviceTarget", "").trim()
                if (deviceTarget.isNotBlank() && deviceTarget != "null") {
                    put(CommandLog.SLOT_DEVICE_TARGET, deviceTarget.take(200))
                }
            }
        }

        val confidence = json.optDouble("confidence", 0.5).coerceIn(0.0, 1.0)
        val reasoning = json.optString("reasoning", "Matched based on semantic intent.")
        val reply = json.optString("assistantReply", "Command processed.")

        return IntentClassificationResult(
            matchedModuleId = resolvedModuleId,
            matchedModuleName = resolvedModuleName,
            matchedIntentKey = resolvedIntentKey,
            actionType = resolvedActionType,
            confidenceScore = confidence,
            reasoning = reasoning,
            slots = slotsMap,
            assistantReply = reply,
            latencyMs = elapsedMs,
            emotion = resolvedEmotion
        )
    }

    private fun buildRoutingPrompt(
        utterance: String,
        enabledModules: List<IntentModule>,
        recentLogs: List<CommandLog>
    ): String {
        val modulesBlock = if (enabledModules.isEmpty()) {
            "No custom intent modules are currently enabled. Use matchedModuleId='fallback_general' and matchedIntentKey='general_assistant'."
        } else {
            enabledModules.joinToString("\n\n") { mod ->
                buildString {
                    append("- id: \"${mod.id}\"\n")
                    append("  intentKey: \"${mod.intentKey}\"\n")
                    append("  name: \"${mod.name}\"\n")
                    append("  priorityWeight: ${mod.priorityWeight}\n")
                    append("  actionType: \"${mod.actionType}\"\n")
                    append("  description: \"${mod.description}\"\n")
                    append("  triggerPhrases: ${mod.triggerPhrases.joinToString(", ", "[", "]") { "\"$it\"" }}\n")
                    append("  slotNames: ${mod.slotNames.joinToString(", ", "[", "]") { "\"$it\"" }}\n")
                    if (mod.responseTemplate.isNotBlank()) {
                        append("  responseTemplate: \"${mod.responseTemplate}\"")
                    }
                }
            }
        }

        val contextBlock = if (recentLogs.isEmpty()) {
            "None"
        } else {
            recentLogs.take(2).reversed().joinToString("\n") { log ->
                "User: ${log.transcript} -> [${log.matchedIntentKey}] Assistant: ${log.assistantReply}"
            }
        }

        return """
You are OpenJarvis, a full-capability multilingual AI assistant for Android mobile control, software coding, UI/UX design, and general Q&A.
Respond in the SAME language as the user (e.g., if the user writes/speaks Bengali or Banglish, reply naturally in Bengali; if English, reply in English).

Routing & Capabilities:
1. Match the user's command to the best enabled intent recognition module (respecting priorityWeight on ties), or use 'fallback_general' if none fit well.
2. Mobile Control (`DEVICE_CONTROL`): Populate `deviceCommand` with one of:
   - `torch_on` / `torch_off` (flashlight / torch on or off)
   - `volume_up` / `volume_down` / `volume_mute` (media volume control)
   - `wifi_settings` / `bluetooth_settings` / `display_settings` / `sound_settings` / `battery_settings` / `location_settings` / `app_settings`
   - `camera` (open device camera)
   - `launch_app` (open installed app like WhatsApp, YouTube, Chrome, Maps, Clock, Calculator, Telegram, Messenger — put app name in `deviceTarget`)
   - `dial` (with phone number in `deviceTarget`)
   - `sms` (with phone number or recipient in `deviceTarget`)
   - `calendar_event` (with event title in `deviceTarget`)
   - `open_url` (with https URL in `deviceTarget`)
3. Coding (`CODE_STUDIO` or any coding request): Put concise explanation in `assistantReply` and complete runnable code in `codeSnippet` with `codeLanguage`.
4. Designing (`DESIGN_STUDIO` or any UI/UX design request): Put structured layout/typography/component blueprint in `assistantReply` and 4-5 cohesive `#RRGGBB` hex colors in `designPaletteHexes`.
5. General Q&A: Give clear, accurate, direct answers in `assistantReply`.
6. Emotion (`emotion`): Choose ONE mood reflecting your reply (`HAPPY`, `EXCITED`, `CODING`, `CURIOUS`, `CARING`, `CALM`).

Enabled Intent Recognition Modules:
$modulesBlock

Recent Conversation Context:
$contextBlock

User Message:
"$utterance"
        """.trimIndent()
    }

    private companion object {
        const val TAG = "GeminiIntentClassifier"
    }
}
