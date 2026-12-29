package com.example.services

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.WaNotificationItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

private const val TAG = "LuzzNotifListener"
private val WHATSAPP_PACKAGES = setOf("com.whatsapp", "com.whatsapp.w4b")

class LuzzNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        refreshActiveNotifications()
    }

    override fun onListenerDisconnected() {
        _isConnected.value = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName !in WHATSAPP_PACKAGES) return
        val item = parseWhatsAppNotification(sbn) ?: return
        _whatsappNotifications.update { current ->
            (listOf(item) + current.filterNot { it.key == item.key }).take(40)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName !in WHATSAPP_PACKAGES) return
        _whatsappNotifications.update { current ->
            current.filterNot { it.key == sbn.key }
        }
    }

    private fun refreshActiveNotifications() {
        try {
            val active = activeNotifications ?: return
            val parsed = active
                .filter { it.packageName in WHATSAPP_PACKAGES }
                .mapNotNull { parseWhatsAppNotification(it) }
                .sortedByDescending { it.timestampMs }
            _whatsappNotifications.value = parsed
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read active notifications", e)
        }
    }

    private fun parseWhatsAppNotification(sbn: StatusBarNotification): WaNotificationItem? {
        val notification = sbn.notification ?: return null
        val extras = notification.extras ?: return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() || text.isBlank()) return null

        // Ignore summary group placeholders like "2 messages from 2 chats"
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null

        var replyIntent: PendingIntent? = null
        var remoteInputs: List<RemoteInput> = emptyList()
        notification.actions?.forEach { action ->
            val inputs = action.remoteInputs
            if (!inputs.isNullOrEmpty() && action.actionIntent != null && replyIntent == null) {
                replyIntent = action.actionIntent
                remoteInputs = inputs.toList()
            }
        }

        return WaNotificationItem(
            key = sbn.key,
            packageName = sbn.packageName,
            sender = title,
            message = text,
            timestampMs = sbn.postTime,
            replyIntent = replyIntent,
            remoteInputs = remoteInputs,
            contentIntent = notification.contentIntent,
            canInlineReply = replyIntent != null && remoteInputs.isNotEmpty()
        )
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _whatsappNotifications = MutableStateFlow<List<WaNotificationItem>>(emptyList())
        val whatsappNotifications: StateFlow<List<WaNotificationItem>> = _whatsappNotifications.asStateFlow()

        fun sendInlineReply(
            context: Context,
            item: WaNotificationItem,
            replyText: String
        ): Result<Unit> {
            val pendingIntent = item.replyIntent
                ?: return Result.failure(IllegalStateException("Notifikasi ini tidak menyediakan aksi balas langsung."))
            if (item.remoteInputs.isEmpty()) {
                return Result.failure(IllegalStateException("Input balasan langsung tidak tersedia."))
            }
            return try {
                val intent = Intent()
                val bundle = Bundle()
                item.remoteInputs.forEach { remoteInput ->
                    bundle.putCharSequence(remoteInput.resultKey, replyText)
                }
                RemoteInput.addResultsToIntent(item.remoteInputs.toTypedArray(), intent, bundle)
                pendingIntent.send(context, 0, intent)
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send WhatsApp inline reply", e)
                Result.failure(e)
            }
        }

        fun removeNotificationLocal(key: String) {
            _whatsappNotifications.update { list -> list.filterNot { it.key == key } }
        }
    }
}
