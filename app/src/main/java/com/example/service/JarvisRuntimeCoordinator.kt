package com.example.service

import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class IncomingMessageItem(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val sender: String,
    val messageText: String,
    val timestampMs: Long,
    val replyIntent: PendingIntent?,
    val remoteInputs: Array<RemoteInput>?,
    val autoRepliedText: String? = null
)

object JarvisRuntimeCoordinator {

    private val _isAlwaysOnRunning = MutableStateFlow(false)
    val isAlwaysOnRunning: StateFlow<Boolean> = _isAlwaysOnRunning.asStateFlow()

    private val _alwaysOnStatus = MutableStateFlow("Inactive")
    val alwaysOnStatus: StateFlow<String> = _alwaysOnStatus.asStateFlow()

    private val _isForegroundMicActive = MutableStateFlow(false)
    val isForegroundMicActive: StateFlow<Boolean> = _isForegroundMicActive.asStateFlow()

    private val _incomingMessages = MutableStateFlow<List<IncomingMessageItem>>(emptyList())
    val incomingMessages: StateFlow<List<IncomingMessageItem>> = _incomingMessages.asStateFlow()

    fun setAlwaysOnRunning(running: Boolean, status: String) {
        _isAlwaysOnRunning.value = running
        _alwaysOnStatus.value = status
    }

    fun updateAlwaysOnStatus(status: String) {
        _alwaysOnStatus.value = status
    }

    fun setForegroundMicActive(active: Boolean) {
        _isForegroundMicActive.value = active
    }

    fun addOrUpdateIncomingMessage(item: IncomingMessageItem) {
        val current = _incomingMessages.value.toMutableList()
        current.removeAll { it.key == item.key && it.messageText == item.messageText }
        current.add(0, item)
        _incomingMessages.value = current.take(15)
    }

    fun markMessageReplied(key: String, replyText: String) {
        _incomingMessages.value = _incomingMessages.value.map { item ->
            if (item.key == key) item.copy(autoRepliedText = replyText) else item
        }
    }

    fun sendNotificationReply(
        context: Context,
        item: IncomingMessageItem,
        replyText: String
    ): Boolean {
        val pendingIntent = item.replyIntent ?: return false
        val inputs = item.remoteInputs ?: return false
        if (inputs.isEmpty() || replyText.isBlank()) return false

        return try {
            val fillInIntent = Intent()
            val bundle = Bundle()
            inputs.forEach { remoteInput ->
                bundle.putCharSequence(remoteInput.resultKey, replyText.trim())
            }
            RemoteInput.addResultsToIntent(inputs, fillInIntent, bundle)
            pendingIntent.send(context, 0, fillInIntent)
            markMessageReplied(item.key, replyText.trim())
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val component = ComponentName(context, JarvisNotificationListenerService::class.java)
        return flat.contains(component.flattenToString()) ||
            flat.contains(component.flattenToShortString())
    }
}
