package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioPreferences
import com.example.audio.AudioSettings
import com.example.audio.MusicPlaybackState
import com.example.audio.StadiumMusicManager
import com.example.data.live.LiveLeagueApiService
import com.example.data.local.ClubEntity
import com.example.data.local.CoachEntity
import com.example.data.local.FantasyDatabase
import com.example.data.local.FixtureEntity
import com.example.data.local.LeagueMemberEntity
import com.example.data.local.LeaderboardEntryEntity
import com.example.data.local.MatchweekEntity
import com.example.data.local.PlayerEntity
import com.example.data.local.PlayerMatchweekHistoryEntity
import com.example.data.local.PrivateLeagueEntity
import com.example.data.local.SampleDataProvider
import com.example.data.local.TeamMemberEntity
import com.example.data.local.TransferLogEntity
import com.example.data.local.UserTeamEntity
import com.example.data.model.BudgetFormatter
import com.example.data.model.ClubMatchLockEngine
import com.example.data.model.ClubMatchLockInfo
import com.example.data.model.ClubStandingRow
import com.example.data.model.Formation
import com.example.data.model.LeaderboardTab
import com.example.data.model.Ligue1StandingsCalculator
import com.example.data.model.LiveSyncState
import com.example.data.model.LiveSyncStatus
import com.example.data.model.MatchweeksTab
import com.example.data.model.PlayersViewMode
import com.example.data.model.Position
import com.example.data.model.RemoteClubLockConfig
import com.example.data.model.SortOption
import com.example.data.model.SquadRules
import com.example.data.repository.ActionResult
import com.example.data.repository.FantasyRepository
import com.example.data.repository.LocalFantasyRepository
import com.example.data.repository.SyncLiveResult
import com.example.auth.signOutWithCredentialClear
import com.example.data.remote.CloudSyncOutcome
import com.example.data.remote.FantasyCloudSyncRepository
import com.example.leaderboard.GlobalLeaderboardRules
import com.example.notifications.GoalNotificationHelper
import com.example.notifications.MatchweekNotificationHelper
import com.example.notifications.NotificationPreferences
import com.example.notifications.ReminderSettings
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SquadPlayerUi(
    val player: PlayerEntity,
    val isStarter: Boolean,
    val slotOrder: Int,
    val isCaptain: Boolean,
    val isViceCaptain: Boolean,
) {
    val effectiveTotalPoints: Int?
        get() = player.fantasyPoints?.let { if (isCaptain) it * 2 else it }

    val effectiveWeeklyPoints: Int?
        get() = player.lastWeekPoints?.let { if (isCaptain) it * 2 else it }
}

data class PrivateLeagueUi(
    val league: PrivateLeagueEntity,
    val members: List<LeagueMemberEntity>,
)

