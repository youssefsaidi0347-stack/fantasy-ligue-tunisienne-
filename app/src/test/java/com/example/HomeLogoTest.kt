package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SampleDataProvider
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.FantasyLigueTheme
import com.example.ui.viewmodel.FantasyUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xhdpi")
class HomeLogoTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `home screen displays centered official ligue 1 logo and preserves navigation buttons`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val resId = R.drawable.img_ligue1_main_logo
        assertTrue(resId != 0)
        assertTrue(context.resources.getDrawable(resId, null) != null)
        assertTrue(context.resources.getDrawable(R.drawable.ic_ligue1_launcher_foreground, null) != null)
        assertTrue(context.resources.getDrawable(R.mipmap.ic_launcher, null) != null)
        assertTrue(context.resources.getDrawable(R.mipmap.ic_launcher_round, null) != null)

        val state = FantasyUiState(
            isLoading = false,
            clubs = SampleDataProvider.clubs,
            allPlayers = SampleDataProvider.players,
            matchweeks = SampleDataProvider.matchweeks,
            fixtures = SampleDataProvider.fixtures,
            selectedMatchweek = 12,
        )

        composeTestRule.setContent {
            FantasyLigueTheme {
                HomeScreen(
                    state = state,
                    onNavigateMyTeam = {},
                    onNavigatePlayers = {},
                    onNavigateLeaderboard = {},
                    onNavigateMatchweeks = {},
                    onNavigateTransfers = {},
                    onNavigateFriends = {},
                    onNavigateNews = {},
                    onOpenReminders = {},
                    onOpenSettings = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_logo_showcase_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_main_logo").assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_btn_my_team"))
        composeTestRule.onNodeWithTag("home_btn_my_team").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_btn_players").assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_btn_leaderboard"))
        composeTestRule.onNodeWithTag("home_btn_leaderboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_btn_matchweeks").assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_btn_news"))
        composeTestRule.onNodeWithTag("home_btn_news").assertIsDisplayed()
    }
}
