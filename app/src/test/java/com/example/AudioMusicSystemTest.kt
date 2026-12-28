package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioPreferences
import com.example.audio.AudioSettings
import com.example.audio.MusicPlaybackState
import com.example.audio.StadiumMusicManager
import com.example.ui.components.SettingsSheet
import com.example.ui.theme.FantasyLigueTheme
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
class AudioMusicSystemTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `missing mp3 reports MISSING_FILE honestly and never simulates playback`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = AudioSettings(musicEnabled = true, volumePercent = 70)

        assertFalse("Bundled MP3 is not yet in res/raw", StadiumMusicManager.hasBundledTrack(context))
        assertFalse(StadiumMusicManager.hasAudioAvailable(context, settings))

        StadiumMusicManager.applySettings(context, settings)
        assertEquals(MusicPlaybackState.MISSING_FILE, StadiumMusicManager.playbackState.value)
    }

    @Test
    fun `audio preferences persist music toggle and clamp volume to 0-100`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val saved = AudioSettings(
            musicEnabled = false,
            volumePercent = 145,
            importedFilePath = null,
            importedFileName = null,
        )
        AudioPreferences.save(context, saved)
        val loaded = AudioPreferences.load(context)
        assertFalse(loaded.musicEnabled)
        assertEquals(100, loaded.volumePercent)

        AudioPreferences.save(context, saved.copy(musicEnabled = true, volumePercent = -12))
        val loaded2 = AudioPreferences.load(context)
        assertTrue(loaded2.musicEnabled)
        assertEquals(0, loaded2.volumePercent)
    }

    @Test
    fun `settings sheet shows missing mp3 warning and import button when file is absent`() {
        composeTestRule.setContent {
            FantasyLigueTheme {
                SettingsSheet(
                    audioSettings = AudioSettings(musicEnabled = true, volumePercent = 65),
                    audioSourceLabel = null,
                    playbackState = MusicPlaybackState.MISSING_FILE,
                    onToggleMusic = {},
                    onVolumeChange = {},
                    onImportMp3 = {},
                    onOpenReminders = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Fichier MP3 manquant").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_import_mp3_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_music_switch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_volume_slider").assertIsDisplayed()
    }

    @Test
    fun `settings sheet shows Activer la musique button when autoplay is blocked`() {
        var clicked = false
        composeTestRule.setContent {
            FantasyLigueTheme {
                SettingsSheet(
                    audioSettings = AudioSettings(musicEnabled = true, volumePercent = 65),
                    audioSourceLabel = StadiumMusicManager.TRACK_DISPLAY_NAME,
                    playbackState = MusicPlaybackState.READY_NEEDS_TAP,
                    onActivateMusic = { clicked = true },
                    onToggleMusic = {},
                    onVolumeChange = {},
                    onImportMp3 = {},
                    onOpenReminders = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_activate_music_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_activate_music_button").performClick()
        assertTrue(clicked)
    }
}
