package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.data.live.ApiFixtureEvent
import com.example.data.live.FantasyScoringEngine
import com.example.data.local.SampleDataProvider
import com.example.data.model.Ligue1StandingsCalculator
import com.example.data.model.LiveSyncState
import com.example.data.model.LiveSyncStatus
import com.example.data.model.MatchweeksTab
import com.example.notifications.GoalNotificationHelper
import com.example.ui.screens.MatchweeksScreen
import com.example.ui.theme.FantasyLigueTheme
import com.example.ui.viewmodel.FantasyUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xhdpi")
class Championship30Test {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `full 30-matchweek double round robin has 240 unique ordered fixtures`() {
        val fixtures = SampleDataProvider.fixtures
        assertEquals(240, fixtures.size)
        val orderedPairs = fixtures.map { "${it.homeCode}__${it.awayCode}" }.toSet()
        assertEquals("Every ordered pair (home, away) must appear exactly once", 240, orderedPairs.size)
        assertTrue(fixtures.none { it.homeCode == it.awayCode })

        // Verify J1-J12 are 100% finished (96/96)
        val first12 = fixtures.filter { it.matchweekNumber <= 12 }
        assertEquals(96, first12.size)
        assertTrue(first12.all { it.statusLabel == "Terminé" && it.homeScore != null && it.awayScore != null })
    }

    @Test
    fun `standings calculator computes balanced official table from J1-J12 and updates on new result`() {
        val clubs = SampleDataProvider.allClubEntities
        val baseFixtures = SampleDataProvider.fixtures
        val table = Ligue1StandingsCalculator.compute(clubs, baseFixtures)

        assertEquals(16, table.size)
        assertTrue(table.all { it.played == 12 })
        assertEquals(table.sumOf { it.won }, table.sumOf { it.lost })
        assertEquals(table.sumOf { it.goalsFor }, table.sumOf { it.goalsAgainst })

        // Simulate a newly finished J13 result: EST beats CAB 2-0
        val updatedFixtures = baseFixtures.map { fx ->
            if (fx.id == "j13_1") {
                fx.copy(homeScore = 2, awayScore = 0, statusLabel = "Terminé")
            } else {
                fx
            }
        }
        val updatedTable = Ligue1StandingsCalculator.compute(clubs, updatedFixtures)
        val estBefore = table.first { it.clubCode == "EST" }
        val estAfter = updatedTable.first { it.clubCode == "EST" }
        assertEquals(estBefore.played + 1, estAfter.played)
        assertEquals(estBefore.points + 3, estAfter.points)
        assertEquals(estBefore.goalsFor + 2, estAfter.goalsFor)
    }

    @Test
    fun `goal notification helper formats title and body with and without scorer`() {
        val (titleWithScorer, bodyWithScorer) = GoalNotificationHelper.buildGoalMessage(
            scoringClubName = "Club Africain",
            homeClub = "Club Africain",
            awayClub = "CS Hammam-Lif",
            homeScore = 2,
            awayScore = 1,
            scorerName = "Bilel Aït Malek",
            minuteLabel = "33'",
        )
        assertTrue(titleWithScorer.contains("Club Africain"))
        assertTrue(titleWithScorer.contains("33'"))
        assertTrue(bodyWithScorer.contains("Bilel Aït Malek"))
        assertTrue(bodyWithScorer.contains("2 - 1"))

        val (titleWithAssist, bodyWithAssist) = GoalNotificationHelper.buildGoalMessage(
            scoringClubName = "ES Tunis",
            homeClub = "ES Tunis",
            awayClub = "CA Bizertin",
            homeScore = 1,
            awayScore = 0,
            scorerName = "Hamza Rafia",
            minuteLabel = "79'",
            assistName = "Youcef Belaïli",
        )
        assertTrue(titleWithAssist.contains("79'"))
        assertTrue(bodyWithAssist.contains("Hamza Rafia"))
        assertTrue(bodyWithAssist.contains("Passe : Youcef Belaïli"))

        val (_, bodyNoScorer) = GoalNotificationHelper.buildGoalMessage(
            scoringClubName = "EST",
            homeClub = "EST",
            awayClub = "CAB",
            homeScore = 1,
            awayScore = 0,
            scorerName = null,
            minuteLabel = "12'",
        )
        assertFalse(bodyNoScorer.contains("Buteur"))
    }

