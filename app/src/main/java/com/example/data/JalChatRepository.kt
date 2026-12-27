package com.example.data

import com.example.security.SecurityGuard
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date

class JalChatRepository(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to use JalChat.")

    private fun directoryCol() = db.collection("chat_directory")
    private fun roomsCol() = db.collection("chat_rooms")
    private fun statusesCol() = db.collection("chat_statuses")
    private fun callsCol() = db.collection("chat_calls")
    private fun prefsCol(uid: String) = db.collection("users").document(uid).collection("chat_prefs")

    fun observeDirectory(): Flow<List<ChatDirectoryUser>> = callbackFlow {
        val reg = directoryCol()
            .limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(ChatDirectoryUser::class.java) }
                    ?.sortedBy { it.displayName.lowercase() }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeRooms(userId: String): Flow<List<ChatRoom>> = callbackFlow {
        val reg = roomsCol()
            .whereArrayContains("memberIds", userId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(ChatRoom::class.java) }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observePrefs(userId: String): Flow<Map<String, ChatRoomPrefs>> = callbackFlow {
        val reg = prefsCol(userId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                val map = snap?.documents
                    ?.mapNotNull { doc -> doc.toObject(ChatRoomPrefs::class.java)?.let { doc.id to it } }
                    ?.toMap()
                    .orEmpty()
                trySend(map)
            }
        awaitClose { reg.remove() }
    }

    fun observeMessages(roomId: String): Flow<List<ChatMessage>> = callbackFlow {
        if (!SecurityGuard.isValidFirestoreId(roomId)) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = roomsCol().document(roomId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(200)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(ChatMessage::class.java) }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeStatuses(): Flow<List<ChatStatus>> = callbackFlow {
        val reg = statusesCol()
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(80)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                val nowMs = System.currentTimeMillis()
                val active = snap?.documents
                    ?.mapNotNull { it.toObject(ChatStatus::class.java) }
                    ?.filter { JalChatUtils.isStatusActive(it, nowMs) }
                    .orEmpty()
                trySend(active)
            }
        awaitClose { reg.remove() }
    }

    fun observeCalls(userId: String): Flow<List<ChatCallLog>> = callbackFlow {
        val reg = callsCol()
            .whereArrayContains("participantIds", userId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(ChatCallLog::class.java) }
                    ?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun syncDirectoryProfile(
        displayName: String,
        about: String,
        city: String,
        isOnline: Boolean
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleanName = SecurityGuard.sanitizeSingleLine(displayName, 50).ifBlank { "JalRaksha User" }
        val cleanAbout = SecurityGuard.sanitizeSingleLine(about, 140).ifBlank { "Saving water every day!" }
        val cleanCity = SecurityGuard.sanitizeSingleLine(city, 40).ifBlank { "India" }
        val data = hashMapOf(
            "userId" to uid,
            "displayName" to cleanName,
            "about" to cleanAbout,
            "city" to cleanCity,
            "isOnline" to isOnline,
            "lastSeenAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        directoryCol().document(uid).set(data, SetOptions.merge()).await()
    }

    suspend fun ensureSelfNotesRoom(displayName: String): Result<String> = runCatching {
        val uid = requireUid()
        val roomId = JalChatUtils.selfNotesRoomId(uid)
        val ref = roomsCol().document(roomId)
        val snap = ref.get().await()
        if (!snap.exists()) {
            val cleanName = SecurityGuard.sanitizeSingleLine(displayName, 50).ifBlank { "JalRaksha User" }
            val welcome = "Save notes, water readings, voice memos & links here."
            val batch = db.batch()
            batch.set(
                ref,
                hashMapOf(
                    "roomType" to ChatRoomType.DIRECT.name,
                    "name" to "Saved Notes (You)",
                    "description" to "Your private self-chat for notes, media memos & JalRaksha reports.",
                    "memberIds" to listOf(uid),
                    "adminIds" to listOf(uid),
                    "lastMessageText" to welcome,
                    "lastMessageSenderId" to uid,
                    "lastMessageType" to ChatMessageType.TEXT.name,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val msgRef = ref.collection("messages").document()
            batch.set(
                msgRef,
                hashMapOf(
                    "senderId" to uid,
                    "senderName" to cleanName,
                    "msgType" to ChatMessageType.TEXT.name,
                    "text" to welcome,
                    "replyToId" to "",
                    "replyPreview" to "",
                    "forwarded" to false,
                    "durationSec" to 0,
                    "readBy" to listOf(uid),
                    "starredBy" to emptyList<String>(),
                    "reactions" to emptyMap<String, String>(),
                    "edited" to false,
                    "deletedForEveryone" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
        }
        roomId
    }

    suspend fun openOrCreateDirectRoom(
        peer: ChatDirectoryUser,
        myDisplayName: String
    ): Result<String> = runCatching {
        val uid = requireUid()
        if (peer.userId == uid) return ensureSelfNotesRoom(myDisplayName)
        val roomId = JalChatUtils.directRoomId(uid, peer.userId)
        val ref = roomsCol().document(roomId)
        val snap = ref.get().await()
        if (!snap.exists()) {
            val cleanPeerName = SecurityGuard.sanitizeSingleLine(peer.displayName, 60).ifBlank { "JalChat User" }
            ref.set(
                hashMapOf(
                    "roomType" to ChatRoomType.DIRECT.name,
                    "name" to cleanPeerName,
                    "description" to "Direct chat",
                    "memberIds" to listOf(uid, peer.userId).distinct().sorted(),
                    "adminIds" to listOf(uid, peer.userId).distinct().sorted(),
                    "lastMessageText" to "Started a new chat",
                    "lastMessageSenderId" to uid,
                    "lastMessageType" to ChatMessageType.TEXT.name,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        roomId
    }

    suspend fun createGroupRoom(
        name: String,
        description: String,
        memberIds: List<String>,
        creatorName: String
    ): Result<String> = runCatching {
        val uid = requireUid()
        val cleanName = SecurityGuard.sanitizeSingleLine(name, 60)
        require(cleanName.length >= 2) { "Group name must be at least 2 characters." }
        val cleanDesc = SecurityGuard.sanitizeSingleLine(description, 200)
        val members = (listOf(uid) + memberIds.filter { SecurityGuard.isValidFirestoreId(it) }).distinct().take(50)
        val ref = roomsCol().document()
        val welcomeText = "$creatorName created group \"$cleanName\""
        val batch = db.batch()
        batch.set(
            ref,
            hashMapOf(
                "roomType" to ChatRoomType.GROUP.name,
                "name" to cleanName,
                "description" to cleanDesc,
                "memberIds" to members,
                "adminIds" to listOf(uid),
                "lastMessageText" to welcomeText.take(200),
                "lastMessageSenderId" to uid,
                "lastMessageType" to ChatMessageType.TEXT.name,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            ref.collection("messages").document(),
            hashMapOf(
                "senderId" to uid,
                "senderName" to SecurityGuard.sanitizeSingleLine(creatorName, 50).ifBlank { "Admin" },
                "msgType" to ChatMessageType.TEXT.name,
                "text" to welcomeText.take(1000),
                "replyToId" to "",
                "replyPreview" to "",
                "forwarded" to false,
                "durationSec" to 0,
                "readBy" to listOf(uid),
                "starredBy" to emptyList<String>(),
                "reactions" to emptyMap<String, String>(),
                "edited" to false,
                "deletedForEveryone" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        ref.id
    }

    suspend fun updateGroupInfo(
        roomId: String,
        name: String,
        description: String,
        memberIds: List<String>,
        adminIds: List<String>
    ): Result<Unit> = runCatching {
        requireUid()
        val cleanName = SecurityGuard.sanitizeSingleLine(name, 60)
        require(cleanName.length >= 2) { "Group name must be at least 2 characters." }
        val cleanDesc = SecurityGuard.sanitizeSingleLine(description, 200)
        roomsCol().document(roomId).update(
            hashMapOf<String, Any>(
                "name" to cleanName,
                "description" to cleanDesc,
                "memberIds" to memberIds.distinct().take(50),
                "adminIds" to adminIds.distinct().take(20),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun leaveGroup(room: ChatRoom): Result<Unit> = runCatching {
        val uid = requireUid()
        val newMembers = room.memberIds.filterNot { it == uid }
        val newAdmins = room.adminIds.filterNot { it == uid }.ifEmpty {
            newMembers.firstOrNull()?.let { listOf(it) }.orEmpty()
        }
        if (newMembers.isEmpty()) {
            roomsCol().document(room.id).delete().await()
        } else {
            roomsCol().document(room.id).update(
                hashMapOf<String, Any>(
                    "memberIds" to newMembers,
                    "adminIds" to newAdmins,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun sendMessage(
        roomId: String,
        senderName: String,
        msgType: ChatMessageType,
        rawText: String,
        replyTo: ChatMessage? = null,
        forwarded: Boolean = false,
        durationSec: Int = 0
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        require(SecurityGuard.isValidFirestoreId(roomId)) { "Invalid chat room." }
        val cleanText = SecurityGuard.sanitizeMultiLine(rawText, 1000)
        require(cleanText.isNotEmpty()) { "Type a message first." }
        val cleanSender = SecurityGuard.sanitizeSingleLine(senderName, 50).ifBlank { "JalChat User" }
        val replyId = if (replyTo != null && SecurityGuard.isValidFirestoreId(replyTo.id)) replyTo.id else ""
        val replyPreview = replyTo?.let {
            SecurityGuard.sanitizeSingleLine("${it.senderName}: ${it.text}", 140)
        }.orEmpty()

        val roomRef = roomsCol().document(roomId)
        val msgRef = roomRef.collection("messages").document()
        val preview = JalChatUtils.previewForMessage(msgType, cleanText)

        val batch = db.batch()
        batch.set(
            msgRef,
            hashMapOf(
                "senderId" to uid,
                "senderName" to cleanSender,
                "msgType" to msgType.name,
                "text" to cleanText,
                "replyToId" to replyId,
                "replyPreview" to replyPreview,
                "forwarded" to forwarded,
                "durationSec" to durationSec.coerceIn(0, 600),
                "readBy" to listOf(uid),
                "starredBy" to emptyList<String>(),
                "reactions" to emptyMap<String, String>(),
                "edited" to false,
                "deletedForEveryone" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            roomRef,
            hashMapOf<String, Any>(
                "lastMessageText" to preview,
                "lastMessageSenderId" to uid,
                "lastMessageType" to msgType.name,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    suspend fun editMessage(roomId: String, messageId: String, newText: String): Result<Unit> = runCatching {
        requireUid()
        val clean = SecurityGuard.sanitizeMultiLine(newText, 1000)
        require(clean.isNotEmpty()) { "Message cannot be empty." }
        roomsCol().document(roomId).collection("messages").document(messageId).update(
            hashMapOf<String, Any>(
                "text" to clean,
                "edited" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteMessageForEveryone(roomId: String, messageId: String): Result<Unit> = runCatching {
        requireUid()
        roomsCol().document(roomId).collection("messages").document(messageId).update(
            hashMapOf<String, Any>(
                "text" to JalChatUtils.DELETED_PLACEHOLDER,
                "deletedForEveryone" to true,
                "reactions" to emptyMap<String, String>(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun toggleReaction(roomId: String, msg: ChatMessage, emoji: String): Result<Unit> = runCatching {
        val uid = requireUid()
        if (msg.deletedForEveryone) return@runCatching
        val updated = msg.reactions.toMutableMap()
        if (updated[uid] == emoji) updated.remove(uid) else updated[uid] = emoji.take(8)
        roomsCol().document(roomId).collection("messages").document(msg.id).update(
            hashMapOf<String, Any>(
                "reactions" to updated,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun toggleStar(roomId: String, msg: ChatMessage): Result<Boolean> = runCatching {
        val uid = requireUid()
        val isStarred = uid in msg.starredBy
        val updated = if (isStarred) msg.starredBy - uid else (msg.starredBy + uid).distinct().take(50)
        roomsCol().document(roomId).collection("messages").document(msg.id).update(
            hashMapOf<String, Any>(
                "starredBy" to updated,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        !isStarred
    }

    suspend fun markMessagesRead(roomId: String, unreadMessages: List<ChatMessage>): Result<Unit> = runCatching {
        val uid = requireUid()
        if (unreadMessages.isEmpty()) return@runCatching
        val batch = db.batch()
        unreadMessages.take(40).forEach { msg ->
            if (uid !in msg.readBy) {
                val updatedRead = (msg.readBy + uid).distinct().take(50)
                val ref = roomsCol().document(roomId).collection("messages").document(msg.id)
                batch.update(
                    ref,
                    hashMapOf<String, Any>(
                        "readBy" to updatedRead,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }
        batch.commit().await()
    }

    suspend fun updateRoomPrefs(
        roomId: String,
        pinned: Boolean,
        muted: Boolean,
        archived: Boolean,
        unreadCount: Int = 0
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        prefsCol(uid).document(roomId).set(
            hashMapOf(
                "userId" to uid,
                "roomId" to roomId,
                "pinned" to pinned,
                "muted" to muted,
                "archived" to archived,
                "unreadCount" to unreadCount.coerceIn(0, 9999),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun postStatus(ownerName: String, rawText: String, bgTheme: StatusBgTheme): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleanText = SecurityGuard.sanitizeMultiLine(rawText, 280)
        require(cleanText.isNotEmpty()) { "Write something for your status update." }
        val cleanName = SecurityGuard.sanitizeSingleLine(ownerName, 50).ifBlank { "JalChat User" }
        val expiresAt = Timestamp(Date(System.currentTimeMillis() + JalChatUtils.STATUS_TTL_MS))
        statusesCol().document().set(
            hashMapOf(
                "ownerId" to uid,
                "ownerName" to cleanName,
                "text" to cleanText,
                "bgTheme" to bgTheme.name,
                "viewerIds" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "expiresAt" to expiresAt
            )
        ).await()
    }

    suspend fun markStatusViewed(status: ChatStatus): Result<Unit> = runCatching {
        val uid = requireUid()
        if (status.ownerId == uid || uid in status.viewerIds) return@runCatching
        val updated = (status.viewerIds + uid).distinct().take(200)
        statusesCol().document(status.id).update("viewerIds", updated).await()
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> = runCatching {
        requireUid()
        statusesCol().document(statusId).delete().await()
    }

    suspend fun logCall(
        peerId: String,
        peerName: String,
        callType: CallType,
        direction: CallDirection,
        durationSec: Int
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleanPeerName = SecurityGuard.sanitizeSingleLine(peerName, 60).ifBlank { "JalChat Contact" }
        val safePeerId = if (SecurityGuard.isValidFirestoreId(peerId)) peerId else uid
        val participants = listOf(uid, safePeerId).distinct()
        callsCol().document().set(
            hashMapOf(
                "callerId" to uid,
                "peerId" to safePeerId,
                "peerName" to cleanPeerName,
                "participantIds" to participants,
                "callType" to callType.name,
                "direction" to direction.name,
                "durationSec" to durationSec.coerceIn(0, 14400),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteCallLog(callId: String): Result<Unit> = runCatching {
        requireUid()
        callsCol().document(callId).delete().await()
    }
}
