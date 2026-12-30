package com.example

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.ui.screens.MandatoryUpdateScreen
import com.example.ui.screens.VersionCheckGateScreen
import com.example.ui.theme.FantasyLigueTheme
import com.example.update.AppVersionConfig
import com.example.update.OFFICIAL_ANDROID_UPDATE_URL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xhdpi")
class MandatoryUpdateScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun updateButtonOpensOfficialGitHubReleasesUrl() {
        val config = AppVersionConfig(
            latestVersion = "2.0.0",
            minSupportedVersion = "2.0.0",
            latestVersionCode = 20,
            minSupportedVersionCode = 20,
            androidUpdateUrl = OFFICIAL_ANDROID_UPDATE_URL,
            forceUpdate = true,
        )

        composeTestRule.setContent {
            FantasyLigueTheme {
                MandatoryUpdateScreen(
                    config = config,
                    isChecking = false,
                    onRecheck = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("MISE À JOUR OBLIGATOIRE").assertIsDisplayed()
        composeTestRule.onNodeWithText("TAPEZ ICI POUR METTRE À JOUR").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mandatory_update_button").performClick()

        val app = ApplicationProvider.getApplicationContext<Application>()
        val started = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull("Expected ACTION_VIEW intent to launch GitHub Releases", started)
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals(
            "https://github.com/youssefsaidi0347-stack/fantasy-ligue-tunisienne-/releases/latest",
            started.dataString,
        )
    }

    @Test
    fun versionCheckGateBlocksDuringCheckingAndShowsRetryOnError() {
        var retried = false
        composeTestRule.setContent {
            FantasyLigueTheme {
                VersionCheckGateScreen(
                    errorMessage = "Impossible de vérifier la version officielle.",
                    isChecking = false,
                    onRetry = { retried = true },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("version_check_gate_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("version_check_retry_button").performClick()
        assertTrue("Expected retry callback to be triggered", retried)
    }
}
