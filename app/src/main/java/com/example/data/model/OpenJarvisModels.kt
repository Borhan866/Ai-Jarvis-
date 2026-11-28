package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONObject

enum class AssistantEmotion(
    val label: String,
    val emoji: String,
    val colorHex: Long
) {
    CALM(label = "Calm", emoji = "😌", colorHex = 0xFF8B5CF6),
    HAPPY(label = "Happy", emoji = "😊", colorHex = 0xFF34D399),
    CURIOUS(label = "Listening", emoji = "👂", colorHex = 0xFF38BDF8),
    THINKING(label = "Thinking", emoji = "🤔", colorHex = 0xFFF59E0B),
    EXCITED(label = "Excited", emoji = "✨", colorHex = 0xFFF472B6),
    CODING(label = "Coding", emoji = "💻", colorHex = 0xFF60A5FA),
    CARING(label = "Caring", emoji = "💜", colorHex = 0xFFC084FC);

    companion object {
        fun fromRaw(raw: String?): AssistantEmotion {
            if (raw.isNullOrBlank()) return CALM
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: CALM
        }
    }
}

data class AssistantCharacter(
    val id: String,
    val name: String,
    val genderLabel: String,
    val tagline: String,
    @DrawableRes val avatarRes: Int
)

object JarvisCharacters {
    val all: List<AssistantCharacter> = listOf(
        AssistantCharacter(
            id = "aria",
            name = "Aria",
            genderLabel = "Girl",
            tagline = "Warm & expressive voice companion",
            avatarRes = R.drawable.img_char_aria
        ),
        AssistantCharacter(
            id = "zoya",
            name = "Zoya",
            genderLabel = "Girl",
            tagline = "Creative & vibrant UI designer",
            avatarRes = R.drawable.img_char_zoya
        ),
        AssistantCharacter(
            id = "meera",
            name = "Meera",
            genderLabel = "Girl",
            tagline = "Gentle & caring everyday helper",
            avatarRes = R.drawable.img_char_meera
        ),
        AssistantCharacter(
            id = "ayaan",
            name = "Ayaan",
            genderLabel = "Boy",
            tagline = "Sharp coding & phone control pro",
            avatarRes = R.drawable.img_char_ayaan
        ),
        AssistantCharacter(
            id = "rohan",
            name = "Rohan",
            genderLabel = "Boy",
            tagline = "Calm & analytical tech researcher",
            avatarRes = R.drawable.img_char_rohan
        ),
        AssistantCharacter(
            id = "neural_orb",
            name = "Neural Orb",
            genderLabel = "Orb",
            tagline = "Classic ambient Jarvis core",
            avatarRes = R.drawable.img_jarvis_neural_banner
        )
    )

    fun findById(id: String?): AssistantCharacter {
        return all.firstOrNull { it.id == id } ?: all.first()
    }
}

enum class ModuleActionType(
    val label: String,
    val summary: String
) {
    VOICE_REPLY(
        label = "Spoken Answer",
        summary = "Synthesizes a concise, voice-ready reply using module instructions."
    ),
    DEVICE_CONTROL(
        label = "Mobile Control",
        summary = "Controls flashlight, volume, Wi-Fi/Bluetooth/Display settings, dialer, SMS, and calendar."
    ),
    SET_ALARM_TIMER(
        label = "Alarm & Timer",
        summary = "Extracts duration or time and launches Android Clock timer or alarm."
    ),
    CREATE_MEMO(
        label = "Structured Memo",
        summary = "Captures structured notes/tasks with topic & urgency for sharing."
    ),
    WEB_LOOKUP(
        label = "Knowledge Search",
        summary = "Answers the query and prepares a 1-tap web search lookup."
    ),
    CODE_STUDIO(
        label = "Coding Studio",
        summary = "Generates clean syntax-formatted code blocks with 1-tap Copy & Share."
    ),
    DESIGN_STUDIO(
        label = "Design Architect",
        summary = "Produces UI/UX layout blueprints and live color palette swatches."
    ),
    CUSTOM_PROMPT(
        label = "Custom Agent Skill",
        summary = "Executes a specialized prompt template over extracted slots."
    );

    companion object {
        fun fromRaw(raw: String): ModuleActionType {
            return entries.firstOrNull { it.name == raw } ?: VOICE_REPLY
        }
    }
}

@Keep
@IgnoreExtraProperties
data class IntentModule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val intentKey: String = "",
    val description: String = "",
    val triggerPhrases: List<String> = emptyList(),
    val slotNames: List<String> = emptyList(),
    val actionType: String = ModuleActionType.VOICE_REPLY.name,
    val responseTemplate: String = "",
    val enabled: Boolean = true,
    val priorityWeight: Long = 5L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedActionType(): ModuleActionType = ModuleActionType.fromRaw(actionType)
}

data class IntentModuleDraft(
    val id: String? = null,
    val name: String = "",
    val intentKey: String = "",
    val description: String = "",
    val triggerPhrases: List<String> = emptyList(),
    val slotNames: List<String> = emptyList(),
    val actionType: ModuleActionType = ModuleActionType.VOICE_REPLY,
    val responseTemplate: String = "",
    val enabled: Boolean = true,
    val priorityWeight: Int = 5
)

