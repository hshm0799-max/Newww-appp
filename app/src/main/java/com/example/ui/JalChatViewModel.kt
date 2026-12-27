package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CallDirection
import com.example.data.CallType
import com.example.data.ChatCallLog
import com.example.data.ChatDirectoryUser
import com.example.data.ChatMessage
import com.example.data.ChatMessageType
import com.example.data.ChatRoom
import com.example.data.ChatRoomPrefs
import com.example.data.ChatStatus
import com.example.data.JalChatRepository
import com.example.data.StatusBgTheme
import com.example.security.ActionRateLimiter
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class JalChatSnapshot(
    val directory: List<ChatDirectoryUser> = emptyList(),
    val rooms: List<ChatRoom> = emptyList(),
    val prefsMap: Map<String, ChatRoomPrefs> = emptyMap(),
    val statuses: List<ChatStatus> = emptyList(),
    val calls: List<ChatCallLog> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class JalChatViewModel(
    private val repository: JalChatRepository,
    val currentUserId: String
) : ViewModel() {

    private val rateLimiter = ActionRateLimiter()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy

    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId: StateFlow<String?> = _activeRoomId

    private val _replyTarget = MutableStateFlow<ChatMessage?>(null)
    val replyTarget: StateFlow<ChatMessage?> = _replyTarget

    private val _editingTarget = MutableStateFlow<ChatMessage?>(null)
    val editingTarget: StateFlow<ChatMessage?> = _editingTarget

    val uiState: StateFlow<UiState<JalChatSnapshot>> = combine(
        repository.observeDirectory().catch { emit(emptyList()) },
        repository.observeRooms(currentUserId),
        repository.observePrefs(currentUserId).catch { emit(emptyMap()) },
        repository.observeStatuses().catch { emit(emptyList()) },
        repository.observeCalls(currentUserId).catch { emit(emptyList()) }
    ) { dir, rooms, prefs, statuses, calls ->
        JalChatSnapshot(
            directory = dir,
            rooms = rooms,
            prefsMap = prefs,
            statuses = statuses,
            calls = calls
        )
    }
        .map<JalChatSnapshot, UiState<JalChatSnapshot>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error(fsError?.message ?: error.message ?: "Unable to load JalChat."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UiState.Loading
        )

    val activeMessages: StateFlow<List<ChatMessage>> = _activeRoomId
        .flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(roomId).catch { emit(emptyList()) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun bootstrapProfile(displayName: String, city: String) {
        viewModelScope.launch {
            repository.syncDirectoryProfile(
                displayName = displayName,
                about = "Hey there! Saving water with JalRaksha.",
                city = city,
                isOnline = true
            )
            repository.ensureSelfNotesRoom(displayName)
        }
    }

    fun updateProfile(displayName: String, about: String, city: String, isOnline: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.syncDirectoryProfile(displayName, about, city, isOnline)
            _isBusy.value = false
            res.onSuccess { _events.tryEmit("JalChat profile updated!") }
                .onFailure { _events.tryEmit(it.message ?: "Could not update profile.") }
        }
    }

    fun openRoom(roomId: String) {
        _replyTarget.value = null
        _editingTarget.value = null
        _activeRoomId.value = roomId
    }

    fun closeRoom() {
        _replyTarget.value = null
        _editingTarget.value = null
        _activeRoomId.value = null
    }

    fun startDirectChat(peer: ChatDirectoryUser, myDisplayName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.openOrCreateDirectRoom(peer, myDisplayName)
            _isBusy.value = false
            res.onSuccess { roomId -> _activeRoomId.value = roomId }
                .onFailure { _events.tryEmit(it.message ?: "Could not open chat.") }
        }
    }

    fun createGroup(name: String, desc: String, memberIds: List<String>, creatorName: String, onDone: () -> Unit) {
        if (!rateLimiter.allow("group", maxActions = 3, windowMs = 20_000L)) {
            _events.tryEmit("Please wait before creating another group.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createGroupRoom(name, desc, memberIds, creatorName)
            _isBusy.value = false
            res.onSuccess { roomId ->
                onDone()
                _activeRoomId.value = roomId
                _events.tryEmit("Group \"$name\" created!")
            }.onFailure { _events.tryEmit(it.message ?: "Could not create group.") }
        }
    }

    fun updateGroup(room: ChatRoom, name: String, desc: String, memberIds: List<String>, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateGroupInfo(room.id, name, desc, memberIds, room.adminIds)
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Group updated!")
                onDone()
            }.onFailure { _events.tryEmit(it.message ?: "Could not update group.") }
        }
    }

    fun leaveGroup(room: ChatRoom) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.leaveGroup(room)
            _isBusy.value = false
            res.onSuccess {
                _activeRoomId.value = null
                _events.tryEmit("Left group \"${room.name}\"")
            }.onFailure { _events.tryEmit(it.message ?: "Could not leave group.") }
        }
    }

    fun setReplyTarget(msg: ChatMessage?) {
        _editingTarget.value = null
        _replyTarget.value = msg
    }

    fun setEditingTarget(msg: ChatMessage?) {
        _replyTarget.value = null
        _editingTarget.value = msg
    }

    fun sendOrEditMessage(
        roomId: String,
        senderName: String,
        text: String,
        msgType: ChatMessageType = ChatMessageType.TEXT,
        durationSec: Int = 0
    ) {
        val editing = _editingTarget.value
        if (editing != null) {
            viewModelScope.launch {
                repository.editMessage(roomId, editing.id, text)
                    .onSuccess { _editingTarget.value = null }
                    .onFailure { _events.tryEmit(it.message ?: "Could not edit message.") }
            }
            return
        }
        if (!rateLimiter.allow("msg", maxActions = 15, windowMs = 10_000L)) {
            _events.tryEmit("Slow down a bit before sending more messages.")
            return
        }
        val reply = _replyTarget.value
        viewModelScope.launch {
            repository.sendMessage(
                roomId = roomId,
                senderName = senderName,
                msgType = msgType,
                rawText = text,
                replyTo = reply,
                forwarded = false,
                durationSec = durationSec
            ).onSuccess {
                _replyTarget.value = null
            }.onFailure { _events.tryEmit(it.message ?: "Could not send message.") }
        }
    }

    fun forwardMessage(targetRoomId: String, senderName: String, original: ChatMessage) {
        viewModelScope.launch {
            repository.sendMessage(
                roomId = targetRoomId,
                senderName = senderName,
                msgType = ChatMessageType.fromRaw(original.msgType),
                rawText = original.text,
                forwarded = true,
                durationSec = original.durationSec
            ).onSuccess {
                _events.tryEmit("Message forwarded!")
            }.onFailure { _events.tryEmit(it.message ?: "Could not forward message.") }
        }
    }

    fun deleteMessageForEveryone(roomId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessageForEveryone(roomId, messageId)
                .onSuccess { _events.tryEmit("Message deleted for everyone") }
                .onFailure { _events.tryEmit(it.message ?: "Could not delete message.") }
        }
    }

    fun toggleReaction(roomId: String, msg: ChatMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(roomId, msg, emoji)
                .onFailure { _events.tryEmit(it.message ?: "Could not add reaction.") }
        }
    }

    fun toggleStar(roomId: String, msg: ChatMessage) {
        viewModelScope.launch {
            repository.toggleStar(roomId, msg)
                .onSuccess { starred -> _events.tryEmit(if (starred) "Message starred ⭐" else "Removed from starred") }
                .onFailure { _events.tryEmit(it.message ?: "Could not update star.") }
        }
    }

    fun markThreadRead(roomId: String, messages: List<ChatMessage>) {
        val unread = messages.filter { currentUserId !in it.readBy }
        if (unread.isEmpty()) return
        viewModelScope.launch {
            repository.markMessagesRead(roomId, unread)
        }
    }

    fun togglePin(roomId: String, current: ChatRoomPrefs?) {
        val p = current ?: ChatRoomPrefs(userId = currentUserId, roomId = roomId)
        viewModelScope.launch {
            repository.updateRoomPrefs(roomId, pinned = !p.pinned, muted = p.muted, archived = p.archived, unreadCount = p.unreadCount)
                .onSuccess { _events.tryEmit(if (!p.pinned) "Chat pinned" else "Chat unpinned") }
        }
    }

    fun toggleMute(roomId: String, current: ChatRoomPrefs?) {
        val p = current ?: ChatRoomPrefs(userId = currentUserId, roomId = roomId)
        viewModelScope.launch {
            repository.updateRoomPrefs(roomId, pinned = p.pinned, muted = !p.muted, archived = p.archived, unreadCount = p.unreadCount)
                .onSuccess { _events.tryEmit(if (!p.muted) "Notifications muted" else "Notifications unmuted") }
        }
    }

    fun toggleArchive(roomId: String, current: ChatRoomPrefs?) {
        val p = current ?: ChatRoomPrefs(userId = currentUserId, roomId = roomId)
        viewModelScope.launch {
            repository.updateRoomPrefs(roomId, pinned = p.pinned, muted = p.muted, archived = !p.archived, unreadCount = p.unreadCount)
                .onSuccess { _events.tryEmit(if (!p.archived) "Chat archived" else "Chat unarchived") }
        }
    }

    fun postStatus(ownerName: String, text: String, bgTheme: StatusBgTheme, onPosted: () -> Unit) {
        if (!rateLimiter.allow("status", maxActions = 3, windowMs = 30_000L)) {
            _events.tryEmit("Please wait before posting another status.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.postStatus(ownerName, text, bgTheme)
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Status posted (24 hrs)!")
                onPosted()
            }.onFailure { _events.tryEmit(it.message ?: "Could not post status.") }
        }
    }

    fun markStatusViewed(status: ChatStatus) {
        viewModelScope.launch {
            repository.markStatusViewed(status)
        }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            repository.deleteStatus(statusId)
                .onSuccess { _events.tryEmit("Status deleted.") }
        }
    }

    fun recordCall(peerId: String, peerName: String, callType: CallType, durationSec: Int) {
        if (!rateLimiter.allow("call", maxActions = 4, windowMs = 20_000L)) return
        viewModelScope.launch {
            repository.logCall(peerId, peerName, callType, CallDirection.OUTGOING, durationSec)
        }
    }

    fun deleteCall(callId: String) {
        viewModelScope.launch {
            repository.deleteCallLog(callId)
                .onSuccess { _events.tryEmit("Call log removed.") }
        }
    }
}
