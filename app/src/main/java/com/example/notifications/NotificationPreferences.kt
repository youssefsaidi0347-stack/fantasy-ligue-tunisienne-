package com.example.notifications

import android.content.Context

data class ReminderSettings(
    val enabled: Boolean = true,
    val remindTransfers: Boolean = true,
    val remindCaptain: Boolean = true,
    val leadHours: Int = 6, // 2, 6, or 24 hours before matchweek start
)

object NotificationPreferences {
    private const val PREFS_NAME = "fantasy_reminder_prefs"
    private const val KEY_ENABLED = "reminders_enabled"
    private const val KEY_TRANSFERS = "remind_transfers"
    private const val KEY_CAPTAIN = "remind_captain"
    private const val KEY_LEAD_HOURS = "lead_hours"

    fun load(context: Context): ReminderSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return ReminderSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            remindTransfers = prefs.getBoolean(KEY_TRANSFERS, true),
            remindCaptain = prefs.getBoolean(KEY_CAPTAIN, true),
            leadHours = prefs.getInt(KEY_LEAD_HOURS, 6),
        )
    }

    fun save(context: Context, settings: ReminderSettings) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_ENABLED, settings.enabled)
            .putBoolean(KEY_TRANSFERS, settings.remindTransfers)
            .putBoolean(KEY_CAPTAIN, settings.remindCaptain)
            .putInt(KEY_LEAD_HOURS, settings.leadHours)
            .apply()
    }
}
