package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.live.ApiFixtureEvent
import com.example.data.live.ApiFixtureLineup
import com.example.data.live.FantasyScoringEngine
import com.example.data.local.CoachesSeedData
import com.example.data.local.FantasyDatabase
import com.example.data.local.PlayerEntity
import com.example.data.local.SampleDataProvider
import com.example.data.model.CoachRules
import com.example.data.model.CoachStatus
import com.example.data.model.Position
import com.example.data.model.SquadRules
import com.example.data.repository.ActionResult
import com.example.data.repository.LocalFantasyRepository
import com.example.leaderboard.GlobalLeaderboardRules
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CoachesAndScoringTest {

    private fun testPlayer(
        id: String,
        name: String,
        clubCode: String = "EST",
        position: String = "MID",
    ) = PlayerEntity(
        id = id,
        name = name,
        shortName = name.substringAfterLast(' '),
        club = clubCode,
        clubCode = clubCode,
        clubColorHex = 0xFFD9262E,
        position = position,
        priceTnd = 5_000_000L,
        fantasyPoints = 0,
        lastWeekPoints = 0,
        goals = 0,
        assists = 0,
        cleanSheets = 0,
        yellowCards = 0,
        verificationStatus = "Vérifié",
    )

    @Test
    fun catalogPreservesExact477PlayersAnd16ClubsAnd16VerifiedCoaches() {
        assertEquals(477, SampleDataProvider.players.size)
        assertEquals(16, SampleDataProvider.allClubEntities.size)
        assertEquals(16, CoachesSeedData.SEED_COACHES.size)

        val eshs = CoachesSeedData.SEED_COACHES.firstOrNull { it.clubCode == "ESHS" }
        assertNotNull(eshs)
        assertEquals("Chiheb Ellili", eshs!!.name)

        val psse = CoachesSeedData.SEED_COACHES.firstOrNull { it.clubCode == "PSSE" }
        assertNotNull(psse)
        assertEquals("Yousri Ben Kahla", psse!!.name)
        assertEquals(CoachStatus.DEPARTURE_UNCONFIRMED, psse.status)

        val asm = CoachesSeedData.SEED_COACHES.first { it.clubCode == "ASM" }
        assertEquals("Chokri Khatoui", asm.name)
        val cshl = CoachesSeedData.SEED_COACHES.first { it.clubCode == "CSHL" }
        assertEquals("Khaled Mouelhi", cshl.name)
        val ess = CoachesSeedData.SEED_COACHES.first { it.clubCode == "ESS" }
        assertEquals("Lassaâd Dridi", ess.name)
        val ob = CoachesSeedData.SEED_COACHES.first { it.clubCode == "OB" }
        assertEquals("Tarek Jarraya", ob.name)
    }

    @Test
    fun scoringAppliesNewCardRulesAndCapsSecondYellowToMinus4() {
        val player = testPlayer("est_mid_01", "Houssem Tka")
        val roster = listOf(player)

        assertEquals(-2, FantasyScoringEngine.YELLOW_CARD_POINTS)
        assertEquals(-4, FantasyScoringEngine.RED_CARD_POINTS)
        assertEquals(5, FantasyScoringEngine.TEAM_WIN_POINTS)

        // Single yellow = -2
        val yellowOnly = FantasyScoringEngine.computeUpdatesFromEvents(
            roster,
            listOf(ApiFixtureEvent(25, null, "EST", "Houssem Tka", null, "Card", "Yellow Card")),
        )
        assertEquals(-2, yellowOnly.single().pointsDelta)
        assertEquals(1, yellowOnly.single().yellowCardsDelta)

        // Direct red = -4
        val redOnly = FantasyScoringEngine.computeUpdatesFromEvents(
            roster,
            listOf(ApiFixtureEvent(60, null, "EST", "Houssem Tka", null, "Card", "Red Card")),
        )
        assertEquals(-4, redOnly.single().pointsDelta)
        assertEquals(1, redOnly.single().redCardsDelta)

        // First yellow (-2) + Second Yellow card + trailing Red Card => MUST total -4 (never -6 or -8)
        val secondYellowSequence = listOf(
            ApiFixtureEvent(20, null, "EST", "Houssem Tka", null, "Card", "Yellow Card"),
            ApiFixtureEvent(74, null, "EST", "Houssem Tka", null, "Card", "Second Yellow card"),
            ApiFixtureEvent(74, null, "EST", "Houssem Tka", null, "Card", "Red Card"),
        )
        val combined = FantasyScoringEngine.computeUpdatesFromEvents(roster, secondYellowSequence)
        assertEquals(-4, combined.single().pointsDelta)
        assertEquals(1, combined.single().yellowCardsDelta)
        assertEquals(1, combined.single().redCardsDelta)
    }

    @Test
    fun logicalMatchKeyPreventsDuplicatePointsAcrossChangedApiFixtureId() {
        val player = testPlayer("est_fwd_01", "Youssef Belaili", position = "FWD")
        val roster = listOf(player)
        val ev = ApiFixtureEvent(45, null, "EST", "Youssef Belaili", null, "Goal", "Normal Goal")
        val logicalKey = FantasyScoringEngine.buildLogicalMatchKey(12, "EST", "CA")

        val processed = mutableSetOf<String>()
        val firstRun = FantasyScoringEngine.computeFixtureEventsWithDedupe(
            players = roster,
            events = listOf(ev),
            apiFixtureId = 1001L,
            logicalMatchKey = logicalKey,
            existingProcessedKeys = processed,
        )
        assertEquals(6, firstRun.deltas.sumOf { it.pointsDelta })

        // Replay with a DIFFERENT apiFixtureId for the same logical match
        val secondRun = FantasyScoringEngine.computeFixtureEventsWithDedupe(
            players = roster,
            events = listOf(ev),
            apiFixtureId = 9999L,
            logicalMatchKey = logicalKey,
            existingProcessedKeys = processed,
        )
        assertTrue(secondRun.deltas.isEmpty())
    }

    @Test
    fun teamWinBonusRequiresConfirmedLineupAndExcludesUnusedBench() {
        val roster = (1..7).map { i -> testPlayer("est_p_$i", "Starter $i") } +
            listOf(
                testPlayer("est_sub_in", "Sub Entered"),
                testPlayer("est_sub_unused", "Sub Unused"),
            )
        val events = listOf(
            // API-Football v3: playerName=leaving, assistName=entering
            ApiFixtureEvent(70, null, "EST", "Starter 7", "Sub Entered", "subst", "Substitution 1"),
        )
        val logicalKey = FantasyScoringEngine.buildLogicalMatchKey(12, "EST", "ESS")

        // 1. Missing lineup => ZERO bonus (no estimated bonus)
        val missingConfirmed = FantasyScoringEngine.extractConfirmedParticipants(emptyList(), events, "EST")
        assertTrue(missingConfirmed.isEmpty())
        assertTrue(
            FantasyScoringEngine.computeTeamWinUpdates(roster, "EST", missingConfirmed, logicalKey, emptySet()).isEmpty()
        )

        // 2. Incomplete lineup (< 7 starters) => ZERO bonus
        val shortLineup = listOf(ApiFixtureLineup("EST", listOf("Starter 1", "Starter 2"), listOf("Sub Entered")))
        assertTrue(FantasyScoringEngine.extractConfirmedParticipants(shortLineup, events, "EST").isEmpty())

        // 3. Valid lineup => 7 starters + entering sub get +5; unused bench gets 0
        val validLineup = listOf(
            ApiFixtureLineup(
                teamCode = "EST",
                startXI = (1..7).map { "Starter $it" },
                substitutes = listOf("Sub Entered", "Sub Unused"),
            )
        )
        val confirmed = FantasyScoringEngine.extractConfirmedParticipants(validLineup, events, "EST")
        val updates = FantasyScoringEngine.computeTeamWinUpdates(roster, "EST", confirmed, logicalKey, emptySet())
        val awardedIds = updates.map { it.delta.playerId }.toSet()

        assertEquals(8, updates.size)
        assertTrue(awardedIds.contains("est_sub_in"))
        assertTrue(!awardedIds.contains("est_sub_unused"))
        assertTrue(updates.all { it.delta.pointsDelta == 5 })

        // Re-running with processed keys produces zero duplicates
        val processed = updates.map { it.eventKey }.toSet()
        assertTrue(
            FantasyScoringEngine.computeTeamWinUpdates(roster, "EST", confirmed, logicalKey, processed).isEmpty()
        )
    }

    @Test
    fun roomMigration4To5IsStrictlyNonDestructive() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_4_5.db"
        val dbFile: File = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        // Create a real v4 SQLite database with existing user data
        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawDb.execSQL("CREATE TABLE `clubs` (`code` TEXT NOT NULL, `name` TEXT NOT NULL, `shortName` TEXT NOT NULL, `primaryColorHex` INTEGER NOT NULL, `secondaryColorHex` INTEGER NOT NULL, `logoUrl` TEXT, `isRosterVerified` INTEGER NOT NULL, `rosterNote` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`code`))")
        rawDb.execSQL("CREATE TABLE `players` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `shortName` TEXT NOT NULL, `club` TEXT NOT NULL, `clubCode` TEXT NOT NULL, `clubColorHex` INTEGER NOT NULL, `position` TEXT NOT NULL, `priceTnd` INTEGER, `fantasyPoints` INTEGER, `lastWeekPoints` INTEGER, `goals` INTEGER, `assists` INTEGER, `cleanSheets` INTEGER, `yellowCards` INTEGER, `verificationStatus` TEXT NOT NULL, `verificationNote` TEXT NOT NULL, `shirtNumber` INTEGER, PRIMARY KEY(`id`))")
        rawDb.execSQL("CREATE TABLE `user_team` (`id` INTEGER NOT NULL, `teamName` TEXT NOT NULL, `managerName` TEXT NOT NULL, `budgetTotalTnd` INTEGER NOT NULL, `formationName` TEXT NOT NULL, `captainPlayerId` TEXT NOT NULL, `viceCaptainPlayerId` TEXT NOT NULL, `freeTransfersRemaining` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        rawDb.execSQL("CREATE TABLE `team_members` (`playerId` TEXT NOT NULL, `isStarter` INTEGER NOT NULL, `slotOrder` INTEGER NOT NULL, PRIMARY KEY(`playerId`))")
        rawDb.execSQL("CREATE TABLE `transfer_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `outPlayerId` TEXT NOT NULL, `outPlayerName` TEXT NOT NULL, `inPlayerId` TEXT NOT NULL, `inPlayerName` TEXT NOT NULL, `priceDeltaTnd` INTEGER, `matchweekNumber` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL)")
        rawDb.execSQL("CREATE TABLE `matchweeks` (`number` INTEGER NOT NULL, `label` TEXT NOT NULL, `dateRange` TEXT NOT NULL, `status` TEXT NOT NULL, `isCurrent` INTEGER NOT NULL, PRIMARY KEY(`number`))")
        rawDb.execSQL("CREATE TABLE `fixtures` (`id` TEXT NOT NULL, `matchweekNumber` INTEGER NOT NULL, `homeClub` TEXT NOT NULL, `homeCode` TEXT NOT NULL, `homeColorHex` INTEGER NOT NULL, `awayClub` TEXT NOT NULL, `awayCode` TEXT NOT NULL, `awayColorHex` INTEGER NOT NULL, `homeScore` INTEGER, `awayScore` INTEGER, `statusLabel` TEXT NOT NULL, `kickoffLabel` TEXT NOT NULL, `stadiumName` TEXT NOT NULL, `performancesSummary` TEXT NOT NULL, PRIMARY KEY(`id`))")
        rawDb.execSQL("CREATE TABLE `leaderboard_entries` (`id` TEXT NOT NULL, `globalRank` INTEGER NOT NULL, `previousGlobalRank` INTEGER NOT NULL, `weeklyRank` INTEGER NOT NULL, `teamName` TEXT NOT NULL, `managerName` TEXT NOT NULL, `favoriteClub` TEXT NOT NULL, `weeklyPoints` INTEGER NOT NULL, `totalPoints` INTEGER NOT NULL, `isCurrentUser` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        rawDb.execSQL("CREATE TABLE `private_leagues` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `inviteCode` TEXT NOT NULL, `adminName` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
        rawDb.execSQL("CREATE TABLE `league_members` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `leagueId` INTEGER NOT NULL, `managerName` TEXT NOT NULL, `teamName` TEXT NOT NULL, `weeklyPoints` INTEGER NOT NULL, `totalPoints` INTEGER NOT NULL, `isCurrentUser` INTEGER NOT NULL)")
        rawDb.execSQL("CREATE TABLE `processed_match_events` (`eventKey` TEXT NOT NULL, `fixtureId` TEXT NOT NULL, `eventType` TEXT NOT NULL, `teamCode` TEXT, `playerName` TEXT, `assistName` TEXT, `minuteLabel` TEXT, `pointsAwarded` INTEGER NOT NULL, `recordedAt` INTEGER NOT NULL, PRIMARY KEY(`eventKey`))")

        rawDb.execSQL("INSERT INTO `user_team` VALUES (1, 'Aigles de Tunis', 'Youssef', 100000000, 'F_433', 'est_fwd_01', 'ca_mid_01', 2, 1700000000000)")
        rawDb.execSQL("INSERT INTO `players` VALUES ('est_fwd_01', 'Youssef Belaili', 'Belaili', 'Espérance de Tunis', 'EST', 0, 'FWD', 11000000, 42, 8, 5, 4, 0, 1, 'Vérifié', '', 10)")
        rawDb.execSQL("INSERT INTO `team_members` VALUES ('est_fwd_01', 1, 0)")
        rawDb.execSQL("INSERT INTO `transfer_logs` (`outPlayerId`,`outPlayerName`,`inPlayerId`,`inPlayerName`,`priceDeltaTnd`,`matchweekNumber`,`timestamp`) VALUES ('a','A','est_fwd_01','Youssef Belaili',500000,3,1700000000000)")
        rawDb.execSQL("INSERT INTO `processed_match_events` VALUES ('mw_1|EST|CA|goal|normal|EST|12|0|belaili|', 'fx_1', 'Goal', 'EST', 'Belaili', NULL, '12''', 6, 1700000000000)")
        rawDb.version = 4
        rawDb.close()

        // Open with Room v5 + MIGRATION_4_5 (NO destructive fallback!)
        val migratedDb = Room.databaseBuilder(context, FantasyDatabase::class.java, dbName)
            .addMigrations(FantasyDatabase.MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()

        runTest {
            val team = migratedDb.teamDao().getUserTeamOnce()
            assertNotNull(team)
            assertEquals("Aigles de Tunis", team!!.teamName)
            assertNull(team.coachId)

            val player = migratedDb.playerDao().getPlayerById("est_fwd_01")
            assertNotNull(player)
            assertEquals(42, player!!.fantasyPoints)
            assertNull(player.redCards)

            assertEquals(1, migratedDb.teamDao().getTeamMembersOnce().size)
            assertEquals(1, migratedDb.teamDao().getTransferLogsOnce().size)
            assertTrue(migratedDb.processedMatchEventDao().exists("mw_1|EST|CA|goal|normal|EST|12|0|belaili|"))
            assertEquals(0, migratedDb.coachDao().countCoaches())
        }

        migratedDb.close()
        dbFile.delete()
    }

    @Test
    fun coachIsExcludedFromMax3PerClubQuotaAndRespectsBudgetAndTransfers() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FantasyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val farFutureNow = 1_500_000_000_000L // keeps all clubs unlocked
        val repo = LocalFantasyRepository(db, nowMillisProvider = { farFutureNow })
        repo.initializeSampleDataIfNeeded()

        assertEquals(16, db.coachDao().countCoaches())
        val teamBefore = db.teamDao().getUserTeamOnce()!!
        val members = db.teamDao().getTeamMembersOnce()
        val playersById = db.playerDao().getAllPlayersOnce().associateBy { it.id }

        // Find a club that already has 3 players in default squad (or pick EST which has up to 3)
        val clubCounts = SquadRules.clubCounts(members.mapNotNull { playersById[it.playerId]?.clubCode })
        val clubWithThreeCode = clubCounts.entries.firstOrNull { it.value >= 3 }?.key
        val targetCoach = if (clubWithThreeCode != null) {
            db.coachDao().getAllCoachesOnce().first { it.clubCode.lowercase() == clubWithThreeCode }
        } else {
            db.coachDao().getCoachById("coach_est")!!
        }

        val initialFreeTransfers = teamBefore.freeTransfersRemaining
        val pickResult = repo.selectCoach(targetCoach.id)
        assertTrue("Expected coach selection to succeed hors-quota: $pickResult", pickResult is ActionResult.Success)
        assertEquals(targetCoach.id, db.teamDao().getUserTeamOnce()!!.coachId)
        assertEquals(initialFreeTransfers, db.teamDao().getUserTeamOnce()!!.freeTransfersRemaining)

        // Switching to another coach consumes 1 free transfer
        val otherCoach = db.coachDao().getAllCoachesOnce().first { it.id != targetCoach.id && it.priceTnd <= 4_000_000L }
        val switchResult = repo.selectCoach(otherCoach.id)
        assertTrue(switchResult is ActionResult.Success)
        assertEquals((initialFreeTransfers - 1).coerceAtLeast(0), db.teamDao().getUserTeamOnce()!!.freeTransfersRemaining)

        // Price validation bounds (1.5M - 10.0M TND)
        assertNotNull(CoachRules.validateCoachOverride("Coach Test", 1_000_000L))
        assertNotNull(CoachRules.validateCoachOverride("Coach Test", 11_000_000L))
        assertNull(CoachRules.validateCoachOverride("Coach Test", 5_000_000L))

        db.close()
    }

    @Test
    fun fantasyStartMatchweekIs13AcrossModules() {
        assertEquals(13, GlobalLeaderboardRules.FANTASY_START_MATCHWEEK)
        assertEquals(13, FantasyScoringEngine.FANTASY_START_MATCHWEEK)
        val logicalKey = FantasyScoringEngine.buildLogicalMatchKey(13, "EST", "CA")
        assertEquals("mw_13|EST|CA|lineup_confirmed|FT", FantasyScoringEngine.buildLineupConfirmedKey(logicalKey))
    }

    @Test
    fun cleanSheetBonusRequiresConfirmedLineupIncludesNullPointsAndExcludesUnusedBench() {
        val roster = listOf(
            testPlayer("est_gk_1", "Keeper One", position = "GK").copy(fantasyPoints = null, lastWeekPoints = null),
            testPlayer("est_def_1", "Def One", position = "DEF").copy(fantasyPoints = null, lastWeekPoints = null),
            testPlayer("est_def_2", "Def Two", position = "DEF"),
            testPlayer("est_def_3", "Def Three", position = "DEF"),
            testPlayer("est_mid_1", "Mid One", position = "MID"),
            testPlayer("est_mid_2", "Mid Two", position = "MID"),
            testPlayer("est_fwd_1", "Fwd One", position = "FWD"),
            testPlayer("est_sub_def_in", "Sub Def In", position = "DEF").copy(fantasyPoints = null),
            testPlayer("est_sub_def_unused", "Sub Def Unused", position = "DEF"),
        )
        val events = listOf(
            ApiFixtureEvent(75, null, "EST", "Def Three", "Sub Def In", "subst", "Substitution 1"),
        )
        val logicalKey = FantasyScoringEngine.buildLogicalMatchKey(13, "EST", "ESS")

        // 1. Missing or incomplete lineup => ZERO clean sheet bonuses
        val missingConfirmed = FantasyScoringEngine.extractConfirmedParticipants(emptyList(), events, "EST")
        assertTrue(missingConfirmed.isEmpty())
        assertTrue(
            FantasyScoringEngine.computeCleanSheetUpdates(roster, "EST", missingConfirmed, 1001L, logicalKey, emptySet()).isEmpty()
        )
        val shortLineup = listOf(ApiFixtureLineup("EST", listOf("Keeper One", "Def One"), listOf("Sub Def In")))
        assertTrue(FantasyScoringEngine.extractConfirmedParticipants(shortLineup, events, "EST").isEmpty())

        // 2. Valid lineup => GK/DEF (even with null prior fantasyPoints) +4, MID +1, FWD 0, entering sub DEF +4, unused bench 0
        val validLineup = listOf(
            ApiFixtureLineup(
                teamCode = "EST",
                startXI = listOf("Keeper One", "Def One", "Def Two", "Def Three", "Mid One", "Mid Two", "Fwd One"),
                substitutes = listOf("Sub Def In", "Sub Def Unused"),
            )
        )
        val confirmed = FantasyScoringEngine.extractConfirmedParticipants(validLineup, events, "EST")
        val updates = FantasyScoringEngine.computeCleanSheetUpdates(roster, "EST", confirmed, 1001L, logicalKey, emptySet())
        val byId = updates.associateBy { it.delta.playerId }

        assertEquals(4, byId["est_gk_1"]?.delta?.pointsDelta)
        assertEquals(1, byId["est_gk_1"]?.delta?.cleanSheetsDelta)
        assertEquals(4, byId["est_def_1"]?.delta?.pointsDelta)
        assertEquals(4, byId["est_def_2"]?.delta?.pointsDelta)
        assertEquals(4, byId["est_def_3"]?.delta?.pointsDelta)
        assertEquals(1, byId["est_mid_1"]?.delta?.pointsDelta)
        assertEquals(1, byId["est_mid_2"]?.delta?.pointsDelta)
        assertEquals(4, byId["est_sub_def_in"]?.delta?.pointsDelta)
        assertNull(byId["est_fwd_1"])
        assertNull(byId["est_sub_def_unused"])

        // 3. Replay with a DIFFERENT apiFixtureId for the same logical match => ZERO duplicates
        val processed = updates.map { it.eventKey }.toSet()
        assertTrue(
            FantasyScoringEngine.computeCleanSheetUpdates(roster, "EST", confirmed, 9999L, logicalKey, processed).isEmpty()
        )
        assertEquals(4, FantasyScoringEngine.cleanSheetPointsFor(Position.GK))
        assertEquals(4, FantasyScoringEngine.cleanSheetPointsFor(Position.DEF))
        assertEquals(1, FantasyScoringEngine.cleanSheetPointsFor(Position.MID))
        assertEquals(0, FantasyScoringEngine.cleanSheetPointsFor(Position.FWD))
    }

    @Test
    fun transferLogUsesActiveMatchweekAtLeastJ13() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FantasyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val farFutureNow = 1_500_000_000_000L // keeps all clubs unlocked
        val repo = LocalFantasyRepository(db, nowMillisProvider = { farFutureNow })
        repo.initializeSampleDataIfNeeded()

        val members = db.teamDao().getTeamMembersOnce()
        val memberIds = members.map { it.playerId }.toSet()
        val allPlayers = db.playerDao().getAllPlayersOnce()
        val outPlayer = allPlayers.first { it.id in memberIds }
        val squadCounts = SquadRules.clubCounts(members.mapNotNull { m -> allPlayers.firstOrNull { it.id == m.playerId }?.clubCode })
        val inPlayer = allPlayers.first { p ->
            p.id !in memberIds &&
                p.position == outPlayer.position &&
                (p.priceTnd ?: 0L) <= (outPlayer.priceTnd ?: 0L) &&
                !SquadRules.wouldExceedClubLimit(
                    members.filter { it.playerId != outPlayer.id }
                        .mapNotNull { m -> allPlayers.firstOrNull { it.id == m.playerId }?.clubCode },
                    p.clubCode,
                )
        }
        assertNotNull(squadCounts)

        val res = repo.executeTransfer(outPlayer.id, inPlayer.id)
        assertTrue("Expected transfer to succeed: $res", res is ActionResult.Success)
        val logged = db.teamDao().getTransferLogsOnce().first()
        assertEquals(13, logged.matchweekNumber)

        db.close()
    }
}
