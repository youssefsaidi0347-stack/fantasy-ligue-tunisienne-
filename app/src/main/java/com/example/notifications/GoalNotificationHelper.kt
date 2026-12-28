package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object GoalNotificationHelper {
    const val CHANNEL_ID = "live_goals"
    private const val CHANNEL_NAME = "Alertes buts en direct"
    private const val CHANNEL_DESC = "Notifications automatiques lorsqu'un but est marqué en Ligue 1 tunisienne."

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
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

    fun buildGoalMessage(
        scoringClubName: String,
        homeClub: String,
        awayClub: String,
        homeScore: Int,
        awayScore: Int,
        scorerName: String?,
        minuteLabel: String?,
        assistName: String? = null,
    ): Pair<String, String> {
        val minuteSuffix = if (!minuteLabel.isNullOrBlank()) " ($minuteLabel)" else ""
        val title = "BUT ! $scoringClubName$minuteSuffix"
        val scorerPart = if (!scorerName.isNullOrBlank()) " • Buteur : $scorerName" else ""
        val assistPart = if (!assistName.isNullOrBlank()) " • Passe : $assistName" else ""
        val body = "$homeClub $homeScore - $awayScore $awayClub$scorerPart$assistPart"
        return title to body
    }

    fun notifyGoal(
        context: Context,
        fixtureId: String,
        scoringClubName: String,
        homeClub: String,
        awayClub: String,
        homeScore: Int,
        awayScore: Int,
        scorerName: String?,
        minuteLabel: String?,
        assistName: String? = null,
    ): Boolean {
        ensureChannel(context)
        if (!MatchweekNotificationHelper.hasNotificationPermission(context)) return false

        val (title, body) = buildGoalMessage(
            scoringClubName = scoringClubName,
            homeClub = homeClub,
            awayClub = awayClub,
            homeScore = homeScore,
            awayScore = awayScore,
            scorerName = scorerName,
            minuteLabel = minuteLabel,
            assistName = assistName,
        )

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val notifId = ("goal_${fixtureId}_${homeScore}_$awayScore").hashCode()
        val contentIntent = PendingIntent.getActivity(
            context,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setColor(ContextCompat.getColor(context, R.color.gold_accent))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
