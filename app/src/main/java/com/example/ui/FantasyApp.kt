package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.audio.MusicPlaybackState
import com.example.auth.authStateFlow
import com.example.data.model.MatchweeksTab
import com.example.leaderboard.GlobalLeaderboardRules
import com.example.ui.components.AdminCoachesSheet
import com.example.ui.components.AdminPlayersSheet
import com.example.ui.components.AdminVersionConfigSheet
import com.example.ui.components.ReminderSettingsSheet
import com.example.ui.components.SettingsSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FriendsLeaguesScreen
import com.example.ui.screens.MandatoryUpdateScreen
import com.example.ui.screens.VersionCheckGateScreen
import com.example.update.VersionFetchResult
import com.example.update.VersionGateState
import com.example.update.AppVersionConfig
import com.example.update.AppVersionManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.example.news.NewsFetchResult
import com.example.news.NewsRepository
import com.example.notifications.NewsNotificationHelper
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.MatchweeksScreen
import com.example.ui.screens.MyTeamScreen
import com.example.ui.screens.NewsScreen
import com.example.ui.screens.PlayersScreen
import com.example.ui.screens.TransfersScreen
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.viewmodel.FantasyViewModel
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val MY_TEAM = "my_team"
    const val PLAYERS = "players"
    const val LEADERBOARD = "leaderboard"
    const val MATCHWEEKS = "matchweeks"
    const val TRANSFERS = "transfers"
    const val FRIENDS = "friends"
    const val NEWS = "news"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val primaryTabs = listOf(
    NavTab(Routes.HOME, "Accueil", Icons.Rounded.Home, Icons.Outlined.Home),
    NavTab(Routes.MY_TEAM, "Équipe", Icons.Rounded.SportsSoccer, Icons.Outlined.SportsSoccer),
    NavTab(Routes.PLAYERS, "Joueurs", Icons.Rounded.Groups, Icons.Outlined.Groups),
    NavTab(Routes.LEADERBOARD, "Class.", Icons.Rounded.Leaderboard, Icons.Outlined.Leaderboard),
    NavTab(Routes.MATCHWEEKS, "Journées", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
)

@Composable
fun FantasyApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    var gateState by remember { mutableStateOf<VersionGateState>(VersionGateState.Checking) }
    var isCheckingVersion by remember { mutableStateOf(true) }

    fun recheckVersion(showSpinner: Boolean = false) {
        if (showSpinner) {
            gateState = VersionGateState.Checking
        }
        isCheckingVersion = true
        coroutineScope.launch {
            try {
                val fetchResult = AppVersionManager.fetchVersionFromServer(context.applicationContext)
                val evaluated = AppVersionManager.evaluateGate(fetchResult)
                gateState = if (
                    evaluated is VersionGateState.VerificationError &&
                    gateState is VersionGateState.UpdateRequired
                ) {
                    gateState
                } else {
                    evaluated
                }
            } finally {
                isCheckingVersion = false
            }
        }
    }

    // Mandatory initial server-only version check BEFORE any Google Sign-In or game screen
    LaunchedEffect(Unit) {
        recheckVersion(showSpinner = true)
    }

    // Real-time listener: locks immediately if admin raises minSupportedVersion during an active session
    LaunchedEffect(Unit) {
        AppVersionManager.observeVersionConfig(context.applicationContext).collect { result ->
            when (result) {
                is VersionFetchResult.Loaded -> {
                    gateState = AppVersionManager.evaluateGate(result)
                    isCheckingVersion = false
                }
                is VersionFetchResult.Failed -> {
                    // Only block on live listener error if we haven't already verified up-to-date
                    if (gateState is VersionGateState.Checking) {
                        gateState = AppVersionManager.evaluateGate(result)
                        isCheckingVersion = false
                    }
                }
            }
        }
    }

    // Re-check whenever app returns to foreground (e.g. after returning from GitHub Releases)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                recheckVersion(showSpinner = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    when (val gate = gateState) {
        is VersionGateState.Checking -> {
            VersionCheckGateScreen(
                errorMessage = null,
                isChecking = true,
                onRetry = { recheckVersion(showSpinner = true) },
            )
            return
        }

        is VersionGateState.VerificationError -> {
            VersionCheckGateScreen(
                errorMessage = gate.messageFr,
                isChecking = isCheckingVersion,
                onRetry = { recheckVersion(showSpinner = true) },
            )
            return
        }

        is VersionGateState.UpdateRequired -> {
            MandatoryUpdateScreen(
                config = gate.config,
                isChecking = isCheckingVersion,
                onRecheck = { recheckVersion(showSpinner = false) },
            )
            return
        }

        is VersionGateState.UpToDate -> {
            val authFlow = remember { Firebase.auth.authStateFlow() }
            val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
            val signedInUser = currentUser
            if (signedInUser == null) {
                AuthScreen()
            } else {
                key(signedInUser.uid) {
                    AuthenticatedFantasyApp(
                        currentUser = signedInUser,
                        currentVersionConfig = gate.config,
                        onVersionConfigSaved = { saved ->
                            gateState = AppVersionManager.evaluateGate(VersionFetchResult.Loaded(saved))
                        },
                        viewModel = viewModel(key = signedInUser.uid),
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedFantasyApp(
    currentUser: FirebaseUser,
    currentVersionConfig: AppVersionConfig?,
    onVersionConfigSaved: (AppVersionConfig) -> Unit,
    viewModel: FantasyViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clubEntities by viewModel.clubEntities.collectAsStateWithLifecycle()
    val audioSettings by viewModel.audioSettings.collectAsStateWithLifecycle()
    val audioSourceLabel by viewModel.audioSourceLabel.collectAsStateWithLifecycle()
    val musicPlaybackState by viewModel.musicPlaybackState.collectAsStateWithLifecycle()
    val liveSyncState by viewModel.liveSyncState.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    val isCloudSyncing by viewModel.isCloudSyncing.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showReminderSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showAdminVersionSheet by remember { mutableStateOf(false) }
    var showAdminPlayersSheet by remember { mutableStateOf(false) }
    var showAdminCoachesSheet by remember { mutableStateOf(false) }
    var openTransfersInCoachMode by remember { mutableStateOf(false) }

    val appContext = LocalContext.current.applicationContext
    LaunchedEffect(currentUser.uid) {
        viewModel.onUserAuthenticated(currentUser)
        NewsNotificationHelper.ensureChannel(appContext)
        when (val res = NewsRepository.fetchNews(appContext, forceRefresh = false)) {
            is NewsFetchResult.Success -> NewsNotificationHelper.notifyImportantNewsIfNew(appContext, res.articles)
            is NewsFetchResult.Error -> Unit
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME
    val isSecondaryRoute =
        currentRoute == Routes.TRANSFERS || currentRoute == Routes.FRIENDS || currentRoute == Routes.NEWS

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short,
            )
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyBackground),
    ) {
        val useNavRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = NavyBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = RoyalBlue,
                        contentColor = TextWhite,
                        actionColor = GoldAccent,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            },
            bottomBar = {
                if (!useNavRail && !isSecondaryRoute) {
                    Column {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = GoldAccent.copy(alpha = 0.30f),
                        )
                        NavigationBar(
                            containerColor = Color(0xFF050C19),
                            contentColor = TextWhite,
                            tonalElevation = 0.dp,
                        ) {
                            primaryTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color(0xFF050C19),
                                        selectedTextColor = GoldAccent,
                                        indicatorColor = GoldAccent,
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted,
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.route}"),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail && !isSecondaryRoute) {
                    NavigationRail(
                        containerColor = Color(0xFF050C19),
                        contentColor = TextWhite,
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Color(0xFF050C19),
                                    selectedTextColor = GoldAccent,
                                    indicatorColor = GoldAccent,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted,
                                ),
                            )
                        }
                    }
                    VerticalDivider(
                        thickness = 1.dp,
                        color = GoldAccent.copy(alpha = 0.28f),
                    )
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (state.isLoading || isCloudSyncing) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = GoldAccent)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (isCloudSyncing) {
                                        "Restauration de votre compte cloud…"
                                    } else {
                                        "Chargement de Fantasy Ligue Tunisienne…"
                                    },
                                    color = TextMuted,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 680.dp),
                        ) {
                            // Top back bar on secondary routes (Transferts / Ligues privées)
                            if (isSecondaryRoute) {
                                Surface(
                                    color = NavyDeep,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                    ) {
                                        IconButton(
                                            onClick = { navController.popBackStack() },
                                            modifier = Modifier.testTag("secondary_back_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = stringResource(R.string.cd_back),
                                                tint = GoldAccent,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = when (currentRoute) {
                                                Routes.TRANSFERS -> "Marché des transferts"
                                                Routes.NEWS -> "Actualités Ligue 1"
                                                else -> "Ligues privées entre amis"
                                            },
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = TextWhite,
                                        )
                                    }
                                }
                            }

                            if (audioSettings.musicEnabled &&
                                audioSourceLabel != null &&
                                musicPlaybackState == MusicPlaybackState.READY_NEEDS_TAP
                            ) {
                                Surface(
                                    color = RoyalBlue,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                        .testTag("activate_music_banner"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MusicNote,
                                            contentDescription = null,
                                            tint = GoldAccent,
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Musique en attente",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = TextWhite,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = viewModel::activateMusicByUserClick,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = GoldAccent,
                                                contentColor = NavyDeep,
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.testTag("activate_music_banner_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Activer la musique",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            )
                                        }
                                    }
                                }
                            }

                            NavHost(
                                navController = navController,
                                startDestination = Routes.HOME,
                                modifier = Modifier.weight(1f),
                            ) {
                                composable(Routes.HOME) {
                                    HomeScreen(
                                        state = state,
                                        onNavigateMyTeam = { navigateTopLevel(Routes.MY_TEAM) },
                                        onNavigatePlayers = { navigateTopLevel(Routes.PLAYERS) },
                                        onNavigateLeaderboard = { navigateTopLevel(Routes.LEADERBOARD) },
                                        onNavigateMatchweeks = { navigateTopLevel(Routes.MATCHWEEKS) },
                                        onNavigateTransfers = { navController.navigate(Routes.TRANSFERS) },
                                        onNavigateFriends = { navController.navigate(Routes.FRIENDS) },
                                        onNavigateNews = { navController.navigate(Routes.NEWS) },
                                        onOpenReminders = {
                                            viewModel.refreshNotificationPermission()
                                            showReminderSheet = true
                                        },
                                        onOpenSettings = {
                                            viewModel.refreshAudioStatus()
                                            showSettingsSheet = true
                                        },
                                    )
                                }

                                composable(Routes.MY_TEAM) {
                                    MyTeamScreen(
                                        state = state,
                                        onSelectFormation = viewModel::selectFormation,
                                        onSetCaptain = viewModel::setCaptain,
                                        onSetViceCaptain = viewModel::setViceCaptain,
                                        onSwapPlayerTap = viewModel::startOrCompleteSwap,
                                        onCancelSwap = viewModel::cancelSwap,
                                        onOpenTransferForPlayer = { playerId ->
                                            openTransfersInCoachMode = false
                                            viewModel.selectTransferOut(playerId)
                                            navController.navigate(Routes.TRANSFERS)
                                        },
                                        onOpenTransfers = {
                                            openTransfersInCoachMode = false
                                            viewModel.selectTransferOut(null)
                                            navController.navigate(Routes.TRANSFERS)
                                        },
                                        onOpenCoachPicker = {
                                            openTransfersInCoachMode = true
                                            viewModel.selectTransferOut(null)
                                            navController.navigate(Routes.TRANSFERS)
                                        },
                                        onUpdateTeamName = viewModel::updateTeamName,
                                        onResetDemoTeam = viewModel::resetDemoTeam,
                                        onOpenReminders = {
                                            viewModel.refreshNotificationPermission()
                                            showReminderSheet = true
                                        },
                                    )
                                }

                                composable(Routes.PLAYERS) {
                                    PlayersScreen(
                                        state = state,
                                        clubEntities = clubEntities,
                                        onSearchChange = viewModel::updateSearchQuery,
                                        onSelectPosition = viewModel::selectPositionFilter,
                                        onSelectClub = viewModel::selectClubFilter,
                                        onSelectSort = viewModel::selectSortOption,
                                        onSelectViewMode = viewModel::selectPlayersViewMode,
                                        onAddClubPlayer = viewModel::addClubPlayer,
                                        onSetCaptain = viewModel::setCaptain,
                                        onTransferPlayer = { playerId ->
                                            viewModel.selectTransferOut(playerId)
                                            navController.navigate(Routes.TRANSFERS)
                                        },
                                        onOpenTransfers = {
                                            viewModel.selectTransferOut(null)
                                            navController.navigate(Routes.TRANSFERS)
                                        },
                                    )
                                }

                                composable(Routes.LEADERBOARD) {
                                    LeaderboardScreen(
                                        state = state,
                                        onSelectTab = viewModel::selectLeaderboardTab,
                                        onOpenLigue1Standings = {
                                            viewModel.selectMatchweeksTab(MatchweeksTab.STANDINGS)
                                            navigateTopLevel(Routes.MATCHWEEKS)
                                        },
                                        currentUser = currentUser,
                                        onShowMessage = { msg ->
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(msg)
                                            }
                                        },
                                    )
                                }

                                composable(Routes.MATCHWEEKS) {
                                    MatchweeksScreen(
                                        state = state,
                                        onSelectMatchweek = viewModel::selectMatchweek,
                                        onOpenReminders = {
                                            viewModel.refreshNotificationPermission()
                                            showReminderSheet = true
                                        },
                                        liveSyncState = liveSyncState,
                                        onSelectTab = viewModel::selectMatchweeksTab,
                                        onRefreshLive = { viewModel.refreshLiveMatches(isManual = true) },
                                    )
                                }

                                composable(Routes.TRANSFERS) {
                                    TransfersScreen(
                                        state = state,
                                        initialCoachMode = openTransfersInCoachMode,
                                        onSelectOutPlayer = viewModel::selectTransferOut,
                                        onExecuteTransfer = viewModel::executeTransfer,
                                        onSelectCoach = viewModel::selectCoach,
                                    )
                                }

                                composable(Routes.FRIENDS) {
                                    FriendsLeaguesScreen(
                                        state = state,
                                        onCreateLeague = viewModel::createPrivateLeague,
                                        onJoinLeague = viewModel::joinLeagueByCode,
                                        onShowMessage = { msg ->
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(msg)
                                            }
                                        },
                                    )
                                }

                                composable(Routes.NEWS) {
                                    NewsScreen(
                                        userEmail = currentUser.email,
                                        onShowMessage = { msg ->
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(msg)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReminderSheet) {
        val nextMwLabel = state.matchweeks
            .firstOrNull {
                (it.status == "EN_COURS" || it.status == "A_VENIR") &&
                    it.number >= GlobalLeaderboardRules.FANTASY_START_MATCHWEEK
            }?.label
            ?: state.matchweeks.firstOrNull { it.status == "EN_COURS" || it.status == "A_VENIR" }?.label
            ?: "Journée ${GlobalLeaderboardRules.FANTASY_START_MATCHWEEK}"
        ReminderSettingsSheet(
            settings = state.reminderSettings,
            hasPermission = state.hasNotificationPermission,
            upcomingMatchweekLabel = nextMwLabel,
            onPermissionResult = viewModel::refreshNotificationPermission,
            onUpdateSettings = viewModel::updateReminderSettings,
            onSendTest = viewModel::sendTestNotification,
            onDismiss = { showReminderSheet = false },
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            audioSettings = audioSettings,
            audioSourceLabel = audioSourceLabel,
            playbackState = musicPlaybackState,
            onActivateMusic = viewModel::activateMusicByUserClick,
            onToggleMusic = viewModel::updateMusicEnabled,
            onVolumeChange = viewModel::updateMusicVolume,
            onImportMp3 = viewModel::importMusicFile,
            onOpenReminders = {
                viewModel.refreshNotificationPermission()
                showReminderSheet = true
            },
            userDisplayName = currentUser.displayName,
            userEmail = currentUser.email,
            cloudSyncStatus = cloudSyncStatus,
            isAdmin = AppVersionManager.isAdminEmail(currentUser.email),
            onOpenVersionAdmin = { showAdminVersionSheet = true },
            onOpenPlayersAdmin = { showAdminPlayersSheet = true },
            onOpenCoachesAdmin = { showAdminCoachesSheet = true },
            onSignOut = viewModel::signOut,
            onDismiss = { showSettingsSheet = false },
        )
    }

    if (showAdminVersionSheet && AppVersionManager.isAdminEmail(currentUser.email)) {
        AdminVersionConfigSheet(
            currentConfig = currentVersionConfig,
            onSaved = { saved ->
                onVersionConfigSaved(saved)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Configuration de mise à jour publiée.")
                }
            },
            onDismiss = { showAdminVersionSheet = false },
        )
    }

    if (showAdminPlayersSheet && AppVersionManager.isAdminEmail(currentUser.email)) {
        AdminPlayersSheet(
            players = state.allPlayers,
            onSaveOverride = viewModel::savePlayerOverrideAsAdmin,
            onDismiss = { showAdminPlayersSheet = false },
        )
    }

    if (showAdminCoachesSheet && AppVersionManager.isAdminEmail(currentUser.email)) {
        AdminCoachesSheet(
            coaches = state.coaches,
            onSaveCoach = { coachId, name, clubCode, priceTnd, wins, draws, losses, statusNote ->
                viewModel.saveCoachOverrideAsAdmin(
                    actorEmail = currentUser.email,
                    coachId = coachId,
                    name = name,
                    clubCode = clubCode,
                    priceTnd = priceTnd,
                    wins = wins,
                    draws = draws,
                    losses = losses,
                    statusNote = statusNote,
                )
            },
            onDismiss = { showAdminCoachesSheet = false },
        )
    }
}
