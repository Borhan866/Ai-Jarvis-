package com.example.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.CommandLog
import com.example.data.model.IntentModule
import com.example.data.model.JarvisCharacters
import com.example.data.prefs.LocalApiKeys
import com.example.ui.AssistantPreferences
import com.example.ui.UiState
import com.example.ui.components.JarvisAvatarImage
import com.example.ui.components.JarvisAvatarStorage
import com.example.ui.theme.CardPlum
import com.example.ui.theme.CardPlumBright
import com.example.ui.theme.CoralTile
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnPillDark
import com.example.ui.theme.EmeraldPillDark
import com.example.ui.theme.OrchidButton
import com.example.ui.theme.OrchidGlow
import com.example.ui.theme.VioletBorder
import com.example.ui.theme.VioletBorderSubtle
import kotlinx.coroutines.launch

private enum class SettingsSheet {
    VOICE_LANGUAGE,
    LOOK_FEEL,
    ACCOUNT_ABOUT
}

@Composable
fun SettingsScreen(
    modulesState: UiState<List<IntentModule>>,
    logsState: UiState<List<CommandLog>>,
    preferences: AssistantPreferences,
    localApiKeys: LocalApiKeys,
    userEmail: String?,
    userName: String?,
    onOpenConnections: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPhoneControl: () -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onToggleAlwaysOn: (Boolean) -> Unit,
    onToggleWakePhrase: (Boolean) -> Unit,
    onWakePhraseChange: (String) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onElevenLabsVoiceChange: (String) -> Unit,
    onOrbStyleChange: (String) -> Unit,
    onThemeModeChange: (String) -> Unit,
    onAvatarPathChange: (String?) -> Unit,
    onCharacterChange: (String) -> Unit,
    onSignOut: () -> Unit,
    onShowFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSheet by remember { mutableStateOf<SettingsSheet?>(null) }

    val logsCount = (logsState as? UiState.Success)?.data?.size ?: 0

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface
                    )
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Top Phone Control & Setup Banner matching Screenshot 2's top highlight card
            item {
                Surface(
                    color = CardPlum,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            Brush.horizontalGradient(
                                listOf(
                                    CoralTile.copy(alpha = 0.55f),
                                    ElectricViolet.copy(alpha = 0.45f)
                                )
                            ),
                            RoundedCornerShape(22.dp)
                        )
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(onClick = onOpenPhoneControl)
                        .testTag("settings_banner_phone_control")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        CoralTile.copy(alpha = 0.14f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(CoralTile),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SettingsRemote,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Phone control & permissions",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Flashlight, volume, Wi-Fi, Bluetooth, mic and voice routing controls",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open phone control",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // AI SETTINGS SECTION
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionHeader(
                        icon = Icons.Filled.AutoAwesome,
                        title = "AI SETTINGS",
                        subtitle = "Configure your AI assistant"
                    )
                    SettingsGroupCard {
                        val customKeyCount = listOf(
                            localApiKeys.hasGeminiKey,
                            localApiKeys.hasGroqKeys,
                            localApiKeys.hasElevenLabsKey
                        ).count { it }
                        SettingsRowItem(
                            icon = Icons.Filled.Key,
                            title = "Connections",
                            subtitle = "Gemini, Groq and ElevenLabs keys",
                            badgeText = if (customKeyCount > 0) "$customKeyCount Ready" else "Ready",
                            onClick = onOpenConnections,
                            modifier = Modifier.testTag("settings_row_connections")
                        )
                        SettingsRowDivider()
                        val selectedElevenVoice = LocalApiKeys.ELEVENLABS_VOICES
                            .firstOrNull { it.first == localApiKeys.elevenLabsVoiceId }
                            ?.second ?: "Rachel"
                        SettingsRowItem(
                            icon = Icons.Filled.RecordVoiceOver,
                            title = "Voice & language",
                            subtitle = buildString {
                                if (localApiKeys.hasElevenLabsKey) {
                                    append(selectedElevenVoice)
                                } else {
                                    append(if (preferences.autoSpeakReplies) "Auto-speak" else "Muted")
                                }
                                append(" • ${preferences.speechRate}x • ")
                                append(if (preferences.requireWakePhrase) preferences.wakePhrase else "Direct")
                            },
                            onClick = { activeSheet = SettingsSheet.VOICE_LANGUAGE },
                            modifier = Modifier.testTag("settings_row_voice")
                        )
                        SettingsRowDivider()
                        SettingsRowItem(
                            icon = Icons.Filled.ChatBubble,
                            title = "Chats & memory",
                            subtitle = "$logsCount saved commands",
                            onClick = onOpenHistory,
                            modifier = Modifier.testTag("settings_row_history")
                        )
                    }
                }
            }

            // APP SETTINGS SECTION
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionHeader(
                        icon = Icons.Filled.Settings,
                        title = "APP SETTINGS",
                        subtitle = "Appearance and behavior"
                    )
                    SettingsGroupCard {
                        SettingsRowItem(
                            icon = Icons.Filled.Palette,
                            title = "Look & feel",
                            subtitle = "${preferences.themeMode} • ${JarvisCharacters.findById(preferences.characterId).name} • ${preferences.orbStyle}",
                            onClick = { activeSheet = SettingsSheet.LOOK_FEEL },
                            modifier = Modifier.testTag("settings_row_look_feel")
                        )
                        SettingsRowDivider()
                        SettingsRowItem(
                            icon = Icons.Filled.Security,
                            title = "Phone control",
                            subtitle = "Quick actions and hardware controls",
                            onClick = onOpenPhoneControl,
                            modifier = Modifier.testTag("settings_row_phone_control")
                        )
                    }
                }
            }

            // ABOUT SECTION
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionHeader(
                        icon = Icons.Filled.Info,
                        title = "ABOUT",
                        subtitle = "App information and account"
                    )
                    SettingsGroupCard {
                        SettingsRowItem(
                            icon = Icons.Filled.Shield,
                            title = "Account & privacy",
                            subtitle = "${userEmail ?: "Google Account"} • OpenJarvis 1.0",
                            onClick = { activeSheet = SettingsSheet.ACCOUNT_ABOUT },
                            modifier = Modifier.testTag("settings_row_about")
                        )
                    }
                }
            }
        }
    }

    when (activeSheet) {
        SettingsSheet.VOICE_LANGUAGE -> VoiceSettingsSheet(
            preferences = preferences,
            localApiKeys = localApiKeys,
            onDismiss = { activeSheet = null },
            onToggleAutoSpeak = onToggleAutoSpeak,
            onToggleAlwaysOn = onToggleAlwaysOn,
            onToggleWakePhrase = onToggleWakePhrase,
            onWakePhraseChange = onWakePhraseChange,
            onSpeechRateChange = onSpeechRateChange,
            onElevenLabsVoiceChange = onElevenLabsVoiceChange,
            onShowFeedback = onShowFeedback
        )
        SettingsSheet.LOOK_FEEL -> LookAndFeelSheet(
            preferences = preferences,
            onDismiss = { activeSheet = null },
            onOrbStyleChange = onOrbStyleChange,
            onThemeModeChange = onThemeModeChange,
            onAvatarPathChange = onAvatarPathChange,
            onCharacterChange = onCharacterChange,
            onShowFeedback = onShowFeedback
        )
        SettingsSheet.ACCOUNT_ABOUT -> AccountPrivacySheet(
            userName = userName,
            userEmail = userEmail,
            onDismiss = { activeSheet = null },
            onSignOut = {
                activeSheet = null
                onSignOut()
            }
        )
        null -> Unit
    }
}

