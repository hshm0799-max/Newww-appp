package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LeakDetector
import com.example.data.ReelCategory
import com.example.data.ReelEntry
import com.example.data.RewardsCalculator
import com.example.ui.ReelsRewardsViewModel
import com.example.ui.UiState
import com.example.ui.theme.DeepSlateTeal
import com.example.ui.theme.MonsoonEmerald
import kotlinx.coroutines.launch
import java.io.File

enum class ReelsTab(val label: String, val icon: ImageVector) {
    REELS("Create Reel", Icons.Filled.Videocam),
    BOOK("Book & Discount", Icons.Filled.Hotel),
    WALLET("Points Wallet", Icons.Filled.AccountBalanceWallet)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReelsRewardsScreen(
    viewModel: ReelsRewardsViewModel,
    defaultGuestName: String,
    initialTab: ReelsTab = ReelsTab.REELS,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pickedVideo by viewModel.pickedVideo.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var reelTitle by remember { mutableStateOf("") }
    var reelCaption by remember { mutableStateOf("") }
    var reelCategory by remember { mutableStateOf(ReelCategory.WATER_SAVING) }
    var reelHashtags by remember { mutableStateOf(ReelCategory.WATER_SAVING.defaultHashtags) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    val pickVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val name = queryVideoName(context, uri)
            viewModel.onVideoCapturedOrPicked(context, uri, name)
        }
    }

    val recordVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        val uri = pendingCaptureUri
        if (success && uri != null) {
            viewModel.onVideoCapturedOrPicked(context, uri, "camera_reel_${System.currentTimeMillis() % 10000}.mp4")
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Reels & Booking Rewards",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Create videos • Earn points • Get hotel & dining discounts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("reels_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        when (val s = state) {
            is UiState.Loading -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }

            is UiState.Error -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(s.message, color = MaterialTheme.colorScheme.error)
            }

