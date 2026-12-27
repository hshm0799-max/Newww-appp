package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.CallType
import com.example.data.ChatDirectoryUser
import com.example.data.ChatMessage
import com.example.data.ChatMessageType
import com.example.data.ChatRoom
import com.example.data.JalChatUtils
import com.example.data.JalMartCatalog
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JalChatRoomScreen(
    room: ChatRoom,
    roomDisplayName: String,
    messages: List<ChatMessage>,
    allRooms: List<ChatRoom>,
    directory: List<ChatDirectoryUser>,
    currentUserId: String,
    currentUserName: String,
    currentCity: String,
    todayWaterLiters: Int,
    onBack: () -> Unit,
    replyTarget: ChatMessage?,
    editingTarget: ChatMessage?,
    onSetReply: (ChatMessage?) -> Unit,
    onSetEdit: (ChatMessage?) -> Unit,
    onSendMessage: (text: String, msgType: ChatMessageType, durationSec: Int) -> Unit,
    onForwardMessage: (targetRoomId: String, msg: ChatMessage) -> Unit,
    onDeleteMessage: (messageId: String) -> Unit,
    onToggleReaction: (ChatMessage, String) -> Unit,
    onToggleStar: (ChatMessage) -> Unit,
    onMarkRead: (List<ChatMessage>) -> Unit,
    onStartCall: (peerId: String, peerName: String, type: CallType) -> Unit,
    onUpdateGroup: (name: String, desc: String, memberIds: List<String>, onDone: () -> Unit) -> Unit,
    onLeaveGroup: () -> Unit,
    onToast: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val listState = rememberLazyListState()

    var draft by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var starredOnly by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var selectedMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var forwardMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showGroupInfo by remember { mutableStateOf(false) }

    // Voice note recorder state
    var isRecording by remember { mutableStateOf(false) }
    var recordSec by remember { mutableIntStateOf(0) }
    var recorderRef by remember { mutableStateOf<MediaRecorder?>(null) }
    var activeAudioFile by remember { mutableStateOf<File?>(null) }

    fun stopAndReleaseRecorder() {
        runCatching { recorderRef?.stop() }
        runCatching { recorderRef?.release() }
        recorderRef = null
    }

    fun beginRecording() {
        try {
            val outFile = File(context.cacheDir, "jalchat_vn_${System.currentTimeMillis()}.m4a")
            @Suppress("DEPRECATION")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()
            recorderRef = mr
            activeAudioFile = outFile
            recordSec = 0
            isRecording = true
        } catch (e: Exception) {
            stopAndReleaseRecorder()
            onToast("Microphone unavailable right now. Please type a message.")
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) beginRecording()
        else onToast("Microphone permission denied. Voice notes need mic access.")
    }

    DisposableEffect(Unit) {
        onDispose { stopAndReleaseRecorder() }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            while (isRecording && recordSec < 180) {
                delay(1000L)
                recordSec++
            }
        }
    }

    LaunchedEffect(editingTarget) {
        if (editingTarget != null) {
            draft = editingTarget.text
        }
    }

    val visibleMessages = remember(messages, searchQuery, starredOnly, currentUserId) {
        val q = searchQuery.trim().lowercase()
        messages.filter { m ->
            val starOk = !starredOnly || (currentUserId in m.starredBy)
            val qOk = q.isEmpty() || m.text.lowercase().contains(q) || m.senderName.lowercase().contains(q)
            starOk && qOk
        }
    }

    // Auto mark incoming messages read & scroll to bottom
    LaunchedEffect(messages.size, room.id) {
        onMarkRead(messages)
        if (visibleMessages.isNotEmpty()) {
            listState.animateScrollToItem(visibleMessages.lastIndex)
        }
    }

    val peerId = room.memberIds.firstOrNull { it != currentUserId } ?: currentUserId
    val peerDir = directory.firstOrNull { it.userId == peerId }
    val subtitle = when {
        room.isSelfNotes(currentUserId) -> "Message yourself"
        room.isGroup -> "${room.memberIds.size} members"
        peerDir?.isOnline == true -> "Online"
        peerDir?.lastSeenAt != null -> "Last seen ${JalChatUtils.formatChatListTime(peerDir.lastSeenAt)}"
        else -> "JalChat contact"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("jalchat_room_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to chats")
                    }
                },
                title = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (room.isGroup) showGroupInfo = true },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = JalChatUtils.initials(roomDisplayName),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = roomDisplayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (starredOnly) "Showing Starred Messages" else subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (peerDir?.isOnline == true && !room.isGroup) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                },
                actions = {
                    if (!room.isSelfNotes(currentUserId)) {
                        IconButton(onClick = { onStartCall(peerId, roomDisplayName, CallType.VIDEO) }) {
                            Icon(Icons.Filled.Videocam, contentDescription = "Video call")
                        }
                        IconButton(onClick = { onStartCall(peerId, roomDisplayName, CallType.VOICE) }) {
                            Icon(Icons.Filled.Call, contentDescription = "Voice call")
                        }
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Chat options")
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(if (searchOpen) "Close Search" else "Search Messages") },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    searchOpen = !searchOpen
                                    if (!searchOpen) searchQuery = ""
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (starredOnly) "Show All Messages" else "Starred Messages") },
                                leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    starredOnly = !starredOnly
                                }
                            )
                            if (room.isGroup) {
                                DropdownMenuItem(
                                    text = { Text("Group Info") },
                                    leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        showGroupInfo = true
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Reply / Edit Banner
                    if (replyTarget != null || editingTarget != null) {
                        val isEdit = editingTarget != null
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isEdit) Icons.Filled.Edit else Icons.AutoMirrored.Filled.Reply,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isEdit) "Editing message" else "Replying to ${replyTarget?.senderName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = (editingTarget?.text ?: replyTarget?.text).orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = {
                                onSetReply(null)
                                onSetEdit(null)
                                draft = ""
                            }) {
                                Icon(Icons.Filled.Close, contentDescription = "Cancel")
                            }
                        }
                    }

                    // Recording strip OR normal composer
                    if (isRecording) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconButton(onClick = {
                                isRecording = false
                                stopAndReleaseRecorder()
                                activeAudioFile?.delete()
                            }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Discard voice note", tint = MaterialTheme.colorScheme.error)
                            }
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(
                                text = "Recording • ${JalChatUtils.formatDuration(recordSec)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            FloatingActionButton(
                                onClick = {
                                    val finalSec = recordSec.coerceAtLeast(1)
                                    isRecording = false
                                    stopAndReleaseRecorder()
                                    onSendMessage("Voice note (${JalChatUtils.formatDuration(finalSec)})", ChatMessageType.VOICE_NOTE, finalSec)
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                elevation = FloatingActionButtonDefaults.elevation(0.dp),
                                shape = CircleShape,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Filled.Stop, contentDescription = "Stop & send voice note")
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 4.dp, end = 4.dp)
                                ) {
                                    IconButton(
                                        onClick = { showAttachSheet = true },
                                        modifier = Modifier.testTag("jalchat_attach_button")
                                    ) {
                                        Icon(Icons.Filled.AttachFile, contentDescription = "Attach rich card")
                                    }
                                    androidx.compose.foundation.text.BasicTextField(
                                        value = draft,
                                        onValueChange = { if (it.length <= 1000) draft = it },
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        maxLines = 4,
                                        decorationBox = { inner ->
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 12.dp, horizontal = 4.dp)
                                            ) {
                                                if (draft.isEmpty()) {
                                                    Text(
                                                        text = "Message",
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                inner()
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("jalchat_message_input")
                                    )
                                }
                            }

                            val hasText = draft.trim().isNotEmpty()
                            FloatingActionButton(
                                onClick = {
                                    if (hasText) {
                                        val msg = draft.trim()
                                        draft = ""
                                        onSendMessage(msg, ChatMessageType.TEXT, 0)
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) beginRecording()
                                        else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shape = CircleShape,
                                elevation = FloatingActionButtonDefaults.elevation(2.dp),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag(if (hasText) "jalchat_send_button" else "jalchat_mic_button")
                            ) {
                                Icon(
                                    imageVector = if (hasText) Icons.AutoMirrored.Filled.Send else Icons.Filled.Mic,
                                    contentDescription = if (hasText) "Send message" else "Record voice note"
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Subtle WhatsApp-like doodle wallpaper
            Image(
                painter = painterResource(R.drawable.img_chat_wallpaper_1798384662437),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.32f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.52f))
            )

            Column(modifier = Modifier.fillMaxSize()) {
                if (searchOpen) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search in this chat...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { searchOpen = false; searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close search")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                if (visibleMessages.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                        ) {
                            Text(
                                text = if (starredOnly) "No starred messages yet." else "Say hi or tap + to share a Water Report!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(visibleMessages, key = { _, m -> m.id }) { idx, msg ->
                            val prevDate = if (idx > 0) JalChatUtils.formatDateHeader(visibleMessages[idx - 1].createdAt) else null
                            val currDate = JalChatUtils.formatDateHeader(msg.createdAt)
                            if (currDate != prevDate) {
                                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
                                    ) {
                                        Text(
                                            text = currDate,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            MessageBubble(
                                msg = msg,
                                isMine = msg.senderId == currentUserId,
                                isGroup = room.isGroup,
                                isStarred = currentUserId in msg.starredBy,
                                otherMemberCount = (room.memberIds.size - 1).coerceAtLeast(1),
                                isReadByPeer = msg.readBy.size > 1,
                                onTap = { selectedMsg = msg }
                            )
                        }
                    }
                }
            }
        }
    }

    // Message Action Sheet (React, Reply, Copy, Star, Edit, Forward, Delete)
    selectedMsg?.let { msg ->
        val isMine = msg.senderId == currentUserId
        val isStarred = currentUserId in msg.starredBy
        ModalBottomSheet(onDismissRequest = { selectedMsg = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!msg.deletedForEveryone) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        JalChatUtils.QUICK_REACTIONS.forEach { emoji ->
                            IconButton(
                                onClick = {
                                    onToggleReaction(msg, emoji)
                                    selectedMsg = null
                                }
                            ) {
                                Text(emoji, style = MaterialTheme.typography.headlineSmall)
                            }
                        }
                    }
                    HorizontalDivider()
                    ActionRow(Icons.AutoMirrored.Filled.Reply, "Reply") {
                        onSetReply(msg)
                        selectedMsg = null
                    }
                    ActionRow(Icons.Filled.ContentCopy, "Copy Text") {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("JalChat", msg.text))
                        onToast("Copied!")
                        selectedMsg = null
                    }
                    ActionRow(
                        if (isStarred) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        if (isStarred) "Unstar Message" else "Star Message"
                    ) {
                        onToggleStar(msg)
                        selectedMsg = null
                    }
                    ActionRow(Icons.AutoMirrored.Filled.Forward, "Forward to Chat") {
                        forwardMsg = msg
                        selectedMsg = null
                    }
                    if (isMine && msg.msgType == ChatMessageType.TEXT.name) {
                        ActionRow(Icons.Filled.Edit, "Edit Message") {
                            onSetEdit(msg)
                            selectedMsg = null
                        }
                    }
                    if (isMine) {
                        ActionRow(Icons.Filled.Delete, "Delete for Everyone", destructive = true) {
                            onDeleteMessage(msg.id)
                            selectedMsg = null
                        }
                    }
                } else {
                    Text(
                        text = "This message was already deleted.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }

    // Attachment Sheet (Real rich cards!)
    if (showAttachSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Share in Chat", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                ActionRow(Icons.Filled.WaterDrop, "Today's Water Report ($todayWaterLiters L)") {
                    showAttachSheet = false
                    onSendMessage(
                        "Household Water Report • $todayWaterLiters L logged today on JalRaksha.",
                        ChatMessageType.WATER_REPORT,
                        0
                    )
                }
                ActionRow(Icons.Filled.LocationOn, "Share City Location ($currentCity)") {
                    showAttachSheet = false
                    onSendMessage("Shared location: $currentCity, India", ChatMessageType.LOCATION, 0)
                }
                ActionRow(Icons.Filled.Person, "Share Contact Card ($currentUserName)") {
                    showAttachSheet = false
                    onSendMessage("$currentUserName • JalRaksha Member", ChatMessageType.CONTACT, 0)
                }
                val topDeal = JalMartCatalog.products.first()
                ActionRow(Icons.Filled.ShoppingBag, "Share JalMart Deal (${topDeal.title.take(28)}...)") {
                    showAttachSheet = false
                    onSendMessage(
                        "${topDeal.title} • ₹${topDeal.priceInr} (${topDeal.discountPct}% OFF on JalMart)",
                        ChatMessageType.PRODUCT_CARD,
                        0
                    )
                }
            }
        }
    }

    // Forward Picker Sheet
    forwardMsg?.let { msg ->
        ModalBottomSheet(onDismissRequest = { forwardMsg = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Forward to...", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                allRooms.forEach { target ->
                    val label = JalChatUtils.resolveRoomDisplayName(target, currentUserId, directory)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onForwardMessage(target.id, msg)
                                forwardMsg = null
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Forward, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    // Group Info Sheet
    if (showGroupInfo && room.isGroup) {
        val isAdmin = currentUserId in room.adminIds
        var editedName by remember(room) { mutableStateOf(room.name) }
        var editedDesc by remember(room) { mutableStateOf(room.description) }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showGroupInfo = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Group Info", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (isAdmin) {
                    OutlinedTextField(
                        value = editedName,
                        onValueChange = { if (it.length <= 60) editedName = it },
                        label = { Text("Group Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editedDesc,
                        onValueChange = { if (it.length <= 200) editedDesc = it },
                        label = { Text("Description") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onUpdateGroup(editedName, editedDesc, room.memberIds) { showGroupInfo = false } },
                        enabled = editedName.trim().length >= 2,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Save Group Info") }
                } else {
                    Text(room.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (room.description.isNotBlank()) {
                        Text(room.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider()
                Text("Members (${room.memberIds.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                room.memberIds.forEach { uid ->
                    val name = if (uid == currentUserId) "You" else directory.firstOrNull { it.userId == uid }?.displayName ?: uid.take(10)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(name, style = MaterialTheme.typography.bodyMedium)
                        if (uid in room.adminIds) {
                            Text("Admin", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        showGroupInfo = false
                        onLeaveGroup()
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Exit Group", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    msg: ChatMessage,
    isMine: Boolean,
    isGroup: Boolean,
    isStarred: Boolean,
    otherMemberCount: Int,
    isReadByPeer: Boolean,
    onTap: () -> Unit
) {
    val msgType = ChatMessageType.fromRaw(msg.msgType)
    val bubbleColor = when {
        msg.deletedForEveryone -> MaterialTheme.colorScheme.surfaceContainerHigh
        isMine -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val bubbleShape = RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomStart = if (isMine) 16.dp else 4.dp,
        bottomEnd = if (isMine) 4.dp else 16.dp
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = bubbleShape,
            color = bubbleColor,
            tonalElevation = if (isMine) 1.dp else 2.dp,
            shadowElevation = 1.dp,
            modifier = Modifier
                .widthIn(max = 292.dp)
                .clickable(onClick = onTap)
                .testTag("jalchat_msg_${msg.id}")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isGroup && !isMine && !msg.deletedForEveryone) {
                    Text(
                        text = msg.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (msg.forwarded && !msg.deletedForEveryone) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            Icons.AutoMirrored.Filled.Forward,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Forwarded",
                            style = MaterialTheme.typography.labelSmall,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (msg.replyPreview.isNotBlank() && !msg.deletedForEveryone) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(26.dp)
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = msg.replyPreview,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Rich message header
                if (!msg.deletedForEveryone && msgType != ChatMessageType.TEXT) {
                    val icon = when (msgType) {
                        ChatMessageType.VOICE_NOTE -> Icons.Filled.GraphicEq
                        ChatMessageType.LOCATION -> Icons.Filled.LocationOn
                        ChatMessageType.CONTACT -> Icons.Filled.Person
                        ChatMessageType.WATER_REPORT -> Icons.Filled.WaterDrop
                        ChatMessageType.PRODUCT_CARD -> Icons.Filled.ShoppingBag
                        else -> Icons.Filled.Check
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (msgType == ChatMessageType.VOICE_NOTE) {
                                "${msgType.label} • ${JalChatUtils.formatDuration(msg.durationSec)}"
                            } else msgType.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = if (msg.deletedForEveryone) FontStyle.Italic else FontStyle.Normal,
                    color = if (msg.deletedForEveryone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isStarred) {
                        Icon(Icons.Filled.Star, contentDescription = "Starred", modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.tertiary)
                    }
                    if (msg.edited && !msg.deletedForEveryone) {
                        Text(
                            text = "Edited",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = JalChatUtils.formatTime(msg.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isMine && !msg.deletedForEveryone) {
                        Icon(
                            imageVector = if (isReadByPeer || otherMemberCount == 0) Icons.Filled.DoneAll else Icons.Filled.Check,
                            contentDescription = if (isReadByPeer) "Read" else "Sent",
                            tint = if (isReadByPeer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        if (msg.reactions.isNotEmpty()) {
            val grouped = msg.reactions.values.groupingBy { it }.eachCount()
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    grouped.forEach { (emoji, count) ->
                        Text(
                            text = if (count > 1) "$emoji $count" else emoji,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
}
