package com.example.ui.screens

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.OneFlowCategory
import com.example.data.OneFlowItem
import com.example.data.OneFlowReminderUrgency
import com.example.data.OneFlowSnapshot
import com.example.data.OneFlowSourceType
import com.example.data.OneFlowUtils
import com.example.ui.OneFlowViewModel
import com.example.ui.UiState
import com.example.ui.components.BannerArtwork
import com.example.ui.theme.MonsoonEmerald

private enum class OneFlowTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Magic Inbox", Icons.Filled.Home, Icons.Outlined.Home),
    VAULT("Smart Vault", Icons.Filled.FolderOpen, Icons.Outlined.FolderOpen),
    HUB("Action Hub", Icons.Filled.Tune, Icons.Outlined.Tune)
}

private tailrec fun Context?.findActivityForLock(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityForLock()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OneFlowScreen(
    viewModel: OneFlowViewModel,
    userId: String,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("oneflow_prefs", Context.MODE_PRIVATE)
    }
    var lockEnabled by remember(userId) {
        mutableStateOf(prefs.getBoolean("lock_$userId", false))
    }
    var isUnlocked by remember(userId) {
        mutableStateOf(!prefs.getBoolean("lock_$userId", false))
    }

    val unlockLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            isUnlocked = true
        }
    }

    fun requestDeviceUnlock() {
        val km = context.getSystemService(KeyguardManager::class.java)
        if (km != null && km.isDeviceSecure) {
            @Suppress("DEPRECATION")
            val intent = km.createConfirmDeviceCredentialIntent(
                "Unlock OneFlow Vault",
                "Verify with fingerprint, face, or device PIN."
            )
            if (intent != null) {
                unlockLauncher.launch(intent)
                return
            }
        }
        Toast.makeText(
            context,
            "No device screen lock set. Unlocking vault directly.",
            Toast.LENGTH_SHORT
        ).show()
        isUnlocked = true
    }

    if (lockEnabled && !isUnlocked) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Vault Locked",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Text("OneFlow Vault Locked", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Verify your identity to access bills, tickets, prescriptions, and private notes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { requestDeviceUnlock() },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("oneflow_unlock_button")
                    ) {
                        Text("Unlock Vault")
                    }
                    TextButton(onClick = onBack, modifier = Modifier.height(48.dp)) {
                        Text("Back to Home")
                    }
                }
            }
        }
        return
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isAnalyzing by viewModel.isAnalyzingDrop.collectAsStateWithLifecycle()
    val isSearchingAi by viewModel.isSearchingAi.collectAsStateWithLifecycle()
    val searchAnswer by viewModel.searchAnswer.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.events.collect { snackbarHostState.showSnackbar(it) }
    }

    var currentTab by remember { mutableStateOf(OneFlowTab.HOME) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<OneFlowCategory?>(null) }
    var showDropSheet by remember { mutableStateOf(false) }

    val snapshot = (uiState as? UiState.Success)?.data ?: OneFlowSnapshot()
    val allItems = snapshot.items
    val filteredItems = remember(allItems, searchQuery, selectedCategory, currentTab) {
        val base = if (currentTab == OneFlowTab.VAULT && selectedCategory != null) {
            allItems.filter { it.categoryEnum == selectedCategory }
        } else {
            allItems
        }
        OneFlowUtils.searchOffline(base, searchQuery)
    }
    val reminderItems = remember(allItems) {
        allItems.filter {
            it.dueDateIso.isNotBlank() && !it.reminderDone
        }.sortedBy { it.dueDateIso }
    }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            if (spoken.isNotBlank()) {
                searchQuery = spoken
                viewModel.askVaultAi(spoken, allItems)
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "OneFlow",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = snapshot.lastSyncedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (snapshot.isOfflineCache) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MonsoonEmerald
                            }
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("oneflow_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Icon(
                        imageVector = if (snapshot.isOfflineCache) Icons.Filled.CloudOff else Icons.Filled.CloudDone,
                        contentDescription = if (snapshot.isOfflineCache) "Offline cache active" else "Cloud synced",
                        tint = if (snapshot.isOfflineCache) MaterialTheme.colorScheme.tertiary else MonsoonEmerald,
                        modifier = Modifier.padding(end = 8.dp).size(20.dp)
                    )
                    if (lockEnabled) {
                        IconButton(onClick = { isUnlocked = false }) {
                            Icon(Icons.Filled.Lock, contentDescription = "Lock Vault")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (currentTab != OneFlowTab.HUB) {
                ExtendedFloatingActionButton(
                    onClick = { showDropSheet = true },
                    icon = { Icon(Icons.Filled.Add, contentDescription = "Magic Drop") },
                    text = { Text("Magic Drop") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("oneflow_magic_drop_fab")
                )
            }
        },
        bottomBar = {
            NavigationBar {
                OneFlowTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        icon = {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label
                            )
                        },
                        label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("oneflow_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (currentTab) {
                OneFlowTab.HOME -> {
                    OneFlowHomeContent(
                        items = filteredItems,
                        reminderItems = reminderItems,
                        totalItems = allItems.size,
                        searchQuery = searchQuery,
                        isSearchingAi = isSearchingAi,
                        searchAnswer = searchAnswer,
                        onSearchChange = {
                            searchQuery = it
                            if (it.isBlank()) viewModel.clearSearchAnswer()
                        },
                        onAskAi = { viewModel.askVaultAi(searchQuery, allItems) },
                        onVoiceSearch = {
                            runCatching {
                                voiceSearchLauncher.launch(
                                    buildVoiceInputIntent("Ask OneFlow (e.g. 'Bijli bill' or 'Train PNR')")
                                )
                            }.onFailure {
                                Toast.makeText(context, "Voice search unavailable on this device.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onClearAnswer = { viewModel.clearSearchAnswer() },
                        onOpenDrop = { showDropSheet = true },
                        onToggleDone = { viewModel.toggleReminderDone(it) },
                        onTogglePin = { viewModel.togglePinned(it) },
                        onAddCalendar = { addReminderToCalendar(context, it) },
                        onOpenUrl = { openSafeExternalLink(context, it) },
                        onShareItem = { item ->
                            shareOneFlowText(
                                context,
                                item.title,
                                "${item.title}\n${item.summary}\n${if (item.refCode.isNotBlank()) "Ref: ${item.refCode}\n" else ""}${item.sourceUrl}"
                            )
                        },
                        onDeleteItem = { viewModel.deleteItem(it) }
                    )
                }

                OneFlowTab.VAULT -> {
                    OneFlowVaultContent(
                        allItems = allItems,
                        filteredItems = filteredItems,
                        selectedCategory = selectedCategory,
                        onSelectCategory = { selectedCategory = it },
                        onToggleDone = { viewModel.toggleReminderDone(it) },
                        onTogglePin = { viewModel.togglePinned(it) },
                        onAddCalendar = { addReminderToCalendar(context, it) },
                        onOpenUrl = { openSafeExternalLink(context, it) },
                        onShareItem = { item ->
                            shareOneFlowText(context, item.title, "${item.title}\n${item.summary}")
                        },
                        onDeleteItem = { viewModel.deleteItem(it) }
                    )
                }

                OneFlowTab.HUB -> {
                    OneFlowActionHubContent(
                        itemCount = allItems.size,
                        pendingReminders = reminderItems.size,
                        isOfflineCache = snapshot.isOfflineCache,
                        lastSyncedLabel = snapshot.lastSyncedLabel,
                        lockEnabled = lockEnabled,
                        onToggleLock = { enabled ->
                            lockEnabled = enabled
                            prefs.edit().putBoolean("lock_$userId", enabled).apply()
                            Toast.makeText(
                                context,
                                if (enabled) "Device lock enabled for OneFlow Vault." else "Vault lock turned off.",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onExportBackup = {
                            shareOneFlowText(
                                context,
                                "OneFlow Vault Backup",
                                OneFlowUtils.buildExportText(allItems)
                            )
                        },
                        onClearCache = { viewModel.clearLocalCache() }
                    )
                }
            }
        }
    }

    if (showDropSheet) {
        MagicDropSheet(
            isBusy = isAnalyzing,
            onDismiss = { if (!isAnalyzing) showDropSheet = false },
            onAnalyzeWithAi = { rawText, sourceType, bitmap ->
                viewModel.dropWithAi(rawText, sourceType, bitmap) {
                    showDropSheet = false
                }
            },
            onSaveQuickManual = { title, summary, rawText, cat, src, due, amt, ref ->
                viewModel.saveQuickManual(
                    title = title,
                    summary = summary,
                    rawText = rawText,
                    category = cat,
                    sourceType = src,
                    dueDateIso = due,
                    amountInr = amt,
                    refCode = ref
                ) {
                    showDropSheet = false
                }
            }
        )
    }
}

@Composable
private fun OneFlowHomeContent(
    items: List<OneFlowItem>,
    reminderItems: List<OneFlowItem>,
    totalItems: Int,
    searchQuery: String,
    isSearchingAi: Boolean,
    searchAnswer: com.example.data.OneFlowSearchAnswer?,
    onSearchChange: (String) -> Unit,
    onAskAi: () -> Unit,
    onVoiceSearch: () -> Unit,
    onClearAnswer: () -> Unit,
    onOpenDrop: () -> Unit,
    onToggleDone: (OneFlowItem) -> Unit,
    onTogglePin: (OneFlowItem) -> Unit,
    onAddCalendar: (OneFlowItem) -> Unit,
    onOpenUrl: (String) -> Unit,
    onShareItem: (OneFlowItem) -> Unit,
    onDeleteItem: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Big Voice + AI Search bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Ask: 'bijli bill', 'train PNR', 'dawai'...") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                        IconButton(
                            onClick = onVoiceSearch,
                            modifier = Modifier.testTag("oneflow_voice_search_button")
                        ) {
                            Icon(
                                Icons.Filled.Mic,
                                contentDescription = "Voice search",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onAskAi,
                            enabled = searchQuery.isNotBlank() && !isSearchingAi,
                            modifier = Modifier.testTag("oneflow_ask_ai_button")
                        ) {
                            if (isSearchingAi) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(
                                    Icons.Filled.AutoAwesome,
                                    contentDescription = "Ask Gemini AI",
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("oneflow_search_input")
            )
        }

        // AI Search Answer card
        item {
            AnimatedVisibility(visible = searchAnswer != null) {
                searchAnswer?.let { ans ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = if (ans.usedOfflineFallback) Icons.Filled.CloudOff else Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (ans.usedOfflineFallback) "Offline Smart Match" else "OneFlow AI Answer",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onClearAnswer) {
                                    Icon(Icons.Filled.Close, contentDescription = "Dismiss answer")
                                }
                            }
                            Text(
                                text = ans.answer,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 7f)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenDrop)
            ) {
                BannerArtwork(
                    resId = R.drawable.oneflow_brain_banner_1798386303907,
                    contentDescription = "OneFlow AI Second Brain",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Your Second Brain",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$totalItems saved • Offline-First • Zero Ads • Gemini OCR",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
        }

        // Auto-Action Reminders strip
        if (reminderItems.isNotEmpty()) {
            item {
                Text(
                    text = "Auto-Action Reminders (${reminderItems.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    reminderItems.forEach { rem ->
                        val urgency = OneFlowUtils.reminderUrgency(rem.dueDateIso, rem.reminderDone)
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = when (urgency) {
                                    OneFlowReminderUrgency.OVERDUE -> MaterialTheme.colorScheme.errorContainer
                                    OneFlowReminderUrgency.DUE_TODAY -> MaterialTheme.colorScheme.tertiaryContainer
                                    else -> MaterialTheme.colorScheme.secondaryContainer
                                }
                            ),
                            modifier = Modifier.width(220.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.NotificationsActive,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${urgency.label} • ${rem.dueDateIso}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = rem.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    AssistChip(
                                        onClick = { onToggleDone(rem) },
                                        label = { Text("Done", style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.height(48.dp)
                                    )
                                    AssistChip(
                                        onClick = { onAddCalendar(rem) },
                                        label = { Text("Calendar", style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = if (searchQuery.isBlank()) "Magic Inbox" else "Search Results (${items.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (items.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = if (searchQuery.isBlank()) "Drop your first memory" else "No matches found",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Upload a bill screenshot, train ticket PNR, medicine slip, voice note, or WhatsApp link. AI organizes everything automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onOpenDrop, modifier = Modifier.height(48.dp)) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Try Magic Drop")
                        }
                    }
                }
            }
        } else {
            items(items, key = { it.id }) { item ->
                OneFlowItemCard(
                    item = item,
                    onToggleDone = { onToggleDone(item) },
                    onTogglePin = { onTogglePin(item) },
                    onAddCalendar = { onAddCalendar(item) },
                    onOpenUrl = { onOpenUrl(item.sourceUrl) },
                    onShare = { onShareItem(item) },
                    onDelete = { onDeleteItem(item.id) }
                )
            }
        }
    }
}

@Composable
private fun OneFlowVaultContent(
    allItems: List<OneFlowItem>,
    filteredItems: List<OneFlowItem>,
    selectedCategory: OneFlowCategory?,
    onSelectCategory: (OneFlowCategory?) -> Unit,
    onToggleDone: (OneFlowItem) -> Unit,
    onTogglePin: (OneFlowItem) -> Unit,
    onAddCalendar: (OneFlowItem) -> Unit,
    onOpenUrl: (String) -> Unit,
    onShareItem: (OneFlowItem) -> Unit,
    onDeleteItem: (String) -> Unit
) {
    val rows = OneFlowCategory.entries.chunked(2)
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Smart Auto-Folders",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (selectedCategory != null) {
                    FilterChip(
                        selected = true,
                        onClick = { onSelectCategory(null) },
                        label = { Text("Show All") },
                        leadingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
        }

        items(rows) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { cat ->
                    val catItems = allItems.filter { it.categoryEnum == cat }
                    val pending = catItems.count { it.dueDateIso.isNotBlank() && !it.reminderDone }
                    val sumInr = catItems.sumOf { it.amountInr }
                    val selected = selectedCategory == cat
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 3.dp else 1.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectCategory(if (selected) null else cat) }
                            .testTag("oneflow_folder_${cat.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = categoryIcon(cat),
                                contentDescription = cat.label,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append("${catItems.size} items")
                                    if (pending > 0) append(" • $pending due")
                                    else if (sumInr > 0) append(" • ₹$sumInr")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = selectedCategory?.label ?: "All Vault Items (${filteredItems.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(filteredItems, key = { it.id }) { item ->
            OneFlowItemCard(
                item = item,
                onToggleDone = { onToggleDone(item) },
                onTogglePin = { onTogglePin(item) },
                onAddCalendar = { onAddCalendar(item) },
                onOpenUrl = { onOpenUrl(item.sourceUrl) },
                onShare = { onShareItem(item) },
                onDelete = { onDeleteItem(item.id) }
            )
        }
    }
}

@Composable
private fun OneFlowActionHubContent(
    itemCount: Int,
    pendingReminders: Int,
    isOfflineCache: Boolean,
    lastSyncedLabel: String,
    lockEnabled: Boolean,
    onToggleLock: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onClearCache: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = MonsoonEmerald)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Privacy & App Lock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Fingerprint / PIN Vault Lock", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text("Require device unlock before opening OneFlow.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = lockEnabled,
                        onCheckedChange = onToggleLock,
                        modifier = Modifier.testTag("oneflow_lock_switch")
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Offline-First & Cloud Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Status: $lastSyncedLabel ${if (isOfflineCache) "(Offline Cache)" else "(Cloud Connected)"}", style = MaterialTheme.typography.bodySmall)
                Text("Saved memories: $itemCount • Active reminders: $pendingReminders", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onExportBackup,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("oneflow_export_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export Vault Backup (Drive / Gmail / WhatsApp)")
                }
                OutlinedButton(
                    onClick = onClearCache,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear Local Offline Cache")
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Zero Ads • Strictly Private", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Your bills, prescriptions, tickets, and voice notes are isolated strictly to your Google account in Firestore with automatic local offline caching so it opens fast even on slow networks.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun OneFlowItemCard(
    item: OneFlowItem,
    onToggleDone: () -> Unit,
    onTogglePin: () -> Unit,
    onAddCalendar: () -> Unit,
    onOpenUrl: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val urgency = OneFlowUtils.reminderUrgency(item.dueDateIso, item.reminderDone)
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = categoryIcon(item.categoryEnum),
                            contentDescription = item.categoryEnum.label,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.categoryEnum.shortLabel} • ${item.sourceEnum.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onTogglePin) {
                    Icon(
                        imageVector = if (item.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (item.pinned) "Unpin" else "Pin",
                        tint = if (item.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = item.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Key extracted badges (Amount, Ref/PNR, Due Date)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (item.amountInr > 0) {
                    MetaBadge("₹${item.amountInr}", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                }
                if (item.refCode.isNotBlank()) {
                    MetaBadge("Ref: ${item.refCode}", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (item.dueDateIso.isNotBlank()) {
                    val bg = when (urgency) {
                        OneFlowReminderUrgency.OVERDUE -> MaterialTheme.colorScheme.errorContainer
                        OneFlowReminderUrgency.DONE -> MaterialTheme.colorScheme.surfaceVariant
                        else -> MaterialTheme.colorScheme.tertiaryContainer
                    }
                    val fg = when (urgency) {
                        OneFlowReminderUrgency.OVERDUE -> MaterialTheme.colorScheme.onErrorContainer
                        OneFlowReminderUrgency.DONE -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.onTertiaryContainer
                    }
                    MetaBadge("${urgency.label}: ${item.dueDateIso}", bg, fg)
                }
            }

            if (item.actionTip.isNotBlank()) {
                Text(
                    text = "Next: ${item.actionTip}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row {
                    if (item.dueDateIso.isNotBlank()) {
                        IconButton(onClick = onToggleDone) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = "Toggle reminder done",
                                tint = if (item.reminderDone) MonsoonEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onAddCalendar) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = "Add to Calendar")
                        }
                    }
                    if (item.sourceUrl.isNotBlank()) {
                        IconButton(onClick = onOpenUrl) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open link")
                        }
                    }
                }
                Row {
                    IconButton(onClick = onShare) {
                        Icon(Icons.Filled.Share, contentDescription = "Share item")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Delete item",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaBadge(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MagicDropSheet(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAnalyzeWithAi: (String, OneFlowSourceType, Bitmap?) -> Unit,
    onSaveQuickManual: (String, String, String, OneFlowCategory, OneFlowSourceType, String, Int, String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var inputText by remember { mutableStateOf("") }
    var sourceType by remember { mutableStateOf(OneFlowSourceType.TEXT) }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedBitmap = loadScaledBitmapForOneFlow(context, uri)
            sourceType = OneFlowSourceType.PHOTO
        }
    }

    val voiceDropLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            if (spoken.isNotBlank()) {
                inputText = listOf(inputText.trim(), spoken).filter { it.isNotEmpty() }.joinToString("\n")
                sourceType = OneFlowSourceType.VOICE
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Universal Magic Drop", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Drop any screenshot, bill photo, voice note, link, or ticket info. Gemini AI reads it, tags it, and sets reminders automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("oneflow_pick_photo_button")
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Screenshot")
                }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            voiceDropLauncher.launch(buildVoiceInputIntent("Speak your note, PNR, or reminder"))
                        }.onFailure {
                            Toast.makeText(context, "Voice dictation unavailable.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("oneflow_voice_drop_button")
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Voice Note")
                }
            }

            selectedBitmap?.let { bmp ->
                Box(modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(14.dp))) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Selected screenshot preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    IconButton(
                        onClick = { selectedBitmap = null },
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove image", tint = Color.White)
                    }
                }
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                label = { Text("Paste link, bill text, PNR, or note") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().testTag("oneflow_drop_input")
            )

            // Quick try chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = {
                        inputText = "Tata Power electricity bill Rs 1480, consumer no 10293847, due date 2027-01-10"
                        sourceType = OneFlowSourceType.PDF_NOTE
                    },
                    label = { Text("Electricity Bill") },
                    modifier = Modifier.height(48.dp)
                )
                AssistChip(
                    onClick = {
                        inputText = "Ranchi to Patna Vande Bharat train ticket PNR 4829104512 on 2027-01-05 fare Rs 960"
                        sourceType = OneFlowSourceType.TEXT
                    },
                    label = { Text("Train PNR") },
                    modifier = Modifier.height(48.dp)
                )
                AssistChip(
                    onClick = {
                        inputText = "Dr Sharma prescription: Paracetamol 500mg after dinner for 3 days, follow-up 2027-01-08"
                        sourceType = OneFlowSourceType.TEXT
                    },
                    label = { Text("Medicine Slip") },
                    modifier = Modifier.height(48.dp)
                )
            }

            Button(
                onClick = { onAnalyzeWithAi(inputText, sourceType, selectedBitmap) },
                enabled = !isBusy && (inputText.isNotBlank() || selectedBitmap != null),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("oneflow_ai_save_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("AI Reading & Organizing...")
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Analyze & Save with AI")
                }
            }

            OutlinedButton(
                onClick = {
                    val text = inputText.trim()
                    if (text.isNotEmpty()) {
                        onSaveQuickManual(
                            text.take(60),
                            text.take(240),
                            text,
                            OneFlowCategory.OTHER,
                            sourceType,
                            "",
                            0,
                            ""
                        )
                    }
                },
                enabled = !isBusy && inputText.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Save Offline Immediately (No AI)")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private fun categoryIcon(cat: OneFlowCategory): ImageVector = when (cat) {
    OneFlowCategory.BILLS -> Icons.Filled.ReceiptLong
    OneFlowCategory.TICKETS -> Icons.Filled.Train
    OneFlowCategory.HEALTH -> Icons.Filled.LocalHospital
    OneFlowCategory.IDEAS -> Icons.Filled.Lightbulb
    OneFlowCategory.CONTACTS -> Icons.Filled.Contacts
    OneFlowCategory.OTHER -> Icons.Filled.Description
}