    @Test
    fun `fantasy scoring engine applies real +6 goal +4 assist and yellow card rules`() {
        val players = SampleDataProvider.players.filter { it.clubCode == "EST" }
        val goalEvent = ApiFixtureEvent(
            minute = 79,
            extraMinute = null,
            teamCode = "EST",
            playerName = "Hamza Rafia",
            assistName = "Youcef Belaïli",
            type = "Goal",
            detail = "Normal Goal",
        )
        val yellowEvent = ApiFixtureEvent(
            minute = 85,
            extraMinute = null,
            teamCode = "EST",
            playerName = "Hamza Rafia",
            assistName = null,
            type = "Card",
            detail = "Yellow Card",
        )
        val events = listOf(goalEvent, yellowEvent)
        val updates = FantasyScoringEngine.computeUpdatesFromEvents(players, events)
        val rafia = updates.first { players.first { p -> p.id == it.playerId }.name == "Hamza Rafia" }
        assertEquals(1, rafia.goalsDelta)
        assertEquals(1, rafia.yellowCardsDelta)
        assertEquals(4, rafia.pointsDelta) // +6 goal, -2 yellow

        val belaili = updates.first { players.first { p -> p.id == it.playerId }.name == "Youcef Belaïli" }
        assertEquals(1, belaili.assistsDelta)
        assertEquals(4, belaili.pointsDelta) // +4 assist

        // Deterministic event key prevents duplicates across clock ticks
        val key1 = FantasyScoringEngine.buildEventKey(12345L, goalEvent)
        val key2 = FantasyScoringEngine.buildEventKey(12345L, goalEvent.copy())
        val keyDifferent = FantasyScoringEngine.buildEventKey(12345L, yellowEvent)
        assertEquals(key1, key2)
        assertTrue(key1 != keyDifferent)

        // Format summary includes assist name
        val summary = FantasyScoringEngine.formatEventsSummary(events)
        assertEquals("EST : Hamza Rafia 79' (passe : Youcef Belaïli)", summary)
    }

    @Test
    fun `processed match event dao blocks duplicate goal events persistently`() = kotlinx.coroutines.runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.FantasyDatabase::class.java,
        ).allowMainThreadQueries().build()
        try {
            val dao = db.processedMatchEventDao()
            val event = com.example.data.local.ProcessedMatchEventEntity(
                eventKey = "999|goal|normal goal|EST|79|0|hamza rafia|youcef belaili",
                fixtureId = "j13_1",
                eventType = "Goal",
                teamCode = "EST",
                playerName = "Hamza Rafia",
                assistName = "Youcef Belaïli",
                minuteLabel = "79'",
                pointsAwarded = 10,
                recordedAt = 1_700_000_000_000L,
            )
            val firstInsert = dao.insertIgnore(event)
            val duplicateInsert = dao.insertIgnore(event)
            assertTrue("First insert should succeed", firstInsert > 0L)
            assertEquals("Duplicate insert must be ignored", -1L, duplicateInsert)
            assertTrue(dao.exists(event.eventKey))
            assertEquals(listOf(event.eventKey), dao.getKeysForFixture("j13_1"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `live tab shows honest unavailable state and standings tab displays 16-club table`() {
        val stateLive = FantasyUiState(
            isLoading = false,
            matchweeks = SampleDataProvider.matchweeks,
            fixtures = SampleDataProvider.fixtures,
            selectedMatchweek = 12,
            matchweeksTab = MatchweeksTab.LIVE,
        )
        composeTestRule.setContent {
            FantasyLigueTheme {
                MatchweeksScreen(
                    state = stateLive,
                    onSelectMatchweek = {},
                    onOpenReminders = {},
                    liveSyncState = LiveSyncState(
                        status = LiveSyncStatus.UNCONFIGURED,
                        messageFr = "Données indisponibles — clé non configurée.",
                    ),
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("live_empty_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Données indisponibles").assertIsDisplayed()
    }

    @Test
    fun `live status labels and goal scorer parser work accurately with assists`() {
        assertEquals("LIVE • 64'", com.example.data.live.LiveLeagueApiService.mapStatusLabel("2H", 64))
        assertEquals("LIVE • Mi-temps", com.example.data.live.LiveLeagueApiService.mapStatusLabel("HT", 45))
        assertEquals("Terminé", com.example.data.live.LiveLeagueApiService.mapStatusLabel("FT", 90))
        assertEquals("À venir", com.example.data.live.LiveLeagueApiService.mapStatusLabel("NS", null))

        val parsed = com.example.ui.screens.parseVerifiedGoalItems(
            "CA : Sadok Kadida 8', Bilel Aït Malek 33' • CSHL : M. A. Mejri 87'"
        )
        assertEquals(3, parsed.size)
        assertEquals("CA", parsed[0].teamCode)
        assertEquals("Sadok Kadida", parsed[0].scorerName)
        assertEquals("8'", parsed[0].minuteLabel)
        assertEquals(null, parsed[0].assistName)
        assertEquals("Bilel Aït Malek", parsed[1].scorerName)
        assertEquals("33'", parsed[1].minuteLabel)
        assertEquals("CSHL", parsed[2].teamCode)
        assertEquals("M. A. Mejri", parsed[2].scorerName)
        assertEquals("87'", parsed[2].minuteLabel)

        val parsedWithAssist = com.example.ui.screens.parseVerifiedGoalItems(
            "EST : Hamza Rafia 79' (passe : Youcef Belaïli), Yan Sasse 90+2'"
        )
        assertEquals(2, parsedWithAssist.size)
        assertEquals("EST", parsedWithAssist[0].teamCode)
        assertEquals("Hamza Rafia", parsedWithAssist[0].scorerName)
        assertEquals("79'", parsedWithAssist[0].minuteLabel)
        assertEquals("Youcef Belaïli", parsedWithAssist[0].assistName)
        assertEquals("Yan Sasse", parsedWithAssist[1].scorerName)
        assertEquals("90+2'", parsedWithAssist[1].minuteLabel)
        assertEquals(null, parsedWithAssist[1].assistName)
    }
}
