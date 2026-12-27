package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ChatRoomType(val label: String) {
    DIRECT("Direct"),
    GROUP("Group");

    companion object {
        fun fromRaw(raw: String?): ChatRoomType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DIRECT
    }
}

enum class ChatMessageType(val label: String, val previewPrefix: String) {
    TEXT("Message", ""),
    VOICE_NOTE("Voice Note", "🎤 Voice note"),
    LOCATION("Location", "📍 Location"),
    CONTACT("Contact", "👤 Contact"),
    WATER_REPORT("Water Report", "💧 Water report"),
    PRODUCT_CARD("JalMart Deal", "🛍️ Product");

    companion object {
        fun fromRaw(raw: String?): ChatMessageType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TEXT
    }
}

enum class StatusBgTheme(val label: String) {
    TEAL("Teal"),
    EMERALD("Emerald"),
    OCEAN("Ocean"),
    SUNSET("Sunset"),
    SLATE("Slate");

    companion object {
        fun fromRaw(raw: String?): StatusBgTheme =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TEAL
    }
}

enum class CallType(val label: String) {
    VOICE("Voice"),
    VIDEO("Video");

    companion object {
        fun fromRaw(raw: String?): CallType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: VOICE
    }
}

enum class CallDirection(val label: String) {
    OUTGOING("Outgoing"),
    INCOMING("Incoming"),
    MISSED("Missed");

    companion object {
        fun fromRaw(raw: String?): CallDirection =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OUTGOING
    }
}

enum class ChatListFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    GROUPS("Groups"),
    ARCHIVED("Archived")
}

