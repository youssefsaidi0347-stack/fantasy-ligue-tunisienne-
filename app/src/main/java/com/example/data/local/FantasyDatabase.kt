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
    ],
    version = 4,
    exportSchema = false,
)
abstract class FantasyDatabase : RoomDatabase() {
    abstract fun clubDao(): ClubDao
    abstract fun playerDao(): PlayerDao
    abstract fun teamDao(): TeamDao
    abstract fun matchweekDao(): MatchweekDao
    abstract fun leagueDao(): LeagueDao
    abstract fun processedMatchEventDao(): ProcessedMatchEventDao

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

        fun getInstance(context: Context): FantasyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FantasyDatabase::class.java,
                    "fantasy_ligue_tunisienne.db",
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
