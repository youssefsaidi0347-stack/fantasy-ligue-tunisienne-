package com.example.audio

import android.content.Context

data class AudioSettings(
    val musicEnabled: Boolean = true,
    val volumePercent: Int = 65, // 0..100
    val importedFilePath: String? = null,
    val importedFileName: String? = null,
)

object AudioPreferences {
    private const val PREFS_NAME = "fantasy_audio_prefs"
    private const val KEY_MUSIC_ENABLED = "music_enabled"
    private const val KEY_VOLUME_PERCENT = "music_volume_percent"
    private const val KEY_IMPORTED_PATH = "imported_mp3_path"
    private const val KEY_IMPORTED_NAME = "imported_mp3_name"

    fun load(context: Context): AudioSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AudioSettings(
            musicEnabled = prefs.getBoolean(KEY_MUSIC_ENABLED, true),
            volumePercent = prefs.getInt(KEY_VOLUME_PERCENT, 65).coerceIn(0, 100),
            importedFilePath = prefs.getString(KEY_IMPORTED_PATH, null),
            importedFileName = prefs.getString(KEY_IMPORTED_NAME, null),
        )
    }

    fun save(context: Context, settings: AudioSettings) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_MUSIC_ENABLED, settings.musicEnabled)
            .putInt(KEY_VOLUME_PERCENT, settings.volumePercent.coerceIn(0, 100))
            .putString(KEY_IMPORTED_PATH, settings.importedFilePath)
            .putString(KEY_IMPORTED_NAME, settings.importedFileName)
            .apply()
    }
}
