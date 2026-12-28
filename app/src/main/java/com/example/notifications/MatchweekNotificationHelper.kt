package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object MatchweekNotificationHelper {
    const val CHANNEL_ID = "matchweek_reminders"
    private const val CHANNEL_NAME = "Rappels des journées"
    private const val CHANNEL_DESC = "Rappels pour vos transferts et le choix du capitaine avant chaque journée."

    const val EXTRA_MATCHWEEK = "extra_matchweek"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_MESSAGE = "extra_message"

    private val UPCOMING_MATCHWEEKS = listOf(3, 4, 5, 6)

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = CHANNEL_DESC
                    enableLights(true)
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildReminderContent(
        matchweekNumber: Int,
        remindTransfers: Boolean,
        remindCaptain: Boolean,
        isTest: Boolean = false,
    ): Pair<String, String> {
        val prefix = if (isTest) "Aperçu • " else ""
        val title = "${prefix}Journée $matchweekNumber : coup d'envoi imminent !"
        val message = when {
            remindTransfers && remindCaptain ->
                "Pensez à finaliser vos transferts et à confirmer votre capitaine (points x2) avant le début de la journée."
            remindTransfers ->
                "Vérifiez votre budget et effectuez vos derniers transferts avant le verrouillage de la journée."
            remindCaptain ->
                "N'oubliez pas de désigner votre capitaine (points doublés) avant le premier match."
            else ->
                "Votre équipe Fantasy Ligue Tunisienne vous attend avant le début de la Journée $matchweekNumber."
        }
        return title to message
    }

    fun showNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
    ): Boolean {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return false

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setColor(ContextCompat.getColor(context, R.color.gold_accent))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun syncSchedules(context: Context, settings: ReminderSettings) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()
        val leadOffsetMs = settings.leadHours * 60L * 60L * 1000L

        UPCOMING_MATCHWEEKS.forEachIndexed { index, mwNumber ->
            val pendingIntent = createReminderPendingIntent(
                context = context,
                matchweekNumber = mwNumber,
                settings = settings,
            )
            alarmManager.cancel(pendingIntent)

            if (settings.enabled && (settings.remindTransfers || settings.remindCaptain)) {
                // Demo schedule: upcoming matchweeks spaced weekly starting ~24h * (index + 1) from now
                val kickoffTimeMs = now + (index + 1) * 7L * 24L * 60L * 60L * 1000L
                val triggerAtMs = (kickoffTimeMs - leadOffsetMs).coerceAtLeast(now + 15_000L)
                try {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMs,
                        pendingIntent,
                    )
                } catch (_: SecurityException) {
                    // Fallback ignored gracefully if system restricts alarm scheduling
                }
            }
        }
    }

    fun sendTestNotification(
        context: Context,
        settings: ReminderSettings,
        matchweekNumber: Int = 3,
    ): Boolean {
        val (title, message) = buildReminderContent(
            matchweekNumber = matchweekNumber,
            remindTransfers = settings.remindTransfers,
            remindCaptain = settings.remindCaptain,
            isTest = true,
        )
        return showNotification(
            context = context,
            notificationId = 9000 + matchweekNumber,
            title = title,
            message = message,
        )
    }

    private fun createReminderPendingIntent(
        context: Context,
        matchweekNumber: Int,
        settings: ReminderSettings,
    ): PendingIntent {
        val (title, message) = buildReminderContent(
            matchweekNumber = matchweekNumber,
            remindTransfers = settings.remindTransfers,
            remindCaptain = settings.remindCaptain,
        )
        val intent = Intent(context, MatchweekReminderReceiver::class.java).apply {
            putExtra(EXTRA_MATCHWEEK, matchweekNumber)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_MESSAGE, message)
        }
        return PendingIntent.getBroadcast(
            context,
            1000 + matchweekNumber,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class MatchweekReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val matchweek = intent.getIntExtra(MatchweekNotificationHelper.EXTRA_MATCHWEEK, 3)
        val title = intent.getStringExtra(MatchweekNotificationHelper.EXTRA_TITLE)
            ?: "Journée $matchweek : préparez votre équipe !"
        val message = intent.getStringExtra(MatchweekNotificationHelper.EXTRA_MESSAGE)
            ?: "Pensez à vos transferts et au choix du capitaine avant le début de la journée."

        MatchweekNotificationHelper.showNotification(
            context = context,
            notificationId = 2000 + matchweek,
            title = title,
            message = message,
        )
    }
}
