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
import com.example.data.model.PricePolicy
import com.example.data.model.SquadRules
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
    fun `database contains 16 official clubs and all 477 verified players priced within position brackets`() = runTest {
        repository.initializeSampleDataIfNeeded()
        val clubs = repository.clubEntities.first()
        val players = repository.players.first()

        assertEquals(16, clubs.size)
        val countsByClub = players.groupingBy { it.club }.eachCount()
        assertEquals(16, countsByClub.size)

        // Verified 2026-2027 club counts (433 initial + 44 added = 477; st_mid_03 moved ST -> ESS)
        assertEquals(28, countsByClub["Espérance Sportive de Tunis"])
        assertEquals(25, countsByClub["Club Africain"])
        assertEquals(24, countsByClub["Étoile Sportive du Sahel"])
        assertEquals(21, countsByClub["Olympique Béja"])
        assertEquals(25, countsByClub["Club Athlétique Bizertin"])
        assertEquals(30, countsByClub["Stade Tunisien"])
        assertEquals(31, countsByClub["Club Sportif Sfaxien"])
        assertEquals(39, countsByClub["Jeunesse Sportive d'El Omrane"])

        assertEquals(32, countsByClub["US Monastir"])
        assertEquals(24, countsByClub["US Ben Guerdane"])
        assertEquals(31, countsByClub["ES Zarzis"])
        assertEquals(36, countsByClub["ES Métlaoui"])
        assertEquals(31, countsByClub["AS Marsa"])
        assertEquals(28, countsByClub["CS Hammam-Lif"])
        assertEquals(36, countsByClub["ES Hammam-Sousse"])
        assertEquals(36, countsByClub["PS Sakiet Eddaïer"])

        assertEquals(477, players.size)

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

        // Verify key 2026-2027 additions and corrections
        val ademAlilet = players.first { it.id == "est_def_06" }
        assertEquals("Adem Alilet", ademAlilet.name)
        assertEquals("EST", ademAlilet.clubCode)
        assertEquals(Position.DEF.name, ademAlilet.position)
        assertEquals("Disponible", ademAlilet.verificationStatus)

        val raedBouchniba = players.first { it.id == "usmo_mid_03" }
        assertEquals("Raed Bouchniba", raedBouchniba.name)
        assertEquals("USMo", raedBouchniba.clubCode)
        assertEquals(Position.DEF.name, raedBouchniba.position)
        assertEquals("Disponible", raedBouchniba.verificationStatus)

        val zakariaElAyeb = players.first { it.id == "st_mid_03" }
        assertEquals("Zakaria El Ayeb", zakariaElAyeb.name)
        assertEquals("ESS", zakariaElAyeb.clubCode)
        assertEquals(Position.MID.name, zakariaElAyeb.position)
        assertEquals("À vérifier", zakariaElAyeb.verificationStatus)

        val namoryKeita = players.first { it.id == "est_fwd_09" }
        assertEquals("Namory Keita", namoryKeita.name)
        assertEquals("EST", namoryKeita.clubCode)
        assertEquals("Blessé", namoryKeita.verificationStatus)

        // Match stats and fantasy points remain uninvented; status only uses verified labels
        assertTrue(players.all { it.fantasyPoints == null })
        assertTrue(players.all { it.goals == null })
        assertTrue(players.all { it.assists == null })
        val allowedStatuses = setOf("Disponible", "Blessé", "Suspendu", "À vérifier")
        assertTrue(players.all { it.verificationStatus in allowedStatuses })
    }

    @Test
    fun `upgrading from 192 players reverts tampered prices, applies metadata corrections, and reaches 477 players`() = runTest {
        val originalCodes = setOf("EST", "CA", "ESS", "OB", "CAB", "ST", "CSS", "JSO")
        val addedIds = com.example.data.local.Verified2026RosterUpdates.addedPlayers.map { a -> a.id }.toSet()
        val initial192 = SampleDataProvider.players
            .filter { it.clubCode in originalCodes && it.id !in addedIds && it.id != "st_mid_03" }
            .map {
                if (it.id == "est_fwd_04") it.copy(priceTnd = 1_000_000L) else it
            }
        // st_mid_03 moved from ST to ESS in the verified 2026-2027 update, so seed its legacy ST row too
        val legacyZakaria = SampleDataProvider.players.first { it.id == "st_mid_03" }.copy(
            club = "Stade Tunisien",
            clubCode = "ST",
            verificationStatus = "À vérifier",
        )
        // Legacy Raed Bouchniba as MID before correction
        val legacyRaed = SampleDataProvider.players.first { it.id == "usmo_mid_03" }.copy(
            position = Position.MID.name,
            verificationStatus = "À vérifier",
        )
        val seededLegacy = initial192 + legacyZakaria + legacyRaed
        assertEquals(193, seededLegacy.size)
        db.playerDao().insertAll(seededLegacy)

        repository.initializeSampleDataIfNeeded()
        val afterUpgrade = repository.players.first()

        assertEquals(477, afterUpgrade.size)
        assertEquals(
            SampleDataProvider.officialPriceFor("est_fwd_04"),
            db.playerDao().getPlayerById("est_fwd_04")!!.priceTnd,
        )
        val upgradedRaed = db.playerDao().getPlayerById("usmo_mid_03")!!
        assertEquals(Position.DEF.name, upgradedRaed.position)
        assertEquals(SampleDataProvider.officialPriceFor("usmo_mid_03"), upgradedRaed.priceTnd)
        val upgradedZakaria = db.playerDao().getPlayerById("st_mid_03")!!
        assertEquals("ESS", upgradedZakaria.clubCode)
        assertEquals(SampleDataProvider.officialPriceFor("st_mid_03"), upgradedZakaria.priceTnd)
        assertEquals(16, repository.clubEntities.first().size)
    }

    @Test
    fun `addClubPlayer persists official player without allowing user-defined price`() = runTest {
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
        assertEquals(478, updatedPlayers.size)
        val added = updatedPlayers.first { it.name == "Milieu Test CSHL" }
        assertEquals("CSHL", added.clubCode)
        assertEquals(Position.MID.name, added.position)
        assertNull(added.priceTnd)
        assertNull(added.fantasyPoints)
    }

    @Test
    fun `default squad has exactly 15 players within 100M TND budget and locks player prices`() = runTest {
        repository.initializeSampleDataIfNeeded()
        val members = repository.teamMembers.first()
        val playersMap = repository.players.first().associateBy { it.id }
        val team = repository.userTeam.first()!!

        assertEquals(15, members.size)
        assertEquals(BudgetFormatter.TOTAL_BUDGET_TND, team.budgetTotalTnd)

        val totalCost = members.sumOf { playersMap[it.playerId]?.priceTnd ?: 0L }
        assertEquals(93_500_000L, totalCost)
        assertTrue("Squad must respect 100M TND budget", totalCost <= BudgetFormatter.TOTAL_BUDGET_TND)

        val originalPrice = db.playerDao().getPlayerById("est_fwd_04")!!.priceTnd
        assertEquals(11_500_000L, originalPrice)

        // Regular users cannot modify, raise, lower, or clear any player price
        val raiseResult = repository.updatePlayerPrice("est_fwd_04", 12_000_000L)
        assertTrue(raiseResult is ActionResult.Error)
        assertEquals(PricePolicy.LOCKED_ERROR_MESSAGE, (raiseResult as ActionResult.Error).messageFr)
        assertEquals(11_500_000L, db.playerDao().getPlayerById("est_fwd_04")!!.priceTnd)

        val lowerResult = repository.updatePlayerPrice("est_fwd_04", 5_000_000L)
        assertTrue(lowerResult is ActionResult.Error)
        assertEquals(PricePolicy.LOCKED_ERROR_MESSAGE, (lowerResult as ActionResult.Error).messageFr)
        assertEquals(11_500_000L, db.playerDao().getPlayerById("est_fwd_04")!!.priceTnd)

        val clearResult = repository.updatePlayerPrice("est_fwd_04", null)
        assertTrue(clearResult is ActionResult.Error)
        assertEquals(PricePolicy.LOCKED_ERROR_MESSAGE, (clearResult as ActionResult.Error).messageFr)
        assertEquals(11_500_000L, db.playerDao().getPlayerById("est_fwd_04")!!.priceTnd)
    }

    @Test
    fun `transfers allow selecting players across all 16 clubs within budget`() = runTest {
        repository.initializeSampleDataIfNeeded()
        // Swap Zakaria El Ayeb (5M, MID, ESS) for Malek Mehri (6.0M, MID, USMo) -> valid within 6.5M remaining budget and <= 3 USMo
        val res = repository.executeTransfer("st_mid_03", "usmo_mid_04")
        assertTrue("Expected transfer to US Monastir midfielder to succeed: $res", res is ActionResult.Success)
        // Swap Nassim Hosni (3.0M, DEF, OB) for Raed Bouchniba (6.5M, corrected DEF, USMo) -> valid within remaining 5.5M and <= 3 USMo
        val defRes = repository.executeTransfer("ob_def_01", "usmo_mid_03")
        assertTrue("Expected transfer to Raed Bouchniba (DEF, USMo) to succeed: $defRes", defRes is ActionResult.Success)
    }

    @Test
    fun `default squad has at most 3 players per club and transfers strictly block 4th player`() = runTest {
        repository.initializeSampleDataIfNeeded()
        val initialMembers = db.teamDao().getTeamMembersOnce()
        assertEquals(15, initialMembers.size)
        val playersById = db.playerDao().getAllPlayersOnce().associateBy { it.id }
        val counts = SquadRules.clubCounts(initialMembers.mapNotNull { playersById[it.playerId]?.clubCode })
        assertTrue(
            "Default squad must have at most 3 players per club, got $counts",
            counts.values.all { it <= SquadRules.MAX_PLAYERS_PER_CLUB }
        )

        // Attempt to replace a BENCH player (cab_mid_01, CAB) with a 4th EST player (est_mid_02)
        val fourthEstMid = db.playerDao().getAllPlayersOnce().first {
            SquadRules.normalizeClubKey(it.clubCode) == "est" &&
                Position.fromName(it.position) == Position.MID &&
                initialMembers.none { m -> m.playerId == it.id }
        }
        val blocked = repository.executeTransfer("cab_mid_01", fourthEstMid.id)
        assertTrue("Expected 4th EST player (via bench swap) to be blocked", blocked is ActionResult.Error)
        assertEquals(SquadRules.MAX_CLUB_ERROR_MESSAGE, (blocked as ActionResult.Error).messageFr)

        // Attempt to replace a STARTER (st_mid_03, ST) with a 4th CA player
        val fourthCaMid = db.playerDao().getAllPlayersOnce().first {
            SquadRules.normalizeClubKey(it.clubCode) == "ca" &&
                Position.fromName(it.position) == Position.MID &&
                initialMembers.none { m -> m.playerId == it.id }
        }
        val blockedCa = repository.executeTransfer("st_mid_03", fourthCaMid.id)
        assertTrue("Expected 4th CA player to be blocked", blockedCa is ActionResult.Error)
        assertEquals(SquadRules.MAX_CLUB_ERROR_MESSAGE, (blockedCa as ActionResult.Error).messageFr)

        // Replacing an EST player with another affordable EST player (3 -> 2 -> 3) must succeed
        val estBenchGk = db.playerDao().getAllPlayersOnce().first {
            SquadRules.normalizeClubKey(it.clubCode) == "est" &&
                Position.fromName(it.position) == Position.GK &&
                initialMembers.none { m -> m.playerId == it.id }
        }
        val allowedSameClub = repository.executeTransfer("est_gk_01", estBenchGk.id)
        assertTrue("Replacing EST player with another EST player (3->3) should succeed: $allowedSameClub", allowedSameClub is ActionResult.Success)
    }

    @Test
    fun `replace player enforces same position, no duplicates, budget cap, and persists atomically`() = runTest {
        repository.initializeSampleDataIfNeeded()
        val initialMembers = db.teamDao().getTeamMembersOnce()
        val initialTeam = db.teamDao().getUserTeamOnce()!!
        val playersById = db.playerDao().getAllPlayersOnce().associateBy { it.id }
        val squadIds = initialMembers.map { it.playerId }.toSet()

        // Duplicate player (already owned) must be rejected
        val dupResult = repository.executeTransfer("st_mid_03", "est_mid_01")
        assertTrue("Duplicate player should be rejected", dupResult is ActionResult.Error)

        // Self replacement must be rejected
        val selfResult = repository.executeTransfer("st_mid_03", "st_mid_03")
        assertTrue("Self replacement should be rejected", selfResult is ActionResult.Error)

        // Different position must be rejected (MID -> FWD)
        val nonOwnedFwd = playersById.values.first {
            Position.fromName(it.position) == Position.FWD && it.id !in squadIds
        }
        val wrongPos = repository.executeTransfer("st_mid_03", nonOwnedFwd.id)
        assertTrue("Mismatched position should be rejected", wrongPos is ActionResult.Error)

        // Valid replacement: swap starter non-captain mid for affordable same-position player
        val outMember = initialMembers.first { it.playerId == "st_mid_03" }
        val outPrice = SampleDataProvider.officialPriceFor("st_mid_03")!!
        val validRes = repository.executeTransfer("st_mid_03", "usmo_mid_04")
        assertTrue("Valid same-position transfer should succeed: $validRes", validRes is ActionResult.Success)

        val updatedMembers = db.teamDao().getTeamMembersOnce()
        assertEquals(15, updatedMembers.size)
        assertEquals(15, updatedMembers.map { it.playerId }.toSet().size)
        assertTrue("Old player must be removed", updatedMembers.none { it.playerId == "st_mid_03" })
        val addedMember = updatedMembers.first { it.playerId == "usmo_mid_04" }
        assertEquals(outMember.isStarter, addedMember.isStarter)
        assertEquals(outMember.slotOrder, addedMember.slotOrder)

        val inPrice = SampleDataProvider.officialPriceFor("usmo_mid_04")!!
        val newSpent = updatedMembers.sumOf { SampleDataProvider.officialPriceFor(it.playerId) ?: 0L }
        assertEquals(93_500_000L - outPrice + inPrice, newSpent)
        assertTrue(newSpent <= initialTeam.budgetTotalTnd)

        // Exceeding total 100M TND budget must be rejected (try replacing cheap GK 3.0M with most expensive GK > budget)
        val gkOut = updatedMembers.firstNotNullOf { m ->
            playersById[m.playerId]?.takeIf { Position.fromName(it.position) == Position.GK }
        }
        val expensiveGk = playersById.values
            .filter { Position.fromName(it.position) == Position.GK && it.id !in updatedMembers.map { m -> m.playerId }.toSet() }
            .maxByOrNull { it.priceTnd ?: 0L }
        if (expensiveGk != null && (newSpent - (gkOut.priceTnd ?: 0L) + (expensiveGk.priceTnd ?: 0L)) > initialTeam.budgetTotalTnd) {
            val overBudget = repository.executeTransfer(gkOut.id, expensiveGk.id)
            assertTrue("Over-budget replacement must be rejected", overBudget is ActionResult.Error)
        }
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
    fun `players screen shows CS Hammam-Lif verified 28-player count and completed midfielders`() {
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
        composeTestRule.onNodeWithText("28 j.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("players_list")
            .performScrollToNode(hasTestTag("player_card_cshl_gk_01"))
        composeTestRule.onNodeWithText("Moez Ben Cherifia").assertIsDisplayed()
        composeTestRule.onNodeWithTag("players_list")
            .performScrollToNode(hasTestTag("player_card_cshl_mid_02"))
        composeTestRule.onNodeWithText("Habib Gherairi").assertIsDisplayed()
    }
}
