package com.example.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ModuleActionType
import com.example.device.MobileControlExecutor
import com.example.service.IncomingMessageItem
import com.example.service.JarvisRuntimeCoordinator
import com.example.ui.AssistantPreferences
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CardPlum
import com.example.ui.theme.CardPlumBright
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnPillDark
import com.example.ui.theme.EmeraldPillDark
import com.example.ui.theme.OrchidButton
import com.example.ui.theme.OrchidGlow
import com.example.ui.theme.VioletBorder
import com.example.ui.theme.VioletBorderSubtle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhoneControlScreen(
    preferences: AssistantPreferences,
    onToggleAlwaysOn: (Boolean) -> Unit,
    onToggleAutoReply: (Boolean) -> Unit,
    onSendManualSmartReply: (IncomingMessageItem) -> Unit,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val isAlwaysOnRunning by JarvisRuntimeCoordinator.isAlwaysOnRunning.collectAsStateWithLifecycle()
    val alwaysOnStatus by JarvisRuntimeCoordinator.alwaysOnStatus.collectAsStateWithLifecycle()
    val incomingMessages by JarvisRuntimeCoordinator.incomingMessages.collectAsStateWithLifecycle()

    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var notificationListenerEnabled by remember {
        mutableStateOf(JarvisRuntimeCoordinator.isNotificationListenerEnabled(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                micGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                notificationListenerEnabled =
                    JarvisRuntimeCoordinator.isNotificationListenerEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        micGranted = granted
        onShowFeedback(if (granted) "Microphone permission granted." else "Microphone permission denied.")
    }

    val alwaysOnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioOk = results[Manifest.permission.RECORD_AUDIO]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        micGranted = audioOk
        if (audioOk) {
            onToggleAlwaysOn(true)
        } else {
            onToggleAlwaysOn(false)
            onShowFeedback("Microphone permission is required for background wake mode.")
        }
    }

    val requestAlwaysOnEnable: () -> Unit = {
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

    val hardwareControls = listOf(
        Triple("Torch On", Icons.Filled.FlashlightOn, "torch_on"),
        Triple("Torch Off", Icons.Filled.FlashlightOff, "torch_off"),
        Triple("Volume +", Icons.AutoMirrored.Filled.VolumeUp, "volume_up"),
        Triple("Volume -", Icons.Filled.VolumeDown, "volume_down"),
        Triple("Mute", Icons.AutoMirrored.Filled.VolumeOff, "volume_mute")
    )

    val settingsLaunchers = listOf(
        Triple("Wi-Fi", Icons.Filled.Wifi, "wifi_settings"),
        Triple("Bluetooth", Icons.Filled.Bluetooth, "bluetooth_settings"),
        Triple("Display", Icons.Filled.BrightnessHigh, "display_settings"),
        Triple("Battery", Icons.Filled.BatteryChargingFull, "battery_settings"),
        Triple("Sound", Icons.AutoMirrored.Filled.VolumeUp, "sound_settings"),
        Triple("Location", Icons.Filled.LocationOn, "location_settings"),
        Triple("Camera", Icons.Filled.CameraAlt, "camera"),
        Triple("Android Settings", Icons.Filled.Settings, "app_settings")
    )

    val appLaunchers = listOf(
        Triple("WhatsApp", Icons.Filled.Chat, "WhatsApp"),
        Triple("YouTube", Icons.Filled.PlayCircle, "YouTube"),
        Triple("Chrome", Icons.Filled.Public, "Chrome")
    )

    val productivityLaunchers = listOf(
        Triple("Dialer", Icons.Filled.Call, "dial"),
        Triple("Compose SMS", Icons.Filled.Sms, "sms"),
        Triple("Calendar Event", Icons.Filled.CalendarMonth, "calendar_event")
    )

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
                            .testTag("phone_control_back_button")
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
                        text = "Phone Control",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Always-On Background Wake Mode Card
            item {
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = OrchidGlow
                                )
                                Column {
                                    Text(
                                        text = "Always-On Background Wake",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (isAlwaysOnRunning) alwaysOnStatus else "Say \"${preferences.wakePhrase}\" anytime",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = if (isAlwaysOnRunning) EmeraldPillDark else CardPlumBright,
                                    shape = RoundedCornerShape(50.dp)
                                ) {
                                    Text(
                                        text = if (isAlwaysOnRunning) "Active" else "Off",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isAlwaysOnRunning) EmeraldOnPillDark else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Switch(
                                    checked = preferences.alwaysOnEnabled,
                                    onCheckedChange = { enabled ->
                                        if (enabled) requestAlwaysOnEnable() else onToggleAlwaysOn(false)
                                    },
                                    modifier = Modifier.testTag("phone_control_always_on_switch")
                                )
                            }
                        }

                        Text(
                            text = "Keeps a low-priority foreground microphone service running so \"${preferences.wakePhrase}\" responds by voice and executes phone controls even when the app is minimized.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Smart Message Auto-Reply Card
            item {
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MarkChatUnread,
                                    contentDescription = null,
                                    tint = OrchidGlow
                                )
                                Text(
                                    text = "Smart Message Auto-Reply",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Surface(
                                color = if (notificationListenerEnabled) EmeraldPillDark else CardPlumBright,
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Text(
                                    text = if (notificationListenerEnabled) "Allowed" else "Setup Needed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (notificationListenerEnabled) EmeraldOnPillDark else AmberGold,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "Reads incoming chat notifications (WhatsApp, Messenger, Telegram, SMS) and sends natural AI replies directly via Android's notification reply action.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-Reply Incoming Messages", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (notificationListenerEnabled) {
                                        "Automatically reply when new chat messages arrive."
                                    } else {
                                        "Grant Notification Access below to activate."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = preferences.autoReplyMessages,
                                onCheckedChange = { enabled ->
                                    if (enabled && !notificationListenerEnabled) {
                                        onShowFeedback("Please enable Notification Access for OpenJarvis first.")
                                    }
                                    onToggleAutoReply(enabled)
                                },
                                modifier = Modifier.testTag("phone_control_autoreply_switch")
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                try {
                                    context.startActivity(intent)
                                } catch (_: Exception) {
                                    context.startActivity(
                                        Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("phone_control_notification_access_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (notificationListenerEnabled) "Notification Access Settings"
                                else "Grant Notification Access"
                            )
                        }

                        if (incomingMessages.isNotEmpty()) {
                            HorizontalDivider(color = VioletBorderSubtle)
                            Text(
                                text = "Recent Incoming Messages",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            incomingMessages.take(4).forEach { msg ->
                                Surface(
                                    color = CardPlumBright,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, VioletBorderSubtle, RoundedCornerShape(14.dp))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${msg.sender} • ${msg.appLabel}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = ElectricViolet,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(
                                                onClick = { onSendManualSmartReply(msg) },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Reply,
                                                    contentDescription = "AI Reply",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("AI Reply")
                                            }
                                        }
                                        Text(
                                            text = msg.messageText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!msg.autoRepliedText.isNullOrBlank()) {
                                            Text(
                                                text = "Replied: ${msg.autoRepliedText}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldOnPillDark
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Permissions Card
            item {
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = null,
                                    tint = OrchidGlow
                                )
                                Text(
                                    text = "Voice Microphone Access",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Surface(
                                color = if (micGranted) EmeraldPillDark else CardPlumBright,
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Text(
                                    text = if (micGranted) "Granted" else "Needed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (micGranted) EmeraldOnPillDark else AmberGold,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "Flashlight, media volume, system settings, camera, app launching, dialer, SMS, and calendar actions run via standard Android APIs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (!micGranted) {
                            Button(
                                onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OrchidButton,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Grant Microphone Permission")
                            }
                        }
                    }
                }
            }

            // Direct Hardware Controls
            item {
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
                        Text("Hardware Controls", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            hardwareControls.forEach { (label, icon, command) ->
                                ControlActionChip(
                                    label = label,
                                    icon = icon,
                                    onClick = {
                                        val feedback = MobileControlExecutor.executeImmediateHardware(
                                            context = context,
                                            deviceCommand = command
                                        ) ?: "Action executed."
                                        onShowFeedback(feedback)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // System Settings Launchers
            item {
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
                        Text("System Settings & Camera", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            settingsLaunchers.forEach { (label, icon, command) ->
                                ControlActionChip(
                                    label = label,
                                    icon = icon,
                                    onClick = {
                                        val msg = MobileControlExecutor.runAction(
                                            context = context,
                                            actionType = ModuleActionType.DEVICE_CONTROL,
                                            moduleName = "Phone Control",
                                            transcript = label,
                                            reply = "",
                                            slots = emptyMap(),
                                            deviceCommand = command,
                                            deviceTarget = null
                                        )
                                        onShowFeedback(msg)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Communication & App Launchers
            item {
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
                        Text("Apps & Quick Tools", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            appLaunchers.forEach { (label, icon, targetApp) ->
                                ControlActionChip(
                                    label = label,
                                    icon = icon,
                                    onClick = {
                                        val msg = MobileControlExecutor.runAction(
                                            context = context,
                                            actionType = ModuleActionType.DEVICE_CONTROL,
                                            moduleName = "Launch App",
                                            transcript = "Open $targetApp",
                                            reply = "",
                                            slots = emptyMap(),
                                            deviceCommand = "launch_app",
                                            deviceTarget = targetApp
                                        )
                                        onShowFeedback(msg)
                                    }
                                )
                            }
                            productivityLaunchers.forEach { (label, icon, command) ->
                                ControlActionChip(
                                    label = label,
                                    icon = icon,
                                    onClick = {
                                        val msg = MobileControlExecutor.runAction(
                                            context = context,
                                            actionType = ModuleActionType.DEVICE_CONTROL,
                                            moduleName = "Phone Control",
                                            transcript = label,
                                            reply = "",
                                            slots = emptyMap(),
                                            deviceCommand = command,
                                            deviceTarget = null
                                        )
                                        onShowFeedback(msg)
                                    }
                                )
                            }
                            ControlActionChip(
                                label = "5m Timer",
                                icon = Icons.Filled.Alarm,
                                onClick = {
                                    val msg = MobileControlExecutor.runAction(
                                        context = context,
                                        actionType = ModuleActionType.SET_ALARM_TIMER,
                                        moduleName = "Focus Timer",
                                        transcript = "5 minute timer",
                                        reply = "",
                                        slots = mapOf("duration_minutes" to "5", "label" to "OpenJarvis Focus"),
                                        deviceCommand = null,
                                        deviceTarget = null
                                    )
                                    onShowFeedback(msg)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        color = CardPlumBright,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .border(1.dp, VioletBorder, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ElectricViolet,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
