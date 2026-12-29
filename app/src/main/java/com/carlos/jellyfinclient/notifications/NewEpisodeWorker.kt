package com.carlos.jellyfinclient.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.carlos.jellyfinclient.JellyfinApp
import com.carlos.jellyfinclient.MainActivity
import com.carlos.jellyfinclient.R
import java.util.concurrent.TimeUnit

object NewEpisodeScheduler {
    private const val WORK_NAME = "cstream_new_episode_check"
    const val CHANNEL_ID = "cstream_new_episodes"

    fun schedule(context: Context) {
        ensureChannel(context)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<NewEpisodeWorker>(3, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Nuevos capítulos",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Avisos cuando tu servidor Jellyfin añade episodios nuevos de tus series."
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }
}

class NewEpisodeWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? JellyfinApp ?: return Result.success()
        val session = app.container.repository.currentSession() ?: return Result.success()
        if (!session.newEpisodeAlerts) return Result.success()

        val feed = app.container.repository.getHomeFeed().getOrNull() ?: return Result.retry()
        val nextUp = feed.nextUpItems
        if (nextUp.isEmpty()) return Result.success()

        val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val seeded = prefs.getBoolean(KEY_SEEDED, false)
        val seenIds = prefs.getStringSet(KEY_SEEN_IDS, emptySet()).orEmpty().toMutableSet()

        if (!seeded) {
            nextUp.forEach { seenIds.add(it.id) }
            prefs.edit()
                .putBoolean(KEY_SEEDED, true)
                .putStringSet(KEY_SEEN_IDS, seenIds)
                .apply()
            return Result.success()
        }

        val freshEpisodes = nextUp.filter { it.id !in seenIds }
        if (freshEpisodes.isEmpty()) return Result.success()

        freshEpisodes.forEach { seenIds.add(it.id) }
        prefs.edit().putStringSet(KEY_SEEN_IDS, seenIds).apply()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return Result.success()
        }

        NewEpisodeScheduler.ensureChannel(applicationContext)
        val notifManager = NotificationManagerCompat.from(applicationContext)

        freshEpisodes.take(3).forEachIndexed { idx, ep ->
            val series = ep.seriesName?.takeIf { it.isNotBlank() } ?: "Serie"
            val code = listOfNotNull(
                ep.parentIndexNumber?.let { "T$it" },
                ep.indexNumber?.let { "E$it" },
            ).joinToString(":")
            val title = if (code.isNotBlank()) "Nuevo episodio: $series ($code)" else "Nuevo episodio: $series"
            val text = ep.name.ifBlank { "Disponible en tu servidor Jellyfin" }

            val intent = Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_RESUME_ITEM_ID, ep.id)
                putExtra(MainActivity.EXTRA_RESUME_POS_MS, 0L)
            }
            val pending = PendingIntent.getActivity(
                applicationContext,
                ep.id.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notification = NotificationCompat.Builder(applicationContext, NewEpisodeScheduler.CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setContentIntent(pending)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()

            runCatching { notifManager.notify(NOTIF_BASE_ID + idx + ep.id.hashCode(), notification) }
        }

        return Result.success()
    }

    companion object {
        private const val PREFS_NAME = "cstream_episode_alerts"
        private const val KEY_SEEDED = "seeded"
        private const val KEY_SEEN_IDS = "seen_episode_ids"
        private const val NOTIF_BASE_ID = 4200
    }
}
