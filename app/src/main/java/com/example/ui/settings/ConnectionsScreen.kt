package com.example.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.prefs.LocalApiKeys
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CanvasVoid
import com.example.ui.theme.CardPlum
import com.example.ui.theme.EmeraldOnPillDark
import com.example.ui.theme.OrchidButton
import com.example.ui.theme.OrchidGlow
import com.example.ui.theme.VioletBorder

@Composable
fun ConnectionsScreen(
    localApiKeys: LocalApiKeys,
    onBack: () -> Unit,
    onSaveGeminiKey: (String) -> Unit,
    onSaveGroqKeys: (String) -> Unit,
    onSaveElevenLabsKey: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var geminiInput by remember(localApiKeys.geminiApiKey) {
        mutableStateOf(localApiKeys.geminiApiKey)
    }
    var groqInput by remember(localApiKeys.groqApiKeysRaw) {
        mutableStateOf(localApiKeys.groqApiKeysRaw)
    }
    var elevenLabsInput by remember(localApiKeys.elevenLabsApiKey) {
        mutableStateOf(localApiKeys.elevenLabsApiKey)
    }

    LaunchedEffect(localApiKeys) {
        geminiInput = localApiKeys.geminiApiKey
        groqInput = localApiKeys.groqApiKeysRaw
        elevenLabsInput = localApiKeys.elevenLabsApiKey
    }

    val openExternalUrl: (String) -> Unit = { url ->
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = CardPlum,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .size(46.dp)
                            .border(1.dp, VioletBorder, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onBack)
                            .testTag("connections_back_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Text(
                        text = "Connections",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            item {
                Text(
                    text = "OpenJarvis talks and chats through your own keys. They are stored only on this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 1. Voice - Gemini key
            item {
                ApiKeyProviderCard(
                    title = "Voice - Gemini key",
                    description = "Powers live voice conversations.",
                    placeholder = "Paste your Gemini API key",
                    value = geminiInput,
                    onValueChange = { geminiInput = it },
                    isSaved = localApiKeys.hasGeminiKey,
                    savedStatusText = "Key saved",
                    missingStatusText = "Add a key",
                    buttonText = "Save Gemini key",
                    linkLabel = "Get a free key at Google AI Studio",
                    onSaveClick = { onSaveGeminiKey(geminiInput) },
                    onClearClick = {
                        geminiInput = ""
                        onSaveGeminiKey("")
                    },
                    onLinkClick = { openExternalUrl("https://aistudio.google.com/apikey") },
                    inputTestTag = "gemini_key_input",
                    buttonTestTag = "save_gemini_key_button"
                )
            }

            // 2. Chat - Groq keys
            item {
                val groqCount = localApiKeys.groqKeysList().size
                ApiKeyProviderCard(
                    title = "Chat - Groq keys",
                    description = "Fast typed replies. Add several keys, separated by commas - they take turns if one is rate limited.",
                    placeholder = "gsk_..., gsk_...",
                    value = groqInput,
                    onValueChange = { groqInput = it },
                    isSaved = localApiKeys.hasGroqKeys,
                    savedStatusText = if (groqCount == 1) "1 key saved" else "$groqCount keys saved",
                    missingStatusText = "Add a key",
                    buttonText = "Save Groq keys",
                    linkLabel = "Get a free key at Groq",
                    onSaveClick = { onSaveGroqKeys(groqInput) },
                    onClearClick = {
                        groqInput = ""
                        onSaveGroqKeys("")
                    },
                    onLinkClick = { openExternalUrl("https://console.groq.com/keys") },
                    inputTestTag = "groq_keys_input",
                    buttonTestTag = "save_groq_keys_button"
                )
            }

            // 3. Voice - ElevenLabs key (optional)
            item {
                ApiKeyProviderCard(
                    title = "Voice - ElevenLabs key (optional)",
                    description = "Lets OpenJarvis speak with an ElevenLabs voice instead of device TTS - pick the voice in Settings \u2192 Voice.",
                    placeholder = "Paste your ElevenLabs API key",
                    value = elevenLabsInput,
                    onValueChange = { elevenLabsInput = it },
                    isSaved = localApiKeys.hasElevenLabsKey,
                    savedStatusText = "Key saved",
                    missingStatusText = "Add a key",
                    buttonText = "Save ElevenLabs key",
                    linkLabel = "Get a free key at ElevenLabs",
                    onSaveClick = { onSaveElevenLabsKey(elevenLabsInput) },
                    onClearClick = {
                        elevenLabsInput = ""
                        onSaveElevenLabsKey("")
                    },
                    onLinkClick = { openExternalUrl("https://elevenlabs.io/app/settings/api-keys") },
                    inputTestTag = "elevenlabs_key_input",
                    buttonTestTag = "save_elevenlabs_key_button"
                )
            }
        }
    }
}

@Composable
private fun ApiKeyProviderCard(
    title: String,
    description: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    isSaved: Boolean,
    savedStatusText: String,
    missingStatusText: String,
    buttonText: String,
    linkLabel: String,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
    onLinkClick: () -> Unit,
    inputTestTag: String,
    buttonTestTag: String
) {
    var revealText by remember { mutableStateOf(false) }

    Surface(
        color = CardPlum,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, VioletBorder, RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (isSaved) EmeraldOnPillDark else AmberGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isSaved) savedStatusText else missingStatusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSaved) EmeraldOnPillDark else AmberGold,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = {
                    Text(
                        text = placeholder,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                },
                singleLine = true,
                visualTransformation = if (revealText) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (value.isNotEmpty()) {
                            IconButton(onClick = onClearClick) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear key",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { revealText = !revealText }) {
                            Icon(
                                imageVector = if (revealText) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (revealText) "Hide key" else "Show key",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CanvasVoid.copy(alpha = 0.72f),
                    unfocusedContainerColor = CanvasVoid.copy(alpha = 0.72f),
                    focusedBorderColor = OrchidGlow,
                    unfocusedBorderColor = VioletBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(inputTestTag)
            )

            Button(
                onClick = onSaveClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = OrchidButton,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag(buttonTestTag)
            ) {
                Text(
                    text = buttonText,
                    style = MaterialTheme.typography.titleSmall
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onLinkClick)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = linkLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = OrchidGlow
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    tint = OrchidGlow,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
