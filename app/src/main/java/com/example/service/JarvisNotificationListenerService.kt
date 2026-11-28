package com.example.service

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.ai.GeminiIntentClassifier
import com.example.data.prefs.ApiKeyStore
import com.example.ui.AssistantPrefsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class JarvisNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val classifier by lazy { GeminiIntentClassifier() }
    private val recentAutoReplyKeys = LinkedHashMap<String, Long>(32, 0.75f, true)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        if (sbn.packageName == packageName) return
        if (sbn.isOngoing) return

        val extras = notification.extras ?: return
        val sender = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val messageText = (
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)
            )?.toString()?.trim().orEmpty()

        if (sender.isBlank() || messageText.isBlank()) return

        val replyAction = findReplyAction(notification) ?: return
        val remoteInputs = replyAction.first
        val replyIntent = replyAction.second

        val appLabel = try {
            val ai = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            sbn.packageName
        }

        val itemKey = "${sbn.key}_${messageText.hashCode()}"
        val item = IncomingMessageItem(
            key = itemKey,
            packageName = sbn.packageName,
            appLabel = appLabel,
            sender = sender,
            messageText = messageText,
            timestampMs = System.currentTimeMillis(),
            replyIntent = replyIntent,
            remoteInputs = remoteInputs
        )
        JarvisRuntimeCoordinator.addOrUpdateIncomingMessage(item)

        val prefs = AssistantPrefsStore(applicationContext).load()
        if (!prefs.autoReplyMessages) return

        val now = System.currentTimeMillis()
        synchronized(recentAutoReplyKeys) {
            val lastHandled = recentAutoReplyKeys[itemKey]
            if (lastHandled != null && now - lastHandled < 45_000L) return
            recentAutoReplyKeys[itemKey] = now
            if (recentAutoReplyKeys.size > 30) {
                val oldestKey = recentAutoReplyKeys.keys.firstOrNull()
                if (oldestKey != null) recentAutoReplyKeys.remove(oldestKey)
            }
        }

        serviceScope.launch {
            try {
                val keys = ApiKeyStore(applicationContext).load()
                val reply = classifier.generateMessageReply(
                    sender = sender,
                    incomingMessage = messageText,
                    appName = appLabel,
                    localApiKeys = keys
                )
                JarvisRuntimeCoordinator.sendNotificationReply(
                    context = applicationContext,
                    item = item,
                    replyText = reply
                )
            } catch (e: Exception) {
                Log.w(TAG, "Auto-reply failed for $sender", e)
            }
        }
    }

    private fun findReplyAction(
        notification: Notification
    ): Pair<Array<RemoteInput>, PendingIntent>? {
        val actions = notification.actions ?: return null
        for (action in actions) {
            val inputs = action.remoteInputs
            val intent = action.actionIntent
            if (inputs != null && inputs.isNotEmpty() && intent != null) {
                return inputs to intent
            }
        }
        return null
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "JarvisNotifListener"
    }
}
