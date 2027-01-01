package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ClubDao {
    @Query("SELECT * FROM clubs ORDER BY sortOrder ASC, name ASC")
    fun observeAllClubs(): Flow<List<ClubEntity>>

    @Query("SELECT COUNT(*) FROM clubs")
    suspend fun countClubs(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(clubs: List<ClubEntity>)
}

@Dao
interface PlayerDao {
    @Query("SELECT * FROM players ORDER BY club ASC, position ASC, name ASC")
    fun observeAllPlayers(): Flow<List<PlayerEntity>>

    @Query("SELECT * FROM players")
    suspend fun getAllPlayersOnce(): List<PlayerEntity>

    @Query("SELECT * FROM players WHERE id = :id LIMIT 1")
    suspend fun getPlayerById(id: String): PlayerEntity?

    @Query("SELECT COUNT(*) FROM players")
    suspend fun countPlayers(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(players: List<PlayerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlayer(player: PlayerEntity)

    @Query("DELETE FROM players")
    suspend fun clearAll()

    @Query("UPDATE players SET priceTnd = :priceTnd WHERE id = :playerId")
    suspend fun updatePlayerPrice(playerId: String, priceTnd: Long?)

    @Query(
        """
        UPDATE players
        SET name = :name,
            shortName = :shortName,
            priceTnd = :priceTnd
        WHERE id = :playerId
        """
    )
    suspend fun updatePlayerNameAndPrice(
        playerId: String,
        name: String,
        shortName: String,
        priceTnd: Long,
    )

    @Query(
        """
        UPDATE players
        SET club = :club,
            clubCode = :clubCode,
            clubColorHex = :clubColorHex,
            position = :position,
            verificationStatus = :verificationStatus,
            verificationNote = :verificationNote
        WHERE id = :playerId
        """
    )
    suspend fun updatePlayerRosterMetadata(
        playerId: String,
        club: String,
        clubCode: String,
        clubColorHex: Long,
        position: String,
        verificationStatus: String,
        verificationNote: String,
    )

    @Query(
        """
        UPDATE players
        SET fantasyPoints = :fantasyPoints,
            lastWeekPoints = :lastWeekPoints,
            goals = :goals,
            assists = :assists,
            yellowCards = :yellowCards,
            cleanSheets = :cleanSheets
        WHERE id = :playerId
        """
    )
    suspend fun updatePlayerStats(
        playerId: String,
        fantasyPoints: Int,
        lastWeekPoints: Int,
        goals: Int,
        assists: Int,
        yellowCards: Int,
        cleanSheets: Int,
    )

    @Query(
        """
        UPDATE players
        SET fantasyPoints = :fantasyPoints,
            lastWeekPoints = :lastWeekPoints,
            goals = :goals,
            assists = :assists,
            yellowCards = :yellowCards,
            redCards = :redCards,
            cleanSheets = :cleanSheets
        WHERE id = :playerId
        """
    )
    suspend fun updatePlayerStatsV5(
        playerId: String,
        fantasyPoints: Int,
        lastWeekPoints: Int,
        goals: Int,
        assists: Int,
        yellowCards: Int,
        redCards: Int,
        cleanSheets: Int,
    )
}

@Dao
interface TeamDao {
    @Query("SELECT * FROM user_team WHERE id = 1 LIMIT 1")
    fun observeUserTeam(): Flow<UserTeamEntity?>

    @Query("SELECT * FROM user_team WHERE id = 1 LIMIT 1")
    suspend fun getUserTeamOnce(): UserTeamEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserTeam(team: UserTeamEntity)

    @Query("SELECT * FROM team_members ORDER BY isStarter DESC, slotOrder ASC")
    fun observeTeamMembers(): Flow<List<TeamMemberEntity>>

    @Query("SELECT * FROM team_members ORDER BY isStarter DESC, slotOrder ASC")
    suspend fun getTeamMembersOnce(): List<TeamMemberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeamMembers(members: List<TeamMemberEntity>)

    @Query("DELETE FROM team_members")
    suspend fun clearTeamMembers()

    @Query("DELETE FROM team_members WHERE playerId = :playerId")
    suspend fun removeTeamMember(playerId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeamMember(member: TeamMemberEntity)

    @Query("SELECT * FROM transfer_logs ORDER BY timestamp DESC LIMIT 20")
    fun observeTransferLogs(): Flow<List<TransferLogEntity>>

    @Query("SELECT * FROM transfer_logs ORDER BY timestamp DESC LIMIT 100")
    suspend fun getTransferLogsOnce(): List<TransferLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransferLog(log: TransferLogEntity)

    @Query("DELETE FROM transfer_logs")
    suspend fun clearTransferLogs()

    @Query("UPDATE user_team SET coachId = :coachId, updatedAt = :updatedAt WHERE id = 1")
    suspend fun updateCoachId(coachId: String?, updatedAt: Long)
}

@Dao
interface MatchweekDao {
    @Query("SELECT * FROM matchweeks ORDER BY number ASC")
    fun observeMatchweeks(): Flow<List<MatchweekEntity>>

    @Query("SELECT * FROM fixtures ORDER BY matchweekNumber ASC, id ASC")
    fun observeAllFixtures(): Flow<List<FixtureEntity>>

    @Query("SELECT COUNT(*) FROM matchweeks")
    suspend fun countMatchweeks(): Int

    @Query("SELECT * FROM matchweeks ORDER BY number ASC")
    suspend fun getMatchweeksOnce(): List<MatchweekEntity>

    @Query("SELECT * FROM fixtures ORDER BY matchweekNumber ASC, id ASC")
    suspend fun getFixturesOnce(): List<FixtureEntity>

    @Query(
        """
        UPDATE fixtures
        SET homeScore = :homeScore,
            awayScore = :awayScore,
            statusLabel = :statusLabel,
            stadiumName = :stadiumName,
            performancesSummary = :performancesSummary
        WHERE id = :fixtureId
        """
    )
    suspend fun updateFixtureLiveState(
        fixtureId: String,
        homeScore: Int?,
        awayScore: Int?,
        statusLabel: String,
        stadiumName: String,
        performancesSummary: String,
    )

    @Query("UPDATE matchweeks SET status = :status WHERE number = :matchweekNumber")
    suspend fun updateMatchweekStatus(matchweekNumber: Int, status: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatchweeks(matchweeks: List<MatchweekEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFixtures(fixtures: List<FixtureEntity>)

    @Query("DELETE FROM fixtures")
    suspend fun clearFixtures()

    @Query("DELETE FROM matchweeks")
    suspend fun clearMatchweeks()
}

@Dao
interface LeagueDao {
    @Query("SELECT * FROM leaderboard_entries ORDER BY totalPoints DESC")
    fun observeLeaderboard(): Flow<List<LeaderboardEntryEntity>>

    @Query("SELECT COUNT(*) FROM leaderboard_entries")
    suspend fun countLeaderboard(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLeaderboard(entries: List<LeaderboardEntryEntity>)

    @Query("DELETE FROM leaderboard_entries")
    suspend fun clearLeaderboard()

    @Query("SELECT * FROM private_leagues ORDER BY createdAt DESC")
    fun observePrivateLeagues(): Flow<List<PrivateLeagueEntity>>

    @Query("SELECT * FROM private_leagues ORDER BY createdAt DESC")
    suspend fun getPrivateLeaguesOnce(): List<PrivateLeagueEntity>

    @Query("SELECT * FROM private_leagues WHERE UPPER(inviteCode) = UPPER(:code) LIMIT 1")
    suspend fun findLeagueByCode(code: String): PrivateLeagueEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLeague(league: PrivateLeagueEntity): Long

    @Query("DELETE FROM private_leagues")
    suspend fun clearPrivateLeagues()

    @Query("SELECT * FROM league_members ORDER BY totalPoints DESC")
    fun observeAllLeagueMembers(): Flow<List<LeagueMemberEntity>>

    @Query("SELECT * FROM league_members WHERE leagueId = :leagueId")
    suspend fun getMembersForLeague(leagueId: Long): List<LeagueMemberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLeagueMembers(members: List<LeagueMemberEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLeagueMember(member: LeagueMemberEntity)

    @Query("DELETE FROM league_members")
    suspend fun clearLeagueMembers()

    @Update
    suspend fun updateLeagueMember(member: LeagueMemberEntity)

    @Query("UPDATE league_members SET teamName = :teamName, totalPoints = :totalPoints, weeklyPoints = :weeklyPoints WHERE isCurrentUser = 1")
    suspend fun syncCurrentUserInLeagues(teamName: String, totalPoints: Int, weeklyPoints: Int)

    @Query("UPDATE leaderboard_entries SET teamName = :teamName, totalPoints = :totalPoints, weeklyPoints = :weeklyPoints WHERE isCurrentUser = 1")
    suspend fun syncCurrentUserInLeaderboard(teamName: String, totalPoints: Int, weeklyPoints: Int)

    @Query("SELECT COUNT(*) FROM private_leagues")
    suspend fun countPrivateLeagues(): Int
}

@Dao
interface ProcessedMatchEventDao {
    @Query("SELECT EXISTS(SELECT 1 FROM processed_match_events WHERE eventKey = :eventKey)")
    suspend fun exists(eventKey: String): Boolean

    @Query("SELECT eventKey FROM processed_match_events WHERE fixtureId = :fixtureId")
    suspend fun getKeysForFixture(fixtureId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(event: ProcessedMatchEventEntity): Long
}

@Dao
interface CoachDao {
    @Query("SELECT * FROM coaches ORDER BY priceTnd DESC, name ASC")
    fun observeAllCoaches(): Flow<List<CoachEntity>>

    @Query("SELECT * FROM coaches ORDER BY priceTnd DESC, name ASC")
    suspend fun getAllCoachesOnce(): List<CoachEntity>

    @Query("SELECT * FROM coaches WHERE id = :id LIMIT 1")
    suspend fun getCoachById(id: String): CoachEntity?

    @Query("SELECT COUNT(*) FROM coaches")
    suspend fun countCoaches(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(coaches: List<CoachEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCoach(coach: CoachEntity)
}

@Dao
interface PlayerHistoryDao {
    @Query("SELECT * FROM player_matchweek_history ORDER BY matchweek ASC")
    fun observeAllHistory(): Flow<List<PlayerMatchweekHistoryEntity>>

    @Query("SELECT * FROM player_matchweek_history WHERE playerId = :playerId ORDER BY matchweek ASC")
    fun observeHistoryForPlayer(playerId: String): Flow<List<PlayerMatchweekHistoryEntity>>

    @Query("SELECT * FROM player_matchweek_history WHERE playerId = :playerId AND matchweek = :matchweek LIMIT 1")
    suspend fun getEntryOnce(playerId: String, matchweek: Int): PlayerMatchweekHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: PlayerMatchweekHistoryEntity)
}
