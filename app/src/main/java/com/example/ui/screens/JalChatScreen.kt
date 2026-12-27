package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CallType
import com.example.data.ChatListFilter
import com.example.data.ChatRoom
import com.example.data.ChatRoomPrefs
import com.example.data.ChatStatus
import com.example.data.JalChatUtils
import com.example.ui.JalChatSnapshot
import com.example.ui.JalChatViewModel
import com.example.ui.UiState
import kotlinx.coroutines.launch

enum class JalChatTab(val label: String, val icon: ImageVector) {
    CHATS("Chats", Icons.Filled.Chat),
    UPDATES("Updates", Icons.Filled.RadioButtonChecked),
    CALLS("Calls", Icons.Filled.Call)
}

private data class ActiveCallState(
    val peerId: String,
    val peerName: String,
    val callType: CallType
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JalChatScreen(
    viewModel: JalChatViewModel,
    currentUserName: String,
    currentCity: String,
    todayWaterLiters: Int,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val activeRoomId by viewModel.activeRoomId.collectAsState()
    val activeMessages by viewModel.activeMessages.collectAsState()
    val replyTarget by viewModel.replyTarget.collectAsState()
    val editingTarget by viewModel.editingTarget.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()

    var currentTab by remember { mutableStateOf(JalChatTab.CHATS) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var listFilter by remember { mutableStateOf(ChatListFilter.ALL) }
    var showNewChatSheet by remember { mutableStateOf(false) }
    var showNewGroupSheet by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showPostStatusSheet by remember { mutableStateOf(false) }
    var viewingStatus by remember { mutableStateOf<ChatStatus?>(null) }
    var activeCall by remember { mutableStateOf<ActiveCallState?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.bootstrapProfile(currentUserName, currentCity)
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val snapshot = (uiState as? UiState.Success)?.data ?: JalChatSnapshot()

    // Active full-screen call overlay
    activeCall?.let { call ->
        ActiveCallOverlay(
            peerName = call.peerName,
            callType = call.callType,
            onEndAndLog = { durationSec ->
                viewModel.recordCall(call.peerId, call.peerName, call.callType, durationSec)
                activeCall = null
            }
        )
        return
    }

    // Active full-screen 24h status viewer
    viewingStatus?.let { st ->
        JalChatStatusViewer(
            status = st,
            isOwner = st.ownerId == viewModel.currentUserId,
            onClose = { viewingStatus = null },
            onDelete = {
                viewModel.deleteStatus(st.id)
                viewingStatus = null
            }
        )
        return
    }

    // Active chat room thread
    val activeRoom = activeRoomId?.let { id -> snapshot.rooms.firstOrNull { it.id == id } }
    if (activeRoom != null) {
        val displayTitle = JalChatUtils.resolveRoomDisplayName(activeRoom, viewModel.currentUserId, snapshot.directory)
        JalChatRoomScreen(
            room = activeRoom,
            roomDisplayName = displayTitle,
            messages = activeMessages,
            allRooms = snapshot.rooms,
            directory = snapshot.directory,
            currentUserId = viewModel.currentUserId,
            currentUserName = currentUserName.ifBlank { "JalRaksha User" },
            currentCity = currentCity,
            todayWaterLiters = todayWaterLiters,
            onBack = { viewModel.closeRoom() },
            replyTarget = replyTarget,
            editingTarget = editingTarget,
            onSetReply = { viewModel.setReplyTarget(it) },
            onSetEdit = { viewModel.setEditingTarget(it) },
            onSendMessage = { text, type, dur ->
                viewModel.sendOrEditMessage(
                    roomId = activeRoom.id,
                    senderName = currentUserName.ifBlank { "JalRaksha User" },
                    text = text,
                    msgType = type,
                    durationSec = dur
                )
            },
            onForwardMessage = { targetId, msg ->
                viewModel.forwardMessage(targetId, currentUserName.ifBlank { "JalRaksha User" }, msg)
            },
            onDeleteMessage = { viewModel.deleteMessageForEveryone(activeRoom.id, it) },
            onToggleReaction = { msg, emoji -> viewModel.toggleReaction(activeRoom.id, msg, emoji) },
            onToggleStar = { msg -> viewModel.toggleStar(activeRoom.id, msg) },
            onMarkRead = { msgs -> viewModel.markThreadRead(activeRoom.id, msgs) },
            onStartCall = { peerId, peerName, type -> activeCall = ActiveCallState(peerId, peerName, type) },
            onUpdateGroup = { name, desc, members, done ->
                viewModel.updateGroup(activeRoom, name, desc, members, done)
            },
            onLeaveGroup = { viewModel.leaveGroup(activeRoom) },
            onToast = { text -> scope.launch { snackbarHostState.showSnackbar(text) } }
        )
        return
    }

    BackHandler(onBack = onBack)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("jalchat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = "JalChat",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                },
                actions = {
                    if (currentTab == JalChatTab.CHATS) {
                        IconButton(
                            onClick = {
                                searchOpen = !searchOpen
                                if (!searchOpen) searchQuery = ""
                            },
                            modifier = Modifier.testTag("jalchat_search_toggle")
                        ) {
                            Icon(
                                imageVector = if (searchOpen) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = "Search chats"
                            )
                        }
                    }
                    IconButton(
                        onClick = { showNewGroupSheet = true },
                        modifier = Modifier.testTag("jalchat_new_group_action")
                    ) {
                        Icon(Icons.Filled.GroupAdd, contentDescription = "New group")
                    }
                    IconButton(
                        onClick = { showProfileSheet = true },
                        modifier = Modifier.testTag("jalchat_profile_action")
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = "Chat profile")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            when (currentTab) {
                JalChatTab.CHATS -> FloatingActionButton(
                    onClick = { showNewChatSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("jalchat_new_chat_fab")
                ) {
                    Icon(Icons.Filled.AddComment, contentDescription = "New chat")
                }
                JalChatTab.UPDATES -> FloatingActionButton(
                    onClick = { showPostStatusSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("jalchat_new_status_fab")
                ) {
                    Icon(Icons.Filled.RadioButtonChecked, contentDescription = "Post status")
                }
                JalChatTab.CALLS -> FloatingActionButton(
                    onClick = { showNewChatSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Filled.Call, contentDescription = "Start call")
                }
            }
        },
        bottomBar = {
            NavigationBar {
                JalChatTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("jalchat_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (uiState) {
                is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                is UiState.Error -> Column(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text((uiState as UiState.Error).message, color = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(onClick = onBack) { Text("Go Back") }
                }
                is UiState.Success -> {
                    when (currentTab) {
                        JalChatTab.CHATS -> JalChatListContent(
                            snapshot = snapshot,
                            currentUserId = viewModel.currentUserId,
                            searchOpen = searchOpen,
                            searchQuery = searchQuery,
                            listFilter = listFilter,
                            onSearchChange = { searchQuery = it },
                            onFilterChange = { listFilter = it },
                            onOpenRoom = { viewModel.openRoom(it) },
                            onTogglePin = { id, p -> viewModel.togglePin(id, p) },
                            onToggleMute = { id, p -> viewModel.toggleMute(id, p) },
                            onToggleArchive = { id, p -> viewModel.toggleArchive(id, p) },
                            onNewChat = { showNewChatSheet = true },
                            onNewGroup = { showNewGroupSheet = true }
                        )
                        JalChatTab.UPDATES -> JalChatUpdatesTab(
                            statuses = snapshot.statuses,
                            currentUserId = viewModel.currentUserId,
                            currentUserName = currentUserName.ifBlank { "JalRaksha User" },
                            onPostStatusClick = { showPostStatusSheet = true },
                            onViewStatus = { st ->
                                viewModel.markStatusViewed(st)
                                viewingStatus = st
                            }
                        )
                        JalChatTab.CALLS -> JalChatCallsTab(
                            calls = snapshot.calls,
                            onCallBack = { peerId, peerName, type ->
                                activeCall = ActiveCallState(peerId, peerName, type)
                            },
                            onDeleteCall = { viewModel.deleteCall(it) }
                        )
                    }
                }
            }
        }
    }

    // New Chat Directory Picker Sheet
    if (showNewChatSheet) {
        val peers = snapshot.directory.filterNot { it.userId == viewModel.currentUserId }
        ModalBottomSheet(onDismissRequest = { showNewChatSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Start New Chat", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedButton(
                    onClick = {
                        showNewChatSheet = false
                        showNewGroupSheet = true
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.Groups, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Create New Group")
                }
                HorizontalDivider()
                Text(
                    text = "Community Directory (${peers.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (peers.isEmpty()) {
                    Text(
                        text = "Other signed-in JalRaksha neighbors and hotel teams appear here automatically. You can also use Saved Notes (You) or create a Group anytime!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    peers.forEach { peer ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showNewChatSheet = false
                                    viewModel.startDirectChat(peer, currentUserName.ifBlank { "JalRaksha User" })
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        JalChatUtils.initials(peer.displayName),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(peer.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${peer.about} • ${peer.city}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // New Group Builder Sheet
    if (showNewGroupSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var groupName by remember { mutableStateOf("") }
        var groupDesc by remember { mutableStateOf("") }
        var selectedMembers by remember { mutableStateOf(emptySet<String>()) }
        val peers = snapshot.directory.filterNot { it.userId == viewModel.currentUserId }

        ModalBottomSheet(onDismissRequest = { showNewGroupSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("New Group Chat", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { if (it.length <= 60) groupName = it },
                    label = { Text("Group Name (e.g. Society Water Watch)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("jalchat_group_name_input")
                )
                OutlinedTextField(
                    value = groupDesc,
                    onValueChange = { if (it.length <= 200) groupDesc = it },
                    label = { Text("Description (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (peers.isNotEmpty()) {
                    Text("Add Members", style = MaterialTheme.typography.labelLarge)
                    peers.forEach { peer ->
                        val checked = peer.userId in selectedMembers
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedMembers = if (checked) selectedMembers - peer.userId else selectedMembers + peer.userId
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selectedMembers = if (it) selectedMembers + peer.userId else selectedMembers - peer.userId
                                }
                            )
                            Text(peer.displayName, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Button(
                    onClick = {
                        viewModel.createGroup(
                            name = groupName,
                            desc = groupDesc,
                            memberIds = selectedMembers.toList(),
                            creatorName = currentUserName.ifBlank { "JalRaksha User" },
                            onDone = { showNewGroupSheet = false }
                        )
                    },
                    enabled = groupName.trim().length >= 2 && !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("jalchat_create_group_button")
                ) {
                    Text("Create Group", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Chat Profile & About Settings Sheet
    if (showProfileSheet) {
        val myDir = snapshot.directory.firstOrNull { it.userId == viewModel.currentUserId }
        var editName by remember(myDir) { mutableStateOf(myDir?.displayName ?: currentUserName) }
        var editAbout by remember(myDir) { mutableStateOf(myDir?.about ?: "Hey there! Saving water with JalRaksha.") }
        var editCity by remember(myDir) { mutableStateOf(myDir?.city ?: currentCity) }
        var online by remember(myDir) { mutableStateOf(myDir?.isOnline ?: true) }
        ModalBottomSheet(onDismissRequest = { showProfileSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("JalChat Profile & Privacy", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = editName,
                    onValueChange = { if (it.length <= 50) editName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = editAbout,
                    onValueChange = { if (it.length <= 140) editAbout = it },
                    label = { Text("About / Bio") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = editCity,
                    onValueChange = { if (it.length <= 40) editCity = it },
                    label = { Text("City") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show Online Status", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = online, onCheckedChange = { online = it })
                }
                Button(
                    onClick = {
                        viewModel.updateProfile(editName, editAbout, editCity, online)
                        showProfileSheet = false
                    },
                    enabled = editName.trim().isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) { Text("Save Profile", fontWeight = FontWeight.Bold) }
            }
        }
    }

    // Post Status Sheet
    if (showPostStatusSheet) {
        PostStatusSheet(
            isBusy = isBusy,
            onDismiss = { showPostStatusSheet = false },
            onPost = { text, theme ->
                viewModel.postStatus(
                    ownerName = currentUserName.ifBlank { "JalRaksha User" },
                    text = text,
                    bgTheme = theme,
                    onPosted = { showPostStatusSheet = false }
                )
            }
        )
    }
}

@Composable
private fun JalChatListContent(
    snapshot: JalChatSnapshot,
    currentUserId: String,
    searchOpen: Boolean,
    searchQuery: String,
    listFilter: ChatListFilter,
    onSearchChange: (String) -> Unit,
    onFilterChange: (ChatListFilter) -> Unit,
    onOpenRoom: (String) -> Unit,
    onTogglePin: (String, ChatRoomPrefs?) -> Unit,
    onToggleMute: (String, ChatRoomPrefs?) -> Unit,
    onToggleArchive: (String, ChatRoomPrefs?) -> Unit,
    onNewChat: () -> Unit,
    onNewGroup: () -> Unit
) {
    val rooms = remember(snapshot.rooms, snapshot.prefsMap, searchQuery, listFilter) {
        JalChatUtils.sortAndFilterRooms(snapshot.rooms, snapshot.prefsMap, searchQuery, listFilter)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 88.dp)
    ) {
        if (searchOpen) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search chats, groups, or messages...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("jalchat_search_input")
                )
            }
        }

        // Filter chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChatListFilter.entries.forEach { f ->
                    FilterChip(
                        selected = listFilter == f,
                        onClick = { onFilterChange(f) },
                        label = { Text(f.label) },
                        modifier = Modifier.testTag("jalchat_filter_${f.name.lowercase()}")
                    )
                }
            }
        }

        // Community hero banner when starting out
        if (snapshot.rooms.size <= 1 && listFilter == ChatListFilter.ALL && searchQuery.isBlank()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Column {
                        Image(
                            painter = painterResource(R.drawable.img_jalchat_banner_1798384662379),
                            contentDescription = "JalChat community messaging",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Connect with Neighbors & Hotels", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "DMs, groups, voice notes, 24h statuses & water reports",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = onNewGroup) { Text("New Group") }
                        }
                    }
                }
            }
        }

        if (rooms.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (listFilter == ChatListFilter.ARCHIVED) "No archived chats" else "No matching chats",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Button(onClick = onNewChat) { Text("Start a Chat") }
                }
            }
        } else {
            items(rooms, key = { it.id }) { room ->
                val prefs = snapshot.prefsMap[room.id]
                val displayName = JalChatUtils.resolveRoomDisplayName(room, currentUserId, snapshot.directory)
                ChatRoomRow(
                    room = room,
                    displayName = displayName,
                    prefs = prefs,
                    currentUserId = currentUserId,
                    onClick = { onOpenRoom(room.id) },
                    onTogglePin = { onTogglePin(room.id, prefs) },
                    onToggleMute = { onToggleMute(room.id, prefs) },
                    onToggleArchive = { onToggleArchive(room.id, prefs) }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 78.dp, end = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )
            }
        }
    }
}

@Composable
private fun ChatRoomRow(
    room: ChatRoom,
    displayName: String,
    prefs: ChatRoomPrefs?,
    currentUserId: String,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleArchive: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val pinned = prefs?.pinned == true
    val muted = prefs?.muted == true
    val archived = prefs?.archived == true

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
            .testTag("jalchat_room_row_${room.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = if (room.isGroup) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(50.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (room.isGroup) {
                    Icon(Icons.Filled.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                } else {
                    Text(
                        text = JalChatUtils.initials(displayName),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = JalChatUtils.formatChatListTime(room.lastMessageAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (room.lastMessageSenderId == currentUserId) {
                    Icon(
                        imageVector = Icons.Filled.DoneAll,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = room.lastMessageText.ifBlank { "No messages yet" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (muted) {
                    Icon(Icons.Filled.NotificationsOff, contentDescription = "Muted", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                }
                if (pinned) {
                    Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                }
            }
        }

        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Chat actions", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(if (pinned) "Unpin Chat" else "Pin Chat") },
                    leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                    onClick = { menuOpen = false; onTogglePin() }
                )
                DropdownMenuItem(
                    text = { Text(if (muted) "Unmute" else "Mute") },
                    leadingIcon = { Icon(Icons.Filled.NotificationsOff, contentDescription = null) },
                    onClick = { menuOpen = false; onToggleMute() }
                )
                DropdownMenuItem(
                    text = { Text(if (archived) "Unarchive" else "Archive") },
                    leadingIcon = {
                        Icon(if (archived) Icons.Filled.Unarchive else Icons.Filled.Archive, contentDescription = null)
                    },
                    onClick = { menuOpen = false; onToggleArchive() }
                )
            }
        }
    }
}
