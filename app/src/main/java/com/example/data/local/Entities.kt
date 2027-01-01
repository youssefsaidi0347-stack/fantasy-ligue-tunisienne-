package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "clubs")
data class ClubEntity(
    @PrimaryKey val code: String,
    val name: String,
    val shortName: String,
    val primaryColorHex: Long,
    val secondaryColorHex: Long,
    val logoUrl: String? = null,
    val isRosterVerified: Boolean = false,
    val rosterNote: String = "À vérifier",
    val sortOrder: Int = 0,
)

@Entity(tableName = "players")
data class PlayerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val shortName: String,
    val club: String,
    val clubCode: String,
    val clubColorHex: Long,
    val position: String, // Position enum name
    val priceTnd: Long?, // Fixed official price (admin-only); null => pending admin pricing
    val fantasyPoints: Int?, // Null => "À vérifier"
    val lastWeekPoints: Int?, // Null => "À vérifier"
    val goals: Int?, // Null => "À vérifier"
    val assists: Int?, // Null => "À vérifier"
    val cleanSheets: Int?, // Null => "À vérifier"
    val yellowCards: Int?, // Null => "À vérifier"
    val verificationStatus: String, // e.g. "À vérifier"
    val verificationNote: String = "",
    val shirtNumber: Int? = null,
    val redCards: Int? = null,
)

@Entity(tableName = "user_team")
data class UserTeamEntity(
    @PrimaryKey val id: Int = 1,
    val teamName: String,
    val managerName: String,
    val budgetTotalTnd: Long,
    val formationName: String,
    val captainPlayerId: String,
    val viceCaptainPlayerId: String,
    val freeTransfersRemaining: Int,
    val updatedAt: Long,
    val coachId: String? = null,
)

@Entity(tableName = "team_members")
data class TeamMemberEntity(
    @PrimaryKey val playerId: String,
    val isStarter: Boolean,
    val slotOrder: Int,
)

@Entity(tableName = "transfer_logs")
data class TransferLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val outPlayerId: String,
    val outPlayerName: String,
    val inPlayerId: String,
    val inPlayerName: String,
    val priceDeltaTnd: Long?, // Null if either player's price is "À vérifier"
    val matchweekNumber: Int,
    val timestamp: Long,
)

@Entity(tableName = "matchweeks")
data class MatchweekEntity(
    @PrimaryKey val number: Int,
    val label: String,
    val dateRange: String,
    val status: String, // "TERMINEE", "EN_COURS", "A_VENIR"
    val isCurrent: Boolean,
)

@Entity(tableName = "fixtures")
data class FixtureEntity(
    @PrimaryKey val id: String,
    val matchweekNumber: Int,
    val homeClub: String,
    val homeCode: String,
    val homeColorHex: Long,
    val awayClub: String,
    val awayCode: String,
    val awayColorHex: Long,
    val homeScore: Int?,
    val awayScore: Int?,
    val statusLabel: String,
    val kickoffLabel: String,
    val stadiumName: String,
    val performancesSummary: String,
)

@Entity(tableName = "leaderboard_entries")
data class LeaderboardEntryEntity(
    @PrimaryKey val id: String,
    val globalRank: Int,
    val previousGlobalRank: Int,
    val weeklyRank: Int,
    val teamName: String,
    val managerName: String,
    val favoriteClub: String,
    val weeklyPoints: Int,
    val totalPoints: Int,
    val isCurrentUser: Boolean,
)

@Entity(tableName = "private_leagues")
data class PrivateLeagueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val inviteCode: String,
    val adminName: String,
    val createdAt: Long,
)

@Entity(tableName = "league_members")
data class LeagueMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val leagueId: Long,
    val managerName: String,
    val teamName: String,
    val weeklyPoints: Int,
    val totalPoints: Int,
    val isCurrentUser: Boolean,
)

@Entity(tableName = "processed_match_events")
data class ProcessedMatchEventEntity(
    @PrimaryKey val eventKey: String,
    val fixtureId: String,
    val eventType: String,
    val teamCode: String?,
    val playerName: String?,
    val assistName: String?,
    val minuteLabel: String?,
    val pointsAwarded: Int,
    val recordedAt: Long,
)

@Entity(tableName = "coaches")
data class CoachEntity(
    @PrimaryKey val id: String,
    val clubCode: String,
    val clubName: String,
    val clubColorHex: Long,
    val name: String,
    val priceTnd: Long,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val status: String, // "VERIFIED" or "DEPARTURE_UNCONFIRMED"
    val statusNote: String,
    val verifiedAt: String,
    val sourcesCsv: String,
    val updatedAt: Long,
)

@Entity(
    tableName = "player_matchweek_history",
    primaryKeys = ["playerId", "matchweek"],
)
data class PlayerMatchweekHistoryEntity(
    val playerId: String,
    val matchweek: Int,
    val points: Int?,
    val status: String, // "VERIFIED" or "UNAVAILABLE"
    val goals: Int = 0,
    val assists: Int = 0,
    val yellowCards: Int = 0,
    val redCards: Int = 0,
    val cleanSheet: Boolean = false,
    val teamWinBonus: Boolean = false,
    val source: String = "",
    val updatedAt: Long = 0L,
)