data class FantasyUiState(
    val isLoading: Boolean = true,
    val userTeam: UserTeamEntity? = null,
    val allPlayers: List<PlayerEntity> = emptyList(),
    val squad: List<SquadPlayerUi> = emptyList(),
    val transferLogs: List<TransferLogEntity> = emptyList(),
    val matchweeks: List<MatchweekEntity> = emptyList(),
    val fixtures: List<FixtureEntity> = emptyList(),
    val leaderboard: List<LeaderboardEntryEntity> = emptyList(),
    val privateLeagues: List<PrivateLeagueUi> = emptyList(),
    val clubs: List<String> = SampleDataProvider.clubs,
    // Filters & UI selections
    val searchQuery: String = "",
    val selectedPositionFilter: Position? = null,
    val selectedClubFilter: String? = null,
    val sortOption: SortOption = SortOption.CLUB_POSITION,
    val playersViewMode: PlayersViewMode = PlayersViewMode.BY_CLUB,
    val leaderboardTab: LeaderboardTab = LeaderboardTab.GLOBAL,
    val selectedMatchweek: Int = GlobalLeaderboardRules.FANTASY_START_MATCHWEEK,
    val matchweeksTab: MatchweeksTab = MatchweeksTab.CALENDAR,
    val swapPendingPlayerId: String? = null,
    val transferOutPlayerId: String? = null,
    // Notifications
    val reminderSettings: ReminderSettings = ReminderSettings(),
    val hasNotificationPermission: Boolean = false,
    // Per-club 6h match lock states (keyed by UPPERCASE club code)
    val clubLocks: Map<String, ClubMatchLockInfo> = emptyMap(),
    // Coaches Fantasy (local additive v5) & Player matchweek history
    val coaches: List<CoachEntity> = emptyList(),
    val playerHistoryByPlayer: Map<String, List<PlayerMatchweekHistoryEntity>> = emptyMap(),
) {
    val selectedCoach: CoachEntity?
        get() = userTeam?.coachId?.let { id -> coaches.firstOrNull { it.id == id } }

    val playedMatchweeks: List<Int>
        get() = fixtures
            .filter { it.homeScore != null && it.awayScore != null }
            .map { it.matchweekNumber }
            .distinct()
            .sorted()

    fun historyForPlayer(playerId: String): List<PlayerMatchweekHistoryEntity> =
        playerHistoryByPlayer[playerId].orEmpty()
    fun lockInfoFor(clubCode: String): ClubMatchLockInfo? =
        ClubMatchLockEngine.getLockInfo(clubLocks, clubCode)

    fun isClubLocked(clubCode: String): Boolean =
        ClubMatchLockEngine.isClubLocked(clubLocks, clubCode)

    val lockedClubsInSquad: List<ClubMatchLockInfo>
        get() = squad
            .mapNotNull { lockInfoFor(it.player.clubCode) }
            .filter { it.isLocked }
            .distinctBy { it.normalizedClubCode }
            .sortedBy { it.clubCode }

    val formation: Formation
        get() = Formation.fromName(userTeam?.formationName ?: Formation.F_433.name)

    val starters: List<SquadPlayerUi>
        get() = squad.filter { it.isStarter }

    val bench: List<SquadPlayerUi>
        get() = squad.filter { !it.isStarter }

    val squadPlayerIds: Set<String>
        get() = squad.map { it.player.id }.toSet()

    val clubDisplayCounts: List<Pair<String, Int>>
        get() = squad
            .groupBy { SquadRules.normalizeClubKey(it.player.clubCode) }
            .values
            .map { group -> group.first().player.clubCode to group.size }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })

    fun clubCountFor(clubCode: String): Int {
        val key = SquadRules.normalizeClubKey(clubCode)
        return squad.count { SquadRules.normalizeClubKey(it.player.clubCode) == key }
    }

    val overLimitClubs: List<Pair<String, Int>>
        get() = clubDisplayCounts.filter { it.second > SquadRules.MAX_PLAYERS_PER_CLUB }

    val teamValueTnd: Long
        get() = squad.sumOf { it.player.priceTnd ?: 0L }

    val unpricedSquadCount: Int
        get() = squad.count { it.player.priceTnd == null }

    val budgetTotalTnd: Long
        get() = userTeam?.budgetTotalTnd ?: BudgetFormatter.TOTAL_BUDGET_TND

    val budgetRemainingTnd: Long
        get() = budgetTotalTnd - teamValueTnd - (selectedCoach?.priceTnd ?: 0L)

    val hasVerifiedPoints: Boolean
        get() = starters.any { it.effectiveTotalPoints != null }

    val totalPoints: Int
        get() = starters.sumOf { it.effectiveTotalPoints ?: 0 }

    val weeklyPoints: Int
        get() = starters.sumOf { it.effectiveWeeklyPoints ?: 0 }

    val userGlobalRank: Int
        get() = leaderboard
            .sortedByDescending { it.totalPoints }
            .indexOfFirst { it.isCurrentUser }
            .let { if (it >= 0) it + 1 else 0 }

    val filteredPlayers: List<PlayerEntity>
        get() {
            val query = searchQuery.trim().lowercase()
            val list = allPlayers.filter { p ->
                val pos = Position.fromName(p.position)
                val matchesQuery = query.isEmpty() ||
                    p.name.lowercase().contains(query) ||
                    p.club.lowercase().contains(query) ||
                    p.clubCode.lowercase().contains(query) ||
                    pos.codeFr.lowercase().contains(query) ||
                    pos.labelFr.lowercase().contains(query) ||
                    pos.pluralFr.lowercase().contains(query)
                val matchesPos = selectedPositionFilter == null || pos == selectedPositionFilter
                val matchesClub = selectedClubFilter == null || p.club == selectedClubFilter
                matchesQuery && matchesPos && matchesClub
            }
            return when (sortOption) {
                SortOption.CLUB_POSITION -> list.sortedWith(
                    compareBy<PlayerEntity> { clubs.indexOf(it.club).let { idx -> if (idx >= 0) idx else 99 } }
                        .thenBy { Position.fromName(it.position).ordinal }
                        .thenBy { it.name.lowercase() }
                )
                SortOption.NAME_ASC -> list.sortedBy { it.name.lowercase() }
                SortOption.POINTS_DESC -> list.sortedWith(
                    compareByDescending<PlayerEntity> { it.fantasyPoints ?: -1 }
                        .thenBy { it.name.lowercase() }
                )
                SortOption.PRICE_DESC -> list.sortedWith(
                    compareByDescending<PlayerEntity> { it.priceTnd ?: -1L }
                        .thenBy { it.name.lowercase() }
                )
                SortOption.PRICE_ASC -> list.sortedWith(
                    compareBy<PlayerEntity> { it.priceTnd ?: Long.MAX_VALUE }
                        .thenBy { it.name.lowercase() }
                )
            }
        }

    val groupedFilteredPlayers: Map<String, List<PlayerEntity>>
        get() = filteredPlayers.groupBy { it.club }

    val currentMatchweekFixtures: List<FixtureEntity>
        get() = fixtures.filter { it.matchweekNumber == selectedMatchweek }

    val liveFixtures: List<FixtureEntity>
        get() = fixtures.filter { it.statusLabel.startsWith("LIVE") || it.statusLabel.startsWith("En direct") }

    val ligue1Standings: List<ClubStandingRow>
        get() = Ligue1StandingsCalculator.compute(SampleDataProvider.allClubEntities, fixtures)
}

