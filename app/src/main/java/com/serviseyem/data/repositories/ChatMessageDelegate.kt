package com.serviseyem.data.repositories

import android.content.Context
import android.util.Log
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.serviseyem.data.models.ChatAttachment
import com.serviseyem.data.models.ChatChannel
import com.serviseyem.data.models.ChatMessage
import com.serviseyem.data.models.MediaType
import com.serviseyem.data.models.MessageStatus
import com.serviseyem.data.models.SyncStatus
import com.serviseyem.utils.AppError
import com.serviseyem.utils.AppResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * 💬 ChatMessageDelegate
 * مسؤول عن عمليات الرسائل (جلب، إرسال، تعليم كمقروء، تعديل، حذف، تفاعل، تثبيت، وإعادة المحاولة دون اتصال).
 */
internal class ChatMessageDelegate(
    private val context: Context?,
    private val firestore: FirebaseFirestore,
    private val channelsCollection: CollectionReference
) {
    private val queueLock = Any()

    companion object {
        private const val PREFS_PENDING_QUEUE = "yemen_chat_pending_queue"
        private const val KEY_PENDING_MESSAGES = "pending_messages_json"
        private const val PREFS_SYNC_STATE = "yemen_chat_sync_state"
        private const val MAX_PENDING_MESSAGES = 50
    }

    fun getChannelMessages(channelId: String, currentUserId: String, limit: Int): Flow<List<ChatMessage>> = callbackFlow {
        if (channelId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val messagesRef = channelsCollection.document(channelId).collection("messages")
        val query = messagesRef.orderBy("timestamp", Query.Direction.ASCENDING).limitToLast(limit.coerceAtLeast(25).toLong())

        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e("ChatRepository", "Messages listener error: ${error.message}")
                return@addSnapshotListener
            }

            val remoteMessages = snapshot?.documents?.mapNotNull { doc ->
                doc.toObject(ChatMessage::class.java)?.copy(id = doc.id)
            } ?: emptyList()

            val maxTs = remoteMessages.maxOfOrNull { it.timestamp } ?: 0L
            if (maxTs > 0L) {
                saveLastSyncedTimestamp(channelId, maxTs)
            }

            val visible = remoteMessages.filter { !it.isHiddenFor(currentUserId) }
            trySend(visible)
        }

        awaitClose { listener.remove() }
    }.flowOn(Dispatchers.IO)

    suspend fun sendMessage(
        channelId: String,
        senderId: String,
        senderName: String,
        messageText: String,
        mediaType: MediaType,
        mediaUrl: String,
        replyToId: String?,
        replyToText: String?,
        attachment: ChatAttachment?,
        audioWaveform: List<Int>,
        enqueueOnFailure: Boolean = true
    ): AppResult<ChatMessage> = withContext(Dispatchers.IO) {
        if (channelId.isBlank() || senderId.isBlank()) {
            return@withContext AppResult.Error(AppError.ValidationError("message", "بيانات الرسالة غير مكتملة"))
        }

        val messageId = channelsCollection.document(channelId).collection("messages").document().id
        val now = System.currentTimeMillis()

        val confirmedMsg = ChatMessage(
            id = messageId,
            channelId = channelId,
            senderId = senderId,
            senderName = senderName,
            message = messageText,
            mediaType = mediaType,
            mediaUrl = mediaUrl,
            attachment = attachment,
            replyToId = replyToId,
            replyToText = replyToText,
            status = MessageStatus.SENT,
            timestamp = now,
            syncStatus = SyncStatus.SYNCED,
            audioWaveform = audioWaveform
        )

        try {
            val channelRef = channelsCollection.document(channelId)
            val channelSnapshot = channelRef.get().await()
            val channel = channelSnapshot.toObject(ChatChannel::class.java)

            if (channel != null && channel.isUserBlocked(senderId)) {
                return@withContext AppResult.Error(AppError.UnauthorizedError("لا يمكنك إرسال الرسالة لأنك محظور في هذه المحادثة."))
            }

            val displayLast = when (mediaType) {
                MediaType.IMAGE -> "📷 صورة"
                MediaType.VIDEO -> "🎥 فيديو"
                MediaType.AUDIO -> "🎤 تسجيل صوتي"
                MediaType.FILE -> "📎 ${attachment?.fileName.orEmpty().ifBlank { "ملف مرفق" }}"
                MediaType.LOCATION -> "📍 موقع جغرافي"
                MediaType.CALL -> "📞 مكالمة صوتية"
                MediaType.TEXT -> messageText
            }

            val updates = mutableMapOf<String, Any>(
                "lastMessage" to displayLast,
                "lastMessageTime" to now,
                "lastMessageSenderId" to senderId,
                "updatedAt" to System.currentTimeMillis()
            )

            channel?.participants?.forEach { pId ->
                if (pId != senderId) {
                    updates["unreadCount.$pId"] = FieldValue.increment(1)
                }
            }

            val batch = firestore.batch()
            batch.set(channelRef.collection("messages").document(messageId), confirmedMsg)
            batch.update(channelRef, updates)
            batch.commit().await()

            saveLastSyncedTimestamp(channelId, now)
            AppResult.Success(confirmedMsg)
        } catch (e: Exception) {
            if (enqueueOnFailure && attachment == null) {
                enqueuePendingMessage(
                    channelId = channelId,
                    senderId = senderId,
                    senderName = senderName,
                    messageText = messageText,
                    mediaType = mediaType,
                    mediaUrl = mediaUrl,
                    replyToId = replyToId,
                    replyToText = replyToText,
                    audioWaveform = audioWaveform,
                    timestamp = now
                )
            }
            AppResult.Error(AppError.NetworkError(e))
        }
    }

    suspend fun retryPendingMessages(currentUserId: String): AppResult<Int> = withContext(Dispatchers.IO) {
        val pending = readPendingQueue()
        if (pending.isEmpty()) return@withContext AppResult.Success(0)

        var sentCount = 0
        val remaining = mutableListOf<JSONObject>()

        for (item in pending) {
            val senderId = item.optString("senderId", "")
            val shouldAttempt = currentUserId.isBlank() || senderId == currentUserId
            if (!shouldAttempt) {
                remaining.add(item)
                continue
            }

            val channelId = item.optString("channelId", "")
            val senderName = item.optString("senderName", "")
            val messageText = item.optString("messageText", "")
            val mediaTypeName = item.optString("mediaType", MediaType.TEXT.name)
            val mediaType = runCatching { MediaType.valueOf(mediaTypeName) }.getOrDefault(MediaType.TEXT)
            val mediaUrl = item.optString("mediaUrl", "")
            val replyToId = item.optString("replyToId", "").ifBlank { null }
            val replyToText = item.optString("replyToText", "").ifBlank { null }
            val waveformArray = item.optJSONArray("audioWaveform")
            val waveform = buildList {
                if (waveformArray != null) {
                    for (i in 0 until waveformArray.length()) {
                        add(waveformArray.optInt(i, 0))
                    }
                }
            }

            val result = sendMessage(
                channelId = channelId,
                senderId = senderId,
                senderName = senderName,
                messageText = messageText,
                mediaType = mediaType,
                mediaUrl = mediaUrl,
                replyToId = replyToId,
                replyToText = replyToText,
                attachment = null,
                audioWaveform = waveform,
                enqueueOnFailure = false
            )

            when (result) {
                is AppResult.Success -> sentCount++
                is AppResult.Error -> {
                    // Drop permanently if blocked/validation error; keep on network error
                    if (result.error is AppError.NetworkError) {
                        remaining.add(item)
                    }
                }
            }
        }

        writePendingQueue(remaining)
        AppResult.Success(sentCount)
    }

    suspend fun syncChannelDelta(channelId: String): AppResult<Int> = withContext(Dispatchers.IO) {
        if (channelId.isBlank()) return@withContext AppResult.Success(0)
        return@withContext try {
            val lastSynced = getLastSyncedTimestamp(channelId)
            val messagesRef = channelsCollection.document(channelId).collection("messages")
            val snapshot = if (lastSynced > 0L) {
                messagesRef
                    .whereGreaterThan("timestamp", lastSynced)
                    .orderBy("timestamp", Query.Direction.ASCENDING)
                    .limit(100)
                    .get()
                    .await()
            } else {
                messagesRef
                    .orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(50)
                    .get()
                    .await()
            }

            val maxTs = snapshot.documents.mapNotNull { it.getLong("timestamp") }.maxOrNull() ?: lastSynced
            if (maxTs > lastSynced) {
                saveLastSyncedTimestamp(channelId, maxTs)
            }
            AppResult.Success(snapshot.size())
        } catch (e: Exception) {
            AppResult.Error(AppError.NetworkError(e))
        }
    }

    private fun enqueuePendingMessage(
        channelId: String,
        senderId: String,
        senderName: String,
        messageText: String,
        mediaType: MediaType,
        mediaUrl: String,
        replyToId: String?,
        replyToText: String?,
        audioWaveform: List<Int>,
        timestamp: Long
    ) {
        if (context == null) return
        synchronized(queueLock) {
            val list = readPendingQueue().toMutableList()
            val entry = JSONObject().apply {
                put("channelId", channelId)
                put("senderId", senderId)
                put("senderName", senderName)
                put("messageText", messageText)
                put("mediaType", mediaType.name)
                put("mediaUrl", mediaUrl)
                put("replyToId", replyToId ?: "")
                put("replyToText", replyToText ?: "")
                put("timestamp", timestamp)
                put("audioWaveform", JSONArray(audioWaveform))
            }
            list.add(entry)
            val capped = if (list.size > MAX_PENDING_MESSAGES) list.takeLast(MAX_PENDING_MESSAGES) else list
            writePendingQueue(capped)
        }
    }

    private fun readPendingQueue(): List<JSONObject> {
        val ctx = context ?: return emptyList()
        return synchronized(queueLock) {
            try {
                val raw = ctx.getSharedPreferences(PREFS_PENDING_QUEUE, Context.MODE_PRIVATE)
                    .getString(KEY_PENDING_MESSAGES, "[]") ?: "[]"
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(it) }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    private fun writePendingQueue(items: List<JSONObject>) {
        val ctx = context ?: return
        synchronized(queueLock) {
            try {
                val arr = JSONArray()
                items.forEach { arr.put(it) }
                ctx.getSharedPreferences(PREFS_PENDING_QUEUE, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_PENDING_MESSAGES, arr.toString())
                    .apply()
            } catch (e: Exception) {
                android.util.Log.w("ChatMessageDelegate", "Failed writing pending chat queue: ${e.message}")
            }
        }
    }

    private fun getLastSyncedTimestamp(channelId: String): Long {
        val ctx = context ?: return 0L
        return try {
            ctx.getSharedPreferences(PREFS_SYNC_STATE, Context.MODE_PRIVATE)
                .getLong("ts_$channelId", 0L)
        } catch (_: Exception) {
            0L
        }
    }

    private fun saveLastSyncedTimestamp(channelId: String, timestamp: Long) {
        val ctx = context ?: return
        try {
            val prefs = ctx.getSharedPreferences(PREFS_SYNC_STATE, Context.MODE_PRIVATE)
            val prev = prefs.getLong("ts_$channelId", 0L)
            if (timestamp > prev) {
                prefs.edit().putLong("ts_$channelId", timestamp).apply()
            }
        } catch (e: Exception) {
            android.util.Log.w("ChatMessageDelegate", "Failed saving sync timestamp: ${e.message}")
        }
    }

    suspend fun markChannelAsRead(channelId: String, currentUserId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (channelId.isBlank() || currentUserId.isBlank()) return@withContext AppResult.Success(Unit)
        try {
            val channelRef = channelsCollection.document(channelId)
            channelRef.update("unreadCount.$currentUserId", 0).await()

            val unreadSnapshot = channelRef.collection("messages")
                .whereEqualTo("isRead", false)
                .limit(30)
                .get().await()
            val unreadDocs = unreadSnapshot.documents.filter { doc ->
                val senderId = doc.getString("senderId") ?: ""
                senderId != currentUserId
            }

            if (unreadDocs.isNotEmpty()) {
                val batch = firestore.batch()
                for (doc in unreadDocs) {
                    batch.update(
                        doc.reference,
                        mapOf(
                            "status" to MessageStatus.READ.name,
                            "isRead" to true,
                            "readAt" to System.currentTimeMillis()
                        )
                    )
                }
                batch.commit().await()
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(AppError.NetworkError(e))
        }
    }

    suspend fun editMessage(
        channelId: String,
        messageId: String,
        newText: String,
        currentUserId: String
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (channelId.isBlank() || messageId.isBlank() || newText.isBlank()) return@withContext AppResult.Success(Unit)
        try {
            val resolvedUserId = currentUserId.trim().ifBlank {
                try {
                    com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""
                } catch (_: Exception) {
                    ""
                }
            }
            if (resolvedUserId.isBlank()) {
                return@withContext AppResult.Error(AppError.ValidationError("currentUserId", "غير مصرح بتعديل الرسالة بدون معرف المستخدم"))
            }
            val msgRef = channelsCollection.document(channelId).collection("messages").document(messageId)
            val snapshot = msgRef.get().await()
            val message = snapshot.toObject(ChatMessage::class.java)
            if (message == null || message.senderId != resolvedUserId) {
                return@withContext AppResult.Error(AppError.ValidationError("senderId", "غير مصرح لك بتعديل هذه الرسالة (ليست من إرسالك)"))
            }
            val encryptedText = com.serviseyem.utils.ChatCryptoManager.encrypt(newText.trim(), roomKey = channelId)
            msgRef.update(
                mapOf(
                    "message" to encryptedText,
                    "isEdited" to true,
                    "editTimestamp" to System.currentTimeMillis()
                )
            ).await()
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(AppError.NetworkError(e))
        }
    }

    suspend fun updateMessageMediaUrl(
        channelId: String,
        messageId: String,
        mediaUrl: String
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (channelId.isBlank() || messageId.isBlank() || mediaUrl.isBlank()) {
            return@withContext AppResult.Success(Unit)
        }
        try {
            val msgRef = channelsCollection.document(channelId).collection("messages").document(messageId)
            msgRef.update("mediaUrl", mediaUrl).await()
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(AppError.NetworkError(e))
        }
    }

    suspend fun deleteMessage(
        channelId: String,
        messageId: String,
        forEveryone: Boolean,
        currentUserId: String
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (channelId.isBlank() || messageId.isBlank()) return@withContext AppResult.Success(Unit)
        try {
            val msgRef = channelsCollection.document(channelId).collection("messages").document(messageId)
            if (forEveryone) {
                msgRef.update(
                    mapOf(
                        "isDeleted" to true,
                        "message" to "تم حذف هذه الرسالة"
                    )
                ).await()
            } else {
                msgRef.update("deletedForUsers", FieldValue.arrayUnion(currentUserId)).await()
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(AppError.NetworkError(e))
        }
    }

    suspend fun toggleReaction(
        channelId: String,
        messageId: String,
        userId: String,
        emoji: String
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        val cleanChannelId = channelId.trim()
        val cleanMessageId = messageId.trim()
        val cleanUserId = userId.trim()
        if (cleanChannelId.isBlank() || cleanMessageId.isBlank() || cleanUserId.isBlank()) {
            return@withContext AppResult.Success(Unit)
        }
        try {
            val msgRef = channelsCollection.document(cleanChannelId).collection("messages").document(cleanMessageId)
            val snapshot = msgRef.get().await()
            val currentReactions = snapshot.toObject(ChatMessage::class.java)?.reactions ?: emptyMap()

            val newValue: Any = if (currentReactions[cleanUserId] == emoji || emoji.isBlank()) {
                FieldValue.delete()
            } else {
                emoji
            }

            msgRef.update("reactions.$cleanUserId", newValue).await()
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(AppError.NetworkError(e))
        }
    }

    suspend fun togglePinMessage(
        channelId: String,
        messageId: String,
        isPinned: Boolean
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        val cleanChannelId = channelId.trim()
        val cleanMessageId = messageId.trim()
        if (cleanChannelId.isBlank() || cleanMessageId.isBlank()) return@withContext AppResult.Success(Unit)
        try {
            val msgRef = channelsCollection.document(cleanChannelId).collection("messages").document(cleanMessageId)
            msgRef.update("isPinned", isPinned).await()
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(AppError.NetworkError(e))
        }
    }
}
