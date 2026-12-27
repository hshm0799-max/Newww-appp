package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.ChannelSubscription
import com.example.data.JalTubeCatalog
import com.example.data.VideoComment
import com.example.data.VideoInteraction
import com.example.data.VideoPlaylist
import com.example.data.VideoPost
import com.example.data.VideoReaction
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JalTubeWatchScreen(
    video: VideoPost,
    localUri: Uri?,
    isCloudBacked: Boolean,
    currentUserId: String,
    currentUserName: String,
    interaction: VideoInteraction?,
    subscription: ChannelSubscription?,
    comments: List<VideoComment>,
    playlists: List<VideoPlaylist>,
    upNext: List<VideoPost>,
    onBack: () -> Unit,
    onToggleReaction: (VideoReaction) -> Unit,
    onToggleWatchLater: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onToggleBell: (Boolean) -> Unit,
    onPostComment: (String, () -> Unit) -> Unit,
    onDeleteComment: (String) -> Unit,
    onDeleteVideo: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onToggleInPlaylist: (VideoPlaylist) -> Unit,
    onOpenVideo: (VideoPost) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val reaction = VideoReaction.fromRaw(interaction?.reaction)
    val isSub = subscription != null
    val isOwner = video.ownerId == currentUserId && isCloudBacked

    var isPlaying by remember(video.id) { mutableStateOf(true) }
    var elapsedSec by remember(video.id) { mutableIntStateOf(0) }
    var speedIndex by remember { mutableIntStateOf(1) }
    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    var showCaptions by remember { mutableStateOf(true) }
    var expandedPlayer by remember { mutableStateOf(false) }
    var expandDescription by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    var showPlaylistSheet by remember { mutableStateOf(false) }

    val duration = video.durationSec.coerceAtLeast(1)

    LaunchedEffect(video.id, isPlaying, speedIndex, localUri) {
        if (localUri == null && isPlaying) {
            val stepMs = (1000f / speeds[speedIndex]).toLong().coerceAtLeast(250L)
            while (isPlaying && elapsedSec < duration) {
                delay(stepMs)
                elapsedSec = (elapsedSec + 1).coerceAtMost(duration)
            }
            if (elapsedSec >= duration) isPlaying = false
        }
    }

    val chapters = remember(video.id) { JalTubeCatalog.chaptersFor(video) }
    val activeChapter = chapters.lastOrNull { elapsedSec >= it.startSec } ?: chapters.first()

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            // Player viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (expandedPlayer) 4f / 3.4f else 16f / 9f)
                    .background(Color.Black)
            ) {
                if (localUri != null) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(localUri)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    start()
                                }
                            }
                        },
                        update = { view ->
                            if (isPlaying && !view.isPlaying) view.start()
                            else if (!isPlaying && view.isPlaying) view.pause()
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val transition = rememberInfiniteTransition(label = "playerMotion")
                    val scale by transition.animateFloat(
                        initialValue = 1.0f,
                        targetValue = if (isPlaying) 1.08f else 1.0f,
                        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
                        label = "scale"
                    )
                    Image(
                        painter = painterResource(JalTubeCatalog.thumbnailResForKey(video.thumbnailKey)),
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { scaleX = scale; scaleY = scale }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.4f), Color.Transparent, Color.Black.copy(alpha = 0.7f))
                                )
                            )
                    )
                }

                // Back overlay button
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp).testTag("watch_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to feed", tint = Color.White)
                }

                // Center play / pause / seek controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { elapsedSec = (elapsedSec - 10).coerceAtLeast(0) }) {
                        Icon(Icons.Filled.Replay10, contentDescription = "Rewind 10s", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier.size(54.dp).clip(CircleShape).clickable { isPlaying = !isPlaying }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    IconButton(onClick = { elapsedSec = (elapsedSec + 10).coerceAtMost(duration) }) {
                        Icon(Icons.Filled.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }

                // Captions pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = showCaptions && localUri == null,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 52.dp, start = 16.dp, end = 16.dp)
                ) {
                    Surface(shape = RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.72f)) {
                        Text(
                            text = "${activeChapter.label} — ${video.channelName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // Bottom scrubber bar & quick toggles
                Column(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 10.dp)) {
                    if (localUri == null) {
                        Slider(
                            value = elapsedSec.toFloat(),
                            onValueChange = { elapsedSec = it.toInt() },
                            valueRange = 0f..duration.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.error,
                                activeTrackColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.height(22.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${JalTubeCatalog.formatDuration(elapsedSec)} / ${JalTubeCatalog.formatDuration(duration)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${speeds[speedIndex]}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { speedIndex = (speedIndex + 1) % speeds.size }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                            IconButton(onClick = { showCaptions = !showCaptions }) {
                                Icon(
                                    Icons.Filled.ClosedCaption,
                                    contentDescription = "Toggle captions",
                                    tint = if (showCaptions) MaterialTheme.colorScheme.secondary else Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = { expandedPlayer = !expandedPlayer }) {
                                Icon(
                                    if (expandedPlayer) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                    contentDescription = "Toggle player size",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Scrollable metadata, actions, comments preview, and Up Next
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { expandDescription = !expandDescription }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${JalTubeCatalog.formatCount(video.viewsCount + if (!isCloudBacked) 1 else 0)} views • ${activeChapter.label} • ${if (expandDescription) "Hide details" else "more"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clickable { expandDescription = !expandDescription }
                        )
                        AnimatedVisibility(visible = expandDescription) {
                            Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(video.description.ifBlank { "No description provided." }, style = MaterialTheme.typography.bodySmall)
                                Text(video.tags, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    chapters.forEach { ch ->
                                        FilterChip(
                                            selected = activeChapter == ch,
                                            onClick = { elapsedSec = ch.startSec; isPlaying = true },
                                            label = { Text("${JalTubeCatalog.formatDuration(ch.startSec)} ${ch.label}") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Channel & Subscribe bar
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(video.channelName.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(video.channelName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Verified Eco Creator", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isSub) {
                            IconButton(onClick = { onToggleBell(!subscription.notificationsOn) }) {
                                Icon(
                                    if (subscription.notificationsOn) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                                    contentDescription = "Toggle notifications",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Button(
                            onClick = onToggleSubscribe,
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSub) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.onBackground,
                                contentColor = if (isSub) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.background
                            ),
                            modifier = Modifier.height(48.dp).testTag("watch_subscribe_button")
                        ) {
                            Text(if (isSub) "Subscribed" else "Subscribe", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Horizontal YouTube action pills
                item {
                    val displayLikes = video.likesCount + if (reaction == VideoReaction.LIKE && !isCloudBacked) 1 else 0
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = reaction == VideoReaction.LIKE,
                            onClick = { onToggleReaction(VideoReaction.LIKE) },
                            leadingIcon = { Icon(Icons.Filled.ThumbUp, contentDescription = "Like", modifier = Modifier.size(16.dp)) },
                            label = { Text(JalTubeCatalog.formatCount(displayLikes)) },
                            modifier = Modifier.testTag("watch_like_button")
                        )
                        FilterChip(
                            selected = reaction == VideoReaction.DISLIKE,
                            onClick = { onToggleReaction(VideoReaction.DISLIKE) },
                            leadingIcon = { Icon(Icons.Filled.ThumbDown, contentDescription = "Dislike", modifier = Modifier.size(16.dp)) },
                            label = { Text("Dislike") }
                        )
                        FilterChip(
                            selected = interaction?.savedWatchLater == true,
                            onClick = onToggleWatchLater,
                            leadingIcon = {
                                Icon(
                                    if (interaction?.savedWatchLater == true) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    contentDescription = "Watch later",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(if (interaction?.savedWatchLater == true) "Saved" else "Watch Later") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { showPlaylistSheet = true },
                            leadingIcon = { Icon(Icons.Filled.PlaylistAdd, contentDescription = "Save to playlist", modifier = Modifier.size(16.dp)) },
                            label = { Text("Playlist") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Watch \"${video.title}\" on JalTube!\n${video.tags}")
                                }
                                context.startActivity(Intent.createChooser(send, "Share video"))
                            },
                            leadingIcon = { Icon(Icons.Filled.Share, contentDescription = "Share", modifier = Modifier.size(16.dp)) },
                            label = { Text("Share") }
                        )
                        if (isOwner) {
                            FilterChip(
                                selected = false,
                                onClick = onDeleteVideo,
                                leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete video", modifier = Modifier.size(16.dp)) },
                                label = { Text("Delete") }
                            )
                        }
                    }
                }

                // Comments preview card
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showCommentsSheet = true }
                            .testTag("watch_comments_card")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.AutoMirrored.Filled.Comment, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Comments ${comments.size}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = comments.firstOrNull()?.let { "${it.authorName}: ${it.text}" }
                                    ?: "Be the first to share a tip or question!",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Up Next shelf
                item {
                    Text("Up Next", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                items(upNext.filterNot { it.id == video.id }.take(8), key = { it.id }) { nextVid ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenVideo(nextVid) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(width = 132.dp, height = 74.dp).clip(RoundedCornerShape(10.dp))) {
                            Image(
                                painter = painterResource(JalTubeCatalog.thumbnailResForKey(nextVid.thumbnailKey)),
                                contentDescription = nextVid.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.78f),
                                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                            ) {
                                Text(
                                    text = JalTubeCatalog.formatDuration(nextVid.durationSec),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(nextVid.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${nextVid.channelName} • ${JalTubeCatalog.formatCount(nextVid.viewsCount)} views",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCommentsSheet) {
        CommentsSheet(
            comments = comments,
            currentUserId = currentUserId,
            currentUserName = currentUserName,
            onPost = onPostComment,
            onDelete = onDeleteComment,
            onDismiss = { showCommentsSheet = false }
        )
    }

    if (showPlaylistSheet) {
        PlaylistPickerSheet(
            videoId = video.id,
            playlists = playlists,
            onCreate = onCreatePlaylist,
            onToggle = onToggleInPlaylist,
            onDismiss = { showPlaylistSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommentsSheet(
    comments: List<VideoComment>,
    currentUserId: String,
    currentUserName: String,
    onPost: (String, () -> Unit) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text("Comments (${comments.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(500) },
                    placeholder = { Text("Comment as $currentUserName...") },
                    maxLines = 3,
                    modifier = Modifier.weight(1f).testTag("watch_comment_input")
                )
                IconButton(
                    onClick = { onPost(draft) { draft = "" } },
                    modifier = Modifier.testTag("watch_comment_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Post comment", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier.height(300.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(comments, key = { it.id }) { comment ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(34.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(comment.authorName.take(1).uppercase(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(comment.authorName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(comment.text, style = MaterialTheme.typography.bodySmall)
                        }
                        if (comment.authorId == currentUserId) {
                            IconButton(onClick = { onDelete(comment.id) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete comment", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistPickerSheet(
    videoId: String,
    playlists: List<VideoPlaylist>,
    onCreate: (String) -> Unit,
    onToggle: (VideoPlaylist) -> Unit,
    onDismiss: () -> Unit
) {
    var newTitle by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Save to Playlist", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it.take(60) },
                    label = { Text("New playlist name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { onCreate(newTitle); newTitle = "" }, modifier = Modifier.height(48.dp)) {
                    Text("Create")
                }
            }
            playlists.forEach { pl ->
                val checked = videoId in pl.videoIds
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onToggle(pl) }.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = checked, onCheckedChange = { onToggle(pl) })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${pl.title} (${pl.videoIds.size})", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
