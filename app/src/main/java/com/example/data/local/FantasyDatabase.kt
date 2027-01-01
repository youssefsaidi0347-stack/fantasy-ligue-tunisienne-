package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ClubEntity::class,
        PlayerEntity::class,
        UserTeamEntity::class,
        TeamMemberEntity::class,
        TransferLogEntity::class,
        MatchweekEntity::class,
        FixtureEntity::class,
        LeaderboardEntryEntity::class,
        PrivateLeagueEntity::class,
        LeagueMemberEntity::class,
        ProcessedMatchEventEntity::class,
        CoachEntity::class,
        PlayerMatchweekHistoryEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class FantasyDatabase : RoomDatabase() {
    abstract fun clubDao(): ClubDao
    abstract fun playerDao(): PlayerDao
    abstract fun teamDao(): TeamDao
    abstract fun matchweekDao(): MatchweekDao
    abstract fun leagueDao(): LeagueDao
    abstract fun processedMatchEventDao(): ProcessedMatchEventDao
    abstract fun coachDao(): CoachDao
    abstract fun playerHistoryDao(): PlayerHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: FantasyDatabase? = null

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `clubs` (
                        `code` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `shortName` TEXT NOT NULL,
                        `primaryColorHex` INTEGER NOT NULL,
                        `secondaryColorHex` INTEGER NOT NULL,
                        `logoUrl` TEXT,
                        `isRosterVerified` INTEGER NOT NULL,
                        `rosterNote` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        PRIMARY KEY(`code`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `processed_match_events` (
                        `eventKey` TEXT NOT NULL,
                        `fixtureId` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `teamCode` TEXT,
                        `playerName` TEXT,
                        `assistName` TEXT,
                        `minuteLabel` TEXT,
                        `pointsAwarded` INTEGER NOT NULL,
                        `recordedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`eventKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `coaches` (
                        `id` TEXT NOT NULL,
                        `clubCode` TEXT NOT NULL,
                        `clubName` TEXT NOT NULL,
                        `clubColorHex` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `priceTnd` INTEGER NOT NULL,
                        `wins` INTEGER NOT NULL,
                        `draws` INTEGER NOT NULL,
                        `losses` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `statusNote` TEXT NOT NULL,
                        `verifiedAt` TEXT NOT NULL,
                        `sourcesCsv` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `player_matchweek_history` (
                        `playerId` TEXT NOT NULL,
                        `matchweek` INTEGER NOT NULL,
                        `points` INTEGER,
                        `status` TEXT NOT NULL,
                        `goals` INTEGER NOT NULL,
                        `assists` INTEGER NOT NULL,
                        `yellowCards` INTEGER NOT NULL,
                        `redCards` INTEGER NOT NULL,
                        `cleanSheet` INTEGER NOT NULL,
                        `teamWinBonus` INTEGER NOT NULL,
                        `source` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`playerId`, `matchweek`)
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE `user_team` ADD COLUMN `coachId` TEXT")
                db.execSQL("ALTER TABLE `players` ADD COLUMN `redCards` INTEGER")
            }
        }

        fun getInstance(context: Context): FantasyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FantasyDatabase::class.java,
                    "fantasy_ligue_tunisienne.db",
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
