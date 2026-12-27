package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.JalTubeCatalog
import com.example.data.VideoCategory
import com.example.data.VideoPost
import com.example.data.VideoReaction
import com.example.security.SecurityGuard
import com.example.ui.JalTubeViewModel
import com.example.ui.UiState
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

enum class JalTubeTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    SHORTS("Shorts", Icons.Filled.SmartDisplay),
    SUBSCRIPTIONS("Subs", Icons.Filled.Subscriptions),
    LIBRARY("You", Icons.Filled.VideoLibrary)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JalTubeScreen(
    viewModel: JalTubeViewModel,
    defaultChannelName: String,
    initialTab: JalTubeTab = JalTubeTab.HOME,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activeVideoId by viewModel.activeVideoId.collectAsStateWithLifecycle()
    val activeComments by viewModel.activeComments.collectAsStateWithLifecycle()
    val pickedUpload by viewModel.pickedUpload.collectAsStateWithLifecycle()
    val localVideoUris by viewModel.localVideoUris.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var currentTab by remember(initialTab) { mutableStateOf(initialTab) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<VideoCategory?>(null) }
    var showUploadSheet by remember { mutableStateOf(false) }
    var libraryFilter by remember { mutableStateOf("HISTORY") }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { snackbarHostState.showSnackbar(it) }
    }

    val snap = (state as? UiState.Success)?.data
    val activeVideo = snap?.videos?.firstOrNull { it.id == activeVideoId }

    if (activeVideo != null && snap != null) {
        val isCloud = activeVideo.id in snap.cloudVideoIds
        JalTubeWatchScreen(
            video = activeVideo,
            localUri = localVideoUris[activeVideo.id],
            isCloudBacked = isCloud,
            currentUserId = viewModel.currentUserId,
            currentUserName = defaultChannelName,
            interaction = snap.interactions[activeVideo.id],
            subscription = snap.subscriptions[activeVideo.channelId],
            comments = activeComments,
            playlists = snap.playlists,
            upNext = snap.videos,
            onBack = { viewModel.closeVideo() },
            onToggleReaction = { viewModel.toggleLikeDislike(activeVideo, it, isCloud) },
            onToggleWatchLater = { viewModel.toggleWatchLater(activeVideo) },
            onToggleSubscribe = {
                viewModel.toggleSubscribe(
                    activeVideo.channelId,
                    activeVideo.channelName,
                    snap.subscriptions.containsKey(activeVideo.channelId)
                )
            },
            onToggleBell = { viewModel.toggleBell(activeVideo.channelId, it) },
            onPostComment = { text, onOk -> viewModel.postComment(activeVideo, defaultChannelName, text, isCloud, onOk) },
            onDeleteComment = { viewModel.deleteComment(activeVideo.id, it, isCloud) },
            onDeleteVideo = { viewModel.deleteVideo(activeVideo) { viewModel.closeVideo() } },
            onCreatePlaylist = { viewModel.createPlaylist(it, activeVideo.id) },
            onToggleInPlaylist = { viewModel.toggleInPlaylist(it, activeVideo.id) },
            onOpenVideo = { next -> viewModel.openVideo(next, next.id in snap.cloudVideoIds) }
        )
        return
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.error, modifier = Modifier.size(width = 30.dp, height = 22.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text("JalTube", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("jaltube_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" },
                        modifier = Modifier.testTag("jaltube_search_toggle")
                    ) {
                        Icon(if (searchOpen) Icons.Filled.Close else Icons.Filled.Search, contentDescription = "Search videos")
                    }
                    IconButton(
                        onClick = { showUploadSheet = true },
                        modifier = Modifier.testTag("jaltube_upload_button")
                    ) {
                        Icon(Icons.Filled.AddCircleOutline, contentDescription = "Upload video")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                JalTubeTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("jaltube_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        when (val s = state) {
            is UiState.Loading -> Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(innerPadding).padding(24.dp), contentAlignment = Alignment.Center) {
                Text(s.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val data = s.data
                Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    AnimatedVisibility(visible = searchOpen) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = SecurityGuard.sanitizeSearchQuery(it) },
                            placeholder = { Text("Search JalTube videos, hotels, water hacks...") },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).testTag("jaltube_search_input")
                        )
                    }

                    when (currentTab) {
                        JalTubeTab.HOME -> {
                            val longVideos = remember(data.videos, selectedCategory, searchQuery) {
                                JalTubeCatalog.filterVideos(data.videos, selectedCategory, searchQuery, shortsOnly = false)
                            }
                            val shortsList = remember(data.videos, searchQuery) {
                                JalTubeCatalog.filterVideos(data.videos, null, searchQuery, shortsOnly = true)
                            }
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("All") })
                                        VideoCategory.entries.filter { it != VideoCategory.SHORTS }.forEach { cat ->
                                            FilterChip(
                                                selected = selectedCategory == cat,
                                                onClick = { selectedCategory = cat },
                                                label = { Text(cat.label) }
                                            )
                                        }
                                    }
                                }
                                items(longVideos, key = { it.id }) { video ->
                                    YouTubeVideoCard(
                                        video = video,
                                        isSaved = data.interactions[video.id]?.savedWatchLater == true,
                                        onOpen = { viewModel.openVideo(video, video.id in data.cloudVideoIds) },
                                        onToggleSave = { viewModel.toggleWatchLater(video) }
                                    )
                                }
                                if (shortsList.isNotEmpty()) {
                                    item {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Icon(Icons.Filled.SmartDisplay, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                                    Text("Shorts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                }
                                                Text(
                                                    "View all",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { currentTab = JalTubeTab.SHORTS }.padding(8.dp)
                                                )
                                            }
                                            LazyRow(
                                                contentPadding = PaddingValues(horizontal = 16.dp),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                items(shortsList, key = { it.id }) { sh ->
                                                    ShortShelfCard(sh) { currentTab = JalTubeTab.SHORTS }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        JalTubeTab.SHORTS -> {
                            JalTubeShortsPager(
                                shorts = data.videos.filter { it.isShort },
                                interactions = data.interactions,
                                subscriptions = data.subscriptions,
                                cloudVideoIds = data.cloudVideoIds,
                                onToggleReaction = { v, r, c -> viewModel.toggleLikeDislike(v, r, c) },
                                onToggleWatchLater = { viewModel.toggleWatchLater(it) },
                                onToggleSubscribe = { cid, cname, sub -> viewModel.toggleSubscribe(cid, cname, sub) },
                                onOpenFullWatch = { v -> viewModel.openVideo(v, v.id in data.cloudVideoIds) }
                            )
                        }

                        JalTubeTab.SUBSCRIPTIONS -> {
                            val subList = data.subscriptions.values.toList()
                            val subVideos = data.videos.filter { data.subscriptions.containsKey(it.channelId) }
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                if (subList.isEmpty()) {
                                    item {
                                        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                                            Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(Icons.Filled.Subscriptions, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text("No Subscriptions Yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                Text("Open any video or Short and tap Subscribe to follow eco creators.", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                } else {
                                    item {
                                        Text("Subscribed Channels (${subList.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                    items(subList, key = { it.channelId }) { sub ->
                                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp)) {
                                                    Box(contentAlignment = Alignment.Center) { Text(sub.channelName.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold) }
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Text(sub.channelName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                                IconButton(onClick = { viewModel.toggleBell(sub.channelId, !sub.notificationsOn) }) {
                                                    Icon(if (sub.notificationsOn) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff, contentDescription = "Toggle bell")
                                                }
                                            }
                                        }
                                    }
                                    items(subVideos, key = { "sub_${it.id}" }) { vid ->
                                        YouTubeVideoCard(
                                            video = vid,
                                            isSaved = data.interactions[vid.id]?.savedWatchLater == true,
                                            onOpen = { viewModel.openVideo(vid, vid.id in data.cloudVideoIds) },
                                            onToggleSave = { viewModel.toggleWatchLater(vid) }
                                        )
                                    }
                                }
                            }
                        }

                        JalTubeTab.LIBRARY -> {
                            val history = data.interactions.values.toList()
                            val liked = data.interactions.values.filter { VideoReaction.fromRaw(it.reaction) == VideoReaction.LIKE }
                            val watchLater = data.interactions.values.filter { it.savedWatchLater }
                            val myUploads = data.videos.filter { it.ownerId == viewModel.currentUserId && it.id in data.cloudVideoIds }
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                item {
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(selected = libraryFilter == "HISTORY", onClick = { libraryFilter = "HISTORY" }, leadingIcon = { Icon(Icons.Filled.History, null, Modifier.size(16.dp)) }, label = { Text("History (${history.size})") })
                                        FilterChip(selected = libraryFilter == "LATER", onClick = { libraryFilter = "LATER" }, leadingIcon = { Icon(Icons.Filled.Bookmark, null, Modifier.size(16.dp)) }, label = { Text("Later (${watchLater.size})") })
                                        FilterChip(selected = libraryFilter == "LIKED", onClick = { libraryFilter = "LIKED" }, leadingIcon = { Icon(Icons.Filled.ThumbUp, null, Modifier.size(16.dp)) }, label = { Text("Liked (${liked.size})") })
                                        FilterChip(selected = libraryFilter == "UPLOADS", onClick = { libraryFilter = "UPLOADS" }, leadingIcon = { Icon(Icons.Filled.PlaylistPlay, null, Modifier.size(16.dp)) }, label = { Text("My Videos (${myUploads.size})") })
                                    }
                                }
                                if (libraryFilter == "UPLOADS") {
                                    items(myUploads, key = { it.id }) { vid ->
                                        YouTubeVideoCard(
                                            video = vid,
                                            isSaved = data.interactions[vid.id]?.savedWatchLater == true,
                                            onOpen = { viewModel.openVideo(vid, true) },
                                            onToggleSave = { viewModel.toggleWatchLater(vid) }
                                        )
                                    }
                                } else {
                                    val list = when (libraryFilter) {
                                        "LATER" -> watchLater
                                        "LIKED" -> liked
                                        else -> history
                                    }
                                    if (list.isEmpty()) {
                                        item { Text("No videos here yet. Explore JalTube Home to start!", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                    } else {
                                        items(list, key = { it.videoId }) { inter ->
                                            val matched = data.videos.firstOrNull { it.id == inter.videoId }
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                tonalElevation = 1.dp,
                                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                                                    if (matched != null) viewModel.openVideo(matched, matched.id in data.cloudVideoIds)
                                                }
                                            ) {
                                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(inter.videoTitle.ifBlank { matched?.title ?: "Video" }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text(inter.channelName.ifBlank { matched?.channelName ?: "Creator" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (data.playlists.isNotEmpty()) {
                                    item { Text("My Playlists", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                                    items(data.playlists, key = { it.id }) { pl ->
                                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Filled.PlaylistPlay, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text("${pl.title} (${pl.videoIds.size} videos)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                                IconButton(onClick = { viewModel.deletePlaylist(pl.id) }) {
                                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete playlist", modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUploadSheet) {
        JalTubeUploadSheet(
            pickedUpload = pickedUpload,
            defaultChannelName = defaultChannelName,
            isBusy = isBusy,
            onVideoPicked = { ctx, uri, name -> viewModel.onVideoFilePicked(ctx, uri, name) },
            onClearVideo = { viewModel.clearPickedUpload() },
            onPublish = { ch, title, desc, cat, tags, isShort, thumbKey ->
                viewModel.publishVideo(ch, title, desc, cat, tags, isShort, thumbKey) {
                    showUploadSheet = false
                    currentTab = if (isShort) JalTubeTab.SHORTS else JalTubeTab.HOME
                }
            },
            onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            onDismiss = { showUploadSheet = false }
        )
    }
}

@Composable
private fun YouTubeVideoCard(
    video: VideoPost,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onToggleSave: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .clickable(onClick = onOpen)
            .testTag("jaltube_card_${video.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
            Image(
                painter = painterResource(JalTubeCatalog.thumbnailResForKey(video.thumbnailKey)),
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.8f),
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
            ) {
                Text(
                    text = JalTubeCatalog.formatDuration(video.durationSec),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 4.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(video.channelName.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(video.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${video.channelName} • ${JalTubeCatalog.formatCount(video.viewsCount)} views • ${VideoCategory.fromRaw(video.category).label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onToggleSave) {
                Icon(
                    if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    contentDescription = "Save to Watch Later",
                    tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ShortShelfCard(video: VideoPost, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(width = 142.dp, height = 230.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Image(
            painter = painterResource(JalTubeCatalog.thumbnailResForKey(video.thumbnailKey)),
            contentDescription = video.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))))
        )
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            Text(video.title, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${JalTubeCatalog.formatCount(video.viewsCount)} views", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
        }
    }
}
