package com.example.ui.home

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AssistantCharacter
import com.example.data.model.AssistantEmotion
import com.example.data.model.IntentModule
import com.example.data.model.JarvisCharacters
import com.example.ui.AssistantPreferences
import com.example.ui.ClassificationUiState
import com.example.ui.UiState
import com.example.ui.components.JarvisAvatarImage
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CardPlum
import com.example.ui.theme.CardPlumBright
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.OrchidGlow
import com.example.ui.theme.SkyPulse
import com.example.ui.theme.VioletBorder
import com.example.voice.VoicePipelineState
import kotlin.math.sin

private enum class QuickStudioMode {
    LAUNCHER,
    DESIGN,
    WRITE
}

@Composable
fun HomeScreen(
    modulesState: UiState<List<IntentModule>>,
    classificationState: ClassificationUiState,
    voiceState: VoicePipelineState,
    preferences: AssistantPreferences,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onClearVoiceError: () -> Unit,
    onSubmitPrompt: (String) -> Unit,
    onOpenChat: () -> Unit,
    onOpenModules: () -> Unit,
    onOpenPhoneControl: () -> Unit,
    onSelectCharacter: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var promptText by remember { mutableStateOf("") }
    var activeStudioSheet by remember { mutableStateOf<QuickStudioMode?>(null) }
    var showCharacterSheet by remember { mutableStateOf(false) }
    var micDeniedMessage by remember { mutableStateOf(false) }

    val activeCharacter = remember(preferences.characterId) {
        JarvisCharacters.findById(preferences.characterId)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micDeniedMessage = false
            onStartListening()
        } else {
            micDeniedMessage = true
        }
    }

    val triggerVoice: () -> Unit = {
        onClearVoiceError()
        if (voiceState.isListening) {
            onStopListening()
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                micDeniedMessage = false
                onStartListening()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val isThinking = classificationState is ClassificationUiState.Classifying
    val isActiveOrb = voiceState.isListening || isThinking || voiceState.isSpeaking

    val currentEmotion = remember(
        voiceState.isListening,
        voiceState.isSpeaking,
        voiceState.voiceError,
        micDeniedMessage,
        classificationState
    ) {
        when {
            voiceState.isListening -> AssistantEmotion.CURIOUS
            isThinking -> AssistantEmotion.THINKING
            micDeniedMessage || voiceState.voiceError != null ||
                classificationState is ClassificationUiState.Error -> AssistantEmotion.CARING
            classificationState is ClassificationUiState.Result -> classificationState.classification.emotion
            voiceState.isSpeaking -> AssistantEmotion.HAPPY
            else -> AssistantEmotion.CALM
        }
    }

    val emotionAccent by animateColorAsState(
        targetValue = Color(currentEmotion.colorHex),
        animationSpec = tween(durationMillis = 280),
        label = "emotion_accent"
    )

    val portraitScale by animateFloatAsState(
        targetValue = when {
            voiceState.isListening -> 1.035f
            voiceState.isSpeaking -> 1.025f
            isThinking -> 0.985f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.72f),
        label = "portrait_scale"
    )

    val statusText = when {
        voiceState.isListening && voiceState.partialTranscript.isNotBlank() ->
            "\"${voiceState.partialTranscript}\""
        voiceState.isListening -> "Listening..."
        isThinking -> "Thinking..."
        voiceState.isSpeaking -> "Speaking..."
        micDeniedMessage -> "Microphone permission needed"
        voiceState.voiceError != null -> voiceState.voiceError
        else -> "Tap mic to speak"
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
    ) {
        val compactHeight = maxHeight < 680.dp
        val heroHeight = if (compactHeight) 220.dp else 284.dp
        val micSize = if (compactHeight) 96.dp else 112.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Top row: subtle title + quick Character selector pill (Girls & Boys)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${activeCharacter.name.uppercase()} • AI",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 2.2.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Surface(
                    color = CardPlum,
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier
                        .border(1.dp, VioletBorder, RoundedCornerShape(50.dp))
                        .clip(RoundedCornerShape(50.dp))
                        .clickable { showCharacterSheet = true }
                        .testTag("home_character_picker_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Face,
                            contentDescription = "Choose character",
                            tint = OrchidGlow,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${activeCharacter.name} (${activeCharacter.genderLabel})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Hero Character Portrait / Neural Orb + Emotion Aura + Overlapping Mic Orb
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight + (micSize * 0.42f)),
                contentAlignment = Alignment.TopCenter
            ) {
                // Emotion-tinted ambient radial glow behind portrait
                Box(
                    modifier = Modifier
                        .size(heroHeight)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    emotionAccent.copy(alpha = if (isActiveOrb) 0.34f else 0.18f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Hero portrait blended into dark canvas; tap to switch Girl/Boy characters
                Box(
                    modifier = Modifier
                        .widthIn(max = 310.dp)
                        .fillMaxWidth(0.80f)
                        .height(heroHeight)
                        .graphicsLayer {
                            scaleX = portraitScale
                            scaleY = portraitScale
                        }
                        .clip(RoundedCornerShape(36.dp))
                        .clickable { showCharacterSheet = true }
                ) {
                    JarvisAvatarImage(
                        customAvatarPath = preferences.customAvatarPath,
                        characterId = preferences.characterId,
                        contentDescription = "${activeCharacter.name} AI Assistant",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Vertical vignette to melt edges seamlessly into background
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.22f),
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                                        MaterialTheme.colorScheme.background
                                    )
                                )
                            )
                    )

                    // Live Emotion Reaction Pill on top-right of portrait
                    AnimatedContent(
                        targetState = currentEmotion,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.9f, animationSpec = tween(180)))
                                .togetherWith(fadeOut(tween(140)))
                        },
                        label = "home_emotion_pill",
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) { emotion ->
                        Surface(
                            color = CardPlum.copy(alpha = 0.86f),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    Color(emotion.colorHex).copy(alpha = 0.65f),
                                    RoundedCornerShape(50.dp)
                                )
                                .testTag("home_emotion_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = emotion.emoji,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = emotion.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(emotion.colorHex),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // Glowing Gradient Ring Mic Button overlapping bottom of hero
                GlowingMicOrbButton(
                    isListening = voiceState.isListening,
                    isThinking = isThinking,
                    isSpeaking = voiceState.isSpeaking,
                    emotionColor = emotionAccent,
                    orbStyle = preferences.orbStyle,
                    onClick = triggerVoice,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(micSize)
                        .testTag("home_mic_orb_button")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live State Label ("Thinking...", "Listening...", etc.)
            Text(
                text = statusText,
                style = MaterialTheme.typography.titleMedium,
                color = if (voiceState.voiceError != null || micDeniedMessage) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onBackground
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Optimized Multi-Bar Waveform (animates only while active -> zero idle CPU usage)
            HomeAudioWaveform(
                isListening = voiceState.isListening,
                isThinkingOrSpeaking = isThinking || voiceState.isSpeaking,
                rmsDb = voiceState.rmsDb,
                accentColor = emotionAccent
            )

            Spacer(modifier = Modifier.height(if (compactHeight) 14.dp else 18.dp))

            // Floating Pill Prompt Input ("Ask me anything...")
            Surface(
                color = CardPlum,
                shape = RoundedCornerShape(30.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, VioletBorder, RoundedCornerShape(30.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = CardPlumBright,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(42.dp)
                            .clickable { activeStudioSheet = QuickStudioMode.LAUNCHER }
                            .testTag("home_presets_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "Open quick presets",
                                tint = OrchidGlow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (promptText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.voice_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(ElectricViolet),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (promptText.isNotBlank() && !isThinking) {
                                        onSubmitPrompt(promptText.trim())
                                        promptText = ""
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_prompt_input")
                        )
                    }

                    Surface(
                        color = if (promptText.isNotBlank() && !isThinking) {
                            ElectricViolet
                        } else {
                            ElectricViolet.copy(alpha = 0.75f)
                        },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .size(width = 48.dp, height = 40.dp)
                            .clickable {
                                if (promptText.isNotBlank() && !isThinking) {
                                    onSubmitPrompt(promptText.trim())
                                    promptText = ""
                                } else {
                                    onOpenChat()
                                }
                            }
                            .testTag("home_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send prompt",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3 Quick-Action Bento Cards (Chat, Design, Write)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomeQuickBentoCard(
                    title = "Chat",
                    subtitle = "Get instant answers",
                    icon = Icons.Outlined.ChatBubbleOutline,
                    iconTint = SkyPulse,
                    onClick = onOpenChat,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_card_chat")
                )
                HomeQuickBentoCard(
                    title = "Design",
                    subtitle = "UI & color palettes",
                    icon = Icons.Outlined.Palette,
                    iconTint = OrchidGlow,
                    onClick = { activeStudioSheet = QuickStudioMode.DESIGN },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_card_design")
                )
                HomeQuickBentoCard(
                    title = "Write",
                    subtitle = "Notes, code, content",
                    icon = Icons.Outlined.Description,
                    iconTint = ElectricViolet,
                    onClick = { activeStudioSheet = QuickStudioMode.WRITE },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_card_write")
                )
            }

            // Clearance above floating pill bottom bar
            Spacer(modifier = Modifier.height(104.dp))
        }
    }

    if (showCharacterSheet) {
        CharacterPickerSheet(
            selectedCharacterId = preferences.characterId,
            hasCustomAvatar = !preferences.customAvatarPath.isNullOrBlank(),
            onSelectCharacter = { charId ->
                onSelectCharacter(charId)
                showCharacterSheet = false
            },
            onDismiss = { showCharacterSheet = false }
        )
    }

    val sheetMode = activeStudioSheet
    if (sheetMode != null) {
        HomeQuickActionSheet(
            mode = sheetMode,
            onDismiss = { activeStudioSheet = null },
            onRunPrompt = { prompt ->
                activeStudioSheet = null
                onSubmitPrompt(prompt)
            },
            onOpenPhoneControl = {
                activeStudioSheet = null
                onOpenPhoneControl()
            }
        )
    }
}

@Composable
private fun GlowingMicOrbButton(
    isListening: Boolean,
    isThinking: Boolean,
    isSpeaking: Boolean,
    emotionColor: Color,
    orbStyle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isActive = isListening || isThinking || isSpeaking

    val angle = if (isActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "mic_orb_anim")
        val rot by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing)
            ),
            label = "ring_rotation"
        )
        rot
    } else {
        0f
    }

    val pulse = if (isActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse_anim")
        val p by infiniteTransition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ring_pulse"
        )
        p
    } else {
        1f
    }

    val ringColors = remember(orbStyle, emotionColor) {
        when (orbStyle) {
            "Aurora Ring" -> listOf(SkyPulse, Color(0xFF34D399), ElectricViolet, SkyPulse)
            "Minimal Pulse" -> listOf(ElectricViolet, emotionColor, ElectricViolet)
            else -> listOf(SkyPulse, ElectricViolet, NeonMagenta, AmberGold, SkyPulse)
        }
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        // GPU-composited rotating gradient ring (zero layout churn)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = angle }
                .clip(CircleShape)
                .background(Brush.sweepGradient(ringColors))
        )

        // Inner dark plum ring gap
        Box(
            modifier = Modifier
                .fillMaxSize(0.89f)
                .clip(CircleShape)
                .background(CardPlum)
                .border(
                    width = 1.dp,
                    color = if (isActive) emotionColor.copy(alpha = 0.7f) else VioletBorder,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize(0.88f)
                    .graphicsLayer {
                        scaleX = pulse
                        scaleY = pulse
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                CardPlumBright,
                                CardPlum
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = if (isListening) "Stop listening" else "Speak to assistant",
                    tint = if (isListening) NeonMagenta else emotionColor,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeAudioWaveform(
    isListening: Boolean,
    isThinkingOrSpeaking: Boolean,
    rmsDb: Float,
    accentColor: Color
) {
    val active = isListening || isThinkingOrSpeaking
    val phase = if (active) {
        val infiniteTransition = rememberInfiniteTransition(label = "home_waveform")
        val p by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing)
            ),
            label = "wave_phase"
        )
        p
    } else {
        0f
    }

    val animatedRms by animateFloatAsState(
        targetValue = if (isListening) 0.28f + rmsDb * 0.72f else if (isThinkingOrSpeaking) 0.65f else 0.16f,
        animationSpec = spring(dampingRatio = 0.65f),
        label = "wave_rms"
    )

    Canvas(
        modifier = Modifier
            .size(width = 180.dp, height = 22.dp)
    ) {
        val barCount = 21
        val barWidth = 3.dp.toPx()
        val gap = (size.width - barCount * barWidth) / (barCount - 1)
        val center = (barCount - 1) / 2f

        for (i in 0 until barCount) {
            val distFromCenter = kotlin.math.abs(i - center) / center
            val envelope = 1f - distFromCenter * 0.65f
            val dynamicOsc = if (active) {
                0.45f + 0.55f * ((sin(phase + i * 0.55f) + 1f) / 2f)
            } else {
                0.35f + 0.25f * ((sin(i * 0.9f) + 1f) / 2f)
            }
            val factor = (animatedRms * envelope * dynamicOsc).coerceIn(0.14f, 1f)
            val barHeight = (size.height * factor).coerceAtLeast(3.dp.toPx())
            val x = i * (barWidth + gap) + barWidth / 2f
            val top = (size.height - barHeight) / 2f

            drawLine(
                brush = Brush.verticalGradient(listOf(accentColor, ElectricViolet)),
                start = Offset(x, top),
                end = Offset(x, top + barHeight),
                strokeWidth = barWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CharacterPickerSheet(
    selectedCharacterId: String,
    hasCustomAvatar: Boolean,
    onSelectCharacter: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardPlum
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Choose AI Character",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Pick a Girls or Boys assistant character — emotions react live as you speak.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            JarvisCharacters.all.forEach { charItem ->
                val isSelected = !hasCustomAvatar && charItem.id == selectedCharacterId
                CharacterOptionRow(
                    character = charItem,
                    selected = isSelected,
                    onClick = { onSelectCharacter(charItem.id) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CharacterOptionRow(
    character: AssistantCharacter,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) ElectricViolet.copy(alpha = 0.22f) else CardPlumBright,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) ElectricViolet else VioletBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("character_option_${character.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = character.avatarRes),
                contentDescription = character.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .border(
                        width = 1.5.dp,
                        color = if (selected) AmberGold else VioletBorder,
                        shape = CircleShape
                    )
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = character.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = CardPlum,
                        shape = RoundedCornerShape(50.dp)
                    ) {
                        Text(
                            text = character.genderLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = OrchidGlow,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = character.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = AmberGold,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeQuickBentoCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardPlum),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .border(1.dp, VioletBorder, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = iconTint.copy(alpha = 0.16f),
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                lineHeight = 14.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun HomeQuickActionSheet(
    mode: QuickStudioMode,
    onDismiss: () -> Unit,
    onRunPrompt: (String) -> Unit,
    onOpenPhoneControl: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val title = when (mode) {
        QuickStudioMode.LAUNCHER -> "Quick Actions & Capabilities"
        QuickStudioMode.DESIGN -> "Design Studio Prompts"
        QuickStudioMode.WRITE -> "Code & Writing Studio"
    }

    val presets = when (mode) {
        QuickStudioMode.LAUNCHER -> listOf(
            Triple("Turn On Flashlight", Icons.Filled.FlashlightOn, "Turn on mobile flashlight"),
            Triple("Open Wi-Fi Settings", Icons.Filled.SettingsRemote, "Open Wi-Fi settings"),
            Triple("Kotlin Compose Card", Icons.Filled.Code, "Write a Jetpack Compose glowing profile card in Kotlin"),
            Triple("Dark UI Palette", Icons.Filled.Palette, "Design a midnight purple AI assistant dashboard with color palette")
        )
        QuickStudioMode.DESIGN -> listOf(
            Triple("Fintech Dark Dashboard", Icons.Filled.Palette, "Design a sleek dark fintech wallet UI with 5 hex colors"),
            Triple("Music Player Layout", Icons.Filled.Palette, "Design a glassmorphic music player screen with typography and palette"),
            Triple("E-Commerce Product UI", Icons.Filled.Palette, "Design a minimal luxury watch product detail page with color palette"),
            Triple("বাংলা অ্যাপ ডিজাইন", Icons.Filled.Palette, "একটি আধুনিক বাংলা নিউজ অ্যাপের UI ডিজাইন ও কালার প্যালেট তৈরি করো")
        )
        QuickStudioMode.WRITE -> listOf(
            Triple("Kotlin StateFlow Debounce", Icons.Filled.Code, "Write a clean Kotlin StateFlow debounce extension function"),
            Triple("Python FastAPI Route", Icons.Filled.Code, "Write a Python FastAPI endpoint with Pydantic validation"),
            Triple("TypeScript Fetch Helper", Icons.Filled.Code, "Write a typed TypeScript async fetch wrapper with retry"),
            Triple("Daily Standup Note", Icons.Outlined.Description, "Take a structured note for today's project tasks and priorities")
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardPlum
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            presets.forEach { (label, icon, prompt) ->
                Surface(
                    color = CardPlumBright,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, VioletBorder, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onRunPrompt(prompt) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = ElectricViolet.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = OrchidGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (mode == QuickStudioMode.LAUNCHER) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    AssistChip(
                        onClick = onOpenPhoneControl,
                        label = { Text("Open Phone Control") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.SettingsRemote,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