private data class FilterState(
    val searchQuery: String = "",
    val position: Position? = null,
    val club: String? = null,
    val sort: SortOption = SortOption.CLUB_POSITION,
    val viewMode: PlayersViewMode = PlayersViewMode.BY_CLUB,
    val leaderboardTab: LeaderboardTab = LeaderboardTab.GLOBAL,
    val selectedMatchweek: Int = GlobalLeaderboardRules.FANTASY_START_MATCHWEEK,
    val matchweeksTab: MatchweeksTab = MatchweeksTab.CALENDAR,
    val swapPendingPlayerId: String? = null,
    val transferOutPlayerId: String? = null,
)

class FantasyViewModel(application: Application) : AndroidViewModel(application) {
    private val database: FantasyDatabase = FantasyDatabase.getInstance(application)
    private val repository: FantasyRepository = LocalFantasyRepository(database)
    private val cloudSyncRepository: FantasyCloudSyncRepository =
        FantasyCloudSyncRepository.create(application, database)
    private val playerOverridesRepository: com.example.data.remote.PlayerOverridesRepository =
        com.example.data.remote.PlayerOverridesRepository.create(application)

    private var activeUserId: String? = null
    private val _isCloudSyncing = MutableStateFlow(false)
    val isCloudSyncing: StateFlow<Boolean> = _isCloudSyncing.asStateFlow()

    private val _cloudSyncStatus = MutableStateFlow<String?>(null)
    val cloudSyncStatus: StateFlow<String?> = _cloudSyncStatus.asStateFlow()

    private val _filters = MutableStateFlow(FilterState())
    private val _reminderSettings = MutableStateFlow(NotificationPreferences.load(application))
    private val _hasPermission = MutableStateFlow(MatchweekNotificationHelper.hasNotificationPermission(application))
    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    private val _remoteClubLocks = MutableStateFlow<RemoteClubLockConfig?>(null)
    private var clubLocksListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var playerOverridesListener: com.google.firebase.firestore.ListenerRegistration? = null

    private val _audioSettings = MutableStateFlow(AudioPreferences.load(application))
    val audioSettings: StateFlow<AudioSettings> = _audioSettings.asStateFlow()

    private val _audioSourceLabel = MutableStateFlow(
        StadiumMusicManager.resolveSourceLabel(application, _audioSettings.value)
    )
    val audioSourceLabel: StateFlow<String?> = _audioSourceLabel.asStateFlow()

    val musicPlaybackState: StateFlow<MusicPlaybackState> = StadiumMusicManager.playbackState