            is UiState.Success -> {
                val snap = s.data
                val previewPoints = RewardsCalculator.calculateReelPoints(
                    durationSec = pickedVideo?.durationSec ?: 15,
                    caption = reelCaption,
                    hashtags = reelHashtags
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Wallet Hero Banner
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(DeepSlateTeal, Color(0xFF0E6B7D))
                                        )
                                    )
                                    .padding(18.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = Color(0xFF7BE8B8), modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("REEL REWARD WALLET", style = MaterialTheme.typography.labelSmall, color = Color(0xFF7BE8B8), fontWeight = FontWeight.Bold)
                                        }
                                        Text(
                                            text = "${snap.wallet.balancePoints} Points",
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "Worth ${LeakDetector.formatInr(RewardsCalculator.pointsToRupees(snap.wallet.balancePoints))} OFF on Hotel & Table Booking",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.88f)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.White.copy(alpha = 0.16f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text("${snap.wallet.reelsCount}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                                            Text("Reels", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Tabs
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReelsTab.entries.forEach { tab ->
                                FilterChip(
                                    selected = activeTab == tab,
                                    onClick = { activeTab = tab },
                                    leadingIcon = { Icon(tab.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("reels_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }

                    when (activeTab) {
                        ReelsTab.REELS -> {
                            item {
                                Card(
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text("Make a Reel & Earn Up to 100 Points", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "Base +50 pts • 10–60s video bonus +25 pts • Caption & #hashtag bonus +25 pts. (10 pts = ₹5 OFF!)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        if (pickedVideo == null) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                                Button(
                                                    onClick = {
                                                        try {
                                                            val dir = File(context.cacheDir, "reels").apply { mkdirs() }
                                                            val file = File(dir, "reel_${System.currentTimeMillis()}.mp4")
                                                            val uri = FileProvider.getUriForFile(
                                                                context,
                                                                "${context.packageName}.fileprovider",
                                                                file
                                                            )
                                                            pendingCaptureUri = uri
                                                            recordVideoLauncher.launch(uri)
                                                        } catch (_: ActivityNotFoundException) {
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar("No camera app found — please use Pick Video.")
                                                            }
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier.weight(1f).height(50.dp).testTag("record_reel_button")
                                                ) {
                                                    Icon(Icons.Filled.VideoCall, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Record Reel")
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        pickVideoLauncher.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                                        )
                                                    },
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier.weight(1f).height(50.dp).testTag("pick_reel_video_button")
                                                ) {
                                                    Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Pick Video")
                                                }
                                            }
                                        } else {
                                            val video = pickedVideo!!
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(16f / 9f)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(DeepSlateTeal)
                                            ) {
                                                if (video.thumbnail != null) {
                                                    Image(
                                                        bitmap = video.thumbnail.asImageBitmap(),
                                                        contentDescription = "Selected reel preview",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                                                )
                                                IconButton(
                                                    onClick = { viewModel.clearPickedVideo() },
                                                    modifier = Modifier.align(Alignment.TopEnd)
                                                ) {
                                                    Icon(Icons.Filled.Close, contentDescription = "Remove video", tint = Color.White)
                                                }
                                                Row(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .fillMaxWidth()
                                                        .padding(12.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(video.displayName, style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                    Surface(shape = RoundedCornerShape(8.dp), color = MonsoonEmerald) {
                                                        Text("${video.durationSec}s", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                                    }
                                                }
                                            }
                                        }

                                        Text("Category", style = MaterialTheme.typography.labelMedium)
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ReelCategory.entries.forEach { cat ->
                                                FilterChip(
                                                    selected = reelCategory == cat,
                                                    onClick = {
                                                        reelCategory = cat
                                                        reelHashtags = cat.defaultHashtags
                                                    },
                                                    label = { Text(cat.label) }
                                                )
                                            }
                                        }

                                        OutlinedTextField(
                                            value = reelTitle,
                                            onValueChange = { reelTitle = it.take(100) },
                                            label = { Text("Reel Title") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth().testTag("reel_title_input")
                                        )

                                        OutlinedTextField(
                                            value = reelCaption,
                                            onValueChange = { reelCaption = it.take(300) },
                                            label = { Text("Caption (+25 bonus pts with hashtags)") },
                                            minLines = 2,
                                            modifier = Modifier.fillMaxWidth().testTag("reel_caption_input")
                                        )

                                        OutlinedTextField(
                                            value = reelHashtags,
                                            onValueChange = { reelHashtags = it.take(200) },
                                            label = { Text("Hashtags") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        Button(
                                            onClick = {
                                                viewModel.publishReel(reelTitle, reelCaption, reelCategory, reelHashtags)
                                                if (pickedVideo != null && reelTitle.isNotBlank()) {
                                                    reelTitle = ""
                                                    reelCaption = ""
                                                }
                                            },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("publish_reel_button")
                                        ) {
                                            Text(
                                                if (isBusy) "Publishing..."
                                                else "Publish Reel & Earn +$previewPoints Pts (₹${previewPoints / 2} OFF)"
                                            )
                                        }
                                    }
                                }
                            }

                            if (snap.reels.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "My Published Reels (${snap.reels.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
                                    )
                                }
                                items(snap.reels, key = { it.id }) { reel ->
                                    ReelHistoryCard(
                                        reel = reel,
                                        onBookNow = { activeTab = ReelsTab.BOOK },
                                        onDelete = { viewModel.deleteReel(reel.id) }
                                    )
                                }
                            }
                        }

                        ReelsTab.BOOK -> {
                            bookingSection(
                                availablePoints = snap.wallet.balancePoints,
                                defaultGuestName = defaultGuestName,
                                bookings = snap.bookings,
                                isBusy = isBusy,
                                onConfirmBooking = { type, item, guest, date, slot, cnt, base, apply ->
                                    viewModel.confirmBooking(type, item, guest, date, slot, cnt, base, apply)
                                },
                                onCancelBooking = { viewModel.cancelBooking(it) }
                            )
                        }

                        ReelsTab.WALLET -> {
                            walletLedgerSection(transactions = snap.transactions)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReelHistoryCard(
    reel: ReelEntry,
    onBookNow: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(reel.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${ReelCategory.fromRaw(reel.category).label} • ${reel.durationSec}s • ${reel.dayKey}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        text = "+${reel.pointsEarned} pts",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MonsoonEmerald,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete reel", modifier = Modifier.size(18.dp))
                }
            }
            if (reel.caption.isNotBlank()) {
                Text(reel.caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(reel.hashtags, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onBookNow, shape = RoundedCornerShape(10.dp), modifier = Modifier.height(48.dp)) {
                    Text("Use Pts")
                }
            }
        }
    }
}

private fun queryVideoName(context: android.content.Context, uri: Uri): String =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: "gallery_reel.mp4"
