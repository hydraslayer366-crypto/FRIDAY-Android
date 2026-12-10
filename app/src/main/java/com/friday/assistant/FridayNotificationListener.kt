package com.friday.assistant

import android.app.Notification
import android.app.RemoteInput
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class FridayNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (pkg != "com.whatsapp" && pkg != "com.instagram.android") return
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (text.isNotBlank()) {
            getSharedPreferences("friday", MODE_PRIVATE).edit()
                .putString("latest_message", "$title: $text")
                .apply()
        }
        val action = sbn.notification.actions?.firstOrNull { it.remoteInputs?.isNotEmpty() == true }
        if (action != null) {
            latestPendingIntent = action.actionIntent
            latestRemoteInputs = action.remoteInputs
        }
    }

    companion object {
        @Volatile private var latestPendingIntent: android.app.PendingIntent? = null
        @Volatile private var latestRemoteInputs: Array<RemoteInput>? = null

        fun sendReply(message: String): Boolean {
            val pending = latestPendingIntent ?: return false
            val inputs = latestRemoteInputs ?: return false
            return try {
                val fillIn = Intent()
                val results = android.os.Bundle()
                inputs.forEach { results.putCharSequence(it.resultKey, message) }
                RemoteInput.addResultsToIntent(inputs, fillIn, results)
                pending.send(null, 0, fillIn)
                true
            } catch (_: Exception) { false }
        }
    }
}