    val clubEntities: StateFlow<List<ClubEntity>> = repository.clubEntities.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SampleDataProvider.allClubEntities,
    )

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _liveSyncState = MutableStateFlow(
        if (LiveLeagueApiService.isConfigured()) {
            LiveSyncState(
                status = LiveSyncStatus.IDLE,
                messageFr = "Connexion API-Football prête — actualisation automatique toutes les 60 s.",
            )
        } else {
            LiveSyncState(
                status = LiveSyncStatus.UNCONFIGURED,
                messageFr = "Données indisponibles — configurez API_FOOTBALL_KEY (Secrets AI Studio) pour le direct.",
            )
        }
    )
    val liveSyncState: StateFlow<LiveSyncState> = _liveSyncState.asStateFlow()

    val uiState: StateFlow<FantasyUiState> = combine(
        combine(
            repository.userTeam,
            repository.players,
            repository.teamMembers,
            repository.transferLogs,
        ) { team, players, members, logs ->
            QuadCoreData(team, players, members, logs)
        },
        combine(
            repository.matchweeks,
            repository.fixtures,
            repository.leaderboard,
            repository.privateLeagues,
            repository.allLeagueMembers,
        ) { mws, fixtures, lb, leagues, leagueMembers ->
            LeagueAndMatchData(mws, fixtures, lb, leagues, leagueMembers)
        },
        _filters,
        combine(
            _reminderSettings,
            _hasPermission,
            _nowMillis,
            _remoteClubLocks,
            combine(repository.coaches, repository.playerHistory) { coaches, history ->
                coaches to history
            },
        ) { reminder, perm, nowMs, remoteLocks, coachAndHistory ->
            LockAndMeta(
                reminderSettings = reminder,
                hasPermission = perm,
                nowMillis = nowMs,
                remoteClubLocks = remoteLocks,
                coaches = coachAndHistory.first,
                playerHistory = coachAndHistory.second,
            )
        },
    ) { core, extra, filters, meta ->
        val reminderSettings = meta.reminderSettings
        val hasPermission = meta.hasPermission
        val clubLocks = ClubMatchLockEngine.evaluateAllClubs(
            fixtures = extra.fixtures,
            nowMillis = meta.nowMillis,
            remoteConfig = meta.remoteClubLocks,
        )
        val playersMap = core.players.associateBy { it.id }
        val activeFormation = Formation.fromName(core.team?.formationName ?: Formation.F_433.name)
        val rawCaptainId = core.team?.captainPlayerId.orEmpty()
        val rawViceId = core.team?.viceCaptainPlayerId.orEmpty()

        val rawSquadUi = core.members.distinctBy { it.playerId }.mapNotNull { member ->
            val player = playersMap[member.playerId] ?: return@mapNotNull null
            SquadPlayerUi(
                player = player,
                isStarter = member.isStarter,
                slotOrder = member.slotOrder,
                isCaptain = player.id == rawCaptainId,
                isViceCaptain = player.id == rawViceId,
            )
        }

        val squadUi = if (
            rawSquadUi.size >= com.example.data.model.FormationEngine.REQUIRED_STARTERS_SIZE &&
            !com.example.data.model.FormationEngine.matchesFormation(
                formation = activeFormation,
                starters = rawSquadUi.filter { it.isStarter },
                getPosition = { Position.fromName(it.player.position) },
            )
        ) {
            val reconciled = com.example.data.model.FormationEngine.reconcile(
                formation = activeFormation,
                items = rawSquadUi,
                getId = { it.player.id },
                getPosition = { Position.fromName(it.player.position) },
                getIsStarter = { it.isStarter },
                getFantasyPoints = { it.player.fantasyPoints },
                getPriceTnd = { it.player.priceTnd },
                getName = { it.player.name },
                captainId = rawCaptainId,
                viceCaptainId = rawViceId,
            )
            reconciled.starters.mapIndexed { idx, sp ->
                sp.copy(
                    isStarter = true,
                    slotOrder = idx,
                    isCaptain = sp.player.id == reconciled.captainId,
                    isViceCaptain = sp.player.id == reconciled.viceCaptainId,
                )
            } + reconciled.bench.mapIndexed { idx, sp ->
                sp.copy(
                    isStarter = false,
                    slotOrder = reconciled.starters.size + idx,
                    isCaptain = sp.player.id == reconciled.captainId,
                    isViceCaptain = sp.player.id == reconciled.viceCaptainId,
                )
            }
        } else {
            rawSquadUi
        }

        val leaguesUi = extra.leagues.map { league ->
            PrivateLeagueUi(
                league = league,
                members = extra.leagueMembers
                    .filter { it.leagueId == league.id }
                    .sortedByDescending { it.totalPoints },
            )
        }

        FantasyUiState(
            isLoading = core.team == null || core.players.isEmpty(),
            userTeam = core.team,
            allPlayers = core.players,
            squad = squadUi,
            transferLogs = core.logs,
            matchweeks = extra.matchweeks,
            fixtures = extra.fixtures,
            leaderboard = extra.leaderboard,
            privateLeagues = leaguesUi,
            searchQuery = filters.searchQuery,
            selectedPositionFilter = filters.position,
            selectedClubFilter = filters.club,
            sortOption = filters.sort,
            playersViewMode = filters.viewMode,
            leaderboardTab = filters.leaderboardTab,
            selectedMatchweek = filters.selectedMatchweek,
            matchweeksTab = filters.matchweeksTab,
            swapPendingPlayerId = filters.swapPendingPlayerId,
            transferOutPlayerId = filters.transferOutPlayerId,
            reminderSettings = reminderSettings,
            hasNotificationPermission = hasPermission,
            clubLocks = clubLocks,
            coaches = meta.coaches,
            playerHistoryByPlayer = meta.playerHistory.groupBy { it.playerId },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FantasyUiState(),
    )

    init {
        viewModelScope.launch {
            repository.initializeSampleDataIfNeeded()
        }
        MatchweekNotificationHelper.ensureChannel(application)
        GoalNotificationHelper.ensureChannel(application)
        if (_hasPermission.value && _reminderSettings.value.enabled) {
            MatchweekNotificationHelper.syncSchedules(application, _reminderSettings.value)
        }
        StadiumMusicManager.applySettings(application, _audioSettings.value)
        startLivePollingIfConfigured()
        startClubLockTicker()
        clubLocksListener = cloudSyncRepository.observeRemoteClubLocks { config ->
            _remoteClubLocks.value = config
            repository.updateRemoteClubLockConfig(config)
        }
        playerOverridesListener = playerOverridesRepository.observeOverrides(
            onUpdate = { overrides ->
                if (overrides.isNotEmpty()) {
                    viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        overrides.forEach { ov ->
                            database.playerDao().updatePlayerNameAndPrice(
                                playerId = ov.playerId,
                                name = ov.name,
                                shortName = ov.shortName,
                                priceTnd = ov.priceTnd,
                            )
                        }
                    }
                }
            },
        )
    }

    suspend fun savePlayerOverrideAsAdmin(
        playerId: String,
        name: String,
        shortName: String,
        priceTnd: Long,
    ): Result<com.example.data.remote.PlayerOverride> {
        val result = playerOverridesRepository.saveOverrideAsAdmin(playerId, name, shortName, priceTnd)
        result.onSuccess { saved ->
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                database.playerDao().updatePlayerNameAndPrice(
                    playerId = saved.playerId,
                    name = saved.name,
                    shortName = saved.shortName,
                    priceTnd = saved.priceTnd,
                )
            }
            _toastEvents.tryEmit("Joueur mis à jour : ${saved.name}")
        }
        return result
    }

    fun selectCoach(coachId: String?) {
        viewModelScope.launch {
            val hadCoach = uiState.value.userTeam?.coachId != null
            val res = repository.selectCoach(coachId)
            // Persistance coachId strictement locale (aucun champ coachId envoyé vers Firestore),
            // mais on synchronise freeTransfersRemaining lors d'un changement d'entraîneur existant.
            if (res is ActionResult.Success && hadCoach && coachId != null) {
                pushTeamInBackground()
            }
            handleResult(res)
        }
    }

    suspend fun saveCoachOverrideAsAdmin(
        actorEmail: String?,
        coachId: String,
        name: String,
        clubCode: String,
        priceTnd: Long,
        wins: Int,
        draws: Int,
        losses: Int,
        statusNote: String,
    ): ActionResult {
        val isAllowed = actorEmail?.trim()?.equals(com.example.update.ADMIN_EMAIL, ignoreCase = true) == true
        if (!isAllowed) {
            return ActionResult.Error("Accès refusé : panneau réservé à l'administrateur.")
        }
        val res = repository.saveCoachOverrideLocal(
            coachId = coachId,
            name = name,
            clubCode = clubCode,
            priceTnd = priceTnd,
            wins = wins,
            draws = draws,
            losses = losses,
            statusNote = statusNote,
        )
        handleResult(res)
        return res
    }

    private fun startClubLockTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                _nowMillis.value = System.currentTimeMillis()
            }
        }
    }

    override fun onCleared() {
        clubLocksListener?.remove()
        clubLocksListener = null
        playerOverridesListener?.remove()
        playerOverridesListener = null
        super.onCleared()
    }

    private fun startLivePollingIfConfigured() {
        if (!LiveLeagueApiService.isConfigured()) return
        viewModelScope.launch {
            delay(1_200L)
            while (isActive) {
                refreshLiveMatches(isManual = false)
                val intervalMs = if (_liveSyncState.value.liveMatchesCount > 0) 20_000L else 60_000L
                delay(intervalMs)
            }
        }
    }

    fun refreshLiveMatches(isManual: Boolean = true) {
        if (_liveSyncState.value.status == LiveSyncStatus.SYNCING) return
        val context = getApplication<Application>()
        viewModelScope.launch {
            _liveSyncState.value = _liveSyncState.value.copy(
                status = LiveSyncStatus.SYNCING,
                messageFr = "Actualisation des matchs en direct…",
            )
            when (
                val res = repository.syncLiveFixtures { goal ->
                    GoalNotificationHelper.notifyGoal(
                        context = context,
                        fixtureId = goal.fixtureId,
                        scoringClubName = goal.scoringClubName,
                        homeClub = goal.homeClub,
                        awayClub = goal.awayClub,
                        homeScore = goal.homeScore,
                        awayScore = goal.awayScore,
                        scorerName = goal.scorerName,
                        minuteLabel = goal.minuteLabel,
                        assistName = goal.assistName,
                    )
                    val scorerSuffix = goal.scorerName?.let { " ($it)" }.orEmpty()
                    val assistSuffix = goal.assistName?.let { " • passe $it" }.orEmpty()
                    emitToast("BUT ! ${goal.scoringClubName}$scorerSuffix$assistSuffix • ${goal.homeScore}-${goal.awayScore}")
                }
            ) {
                is SyncLiveResult.Unavailable -> {
                    _liveSyncState.value = LiveSyncState(
                        status = if (res.isUnconfigured) LiveSyncStatus.UNCONFIGURED else LiveSyncStatus.UNAVAILABLE,
                        liveMatchesCount = 0,
                        lastUpdatedLabel = _liveSyncState.value.lastUpdatedLabel,
                        messageFr = res.reasonFr,
                    )
                    if (isManual) emitToast("Données indisponibles")
                }
                is SyncLiveResult.Updated -> {
                    val timeLabel = SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date())
                    val status = if (res.liveMatchesCount > 0) LiveSyncStatus.LIVE else LiveSyncStatus.UP_TO_DATE
                    val msg = if (res.liveMatchesCount > 0) {
                        "${res.liveMatchesCount} match(s) LIVE • Auto 20 s • MàJ à $timeLabel"
                    } else {
                        "À jour à $timeLabel • Actualisation auto toutes les 60 s"
                    }
                    _liveSyncState.value = LiveSyncState(
                        status = status,
                        liveMatchesCount = res.liveMatchesCount,
                        lastUpdatedLabel = timeLabel,
                        messageFr = msg,
                    )
                    if (isManual) {
                        emitToast(
                            if (res.updatedFixturesCount > 0) {
                                "${res.updatedFixturesCount} match(s) mis à jour"
                            } else {
                                "Calendrier et scores à jour"
                            }
                        )
                    }
                }
            }
        }
    }

    fun refreshAudioStatus() {
        val context = getApplication<Application>()
        _audioSourceLabel.value = StadiumMusicManager.resolveSourceLabel(context, _audioSettings.value)
        StadiumMusicManager.syncStatus(context, _audioSettings.value)
    }

    fun activateMusicByUserClick() {
        val context = getApplication<Application>()
        val updated = _audioSettings.value.copy(musicEnabled = true)
        _audioSettings.value = updated
        AudioPreferences.save(context, updated)
        if (!StadiumMusicManager.hasAudioAvailable(context, updated)) {
            StadiumMusicManager.syncStatus(context, updated)
            emitToast("Fichier MP3 manquant — importez « Football Soccer Stadium – Tunetank » dans Paramètres.")
            return
        }
        StadiumMusicManager.activateByUserClick(context, updated)
    }

    fun updateMusicEnabled(enabled: Boolean) {
        val context = getApplication<Application>()
        val updated = _audioSettings.value.copy(musicEnabled = enabled)
        _audioSettings.value = updated
        AudioPreferences.save(context, updated)
        StadiumMusicManager.applySettings(context, updated)
        val available = StadiumMusicManager.hasAudioAvailable(context, updated)
        val message = when {
            !enabled -> "Musique désactivée."
            available -> "Musique activée."
            else -> "Fichier MP3 manquant — importez « Football Soccer Stadium – Tunetank » dans Paramètres."
        }
        emitToast(message)
    }

    fun updateMusicVolume(volumePercent: Int) {
        val context = getApplication<Application>()
        val updated = _audioSettings.value.copy(volumePercent = volumePercent.coerceIn(0, 100))
        _audioSettings.value = updated
        AudioPreferences.save(context, updated)
        StadiumMusicManager.setVolume(updated.volumePercent)
    }

    fun importMusicFile(uri: Uri) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            val result = StadiumMusicManager.importMp3FromUri(context, uri)
            result.onSuccess { (savedPath, displayName) ->
                val updated = _audioSettings.value.copy(
                    importedFilePath = savedPath,
                    importedFileName = displayName,
                    musicEnabled = true,
                )
                _audioSettings.value = updated
                AudioPreferences.save(context, updated)
                _audioSourceLabel.value = StadiumMusicManager.resolveSourceLabel(context, updated)
                StadiumMusicManager.activateByUserClick(context, updated)
                emitToast("Musique importée : $displayName")
            }.onFailure { err ->
                emitToast("Erreur d'import MP3 : ${err.localizedMessage ?: "fichier invalide"}")
            }
        }
    }

    fun refreshNotificationPermission() {
        val granted = MatchweekNotificationHelper.hasNotificationPermission(getApplication())
        _hasPermission.value = granted
        if (granted && _reminderSettings.value.enabled) {
            MatchweekNotificationHelper.syncSchedules(getApplication(), _reminderSettings.value)
        }
    }

    fun updateReminderSettings(transform: (ReminderSettings) -> ReminderSettings) {
        val updated = transform(_reminderSettings.value)
        _reminderSettings.value = updated
        val context = getApplication<Application>()
        NotificationPreferences.save(context, updated)
        MatchweekNotificationHelper.syncSchedules(context, updated)
        val msg = if (updated.enabled) {
            "Rappels programmés (${updated.leadHours}h avant chaque journée)."
        } else {
            "Rappels de journée désactivés."
        }
        emitToast(msg)
    }

    fun sendTestNotification() {
        val context = getApplication<Application>()
        val sent = MatchweekNotificationHelper.sendTestNotification(
            context = context,
            settings = _reminderSettings.value,
            matchweekNumber = uiState.value.selectedMatchweek,
        )
        if (sent) {
            emitToast("Notification test envoyée ! Vérifiez la barre de notifications.")
        } else {
            emitToast("Autorisez d'abord les notifications dans les paramètres.")
        }
    }

    fun updateSearchQuery(query: String) {
        _filters.value = _filters.value.copy(searchQuery = query)
    }

    fun selectPositionFilter(position: Position?) {
        _filters.value = _filters.value.copy(position = position)
    }

    fun selectClubFilter(club: String?) {
        _filters.value = _filters.value.copy(club = club)
    }

    fun selectSortOption(sort: SortOption) {
        _filters.value = _filters.value.copy(sort = sort)
    }

    fun selectPlayersViewMode(mode: PlayersViewMode) {
        _filters.value = _filters.value.copy(viewMode = mode)
    }

    fun selectLeaderboardTab(tab: LeaderboardTab) {
        _filters.value = _filters.value.copy(leaderboardTab = tab)
    }

    fun selectMatchweek(number: Int) {
        _filters.value = _filters.value.copy(selectedMatchweek = number.coerceIn(1, 30))
    }

    fun selectMatchweeksTab(tab: MatchweeksTab) {
        _filters.value = _filters.value.copy(matchweeksTab = tab)
    }

    fun selectTransferOut(playerId: String?) {
        _filters.value = _filters.value.copy(transferOutPlayerId = playerId)
    }

    fun addClubPlayer(
        club: ClubEntity,
        name: String,
        position: Position,
        priceTnd: Long?,
    ) {
        viewModelScope.launch {
            handleResult(repository.addClubPlayer(club, name, position, priceTnd))
        }
    }

    fun onUserAuthenticated(user: FirebaseUser) {
        if (activeUserId == user.uid) return
        activeUserId = user.uid
        viewModelScope.launch {
            _isCloudSyncing.value = true
            _cloudSyncStatus.value = "Synchronisation avec le cloud…"
            repository.initializeSampleDataIfNeeded()
            when (val outcome = cloudSyncRepository.syncOnLogin(user)) {
                is CloudSyncOutcome.RestoredFromCloud -> {
                    _cloudSyncStatus.value = "Synchronisé • Compte restauré"
                    emitToast("Équipe « ${outcome.teamName} » restaurée depuis le cloud.")
                }
                is CloudSyncOutcome.MigratedLocalToCloud -> {
                    _cloudSyncStatus.value = "Synchronisé • Sauvegarde active"
                    if (outcome.usedExistingLocal) {
                        emitToast("Données locales migrées vers votre compte Google.")
                    } else {
                        emitToast("Compte cloud initialisé pour ${outcome.teamName}.")
                    }
                }
                is CloudSyncOutcome.Failed -> {
                    _cloudSyncStatus.value = "Mode hors ligne • Nouvelle tentative au prochain changement"
                    emitToast(outcome.messageFr)
                }
            }
            _isCloudSyncing.value = false
        }
    }

    fun signOut() {
        val context = getApplication<Application>()
        activeUserId = null
        _cloudSyncStatus.value = null
        viewModelScope.launch {
            signOutWithCredentialClear(context)
        }
    }

    private fun pushTeamInBackground() {
        val uid = activeUserId ?: return
        viewModelScope.launch {
            val res = cloudSyncRepository.pushTeamState(uid)
            _cloudSyncStatus.value = if (res.isSuccess) {
                "Sauvegardé dans le cloud"
            } else {
                res.exceptionOrNull()?.message?.takeIf { it.contains("verrouillé", ignoreCase = true) }?.let {
                    emitToast(it)
                }
                "Sauvegarde locale • Sync cloud en attente"
            }
        }
    }

    private fun pushLatestTransferInBackground() {
        val uid = activeUserId ?: return
        viewModelScope.launch {
            val latest = database.teamDao().getTransferLogsOnce().firstOrNull()
            if (latest != null) {
                cloudSyncRepository.pushTransferLog(uid, latest)
            }
        }
    }

    private fun pushAllLeaguesInBackground() {
        val uid = activeUserId ?: return
        viewModelScope.launch {
            val leagues = database.leagueDao().getPrivateLeaguesOnce()
            leagues.forEach { league ->
                val members = database.leagueDao().getMembersForLeague(league.id)
                cloudSyncRepository.pushLeague(uid, league, members)
            }
        }
    }

    fun selectFormation(formation: Formation) {
        viewModelScope.launch {
            _filters.value = _filters.value.copy(swapPendingPlayerId = null)
            val res = repository.selectFormation(formation)
            if (res is ActionResult.Success) pushTeamInBackground()
            handleResult(res)
        }
    }

    fun setCaptain(playerId: String) {
        viewModelScope.launch {
            val res = repository.setCaptain(playerId)
            if (res is ActionResult.Success) pushTeamInBackground()
            handleResult(res)
        }
    }

    fun setViceCaptain(playerId: String) {
        viewModelScope.launch {
            val res = repository.setViceCaptain(playerId)
            if (res is ActionResult.Success) pushTeamInBackground()
            handleResult(res)
        }
    }

    fun startOrCompleteSwap(playerId: String) {
        val pending = _filters.value.swapPendingPlayerId
        if (pending == null) {
            _filters.value = _filters.value.copy(swapPendingPlayerId = playerId)
            emitToast("Sélectionnez maintenant le joueur du même poste à échanger.")
        } else if (pending == playerId) {
            _filters.value = _filters.value.copy(swapPendingPlayerId = null)
        } else {
            viewModelScope.launch {
                val res = repository.swapStarterAndBench(pending, playerId)
                _filters.value = _filters.value.copy(swapPendingPlayerId = null)
                if (res is ActionResult.Success) pushTeamInBackground()
                handleResult(res)
            }
        }
    }

    fun cancelSwap() {
        _filters.value = _filters.value.copy(swapPendingPlayerId = null)
    }

    fun executeTransfer(outPlayerId: String, inPlayerId: String) {
        viewModelScope.launch {
            val res = repository.executeTransfer(outPlayerId, inPlayerId)
            if (res is ActionResult.Success) {
                _filters.value = _filters.value.copy(transferOutPlayerId = null)
                pushTeamInBackground()
                pushLatestTransferInBackground()
            }
            handleResult(res)
        }
    }

    fun updateTeamName(name: String) {
        viewModelScope.launch {
            val res = repository.updateTeamName(name)
            if (res is ActionResult.Success) {
                pushTeamInBackground()
                pushAllLeaguesInBackground()
            }
            handleResult(res)
        }
    }

    fun createPrivateLeague(name: String) {
        viewModelScope.launch {
            val res = repository.createPrivateLeague(name)
            if (res is ActionResult.Success) pushAllLeaguesInBackground()
            handleResult(res)
        }
    }

    fun joinLeagueByCode(code: String) {
        viewModelScope.launch {
            val res = repository.joinLeagueByCode(code)
            if (res is ActionResult.Success) pushAllLeaguesInBackground()
            handleResult(res)
        }
    }

    fun resetDemoTeam() {
        viewModelScope.launch {
            _filters.value = _filters.value.copy(
                swapPendingPlayerId = null,
                transferOutPlayerId = null,
            )
            val res = repository.resetDemoTeam()
            if (res is ActionResult.Success) pushTeamInBackground()
            handleResult(res)
        }
    }

    private fun handleResult(result: ActionResult) {
        when (result) {
            is ActionResult.Success -> emitToast(result.messageFr)
            is ActionResult.Error -> emitToast(result.messageFr)
        }
    }

    private fun emitToast(message: String) {
        _toastEvents.tryEmit(message)
    }
}

private data class QuadCoreData(
    val team: UserTeamEntity?,
    val players: List<PlayerEntity>,
    val members: List<TeamMemberEntity>,
    val logs: List<TransferLogEntity>,
)

private data class LeagueAndMatchData(
    val matchweeks: List<MatchweekEntity>,
    val fixtures: List<FixtureEntity>,
    val leaderboard: List<LeaderboardEntryEntity>,
    val leagues: List<PrivateLeagueEntity>,
    val leagueMembers: List<LeagueMemberEntity>,
)

private data class LockAndMeta(
    val reminderSettings: ReminderSettings,
    val hasPermission: Boolean,
    val nowMillis: Long,
    val remoteClubLocks: RemoteClubLockConfig?,
    val coaches: List<CoachEntity>,
    val playerHistory: List<PlayerMatchweekHistoryEntity>,
)
