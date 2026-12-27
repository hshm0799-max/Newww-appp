package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.VideoMetadataSummary
import com.example.data.ViralKit
import com.example.ui.ViralAnalysisState
import com.example.ui.components.BannerArtwork
import com.example.ui.theme.DeepSlateTeal

private val STUDIO_LANGUAGES = listOf("Hinglish", "Hindi", "English", "Tamil", "Telugu", "Marathi")
private val STUDIO_GOALS = listOf("Max Reach", "New Subscribers", "Shares & Saves", "Community Impact")

@Composable
fun ViralStudioScreen(
    selectedVideo: VideoMetadataSummary?,
    analysisState: ViralAnalysisState,
    savedKits: List<ViralKit>,
    onVideoPicked: (Context, Uri, String) -> Unit,
    onClearVideo: () -> Unit,
    onAnalyze: (topicHint: String, language: String, goal: String) -> Unit,
    onOpenSavedKit: (ViralKit) -> Unit,
    onDeleteSavedKit: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var topicHint by remember { mutableStateOf("") }
    var selectedLanguage by remember { mutableStateOf(STUDIO_LANGUAGES.first()) }
    var selectedGoal by remember { mutableStateOf(STUDIO_GOALS.first()) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val fileName = resolveDisplayName(context, uri)
            onVideoPicked(context, uri, fileName)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Hero banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .aspectRatio(16f / 7.5f)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                BannerArtwork(
                    resId = R.drawable.img_viral_studio_banner_1798378272091,
                    contentDescription = "Viral Creator Studio banner",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(DeepSlateTeal.copy(alpha = 0.88f), Color.Transparent)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                ) {
                    Text(
                        text = "Viral Creator Studio",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Pick 1 video → get YouTube, Instagram & Facebook viral launch kits.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
            }
        }

        // Video picker + brief composer card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "1. Upload / Select One Video",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (selectedVideo == null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                                .testTag("pick_video_button")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 22.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.VideoLibrary,
                                            contentDescription = "Select video",
                                            tint = Color.White
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Tap to Pick Video from Gallery",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Uses secure Android Photo Picker (no storage permission needed)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Video selected",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = selectedVideo.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val orient = if (selectedVideo.isVertical) "Vertical 9:16" else "Landscape 16:9"
                                        Text(
                                            text = "${selectedVideo.durationSec}s • ${selectedVideo.width}×${selectedVideo.height} • $orient",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = onClearVideo,
                                        modifier = Modifier.testTag("clear_video_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove selected video"
                                        )
                                    }
                                }
                                if (selectedVideo.previewFrames.isNotEmpty()) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        selectedVideo.previewFrames.forEachIndexed { idx, frame ->
                                            Image(
                                                bitmap = frame.asImageBitmap(),
                                                contentDescription = "Video key frame ${idx + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(74.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = topicHint,
                        onValueChange = { topicHint = it.take(300) },
                        label = { Text("Topic / Extra Context (optional with video)") },
                        placeholder = { Text("e.g., Water-saving hack, street food vlog, tech review...") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("viral_topic_input")
                    )

                    Text(
                        text = "Language / Style",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        STUDIO_LANGUAGES.forEach { lang ->
                            FilterChip(
                                selected = selectedLanguage == lang,
                                onClick = { selectedLanguage = lang },
                                label = { Text(lang) }
                            )
                        }
                    }

                    Text(
                        text = "Campaign Goal",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        STUDIO_GOALS.forEach { goal ->
                            FilterChip(
                                selected = selectedGoal == goal,
                                onClick = { selectedGoal = goal },
                                label = { Text(goal) }
                            )
                        }
                    }

                    val isLoading = analysisState is ViralAnalysisState.Loading
                    Button(
                        onClick = { onAnalyze(topicHint, selectedLanguage, selectedGoal) },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("generate_viral_kit_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Analyzing Video for 3 Platforms...")
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate Viral Strategy")
                        }
                    }

                    Text(
                        text = "Note: Direct background auto-posting requires official YouTube/Meta app review & OAuth tokens. JalRaksha analyzes your video frames and opens each app's native share sheet with your copy ready.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Analysis output section
        when (analysisState) {
            is ViralAnalysisState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                    ) {
                        Text(
                            text = analysisState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            is ViralAnalysisState.Success -> {
                item {
                    ViralKitResultCard(
                        kit = analysisState.kit,
                        videoUri = selectedVideo?.uri,
                        context = context,
                        modifier = Modifier.widthIn(max = 680.dp)
                    )
                }
            }

            else -> Unit
        }

        // Saved viral kits history
        if (savedKits.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Saved Viral Kits (${savedKits.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            items(savedKits.take(15), key = { it.id.ifBlank { it.viralTopic + it.hashCode() } }) { kit ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenSavedKit(kit) }
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${kit.viralScore}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = kit.viralTopic,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${kit.videoName} • ${kit.language}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onDeleteSavedKit(kit.id) },
                            modifier = Modifier.testTag("delete_kit_${kit.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete saved viral kit",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViralKitResultCard(
    kit: ViralKit,
    videoUri: Uri?,
    context: Context,
    modifier: Modifier = Modifier
) {
    var platformTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("YouTube", "Instagram", "Facebook")

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = kit.viralTopic,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    if (kit.contentSummary.isNotBlank()) {
                        Text(
                            text = kit.contentSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${kit.viralScore}/100",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Viral Score",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            TabRow(selectedTabIndex = platformTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = platformTab == idx,
                        onClick = { platformTab = idx },
                        text = { Text(title) },
                        modifier = Modifier.testTag("viral_platform_tab_${title.lowercase()}")
                    )
                }
            }

            when (platformTab) {
                0 -> PlatformSection(
                    bestTime = kit.ytBestTime,
                    blocks = listOf(
                        "Best SEO Title" to kit.ytTitle,
                        "A/B Alternate Title" to kit.ytAltTitle,
                        "3-Second Hook" to kit.ytHook,
                        "Description" to kit.ytDescription,
                        "Hashtags & Tags" to kit.ytHashtags,
                        "Reach & Retention Strategy" to kit.ytStrategy
                    ),
                    shareText = "${kit.ytTitle}\n\n${kit.ytDescription}\n\n${kit.ytHashtags}",
                    videoUri = videoUri,
                    targetPackage = "com.google.android.youtube",
                    platformLabel = "YouTube",
                    context = context
                )

                1 -> PlatformSection(
                    bestTime = kit.igBestTime,
                    blocks = listOf(
                        "Opening Hook" to kit.igHook,
                        "Reels Caption" to kit.igCaption,
                        "Viral Hashtags" to kit.igHashtags,
                        "Cover Frame Tip" to kit.igCoverTip,
                        "Algorithm Strategy" to kit.igStrategy
                    ),
                    shareText = "${kit.igHook}\n\n${kit.igCaption}\n\n${kit.igHashtags}",
                    videoUri = videoUri,
                    targetPackage = "com.instagram.android",
                    platformLabel = "Instagram",
                    context = context
                )

                else -> PlatformSection(
                    bestTime = kit.fbBestTime,
                    blocks = listOf(
                        "Page Headline" to kit.fbHeadline,
                        "Post Copy" to kit.fbPost,
                        "Hashtags" to kit.fbHashtags,
                        "Reach & Share Strategy" to kit.fbStrategy
                    ),
                    shareText = "${kit.fbHeadline}\n\n${kit.fbPost}\n\n${kit.fbHashtags}",
                    videoUri = videoUri,
                    targetPackage = "com.facebook.katana",
                    platformLabel = "Facebook",
                    context = context
                )
            }

            if (kit.growthChecklist.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Pre-Upload Viral Checklist",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = kit.growthChecklist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlatformSection(
    bestTime: String,
    blocks: List<Pair<String, String>>,
    shareText: String,
    videoUri: Uri?,
    targetPackage: String,
    platformLabel: String,
    context: Context
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (bestTime.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = "Best posting time",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Best Time: $bestTime",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        blocks.filter { it.second.isNotBlank() }.forEach { (label, content) ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 10.dp, end = 4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = { copyToClipboard(context, label, content) }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy $label",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = content,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { copyToClipboard(context, "$platformLabel Kit", shareText) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("copy_kit_${platformLabel.lowercase()}")
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy All")
            }
            Button(
                onClick = {
                    copyToClipboard(context, "$platformLabel Caption", shareText, showToast = false)
                    shareToPlatform(context, videoUri, shareText, targetPackage, platformLabel)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("share_to_${platformLabel.lowercase()}")
            ) {
                Icon(
                    imageVector = if (videoUri != null) Icons.Filled.PlayArrow else Icons.Filled.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share to $platformLabel", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun copyToClipboard(
    context: Context,
    label: String,
    text: String,
    showToast: Boolean = true
) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    if (showToast) {
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }
}

private fun shareToPlatform(
    context: Context,
    videoUri: Uri?,
    caption: String,
    targetPackage: String,
    platformLabel: String
) {
    val baseIntent = Intent(Intent.ACTION_SEND).apply {
        if (videoUri != null) {
            type = "video/*"
            putExtra(Intent.EXTRA_STREAM, videoUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            type = "text/plain"
        }
        putExtra(Intent.EXTRA_TEXT, caption)
    }

    val targeted = Intent(baseIntent).apply {
        setPackage(targetPackage)
    }
    try {
        if (targeted.resolveActivity(context.packageManager) != null) {
            Toast.makeText(context, "Caption copied! Opening $platformLabel...", Toast.LENGTH_SHORT).show()
            context.startActivity(targeted)
        } else {
            Toast.makeText(context, "Caption copied! Choose an app to share.", Toast.LENGTH_SHORT).show()
            context.startActivity(Intent.createChooser(baseIntent, "Share to $platformLabel"))
        }
    } catch (_: Exception) {
        context.startActivity(Intent.createChooser(baseIntent, "Share to $platformLabel"))
    }
}

private fun resolveDisplayName(context: Context, uri: Uri): String {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            } ?: "Selected Video"
    } catch (_: Exception) {
        "Selected Video"
    }
}