@Composable
private fun SettingsSectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = OrchidGlow,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsGroupCard(
    content: @Composable () -> Unit
) {
    Surface(
        color = CardPlum,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, VioletBorder, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        color = VioletBorderSubtle,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun SettingsRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(
                    Brush.linearGradient(
                        listOf(ElectricViolet, OrchidButton)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (badgeText != null) {
            Surface(
                color = EmeraldPillDark,
                shape = RoundedCornerShape(50.dp)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldOnPillDark,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun VoiceSettingsSheet(
    preferences: AssistantPreferences,
    localApiKeys: LocalApiKeys,
    onDismiss: () -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onToggleAlwaysOn: (Boolean) -> Unit,
    onToggleWakePhrase: (Boolean) -> Unit,
    onWakePhraseChange: (String) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onElevenLabsVoiceChange: (String) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val speedOptions = listOf(0.75f to "0.75x", 1.0f to "1.0x", 1.25f to "1.25x", 1.5f to "1.5x")

    val alwaysOnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioOk = results[Manifest.permission.RECORD_AUDIO]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        if (audioOk) {
            onToggleAlwaysOn(true)
        } else {
            onToggleAlwaysOn(false)
            onShowFeedback("Microphone permission is required for Always-On Wake mode.")
        }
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Voice & Language",
                style = MaterialTheme.typography.headlineSmall
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Speak Replies (TTS)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Read Jarvis replies aloud automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = preferences.autoSpeakReplies,
                    onCheckedChange = onToggleAutoSpeak,
                    modifier = Modifier.testTag("settings_autospeak_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Always-On Background Wake", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Keep listening in the background for \"${preferences.wakePhrase}\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = preferences.alwaysOnEnabled,
                    onCheckedChange = { enabled ->
                        if (!enabled) {
                            onToggleAlwaysOn(false)
                        } else {
                            val needed = buildList {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                    add(Manifest.permission.RECORD_AUDIO)
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            if (needed.isEmpty()) {
                                onToggleAlwaysOn(true)
                            } else {
                                alwaysOnPermissionLauncher.launch(needed.toTypedArray())
                            }
                        }
                    },
                    modifier = Modifier.testTag("settings_always_on_switch")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Voice Playback Speed", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    speedOptions.forEach { (rate, label) ->
                        FilterChip(
                            selected = kotlin.math.abs(preferences.speechRate - rate) < 0.05f,
                            onClick = { onSpeechRateChange(rate) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (localApiKeys.hasElevenLabsKey) {
                        "ElevenLabs Voice (Active)"
                    } else {
                        "ElevenLabs Voice (Add key in Connections)"
                    },
                    style = MaterialTheme.typography.titleSmall
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LocalApiKeys.ELEVENLABS_VOICES.forEach { (voiceId, voiceName) ->
                        FilterChip(
                            selected = localApiKeys.elevenLabsVoiceId == voiceId,
                            onClick = { onElevenLabsVoiceChange(voiceId) },
                            label = { Text(voiceName) }
                        )
                    }
                }
            }

            HorizontalDivider(color = VioletBorderSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Wake-Phrase Gate", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Require spoken commands to start with your wake word.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = preferences.requireWakePhrase,
                    onCheckedChange = onToggleWakePhrase,
                    modifier = Modifier.testTag("settings_wakephrase_switch")
                )
            }

            if (preferences.requireWakePhrase || preferences.alwaysOnEnabled) {
                OutlinedTextField(
                    value = preferences.wakePhrase,
                    onValueChange = onWakePhraseChange,
                    label = { Text("Wake Word / Assistant Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LookAndFeelSheet(
    preferences: AssistantPreferences,
    onDismiss: () -> Unit,
    onOrbStyleChange: (String) -> Unit,
    onThemeModeChange: (String) -> Unit,
    onAvatarPathChange: (String?) -> Unit,
    onCharacterChange: (String) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val savedPath = JarvisAvatarStorage.saveAvatarFromUri(context, uri)
                if (savedPath != null) {
                    onAvatarPathChange(savedPath)
                    onShowFeedback("Assistant avatar updated")
                } else {
                    onShowFeedback("Could not load selected photo")
                }
            }
        }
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Look & Feel", style = MaterialTheme.typography.headlineSmall)

            // Assistant Avatar Customization via Zero-Permission Photo Picker
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                JarvisAvatarImage(
                    customAvatarPath = preferences.customAvatarPath,
                    characterId = preferences.characterId,
                    contentDescription = "Current assistant avatar",
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, OrchidGlow, CircleShape)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Assistant Avatar", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Pick a Girls/Boys character below or upload a custom photo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Choose Photo")
                        }
                        if (!preferences.customAvatarPath.isNullOrBlank()) {
                            TextButton(
                                onClick = {
                                    JarvisAvatarStorage.clearAvatar(context, preferences.customAvatarPath)
                                    onAvatarPathChange(null)
                                    onShowFeedback("Restored character avatar")
                                }
                            ) {
                                Text("Reset")
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Characters (Girls & Boys)", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    JarvisCharacters.all.forEach { character ->
                        val selected = preferences.customAvatarPath.isNullOrBlank() &&
                            preferences.characterId == character.id
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onCharacterChange(character.id)
                                onShowFeedback("Switched to ${character.name} (${character.genderLabel})")
                            },
                            label = { Text("${character.name} (${character.genderLabel})") }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Mic Ring Glow Style", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Neural Orb", "Aurora Ring", "Minimal Pulse").forEach { style ->
                        FilterChip(
                            selected = preferences.orbStyle == style,
                            onClick = { onOrbStyleChange(style) },
                            label = { Text(style) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Appearance Mode", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Dark", "System", "Light").forEach { mode ->
                        FilterChip(
                            selected = preferences.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(mode) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountPrivacySheet(
    userName: String?,
    userEmail: String?,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Account & Privacy", style = MaterialTheme.typography.headlineSmall)
            Surface(
                color = CardPlumBright,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = userName?.takeIf { it.isNotBlank() } ?: "OpenJarvis Operator",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = userEmail ?: "Google Account Connected",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Modules and command logs are private to your signed-in account in Cloud Firestore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }

            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out")
            }

            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Close")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
