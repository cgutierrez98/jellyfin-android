package com.carlos.jellyfinclient.data.local

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.carlos.jellyfinclient.JellyfinApp
import com.carlos.jellyfinclient.MainActivity
import com.carlos.jellyfinclient.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Keeps high-speed OkHttp offline downloads alive when the app is minimized
 * or the screen is locked (Android 12–16 background/Doze restrictions).
 */
class DownloadForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
        acquireLocks()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val initial = buildNotification(title = "Descargando en CStream...", text = "Preparando descarga...", progress = 0, indeterminate = true)
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else 0
        runCatching {
            ServiceCompat.startForeground(this, NOTIF_ID, initial, fgsType)
        }

        if (monitorJob?.isActive != true) {
            monitorJob = serviceScope.launch {
                val manager = (applicationContext as? JellyfinApp)?.container?.offlineDownloads
                val notifManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (manager == null) {
                    stopSelf()
                    return@launch
                }
                while (isActive) {
                    val summary = manager.activeSummary()
                    if (summary == null) {
                        break
                    }
                    val speedText = if (summary.totalSpeedMBps > 0.1) " • %.1f MB/s".format(summary.totalSpeedMBps) else ""
                    val title = if (summary.count == 1) {
                        "Descargando 1 elemento"
                    } else {
                        "Descargando ${summary.count} elementos"
                    }
                    val text = "${summary.avgPercent}%$speedText"
                    notifManager.notify(
                        NOTIF_ID,
                        buildNotification(
                            title = title,
                            text = text,
                            progress = summary.avgPercent,
                            indeterminate = summary.avgPercent <= 0,
                        ),
                    )
                    delay(1_000L)
                }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        releaseLocks()
        super.onDestroy()
    }

    private fun acquireLocks() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "CStream:OfflineDownload")?.apply {
                setReferenceCounted(false)
                acquire(60 * 60 * 1000L) // Max 1h safety timeout
            }
        }
        runCatching {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm?.createWifiLock(mode, "CStream:OfflineDownloadWifi")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    private fun releaseLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        wakeLock = null
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
        wifiLock = null
    }

    private fun buildNotification(
        title: String,
        text: String,
        progress: Int,
        indeterminate: Boolean,
    ): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(pending)
            .setProgress(100, progress.coerceIn(0, 100), indeterminate)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "cstream_downloads"
        private const val NOTIF_ID = 4301

        fun start(context: Context) {
            runCatching {
                val intent = Intent(context.applicationContext, DownloadForegroundService::class.java)
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Descargas offline",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Progreso de descargas en segundo plano de CStream."
                    setSound(null, null)
                    enableVibration(false)
                }
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.createNotificationChannel(channel)
            }
        }
    }
}
