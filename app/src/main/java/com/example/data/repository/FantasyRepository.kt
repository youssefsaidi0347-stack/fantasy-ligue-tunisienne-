package com.example.data.repository

import com.example.data.local.ClubEntity
import com.example.data.local.CoachEntity
import com.example.data.local.FixtureEntity
import com.example.data.local.LeagueMemberEntity
import com.example.data.local.LeaderboardEntryEntity
import com.example.data.local.MatchweekEntity
import com.example.data.local.PlayerEntity
import com.example.data.local.PlayerMatchweekHistoryEntity
import com.example.data.local.PrivateLeagueEntity
import com.example.data.local.TeamMemberEntity
import com.example.data.local.TransferLogEntity
import com.example.data.local.UserTeamEntity
import com.example.data.model.Formation
import com.example.data.model.Position
import kotlinx.coroutines.flow.Flow

sealed interface ActionResult {
    data class Success(val messageFr: String) : ActionResult
    data class Error(val messageFr: String) : ActionResult
}

data class GoalAlertEvent(
    val fixtureId: String,
    val matchweekNumber: Int,
    val scoringClubName: String,
    val homeClub: String,
    val awayClub: String,
    val homeScore: Int,
    val awayScore: Int,
    val scorerName: String?,
    val assistName: String? = null,
    val minuteLabel: String?,
)

sealed interface SyncLiveResult {
    data class Updated(
        val liveMatchesCount: Int,
        val updatedFixturesCount: Int,
        val goalsDetectedCount: Int,
    ) : SyncLiveResult

    data class Unavailable(
        val reasonFr: String,
        val isUnconfigured: Boolean = false,
    ) : SyncLiveResult
}

/**
 * Interface d'accès aux données fantasy — connectée à la source en direct API-Football v3
 * (avec bascule honnête vers « Données indisponibles » si la clé ou le réseau manque).
 */
interface FantasyRepository {
    val clubEntities: Flow<List<ClubEntity>>
    val players: Flow<List<PlayerEntity>>
    val userTeam: Flow<UserTeamEntity?>
    val teamMembers: Flow<List<TeamMemberEntity>>
    val transferLogs: Flow<List<TransferLogEntity>>
    val matchweeks: Flow<List<MatchweekEntity>>
    val fixtures: Flow<List<FixtureEntity>>
    val leaderboard: Flow<List<LeaderboardEntryEntity>>
    val privateLeagues: Flow<List<PrivateLeagueEntity>>
    val allLeagueMembers: Flow<List<LeagueMemberEntity>>
    val coaches: Flow<List<CoachEntity>>
    val playerHistory: Flow<List<PlayerMatchweekHistoryEntity>>

    suspend fun initializeSampleDataIfNeeded()
    suspend fun updateTeamName(newName: String): ActionResult
    suspend fun updatePlayerPrice(playerId: String, priceTnd: Long?): ActionResult
    suspend fun addClubPlayer(club: ClubEntity, name: String, position: Position, priceTnd: Long?): ActionResult
    suspend fun selectFormation(formation: Formation): ActionResult
    suspend fun setCaptain(playerId: String): ActionResult
    suspend fun setViceCaptain(playerId: String): ActionResult
    suspend fun swapStarterAndBench(playerAId: String, playerBId: String): ActionResult
    suspend fun executeTransfer(outPlayerId: String, inPlayerId: String): ActionResult
    suspend fun selectCoach(coachId: String?): ActionResult
    suspend fun saveCoachOverrideLocal(
        coachId: String,
        name: String,
        clubCode: String,
        priceTnd: Long,
        wins: Int,
        draws: Int,
        losses: Int,
        statusNote: String,
    ): ActionResult
    suspend fun createPrivateLeague(name: String): ActionResult
    suspend fun joinLeagueByCode(inviteCode: String): ActionResult
    suspend fun resetDemoTeam(): ActionResult
    suspend fun syncLiveFixtures(onGoalScored: (GoalAlertEvent) -> Unit = {}): SyncLiveResult
    fun updateRemoteClubLockConfig(config: com.example.data.model.RemoteClubLockConfig?) {}
}
