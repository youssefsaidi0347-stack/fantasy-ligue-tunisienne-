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
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.audio.MusicPlaybackState
import com.example.data.model.MatchweeksTab
import com.example.ui.components.ReminderSettingsSheet
import com.example.ui.components.SettingsSheet
import com.example.ui.screens.FriendsLeaguesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.MatchweeksScreen
import com.example.ui.screens.MyTeamScreen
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
fun FantasyApp(
    viewModel: FantasyViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clubEntities by viewModel.clubEntities.collectAsStateWithLifecycle()
    val audioSettings by viewModel.audioSettings.collectAsStateWithLifecycle()
    val audioSourceLabel by viewModel.audioSourceLabel.collectAsStateWithLifecycle()
    val musicPlaybackState by viewModel.musicPlaybackState.collectAsStateWithLifecycle()
    val liveSyncState by viewModel.liveSyncState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showReminderSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME
    val isSecondaryRoute = currentRoute == Routes.TRANSFERS || currentRoute == Routes.FRIENDS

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
                    NavigationBar(
                        containerColor = NavyDeep,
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
                                    selectedIconColor = NavyDeep,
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
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail && !isSecondaryRoute) {
                    NavigationRail(
                        containerColor = NavyDeep,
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
                                    selectedIconColor = NavyDeep,
                                    selectedTextColor = GoldAccent,
                                    indicatorColor = GoldAccent,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted,
                                ),
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (state.isLoading) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = GoldAccent)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Chargement de Fantasy Ligue Tunisienne…",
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
                                            text = if (currentRoute == Routes.TRANSFERS) {
                                                "Marché des transferts"
                                            } else {
                                                "Ligues privées entre amis"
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
                                        onEditPrice = viewModel::updatePlayerPrice,
                                        onSwapPlayerTap = viewModel::startOrCompleteSwap,
                                        onCancelSwap = viewModel::cancelSwap,
                                        onOpenTransferForPlayer = { playerId ->
                                            viewModel.selectTransferOut(playerId)
                                            navController.navigate(Routes.TRANSFERS)
                                        },
                                        onOpenTransfers = {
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
                                        onEditPrice = viewModel::updatePlayerPrice,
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
                                        onSelectOutPlayer = viewModel::selectTransferOut,
                                        onExecuteTransfer = viewModel::executeTransfer,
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
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReminderSheet) {
        val nextMwLabel = state.matchweeks
            .firstOrNull { it.status == "A_VENIR" || it.isCurrent }?.label ?: "Journée 4"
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
            onDismiss = { showSettingsSheet = false },
        )
    }
}
