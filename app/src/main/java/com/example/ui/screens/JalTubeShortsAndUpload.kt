package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.ChannelSubscription
import com.example.data.JalTubeCatalog
import com.example.data.VideoCategory
import com.example.data.VideoInteraction
import com.example.data.VideoPost
import com.example.data.VideoReaction
import com.example.ui.PickedUploadVideo
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun JalTubeShortsPager(
    shorts: List<VideoPost>,
    interactions: Map<String, VideoInteraction>,
    subscriptions: Map<String, ChannelSubscription>,
    cloudVideoIds: Set<String>,
    onToggleReaction: (VideoPost, VideoReaction, Boolean) -> Unit,
    onToggleWatchLater: (VideoPost) -> Unit,
    onToggleSubscribe: (String, String, Boolean) -> Unit,
    onOpenFullWatch: (VideoPost) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    if (shorts.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "No Shorts yet. Tap + Upload to post your first vertical video!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp)
            )
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { shorts.size })
    VerticalPager(
        state = pagerState,
        modifier = modifier.fillMaxSize().background(Color.Black)
    ) { page ->
        val video = shorts[page]
        val interaction = interactions[video.id]
        val reaction = VideoReaction.fromRaw(interaction?.reaction)
        val isCloud = video.id in cloudVideoIds
        val isSub = subscriptions.containsKey(video.channelId)
        val displayLikes = (video.likesCount + if (reaction == VideoReaction.LIKE && !isCloud) 1 else 0)
        var showHeartBurst by remember { mutableStateOf(false) }

        LaunchedEffect(showHeartBurst) {
            if (showHeartBurst) {
                delay(650)
                showHeartBurst = false
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(video.id) {
                    detectTapGestures(
                        onDoubleTap = {
                            showHeartBurst = true
                            if (reaction != VideoReaction.LIKE) {
                                onToggleReaction(video, VideoReaction.LIKE, isCloud)
                            }
                        },
                        onTap = { onOpenFullWatch(video) }
                    )
                }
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
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Black.copy(alpha = 0.42f),
                                0.35f to Color.Transparent,
                                0.65f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
            )

            // Double-tap heart burst feedback
            AnimatedVisibility(
                visible = showHeartBurst,
                enter = scaleIn(animationSpec = spring(dampingRatio = 0.45f)),
                exit = scaleOut() + fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(96.dp)
                )
            }

            // Right side YouTube Shorts action rail
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp, bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShortActionButton(
                    icon = Icons.Filled.ThumbUp,
                    label = JalTubeCatalog.formatCount(displayLikes),
                    tint = if (reaction == VideoReaction.LIKE) MaterialTheme.colorScheme.secondary else Color.White,
                    onClick = { onToggleReaction(video, VideoReaction.LIKE, isCloud) }
                )
                ShortActionButton(
                    icon = Icons.Filled.ThumbDown,
                    label = "Dislike",
                    tint = if (reaction == VideoReaction.DISLIKE) MaterialTheme.colorScheme.error else Color.White,
                    onClick = { onToggleReaction(video, VideoReaction.DISLIKE, isCloud) }
                )
                ShortActionButton(
                    icon = Icons.AutoMirrored.Filled.Comment,
                    label = JalTubeCatalog.formatCount(video.commentsCount),
                    tint = Color.White,
                    onClick = { onOpenFullWatch(video) }
                )
                ShortActionButton(
                    icon = if (interaction?.savedWatchLater == true) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    label = if (interaction?.savedWatchLater == true) "Saved" else "Save",
                    tint = if (interaction?.savedWatchLater == true) MaterialTheme.colorScheme.secondary else Color.White,
                    onClick = { onToggleWatchLater(video) }
                )
                ShortActionButton(
                    icon = Icons.Filled.Share,
                    label = "Share",
                    tint = Color.White,
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Watch \"${video.title}\" on JalTube!\n${video.tags}")
                        }
                        context.startActivity(Intent.createChooser(send, "Share Short"))
                    }
                )
            }

            // Bottom-left creator & caption info
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, end = 88.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = video.channelName.take(1).uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = video.channelName,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Button(
                        onClick = { onToggleSubscribe(video.channelId, video.channelName, isSub) },
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSub) Color.White.copy(alpha = 0.25f) else Color.White,
                            contentColor = if (isSub) Color.White else Color.Black
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(if (isSub) "Subscribed" else "Subscribe", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${JalTubeCatalog.formatCount(video.viewsCount)} views • Tap to open player & comments",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }

            // Subtle play badge top-right
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.45f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text(
                        text = JalTubeCatalog.formatDuration(video.durationSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(28.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JalTubeUploadSheet(
    pickedUpload: PickedUploadVideo?,
    defaultChannelName: String,
    isBusy: Boolean,
    onVideoPicked: (android.content.Context, Uri, String) -> Unit,
    onClearVideo: () -> Unit,
    onPublish: (channelName: String, title: String, desc: String, cat: VideoCategory, tags: String, isShort: Boolean, thumbKey: String) -> Unit,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("#JalTube #SaveWater #EcoIndia") }
    var selectedCategory by remember { mutableStateOf(VideoCategory.WATER_SAVING) }
    var isShort by remember { mutableStateOf(false) }
    var selectedThumbKey by remember { mutableStateOf("thumb_ro") }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }

    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val name = queryFileName(context, uri)
            onVideoPicked(context, uri, name)
        }
    }

    val captureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        val uri = pendingUri
        if (success && uri != null) {
            onVideoPicked(context, uri, "jaltube_capture.mp4")
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Upload to JalTube", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("jaltube_pick_video_button")
                ) {
                    Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pick Video")
                }
                OutlinedButton(
                    onClick = {
                        try {
                            val dir = File(context.cacheDir, "reels").apply { mkdirs() }
                            val file = File(dir, "jaltube_${System.currentTimeMillis()}.mp4")
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            pendingUri = uri
                            captureLauncher.launch(uri)
                        } catch (_: ActivityNotFoundException) {
                            onMessage("No camera app found. Use Pick Video instead.")
                        } catch (_: Exception) {
                            onMessage("Could not open camera. Please use Pick Video.")
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("jaltube_record_video_button")
                ) {
                    Icon(Icons.Filled.VideoCall, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Record")
                }
            }

            if (pickedUpload != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (pickedUpload.thumbnail != null) {
                            Image(
                                bitmap = pickedUpload.thumbnail.asImageBitmap(),
                                contentDescription = "Selected video preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(width = 76.dp, height = 52.dp).clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pickedUpload.displayName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Duration: ${JalTubeCatalog.formatDuration(pickedUpload.durationSec)} • Ready to play", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = onClearVideo) { Icon(Icons.Filled.Close, contentDescription = "Remove video") }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120) },
                label = { Text("Video Title (min 3 chars)") },
                singleLine = true,
                supportingText = { Text("${title.length}/120") },
                modifier = Modifier.fillMaxWidth().testTag("jaltube_upload_title_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(1500) },
                label = { Text("Description") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("jaltube_upload_desc_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Publish as Short (Vertical)", style = MaterialTheme.typography.titleSmall)
                    Text("Appears in the swipeable Shorts feed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = isShort, onCheckedChange = { isShort = it })
            }

            if (!isShort) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VideoCategory.entries.filter { it != VideoCategory.SHORTS }.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            Text("Choose Cover Style", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                JalTubeCatalog.thumbnailKeys.forEach { (key, label) ->
                    val selected = selectedThumbKey == key
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedThumbKey = key }
                            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .padding(6.dp)
                    ) {
                        Image(
                            painter = painterResource(JalTubeCatalog.thumbnailResForKey(key)),
                            contentDescription = label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(width = 76.dp, height = 46.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }

            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it.take(200) },
                label = { Text("Tags / Hashtags") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onPublish(defaultChannelName, title, description, selectedCategory, tags, isShort, selectedThumbKey)
                },
                enabled = !isBusy && title.trim().length >= 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("jaltube_publish_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text("Publish Video")
                }
            }
        }
    }
}

private fun queryFileName(context: android.content.Context, uri: Uri): String =
    try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) ?: "video.mp4" else "video.mp4"
        } ?: "video.mp4"
    } catch (_: Exception) {
        "video.mp4"
    }
