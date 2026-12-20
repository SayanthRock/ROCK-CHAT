package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.MediaUtils
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.core.unwrapFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ConversationType
import com.example.data.model.MessageType
import com.example.data.model.PendingAttachment
import com.example.data.model.ReplyTarget
import com.example.data.model.TypingStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ChatRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<Conversation> { uid in it.pinnedBy }
                                .thenByDescending { it.lastMessageAt?.toDate()?.time ?: 0L }
                        )
                }
                .catch { error ->
                    val root = unwrapFirestoreError(error) ?: throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(conversationId: String, uid: String): Flow<List<ChatMessage>> = flow {
        require(conversationId.isNotBlank() && uid.isNotBlank())
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val root = unwrapFirestoreError(error) ?: throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTyping(conversationId: String, uid: String): Flow<List<TypingStatus>> = flow {
        require(conversationId.isNotBlank() && uid.isNotBlank())
        val path = "conversations/$conversationId/typing"
        emitAll(
            db.collection("conversations")
                .document(conversationId)
                .collection("typing")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TypingStatus::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.typing && it.userId != uid }
                }
                .catch { error ->
                    val root = unwrapFirestoreError(error) ?: throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun openOrCreateDirectConversation(otherUid: String): Result<String> {
        var path = "conversations/direct"
        return try {
            val uid = requireUserId()
            require(otherUid.isNotBlank() && otherUid != uid) { "Invalid recipient." }
            val convId = MediaUtils.deterministicDirectConversationId(uid, otherUid)
            val docRef = db.collection("conversations").document(convId)
            path = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val members = listOf(uid, otherUid).distinct().sorted()
                val unread = members.associateWith { 0L }
                val payload = mapOf(
                    "type" to ConversationType.DIRECT.wireValue,
                    "title" to "",
                    "memberUids" to members,
                    "adminUids" to members,
                    "createdBy" to uid,
                    "lastMessageText" to "Conversation started",
                    "lastMessageSenderId" to uid,
                    "lastMessageType" to MessageType.SYSTEM.wireValue,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "pinnedBy" to emptyList<String>(),
                    "archivedBy" to emptyList<String>(),
                    "mutedBy" to emptyList<String>(),
                    "unreadCounts" to unread,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupConversation(
        title: String,
        description: String,
        memberUids: List<String>
    ): Result<String> {
        var path = "conversations/group"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Group title is required." }
            val allMembers = (memberUids + uid).distinct().take(50)
            require(allMembers.size >= 2) { "Select at least one member for a group." }

            val convId = "grp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = db.collection("conversations").document(convId)
            path = docRef.path
            val unread = allMembers.associateWith { 0L }

            val payload = mapOf(
                "type" to ConversationType.GROUP.wireValue,
                "title" to cleanTitle,
                "description" to description.trim().take(300),
                "memberUids" to allMembers,
                "adminUids" to listOf(uid),
                "createdBy" to uid,
                "lastMessageText" to "Group created",
                "lastMessageSenderId" to uid,
                "lastMessageType" to MessageType.SYSTEM.wireValue,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "pinnedBy" to emptyList<String>(),
                "archivedBy" to emptyList<String>(),
                "mutedBy" to emptyList<String>(),
                "unreadCounts" to unread,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversation: Conversation,
        senderName: String,
        text: String,
        type: MessageType = MessageType.TEXT,
        attachment: PendingAttachment? = null,
        replyTo: ReplyTarget? = null,
        forwardedFrom: String? = null
    ): Result<Unit> {
        var path = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            require(conversation.id.isNotBlank()) { "Conversation ID missing." }
            val members = conversation.memberUids.ifEmpty { listOf(uid) }.take(50)
            val cleanText = text.trim().take(4000)
            val resolvedType = attachment?.type ?: type
            require(cleanText.isNotEmpty() || attachment != null) { "Message cannot be empty." }

            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            path = msgRef.path

            val msgPayload = mapOf(
                "conversationId" to conversation.id,
                "memberUids" to members,
                "senderId" to uid,
                "senderName" to senderName.ifBlank { "Member" }.take(60),
                "type" to resolvedType.wireValue,
                "text" to cleanText,
                "attachmentName" to attachment?.name?.take(180),
                "attachmentMimeType" to attachment?.mimeType?.take(120),
                "attachmentSizeBytes" to attachment?.sizeBytes?.coerceAtMost(50_000_000L),
                "attachmentData" to attachment?.encodedData?.take(519_000)?.takeIf { it.isNotEmpty() },
                "voiceDurationMs" to attachment?.voiceDurationMs?.takeIf { it > 0L }?.coerceAtMost(300_000L),
                "replyToMessageId" to replyTo?.messageId?.take(128),
                "replyToSenderName" to replyTo?.senderName?.take(60),
                "replyToText" to replyTo?.previewText?.take(240),
                "forwardedFrom" to forwardedFrom?.take(80),
                "reactions" to emptyMap<String, List<String>>(),
                "readBy" to listOf(uid),
                "edited" to false,
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val summaryText = when (resolvedType) {
                MessageType.IMAGE -> cleanText.ifBlank { "Photo" }
                MessageType.VIDEO -> cleanText.ifBlank { "Video" }
                MessageType.DOCUMENT -> attachment?.name?.let { "File: $it" } ?: "Document"
                MessageType.VOICE -> "Voice message (${MediaUtils.formatDuration(attachment?.voiceDurationMs ?: 0L)})"
                MessageType.STICKER -> cleanText.ifBlank { "Sticker" }
                else -> cleanText
            }.take(280)

            val updatedUnread = conversation.unreadCounts.toMutableMap()
            members.forEach { memberUid ->
                updatedUnread[memberUid] = if (memberUid == uid) 0L else (updatedUnread[memberUid] ?: 0L) + 1L
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                convRef,
                mapOf(
                    "lastMessageText" to summaryText,
                    "lastMessageSenderId" to uid,
                    "lastMessageType" to resolvedType.wireValue,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts" to updatedUnread,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun editMessage(
        conversationId: String,
        messageId: String,
        newText: String
    ): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            val clean = newText.trim().take(4000)
            require(clean.isNotEmpty()) { "Message cannot be empty." }
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(messageId)
                .update(
                    mapOf(
                        "text" to clean,
                        "edited" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun softDeleteMessage(conversationId: String, messageId: String): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(messageId)
                .update(
                    mapOf(
                        "deleted" to true,
                        "text" to "",
                        "attachmentData" to "",
                        "attachmentName" to "",
                        "attachmentMimeType" to "",
                        "attachmentSizeBytes" to 0L,
                        "voiceDurationMs" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(
        conversationId: String,
        message: ChatMessage,
        emoji: String
    ): Result<Unit> {
        val path = "conversations/$conversationId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val mutable = message.reactions.mapValues { it.value.toMutableList() }.toMutableMap()
            val list = mutable.getOrPut(emoji) { mutableListOf() }
            if (uid in list) {
                list.remove(uid)
                if (list.isEmpty()) mutable.remove(emoji)
            } else {
                list.add(uid)
            }
            val cleaned = mutable.entries.take(20).associate { it.key to it.value.distinct().take(50) }
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(message.id)
                .update(
                    mapOf(
                        "reactions" to cleaned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesRead(
        conversation: Conversation,
        unreadMessages: List<ChatMessage>
    ): Result<Unit> {
        val path = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            val toMark = unreadMessages.filter { uid !in it.readBy && it.senderId != uid }.take(25)
            val batch = db.batch()
            var hasWrites = false

            toMark.forEach { msg ->
                val ref = db.collection("conversations")
                    .document(conversation.id)
                    .collection("messages")
                    .document(msg.id)
                val nextReadBy = (msg.readBy + uid).distinct().take(50)
                batch.update(
                    ref,
                    mapOf(
                        "readBy" to nextReadBy,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                hasWrites = true
            }

            if ((conversation.unreadCounts[uid] ?: 0L) > 0L) {
                val updatedUnread = conversation.unreadCounts.toMutableMap()
                updatedUnread[uid] = 0L
                batch.update(
                    db.collection("conversations").document(conversation.id),
                    mapOf(
                        "unreadCounts" to updatedUnread,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                hasWrites = true
            }

            if (hasWrites) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearUnreadCount(conversation: Conversation): Result<Unit> {
        val path = "conversations/${conversation.id}"
        return try {
            val uid = requireUserId()
            if ((conversation.unreadCounts[uid] ?: 0L) == 0L) return Result.success(Unit)
            val updatedUnread = conversation.unreadCounts.toMutableMap()
            updatedUnread[uid] = 0L
            db.collection("conversations").document(conversation.id).update(
                mapOf(
                    "unreadCounts" to updatedUnread,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setTypingStatus(
        conversation: Conversation,
        displayName: String,
        typing: Boolean
    ): Result<Unit> {
        val path = "conversations/${conversation.id}/typing"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val ref = db.collection("conversations")
                .document(conversation.id)
                .collection("typing")
                .document(uid)
            val payload = mapOf(
                "userId" to uid,
                "displayName" to displayName.ifBlank { "Member" }.take(60),
                "memberUids" to conversation.memberUids.ifEmpty { listOf(uid) }.take(50),
                "typing" to typing,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePin(conversation: Conversation): Result<Unit> =
        toggleListMembership(conversation, "pinnedBy", conversation.pinnedBy)

    suspend fun toggleArchive(conversation: Conversation): Result<Unit> =
        toggleListMembership(conversation, "archivedBy", conversation.archivedBy)

    suspend fun toggleMute(conversation: Conversation): Result<Unit> =
        toggleListMembership(conversation, "mutedBy", conversation.mutedBy)

    private suspend fun toggleListMembership(
        conversation: Conversation,
        field: String,
        current: List<String>
    ): Result<Unit> {
        val path = "conversations/${conversation.id}"
        return try {
            val uid = requireUserId()
            val next = if (uid in current) current - uid else (current + uid).distinct().take(50)
            db.collection("conversations").document(conversation.id).update(
                mapOf(
                    field to next,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupInfo(
        conversationId: String,
        title: String,
        description: String
    ): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Group title cannot be empty." }
            db.collection("conversations").document(conversationId).update(
                mapOf(
                    "title" to cleanTitle,
                    "description" to description.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveGroup(conversation: Conversation): Result<Unit> {
        val path = "conversations/${conversation.id}"
        return try {
            val uid = requireUserId()
            val nextMembers = conversation.memberUids.filter { it != uid }
            val nextAdmins = conversation.adminUids.filter { it != uid }
                .ifEmpty { listOfNotNull(nextMembers.firstOrNull()) }
            db.collection("conversations").document(conversation.id).update(
                mapOf(
                    "memberUids" to nextMembers,
                    "adminUids" to nextAdmins,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeGroupMember(conversation: Conversation, targetUid: String): Result<Unit> {
        val path = "conversations/${conversation.id}"
        return try {
            requireUserId()
            val nextMembers = conversation.memberUids.filter { it != targetUid }
            val nextAdmins = conversation.adminUids.filter { it != targetUid }
                .ifEmpty { listOfNotNull(nextMembers.firstOrNull()) }
            db.collection("conversations").document(conversation.id).update(
                mapOf(
                    "memberUids" to nextMembers,
                    "adminUids" to nextAdmins,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addGroupMember(conversation: Conversation, newUid: String): Result<Unit> {
        val path = "conversations/${conversation.id}"
        return try {
            requireUserId()
            val nextMembers = (conversation.memberUids + newUid).distinct().take(50)
            db.collection("conversations").document(conversation.id).update(
                mapOf(
                    "memberUids" to nextMembers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            requireUserId()
            db.collection("conversations").document(conversationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
