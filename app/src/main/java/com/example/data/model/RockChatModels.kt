package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ThemeMode(val wireValue: String, val label: String) {
    DARK("dark", "Dark"),
    AMOLED("amoled", "AMOLED"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System");

    companion object {
        fun fromWire(raw: String?): ThemeMode =
            entries.firstOrNull { it.wireValue == raw?.lowercase() } ?: DARK
    }
}

enum class PrivacyLastSeen(val wireValue: String, val label: String) {
    EVERYONE("everyone", "Everyone"),
    CONTACTS("contacts", "Contacts"),
    NOBODY("nobody", "Nobody");

    companion object {
        fun fromWire(raw: String?): PrivacyLastSeen =
            entries.firstOrNull { it.wireValue == raw?.lowercase() } ?: EVERYONE
    }
}

enum class OnlineState(val wireValue: String, val label: String) {
    ONLINE("online", "Online"),
    AWAY("away", "Away"),
    OFFLINE("offline", "Offline");

    companion object {
        fun fromWire(raw: String?): OnlineState =
            entries.firstOrNull { it.wireValue == raw?.lowercase() } ?: OFFLINE
    }
}

enum class ConversationType(val wireValue: String) {
    DIRECT("direct"),
    GROUP("group");

    companion object {
        fun fromWire(raw: String?): ConversationType =
            entries.firstOrNull { it.wireValue == raw?.lowercase() } ?: DIRECT
    }
}

enum class MessageType(val wireValue: String) {
    TEXT("text"),
    IMAGE("image"),
    VIDEO("video"),
    DOCUMENT("document"),
    VOICE("voice"),
    STICKER("sticker"),
    SYSTEM("system");

    companion object {
        fun fromWire(raw: String?): MessageType =
            entries.firstOrNull { it.wireValue == raw?.lowercase() } ?: TEXT
    }
}

enum class ChatFilter(val label: String) {
    ALL("All"),
    PERSONAL("Personal"),
    GROUPS("Groups"),
    UNREAD("Unread"),
    ARCHIVED("Archived")
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val themeMode: String = ThemeMode.DARK.wireValue,
    val privacyLastSeen: String = PrivacyLastSeen.EVERYONE.wireValue,
    val readReceiptsEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val language: String = "English",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val bio: String = "",
    val avatarData: String = "",
    val coverData: String = "",
    val onlineState: String = OnlineState.ONLINE.wireValue,
    val discoverable: Boolean = true,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val type: String = ConversationType.DIRECT.wireValue,
    val title: String = "",
    val description: String = "",
    val avatarData: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val createdBy: String = "",
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    val lastMessageType: String = MessageType.TEXT.wireValue,
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val pinnedBy: List<String> = emptyList(),
    val archivedBy: List<String> = emptyList(),
    val mutedBy: List<String> = emptyList(),
    val unreadCounts: Map<String, Long> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val memberUids: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val type: String = MessageType.TEXT.wireValue,
    val text: String = "",
    val attachmentName: String = "",
    val attachmentMimeType: String = "",
    val attachmentSizeBytes: Long = 0L,
    val attachmentData: String = "",
    val voiceDurationMs: Long = 0L,
    val replyToMessageId: String = "",
    val replyToSenderName: String = "",
    val replyToText: String = "",
    val forwardedFrom: String = "",
    val reactions: Map<String, List<String>> = emptyMap(),
    val readBy: List<String> = emptyList(),
    val edited: Boolean = false,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TypingStatus(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val memberUids: List<String> = emptyList(),
    val typing: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class PendingAttachment(
    val type: MessageType,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val encodedData: String,
    val voiceDurationMs: Long = 0L
)

data class ReplyTarget(
    val messageId: String,
    val senderName: String,
    val previewText: String
)

data class RockSticker(
    val id: String,
    val label: String,
    val glyph: String,
    val subtitle: String
)

object RockStickers {
    val quickReactions = listOf("❤️", "🔥", "👍", "😂", "😮", "🚀")

    val emojis = listOf(
        "😀", "😎", "🤩", "🙌", "🔥", "🚀", "💎", "⚡",
        "❤️", "💙", "👏", "🎯", "✨", "🎉", "😂", "🤝",
        "🫡", "💡", "🛠️", "📌", "🎧", "📸", "🌙", "☕"
    )

    val stickers = listOf(
        RockSticker("launch", "LAUNCH", "🚀", "Beyond limits"),
        RockSticker("diamond", "PURE", "💎", "Crystal clear"),
        RockSticker("bolt", "INSTANT", "⚡", "Zero latency"),
        RockSticker("shield", "LOCKED", "🛡️", "Private chat"),
        RockSticker("wave", "VIBES", "🌊", "All good"),
        RockSticker("fire", "LOCKED IN", "🔥", "Momentum")
    )
}
