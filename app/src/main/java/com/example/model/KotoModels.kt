package com.example.model

import androidx.annotation.Keep
import com.example.ui.theme.KotoEditorialTheme
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MessageMode(val id: String, val label: String) {
    NORMAL("normal", "Normal"),
    SLAM("slam", "Bold"),
    WHISPER("whisper", "Whisper"),
    RESONATE("resonate", "Italic");

    companion object {
        fun fromId(raw: String?): MessageMode =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: NORMAL
    }
}

enum class RoomKind(val id: String, val label: String) {
    DM("dm", "Chat"),
    LOFT("loft", "Group");

    companion object {
        fun fromId(raw: String?): RoomKind =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: DM
    }
}

enum class InboxFilter(val label: String) {
    ALL("All"),
    DIRECT("Chats"),
    LOFTS("Groups")
}

data class ReplyQuote(
    val name: String,
    val text: String
)

data class ChatMessage(
    val id: String,
    val roomId: String = "",
    val ownerUid: String = "",
    val sender: String,
    val name: String,
    val mode: MessageMode,
    val text: String,
    val time: String,
    val revealed: Boolean,
    val reacted: Boolean,
    val replyTo: ReplyQuote? = null,
    val animationSeed: Long = 0L,
    val reactionCount: Int = 0,
    val seenByNames: List<String> = emptyList(),
    val createdAtMillis: Long = 0L
)

data class ChatRoomUiModel(
    val id: String,
    val title: String,
    val subtitle: String,
    val roomKind: RoomKind,
    val theme: KotoEditorialTheme,
    val inviteCode: String,
    val allowJoin: Boolean,
    val hasCompanionBots: Boolean,
    val ownerUid: String,
    val memberUids: List<String>,
    val readByUids: List<String>,
    val lastMessageText: String,
    val lastMessageSenderName: String,
    val lastMessageMode: MessageMode,
    val lastMessageTimeLabel: String,
    val messageCount: Int,
    val hasUnread: Boolean,
    val updatedAtMillis: Long
)

data class DeviceContactEntry(
    val name: String,
    val phoneNumber: String,
    val normalizedPhone: String
)

data class SyncedContactUiModel(
    val id: String,
    val contactName: String,
    val phoneNumber: String,
    val normalizedPhone: String,
    val isRegisteredOnKoto: Boolean,
    val invitedCount: Int,
    val roomId: String
)

data class UserProfileUiModel(
    val uid: String = "",
    val displayName: String = "",
    val username: String = "",
    val phoneNumber: String = "",
    val personalInviteCode: String = ""
)

data class LiveInkPreviewState(
    val sender: String,
    val name: String,
    val visibleText: String
)

data class LiftOffFlyerState(
    val id: Long,
    val text: String,
    val mode: MessageMode,
    val targetMessageId: String
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfileDocument(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val username: String? = null,
    val email: String? = null,
    val phoneNumber: String? = null,
    val photoUrl: String? = null,
    val preferredTheme: String = "linen",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserDirectoryDocument(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val displayName: String = "",
    val username: String = "",
    val phoneNumber: String = "",
    val inviteCode: String = "",
    val roomId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedContactDocument(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val contactName: String = "",
    val phoneNumber: String = "",
    val normalizedPhone: String = "",
    val isRegisteredOnKoto: Boolean = false,
    val invitedCount: Long = 0L,
    val roomId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toUiModel(): SyncedContactUiModel = SyncedContactUiModel(
        id = id,
        contactName = contactName.ifBlank { phoneNumber },
        phoneNumber = phoneNumber,
        normalizedPhone = normalizedPhone,
        isRegisteredOnKoto = isRegisteredOnKoto,
        invitedCount = invitedCount.toInt(),
        roomId = roomId.orEmpty()
    )
}

@Keep
@IgnoreExtraProperties
data class ChatRoomDocument(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val roomKind: String = "dm",
    val themeId: String = "linen",
    val inviteCode: String = "",
    val allowJoin: Boolean = true,
    val hasCompanionBots: Boolean = false,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val readByUids: List<String> = emptyList(),
    val lastMessageText: String = "",
    val lastMessageSenderName: String = "",
    val lastMessageMode: String = "normal",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toUiModel(currentUserId: String): ChatRoomUiModel {
        val ts = updatedAt ?: createdAt
        val timeLabel = formatTimestamp(ts)
        val editorialTheme = KotoEditorialTheme.entries.firstOrNull {
            it.id.equals(themeId, ignoreCase = true)
        } ?: KotoEditorialTheme.LINEN

        val simplifiedTitle = when (title.trim()) {
            "The Quiet Loft", "Quiet Loft" -> "Friends Group"
            "" -> "Chat"
            else -> title.trim()
        }
        val simplifiedSubtitle = when {
            subtitle.startsWith("1-on-1", ignoreCase = true) -> "Online"
            subtitle.isBlank() -> "Online"
            else -> subtitle
        }

        return ChatRoomUiModel(
            id = id,
            title = simplifiedTitle,
            subtitle = simplifiedSubtitle,
            roomKind = RoomKind.fromId(roomKind),
            theme = editorialTheme,
            inviteCode = inviteCode,
            allowJoin = allowJoin,
            hasCompanionBots = hasCompanionBots,
            ownerUid = ownerUid,
            memberUids = memberUids,
            readByUids = readByUids,
            lastMessageText = lastMessageText,
            lastMessageSenderName = lastMessageSenderName,
            lastMessageMode = MessageMode.fromId(lastMessageMode),
            lastMessageTimeLabel = timeLabel,
            messageCount = messageCount.toInt(),
            hasUnread = currentUserId.isNotBlank() && !readByUids.contains(currentUserId),
            updatedAtMillis = ts?.toDate()?.time ?: 0L
        )
    }
}

@Keep
@IgnoreExtraProperties
data class RoomMessageDocument(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val ownerUid: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val mode: String = "normal",
    val text: String = "",
    val replyToName: String? = null,
    val replyToText: String? = null,
    val whisperRevealed: Boolean = true,
    val reacted: Boolean = false,
    val reactionCount: Long = 0L,
    val seenByNames: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toUiModel(currentUserId: String, animationSeed: Long = 0L): ChatMessage {
        val ts = createdAt ?: updatedAt
        val isFromCurrentUser = senderId == currentUserId || senderId == "me"
        val normalizedSender = if (isFromCurrentUser) "me" else senderId
        val replyQuote = if (!replyToName.isNullOrBlank() && !replyToText.isNullOrBlank()) {
            ReplyQuote(name = replyToName, text = replyToText)
        } else null

        return ChatMessage(
            id = id,
            roomId = roomId,
            ownerUid = ownerUid,
            sender = normalizedSender,
            name = if (isFromCurrentUser) "You" else senderName.ifBlank { "Friend" },
            mode = MessageMode.fromId(mode),
            text = text,
            time = formatTimestamp(ts),
            revealed = whisperRevealed,
            reacted = reacted,
            replyTo = replyQuote,
            animationSeed = animationSeed,
            reactionCount = reactionCount.toInt(),
            seenByNames = seenByNames,
            createdAtMillis = ts?.toDate()?.time ?: 0L
        )
    }
}

fun formatTimestamp(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    val sdf = SimpleDateFormat("h:mm a", Locale.US)
    return sdf.format(date)
}
