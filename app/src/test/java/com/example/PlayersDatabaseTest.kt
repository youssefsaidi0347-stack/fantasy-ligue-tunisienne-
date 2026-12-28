package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FantasyDatabase
import com.example.data.local.SampleDataProvider
import com.example.data.model.BudgetFormatter
import com.example.data.model.Position
import com.example.data.repository.ActionResult
import com.example.data.repository.LocalFantasyRepository
import com.example.ui.screens.PlayersScreen
import com.example.ui.theme.FantasyLigueTheme
import com.example.ui.viewmodel.FantasyUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xhdpi")
class PlayersDatabaseTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var db: FantasyDatabase
    private lateinit var repository: LocalFantasyRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, FantasyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LocalFantasyRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `database contains 16 official clubs and all 433 players priced within position brackets`() = runTest {
        repository.initializeSampleDataIfNeeded()
        val clubs = repository.clubEntities.first()
        val players = repository.players.first()

        assertEquals(16, clubs.size)
        val countsByClub = players.groupingBy { it.club }.eachCount()
        assertEquals(16, countsByClub.size)

        // Original 8 clubs (192 players)
        assertEquals(20, countsByClub["Espérance Sportive de Tunis"])
        assertEquals(20, countsByClub["Club Africain"])
        assertEquals(21, countsByClub["Étoile Sportive du Sahel"])
        assertEquals(17, countsByClub["Olympique Béja"])
        assertEquals(17, countsByClub["Club Athlétique Bizertin"])
        assertEquals(29, countsByClub["Stade Tunisien"])
        assertEquals(31, countsByClub["Club Sportif Sfaxien"])
        assertEquals(37, countsByClub["Jeunesse Sportive d'El Omrane"])

        // Added 8 clubs (241 players)
        assertEquals(32, countsByClub["US Monastir"])
        assertEquals(21, countsByClub["US Ben Guerdane"])
        assertEquals(30, countsByClub["ES Zarzis"])
        assertEquals(35, countsByClub["ES Métlaoui"])
        assertEquals(30, countsByClub["AS Marsa"])
        assertEquals(21, countsByClub["CS Hammam-Lif"])
        assertEquals(36, countsByClub["ES Hammam-Sousse"])
        assertEquals(36, countsByClub["PS Sakiet Eddaïer"])

        assertEquals(433, players.size)

        // No duplicate IDs anywhere
        assertEquals(players.size, players.map { it.id }.toSet().size)

        // Duplicate cross-club players resolved cleanly
        val ghazi = players.filter { it.name == "Ghazi Abderrazzak" }
        assertEquals(1, ghazi.size)
        assertEquals("ES Hammam-Sousse", ghazi.first().club)

        val ouji = players.filter { it.name == "Fakhreddine Ouji" }
        assertEquals(1, ouji.size)
        assertEquals("ES Hammam-Sousse", ouji.first().club)

        val anouar = players.filter { it.name == "Anouar Jouini" }
        assertEquals(1, anouar.size)
        assertEquals("Jeunesse Sportive d'El Omrane", anouar.first().club)

        val abbassi = players.filter { it.name == "Mohamed Bechir Abbassi" }
        assertEquals(1, abbassi.size)
        assertEquals("US Ben Guerdane", abbassi.first().club)

        // Earlier homonym preserved and flagged À vérifier
        val alainEntries = players.filter { it.name == "Alain Kanté" }
        assertEquals(2, alainEntries.size)
        assertTrue(alainEntries.all { it.verificationNote.contains("À vérifier") })

        // Verify AS Marsa identified players have verified positions
        assertEquals(Position.GK.name, players.first { it.name == "Hamza Ben Cherifia" }.position)
        assertEquals(Position.DEF.name, players.first { it.name == "Aziz Chaouch" }.position)
        assertEquals(Position.DEF.name, players.first { it.name == "Oussama Bahri" }.position)
        assertEquals(Position.DEF.name, players.first { it.name == "Oussama Jebali" }.position)
        assertEquals(Position.DEF.name, players.first { it.name == "Amine Kechiche" }.position)
        assertEquals(Position.MID.name, players.first { it.name == "Philip Adejoh" }.position)
        assertEquals(Position.MID.name, players.first { it.name == "Mohamed Amine Khaloui" }.position)

        // Verify every player has a valid individualized fantasy price inside their position bracket
        players.forEach { p ->
            val price = p.priceTnd
            assertNotNull("Price must be set for ${p.name}", price)
            when (Position.fromName(p.position)) {
                Position.GK -> assertTrue("GK price out of range for ${p.name}: $price", price!! in 2_000_000L..8_000_000L)
                Position.DEF -> assertTrue("DEF price out of range for ${p.name}: $price", price!! in 2_000_000L..9_000_000L)
                Position.MID -> assertTrue("MID price out of range for ${p.name}: $price", price!! in 3_000_000L..10_000_000L)
                Position.FWD -> assertTrue("FWD price out of range for ${p.name}: $price", price!! in 3_000_000L..12_000_000L)
            }
        }

        // Verify prices are individualized (not uniform)
        val distinctPrices = players.mapNotNull { it.priceTnd }.toSet()
        assertTrue("Expected differentiated prices, got ${distinctPrices.size}", distinctPrices.size >= 10)

        // Match stats and fantasy points remain uninvented (À vérifier)
        assertTrue(players.all { it.fantasyPoints == null })
        assertTrue(players.all { it.goals == null })
        assertTrue(players.all { it.assists == null })
        assertTrue(players.all { it.verificationStatus == "À vérifier" })
    }

    @Test
    fun `upgrading from 192 players preserves custom price edits and appends 241 new players`() = runTest {
        val originalCodes = setOf("EST", "CA", "ESS", "OB", "CAB", "ST", "CSS", "JSO")
        val initial192 = SampleDataProvider.players.filter { it.clubCode in originalCodes }
            .map { if (it.id == "est_fwd_04") it.copy(priceTnd = 11_000_000L) else it }
        assertEquals(192, initial192.size)
        db.playerDao().insertAll(initial192)

        repository.initializeSampleDataIfNeeded()
        val afterUpgrade = repository.players.first()

        assertEquals(433, afterUpgrade.size)
        assertEquals(11_000_000L, db.playerDao().getPlayerById("est_fwd_04")!!.priceTnd)
        assertEquals(16, repository.clubEntities.first().size)
    }

    @Test
    fun `addClubPlayer persists official player to existing club`() = runTest {
        repository.initializeSampleDataIfNeeded()
        val cshl = repository.clubEntities.first().first { it.code == "CSHL" }

        val res = repository.addClubPlayer(
            club = cshl,
            name = "Milieu Test CSHL",
            position = Position.MID,
            priceTnd = 4_500_000L,
        )
        assertTrue(res is ActionResult.Success)
        val updatedPlayers = repository.players.first()
        assertEquals(434, updatedPlayers.size)
        val added = updatedPlayers.first { it.name == "Milieu Test CSHL" }
        assertEquals("CSHL", added.clubCode)
        assertEquals(Position.MID.name, added.position)
        assertEquals(4_500_000L, added.priceTnd)
        assertNull(added.fantasyPoints)
    }

    @Test
    fun `default squad has exactly 15 players within 100M TND budget and allows editable prices`() = runTest {
        repository.initializeSampleDataIfNeeded()
        val members = repository.teamMembers.first()
        val playersMap = repository.players.first().associateBy { it.id }
        val team = repository.userTeam.first()!!

        assertEquals(15, members.size)
        assertEquals(BudgetFormatter.TOTAL_BUDGET_TND, team.budgetTotalTnd)

        val totalCost = members.sumOf { playersMap[it.playerId]?.priceTnd ?: 0L }
        assertEquals(94_000_000L, totalCost)
        assertTrue("Squad must respect 100M TND budget", totalCost <= BudgetFormatter.TOTAL_BUDGET_TND)

        // Edit price of Youcef Belaïli within remaining 6M TND headroom (11.5M -> 12M)
        val okResult = repository.updatePlayerPrice("est_fwd_04", 12_000_000L)
        assertTrue(okResult is ActionResult.Success)
        assertEquals(12_000_000L, db.playerDao().getPlayerById("est_fwd_04")!!.priceTnd)

        // Attempt price exceeding 100M TND budget should be rejected
        val overBudget = repository.updatePlayerPrice("est_mid_01", 25_000_000L)
        assertTrue(overBudget is ActionResult.Error)

        // Clearing price reverts to null (À vérifier)
        repository.updatePlayerPrice("est_fwd_04", null)
        assertNull(db.playerDao().getPlayerById("est_fwd_04")!!.priceTnd)
    }

    @Test
    fun `transfers allow selecting players across all 16 clubs within budget`() = runTest {
        repository.initializeSampleDataIfNeeded()
        // Swap Zakaria El Ayeb (5M, ST) for Raed Bouchniba (6.5M, USMo) -> valid within 6M remaining budget
        val res = repository.executeTransfer("st_mid_03", "usmo_mid_03")
        assertTrue("Expected transfer to US Monastir player to succeed", res is ActionResult.Success)
    }

    @Test
    fun `players screen displays priced player and A verifier points`() {
        val sampleSubset = SampleDataProvider.players.filter {
            it.club == "Espérance Sportive de Tunis" && Position.fromName(it.position) == Position.FWD
        }
        val state = FantasyUiState(
            isLoading = false,
            allPlayers = sampleSubset,
            searchQuery = "Belaïli",
        )

        composeTestRule.setContent {
            FantasyLigueTheme {
                PlayersScreen(
                    state = state,
                    clubEntities = SampleDataProvider.allClubEntities,
                    onSearchChange = {},
                    onSelectPosition = {},
                    onSelectClub = {},
                    onSelectSort = {},
                    onSelectViewMode = {},
                    onEditPrice = { _, _ -> },
                    onAddClubPlayer = { _, _, _, _ -> },
                    onSetCaptain = {},
                    onTransferPlayer = {},
                    onOpenTransfers = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("players_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("players_list")
            .performScrollToNode(hasTestTag("player_card_est_fwd_04"))
        composeTestRule.onNodeWithText("Youcef Belaïli").assertIsDisplayed()
        composeTestRule.onNodeWithText("11,5 M TND").assertIsDisplayed()
        composeTestRule.onNodeWithText("À vérifier").assertIsDisplayed()
    }

    @Test
    fun `players screen shows CS Hammam-Lif roster warning note and players`() {
        val cshlPlayers = SampleDataProvider.players.filter { it.clubCode == "CSHL" }
        val state = FantasyUiState(
            isLoading = false,
            allPlayers = cshlPlayers,
            selectedClubFilter = "CS Hammam-Lif",
        )

        composeTestRule.setContent {
            FantasyLigueTheme {
                PlayersScreen(
                    state = state,
                    clubEntities = SampleDataProvider.allClubEntities,
                    onSearchChange = {},
                    onSelectPosition = {},
                    onSelectClub = {},
                    onSelectSort = {},
                    onSelectViewMode = {},
                    onEditPrice = { _, _ -> },
                    onAddClubPlayer = { _, _, _, _ -> },
                    onSetCaptain = {},
                    onTransferPlayer = {},
                    onOpenTransfers = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("players_list")
            .performScrollToNode(hasTestTag("club_header_CSHL"))
        composeTestRule.onNodeWithText("21 joueurs • effectif milieu à compléter (À vérifier)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("players_list")
            .performScrollToNode(hasTestTag("player_card_cshl_gk_01"))
        composeTestRule.onNodeWithText("Moez Ben Cherifia").assertIsDisplayed()
    }
}
