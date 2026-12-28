package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import com.example.data.local.SampleDataProvider
import com.example.ui.components.clubCodeByName
import com.example.ui.components.clubLogoResId
import com.example.ui.screens.MatchweeksScreen
import com.example.ui.theme.FantasyLigueTheme
import com.example.ui.viewmodel.FantasyUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xhdpi")
class Season2026AndLogosTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `all 16 official clubs have distinct bundled logos and name mappings`() {
        val clubs = SampleDataProvider.allClubEntities
        assertEquals(16, clubs.size)

        val resIds = clubs.map { club ->
            val resId = clubLogoResId(club.code)
            assertNotNull("Missing official logo drawable for ${club.code}", resId)
            assertEquals("clubCodeByName mismatch for ${club.name}", club.code, clubCodeByName(club.name))
            resId!!
        }
        assertEquals("Each club must map to its own distinct logo drawable", 16, resIds.toSet().size)
    }

    @Test
    fun `season 2026-2027 calendar has 30 matchweeks and all 16 clubs play exactly once per matchweek`() {
        val matchweeks = SampleDataProvider.matchweeks
        val fixtures = SampleDataProvider.fixtures
        val expectedCodes = SampleDataProvider.allClubEntities.map { it.code }.toSet()

        assertEquals(30, matchweeks.size)
        assertEquals(240, fixtures.size)

        matchweeks.forEach { mw ->
            val mwFixtures = fixtures.filter { it.matchweekNumber == mw.number }
            assertEquals("Matchweek ${mw.number} must have 8 fixtures", 8, mwFixtures.size)

            val participatingCodes = mwFixtures.flatMap { listOf(it.homeCode, it.awayCode) }
            assertEquals(
                "Matchweek ${mw.number} must include all 16 clubs exactly once",
                expectedCodes,
                participatingCodes.toSet(),
            )
            assertEquals(16, participatingCodes.size)
        }

        // Upcoming J13-J30 fixtures must never contain invented scores
        val upcoming = fixtures.filter { it.matchweekNumber >= 13 }
        assertTrue(upcoming.all { it.homeScore == null && it.awayScore == null && it.statusLabel == "À venir" })

        // Verified J9 CSHL 2-1 OB (29 nov. 2026) and J11 OB 2-3 CSS (24 déc. 2026)
        val j9CshlOb = fixtures.first { it.id == "j9_2" }
        assertEquals(2, j9CshlOb.homeScore)
        assertEquals(1, j9CshlOb.awayScore)
        assertEquals("Terminé", j9CshlOb.statusLabel)

        val j11ObCss = fixtures.first { it.id == "j11_8" }
        assertEquals(2, j11ObCss.homeScore)
        assertEquals(3, j11ObCss.awayScore)
        assertEquals("Terminé", j11ObCss.statusLabel)

        // Spot-check real verified J12 results (25-27 Dec 2026)
        val caCshl = fixtures.first { it.homeCode == "CA" && it.awayCode == "CSHL" && it.matchweekNumber == 12 }
        assertEquals(2, caCshl.homeScore)
        assertEquals(1, caCshl.awayScore)
        assertEquals("Terminé", caCshl.statusLabel)
    }

    @Test
    fun `matchweeks screen displays real J12 results and J13 upcoming VS cards`() {
        val stateJ12 = FantasyUiState(
            isLoading = false,
            matchweeks = SampleDataProvider.matchweeks,
            fixtures = SampleDataProvider.fixtures,
            selectedMatchweek = 12,
        )

        composeTestRule.setContent {
            FantasyLigueTheme {
                MatchweeksScreen(
                    state = stateJ12,
                    onSelectMatchweek = {},
                    onOpenReminders = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("JOURNÉE 12").assertIsDisplayed()
        composeTestRule.onNodeWithTag("matchweeks_list")
            .performScrollToNode(hasTestTag("fixture_card_j12_5"))
        composeTestRule.onNode(
            hasText("2  -  1") and hasAnyAncestor(hasTestTag("fixture_card_j12_5"))
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasText("Club Africain") and hasAnyAncestor(hasTestTag("fixture_card_j12_5"))
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasText("CS Hammam-Lif") and hasAnyAncestor(hasTestTag("fixture_card_j12_5"))
        ).assertIsDisplayed()
    }
}
