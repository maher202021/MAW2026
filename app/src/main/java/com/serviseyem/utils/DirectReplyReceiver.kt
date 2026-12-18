package com.serviseyem.utils

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.serviseyem.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * BroadcastReceiver لمعالجة الرد المباشر (Direct Reply) من إشعارات المحادثة.
 */
class DirectReplyReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_DIRECT_REPLY) return

        val replyText = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(ChatNotificationHelper.KEY_TEXT_REPLY)
            ?.toString()
            ?.trim()
            .orEmpty()
        val channelId = intent.getStringExtra(ChatNotificationHelper.EXTRA_CHANNEL_ID).orEmpty().trim()
        val senderHintName = intent.getStringExtra(ChatNotificationHelper.EXTRA_SENDER_NAME).orEmpty().ifBlank { "محادثة" }
        val notificationId = intent.getIntExtra(ChatNotificationHelper.EXTRA_NOTIFICATION_ID, channelId.hashCode())

        if (replyText.isBlank() || channelId.isBlank()) {
            dismissNotification(context, notificationId)
            return
        }

        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                if (FirebaseApp.getApps(context).isEmpty()) {
                    runCatching { FirebaseApp.initializeApp(context) }
                }
                val authUid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
                if (authUid.isNullOrBlank()) {
                    updateReplyNotification(context, notificationId, channelId, senderHintName, "يرجى فتح التطبيق لإرسال الرد")
                    return@launch
                }

                val sp = context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
                val decryptedUserId = decryptPref(sp.getString("user_id", "").orEmpty())
                    .takeIf { it.isNotBlank() && it != "guest" && !it.startsWith("gcm:") }
                    ?: authUid
                val decryptedName = decryptPref(sp.getString("user_name", "").orEmpty())
                    .takeIf { it.isNotBlank() && !it.startsWith("gcm:") }
                    ?: "أنا"

                val now = System.currentTimeMillis()
                val messageId = UUID.randomUUID().toString()
                val msgPayload = hashMapOf(
                    "id" to messageId,
                    "channelId" to channelId,
                    "senderId" to decryptedUserId,
                    "senderName" to decryptedName,
                    "message" to replyText,
                    "mediaType" to "TEXT",
                    "status" to "SENT",
                    "isRead" to false,
                    "timestamp" to now
                )

                val db = FirebaseFirestore.getInstance()
                val channelRef = db.collection("chat_channels").document(channelId)
                val batch = db.batch()
                batch.set(channelRef.collection("messages").document(messageId), msgPayload)
                batch.set(
                    channelRef,
                    mapOf(
                        "lastMessage" to replyText,
                        "lastMessageTime" to now,
                        "updatedAt" to now
                    ),
                    SetOptions.merge()
                )
                batch.commit().await()

                updateReplyNotification(context, notificationId, channelId, senderHintName, "تم إرسال ردك: $replyText")
            } catch (e: Exception) {
                android.util.Log.w("DirectReplyReceiver", "Failed to send direct reply: ${e.message}")
                updateReplyNotification(context, notificationId, channelId, senderHintName, "تعذر إرسال الرد، افتح المحادثة للمحاولة مجدداً")
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun decryptPref(raw: String): String {
        if (raw.isBlank()) return ""
        return try {
            val dec = SecurityCryptoUtils.decrypt(raw)
            if (dec.isNotBlank() && !dec.startsWith("gcm:")) dec else if (!raw.startsWith("gcm:")) raw else ""
        } catch (_: Exception) {
            if (!raw.startsWith("gcm:")) raw else ""
        }
    }

    private fun updateReplyNotification(
        context: Context,
        notificationId: Int,
        channelId: String,
        title: String,
        statusText: String
    ) {
        try {
            ChatNotificationHelper.createNotificationChannels(context)
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(ChatNotificationHelper.EXTRA_CHANNEL_ID, channelId)
                putExtra("openChatChannelId", channelId)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val updated = NotificationCompat.Builder(context, ChatNotificationHelper.CHANNEL_MESSAGES)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle(title)
                .setContentText(statusText)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(notificationId, updated)
        } catch (se: SecurityException) {
            android.util.Log.w("DirectReplyReceiver", "Notification permission missing: ${se.message}")
        } catch (e: Exception) {
            android.util.Log.w("DirectReplyReceiver", "Failed updating reply notification: ${e.message}")
        }
    }

    private fun dismissNotification(context: Context, notificationId: Int) {
        try {
            NotificationManagerCompat.from(context).cancel(notificationId)
        } catch (e: Exception) {
            android.util.Log.w("DirectReplyReceiver", "Failed dismissing notification: ${e.message}")
        }
    }

    companion object {
        const val ACTION_DIRECT_REPLY = "com.serviseyem.ACTION_DIRECT_REPLY"
    }
}