@Keep
@IgnoreExtraProperties
data class CommandLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val transcript: String = "",
    val inputSource: String = "VOICE",
    val matchedModuleId: String = "",
    val matchedModuleName: String = "",
    val matchedIntentKey: String = "",
    val confidenceScore: Double = 0.0,
    val extractedSlotsJson: String = "{}",
    val assistantReply: String = "",
    val latencyMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun parsedSlots(): Map<String, String> {
        return try {
            val json = JSONObject(extractedSlotsJson)
            buildMap {
                json.keys().forEach { key ->
                    val value = json.optString(key, "")
                    if (value.isNotBlank()) put(key, value)
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun visibleSlots(): Map<String, String> =
        parsedSlots().filterKeys { !it.startsWith("_") }

    fun codeSnippet(): String? = parsedSlots()[SLOT_CODE_SNIPPET]
    fun codeLanguage(): String? = parsedSlots()[SLOT_CODE_LANGUAGE]
    fun designPaletteHexes(): List<String> = parsedSlots()[SLOT_DESIGN_PALETTE]
        ?.split(",")
        ?.map { it.trim() }
        ?.filter { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) }
        .orEmpty()

    fun deviceCommand(): String? = parsedSlots()[SLOT_DEVICE_COMMAND]
    fun deviceTarget(): String? = parsedSlots()[SLOT_DEVICE_TARGET]
    fun emotion(): AssistantEmotion = AssistantEmotion.fromRaw(parsedSlots()[SLOT_EMOTION])

    companion object {
        const val SLOT_CODE_SNIPPET = "_code_snippet"
        const val SLOT_CODE_LANGUAGE = "_code_language"
        const val SLOT_DESIGN_PALETTE = "_design_palette"
        const val SLOT_DEVICE_COMMAND = "_device_command"
        const val SLOT_DEVICE_TARGET = "_device_target"
        const val SLOT_EMOTION = "_emotion"
    }
}

data class IntentClassificationResult(
    val matchedModuleId: String,
    val matchedModuleName: String,
    val matchedIntentKey: String,
    val actionType: ModuleActionType,
    val confidenceScore: Double,
    val reasoning: String,
    val slots: Map<String, String>,
    val assistantReply: String,
    val latencyMs: Long,
    val emotion: AssistantEmotion = AssistantEmotion.HAPPY
)

object StarterIntentModules {
    val defaults: List<IntentModuleDraft> = listOf(
        IntentModuleDraft(
            name = "Mobile Controller",
            intentKey = "mobile_device_control",
            description = "Controls flashlight/torch, media volume, Wi-Fi, Bluetooth, Display, Sound, Battery settings, dialer, SMS drafts, and calendar events.",
            triggerPhrases = listOf(
                "turn on flashlight",
                "open wifi settings",
                "mute volume",
                "dial number",
                "schedule calendar event"
            ),
            slotNames = listOf("command_action", "target_value"),
            actionType = ModuleActionType.DEVICE_CONTROL,
            responseTemplate = "Confirm the device action clearly and concisely in the user's language.",
            enabled = true,
            priorityWeight = 10
        ),
        IntentModuleDraft(
            name = "Code Architect",
            intentKey = "coding_assistant",
            description = "Writes, debugs, refactors, or explains code in Kotlin, Python, JavaScript, TypeScript, SQL, or any programming language.",
            triggerPhrases = listOf(
                "write kotlin code",
                "debug this function",
                "build an api endpoint",
                "create compose screen"
            ),
            slotNames = listOf("language", "task_summary"),
            actionType = ModuleActionType.CODE_STUDIO,
            responseTemplate = "Explain the implementation briefly and provide complete runnable code in codeSnippet.",
            enabled = true,
            priorityWeight = 9
        ),
        IntentModuleDraft(
            name = "Design Studio",
            intentKey = "ui_design_architect",
            description = "Creates UI/UX screen concepts, component hierarchies, typography pairings, and cohesive hex color palettes.",
            triggerPhrases = listOf(
                "design a dashboard",
                "suggest color palette",
                "create mobile ui layout",
                "redesign onboarding"
            ),
            slotNames = listOf("design_type", "style_vibe"),
            actionType = ModuleActionType.DESIGN_STUDIO,
            responseTemplate = "Provide a structured visual design blueprint plus 4-5 cohesive hex colors in designPaletteHexes.",
            enabled = true,
            priorityWeight = 9
        ),
        IntentModuleDraft(
            name = "Focus Timer",
            intentKey = "set_focus_timer",
            description = "Triggers when the user wants to start a countdown, alarm, Pomodoro block, or timed reminder.",
            triggerPhrases = listOf("start a timer", "set focus session", "set alarm for"),
            slotNames = listOf("duration_minutes", "label"),
            actionType = ModuleActionType.SET_ALARM_TIMER,
            responseTemplate = "Confirm the duration in minutes and focus label warmly in one crisp sentence.",
            enabled = true,
            priorityWeight = 8
        ),
        IntentModuleDraft(
            name = "Field Note",
            intentKey = "capture_field_note",
            description = "Captures ideas, reminders, action items, or quick voice memos for later review or sharing.",
            triggerPhrases = listOf("take a note", "remember that", "log idea"),
            slotNames = listOf("topic", "content", "urgency"),
            actionType = ModuleActionType.CREATE_MEMO,
            responseTemplate = "Acknowledge the captured note and summarize the key takeaway briefly.",
            enabled = true,
            priorityWeight = 7
        ),
        IntentModuleDraft(
            name = "Deep Research",
            intentKey = "web_knowledge_lookup",
            description = "Handles factual Q&A, developer docs questions, explanations, translations, or topic comparisons.",
            triggerPhrases = listOf("look up", "explain how", "answer my question"),
            slotNames = listOf("query", "domain"),
            actionType = ModuleActionType.WEB_LOOKUP,
            responseTemplate = "Give a clear, accurate, easy-to-read answer in the user's language.",
            enabled = true,
            priorityWeight = 7
        )
    )
}
