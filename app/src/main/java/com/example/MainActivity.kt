package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import android.content.Context
import com.example.ai.configureAppCheck
import com.example.auth.signOutUser
import com.example.data.HospitalityRepository
import com.example.data.JalChatRepository
import com.example.data.JalMapsRepository
import com.example.data.JalMartRepository
import com.example.data.JalRakshaRepository
import com.example.data.JalTubeRepository
import com.example.data.LogSource
import com.example.data.MenuRepository
import com.example.data.OneFlowRepository
import com.example.data.ReelsRewardsRepository
import com.example.ui.HospitalityViewModel
import com.example.ui.JalChatViewModel
import com.example.ui.JalMapsViewModel
import com.example.ui.JalMartViewModel
import com.example.ui.JalRakshaViewModel
import com.example.ui.JalTubeViewModel
import com.example.ui.MenuViewModel
import com.example.ui.OneFlowViewModel
import com.example.ui.ReelsRewardsViewModel
import com.example.ui.UiState
import com.example.ui.ViralStudioViewModel
import com.example.ui.components.LogWaterSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DigitalMenuQrScreen
import com.example.ui.screens.HospitalityHubScreen
import com.example.ui.screens.JalChatScreen
import com.example.ui.screens.JalMapsScreen
import com.example.ui.screens.JalMartScreen
import com.example.ui.screens.JalTubeScreen
import com.example.ui.screens.LeaksScreen
import com.example.ui.screens.OneFlowScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReelsRewardsScreen
import com.example.ui.screens.ReelsTab
import com.example.ui.screens.TutorialPlayerScreen
import com.example.ui.screens.ViralStudioScreen
import com.example.ui.theme.JalRakshaTheme
import com.example.ui.tutorial.TutorialTarget
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    LEAKS("Leaks", Icons.Filled.Sensors, Icons.Outlined.Sensors, "nav_leaks"),
    COMMUNITY("Board", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_community"),
    STUDIO("Studio", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_studio"),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
}

private enum class AppOverlay {
    HOSPITALITY,
    DIGITAL_MENU,
    REELS_REWARDS,
    JALTUBE,
    JALMART,
    JALCHAT,
    JALMAPS,
    ONEFLOW,
    TUTORIAL
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Required before setContent, ViewModels, or any Firebase call for App Check attestation
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            JalRakshaTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            JalRakshaAppShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName.orEmpty(),
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun JalRakshaAppShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: JalRakshaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                JalRakshaViewModel(
                    repository = JalRakshaRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = userDisplayName.ifBlank { "JalRaksha Home" }
                )
            }
        }
    )

    val viralViewModel: ViralStudioViewModel = viewModel(
        key = "viral_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ViralStudioViewModel(
                    repository = JalRakshaRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val hospitalityViewModel: HospitalityViewModel = viewModel(
        key = "hotel_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                HospitalityViewModel(
                    repository = HospitalityRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val menuViewModel: MenuViewModel = viewModel(
        key = "menu_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MenuViewModel(
                    repository = MenuRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val reelsViewModel: ReelsRewardsViewModel = viewModel(
        key = "reels_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ReelsRewardsViewModel(
                    repository = ReelsRewardsRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val jalTubeViewModel: JalTubeViewModel = viewModel(
        key = "jaltube_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                JalTubeViewModel(
                    repository = JalTubeRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val jalMartViewModel: JalMartViewModel = viewModel(
        key = "jalmart_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                JalMartViewModel(
                    repository = JalMartRepository(db),
                    rewardsRepository = ReelsRewardsRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val jalChatViewModel: JalChatViewModel = viewModel(
        key = "jalchat_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                JalChatViewModel(
                    repository = JalChatRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val jalMapsViewModel: JalMapsViewModel = viewModel(
        key = "jalmaps_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                JalMapsViewModel(
                    repository = JalMapsRepository(db),
                    rewardsRepository = ReelsRewardsRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val oneFlowViewModel: OneFlowViewModel = viewModel(
        key = "oneflow_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                OneFlowViewModel(
                    repository = OneFlowRepository(db, app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val tutorialPrefs = remember(context) {
        context.getSharedPreferences("jalraksha_ui_prefs", Context.MODE_PRIVATE)
    }
    var showTutorialPrompt by remember(currentUserId) {
        mutableStateOf(!tutorialPrefs.getBoolean("tutorial_dismissed_$currentUserId", false))
    }
    var activeOverlay by remember { mutableStateOf<AppOverlay?>(null) }
    var reelsInitialTab by remember { mutableStateOf(ReelsTab.REELS) }
    var reelsReturnOverlay by remember { mutableStateOf<AppOverlay?>(null) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val selectedVideo by viralViewModel.selectedVideo.collectAsStateWithLifecycle()
    val viralState by viralViewModel.analysisState.collectAsStateWithLifecycle()
    val savedKits by viralViewModel.savedKits.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var showLogSheet by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(viralViewModel) {
        viralViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back navigation returns secondary tabs to Home before exiting
    BackHandler(enabled = activeOverlay == null && currentTab != AppTab.HOME) {
        currentTab = AppTab.HOME
    }

    val openAlertCount = (uiState as? UiState.Success)?.data?.openAlerts?.size ?: 0
    val userCity = (uiState as? UiState.Success)?.data?.profile?.city ?: "Bengaluru"
    val hotelState by hospitalityViewModel.uiState.collectAsStateWithLifecycle()
    val reelsState by reelsViewModel.uiState.collectAsStateWithLifecycle()
    val rewardBalancePoints = (reelsState as? UiState.Success)?.data?.wallet?.balancePoints ?: 0
    val restaurantName = (uiState as? UiState.Success)?.data?.profile?.displayName
        ?.ifBlank { userDisplayName }
        ?.ifBlank { "My Eco Restaurant" } ?: "My Eco Restaurant"
    val tableCodes = (hotelState as? UiState.Success)?.data?.tables?.map { it.code }.orEmpty()

    when (activeOverlay) {
        AppOverlay.HOSPITALITY -> {
            HospitalityHubScreen(
                viewModel = hospitalityViewModel,
                city = userCity,
                rewardPoints = rewardBalancePoints,
                onBack = { activeOverlay = null },
                onOpenTutorial = { activeOverlay = AppOverlay.TUTORIAL },
                onOpenDigitalMenu = { activeOverlay = AppOverlay.DIGITAL_MENU },
                onOpenBookWithPoints = {
                    reelsInitialTab = ReelsTab.BOOK
                    reelsReturnOverlay = AppOverlay.HOSPITALITY
                    activeOverlay = AppOverlay.REELS_REWARDS
                }
            )
            return
        }

        AppOverlay.DIGITAL_MENU -> {
            DigitalMenuQrScreen(
                viewModel = menuViewModel,
                defaultRestaurantName = restaurantName,
                tableOptions = tableCodes,
                onBack = { activeOverlay = AppOverlay.HOSPITALITY }
            )
            return
        }

        AppOverlay.REELS_REWARDS -> {
            ReelsRewardsScreen(
                viewModel = reelsViewModel,
                defaultGuestName = restaurantName,
                initialTab = reelsInitialTab,
                onBack = { activeOverlay = reelsReturnOverlay }
            )
            return
        }

        AppOverlay.JALTUBE -> {
            JalTubeScreen(
                viewModel = jalTubeViewModel,
                defaultChannelName = restaurantName,
                onBack = { activeOverlay = null }
            )
            return
        }

        AppOverlay.JALMART -> {
            JalMartScreen(
                viewModel = jalMartViewModel,
                currentUserName = restaurantName,
                onBack = { activeOverlay = null }
            )
            return
        }

        AppOverlay.JALCHAT -> {
            val todayWaterLiters = (uiState as? UiState.Success)?.data?.todayUsedLiters ?: 0
            JalChatScreen(
                viewModel = jalChatViewModel,
                currentUserName = restaurantName,
                currentCity = userCity,
                todayWaterLiters = todayWaterLiters,
                onBack = { activeOverlay = null }
            )
            return
        }

        AppOverlay.JALMAPS -> {
            JalMapsScreen(
                viewModel = jalMapsViewModel,
                onBack = { activeOverlay = null }
            )
            return
        }

        AppOverlay.ONEFLOW -> {
            OneFlowScreen(
                viewModel = oneFlowViewModel,
                userId = currentUserId,
                onBack = { activeOverlay = null }
            )
            return
        }

        AppOverlay.TUTORIAL -> {
            TutorialPlayerScreen(
                onBack = { activeOverlay = null },
                onCompleted = {
                    showTutorialPrompt = false
                    tutorialPrefs.edit().putBoolean("tutorial_dismissed_$currentUserId", true).apply()
                },
                onJumpToTarget = { target ->
                    showTutorialPrompt = false
                    tutorialPrefs.edit().putBoolean("tutorial_dismissed_$currentUserId", true).apply()
                    when (target) {
                        TutorialTarget.HOME -> {
                            activeOverlay = null
                            currentTab = AppTab.HOME
                        }
                        TutorialTarget.LEAKS -> {
                            activeOverlay = null
                            currentTab = AppTab.LEAKS
                        }
                        TutorialTarget.COMMUNITY -> {
                            activeOverlay = null
                            currentTab = AppTab.COMMUNITY
                        }
                        TutorialTarget.STUDIO -> {
                            activeOverlay = null
                            currentTab = AppTab.STUDIO
                        }
                        TutorialTarget.PROFILE -> {
                            activeOverlay = null
                            currentTab = AppTab.PROFILE
                        }
                        TutorialTarget.HOSPITALITY -> {
                            activeOverlay = AppOverlay.HOSPITALITY
                        }
                    }
                }
            )
            return
        }

        null -> Unit
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (currentTab == AppTab.HOME) {
                    ExtendedFloatingActionButton(
                        onClick = { showLogSheet = true },
                        icon = { Icon(Icons.Filled.Add, contentDescription = "Log water usage") },
                        text = { Text("Log Usage") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_log_usage")
                    )
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        openAlertCount = openAlertCount
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        openAlertCount = openAlertCount
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val state = uiState) {
                        is UiState.Loading -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator()
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Loading household data...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Connection issue",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is UiState.Success -> {
                            val snapshot = state.data
                            when (currentTab) {
                                AppTab.HOME -> DashboardScreen(
                                    snapshot = snapshot,
                                    showTutorialPrompt = showTutorialPrompt,
                                    rewardPoints = rewardBalancePoints,
                                    onQuickLog = { preset ->
                                        viewModel.logWaterUsage(
                                            category = preset.category,
                                            liters = preset.liters,
                                            flowRateLpm = preset.flowRateLpm,
                                            note = preset.label,
                                            source = LogSource.QUICK_TAP
                                        )
                                    },
                                    onDeleteLog = { viewModel.deleteWaterLog(it) },
                                    onOpenLeaks = { currentTab = AppTab.LEAKS },
                                    onOpenLogSheet = { showLogSheet = true },
                                    onOpenHotelSuite = { activeOverlay = AppOverlay.HOSPITALITY },
                                    onOpenReelsRewards = {
                                        reelsInitialTab = ReelsTab.REELS
                                        reelsReturnOverlay = null
                                        activeOverlay = AppOverlay.REELS_REWARDS
                                    },
                                    onOpenJalTube = { activeOverlay = AppOverlay.JALTUBE },
                                    onOpenJalMart = { activeOverlay = AppOverlay.JALMART },
                                    onOpenJalChat = { activeOverlay = AppOverlay.JALCHAT },
                                    onOpenJalMaps = { activeOverlay = AppOverlay.JALMAPS },
                                    onOpenOneFlow = { activeOverlay = AppOverlay.ONEFLOW },
                                    onOpenTutorial = { activeOverlay = AppOverlay.TUTORIAL },
                                    onDismissTutorialPrompt = {
                                        showTutorialPrompt = false
                                        tutorialPrefs.edit().putBoolean("tutorial_dismissed_$currentUserId", true).apply()
                                    }
                                )

                                AppTab.LEAKS -> LeaksScreen(
                                    snapshot = snapshot,
                                    onCreateAlert = { viewModel.reportLeakCandidate(it) },
                                    onResolveAlert = { alert, resolved ->
                                        viewModel.updateAlertStatus(alert, resolved)
                                    }
                                )

                                AppTab.COMMUNITY -> CommunityScreen(
                                    snapshot = snapshot,
                                    currentUserId = currentUserId,
                                    isBusy = isBusy,
                                    onSyncScore = { viewModel.publishToLeaderboard(snapshot) }
                                )

                                AppTab.STUDIO -> ViralStudioScreen(
                                    selectedVideo = selectedVideo,
                                    analysisState = viralState,
                                    savedKits = savedKits,
                                    onVideoPicked = { ctx, uri, name ->
                                        viralViewModel.onVideoSelected(ctx, uri, name)
                                    },
                                    onClearVideo = { viralViewModel.clearSelectedVideo() },
                                    onAnalyze = { topic, lang, goal ->
                                        viralViewModel.generateViralKit(topic, lang, goal)
                                    },
                                    onOpenSavedKit = { viralViewModel.showKit(it) },
                                    onDeleteSavedKit = { viralViewModel.deleteSavedKit(it) }
                                )

                                AppTab.PROFILE -> ProfileScreen(
                                    snapshot = snapshot,
                                    userEmail = userEmail,
                                    rewardPoints = rewardBalancePoints,
                                    isBusy = isBusy,
                                    onSaveProfile = { name, city, loc, mems, goal, mode ->
                                        viewModel.saveHouseholdProfile(
                                            displayName = name,
                                            city = city,
                                            locality = loc,
                                            householdMembers = mems,
                                            dailyGoalLiters = goal,
                                            meterMode = mode
                                        )
                                    },
                                    onOpenHotelSuite = { activeOverlay = AppOverlay.HOSPITALITY },
                                    onOpenReelsRewards = {
                                        reelsInitialTab = ReelsTab.WALLET
                                        reelsReturnOverlay = null
                                        activeOverlay = AppOverlay.REELS_REWARDS
                                    },
                                    onOpenJalTube = { activeOverlay = AppOverlay.JALTUBE },
                                    onOpenJalMart = { activeOverlay = AppOverlay.JALMART },
                                    onOpenJalChat = { activeOverlay = AppOverlay.JALCHAT },
                                    onOpenJalMaps = { activeOverlay = AppOverlay.JALMAPS },
                                    onOpenOneFlow = { activeOverlay = AppOverlay.ONEFLOW },
                                    onOpenTutorial = { activeOverlay = AppOverlay.TUTORIAL },
                                    onSignOut = {
                                        signOutUser(credentialManager, scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLogSheet) {
        LogWaterSheet(
            onDismiss = { showLogSheet = false },
            onSave = { category, liters, flow, note, source ->
                viewModel.logWaterUsage(
                    category = category,
                    liters = liters,
                    flowRateLpm = flow,
                    note = note,
                    source = source
                )
            }
        )
    }
}

@Composable
private fun TabIconWithBadge(
    tab: AppTab,
    selected: Boolean,
    openAlertCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == AppTab.LEAKS && openAlertCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ) {
                    Text(openAlertCount.coerceAtMost(99).toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
