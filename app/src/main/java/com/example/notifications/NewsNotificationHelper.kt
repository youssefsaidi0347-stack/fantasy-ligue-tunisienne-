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
import com.example.news.NewsArticle
import com.example.news.NewsCategory

object NewsNotificationHelper {
    const val CHANNEL_ID = "important_news"
    private const val CHANNEL_NAME = "Actualités importantes"
    private const val CHANNEL_DESC = "Alertes pour les informations urgentes, blessures et transferts officiels de Ligue 1 tunisienne."
    private const val PREFS_NAME = "fantasy_news_notified_v1"
    private const val KEY_NOTIFIED_IDS = "notified_ids"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = CHANNEL_DESC
                    enableLights(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun notifyImportantNewsIfNew(context: Context, articles: List<NewsArticle>) {
        ensureChannel(context)
        if (!MatchweekNotificationHelper.hasNotificationPermission(context)) return

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val alreadyNotified = prefs.getStringSet(KEY_NOTIFIED_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        val isFirstSeed = alreadyNotified.isEmpty()

        val important = articles.filter { it.isBreaking || it.category == NewsCategory.INJURIES }
        if (isFirstSeed) {
            // Seed existing IDs silently on first run so users aren't spammed with old articles
            important.forEach { alreadyNotified.add(it.id) }
            prefs.edit().putStringSet(KEY_NOTIFIED_IDS, alreadyNotified.take(100).toSet()).apply()
            return
        }

        val fresh = important.firstOrNull { it.id !in alreadyNotified } ?: return
        alreadyNotified.add(fresh.id)
        prefs.edit().putStringSet(KEY_NOTIFIED_IDS, alreadyNotified.take(100).toSet()).apply()

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val notifId = fresh.id.hashCode()
        val contentIntent = PendingIntent.getActivity(
            context,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val prefix = if (fresh.isBreaking) "BREAKING NEWS" else "ACTUALITÉ IMPORTANTE"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("$prefix • ${fresh.sourceName}")
            .setContentText(fresh.title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(fresh.title))
            .setColor(ContextCompat.getColor(context, R.color.gold_accent))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (_: SecurityException) {
            // ignore if revoked at runtime
        }
    }
}
