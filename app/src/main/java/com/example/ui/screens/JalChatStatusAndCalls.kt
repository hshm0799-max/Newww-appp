package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.CallDirection
import com.example.data.CallType
import com.example.data.ChatCallLog
import com.example.data.ChatStatus
import com.example.data.JalChatUtils
import com.example.data.StatusBgTheme
import kotlinx.coroutines.delay

@Composable
fun statusThemeGradient(theme: StatusBgTheme): Brush {
    val cs = MaterialTheme.colorScheme
    return when (theme) {
        StatusBgTheme.TEAL -> Brush.verticalGradient(listOf(cs.primary, cs.secondary))
        StatusBgTheme.EMERALD -> Brush.verticalGradient(listOf(cs.secondary, cs.primaryContainer))
        StatusBgTheme.OCEAN -> Brush.verticalGradient(listOf(cs.primary, cs.inversePrimary))
        StatusBgTheme.SUNSET -> Brush.verticalGradient(listOf(cs.tertiary, cs.error))
        StatusBgTheme.SLATE -> Brush.verticalGradient(listOf(cs.inverseSurface, cs.primary))
    }
}

@Composable
fun JalChatUpdatesTab(
    statuses: List<ChatStatus>,
    currentUserId: String,
    currentUserName: String,
    onPostStatusClick: () -> Unit,
    onViewStatus: (ChatStatus) -> Unit
) {
    val myStatuses = remember(statuses, currentUserId) {
        statuses.filter { it.ownerId == currentUserId }
    }
    val others = remember(statuses, currentUserId) {
        statuses.filter { it.ownerId != currentUserId }
    }
    val recent = remember(others, currentUserId) {
        others.filter { currentUserId !in it.viewerIds }
    }
    val viewed = remember(others, currentUserId) {
        others.filter { currentUserId in it.viewerIds }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text("Status", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        // My status row
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (myStatuses.isNotEmpty()) onViewStatus(myStatuses.first())
                        else onPostStatusClick()
                    }
                    .testTag("jalchat_my_status_row")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.size(56.dp)) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .then(
                                    if (myStatuses.isNotEmpty()) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = JalChatUtils.initials(currentUserName),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(22.dp)
                                .align(Alignment.BottomEnd)
                                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Post status",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("My Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (myStatuses.isEmpty()) {
                                "Tap to share a 24-hour update"
                            } else {
                                "${myStatuses.size} active • ${myStatuses.first().viewerIds.size} views"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onPostStatusClick,
                        modifier = Modifier.testTag("jalchat_add_status_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Write new status",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        if (recent.isNotEmpty()) {
            item {
                Text(
                    text = "Recent updates",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(recent, key = { it.id }) { status ->
                StatusRowCard(status = status, isSeen = false, onClick = { onViewStatus(status) })
            }
        }

        if (viewed.isNotEmpty()) {
            item {
                Text(
                    text = "Viewed updates",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(viewed, key = { it.id }) { status ->
                StatusRowCard(status = status, isSeen = true, onClick = { onViewStatus(status) })
            }
        }

        if (recent.isEmpty() && viewed.isEmpty() && myStatuses.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("No status updates yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Share water-saving milestones, hotel offers, or quick updates that disappear after 24 hours.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(onClick = onPostStatusClick) {
                            Text("Post First Status")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusRowCard(
    status: ChatStatus,
    isSeen: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .border(
                    width = 2.5.dp,
                    color = if (isSeen) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary,
                    shape = CircleShape
                )
                .padding(3.dp)
                .clip(CircleShape)
                .background(statusThemeGradient(StatusBgTheme.fromRaw(status.bgTheme))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = JalChatUtils.initials(status.ownerName),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(status.ownerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = JalChatUtils.formatChatListTime(status.createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun JalChatStatusViewer(
    status: ChatStatus,
    isOwner: Boolean,
    onClose: () -> Unit,
    onDelete: () -> Unit
) {
    BackHandler(onBack = onClose)
    var progress by remember(status.id) { mutableStateOf(0f) }

    LaunchedEffect(status.id) {
        val steps = 50
        for (i in 1..steps) {
            delay(100L)
            progress = i.toFloat() / steps.toFloat()
        }
        onClose()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(statusThemeGradient(StatusBgTheme.fromRaw(status.bgTheme)))
            .clickable(onClick = onClose)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LinearProgressIndicator(
                progress = { progress },
                color = MaterialTheme.colorScheme.onPrimary,
                trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.3f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isOwner) "My Status" else status.ownerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Text(
                        text = JalChatUtils.formatChatListTime(status.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    )
                }
                Row {
                    if (isOwner) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete status", tint = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.Close, contentDescription = "Close status", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }

        Text(
            text = status.text,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 16.dp)
        )

        if (isOwner) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("${status.viewerIds.size} views", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostStatusSheet(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onPost: (String, StatusBgTheme) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var text by remember { mutableStateOf("") }
    var theme by remember { mutableStateOf(StatusBgTheme.TEAL) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Post 24-Hour Status", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(statusThemeGradient(theme))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text.ifBlank { "Your status preview appears here..." },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusBgTheme.entries.forEach { t ->
                    FilterChip(
                        selected = theme == t,
                        onClick = { theme = t },
                        label = { Text(t.label) }
                    )
                }
            }
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 280) text = it },
                label = { Text("Share an update") },
                supportingText = { Text("${text.length}/280") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("jalchat_status_input")
            )
            Button(
                onClick = { onPost(text.trim(), theme) },
                enabled = text.trim().isNotEmpty() && !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("jalchat_status_post_button")
            ) {
                Text("Post Status", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun JalChatCallsTab(
    calls: List<ChatCallLog>,
    onCallBack: (peerId: String, peerName: String, type: CallType) -> Unit,
    onDeleteCall: (String) -> Unit
) {
    if (calls.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(68.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Call, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text("No recent calls", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Tap the Voice or Video call icon inside any chat to start and log a call.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(calls, key = { it.id }) { call ->
            val dir = CallDirection.fromRaw(call.direction)
            val type = CallType.fromRaw(call.callType)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = JalChatUtils.initials(call.peerName),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = call.peerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (dir == CallDirection.MISSED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val icon = when (dir) {
                            CallDirection.OUTGOING -> Icons.AutoMirrored.Filled.CallMade
                            CallDirection.INCOMING -> Icons.AutoMirrored.Filled.CallReceived
                            CallDirection.MISSED -> Icons.AutoMirrored.Filled.CallMissed
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = dir.label,
                            tint = if (dir == CallDirection.MISSED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${JalChatUtils.formatChatListTime(call.createdAt)} • ${JalChatUtils.formatDuration(call.durationSec)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { onCallBack(call.peerId, call.peerName, type) }) {
                    Icon(
                        imageVector = if (type == CallType.VIDEO) Icons.Filled.Videocam else Icons.Filled.Call,
                        contentDescription = "Call back",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = { onDeleteCall(call.id) }) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Remove call log",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
}

@Composable
fun ActiveCallOverlay(
    peerName: String,
    callType: CallType,
    onEndAndLog: (durationSec: Int) -> Unit
) {
    BackHandler { onEndAndLog(0) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var muted by remember { mutableStateOf(false) }
    var speaker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            elapsedSec++
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.inverseSurface,
                        MaterialTheme.colorScheme.primary
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.16f)
            ) {
                Text(
                    text = "${callType.label} Call Log Session",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(104.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = JalChatUtils.initials(peerName),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Text(
                text = peerName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = if (elapsedSec < 2) "Connecting & logging..." else JalChatUtils.formatDuration(elapsedSec),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
            Text(
                text = "Recorded securely to your JalChat Calls history",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f),
                textAlign = TextAlign.Center
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FloatingActionButton(
                onClick = { muted = !muted },
                containerColor = if (muted) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surface.copy(alpha = 0.2f),
                contentColor = if (muted) MaterialTheme.colorScheme.onSurface else Color.White,
                shape = CircleShape
            ) {
                Icon(
                    imageVector = if (muted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    contentDescription = "Toggle mute"
                )
            }
            FloatingActionButton(
                onClick = { onEndAndLog(elapsedSec) },
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
                shape = CircleShape,
                modifier = Modifier
                    .size(68.dp)
                    .testTag("jalchat_end_call_button")
            ) {
                Icon(Icons.Filled.CallEnd, contentDescription = "End call", modifier = Modifier.size(30.dp))
            }
            FloatingActionButton(
                onClick = { speaker = !speaker },
                containerColor = if (speaker) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surface.copy(alpha = 0.2f),
                contentColor = if (speaker) MaterialTheme.colorScheme.onSurface else Color.White,
                shape = CircleShape
            ) {
                Icon(Icons.Filled.VolumeUp, contentDescription = "Toggle speaker")
            }
        }
    }
}
