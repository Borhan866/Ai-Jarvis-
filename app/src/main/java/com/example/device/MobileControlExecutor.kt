package com.example.device

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import com.example.data.model.ModuleActionType

object MobileControlExecutor {

    fun isImmediateHardwareCommand(deviceCommand: String?): Boolean {
        return deviceCommand in setOf(
            "torch_on",
            "torch_off",
            "volume_up",
            "volume_down",
            "volume_mute"
        )
    }

    fun executeImmediateHardware(context: Context, deviceCommand: String?): String? {
        return when (deviceCommand) {
            "torch_on" -> setTorch(context, true)
            "torch_off" -> setTorch(context, false)
            "volume_up" -> adjustMediaVolume(context, AudioManager.ADJUST_RAISE, "Media volume raised.")
            "volume_down" -> adjustMediaVolume(context, AudioManager.ADJUST_LOWER, "Media volume lowered.")
            "volume_mute" -> adjustMediaVolume(context, AudioManager.ADJUST_MUTE, "Media volume muted.")
            else -> null
        }
    }

    fun actionButtonLabel(
        actionType: ModuleActionType,
        deviceCommand: String?
    ): String? {
        if (!deviceCommand.isNullOrBlank()) {
            return when (deviceCommand) {
                "torch_on" -> "Turn On Flashlight"
                "torch_off" -> "Turn Off Flashlight"
                "volume_up" -> "Volume Up"
                "volume_down" -> "Volume Down"
                "volume_mute" -> "Mute Volume"
                "wifi_settings" -> "Open Wi-Fi Settings"
                "bluetooth_settings" -> "Open Bluetooth Settings"
                "display_settings" -> "Open Display Settings"
                "sound_settings" -> "Open Sound Settings"
                "battery_settings" -> "Open Battery Settings"
                "location_settings" -> "Open Location Settings"
                "app_settings" -> "Open Android Settings"
                "dial" -> "Open Dialer"
                "sms" -> "Compose SMS"
                "calendar_event" -> "Add Calendar Event"
                "open_url" -> "Open Link"
                "launch_app" -> "Open App"
                "camera" -> "Open Camera"
                else -> null
            }
        }
        return when (actionType) {
            ModuleActionType.SET_ALARM_TIMER -> "Launch Clock Timer"
            ModuleActionType.CREATE_MEMO -> "Share Memo"
            ModuleActionType.WEB_LOOKUP -> "Search Web"
            ModuleActionType.DEVICE_CONTROL -> "Open Device Settings"
            else -> null
        }
    }

