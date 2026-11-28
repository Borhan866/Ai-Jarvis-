package com.example.ui.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AssistantEmotion
import com.example.data.model.CommandLog
import com.example.data.model.IntentModule
import com.example.data.model.JarvisCharacters
import com.example.data.model.ModuleActionType
import com.example.device.MobileControlExecutor
import com.example.ui.AssistantPreferences
import com.example.ui.ClassificationUiState
import com.example.ui.UiState
import com.example.ui.components.JarvisAvatarImage
import com.example.ui.theme.CardPlum
import com.example.ui.theme.CardPlumBright
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OrchidGlow
import com.example.ui.theme.VioletBorder
import com.example.voice.VoicePipelineState

@Composable
fun AssistantScreen(
    modulesState: UiState<List<IntentModule>>,
    logsState: UiState<List<CommandLog>>,
    classificationState: ClassificationUiState,
    voiceState: VoicePipelineState,
    preferences: AssistantPreferences,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onClearVoiceError: () -> Unit,
    onOpenModules: () -> Unit,
    onShowFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var commandText by remember { mutableStateOf("") }
    var permissionDeniedNote by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = false
            onStartListening()
        } else {
            permissionDeniedNote = true
        }
    }

    val modules = (modulesState as? UiState.Success)?.data.orEmpty()
    val enabledModules = modules.filter { it.enabled }
    val moduleActionLookup = remember(modules) {
        modules.associate { it.id to it.resolvedActionType() }
    }

    val quickActions = remember {
        listOf(
            Triple("Flashlight On", Icons.Filled.FlashlightOn, "Turn on mobile flashlight"),
            Triple("Wi-Fi Settings", Icons.Filled.SettingsRemote, "Open Wi-Fi settings"),
            Triple("Write Code", Icons.Filled.Code, "Write a Kotlin Jetpack Compose animated counter button"),
            Triple("UI Design", Icons.Filled.Palette, "Design a dark fintech wallet dashboard with color palette")
        )
    }

    val activeCharacter = remember(preferences.characterId) {
        JarvisCharacters.findById(preferences.characterId)
    }

    val chronologicalLogs = remember(logsState) {
        ((logsState as? UiState.Success)?.data.orEmpty()).reversed()
    }
    val listState = rememberLazyListState()
    val isClassifying = classificationState is ClassificationUiState.Classifying

    val itemCount = chronologicalLogs.size +
        (if (isClassifying || classificationState is ClassificationUiState.Error) 1 else 0) + 1

    LaunchedEffect(chronologicalLogs.size, isClassifying) {
        if (itemCount > 0) {
            listState.animateScrollToItem((itemCount - 1).coerceAtLeast(0))
        }
    }

    val triggerVoiceCapture: () -> Unit = {
        onClearVoiceError()
        if (voiceState.isListening) {
            onStopListening()
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                permissionDeniedNote = false
                onStartListening()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Compact Top Status Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${activeCharacter.name} Chat",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val headerEmotion = when {
                            voiceState.isListening -> AssistantEmotion.CURIOUS
                            isClassifying -> AssistantEmotion.THINKING
                            classificationState is ClassificationUiState.Result -> classificationState.classification.emotion
                            voiceState.isSpeaking -> AssistantEmotion.HAPPY
                            else -> AssistantEmotion.CALM
                        }
                        StatusDotPill(
                            label = when {
                                voiceState.isListening -> "${headerEmotion.emoji} LISTENING"
                                isClassifying -> "${headerEmotion.emoji} THINKING"
                                voiceState.isSpeaking -> "${headerEmotion.emoji} SPEAKING"
                                else -> "${headerEmotion.emoji} ONLINE"
                            },
                            active = voiceState.isListening || isClassifying || voiceState.isSpeaking
                        )
                    }
                }

                IconButton(
                    onClick = {
                        if (voiceState.isSpeaking) onStopSpeaking()
                        onToggleAutoSpeak(!preferences.autoSpeakReplies)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_auto_speak_button")
                ) {
                    Icon(
                        imageVector = if (preferences.autoSpeakReplies) {
                            Icons.AutoMirrored.Filled.VolumeUp
                        } else {
                            Icons.AutoMirrored.Filled.VolumeOff
                        },
                        contentDescription = if (preferences.autoSpeakReplies) {
                            "Auto-speak enabled"
                        } else {
                            "Auto-speak muted"
                        },
                        tint = if (preferences.autoSpeakReplies) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            AnimatedVisibility(visible = voiceState.isListening) {
                LiveListeningStrip(
                    rmsDb = voiceState.rmsDb,
                    partialTranscript = voiceState.partialTranscript,
                    wakePhrase = if (preferences.requireWakePhrase) preferences.wakePhrase else null,
                    onStop = onStopListening
                )
            }

            if (permissionDeniedNote) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.mic_permission_needed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (voiceState.voiceError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Text(
                        text = voiceState.voiceError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Scrollable Chat Window
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("assistant_chat_list"),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (chronologicalLogs.isEmpty() &&
                    classificationState !is ClassificationUiState.Classifying
                ) {
                    item(key = "welcome_bubble") {
                        JarvisWelcomeBubble(
                            enabledModuleCount = enabledModules.size,
                            wakePhrase = if (preferences.requireWakePhrase) preferences.wakePhrase else null,
                            onSampleClick = onSubmitTextCommand
                        )
                    }
                }

                items(chronologicalLogs, key = { it.id }) { log ->
                    val actionType = moduleActionLookup[log.matchedModuleId]
                        ?: inferActionFromIntentKey(log.matchedIntentKey)
                    val allSlots = remember(log.id, log.extractedSlotsJson) { log.parsedSlots() }
                    val codeSnippet = allSlots[CommandLog.SLOT_CODE_SNIPPET]
                    val codeLanguage = allSlots[CommandLog.SLOT_CODE_LANGUAGE]
                    val paletteHexes = remember(allSlots) {
                        allSlots[CommandLog.SLOT_DESIGN_PALETTE]
                            ?.split(",")
                            ?.map { it.trim() }
                            ?.filter { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) }
                            .orEmpty()
                    }
                    val deviceCommand = allSlots[CommandLog.SLOT_DEVICE_COMMAND]
                    val deviceTarget = allSlots[CommandLog.SLOT_DEVICE_TARGET]
                    val emotion = AssistantEmotion.fromRaw(allSlots[CommandLog.SLOT_EMOTION])

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        UserChatBubble(
                            message = log.transcript,
                            isVoice = log.inputSource == "VOICE"
                        )
                        JarvisReplyBubble(
                            characterName = activeCharacter.name,
                            characterId = preferences.characterId,
                            customAvatarPath = preferences.customAvatarPath,
                            emotion = emotion,
                            replyText = log.assistantReply,
                            codeSnippet = codeSnippet,
                            codeLanguage = codeLanguage,
                            paletteHexes = paletteHexes,
                            deviceCommand = deviceCommand,
                            actionType = actionType,
                            isSpeaking = voiceState.isSpeaking,
                            onSpeak = { onSpeakText(log.assistantReply) },
                            onStopSpeaking = onStopSpeaking,
                            onCopyText = { text, label ->
                                clipboard.setText(AnnotatedString(text))
                                onShowFeedback("$label copied to clipboard")
                            },
                            onShareCode = { code ->
                                try {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, code)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Code"))
                                } catch (_: Exception) {
                                }
                            },
                            onTriggerAction = {
                                val feedback = MobileControlExecutor.runAction(
                                    context = context,
                                    actionType = actionType,
                                    moduleName = log.matchedModuleName,
                                    transcript = log.transcript,
                                    reply = log.assistantReply,
                                    slots = allSlots,
                                    deviceCommand = deviceCommand,
                                    deviceTarget = deviceTarget
                                )
                                onShowFeedback(feedback)
                            }
                        )
                    }
                }

                if (classificationState is ClassificationUiState.Classifying) {
                    item(key = "pending_turn") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            UserChatBubble(
                                message = classificationState.transcript,
                                isVoice = false
                            )
                            JarvisThinkingBubble()
                        }
                    }
                }

                if (classificationState is ClassificationUiState.Error) {
                    item(key = "error_notice") {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = classificationState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }

            // Quick Capability Chips (Mobile Control, Coding, Design, Answers)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickActions.forEach { (label, icon, prompt) ->
                    AssistChip(
                        onClick = { onSubmitTextCommand(prompt) },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    )
                }
            }

            // Pill Chat Composer + Voice Mic Bar matching Screenshot 1 input bar
            Surface(
                color = CardPlum,
                shape = RoundedCornerShape(30.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .border(1.dp, VioletBorder, RoundedCornerShape(30.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = triggerVoiceCapture,
                        colors = if (voiceState.isListening) {
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        } else {
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = CardPlumBright,
                                contentColor = OrchidGlow
                            )
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("voice_orb_button")
                    ) {
                        Icon(
                            imageVector = if (voiceState.isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = if (voiceState.isListening) "Stop voice input" else "Speak command"
                        )
                    }

                    OutlinedTextField(
                        value = commandText,
                        onValueChange = { commandText = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.voice_hint),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(22.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (commandText.isNotBlank() &&
                                    classificationState !is ClassificationUiState.Classifying
                                ) {
                                    onSubmitTextCommand(commandText)
                                    commandText = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("command_input_field")
                    )

                    FilledIconButton(
                        onClick = {
                            if (commandText.isNotBlank()) {
                                onSubmitTextCommand(commandText)
                                commandText = ""
                            }
                        },
                        enabled = commandText.isNotBlank() &&
                            classificationState !is ClassificationUiState.Classifying,
                        modifier = Modifier
                            .size(46.dp)
                            .testTag("send_command_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusDotPill(
    label: String,
    active: Boolean
) {
    Surface(
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        shape = RoundedCornerShape(50.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.tertiary
                    )
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun LiveListeningStrip(
    rmsDb: Float,
    partialTranscript: String,
    wakePhrase: String?,
    onStop: () -> Unit
) {
    val animatedRms by animateFloatAsState(
        targetValue = 0.25f + rmsDb * 0.75f,
        animationSpec = spring(dampingRatio = 0.65f),
        label = "live_rms"
    )
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Canvas(modifier = Modifier.size(width = 48.dp, height = 28.dp)) {
                val barCount = 5
                val barWidth = 5.dp.toPx()
                val gap = (size.width - barCount * barWidth) / (barCount - 1)
                for (i in 0 until barCount) {
                    val factor = if (i % 2 == 0) animatedRms else (1.1f - animatedRms * 0.5f)
                    val barHeight = (size.height * factor).coerceIn(6.dp.toPx(), size.height)
                    val x = i * (barWidth + gap) + barWidth / 2f
                    val top = (size.height - barHeight) / 2f
                    drawLine(
                        brush = Brush.verticalGradient(listOf(primaryColor, tertiaryColor)),
                        start = Offset(x, top),
                        end = Offset(x, top + barHeight),
                        strokeWidth = barWidth,
                        cap = StrokeCap.Round
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (partialTranscript.isNotBlank()) {
                        "\"$partialTranscript\""
                    } else if (wakePhrase != null) {
                        "Listening… start with \"$wakePhrase\""
                    } else {
                        "Listening… speak naturally"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FilledTonalButton(onClick = onStop) {
                Text("Stop")
            }
        }
    }
}

@Composable
private fun JarvisWelcomeBubble(
    enabledModuleCount: Int,
    wakePhrase: String?,
    onSampleClick: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            shape = RoundedCornerShape(
                topStart = 6.dp,
                topEnd = 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 20.dp
            ),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SmartToy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(18.dp)
                        )
                    }
                    Text(
                        text = "OpenJarvis",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Text(
                    text = if (wakePhrase != null) {
                        "Hello! I'm ready for mobile control, coding, UI design, and Q&A. Say \"$wakePhrase\" with your command or type below."
                    } else {
                        "Hello! I'm ready for mobile control (flashlight, volume, settings, dialer, calendar), coding, UI design, and Q&A."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FilledTonalButton(
                    onClick = { onSampleClick("Write a Kotlin function to debounce a StateFlow") },
                    modifier = Modifier.testTag("try_sample_command_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Try: \"Write a Kotlin debounce function\"")
                }
            }
        }
    }
}

@Composable
private fun UserChatBubble(
    message: String,
    isVoice: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 6.dp,
                bottomStart = 20.dp,
                bottomEnd = 20.dp
            ),
            modifier = Modifier.widthIn(max = 500.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isVoice) Icons.Filled.Mic else Icons.Filled.Keyboard,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (isVoice) "Voice" else "Text",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JarvisReplyBubble(
    characterName: String,
    characterId: String,
    customAvatarPath: String?,
    emotion: AssistantEmotion,
    replyText: String,
    codeSnippet: String?,
    codeLanguage: String?,
    paletteHexes: List<String>,
    deviceCommand: String?,
    actionType: ModuleActionType,
    isSpeaking: Boolean,
    onSpeak: () -> Unit,
    onStopSpeaking: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onShareCode: (String) -> Unit,
    onTriggerAction: () -> Unit
) {
    val actionLabel = MobileControlExecutor.actionButtonLabel(actionType, deviceCommand)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = CardPlum
            ),
            shape = RoundedCornerShape(
                topStart = 6.dp,
                topEnd = 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 20.dp
            ),
            modifier = Modifier
                .widthIn(max = 560.dp)
                .border(
                    1.dp,
                    VioletBorder,
                    RoundedCornerShape(
                        topStart = 6.dp,
                        topEnd = 20.dp,
                        bottomStart = 20.dp,
                        bottomEnd = 20.dp
                    )
                )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        JarvisAvatarImage(
                            customAvatarPath = customAvatarPath,
                            characterId = characterId,
                            contentDescription = characterName,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .border(1.dp, Color(emotion.colorHex), CircleShape)
                        )
                        Text(
                            text = characterName,
                            style = MaterialTheme.typography.labelLarge,
                            color = OrchidGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = Color(emotion.colorHex).copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Text(
                                text = "${emotion.emoji} ${emotion.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(emotion.colorHex),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { if (isSpeaking) onStopSpeaking() else onSpeak() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("speak_reply_button")
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isSpeaking) "Stop speech" else "Read reply aloud",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = replyText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Live Design Palette Swatches
                if (paletteHexes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Generated Design Palette (tap to copy)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            paletteHexes.forEach { hex ->
                                val parsedColor = remember(hex) { parseHexColorOrNull(hex) }
                                if (parsedColor != null) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.clickable { onCopyText(hex, hex) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(parsedColor)
                                                    .border(
                                                        1.dp,
                                                        MaterialTheme.colorScheme.outline,
                                                        CircleShape
                                                    )
                                            )
                                            Text(
                                                text = hex.uppercase(),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Code Block Card
                if (!codeSnippet.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(14.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = (codeLanguage ?: "code").uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = { onCopyText(codeSnippet, "Code") },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = "Copy code",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onShareCode(codeSnippet) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Share,
                                            contentDescription = "Share code",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = codeSnippet,
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if (actionLabel != null) {
                    FilledTonalButton(
                        onClick = onTriggerAction,
                        modifier = Modifier.testTag("execute_module_action_button")
                    ) {
                        Icon(
                            imageVector = when {
                                !deviceCommand.isNullOrBlank() -> Icons.Filled.SettingsRemote
                                actionType == ModuleActionType.SET_ALARM_TIMER -> Icons.Filled.Alarm
                                actionType == ModuleActionType.CREATE_MEMO -> Icons.Filled.Share
                                else -> Icons.AutoMirrored.Filled.OpenInNew
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = actionLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun JarvisThinkingBubble() {
    val infiniteTransition = rememberInfiniteTransition(label = "thinking_pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "thinking_alpha"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(
                topStart = 6.dp,
                topEnd = 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.5.dp
                )
                Text(
                    text = "Jarvis is processing…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
                )
            }
        }
    }
}

private fun parseHexColorOrNull(hex: String): Color? {
    return try {
        val clean = hex.removePrefix("#")
        if (clean.length != 6) return null
        val rgb = clean.toLong(16)
        Color((0xFF000000L or rgb).toInt())
    } catch (_: Exception) {
        null
    }
}

private fun inferActionFromIntentKey(intentKey: String): ModuleActionType {
    return when {
        intentKey.contains("device", ignoreCase = true) ||
            intentKey.contains("control", ignoreCase = true) -> ModuleActionType.DEVICE_CONTROL
        intentKey.contains("timer", ignoreCase = true) ||
            intentKey.contains("alarm", ignoreCase = true) -> ModuleActionType.SET_ALARM_TIMER
        intentKey.contains("note", ignoreCase = true) ||
            intentKey.contains("memo", ignoreCase = true) -> ModuleActionType.CREATE_MEMO
        intentKey.contains("lookup", ignoreCase = true) ||
            intentKey.contains("search", ignoreCase = true) -> ModuleActionType.WEB_LOOKUP
        intentKey.contains("code", ignoreCase = true) -> ModuleActionType.CODE_STUDIO
        intentKey.contains("design", ignoreCase = true) -> ModuleActionType.DESIGN_STUDIO
        else -> ModuleActionType.VOICE_REPLY
    }
}