@Keep
@IgnoreExtraProperties
data class ChatDirectoryUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val about: String = "Hey there! Saving water with JalRaksha.",
    val city: String = "India",
    val isOnline: Boolean = true,
    val lastSeenAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatRoom(
    @DocumentId val id: String = "",
    val roomType: String = ChatRoomType.DIRECT.name,
    val name: String = "",
    val description: String = "",
    val memberIds: List<String> = emptyList(),
    val adminIds: List<String> = emptyList(),
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    val lastMessageType: String = ChatMessageType.TEXT.name,
    val lastMessageAt: Timestamp? = null,
    val createdBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val isGroup: Boolean get() = roomType == ChatRoomType.GROUP.name
    fun isSelfNotes(currentUserId: String): Boolean =
        roomType == ChatRoomType.DIRECT.name && memberIds.size == 1 && memberIds.firstOrNull() == currentUserId
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val msgType: String = ChatMessageType.TEXT.name,
    val text: String = "",
    val replyToId: String = "",
    val replyPreview: String = "",
    val forwarded: Boolean = false,
    val durationSec: Int = 0,
    val readBy: List<String> = emptyList(),
    val starredBy: List<String> = emptyList(),
    val reactions: Map<String, String> = emptyMap(),
    val edited: Boolean = false,
    val deletedForEveryone: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatStatus(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val text: String = "",
    val bgTheme: String = StatusBgTheme.TEAL.name,
    val viewerIds: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatCallLog(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val peerId: String = "",
    val peerName: String = "",
    val participantIds: List<String> = emptyList(),
    val callType: String = CallType.VOICE.name,
    val direction: String = CallDirection.OUTGOING.name,
    val durationSec: Int = 0,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatRoomPrefs(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roomId: String = "",
    val pinned: Boolean = false,
    val muted: Boolean = false,
    val archived: Boolean = false,
    val unreadCount: Int = 0,
    val updatedAt: Timestamp? = null
)

object JalChatUtils {
    val QUICK_REACTIONS = listOf("👍", "❤️", "😂", "😮", "🙏", "💧")

    const val DELETED_PLACEHOLDER = "This message was deleted"
    const val STATUS_TTL_MS = 24L * 60L * 60L * 1000L

    /**
     * Generates a deterministic, Firestore-safe room ID (< 128 chars) for any 1:1 pair.
     */
    fun directRoomId(uidA: String, uidB: String): String {
        val sorted = listOf(uidA.trim(), uidB.trim()).sorted()
        val raw = "dm_${sorted[0]}_${sorted[1]}"
        return if (raw.length <= 120 && raw.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
            raw
        } else {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(raw.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            "dm_${digest.take(36)}"
        }
    }

    fun selfNotesRoomId(uid: String): String {
        val clean = uid.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(80)
        return "notes_$clean"
    }

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "JC"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.US)
            else -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.US)
        }
    }

    fun formatDuration(sec: Int): String {
        val safe = sec.coerceAtLeast(0)
        val m = safe / 60
        val s = safe % 60
        return String.format(Locale.US, "%d:%02d", m, s)
    }

    fun formatTime(ts: Timestamp?): String {
        val date = ts?.toDate() ?: return ""
        return SimpleDateFormat("hh:mm a", Locale.US).format(date)
    }

    fun formatChatListTime(ts: Timestamp?, nowMs: Long = System.currentTimeMillis()): String {
        val date = ts?.toDate() ?: return ""
        return when {
            isSameDay(date.time, nowMs) -> SimpleDateFormat("hh:mm a", Locale.US).format(date)
            isYesterday(date.time, nowMs) -> "Yesterday"
            else -> SimpleDateFormat("dd/MM/yy", Locale.US).format(date)
        }
    }

    fun formatDateHeader(ts: Timestamp?, nowMs: Long = System.currentTimeMillis()): String {
        val date = ts?.toDate() ?: return "Today"
        return when {
            isSameDay(date.time, nowMs) -> "Today"
            isYesterday(date.time, nowMs) -> "Yesterday"
            else -> SimpleDateFormat("dd MMM yyyy", Locale.US).format(date)
        }
    }

    fun isSameDay(aMs: Long, bMs: Long): Boolean {
        val ca = Calendar.getInstance().apply { timeInMillis = aMs }
        val cb = Calendar.getInstance().apply { timeInMillis = bMs }
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
            ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
    }

    private fun isYesterday(targetMs: Long, nowMs: Long): Boolean {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return isSameDay(targetMs, cal.timeInMillis)
    }

    fun isStatusActive(status: ChatStatus, nowMs: Long = System.currentTimeMillis()): Boolean {
        val exp = status.expiresAt?.toDate()?.time ?: return false
        return exp > nowMs
    }

    fun previewForMessage(msgType: ChatMessageType, text: String): String {
        val clean = text.trim().replace("\n", " ")
        return when (msgType) {
            ChatMessageType.TEXT -> clean
            ChatMessageType.VOICE_NOTE -> "${msgType.previewPrefix} ${clean.ifBlank { "" }}".trim()
            else -> "${msgType.previewPrefix}: $clean".trim()
        }.take(180)
    }

    fun sortAndFilterRooms(
        rooms: List<ChatRoom>,
        prefsMap: Map<String, ChatRoomPrefs>,
        query: String,
        filter: ChatListFilter
    ): List<ChatRoom> {
        val q = query.trim().lowercase(Locale.US)
        return rooms
            .filter { room ->
                val prefs = prefsMap[room.id]
                val archived = prefs?.archived == true
                val unread = (prefs?.unreadCount ?: 0) > 0
                val filterOk = when (filter) {
                    ChatListFilter.ARCHIVED -> archived
                    ChatListFilter.ALL -> !archived
                    ChatListFilter.UNREAD -> !archived && unread
                    ChatListFilter.GROUPS -> !archived && room.isGroup
                }
                val qOk = q.isEmpty() ||
                    room.name.lowercase(Locale.US).contains(q) ||
                    room.lastMessageText.lowercase(Locale.US).contains(q)
                filterOk && qOk
            }
            .sortedWith(
                compareByDescending<ChatRoom> { prefsMap[it.id]?.pinned == true }
                    .thenByDescending { it.lastMessageAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
            )
    }

    fun resolveRoomDisplayName(
        room: ChatRoom,
        currentUserId: String,
        directory: List<ChatDirectoryUser>
    ): String {
        if (room.isSelfNotes(currentUserId)) return "Saved Notes (You)"
        if (room.isGroup) return room.name.ifBlank { "Community Group" }
        val peerId = room.memberIds.firstOrNull { it != currentUserId }
        val peer = peerId?.let { id -> directory.firstOrNull { it.userId == id || it.id == id } }
        return peer?.displayName?.ifBlank { room.name } ?: room.name.ifBlank { "JalChat User" }
    }
}