    fun runAction(
        context: Context,
        actionType: ModuleActionType,
        moduleName: String,
        transcript: String,
        reply: String,
        slots: Map<String, String>,
        deviceCommand: String?,
        deviceTarget: String?
    ): String {
        if (!deviceCommand.isNullOrBlank()) {
            val immediate = executeImmediateHardware(context, deviceCommand)
            if (immediate != null) return immediate

            return when (deviceCommand) {
                "wifi_settings" -> launchSettings(context, Settings.ACTION_WIFI_SETTINGS, "Opened Wi-Fi settings.")
                "bluetooth_settings" -> launchSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS, "Opened Bluetooth settings.")
                "display_settings" -> launchSettings(context, Settings.ACTION_DISPLAY_SETTINGS, "Opened Display settings.")
                "sound_settings" -> launchSettings(context, Settings.ACTION_SOUND_SETTINGS, "Opened Sound settings.")
                "battery_settings" -> launchSettings(context, Settings.ACTION_BATTERY_SAVER_SETTINGS, "Opened Battery settings.")
                "location_settings" -> launchSettings(context, Settings.ACTION_LOCATION_SOURCE_SETTINGS, "Opened Location settings.")
                "app_settings" -> launchSettings(context, Settings.ACTION_SETTINGS, "Opened Android settings.")
                "camera" -> {
                    val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    safeStartActivity(context, intent, "Opened Camera.")
                }
                "launch_app" -> {
                    val target = (deviceTarget ?: slots["target_value"] ?: transcript).trim()
                    launchKnownApp(context, target)
                }
                "dial" -> {
                    val number = deviceTarget ?: slots["target_value"] ?: ""
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    safeStartActivity(context, intent, "Opened dialer.")
                }
                "sms" -> {
                    val number = deviceTarget ?: slots["target_value"] ?: ""
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}")).apply {
                        putExtra("sms_body", reply)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    safeStartActivity(context, intent, "Opened SMS composer.")
                }
                "calendar_event" -> {
                    val title = deviceTarget ?: slots["target_value"] ?: transcript
                    val intent = Intent(Intent.ACTION_INSERT).apply {
                        data = CalendarContract.Events.CONTENT_URI
                        putExtra(CalendarContract.Events.TITLE, title)
                        putExtra(CalendarContract.Events.DESCRIPTION, reply)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    safeStartActivity(context, intent, "Opened Calendar event creator.")
                }
                "open_url" -> {
                    val rawUrl = (deviceTarget ?: slots["target_value"] ?: "").trim()
                    val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
                        rawUrl
                    } else {
                        "https://www.google.com/search?q=${Uri.encode(rawUrl.ifBlank { transcript })}"
                    }
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    safeStartActivity(context, intent, "Opened browser.")
                }
                else -> launchSettings(context, Settings.ACTION_SETTINGS, "Opened Android settings.")
            }
        }

        return when (actionType) {
            ModuleActionType.SET_ALARM_TIMER -> {
                val rawMinutes = slots["duration_minutes"]
                    ?: slots.values.firstOrNull { it.any(Char::isDigit) }
                    ?: "5"
                val minutes = Regex("\\d+").find(rawMinutes)?.value?.toIntOrNull()?.coerceIn(1, 240) ?: 5
                val label = slots["label"] ?: "OpenJarvis Focus"
                val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)
                    putExtra(AlarmClock.EXTRA_MESSAGE, label)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                safeStartActivity(context, intent, "Launched Clock timer ($minutes min).")
            }

            ModuleActionType.CREATE_MEMO -> {
                val memoText = buildString {
                    appendLine("[OpenJarvis Memo: $moduleName]")
                    slots.filterKeys { !it.startsWith("_") }.forEach { (k, v) -> appendLine("$k: $v") }
                    appendLine()
                    append(reply)
                }
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, memoText)
                }
                val chooser = Intent.createChooser(intent, "Share Memo").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                safeStartActivity(context, chooser, "Opened share sheet.")
            }

            ModuleActionType.WEB_LOOKUP -> {
                val query = slots["query"] ?: transcript
                val uri = Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                safeStartActivity(context, intent, "Opened web search.")
            }

            ModuleActionType.DEVICE_CONTROL -> {
                launchSettings(context, Settings.ACTION_SETTINGS, "Opened Android settings.")
            }

            else -> "Ready."
        }
    }

    private fun launchKnownApp(context: Context, rawTarget: String): String {
        val q = rawTarget.lowercase()
        val pkg = when {
            q.contains("whatsapp") -> "com.whatsapp"
            q.contains("youtube") -> "com.google.android.youtube"
            q.contains("chrome") || q.contains("browser") -> "com.android.chrome"
            q.contains("map") -> "com.google.android.apps.maps"
            q.contains("clock") || q.contains("alarm") -> "com.google.android.deskclock"
            q.contains("calc") -> "com.google.android.calculator"
            q.contains("play") || q.contains("store") -> "com.android.vending"
            q.contains("telegram") -> "org.telegram.messenger"
            q.contains("messenger") -> "com.facebook.orca"
            q.contains("camera") -> {
                val camIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return safeStartActivity(context, camIntent, "Opened Camera.")
            }
            else -> null
        }

        if (pkg != null) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return safeStartActivity(context, launchIntent, "Opened $rawTarget.")
            }
        }
        return "App \"$rawTarget\" is not installed on this device."
    }

    private fun setTorch(context: Context, enable: Boolean): String {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: return "Camera service unavailable on this device."
            val torchCameraId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return "No hardware flashlight found on this device."
            cameraManager.setTorchMode(torchCameraId, enable)
            if (enable) "Flashlight turned ON." else "Flashlight turned OFF."
        } catch (e: Exception) {
            e.localizedMessage ?: "Unable to toggle flashlight on this device."
        }
    }

    private fun adjustMediaVolume(context: Context, direction: Int, successMsg: String): String {
        return try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return "Audio service unavailable."
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                direction,
                AudioManager.FLAG_SHOW_UI
            )
            successMsg
        } catch (e: Exception) {
            e.localizedMessage ?: "Unable to adjust media volume."
        }
    }

    private fun launchSettings(context: Context, action: String, successMsg: String): String {
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return safeStartActivity(context, intent, successMsg)
    }

    private fun safeStartActivity(context: Context, intent: Intent, successMsg: String): String {
        return try {
            context.startActivity(intent)
            successMsg
        } catch (e: Exception) {
            e.localizedMessage ?: "No compatible app found for this action."
        }
    }
}
